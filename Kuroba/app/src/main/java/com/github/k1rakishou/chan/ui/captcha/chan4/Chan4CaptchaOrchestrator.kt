package com.github.k1rakishou.chan.ui.captcha.chan4

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.ui.graphics.asImageBitmap
import com.github.k1rakishou.chan.core.manager.SiteManager
import com.github.k1rakishou.chan.core.manager.WebViewTaskManager
import com.github.k1rakishou.chan.core.site.sites.chan4.Chan4
import com.github.k1rakishou.chan.core.site.sites.chan4.Chan4SiteSettings
import com.github.k1rakishou.chan.core.usecase.LoadChan4CaptchaUseCase
import com.github.k1rakishou.chan.features.webview.WebViewTaskResult
import com.github.k1rakishou.chan.features.webview.task.AbstractWebViewTask
import com.github.k1rakishou.chan.features.webview.task.SpurUsAntibotTask
import com.github.k1rakishou.chan.ui.captcha.CaptchaHolder
import com.github.k1rakishou.chan.ui.captcha.CaptchaSolution
import com.github.k1rakishou.common.ModularResult
import com.github.k1rakishou.common.errorMessageOrClassName
import com.github.k1rakishou.common.isNotNullNorEmpty
import com.github.k1rakishou.core_logger.Logger
import com.github.k1rakishou.model.data.descriptor.ChanDescriptor
import com.github.k1rakishou.v2.KurobaSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup

/**
 * Coordinates 4chan captcha acquisition, Spur.us antibot resolution, legacy slider auto-alignment,
 * headless cloud solving (ported from Chance's `headlessSolveCaptcha4ChanCustom`), and handoff of
 * low-confidence or unsolvable challenges to the interactive [Chan4CaptchaLayout] via
 * [Chan4CaptchaReuseCache].
 */
class Chan4CaptchaOrchestrator(
  private val kurobaSettings: KurobaSettings,
  private val siteManager: SiteManager,
  private val loadChan4CaptchaUseCase: LoadChan4CaptchaUseCase,
  private val webViewTaskManager: WebViewTaskManager,
  private val imageAligner: Chan4CaptchaImageAligner,
  private val cloudCaptchaSolver: Chan4CloudCaptchaSolver,
  private val reuseCache: Chan4CaptchaReuseCache,
  private val spamFilterDelayTracker: Chan4SpamFilterDelayTracker,
  private val captchaHolder: CaptchaHolder
) {

  sealed interface HeadlessAttemptResult {
    data object SolvedHeadlessly : HeadlessAttemptResult
    data object NeedsInteractiveUi : HeadlessAttemptResult
  }

  suspend fun canAttemptHeadlessSolve(chanDescriptor: ChanDescriptor): Boolean {
    if (!chanDescriptor.siteDescriptor().is4chan()) {
      return false
    }

    val cloudEnabled = kurobaSettings.application.isCloudCaptchaSolverEnabled()
    val headlessEnabled = kurobaSettings.application.useHeadlessCloudCaptchaSolver.read()
    return cloudEnabled && headlessEnabled
  }

  /**
   * Attempts to acquire and solve a 4chan captcha headlessly.
   *
   * - If the challenge is `"noop"`, or the cloud solver returns `confidence >= 1.0`, the solution
   *   is enqueued directly into [CaptchaHolder] on [Dispatchers.Main] and [HeadlessAttemptResult.SolvedHeadlessly]
   *   is returned.
   * - If the challenge requires user confirmation (confidence < 1.0, solver error, or timeout), the
   *   fetched challenge + optional partial guess are stored in [Chan4CaptchaReuseCache] so the
   *   interactive modal opens immediately without re-fetching from 4chan.
   */
  suspend fun tryHeadlessSolve(chanDescriptor: ChanDescriptor): HeadlessAttemptResult {
    if (!canAttemptHeadlessSolve(chanDescriptor)) {
      return HeadlessAttemptResult.NeedsInteractiveUi
    }

    return withContext(Dispatchers.Default) {
      val cachedEntry = reuseCache.take(chanDescriptor)
      val loaded: LoadedChallenge = if (cachedEntry != null) {
        LoadedChallenge(
          captchaInfo = cachedEntry.captchaInfo,
          rawTwisterJson = cachedEntry.rawTwisterJson,
          initialSlide = cachedEntry.slideOffset
        )
      } else {
        fetchChallengeHeadless(chanDescriptor) ?: return@withContext HeadlessAttemptResult.NeedsInteractiveUi
      }

      val captchaInfo = loaded.captchaInfo
      if (captchaInfo.isNoopChallenge()) {
        enqueueSolutionOnMain(
          challenge = Chan4CaptchaLayoutViewModel.NOOP_CHALLENGE,
          solutionText = "",
          ttlMillis = captchaInfo.ttlMillis(),
          rawTwisterJson = null,
          slide = null
        )
        return@withContext HeadlessAttemptResult.SolvedHeadlessly
      }

      val cloudGuess: Chan4CloudCaptchaSolver.CloudCaptchaGuess? = withTimeoutOrNull(HEADLESS_CLOUD_TIMEOUT_MS) {
        when {
          captchaInfo.isLegacyTextCaptcha() -> {
            val fg = captchaInfo.legacyForegroundBitmap ?: return@withTimeoutOrNull null
            val png = imageAligner.compositeCaptchaPng(
              foreground = fg,
              background = captchaInfo.legacyBackgroundBitmap,
              slide = loaded.initialSlide
            )
            cloudCaptchaSolver.solveText(png).valueOrNull()
          }
          !loaded.rawTwisterJson.isNullOrBlank() -> {
            cloudCaptchaSolver.solveTasks(loaded.rawTwisterJson).valueOrNull()
          }
          else -> null
        }
      }

      if (cloudGuess != null && cloudGuess.isConfident && isValidGuessForChallenge(captchaInfo, cloudGuess.answer)) {
        val workaroundsEnabled = kurobaSettings.application.useChan4SpamFilterWorkarounds.read()
        val delayMs = spamFilterDelayTracker.calculateSubmitDelayMs(
          captchaAcquiredAtMs = captchaInfo.startedAt,
          isNoop = false,
          workaroundsEnabled = workaroundsEnabled
        )
        if (delayMs > 0L) {
          Logger.debug(TAG) { "tryHeadlessSolve($chanDescriptor) applying spam-filter delay ${delayMs}ms" }
          delay(delayMs)
        }

        val remainingTtl = captchaInfo.ttlMillis()
        if (remainingTtl > 2_000L) {
          enqueueSolutionOnMain(
            challenge = captchaInfo.challenge,
            solutionText = cloudGuess.answer,
            ttlMillis = remainingTtl,
            rawTwisterJson = loaded.rawTwisterJson,
            slide = loaded.initialSlide.takeIf { captchaInfo.isLegacyTextCaptcha() }
          )
          Logger.debug(TAG) {
            "tryHeadlessSolve($chanDescriptor) solved headlessly (confidence=${cloudGuess.confidence})"
          }
          return@withContext HeadlessAttemptResult.SolvedHeadlessly
        }
      }

      // Low confidence or solver error: stash challenge + partial guess for immediate interactive display
      val prefilledEntry = buildPrefilledEntry(
        captchaInfo = captchaInfo,
        rawTwisterJson = loaded.rawTwisterJson,
        cloudGuess = cloudGuess,
        slideOffset = loaded.initialSlide
      )
      reuseCache.put(chanDescriptor, prefilledEntry)
      HeadlessAttemptResult.NeedsInteractiveUi
    }
  }

  /**
   * Builds a [Chan4CaptchaLayoutViewModel.CaptchaInfo] from raw 4chan JSON, supporting both modern
   * multi-task image-selection captchas and legacy sliding-background text captchas.
   */
  fun parseCaptchaInfo(
    chanDescriptor: ChanDescriptor,
    captchaInfoRaw: LoadChan4CaptchaUseCase.CaptchaInfoRaw
  ): Pair<Chan4CaptchaLayoutViewModel.CaptchaInfo, Int> {
    val challenge = captchaInfoRaw.challenge
      ?: throw Chan4CaptchaLayoutViewModel.UnknownCaptchaError(
        "Captcha 'challenge' json field does not exist in the server response!"
      )

    if (captchaInfoRaw.isNoopChallenge()) {
      return Chan4CaptchaLayoutViewModel.CaptchaInfo(
        chanDescriptor = chanDescriptor,
        challenge = Chan4CaptchaLayoutViewModel.NOOP_CHALLENGE,
        startedAt = System.currentTimeMillis(),
        ttlSeconds = captchaInfoRaw.ttlSeconds(),
        newTasks = emptyList()
      ) to 0
    }

    val ttl = captchaInfoRaw.ttl
      ?: throw Chan4CaptchaLayoutViewModel.UnknownCaptchaError(
        "Captcha 'ttl' json field does not exist in the server response!"
      )

    if (captchaInfoRaw.isLegacyTextCaptcha()) {
      val fgBytes = Base64.decode(captchaInfoRaw.img!!, Base64.DEFAULT)
      val fgBitmap = BitmapFactory.decodeByteArray(fgBytes, 0, fgBytes.size)
        ?: throw Chan4CaptchaLayoutViewModel.UnknownCaptchaError("Failed to decode legacy captcha foreground image")

      val bgBitmap: Bitmap? = captchaInfoRaw.bg?.takeIf { it.isNotBlank() }?.let { bgBase64 ->
        val bgBytes = Base64.decode(bgBase64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bgBytes, 0, bgBytes.size)
      }

      val alignedSlide = if (bgBitmap != null) {
        imageAligner.alignBackgroundSlide(
          foreground = fgBitmap,
          background = bgBitmap,
          backgroundWidthOverride = captchaInfoRaw.bgWidth
        )
      } else {
        0
      }

      val info = Chan4CaptchaLayoutViewModel.CaptchaInfo(
        chanDescriptor = chanDescriptor,
        challenge = challenge,
        startedAt = System.currentTimeMillis(),
        ttlSeconds = ttl,
        newTasks = emptyList(),
        legacyForegroundBitmap = fgBitmap,
        legacyBackgroundBitmap = bgBitmap,
        legacyBackgroundWidth = captchaInfoRaw.bgWidth,
        initialSlideOffset = alignedSlide
      )
      return info to alignedSlide
    }

    val tasks = captchaInfoRaw.tasks?.map { captchaTaskRaw ->
      val images = captchaTaskRaw.items.map { imageBase64 ->
        val bgByteArray = Base64.decode(imageBase64, Base64.DEFAULT)
        val imageBitmap = BitmapFactory.decodeByteArray(bgByteArray, 0, bgByteArray.size).asImageBitmap()

        Chan4CaptchaLayoutViewModel.CaptchaInfo.TaskImage(
          imageBitmap = imageBitmap,
          isSelected = false
        )
      }

      val hasWideImages = images.any { image ->
        val bitmap = image.imageBitmap
        val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        aspectRatio > 1.5f
      }

      val title = when {
        captchaTaskRaw.textTitle.isNotNullNorEmpty() -> Chan4CaptchaTitleFormatter().format(captchaTaskRaw.textTitle)
        captchaTaskRaw.imageTitle.isNotNullNorEmpty() -> {
          val decodedImageBytes = Base64.decode(captchaTaskRaw.imageTitle, Base64.DEFAULT)
          val bitmapImage = BitmapFactory.decodeByteArray(decodedImageBytes, 0, decodedImageBytes.size).asImageBitmap()
          Chan4CaptchaTitleFormatter.Title.Image(bitmapImage)
        }
        else -> null
      }

      Chan4CaptchaLayoutViewModel.CaptchaInfo.Task(
        title = title,
        hasWideImages = hasWideImages,
        images = images
      )
    } ?: emptyList()

    val info = Chan4CaptchaLayoutViewModel.CaptchaInfo(
      chanDescriptor = chanDescriptor,
      challenge = challenge,
      startedAt = System.currentTimeMillis(),
      ttlSeconds = ttl,
      newTasks = tasks
    )
    return info to 0
  }

  private suspend fun fetchChallengeHeadless(chanDescriptor: ChanDescriptor): LoadedChallenge? {
    val ticket = siteManager.bySiteDescriptorAndActive(Chan4.SITE_DESCRIPTOR)
      ?.siteSettingsOrNull(Chan4SiteSettings::class.java)
      ?.captchaSettings
      ?.read()
      ?.captchaTicket

    var mcl = ""
    for (attempt in 0..1) {
      val result = loadChan4CaptchaUseCase.await(
        chanDescriptor = chanDescriptor,
        ticket = ticket,
        mcl = mcl
      )

      when (result) {
        is ModularResult.Value -> {
          val raw = result.value.captchaInfoRaw
          if (raw.err != null || raw.pcdMsg != null || raw.challenge.isNullOrBlank()) {
            return null
          }
          val (info, slide) = parseCaptchaInfo(chanDescriptor, raw)
          return LoadedChallenge(
            captchaInfo = info,
            rawTwisterJson = result.value.captchaInfoRawString,
            initialSlide = slide
          )
        }
        is ModularResult.Error -> {
          val error = result.error
          if (error is LoadChan4CaptchaUseCase.AntibotCheckDetected && attempt == 0) {
            val document = Jsoup.parseBodyFragment(error.htmlToLoad)
            val scriptSrc = document.select("script#_mcl").attr("src")
            if (scriptSrc.isBlank()) {
              return null
            }

            val taskResult = webViewTaskManager.performWebViewTask(
              SpurUsAntibotTask(
                headerTitleText = "SpurUsAntibot",
                loadableUrl = AbstractWebViewTask.Loadable.Url(scriptSrc.toHttpUrl()),
                invokerWaiter = CompletableDeferred()
              )
            )

            if (taskResult is WebViewTaskResult.Result) {
              mcl = taskResult.rawCookies as? String ?: ""
              continue
            }
          }

          Logger.debug(TAG) {
            "fetchChallengeHeadless($chanDescriptor) falling back to interactive UI: ${error.errorMessageOrClassName()}"
          }
          return null
        }
      }
    }

    return null
  }

  private fun isValidGuessForChallenge(
    captchaInfo: Chan4CaptchaLayoutViewModel.CaptchaInfo,
    answer: String
  ): Boolean {
    if (answer.isBlank()) {
      return false
    }

    if (captchaInfo.isLegacyTextCaptcha()) {
      return answer.length in 4..8
    }

    if (captchaInfo.tasks.isEmpty() || answer.length != captchaInfo.tasks.size) {
      return false
    }

    return captchaInfo.tasks.indices.all { taskIdx ->
      val choice = answer[taskIdx].digitToIntOrNull() ?: return@all false
      choice in captchaInfo.tasks[taskIdx].images.indices
    }
  }

  private fun buildPrefilledEntry(
    captchaInfo: Chan4CaptchaLayoutViewModel.CaptchaInfo,
    rawTwisterJson: String?,
    cloudGuess: Chan4CloudCaptchaSolver.CloudCaptchaGuess?,
    slideOffset: Int
  ): Chan4CaptchaReuseCache.ReusableEntry {
    val collapsed = mutableSetOf<Int>()
    var wipText = ""

    if (cloudGuess != null) {
      if (captchaInfo.isLegacyTextCaptcha()) {
        wipText = cloudGuess.answer.uppercase()
      } else {
        applyTaskGuess(captchaInfo, cloudGuess.answer, collapseMatched = true, collapsedOut = collapsed)
      }
    }

    return Chan4CaptchaReuseCache.ReusableEntry(
      captchaInfo = captchaInfo,
      rawTwisterJson = rawTwisterJson,
      initialCloudGuess = cloudGuess,
      collapsedTaskIndices = collapsed,
      wipTextAnswer = wipText,
      slideOffset = slideOffset
    )
  }

  private suspend fun enqueueSolutionOnMain(
    challenge: String,
    solutionText: String,
    ttlMillis: Long,
    rawTwisterJson: String?,
    slide: Int?
  ) {
    val uuid = captchaHolder.generateCaptchaUuid()
    val solution = CaptchaSolution.ChallengeWithSolution(
      uuid = uuid,
      challenge = challenge,
      solution = solutionText
    )

    cloudCaptchaSolver.recordPendingContribution(
      challenge = challenge,
      response = solutionText,
      rawTwisterJson = rawTwisterJson,
      slide = slide
    )

    withContext(Dispatchers.Main) {
      captchaHolder.addNewSolution(solution, ttlMillis)
    }
  }

  private data class LoadedChallenge(
    val captchaInfo: Chan4CaptchaLayoutViewModel.CaptchaInfo,
    val rawTwisterJson: String?,
    val initialSlide: Int
  )

  companion object {
    private const val TAG = "Chan4CaptchaOrchestrator"
    private const val HEADLESS_CLOUD_TIMEOUT_MS = 15_000L

    fun applyTaskGuess(
      captchaInfo: Chan4CaptchaLayoutViewModel.CaptchaInfo,
      answer: String,
      collapseMatched: Boolean,
      collapsedOut: MutableSet<Int>? = null
    ) {
      captchaInfo.tasks.forEachIndexed { taskIdx, task ->
        val digit = answer.getOrNull(taskIdx)?.digitToIntOrNull()
        if (digit != null && digit in task.images.indices) {
          val updatedImages = task.images.mapIndexed { imageIdx, image ->
            image.copy(isSelected = imageIdx == digit)
          }
          captchaInfo.tasks[taskIdx] = task.copy(images = updatedImages)
          if (collapseMatched) {
            collapsedOut?.add(taskIdx)
          }
        }
      }
    }
  }
}
