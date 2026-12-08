package com.example.engine

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.BrowserPreferences
import com.example.data.model.BrowserTab
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

interface WebViewCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    )
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onTrackerBlocked(tabId: String, trackerDomain: String)
    fun onFindResultReceived(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int)
    fun onDownloadStarted(fileName: String, url: String, mimeType: String, downloadId: Long)
    fun onOpenFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        acceptTypes: Array<String>?
    ): Boolean
    fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onHideCustomView()
    fun onOpenNewTabRequested(url: String, isPrivate: Boolean)
}

class BrowserWebViewPool(
    private val context: Context,
    private val callbacks: WebViewCallbacks
) {
    private val webViews = ConcurrentHashMap<String, WebView>()
    private val tabPrivacyMap = ConcurrentHashMap<String, Boolean>()
    private val tabDesktopMap = ConcurrentHashMap<String, Boolean>()
    private val tabCurrentHostMap = ConcurrentHashMap<String, String>()

    @Volatile
    private var currentPrefs: BrowserPreferences = BrowserPreferences()

    private val defaultUserAgent: String by lazy {
        WebSettings.getDefaultUserAgent(context)
    }

    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64; rv:132.0) Gecko/20100101 Firefox/132.0"

    fun updatePreferences(prefs: BrowserPreferences) {
        currentPrefs = prefs
        webViews.forEach { (tabId, webView) ->
            applySettings(webView, tabPrivacyMap[tabId] == true, tabDesktopMap[tabId] == true, prefs)
        }
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        tabPrivacyMap[tab.id] = tab.isPrivate
        tabDesktopMap[tab.id] = tab.isDesktopMode
        return webViews[tab.id] ?: createWebView(tab).also { webViews[tab.id] = it }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(tab: BrowserTab): WebView {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
        }

        applySettings(webView, tab.isPrivate, tab.isDesktopMode, currentPrefs)

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                callbacks.onFindResultReceived(tab.id, activeMatchOrdinal, numberOfMatches)
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    setDescription("Downloading with Firedog")
                    setTitle(fileName)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                }
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val downloadId = dm.enqueue(request)
                callbacks.onDownloadStarted(fileName, url, mimeType ?: "application/octet-stream", downloadId)
            } catch (_: Exception) {
                // Fallback to external browser/intent if DownloadManager cannot handle URI (e.g., blob:)
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                }
            }
        })

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (request != null && !request.isForMainFrame) {
                    val requestHost = request.url?.host
                    val pageHost = tabCurrentHostMap[tab.id]
                    val level = currentPrefs.trackingProtectionLevel
                    val matched = TrackerBlocker.matchTracker(requestHost, pageHost, level)
                    if (matched != null) {
                        callbacks.onTrackerBlocked(tab.id, matched)
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https") {
                    if (scheme == "http" && currentPrefs.httpsOnlyMode && !isLocalHost(uri.host)) {
                        val upgraded = uri.buildUpon().scheme("https").build().toString()
                        view?.loadUrl(upgraded)
                        return true
                    }
                    return false
                }
                // Handle mailto:, tel:, intent:, etc. safely
                return try {
                    val intent = if (scheme == "intent") {
                        Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                    } else {
                        Intent(Intent.ACTION_VIEW, uri)
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val safeUrl = url ?: return
                tabCurrentHostMap[tab.id] = Uri.parse(safeUrl).host?.removePrefix("www.") ?: ""
                callbacks.onPageStarted(tab.id, safeUrl)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val safeUrl = url ?: view?.url ?: return
                val safeTitle = view?.title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractDisplayHost(safeUrl)
                callbacks.onPageFinished(
                    tabId = tab.id,
                    url = safeUrl,
                    title = safeTitle,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false
                )
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                callbacks.onProgressChanged(tab.id, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleReceived(tab.id, title)
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                return callbacks.onOpenFileChooser(filePathCallback, fileChooserParams?.acceptTypes)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onShowCustomView(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onHideCustomView()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val href = view?.hitTestResult?.extra
                if (!href.isNullOrBlank()) {
                    callbacks.onOpenNewTabRequested(href, tab.isPrivate)
                    return true
                }
                return false
            }
        }

        if (!tab.isHomeScreen) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettings(
        webView: WebView,
        isPrivate: Boolean,
        isDesktopMode: Boolean,
        prefs: BrowserPreferences
    ) {
        webView.settings.apply {
            javaScriptEnabled = prefs.javaScriptEnabled
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(false)
            textZoom = prefs.textZoom
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = if (isDesktopMode) desktopUserAgent else defaultUserAgent
            cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            if (isPrivate) {
                @Suppress("DEPRECATION")
                saveFormData = false
            }
        }
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, !isPrivate && prefs.trackingProtectionLevel.name != "STRICT")
    }

    fun loadUrl(tab: BrowserTab, url: String) {
        if (url == BrowserTab.HOME_URL) return
        val webView = getOrCreateWebView(tab)
        if (webView.url != url) {
            webView.loadUrl(url)
        } else {
            webView.reload()
        }
    }

    fun setDesktopMode(tabId: String, enabled: Boolean) {
        tabDesktopMap[tabId] = enabled
        val webView = webViews[tabId] ?: return
        applySettings(webView, tabPrivacyMap[tabId] == true, enabled, currentPrefs)
        webView.reload()
    }

    fun goBack(tabId: String): Boolean {
        val webView = webViews[tabId] ?: return false
        return if (webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        val webView = webViews[tabId] ?: return false
        return if (webView.canGoForward()) {
            webView.goForward()
            true
        } else {
            false
        }
    }

    fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    fun findAllAsync(tabId: String, query: String) {
        val webView = webViews[tabId] ?: return
        if (query.isBlank()) {
            webView.clearMatches()
        } else {
            webView.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFindMatches(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    fun closeTab(tabId: String) {
        val webView = webViews.remove(tabId)
        val wasPrivate = tabPrivacyMap.remove(tabId) == true
        tabDesktopMap.remove(tabId)
        tabCurrentHostMap.remove(tabId)
        webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            if (wasPrivate) {
                wv.clearHistory()
                wv.clearCache(true)
                wv.clearFormData()
            }
            wv.destroy()
        }
        if (wasPrivate && tabPrivacyMap.values.none { it }) {
            clearPrivateSessionData()
        }
    }

    fun clearPrivateSessionData() {
        CookieManager.getInstance().flush()
    }

    fun clearAllBrowserData() {
        webViews.values.forEach { wv ->
            wv.clearHistory()
            wv.clearCache(true)
            wv.clearFormData()
        }
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    fun destroyAll() {
        webViews.values.forEach { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webViews.clear()
        tabPrivacyMap.clear()
        tabDesktopMap.clear()
        tabCurrentHostMap.clear()
    }

    private fun isLocalHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "localhost" || h == "127.0.0.1" || h.startsWith("192.168.") || h.startsWith("10.")
    }
}
