package com.github.k1rakishou.chan.ui.captcha.chan4

import com.github.k1rakishou.common.ModularResult
import com.github.k1rakishou.common.errorMessageOrClassName
import com.github.k1rakishou.common.suspendCall
import com.github.k1rakishou.core_logger.Logger
import com.github.k1rakishou.v2.ApplicationSettings
import com.github.k1rakishou.v2.KurobaSettings
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * HTTP client for Chance's cloud captcha solver protocol (`/solve2` for multi-task image-selection
 * captchas, `/solve` for legacy text+slider PNGs, and opt-in `/json.php` contribution).
 *
 * Uses an isolated [OkHttpClient] with [CookieJar.NO_COOKIES] so 4chan pass tokens and Cloudflare
 * cookies are never sent to the captcha solver server.
 */
class Chan4CloudCaptchaSolver(
  private val kurobaSettings: KurobaSettings,
  baseOkHttpClient: OkHttpClient
) {
  private val solverClient: OkHttpClient = baseOkHttpClient.newBuilder()
    .cookieJar(CookieJar.NO_COOKIES)
    .connectTimeout(SOLVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .readTimeout(SOLVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .writeTimeout(SOLVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .callTimeout(SOLVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .build()

  private val pendingContributions = ConcurrentHashMap<String, PendingContribution>()

  data class CloudCaptchaGuess(
    val answer: String,
    val confidence: Double,
    val ip: String?
  ) {
    val isConfident: Boolean
      get() = confidence >= CONFIDENT_THRESHOLD
  }

  data class PendingContribution(
    val challenge: String,
    val response: String,
    val rawTwisterJson: String,
    val slide: Int?
  )

  fun recordPendingContribution(
    challenge: String,
    response: String,
    rawTwisterJson: String?,
    slide: Int?
  ) {
    if (challenge.isBlank() || challenge.equals(Chan4CaptchaLayoutViewModel.NOOP_CHALLENGE, ignoreCase = true)) {
      return
    }
    if (rawTwisterJson.isNullOrBlank()) {
      return
    }

    pendingContributions[challenge] = PendingContribution(
      challenge = challenge,
      response = response,
      rawTwisterJson = rawTwisterJson,
      slide = slide
    )
  }

  suspend fun contributeIfEnabledForChallenge(challenge: String) {
    val pending = pendingContributions.remove(challenge) ?: return
    if (!kurobaSettings.application.contributeCaptchas.read()) {
      return
    }

    contributeSolution(
      response = pending.response,
      rawTwisterJson = pending.rawTwisterJson,
      slide = pending.slide
    )
  }

  fun clearPendingContribution(challenge: String) {
    pendingContributions.remove(challenge)
  }

  suspend fun solveTasks(rawTwisterJson: String): ModularResult<CloudCaptchaGuess> {
    return ModularResult.Try {
      val baseUrl = resolveBaseUrl()
      val payload = """{"challenge":$rawTwisterJson}""".toByteArray(Charsets.UTF_8)
      postSolveRequest(
        endpointUrl = "$baseUrl/solve2",
        payload = payload,
        contentType = JSON_MEDIA_TYPE
      )
    }
  }

  suspend fun solveText(compositedPngBytes: ByteArray): ModularResult<CloudCaptchaGuess> {
    return ModularResult.Try {
      val baseUrl = resolveBaseUrl()
      postSolveRequest(
        endpointUrl = "$baseUrl/solve",
        payload = compositedPngBytes,
        contentType = PNG_MEDIA_TYPE
      )
    }
  }

  suspend fun contributeSolution(
    response: String,
    rawTwisterJson: String,
    slide: Int?
  ): ModularResult<Unit> {
    return ModularResult.Try {
      val baseUrl = resolveBaseUrl()
      val jsonBody = buildString {
        append("""{"challenge":""")
        append(rawTwisterJson)
        append(""","slide":""")
        append(slide?.toString() ?: "null")
        append("}")
      }

      // Validate that we constructed well-formed JSON before uploading
      JSONObject(jsonBody)

      val multipart = MultipartBody.Builder()
        .setType(MultipartBody.FORM)
        .addFormDataPart("text", response)
        .addFormDataPart("json", jsonBody)
        .build()

      val request = Request.Builder()
        .url("$baseUrl/json.php")
        .post(multipart)
        .build()

      solverClient.suspendCall(request).use { httpResponse ->
        Logger.debug(TAG) {
          "contributeSolution() status=${httpResponse.code}"
        }
      }
    }.onError { error ->
      Logger.debug(TAG) { "contributeSolution() failed: ${error.errorMessageOrClassName()}" }
    }
  }

  private suspend fun postSolveRequest(
    endpointUrl: String,
    payload: ByteArray,
    contentType: okhttp3.MediaType
  ): CloudCaptchaGuess {
    val request = Request.Builder()
      .url(endpointUrl)
      .post(payload.toRequestBody(contentType))
      .build()

    solverClient.suspendCall(request).use { response ->
      if (!response.isSuccessful) {
        throw IOException("Cloud captcha solver returned HTTP ${response.code}")
      }

      val answer = response.body.string().trim()
      if (answer.isEmpty() || answer.length > MAX_SOLVER_ANSWER_LENGTH) {
        throw IOException("Unexpected cloud solver response (length=${answer.length})")
      }

      val confidence = response.header(HEADER_CONFIDENCE)?.toDoubleOrNull() ?: 0.0
      val ip = response.header(HEADER_FORWARDED_FOR)

      Logger.debug(TAG) {
        "postSolveRequest($endpointUrl) success: len=${answer.length}, confidence=$confidence"
      }

      return CloudCaptchaGuess(
        answer = answer,
        confidence = confidence,
        ip = ip
      )
    }
  }

  private suspend fun resolveBaseUrl(): String {
    val configured = kurobaSettings.application.cloudCaptchaSolverBaseUrl.read().trim()
    val raw = configured.ifBlank { ApplicationSettings.DEFAULT_CLOUD_CAPTCHA_SOLVER_URL }
    return raw.trimEnd('/')
  }

  companion object {
    private const val TAG = "Chan4CloudCaptchaSolver"
    private const val SOLVER_TIMEOUT_SECONDS = 8L
    private const val MAX_SOLVER_ANSWER_LENGTH = 10
    private const val CONFIDENT_THRESHOLD = 1.0

    const val HEADER_CONFIDENCE = "Chance-Confidence"
    const val HEADER_FORWARDED_FOR = "Chance-X-Forwarded-For"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val PNG_MEDIA_TYPE = "image/png".toMediaType()
  }
}
