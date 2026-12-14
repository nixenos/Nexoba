package com.github.k1rakishou.chan.features.webview.task

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.github.k1rakishou.chan.features.webview.WebViewTaskException
import com.github.k1rakishou.chan.features.webview.WebViewTaskResult
import com.github.k1rakishou.chan.features.webview.client.AbstractWebViewClient
import kotlinx.coroutines.CompletableDeferred
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Interactive WebView task for solving 4chan's `mpcd == true` hCaptcha block (ported from Chance's
 * `lib/services/hcaptcha.dart`). Renders the hCaptcha widget on `https://sys.4chan.org/robots.txt`
 * and resolves with the `ticket_resp` token.
 */
class Chan4HCaptchaWebViewTask(
  private val siteKey: String,
  headerTitleText: String? = "4chan hCaptcha",
  invokerWaiter: CompletableDeferred<WebViewTaskResult>
) : AbstractWebViewTask(
  headerTitleText = headerTitleText,
  loadable = Loadable.Url(HCAPTCHA_HOST_URL.toHttpUrl()),
  headlessMaxTime = 0L,
  invisibleMaxTime = 0L,
  invokerWaiter = invokerWaiter
) {

  override val tag: String = TAG
  override val uniqueTask: Boolean = true

  override fun createWebClient(): AbstractWebViewClient {
    return Chan4HCaptchaWebViewClient(
      webViewClientResultWaiter = this@Chan4HCaptchaWebViewTask.webViewClientResultWaiter
    )
  }

  override suspend fun init(webView: WebView) {
    super.init(webView)

    webView.addJavascriptInterface(object {
      @JavascriptInterface
      fun onHCaptchaSolved(token: String) {
        if (token.isNotBlank()) {
          finishWithResult(WebViewTaskResult.Result(token))
        }
      }

      @JavascriptInterface
      fun onHCaptchaError(error: String) {
        finishWithResult(WebViewTaskResult.Error(WebViewTaskException(error)))
      }
    }, "AndroidHCaptcha")
  }

  override suspend fun startTask(webView: WebView) {
    val safeSiteKey = siteKey.replace("\"", "").replace("'", "")
    val html = HTML_TEMPLATE.replace("{{SITE_KEY}}", safeSiteKey)

    webView.loadDataWithBaseURL(
      HCAPTCHA_HOST_URL,
      html,
      "text/html",
      "UTF-8",
      null
    )
  }

  override suspend fun handleResult(taskResult: WebViewTaskResult) {
    // Result is consumed directly by the invoker via invokerWaiter.
  }

  private class Chan4HCaptchaWebViewClient(
    webViewClientResultWaiter: CompletableDeferred<WebViewTaskResult>
  ) : AbstractWebViewClient(webViewClientResultWaiter)

  companion object {
    private const val TAG = "Chan4HCaptchaWebViewTask"
    const val HCAPTCHA_HOST_URL = "https://sys.4chan.org/robots.txt"
    const val DEFAULT_CHAN4_HCAPTCHA_SITE_KEY = "62740c70-e186-4f6a-a1d4-c30574d1b12e"

    private val HTML_TEMPLATE = """
      <!DOCTYPE html>
      <html>
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <style>
          body {
            margin: 0;
            padding: 24px 12px;
            display: flex;
            justify-content: center;
            align-items: center;
            min-height: 60vh;
            background: #121212;
          }
        </style>
      </head>
      <body>
        <div id="t-tc-cnt"></div>
        <script>
          window.pcd_c_loaded = function() {
            try {
              window.hcaptcha.render("t-tc-cnt", {
                sitekey: "{{SITE_KEY}}",
                callback: "pcd_c_done"
              });
            } catch (e) {
              if (window.AndroidHCaptcha) {
                window.AndroidHCaptcha.onHCaptchaError(String(e));
              }
            }
          };
          window.pcd_c_done = function(token) {
            if (window.AndroidHCaptcha) {
              window.AndroidHCaptcha.onHCaptchaSolved(String(token));
            }
          };
          (function() {
            var script = document.createElement("script");
            script.src = "https://js.hcaptcha.com/1/api.js?onload=pcd_c_loaded&render=explicit&recaptchacompat=off";
            script.onerror = function() {
              if (window.AndroidHCaptcha) {
                window.AndroidHCaptcha.onHCaptchaError("Failed to load hCaptcha script");
              }
            };
            document.head.appendChild(script);
          })();
        </script>
      </body>
      </html>
    """.trimIndent()
  }
}
