package com.visualc5x.langox

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.net.http.SslError
import android.webkit.*
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream

object AdBlock {
    @Volatile private var hosts: Set<String> = emptySet()
    fun load(c: Context) = Thread {
        hosts = try { c.assets.open("blocklist.txt").bufferedReader().useLines { it.toHashSet() } }
        catch (e: Exception) { emptySet() }
    }.start()
    fun blocked(host: String): Boolean {
        var h = host
        while (h.contains('.')) {
            if (h in hosts) return true
            h = h.substringAfter('.')
        }
        return false
    }
}

object Web {
    @SuppressLint("SetJavaScriptEnabled")
    fun create(c: Context): WebView = WebView(c).apply {
        setBackgroundColor(Ui.BG)
        settings.apply {
            javaScriptEnabled = Store.flag("js", true)
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_NO_CACHE
            @Suppress("DEPRECATION")
            saveFormData = false
            setGeolocationEnabled(false)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            // Do not identify the device model or the WebView.
            userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" +
                (Regex("Chrome/(\\d+)").find(userAgentString)?.groupValues?.get(1) ?: "130") + ".0.0.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        // WebRTC can reveal the real address behind a proxy.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(this,
                "for(const k of ['RTCPeerConnection','webkitRTCPeerConnection','RTCDataChannel'])" +
                    "{try{Object.defineProperty(window,k,{value:undefined})}catch(e){}}", setOf("*"))
        }
    }

    open class Client : WebViewClient() {
        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            if (Store.flag("adblock", true) && !r.isForMainFrame && AdBlock.blocked(r.url.host.orEmpty()))
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            return null
        }
        // Never hand links to other apps.
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean =
            r.url.scheme != "http" && r.url.scheme != "https"
        override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: SslError) = h.cancel()
    }

    fun wipe(web: WebView?) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        web?.clearCache(true)
        web?.clearHistory()
        web?.clearFormData()
    }

    fun host(url: String) = Uri.parse(url).host ?: url
}
