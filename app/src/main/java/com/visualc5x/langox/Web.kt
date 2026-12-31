package com.visualc5x.langox

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.net.http.SslError
import android.webkit.*
import android.text.TextUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream

object AdBlock {
    @Volatile private var hosts: Set<String> = emptySet()
    fun load(c: Context) = Thread {
        hosts = try { c.assets.open("blocklist.txt").bufferedReader().useLines { it.toHashSet() } }
        catch (e: Exception) { emptySet() }
    }.start()
    val count = java.util.concurrent.atomic.AtomicInteger()
    fun blocked(host: String): Boolean {
        var h = host
        while (h.contains('.')) {
            if (h in hosts) { count.incrementAndGet(); return true }
            h = h.substringAfter('.')
        }
        return false
    }
}

class PrivateWebView(c: Context) : WebView(c) {
    override fun onCreateInputConnection(out: EditorInfo): InputConnection? {
        val connection = super.onCreateInputConnection(out)
        out.imeOptions = out.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        return connection
    }
}

object Web {
    @SuppressLint("SetJavaScriptEnabled")
    fun create(c: Context): WebView = PrivateWebView(c).apply {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING))
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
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
            userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" +
                (Regex("Chrome/(\\d+)").find(userAgentString)?.groupValues?.get(1) ?: "130") + ".0.0.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            var js = "const hide=(o,k,v)=>{try{Object.defineProperty(o,k,{get:()=>v,configurable:false})}catch(e){}};" +
                "for(const k of ['RTCPeerConnection','webkitRTCPeerConnection','RTCDataChannel'])hide(window,k,undefined);" +
                "hide(Navigator.prototype,'globalPrivacyControl',true);"
            if (Store.flag("antifp", true)) js += FINGERPRINT
            WebViewCompat.addDocumentStartJavaScript(this, "(()=>{$js})()", setOf("*"))
            WebViewCompat.addDocumentStartJavaScript(this, PAGE, setOf("*"))
        }
    }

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

    private const val PAGE =
        "(()=>{addEventListener('touchstart',e=>{const t=e.touches[0];window.__lxp=[t.clientX,t.clientY]},{capture:true,passive:true});" +
        "let w=0;const mark=()=>{w=0;for(const i of document.images){if(i.dataset.lx||!/\\.gif(\\?|#|$)/i.test(i.currentSrc||i.src)||i.width<60)continue;" +
        "i.dataset.lx=1;const b=document.createElement('div');b.textContent='GIF';" +
        "b.style.cssText='font:700 11px sans-serif;color:#fff;background:#000;border:1px solid #777;border-radius:6px;padding:1px 7px;margin:3px auto;width:max-content';" +
        "i.insertAdjacentElement('afterend',b)}};const later=()=>{if(!w)w=setTimeout(mark,400)};" +
        "addEventListener('DOMContentLoaded',()=>{later();new MutationObserver(later).observe(document.body,{childList:true,subtree:true})});" +
        "addEventListener('load',later,true)})()"

    const val AT_TOUCH =
        "(()=>{const p=window.__lxp;if(!p)return null;const r={};for(const e of document.elementsFromPoint(p[0],p[1])){" +
        "if(e.tagName==='VIDEO'&&!r.video)r.video=e.currentSrc||e.src;if(e.tagName==='IMG'&&!r.image)r.image=e.currentSrc||e.src;" +
        "const a=e.closest('a[href]');if(a&&!r.link)r.link=a.href}return r})()"

    fun errorPage(v: WebView, url: String, reason: String) {
        val safeUrl = TextUtils.htmlEncode(url)
        val html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>" +
            "<meta name='color-scheme' content='dark'></head>" +
            "<body style='background:#0B0B0C;color:#EDEDEF;font-family:sans-serif;text-align:center;padding:64px 24px'>" +
            "<h2>Page could not load</h2><p style='color:#C9C9CF'>${TextUtils.htmlEncode(reason)}</p>" +
            "<p style='color:#8B8B93;word-break:break-all'>$safeUrl</p>" +
            "<a href='$safeUrl' style='display:inline-block;background:#EDEDEF;color:#0B0B0C;border-radius:24px;padding:12px 28px;text-decoration:none'>Try again</a></body></html>"
        v.loadDataWithBaseURL(url, html, "text/html", "utf-8", url)
    }

    private val trackers = setOf("fbclid", "gclid", "dclid", "msclkid", "yclid", "igshid", "mc_eid", "twclid")
    val headers = mapOf("DNT" to "1", "Sec-GPC" to "1")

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

    private const val SKIN =
        "(()=>{if(!document.body||document.getElementById('lx-skin'))return;" +
        "const s=document.createElement('style');s.id='lx-skin';s.textContent=" +
        "'html,body,#main,#cnt,header,#searchform,.sfbg{background:#0B0B0C!important}" +
        "#logo,#qslc,header a[href^=\"/webhp\"]{visibility:hidden!important}" +
        "textarea,input[type=text],input[type=search]{color:#EDEDEF!important}" +
        "form[role=search]>div:first-child{border-radius:28px!important;border:1px solid #3A3A40!important}" +
        "a h3,a [role=heading]{color:#F4F4F6!important}" +
        "#lx-bar{font:700 22px monospace;letter-spacing:3px;color:#F4F4F6;text-align:center;padding:14px 0 8px}" +
        "#lx-bar span{display:block;width:74px;height:3px;background:#F4F4F6;margin:5px auto 0;border-radius:2px}';" +
        "document.head.appendChild(s);const b=document.createElement('div');b.id='lx-bar';b.textContent='LANGO X';" +
        "b.appendChild(document.createElement('span'));document.body.prepend(b)})()"

    private fun skin(v: WebView, url: String) {
        val host = Uri.parse(url).host.orEmpty()
        if (Search.current().name == "Lango" && host.startsWith("www.google.") && Uri.parse(url).path == "/search")
            v.evaluateJavascript(SKIN, null)
    }

    open class Client : WebViewClient() {
        override fun onPageCommitVisible(v: WebView, url: String) = skin(v, url)
        override fun onPageFinished(v: WebView, url: String) = skin(v, url)
        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            if (Store.flag("adblock", true) && !r.isForMainFrame && AdBlock.blocked(r.url.host.orEmpty()))
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            return null
        }
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
            if (r.url.scheme != "http" && r.url.scheme != "https") return true
            if (!r.isForMainFrame || r.method != "GET") return false
            val url = r.url.toString()
            val safe = clean(url)
            if (safe == url) return false
            v.loadUrl(safe, headers)
            return true
        }
        override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: SslError) {
            h.cancel()
            if (e.url == v.url) errorPage(v, e.url, "The site certificate is not valid")
        }
        override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
            if (r.isForMainFrame) errorPage(v, r.url.toString(), e.description.toString())
        }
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
