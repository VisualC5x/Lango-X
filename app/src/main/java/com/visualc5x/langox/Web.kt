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
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            // WebRTC can reveal the real address behind a proxy.
            var js = "const hide=(o,k,v)=>{try{Object.defineProperty(o,k,{get:()=>v,configurable:false})}catch(e){}};" +
                "for(const k of ['RTCPeerConnection','webkitRTCPeerConnection','RTCDataChannel'])hide(window,k,undefined);" +
                "hide(Navigator.prototype,'globalPrivacyControl',true);"
            if (Store.flag("antifp", true)) js += FINGERPRINT
            WebViewCompat.addDocumentStartJavaScript(this, "(()=>{$js})()", setOf("*"))
        }
    }

    // Common values for every user, plus slight random noise in canvas reads.
    private const val FINGERPRINT =
        "hide(Navigator.prototype,'hardwareConcurrency',8);hide(Navigator.prototype,'deviceMemory',8);" +
        "hide(Navigator.prototype,'languages',Object.freeze(['en-US','en']));hide(Navigator.prototype,'language','en-US');" +
        "hide(Navigator.prototype,'getBattery',undefined);hide(Navigator.prototype,'mediaDevices',undefined);" +
        "const g=CanvasRenderingContext2D.prototype.getImageData;" +
        "CanvasRenderingContext2D.prototype.getImageData=function(...a){const d=g.apply(this,a);" +
        "for(let i=0;i<d.data.length;i+=4*97)d.data[i]^=Math.random()<0.5?1:0;return d};" +
        "const u=HTMLCanvasElement.prototype.toDataURL;" +
        "HTMLCanvasElement.prototype.toDataURL=function(...a){const c=this.getContext('2d');" +
        "if(c&&this.width&&this.height)c.putImageData(c.getImageData(0,0,this.width,this.height),0,0);return u.apply(this,a)};"

    private val trackers = setOf("fbclid", "gclid", "dclid", "msclkid", "yclid", "igshid", "mc_eid", "twclid")
    val headers = mapOf("DNT" to "1", "Sec-GPC" to "1")

    /** Applies HTTPS-only and removes tracking parameters. */
    fun clean(url: String): String {
        var u = Uri.parse(url)
        if (u.scheme == "http" && Store.flag("https", true)) u = u.buildUpon().scheme("https").build()
        val q = u.encodedQuery
        if (q != null && Store.flag("strip", true)) {
            val kept = q.split('&').filterNot { val k = it.substringBefore('='); k.startsWith("utm_") || k in trackers }
            u = u.buildUpon().encodedQuery(kept.joinToString("&").ifEmpty { null }).build()
        }
        return u.toString()
    }

    open class Client : WebViewClient() {
        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            if (Store.flag("adblock", true) && !r.isForMainFrame && AdBlock.blocked(r.url.host.orEmpty()))
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            return null
        }
        // Never hand links to other apps.
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
            if (r.url.scheme != "http" && r.url.scheme != "https") return true
            if (!r.isForMainFrame || r.method != "GET") return false
            val url = r.url.toString()
            val safe = clean(url)
            if (safe == url) return false
            v.loadUrl(safe, headers)
            return true
        }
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
