package com.glass.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Новая вкладка",
    val url: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

class BrowserController(private val context: Context) {

    private val webViews = mutableMapOf<String, WebView>()
    private val defaultUserAgent: String by lazy { WebSettings.getDefaultUserAgent(context) }
    private val desktopUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf("")
        private set

    var adBlockEnabled by mutableStateOf(true)
    var desktopMode by mutableStateOf(false)
    var isBarVisible by mutableStateOf(true)

    var fullscreenView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    init {
        createNewTab()
    }

    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    fun createNewTab(initialUrl: String = "") {
        val tab = BrowserTab(url = initialUrl)
        tabs.add(tab)
        activeTabId = tab.id
        isBarVisible = true
        if (initialUrl.isNotEmpty()) {
            loadInput(initialUrl)
        }
    }

    fun selectTab(tabId: String) {
        if (tabs.any { it.id == tabId }) {
            activeTabId = tabId
            isBarVisible = true
        }
    }

    fun closeTab(tabId: String) {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index == -1) return

        webViews.remove(tabId)?.apply {
            (parent as? ViewGroup)?.removeView(this)
            stopLoading()
            destroy()
        }
        tabs.removeAt(index)

        if (tabs.isEmpty()) {
            createNewTab()
        } else if (activeTabId == tabId) {
            val nextIndex = index.coerceAtMost(tabs.lastIndex)
            activeTabId = tabs[nextIndex].id
        }
    }

    fun loadInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val targetUrl = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            !trimmed.contains(" ") && trimmed.contains(".") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }

        val tabId = activeTabId
        updateTab(tabId) { it.copy(url = targetUrl, isLoading = true) }
        getOrCreateWebView(tabId).loadUrl(targetUrl)
        isBarVisible = true
    }

    fun openHome() {
        val tabId = activeTabId
        webViews[tabId]?.stopLoading()
        updateTab(tabId) {
            it.copy(
                title = "Новая вкладка",
                url = "",
                progress = 0,
                isLoading = false,
                canGoBack = false,
                canGoForward = false
            )
        }
        isBarVisible = true
    }

    fun goBack(): Boolean {
        val wv = webViews[activeTabId]
        return if (wv != null && wv.canGoBack() && activeTab.url.isNotEmpty()) {
            wv.goBack()
            true
        } else if (activeTab.url.isNotEmpty()) {
            openHome()
            true
        } else {
            false
        }
    }

    fun goForward() {
        webViews[activeTabId]?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reloadOrStop() {
        val wv = webViews[activeTabId] ?: return
        if (activeTab.isLoading) {
            wv.stopLoading()
            updateTab(activeTabId) { it.copy(isLoading = false) }
        } else {
            wv.reload()
        }
    }

    fun toggleDesktopMode() {
        desktopMode = !desktopMode
        webViews.values.forEach { applyUserAgent(it) }
        if (activeTab.url.isNotEmpty()) {
            webViews[activeTabId]?.reload()
        }
    }

    fun clearBrowsingData() {
        webViews.values.forEach { it.clearCache(true) }
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(tabId: String): WebView {
        return webViews.getOrPut(tabId) {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setLayerType(View.LAYER_TYPE_HARDWARE, null)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                applyUserAgent(this)

                val currentWebView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(currentWebView, true)
                }

                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    val delta = scrollY - oldScrollY
                    if (delta > 24 && scrollY > 140) {
                        isBarVisible = false
                    } else if (delta < -14 || scrollY < 40) {
                        isBarVisible = true
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        if (adBlockEnabled && AdBlocker.isAdHost(request?.url?.host)) {
                            return AdBlocker.emptyResponse()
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
                            return false
                        }
                        runCatching {
                            val intent = if (scheme == "intent") {
                                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                            } else {
                                Intent(Intent.ACTION_VIEW, uri)
                            }
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                        return true
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        updateTab(tabId) {
                            it.copy(
                                url = url ?: it.url,
                                isLoading = true,
                                canGoBack = view?.canGoBack() ?: false,
                                canGoForward = view?.canGoForward() ?: false
                            )
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        updateTab(tabId) {
                            it.copy(
                                url = url ?: it.url,
                                title = view?.title?.takeIf { t -> t.isNotBlank() } ?: it.title,
                                isLoading = false,
                                progress = 100,
                                canGoBack = view?.canGoBack() ?: false,
                                canGoForward = view?.canGoForward() ?: false
                            )
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        updateTab(tabId) {
                            it.copy(progress = newProgress, isLoading = newProgress < 100)
                        }
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            updateTab(tabId) { it.copy(title = title) }
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (fullscreenView != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        fullscreenView = view
                        fullscreenCallback = callback
                    }

                    override fun onHideCustomView() {
                        exitFullscreen()
                    }
                }
            }
        }
    }

    fun destroyAll() {
        webViews.values.forEach {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        webViews.clear()
    }

    private fun applyUserAgent(webView: WebView) {
        webView.settings.apply {
            userAgentString = if (desktopMode) desktopUserAgent else defaultUserAgent
            useWideViewPort = desktopMode
            loadWithOverviewMode = desktopMode
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index != -1) {
            tabs[index] = transform(tabs[index])
        }
    }
}
