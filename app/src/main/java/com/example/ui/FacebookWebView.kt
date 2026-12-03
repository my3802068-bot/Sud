package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONTokener

private const val MOBILE_CHROME_UA =
  "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"

private class NushaWebBridge(
  private val onLoginIdentifier: (String) -> Unit,
) {
  @JavascriptInterface
  fun onLoginInputSubmitted(value: String?) {
    if (!value.isNullOrBlank()) {
      onLoginIdentifier(value)
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FacebookWebView(
  modifier: Modifier = Modifier,
  onWebViewReady: (WebView) -> Unit,
  onPageStarted: (url: String?, canGoBack: Boolean) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onPageFinished: (
    url: String?,
    canGoBack: Boolean,
    hasLoginCookie: Boolean,
    extractedUserName: String?,
  ) -> Unit,
  onLoginIdentifierCaptured: (String) -> Unit,
  onReceivedError: (String?) -> Unit,
  onRendererCrash: () -> Unit,
) {
  val context = LocalContext.current
  var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val currentOnPageStarted by rememberUpdatedState(onPageStarted)
  val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
  val currentOnPageFinished by rememberUpdatedState(onPageFinished)
  val currentOnLoginIdentifierCaptured by rememberUpdatedState(onLoginIdentifierCaptured)
  val currentOnReceivedError by rememberUpdatedState(onReceivedError)
  val currentOnRendererCrash by rememberUpdatedState(onRendererCrash)

  val fileChooserLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
      val callback = filePathCallback
      filePathCallback = null
      if (callback != null) {
        if (uris.isNotEmpty()) {
          callback.onReceiveValue(uris.toTypedArray())
        } else {
          callback.onReceiveValue(null)
        }
      }
    }

  val webView = remember {
    WebView(context).apply {
      layoutParams =
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
      setBackgroundColor(Color.parseColor("#0A0A0C"))
      isFocusable = true
      isFocusableInTouchMode = true

      settings.apply {
        javaScriptEnabled = true
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(false)
        domStorageEnabled = true
        databaseEnabled = true
        loadsImagesAutomatically = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        cacheMode = WebSettings.LOAD_DEFAULT
        mediaPlaybackRequiresUserGesture = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        allowFileAccess = false
        allowContentAccess = true

        val mobileUa =
          userAgentString
            .orEmpty()
            .replace("; wv)", ")")
            .replace("; wv", "")
            .replace("Version/4.0 ", "")
            .trim()
            .ifEmpty { MOBILE_CHROME_UA }
        userAgentString = mobileUa
      }

      val cookieManager = CookieManager.getInstance()
      cookieManager.setAcceptCookie(true)
      cookieManager.setAcceptThirdPartyCookies(this, true)

      addJavascriptInterface(
        NushaWebBridge { value -> post { currentOnLoginIdentifierCaptured(value) } },
        "NushaBridge",
      )

      webViewClient =
        object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val uri = request?.url ?: return false
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()

            if (scheme == "http" || scheme == "https") {
              val isInAppHost =
                host == "facebook.com" ||
                  host.endsWith(".facebook.com") ||
                  host == "fb.com" ||
                  host.endsWith(".fb.com") ||
                  host == "messenger.com" ||
                  host.endsWith(".messenger.com") ||
                  host == "fbcdn.net" ||
                  host.endsWith(".fbcdn.net") ||
                  host == "fbsbx.com" ||
                  host.endsWith(".fbsbx.com") ||
                  host == "accounts.google.com"

              return if (isInAppHost) {
                false
              } else {
                try {
                  context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {
                  // Ignore if no external browser handles it
                }
                true
              }
            }

            if (scheme == "intent" || scheme == "tel" || scheme == "mailto") {
              try {
                val intent =
                  if (scheme == "intent") {
                    Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                  } else {
                    Intent(Intent.ACTION_VIEW, uri)
                  }
                context.startActivity(intent)
              } catch (_: Exception) {
                // Prevent crash on unhandled deep links
              }
              return true
            }

            return true
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            currentOnPageStarted(url, view?.canGoBack() ?: false)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            val web = view ?: return
            CookieManager.getInstance().flush()
            val hasCookie = hasFacebookSessionCookie()

            web.evaluateJavascript(FACEBOOK_IDENTITY_SCRIPT) { rawResult ->
              val decodedName = decodeJsString(rawResult)
              currentOnPageFinished(
                url,
                web.canGoBack(),
                hasCookie,
                decodedName,
              )
            }
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
              currentOnReceivedError(error?.description?.toString())
            }
          }

          override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
          ) {
            super.onReceivedHttpError(view, request, errorResponse)
            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 500) {
              currentOnReceivedError("HTTP ${errorResponse?.statusCode}")
            }
          }

          override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?,
          ) {
            handler?.cancel()
            currentOnReceivedError("SSL security error")
          }

          override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
          ): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              view?.post { currentOnRendererCrash() }
              return true
            }
            return false
          }
        }

      webChromeClient =
        object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            currentOnProgressChanged(newProgress)
          }

          override fun onShowFileChooser(
            webView: WebView?,
            filePathCallbackParam: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?,
          ): Boolean {
            filePathCallback?.onReceiveValue(null)
            filePathCallback = filePathCallbackParam
            val mimeTypes =
              fileChooserParams
                ?.acceptTypes
                ?.filter { it.isNotBlank() }
                ?.toTypedArray()
                ?.takeIf { it.isNotEmpty() }
                ?: arrayOf("image/*", "video/*")

            return try {
              fileChooserLauncher.launch(mimeTypes)
              true
            } catch (_: Exception) {
              filePathCallback?.onReceiveValue(null)
              filePathCallback = null
              false
            }
          }
        }
    }
  }

  DisposableEffect(webView) {
    webView.onResume()
    webView.resumeTimers()
    onWebViewReady(webView)
    onDispose {
      filePathCallback?.onReceiveValue(null)
      filePathCallback = null
      webView.stopLoading()
      (webView.parent as? ViewGroup)?.removeView(webView)
      webView.destroy()
    }
  }

  AndroidView(
    factory = {
      webView.apply {
        post {
          if (url == null) {
            loadUrl(FACEBOOK_HOME_URL)
          }
        }
      }
    },
    update = { view ->
      if (
        view.layoutParams == null ||
        view.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT ||
        view.layoutParams.height != ViewGroup.LayoutParams.MATCH_PARENT
      ) {
        view.layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
      }
    },
    modifier = modifier,
  )
}

fun hasFacebookSessionCookie(): Boolean {
  val cookieManager = CookieManager.getInstance()
  val cookies =
    listOf(
        cookieManager.getCookie("https://www.facebook.com"),
        cookieManager.getCookie("https://m.facebook.com"),
        cookieManager.getCookie("https://mbasic.facebook.com"),
        cookieManager.getCookie("https://facebook.com"),
      )
      .filterNotNull()
      .joinToString("; ")

  val match = Regex("""(?:^|;\s*)c_user=([^;]+)""").find(cookies)
  val userId = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
  return userId.isNotEmpty() && userId != "0"
}

fun clearAllFacebookWebData(webView: WebView, onCleared: () -> Unit) {
  webView.stopLoading()
  webView.clearCache(true)
  webView.clearHistory()
  webView.clearFormData()
  WebStorage.getInstance().deleteAllData()

  val cookieManager = CookieManager.getInstance()
  cookieManager.removeAllCookies {
    cookieManager.flush()
    webView.post {
      webView.loadUrl(FACEBOOK_HOME_URL)
      onCleared()
    }
  }
}

private fun decodeJsString(raw: String?): String? {
  if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return null
  return try {
    val parsed = JSONTokener(raw).nextValue()
    (parsed as? String)?.trim()?.takeIf { it.isNotEmpty() }
  } catch (_: Exception) {
    raw.trim().removeSurrounding("\"").takeIf { it.isNotEmpty() }
  }
}

private val FACEBOOK_IDENTITY_SCRIPT =
  """
  (function() {
    try {
      var emailInput = document.querySelector('input[name="email"], input#m_login_email');
      if (emailInput && !emailInput.dataset.nushaBound) {
        emailInput.dataset.nushaBound = '1';
        var capture = function() {
          if (window.NushaBridge && emailInput.value) {
            window.NushaBridge.onLoginInputSubmitted(emailInput.value);
          }
        };
        emailInput.addEventListener('change', capture);
        emailInput.addEventListener('blur', capture);
        var form = emailInput.closest('form');
        if (form) {
          form.addEventListener('submit', capture);
        }
      }

      var scripts = document.querySelectorAll('script');
      for (var i = 0; i < scripts.length; i++) {
        var txt = scripts[i].textContent || '';
        if (txt.indexOf('CurrentUserInitialData') !== -1 || txt.indexOf('"NAME":"') !== -1) {
          var m = txt.match(/"CurrentUserInitialData"[\s\S]{0,400}?"NAME"\s*:\s*"([^"]+)"/);
          if (m && m[1]) {
            var decoded = JSON.parse('"' + m[1] + '"');
            if (decoded && decoded.length > 1) return decoded;
          }
          var m2 = txt.match(/"NAME"\s*:\s*"([^"]+)"[\s\S]{0,160}?"USER_ID"\s*:\s*"(\d+)"/);
          if (m2 && m2[1] && m2[2] && m2[2] !== '0') {
            var decoded2 = JSON.parse('"' + m2[1] + '"');
            if (decoded2 && decoded2.length > 1) return decoded2;
          }
        }
      }

      var selectors = [
        'a[aria-label*="Profile"]',
        'div[role="navigation"] a[href*="/profile.php"]',
        '[data-sigil="MProfilePic"]',
        'a[href*="/me/"]'
      ];
      for (var j = 0; j < selectors.length; j++) {
        var el = document.querySelector(selectors[j]);
        if (el) {
          var label = el.getAttribute('aria-label') || el.getAttribute('alt') || el.textContent;
          if (label) {
            label = label.replace(/,?\s*Profile\s*$/i, '').trim();
            if (label.length > 1 && label.length < 60) return label;
          }
        }
      }
      return null;
    } catch (e) {
      return null;
    }
  })();
  """
    .trimIndent()
