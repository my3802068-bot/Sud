package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import org.json.JSONTokener

private const val FALLBACK_MOBILE_UA =
  "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val WEBVIEW_PREFS = "nusha_webview_prefs"
private const val KEY_LAST_UA = "last_ua_signature"
private const val WEBVIEW_TAG = "FacebookWebView"

/**
 * Uses the device's actual WebView Chromium version while stripping the embedded WebView marker
 * ("; wv" and "Version/X.X") so User-Agent matches Sec-CH-UA client-hint headers sent by Chromium.
 * Validates the final string before returning it so unexpected OEM strings fall back safely.
 */
private fun buildChromeCompatibleUserAgent(context: Context): String {
  return try {
    val cleaned =
      WebSettings.getDefaultUserAgent(context)
        .replace("; wv)", ")")
        .replace("; wv;", ";")
        .replace(Regex("""\bVersion/\d+(?:\.\d+)*\s*"""), "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
    if (cleaned.contains("Mozilla/5.0") &&
      cleaned.contains("Android") &&
      cleaned.contains("Chrome/")
    ) {
      cleaned
    } else {
      FALLBACK_MOBILE_UA
    }
  } catch (_: Exception) {
    FALLBACK_MOBILE_UA
  }
}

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
  val lifecycleOwner = LocalLifecycleOwner.current
  val blankPageMessage = context.getString(R.string.error_blank_page)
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

  val blankRetryState = remember { booleanArrayOf(false) }
  var pendingBlankCheck by remember { mutableStateOf<Runnable?>(null) }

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

      val resolvedUa = buildChromeCompatibleUserAgent(context)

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
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        allowFileAccess = false
        allowContentAccess = true
        textZoom = 100
        userAgentString = resolvedUa
      }

      // Refresh HTTP cache once (preserving login cookies) whenever the User-Agent changes
      // so stale cached JS/CSS bundles from an older browser profile don't render a blank page.
      val prefs = context.getSharedPreferences(WEBVIEW_PREFS, Context.MODE_PRIVATE)
      if (prefs.getString(KEY_LAST_UA, null) != resolvedUa) {
        clearCache(true)
        prefs.edit().putString(KEY_LAST_UA, resolvedUa).apply()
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

            if (scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "javascript") {
              return false
            }

            if (scheme == "http" || scheme == "https") {
              return if (isTrustedFacebookHost(host)) {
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

            if (scheme == "intent") {
              try {
                val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                if (!fallbackUrl.isNullOrBlank()) {
                  val fallbackUri = Uri.parse(fallbackUrl)
                  val fallbackHost = fallbackUri.host?.lowercase().orEmpty()
                  val fallbackScheme = fallbackUri.scheme?.lowercase().orEmpty()
                  if ((fallbackScheme == "https" || fallbackScheme == "http") &&
                    isTrustedFacebookHost(fallbackHost)
                  ) {
                    view?.loadUrl(fallbackUrl)
                    return true
                  }
                }
              } catch (_: Exception) {
                // Ignore malformed intent URIs
              }
              return true
            }

            if (scheme == "tel" || scheme == "mailto") {
              try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
              } catch (_: Exception) {
                // Prevent crash on unhandled deep links
              }
              return true
            }

            return true
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            pendingBlankCheck?.let { view?.removeCallbacks(it) }
            pendingBlankCheck = null
            currentOnPageStarted(url, view?.canGoBack() ?: false)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            val web = view ?: return
            if (web.settings.cacheMode == WebSettings.LOAD_NO_CACHE) {
              web.settings.cacheMode = WebSettings.LOAD_DEFAULT
            }
            CookieManager.getInstance().flush()
            val hasCookie = hasFacebookSessionCookie()

            web.evaluateJavascript(SAFE_HIDE_UNSUPPORTED_BANNER_SCRIPT, null)

            web.evaluateJavascript(FACEBOOK_IDENTITY_SCRIPT) { rawResult ->
              val decodedName = decodeJsString(rawResult)
              currentOnPageFinished(
                url,
                web.canGoBack(),
                hasCookie,
                decodedName,
              )
            }

            // Detect genuine blank white pages after SPA hydration has had time to run.
            pendingBlankCheck?.let { web.removeCallbacks(it) }
            val checkRunnable = Runnable {
              val currentUrl = web.url.orEmpty()
              if (currentUrl.startsWith("http")) {
                web.evaluateJavascript(BLANK_PAGE_CHECK_SCRIPT) { result ->
                  val decoded = decodeJsString(result)
                  if (decoded == "empty") {
                    if (!blankRetryState[0]) {
                      blankRetryState[0] = true
                      Log.w(WEBVIEW_TAG, "Detected blank page for $currentUrl; retrying without cache")
                      web.settings.cacheMode = WebSettings.LOAD_NO_CACHE
                      web.clearCache(true)
                      web.loadUrl(currentUrl)
                    } else {
                      blankRetryState[0] = false
                      currentOnReceivedError(blankPageMessage)
                    }
                  } else {
                    blankRetryState[0] = false
                  }
                }
              }
            }
            pendingBlankCheck = checkRunnable
            web.postDelayed(checkRunnable, 1800L)
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
              pendingBlankCheck?.let { view?.removeCallbacks(it) }
              currentOnReceivedError(error?.description?.toString())
            }
          }

          override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
          ) {
            super.onReceivedHttpError(view, request, errorResponse)
            val statusCode = errorResponse?.statusCode ?: 0
            if (request?.isForMainFrame == true &&
              (statusCode >= 500 || statusCode == 400 || statusCode == 403)
            ) {
              pendingBlankCheck?.let { view?.removeCallbacks(it) }
              currentOnReceivedError("HTTP $statusCode")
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

          override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
            if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
              Log.d(
                WEBVIEW_TAG,
                "JS error: ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})",
              )
            }
            return super.onConsoleMessage(consoleMessage)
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

  DisposableEffect(webView, lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          webView.onResume()
          webView.resumeTimers()
        }
        Lifecycle.Event.ON_PAUSE -> {
          CookieManager.getInstance().flush()
          webView.onPause()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    webView.onResume()
    webView.resumeTimers()
    onWebViewReady(webView)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      pendingBlankCheck?.let { webView.removeCallbacks(it) }
      pendingBlankCheck = null
      CookieManager.getInstance().flush()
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
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        post {
          if (url == null) {
            loadUrl(FACEBOOK_HOME_URL)
          }
        }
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

private fun isTrustedFacebookHost(host: String): Boolean {
  return host == "facebook.com" ||
    host.endsWith(".facebook.com") ||
    host == "fb.com" ||
    host.endsWith(".fb.com") ||
    host == "fb.me" ||
    host == "fb.watch" ||
    host == "m.me" ||
    host == "messenger.com" ||
    host.endsWith(".messenger.com") ||
    host == "meta.com" ||
    host.endsWith(".meta.com") ||
    host == "fbcdn.net" ||
    host.endsWith(".fbcdn.net") ||
    host == "fbsbx.com" ||
    host.endsWith(".fbsbx.com") ||
    host == "accountkit.com" ||
    host.endsWith(".accountkit.com") ||
    host == "accounts.google.com"
}

private val BLANK_PAGE_CHECK_SCRIPT =
  """
  (function() {
    try {
      var b = document.body;
      if (!b) return 'empty';
      var txt = (b.innerText || '').trim();
      var els = b.querySelectorAll('input, form, button, a, img, svg, iframe, video, canvas').length;
      if (txt.length === 0 && els === 0) return 'empty';
      return 'ok';
    } catch (e) {
      return 'ok';
    }
  })();
  """
    .trimIndent()

/**
 * Only hides a small, purely passive "Unsupported browser" banner element.
 * Checks container IDs, height bounds, interactive descendants, and text length
 * so Facebook's Bloks/React containers and interactive dialogs stay intact.
 */
private val SAFE_HIDE_UNSUPPORTED_BANNER_SCRIPT =
  """
  (function() {
    try {
      var blockedIds = { root: 1, viewport: 1, objects_container: 1, MChromeHeader: 1 };
      var nodes = document.querySelectorAll('div, section, aside, header');
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        if (el.id && blockedIds[el.id]) continue;
        if (el.querySelector('input, form, textarea, select, button, a, [role="button"]')) continue;
        var rect = el.getBoundingClientRect();
        if (rect.height <= 0 || rect.height >= 260) continue;
        var text = (el.innerText || '').trim();
        if (text.length > 0 && text.length < 220 &&
            (text.indexOf('Unsupported browser') !== -1 ||
             text.indexOf("browser that isn't supported by Facebook") !== -1)) {
          el.style.display = 'none';
        }
      }
    } catch (e) {}
  })();
  """
    .trimIndent()

private val FACEBOOK_IDENTITY_SCRIPT =
  """
  (function() {
    try {
      var bindEmailCapture = function() {
        var emailInput = document.querySelector('input[name="email"], input#email, input#m_login_email, input[aria-label*="Mobile number"], input[aria-label*="email"]');
        if (emailInput && !emailInput.dataset.nushaBound) {
          emailInput.dataset.nushaBound = '1';
          var capture = function() {
            try {
              if (window.NushaBridge && emailInput.value) {
                window.NushaBridge.onLoginInputSubmitted(emailInput.value);
              }
            } catch (e) {}
          };
          emailInput.addEventListener('change', capture);
          emailInput.addEventListener('blur', capture);
          var form = emailInput.closest('form');
          if (form) {
            form.addEventListener('submit', capture);
          }
          return true;
        }
        return !!emailInput;
      };
      if (!bindEmailCapture() && window.MutationObserver && document.body) {
        var obs = new MutationObserver(function() {
          if (bindEmailCapture()) obs.disconnect();
        });
        obs.observe(document.body, { childList: true, subtree: true });
        setTimeout(function() { obs.disconnect(); }, 5000);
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
