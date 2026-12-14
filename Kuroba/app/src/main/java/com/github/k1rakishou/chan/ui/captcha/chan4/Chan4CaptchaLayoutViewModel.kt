package com.github.k1rakishou.chan.ui.captcha.chan4

import android.graphics.Bitmap
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.github.k1rakishou.chan.core.base.viewmodel.KurobaViewModel
import com.github.k1rakishou.chan.core.compose.AsyncUiData
import com.github.k1rakishou.chan.core.di.component.viewmodel.ViewModelComponent
import com.github.k1rakishou.chan.core.di.module.shared.ViewModelAssistedFactory
import com.github.k1rakishou.chan.core.manager.Chan4CaptchaNotifierManager
import com.github.k1rakishou.chan.core.manager.FirewallBypassManager
import com.github.k1rakishou.chan.core.manager.HapticFeedbackManager
import com.github.k1rakishou.chan.core.manager.SiteManager
import com.github.k1rakishou.chan.core.manager.WebViewTaskManager
import com.github.k1rakishou.chan.core.site.sites.chan4.Chan4
import com.github.k1rakishou.chan.core.site.sites.chan4.Chan4CaptchaSettings
import com.github.k1rakishou.chan.core.site.sites.chan4.Chan4SiteSettings
import com.github.k1rakishou.chan.core.usecase.LoadChan4CaptchaUseCase
import com.github.k1rakishou.chan.features.webview.WebViewTaskResult
import com.github.k1rakishou.chan.features.webview.task.AbstractWebViewTask
import com.github.k1rakishou.chan.features.webview.task.Chan4HCaptchaWebViewTask
import com.github.k1rakishou.chan.features.webview.task.SpurUsAntibotTask
import com.github.k1rakishou.common.ModularResult
import com.github.k1rakishou.common.StringUtils.asFormattedToken
import com.github.k1rakishou.common.errorMessageOrClassName
import com.github.k1rakishou.common.isCancellationException
import com.github.k1rakishou.core_logger.Logger
import com.github.k1rakishou.model.data.descriptor.ChanDescriptor
import com.github.k1rakishou.v2.KurobaSettings
import com.github.k1rakishou.v2.parameters.CloudCaptchaSolverConsent
import com.github.k1rakishou.v2.settings.KurobaMoshiSetting
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import javax.inject.Inject

class Chan4CaptchaLayoutViewModel(
  private val savedStateHandle: SavedStateHandle,
  private val kurobaSettings: KurobaSettings,
  private val siteManager: SiteManager,
  private val loadChan4CaptchaUseCase: LoadChan4CaptchaUseCase,
  private val hapticFeedbackManager: HapticFeedbackManager,
  private val firewallBypassManager: FirewallBypassManager,
  private val chan4CaptchaNotifierManager: Chan4CaptchaNotifierManager,
  private val webViewTaskManager: WebViewTaskManager,
  private val chan4CaptchaOrchestrator: Chan4CaptchaOrchestrator,
  private val chan4CloudCaptchaSolver: Chan4CloudCaptchaSolver,
  private val chan4CaptchaImageAligner: Chan4CaptchaImageAligner,
  private val chan4CaptchaReuseCache: Chan4CaptchaReuseCache,
  private val chan4SpamFilterDelayTracker: Chan4SpamFilterDelayTracker,
) : KurobaViewModel(), Chan4CaptchaNotifierManager.CaptchaViewModelCallbacks {

  private var activeJob: Job? = null
  private var captchaTtlUpdateJob: Job? = null
  private var cloudSolveJob: Job? = null

  private val _isCloudSolving = mutableStateOf(false)
  val isCloudSolving: State<Boolean>
    get() = _isCloudSolving

  private val _cloudGuessConfidence = mutableStateOf<Double?>(null)
  val cloudGuessConfidence: State<Double?>
    get() = _cloudGuessConfidence

  private val _collapsedTaskIndices = mutableStateOf<Set<Int>>(emptySet())
  val collapsedTaskIndices: State<Set<Int>>
    get() = _collapsedTaskIndices

  private val _legacyTextAnswer = mutableStateOf("")
  val legacyTextAnswer: State<String>
    get() = _legacyTextAnswer

  private val _legacySlideOffset = mutableIntStateOf(0)
  val legacySlideOffset: State<Int>
    get() = _legacySlideOffset

  private val _legacyCompositeBitmap = mutableStateOf<ImageBitmap?>(null)
  val legacyCompositeBitmap: State<ImageBitmap?>
    get() = _legacyCompositeBitmap

  private val _needsCloudConsentPrompt = mutableStateOf(false)
  val needsCloudConsentPrompt: State<Boolean>
    get() = _needsCloudConsentPrompt

  val chan4CaptchaSettingsJson: KurobaMoshiSetting<Chan4CaptchaSettings> by lazy {
    siteManager.bySiteDescriptorAndActive(Chan4.SITE_DESCRIPTOR)!!
      .requireSiteSettings(Chan4SiteSettings::class.java)
      .captchaSettings
  }

  private val captchaInfoCache = mutableMapOf<ChanDescriptor, CaptchaInfo>()

  private val _captchaTtlMillisFlow = MutableStateFlow(-1L)
  val captchaTtlMillisFlow: StateFlow<Long>
    get() = _captchaTtlMillisFlow.asStateFlow()

  private val _captchaInfoToShow = mutableStateOf<AsyncUiData<CaptchaInfo>>(AsyncUiData.NotInitialized)
  val captchaInfoToShow: State<AsyncUiData<CaptchaInfo>>
    get() = _captchaInfoToShow

  private val _captchaDataJson = mutableStateOf<String?>(null)
  val captchaDataJson: State<String?>
    get() = _captchaDataJson

  override fun injectDependencies(component: ViewModelComponent) {
    component.inject(this)
  }

  override suspend fun onViewModelReady() {
  }

  override fun readCurrentCaptchaInfo(): AsyncUiData<CaptchaInfo> {
    return _captchaInfoToShow.value
  }

  override fun updateCurrentCaptchaInfo(captchaInfo: AsyncUiData<CaptchaInfo>) {
    _captchaInfoToShow.value = captchaInfo
  }

  fun onCaptchaViewInitialized() {
    chan4CaptchaNotifierManager.onCaptchaViewInitialized(this)
  }

  fun onCaptchaViewDestroyed() {
    saveCurrentChallengeForReuse()

    activeJob?.cancel()
    activeJob = null

    cloudSolveJob?.cancel()
    cloudSolveJob = null
    _isCloudSolving.value = false

    captchaTtlUpdateJob?.cancel()
    captchaTtlUpdateJob = null

    _captchaTtlMillisFlow.value = -1L
    chan4CaptchaNotifierManager.onCaptchaViewDestroyed()
  }

  private fun saveCurrentChallengeForReuse() {
    val current = (_captchaInfoToShow.value as? AsyncUiData.UiData)?.data ?: return
    if (current.ttlMillis() > Chan4CaptchaReuseCache.MIN_REUSABLE_TTL_MS) {
      chan4CaptchaReuseCache.put(
        chanDescriptor = current.chanDescriptor,
        entry = Chan4CaptchaReuseCache.ReusableEntry(
          captchaInfo = current,
          rawTwisterJson = _captchaDataJson.value,
          initialCloudGuess = null,
          collapsedTaskIndices = _collapsedTaskIndices.value,
          wipTextAnswer = _legacyTextAnswer.value,
          slideOffset = _legacySlideOffset.intValue
        )
      )
    }
  }

  fun cancelCloudSolve() {
    cloudSolveJob?.cancel()
    cloudSolveJob = null
    _isCloudSolving.value = false
  }

  fun onCloudConsentDecision(enableCloudSolver: Boolean) {
    _needsCloudConsentPrompt.value = false
    val consent = if (enableCloudSolver) {
      CloudCaptchaSolverConsent.Enabled
    } else {
      CloudCaptchaSolverConsent.Disabled
    }
    kurobaSettings.application.cloudCaptchaSolverConsent.writeAsync(consent)

    if (enableCloudSolver) {
      val current = (_captchaInfoToShow.value as? AsyncUiData.UiData)?.data ?: return
      triggerCloudSolveIfEnabled(current, _captchaDataJson.value, forceConsentEnabled = true)
    }
  }

  fun toggleTaskCollapsed(taskIndex: Int) {
    val current = _collapsedTaskIndices.value
    _collapsedTaskIndices.value = if (taskIndex in current) {
      current - taskIndex
    } else {
      current + taskIndex
    }
  }

  fun updateLegacyTextAnswer(text: String) {
    _legacyTextAnswer.value = text.uppercase()
  }

  fun updateLegacySlideOffset(slide: Int) {
    val info = (_captchaInfoToShow.value as? AsyncUiData.UiData)?.data ?: return
    val clamped = slide.coerceIn(0, info.maxLegacySlide())
    _legacySlideOffset.intValue = clamped
    rebuildLegacyComposite(info, clamped)
  }

  fun autoAlignLegacyCaptchaAndSolve() {
    val info = (_captchaInfoToShow.value as? AsyncUiData.UiData)?.data ?: return
    val fg = info.legacyForegroundBitmap ?: return
    val bg = info.legacyBackgroundBitmap

    viewModelScope.launch(Dispatchers.Default) {
      val aligned = if (bg != null) {
        chan4CaptchaImageAligner.alignBackgroundSlide(fg, bg, info.legacyBackgroundWidth)
      } else {
        0
      }
      withContext(Dispatchers.Main) {
        _legacySlideOffset.intValue = aligned
        rebuildLegacyComposite(info, aligned)
        triggerCloudSolveIfEnabled(info, _captchaDataJson.value)
      }
    }
  }

  fun recordPendingContributionForSubmit(captchaInfo: CaptchaInfo, solutionText: String) {
    chan4CloudCaptchaSolver.recordPendingContribution(
      challenge = captchaInfo.challenge,
      response = solutionText,
      rawTwisterJson = _captchaDataJson.value,
      slide = _legacySlideOffset.intValue.takeIf { captchaInfo.isLegacyTextCaptcha() }
    )
    chan4CaptchaReuseCache.remove(captchaInfo.chanDescriptor)
  }

  suspend fun awaitSpamFilterDelayIfNeeded(captchaInfo: CaptchaInfo) {
    val workaroundsEnabled = kurobaSettings.application.useChan4SpamFilterWorkarounds.read()
    val delayMs = chan4SpamFilterDelayTracker.calculateSubmitDelayMs(
      captchaAcquiredAtMs = captchaInfo.startedAt,
      isNoop = captchaInfo.isNoopChallenge(),
      workaroundsEnabled = workaroundsEnabled
    )
    if (delayMs > 0L) {
      delay(delayMs)
    }
  }

  fun resetCaptchaForced(chanDescriptor: ChanDescriptor) {
    cloudSolveJob?.cancel()
    cloudSolveJob = null
    _isCloudSolving.value = false
    _cloudGuessConfidence.value = null
    _collapsedTaskIndices.value = emptySet()
    _legacyTextAnswer.value = ""
    _legacySlideOffset.intValue = 0
    _legacyCompositeBitmap.value = null

    _captchaInfoToShow.value = AsyncUiData.NotInitialized
    getCachedCaptchaInfoOrNull(chanDescriptor)?.reset()

    captchaInfoCache.remove(chanDescriptor)
    chan4CaptchaReuseCache.remove(chanDescriptor)
  }

  fun resetCaptchaIfCaptchaIsAlmostDead(chanDescriptor: ChanDescriptor) {
    val captchaTtlMillis = getCachedCaptchaInfoOrNull(chanDescriptor)?.ttlMillis() ?: 0L
    if (captchaTtlMillis <= MIN_TTL_TO_RESET_CAPTCHA) {
      resetCaptchaForced(chanDescriptor)
    }
  }

  fun requestCaptcha(
    chanDescriptor: ChanDescriptor,
    mcl: String,
    forced: Boolean,
    hCaptchaToken: String? = null
  ) {
    activeJob?.cancel()
    activeJob = null

    cloudSolveJob?.cancel()
    cloudSolveJob = null
    _isCloudSolving.value = false
    _cloudGuessConfidence.value = null

    captchaTtlUpdateJob?.cancel()
    captchaTtlUpdateJob = null

    if (!forced) {
      val reusableEntry = chan4CaptchaReuseCache.take(chanDescriptor)
      if (reusableEntry != null) {
        Logger.d(TAG, "requestCaptcha() restoring reusable challenge from cache, ttl=${reusableEntry.captchaInfo.ttlMillis()}")
        val info = reusableEntry.captchaInfo
        captchaInfoCache[chanDescriptor] = info
        _captchaDataJson.value = reusableEntry.rawTwisterJson
        _collapsedTaskIndices.value = reusableEntry.collapsedTaskIndices
        _legacyTextAnswer.value = reusableEntry.wipTextAnswer
        _legacySlideOffset.intValue = reusableEntry.slideOffset
        _cloudGuessConfidence.value = reusableEntry.initialCloudGuess?.confidence
        if (info.isLegacyTextCaptcha()) {
          rebuildLegacyComposite(info, reusableEntry.slideOffset)
        }
        _captchaInfoToShow.value = AsyncUiData.UiData(info)
        startOrRestartCaptchaTtlUpdateTask(chanDescriptor)
        if (reusableEntry.initialCloudGuess == null && !info.isFilledIn()) {
          triggerCloudSolveIfEnabled(info, reusableEntry.rawTwisterJson)
        }
        return
      }
    }

    val prevCaptchaInfo = getCachedCaptchaInfoOrNull(chanDescriptor)

    if (!forced
      && prevCaptchaInfo != null
      && prevCaptchaInfo.ttlMillis() > MIN_TTL_TO_NOT_REQUEST_NEW_CAPTCHA
    ) {
      Logger.d(TAG, "requestCaptcha() old captcha is still fine, " +
        "ttl: ${prevCaptchaInfo.ttlMillis()}, chanDescriptor=$chanDescriptor")

      _captchaInfoToShow.value = AsyncUiData.UiData(prevCaptchaInfo)
      startOrRestartCaptchaTtlUpdateTask(chanDescriptor)

      return
    }

    Logger.debug(TAG) {
      "requestCaptcha() requesting new captcha (" +
        "forced: $forced, ttl: ${prevCaptchaInfo?.ttlMillis()}, " +
        "chanDescriptor: $chanDescriptor, mcl: ${mcl.asFormattedToken()})"
    }

    _captchaTtlMillisFlow.value = -1L
    _collapsedTaskIndices.value = emptySet()
    _legacyTextAnswer.value = ""
    _legacySlideOffset.intValue = 0
    _legacyCompositeBitmap.value = null
    getCachedCaptchaInfoOrNull(chanDescriptor)?.reset()

    captchaInfoCache.remove(chanDescriptor)
    chan4CaptchaReuseCache.remove(chanDescriptor)

    activeJob = viewModelScope.launch(Dispatchers.Default) {
      _captchaInfoToShow.value = AsyncUiData.Loading

      val result = ModularResult.Try {
        if (forced) {
          firewallBypassManager.removeHostTimeCheckByChanDescriptor(chanDescriptor)
        }

        requestCaptchaInternal(
          chanDescriptor = chanDescriptor,
          ticket = chan4CaptchaSettingsJson.read().captchaTicket,
          mcl = mcl,
          hCaptchaToken = hCaptchaToken
        )
      }
      when (result) {
        is ModularResult.Error -> {
          try {
            handleCaptchaRequestError(
              chanDescriptor = chanDescriptor,
              error = result.error
            )
          } catch (error: Throwable) {
            Logger.d(TAG, "requestCaptcha() handleCaptchaRequestError: ${error.errorMessageOrClassName()}")

            if (!error.isCancellationException()) {
              _captchaInfoToShow.value = AsyncUiData.Error(error)
            }
          }
        }
        is ModularResult.Value -> {
          Logger.d(TAG, "requestCaptcha() success")

          val info = result.value
          captchaInfoCache[chanDescriptor] = info
          if (info.isLegacyTextCaptcha()) {
            _legacySlideOffset.intValue = info.initialSlideOffset
            rebuildLegacyComposite(info, info.initialSlideOffset)
          }
          _captchaInfoToShow.value = AsyncUiData.UiData(info)

          startOrRestartCaptchaTtlUpdateTask(chanDescriptor)
          checkConsentOrTriggerCloudSolve(info, _captchaDataJson.value)
        }
      }

      activeJob = null
    }
  }

  private fun rebuildLegacyComposite(info: CaptchaInfo, slide: Int) {
    val fg = info.legacyForegroundBitmap ?: return
    val composite = chan4CaptchaImageAligner.compositeCaptchaBitmap(
      foreground = fg,
      background = info.legacyBackgroundBitmap,
      slide = slide
    )
    _legacyCompositeBitmap.value = composite.asImageBitmap()
  }

  private suspend fun checkConsentOrTriggerCloudSolve(info: CaptchaInfo, rawJson: String?) {
    if (info.isNoopChallenge()) {
      return
    }
    when (kurobaSettings.application.cloudCaptchaSolverConsent.read()) {
      CloudCaptchaSolverConsent.Unset -> {
        _needsCloudConsentPrompt.value = true
      }
      CloudCaptchaSolverConsent.Enabled -> {
        triggerCloudSolveIfEnabled(info, rawJson, forceConsentEnabled = true)
      }
      CloudCaptchaSolverConsent.Disabled -> {
        // User opted out
      }
    }
  }

  fun triggerCloudSolveIfEnabled(
    info: CaptchaInfo,
    rawJson: String?,
    forceConsentEnabled: Boolean = false
  ) {
    if (info.isNoopChallenge()) {
      return
    }

    cloudSolveJob?.cancel()
    cloudSolveJob = viewModelScope.launch(Dispatchers.Default) {
      if (!forceConsentEnabled && !kurobaSettings.application.isCloudCaptchaSolverEnabled()) {
        return@launch
      }

      _isCloudSolving.value = true
      try {
        val guessResult = when {
          info.isLegacyTextCaptcha() -> {
            val fg = info.legacyForegroundBitmap ?: return@launch
            val png = chan4CaptchaImageAligner.compositeCaptchaPng(
              foreground = fg,
              background = info.legacyBackgroundBitmap,
              slide = _legacySlideOffset.intValue
            )
            chan4CloudCaptchaSolver.solveText(png)
          }
          !rawJson.isNullOrBlank() -> {
            chan4CloudCaptchaSolver.solveTasks(rawJson)
          }
          else -> return@launch
        }

        val guess = guessResult.valueOrNull() ?: return@launch
        withContext(Dispatchers.Main) {
          _cloudGuessConfidence.value = guess.confidence
          if (info.isLegacyTextCaptcha()) {
            _legacyTextAnswer.value = guess.answer.uppercase()
          } else {
            val collapsed = _collapsedTaskIndices.value.toMutableSet()
            Chan4CaptchaOrchestrator.applyTaskGuess(
              captchaInfo = info,
              answer = guess.answer,
              collapseMatched = true,
              collapsedOut = collapsed
            )
            _collapsedTaskIndices.value = collapsed
          }
        }
      } finally {
        _isCloudSolving.value = false
        cloudSolveJob = null
      }
    }
  }

  fun onCaptchaImageClicked(taskIndex: Int, imageIndex: Int) {
    val captchaInfoAsyncData = _captchaInfoToShow.value

    val captchaInfo = if (captchaInfoAsyncData !is AsyncUiData.UiData) {
      return
    } else {
      captchaInfoAsyncData.data
    }

    val task = captchaInfo.tasks.getOrNull(taskIndex) ?: return

    val updatedImages = task.images
      .mapIndexed { index, image ->
        if (index == imageIndex) {
          image.copy(isSelected = !image.isSelected)
        } else {
          image.copy(isSelected = false)
        }
      }

    captchaInfo.tasks[taskIndex] = task.copy(images = updatedImages)
    hapticFeedbackManager.tap()
  }

  private fun startOrRestartCaptchaTtlUpdateTask(chanDescriptor: ChanDescriptor) {
    captchaTtlUpdateJob?.cancel()
    captchaTtlUpdateJob = viewModelScope.launch(Dispatchers.Main) {
      while (isActive) {
        val captchaInfoAsyncData = _captchaInfoToShow.value

        val captchaInfo = if (captchaInfoAsyncData !is AsyncUiData.UiData) {
          resetCaptchaForced(chanDescriptor)
          break
        } else {
          captchaInfoAsyncData.data
        }

        val captchaTtlMillis = captchaInfo.ttlMillis().coerceAtLeast(0L)
        _captchaTtlMillisFlow.value = captchaTtlMillis

        if (captchaTtlMillis <= 0) {
          break
        }

        delay(1000L)
      }

      captchaTtlUpdateJob = null
    }
  }

  private suspend fun requestCaptchaInternal(
    chanDescriptor: ChanDescriptor,
    ticket: String?,
    mcl: String,
    hCaptchaToken: String? = null
  ): CaptchaInfo {
    _captchaDataJson.value = null

    val (captchaInfoRaw, captchaInfoRawString) = getCachedCaptchaOrLoadFresh(
      chanDescriptor = chanDescriptor,
      ticket = ticket,
      mcl = mcl,
      hCaptchaToken = hCaptchaToken
    )

    _captchaDataJson.value = captchaInfoRawString.takeIf { it.isNotBlank() }
    val now = System.currentTimeMillis()

    if (captchaInfoRaw.pcdMsg != null) {
      if (captchaInfoRaw.pcd == null) {
        throw UnknownCaptchaError(captchaInfoRaw.pcdMsg)
      }

      val cooldownMs = captchaInfoRaw.pcd.times(1000L)

      when (chanDescriptor) {
        is ChanDescriptor.CompositeCatalogDescriptor -> {
          error("Cannot use CompositeCatalogDescriptor here")
        }
        is ChanDescriptor.CatalogDescriptor -> {
          Logger.debug(TAG) {
            "requestCaptchaInternal($chanDescriptor) new thread creation rate limited! cooldownMs=$cooldownMs"
          }

          throw CaptchaThreadRateLimitError(
            cooldownEndTimeMs = now + cooldownMs,
            cooldownMs = cooldownMs
          )
        }
        is ChanDescriptor.ThreadDescriptor -> {
          Logger.debug(TAG) {
            "requestCaptchaInternal($chanDescriptor) new post creation rate limited! cooldownMs=$cooldownMs"
          }

          throw CaptchaPostRateLimitError(
            cooldownEndTimeMs = now + cooldownMs,
            cooldownMs = cooldownMs
          )
        }
      }
    }

    val captchaError = captchaInfoRaw.err
    if (captchaError != null) {
      when {
        // TODO: add errors when trying to create a post/thread without the ticket
        captchaError.contains(RATE_LIMIT_ERROR_MSG, ignoreCase = true) -> {
          val cooldownMs = captchaInfoRaw.cooldown?.times(1000L)
            ?: DEFAULT_COOLDOWN_MS

          Logger.d(TAG, "requestCaptchaInternal($chanDescriptor) rate limited! cooldownMs=$cooldownMs")
          throw CaptchaGenericRateLimitError(
            cooldownEndTimeMs = now + cooldownMs,
            cooldownMs = cooldownMs
          )
        }
        else -> {
          // Some unknown captcha error
          Logger.error(TAG) { "captchaError: '${captchaError}', captchaInfoRawString: '${captchaInfoRawString}'" }
          throw UnknownCaptchaError("Captcha error: '${captchaError}'")
        }
      }
    }

    val (parsedInfo, _) = chan4CaptchaOrchestrator.parseCaptchaInfo(
      chanDescriptor = chanDescriptor,
      captchaInfoRaw = captchaInfoRaw
    )
    return parsedInfo
  }

  suspend fun handleCaptchaRequestError(
    chanDescriptor: ChanDescriptor,
    error: Throwable
  ) {
    Logger.e(TAG, "requestCaptcha()", error)

    if (!error.isCancellationException()) {
      _captchaInfoToShow.value = AsyncUiData.Error(error)
    }

    if (error is CaptchaCooldownError) {
      Logger.debug(TAG) {
        "requestCaptcha() error is CaptchaCooldownError, starting the waiter for ${chanDescriptor}"
      }
      chan4CaptchaNotifierManager.start(chanDescriptor, error.cooldownEndTimeMs)

      if (!chan4CaptchaNotifierManager.wait()) {
        Logger.debug(TAG) {
          "requestCaptcha() chan4CaptchaNotifierManager.wait() was canceled for ${chanDescriptor}"
        }

        return
      }

      withContext(Dispatchers.Main) {
        requestCaptcha(chanDescriptor = chanDescriptor, mcl = "", forced = true)
      }

      return
    }

    if (error is LoadChan4CaptchaUseCase.AntibotCheckDetected) {
      Logger.debug(TAG) { "requestCaptcha() error is AntibotCheckDetected, loading WebView" }

      val document = Jsoup.parseBodyFragment(error.htmlToLoad)
      val challengeUrl = document.select("script#_mcl").attr("src").toHttpUrl()

      val taskResult = webViewTaskManager.performWebViewTask(
        SpurUsAntibotTask(
          headerTitleText = "SpurUsAntibot",
          loadableUrl = AbstractWebViewTask.Loadable.Url(challengeUrl),
          invokerWaiter = CompletableDeferred<WebViewTaskResult>()
        )
      )

      if (taskResult is WebViewTaskResult.Result) {
        _captchaInfoToShow.value = AsyncUiData.Loading

        val mcl = taskResult.rawCookies as String
        Logger.debug(TAG) {
          "Got SpurUsAntibot mcl (wtf is even this shit?): '${mcl.asFormattedToken()}'. Retrying captcha."
        }

        withContext(Dispatchers.Main) {
          requestCaptcha(chanDescriptor = chanDescriptor, mcl = mcl, forced = true)
        }

        return
      }

      Logger.error(TAG, error) { "Failed to pass SpurUsAntibot, taskResult: ${taskResult}" }
      _captchaInfoToShow.value = AsyncUiData.Error(UnknownCaptchaError("Failed to pass SpurUsAntibot"))
      return
    }

    if (error is LoadChan4CaptchaUseCase.HCaptchaBlockDetected) {
      Logger.debug(TAG) { "requestCaptcha() error is HCaptchaBlockDetected, launching Chan4HCaptchaWebViewTask" }

      val taskResult = webViewTaskManager.performWebViewTask(
        Chan4HCaptchaWebViewTask(
          siteKey = error.siteKey,
          invokerWaiter = CompletableDeferred()
        )
      )

      if (taskResult is WebViewTaskResult.Result) {
        val hCaptchaToken = taskResult.rawCookies as? String
        if (!hCaptchaToken.isNullOrBlank()) {
          _captchaInfoToShow.value = AsyncUiData.Loading
          withContext(Dispatchers.Main) {
            requestCaptcha(
              chanDescriptor = chanDescriptor,
              mcl = "",
              forced = true,
              hCaptchaToken = hCaptchaToken
            )
          }
          return
        }
      }

      Logger.error(TAG, error) { "Failed to pass 4chan hCaptcha (mpcd), taskResult: $taskResult" }
      _captchaInfoToShow.value = AsyncUiData.Error(UnknownCaptchaError("Failed to pass 4chan hCaptcha verification"))
    }
  }

  private suspend fun getCachedCaptchaOrLoadFresh(
    chanDescriptor: ChanDescriptor,
    ticket: String?,
    mcl: String,
    hCaptchaToken: String? = null
  ): Pair<LoadChan4CaptchaUseCase.CaptchaInfoRaw, String> {
    Logger.debug(TAG) {
      "getCachedCaptchaOrLoadFresh(${chanDescriptor}, ${ticket.asFormattedToken()}) requesting fresh captcha"
    }

    val captchaResult = loadChan4CaptchaUseCase.await(
      chanDescriptor = chanDescriptor,
      ticket = ticket,
      mcl = mcl,
      hCaptchaToken = hCaptchaToken
    ).unwrap()

    val captchaInfoRaw = captchaResult.captchaInfoRaw
    val captchaInfoRawString = captchaResult.captchaInfoRawString

    return captchaInfoRaw to captchaInfoRawString
  }

  private fun getCachedCaptchaInfoOrNull(chanDescriptor: ChanDescriptor): CaptchaInfo? {
    val captchaInfo = captchaInfoCache[chanDescriptor]
    if (captchaInfo == null) {
      return null
    }

    if (captchaInfo.ttlMillis() < 0L) {
      captchaInfoCache.remove(chanDescriptor)
      return null
    }

    return captchaInfo
  }

  class CaptchaInfo(
    val chanDescriptor: ChanDescriptor,
    val challenge: String,
    val startedAt: Long,
    val ttlSeconds: Int,
    newTasks: List<Task>,
    val legacyForegroundBitmap: Bitmap? = null,
    val legacyBackgroundBitmap: Bitmap? = null,
    val legacyBackgroundWidth: Int? = null,
    val initialSlideOffset: Int = 0
  ) {
    val tasks = mutableStateListOf<Task>()

    init {
      tasks.clear()
      tasks.addAll(newTasks)
    }

    fun isLegacyTextCaptcha(): Boolean {
      return tasks.isEmpty() && legacyForegroundBitmap != null
    }

    fun maxLegacySlide(): Int {
      val fg = legacyForegroundBitmap ?: return 0
      val bgW = legacyBackgroundWidth ?: legacyBackgroundBitmap?.width ?: fg.width
      return kotlin.math.abs(bgW - fg.width)
    }

    fun reset() {
      tasks.forEachIndexed { index, task ->
        tasks[index] = task.copy(images = task.images.map { image -> image.copy(isSelected = false) })
      }
    }

    fun ttlMillis(): Long {
      val ttlMillis = ttlSeconds * 1000L

      return ttlMillis - (System.currentTimeMillis() - startedAt)
    }

    fun isNoopChallenge(): Boolean {
      return challenge.equals(NOOP_CHALLENGE, ignoreCase = true)
    }

    fun isFilledIn(legacyAnswer: String = ""): Boolean {
      if (isLegacyTextCaptcha()) {
        return legacyAnswer.trim().isNotEmpty()
      }

      if (tasks.isEmpty()) {
        return true
      }

      return tasks.all { task ->
        task.images.any { image -> image.isSelected }
      }
    }

    fun solution(legacyAnswer: String = ""): String {
      if (isLegacyTextCaptcha()) {
        return legacyAnswer.trim()
      }

      return buildString {
        tasks.forEach { task ->
          for ((imageIndex, image) in task.images.withIndex()) {
            if (image.isSelected) {
              append(imageIndex)
              break
            }
          }
        }
      }
    }

    data class Task(
      val title: Chan4CaptchaTitleFormatter.Title?,
      val hasWideImages: Boolean,
      val images: List<TaskImage>
    ) {
      fun drawFakeSliderAndNextButton(): Boolean {
        if (title is Chan4CaptchaTitleFormatter.Title.Image) {
          return true
        }

        if (title is Chan4CaptchaTitleFormatter.Title.TextWithImage) {
          return title.annotated.text.contains("not like the others", ignoreCase = true)
        }

        return false
      }
    }

    data class TaskImage(
      val imageBitmap: ImageBitmap,
      val isSelected: Boolean
    )

  }

  interface CaptchaCooldownError {
    val cooldownEndTimeMs: Long
    val cooldownMs: Long
  }

  class CaptchaGenericRateLimitError(
    override val cooldownEndTimeMs: Long,
    override val cooldownMs: Long
  ) :
    Exception("4chan captcha rate-limit detected!\nCaptcha will be reloaded automatically in ${cooldownMs / 1000L}s"),
    CaptchaCooldownError

  class CaptchaThreadRateLimitError(
    override val cooldownEndTimeMs: Long,
    override val cooldownMs: Long
  ) :
    Exception("4chan captcha rate-limit detected!\nPlease wait ${cooldownMs / 1000L} seconds before making a thread."),
    CaptchaCooldownError

  class CaptchaPostRateLimitError(
    override val cooldownEndTimeMs: Long,
    override val cooldownMs: Long
  ) :
    Exception("4chan captcha rate-limit detected!\nPlease wait ${cooldownMs / 1000L} seconds before making a post."),
    CaptchaCooldownError

  class UnknownCaptchaError(message: String) : java.lang.Exception(message)

  class ViewModelFactory @Inject constructor(
    private val kurobaSettings: KurobaSettings,
    private val siteManager: SiteManager,
    private val loadChan4CaptchaUseCase: LoadChan4CaptchaUseCase,
    private val hapticFeedbackManager: HapticFeedbackManager,
    private val firewallBypassManager: FirewallBypassManager,
    private val chan4CaptchaNotifierManager: Chan4CaptchaNotifierManager,
    private val webViewTaskManager: WebViewTaskManager,
    private val chan4CaptchaOrchestrator: Chan4CaptchaOrchestrator,
    private val chan4CloudCaptchaSolver: Chan4CloudCaptchaSolver,
    private val chan4CaptchaImageAligner: Chan4CaptchaImageAligner,
    private val chan4CaptchaReuseCache: Chan4CaptchaReuseCache,
    private val chan4SpamFilterDelayTracker: Chan4SpamFilterDelayTracker,
  ) : ViewModelAssistedFactory<Chan4CaptchaLayoutViewModel> {
    override fun create(handle: SavedStateHandle): Chan4CaptchaLayoutViewModel {
      return Chan4CaptchaLayoutViewModel(
        savedStateHandle = handle,
        kurobaSettings = kurobaSettings,
        siteManager = siteManager,
        loadChan4CaptchaUseCase = loadChan4CaptchaUseCase,
        hapticFeedbackManager = hapticFeedbackManager,
        firewallBypassManager = firewallBypassManager,
        chan4CaptchaNotifierManager = chan4CaptchaNotifierManager,
        webViewTaskManager = webViewTaskManager,
        chan4CaptchaOrchestrator = chan4CaptchaOrchestrator,
        chan4CloudCaptchaSolver = chan4CloudCaptchaSolver,
        chan4CaptchaImageAligner = chan4CaptchaImageAligner,
        chan4CaptchaReuseCache = chan4CaptchaReuseCache,
        chan4SpamFilterDelayTracker = chan4SpamFilterDelayTracker
      )
    }
  }

  companion object {
    private const val TAG = "Chan4CaptchaLayoutViewModel"
    private const val RATE_LIMIT_ERROR_MSG = "You have to wait a while before doing this again"
    private const val DEFAULT_COOLDOWN_MS = 5000L

    private const val MIN_TTL_TO_NOT_REQUEST_NEW_CAPTCHA = 25_000L // 25 seconds
    private const val MIN_TTL_TO_RESET_CAPTCHA = 5_000L // 5 seconds

    const val NOOP_CHALLENGE = "noop"
  }

}