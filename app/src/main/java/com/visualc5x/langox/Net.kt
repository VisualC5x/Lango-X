package com.visualc5x.langox

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import org.torproject.jni.TorService
import java.io.File

/**
 * Modes: direct, proxy, config (Xray), tor.
 * Any mode other than direct fails closed: if the tunnel is not running, pages do not load.
 */
object Net {
    private const val XRAY_PORT = 17890
    private const val TOR_PORT = 17891
    private var xray: Process? = null
    private var torRunning = false
    var error = ""
        private set
    private var ready = false
    private val pending = mutableListOf<() -> Unit>()

    /** Runs the action only after the proxy rule is in force, so no request can slip out early. */
    fun whenReady(action: () -> Unit) { if (ready) action() else pending.add(action) }
    private fun done() {
        ready = true
        val run = pending.toList()
        pending.clear()
        run.forEach { it() }
    }

    fun apply(c: Context) {
        error = ""
        ready = false
        xray?.destroy(); xray = null
        val mode = Store.str("mode", "direct")
        if (torRunning && mode != "tor") { c.stopService(Intent(c, TorService::class.java)); torRunning = false }
        try {
            when (mode) {
                "proxy" -> { startXray(c, proxyOutbound(Store.str("proxy"))); route(XRAY_PORT) }
                "config" -> {
                    val cfg = Store.list("configs").getOrNull(Store.str("active", "0").toInt()) ?: error("کانفیگی انتخاب نشده")
                    startXray(c, parse(cfg.getString("link"))); route(XRAY_PORT)
                }
                "tor" -> { startTor(c); route(TOR_PORT) }
                else -> route(0)
            }
        } catch (e: Exception) {
            error = e.message ?: "خطای اتصال"
            route(9) // dead port: block instead of leaking
        }
    }

    private fun route(port: Int) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (port != 0) error = "WebView گوشی از پروکسی پشتیبانی نمی‌کند؛ آن را به‌روز کنید"
            done()
            return
        }
        val main = java.util.concurrent.Executor { Handler(Looper.getMainLooper()).post(it) }
        if (port == 0) ProxyController.getInstance().clearProxyOverride(main) { done() }
        else ProxyController.getInstance().setProxyOverride(
            ProxyConfig.Builder().addProxyRule("socks5://127.0.0.1:$port").build(), main) { done() }
    }

    /** False when a protected mode cannot be enforced on this device. */
    fun safeToLoad() = Store.str("mode", "direct") == "direct" ||
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    private fun startTor(c: Context) {
        var rc = "SocksPort 127.0.0.1:$TOR_PORT\n"
        // Optional: reach Tor through the selected config, useful where Tor is blocked.
        if (Store.flag("torChain", false)) {
            val cfg = Store.list("configs").getOrNull(Store.str("active", "0").toInt()) ?: error("کانفیگی انتخاب نشده")
            startXray(c, parse(cfg.getString("link")))
            rc += "Socks5Proxy 127.0.0.1:$XRAY_PORT\n"
        }
        TorService.getTorrc(c).writeText(rc)
        if (torRunning) c.stopService(Intent(c, TorService::class.java))
        c.startService(Intent(c, TorService::class.java))
        torRunning = true
    }

    private fun startXray(c: Context, outbound: JSONObject) {
        val bin = File(c.applicationInfo.nativeLibraryDir, "libxray.so")
        if (!bin.exists()) error("هسته Xray در برنامه نیست")
        outbound.optJSONObject("streamSettings")?.put("sockopt", JSONObject().put("domainStrategy", "UseIP"))
            ?: outbound.put("streamSettings", JSONObject().put("sockopt", JSONObject().put("domainStrategy", "UseIP")))
        val config = JSONObject()
            .put("log", JSONObject().put("loglevel", "none"))
            .put("dns", JSONObject().put("servers", JSONArray()
                // "+local" queries go out directly, encrypted, and cannot loop through the proxy itself.
                .put("https+local://1.1.1.1/dns-query").put("https+local://8.8.8.8/dns-query").put("tcp+local://8.8.8.8")))
            .put("inbounds", JSONArray().put(JSONObject()
                .put("listen", "127.0.0.1").put("port", XRAY_PORT).put("protocol", "socks")
                .put("settings", JSONObject().put("udp", true))))
            .put("outbounds", JSONArray().put(outbound))
        val p = ProcessBuilder(bin.absolutePath, "run", "-c", "stdin:").redirectErrorStream(true)
            .redirectOutput(File("/dev/null")).start()
        p.outputStream.use { it.write(config.toString().toByteArray()) }
        xray = p
    }

    private fun server(vararg pairs: Pair<String, Any>) = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }
    private fun b64(s: String) = String(Base64.decode(s.replace('-', '+').replace('_', '/'), Base64.DEFAULT))

    /** socks5://user:pass@host:port or http://host:port */
    private fun proxyOutbound(link: String): JSONObject {
        val u = Uri.parse(if (link.contains("://")) link.trim() else "socks5://" + link.trim())
        val host = u.host ?: error("آدرس پروکسی نادرست است")
        if (u.port <= 0) error("پورت پروکسی را وارد کنید")
        val s = server("address" to host, "port" to u.port)
        u.userInfo?.let {
            s.put("users", JSONArray().put(server("user" to it.substringBefore(':'), "pass" to it.substringAfter(':', ""))))
        }
        return server("protocol" to if (u.scheme == "http") "http" else "socks",
            "settings" to server("servers" to JSONArray().put(s)))
    }

    /** Parses vless, vmess, trojan and ss share links into an Xray outbound. */
    fun parse(raw: String): JSONObject {
        val link = raw.trim()
        if (link.startsWith("vmess://")) {
            val j = JSONObject(b64(link.removePrefix("vmess://")))
            val user = server("id" to j.getString("id"), "security" to j.optString("scy", "auto"))
            val vnext = server("address" to j.getString("add"), "port" to j.getString("port").toInt(), "users" to JSONArray().put(user))
            val q = mapOf("type" to j.optString("net", "tcp"), "security" to j.optString("tls"), "sni" to j.optString("sni"),
                "host" to j.optString("host"), "path" to j.optString("path"), "serviceName" to j.optString("path"))
            return server("protocol" to "vmess", "settings" to server("vnext" to JSONArray().put(vnext)),
                "streamSettings" to stream { q[it].orEmpty() })
        }
        if (link.startsWith("ss://")) {
            var body = link.removePrefix("ss://").substringBefore('#').substringBefore('?').trimEnd('/')
            if (!body.contains('@')) body = b64(body)
            var info = body.substringBeforeLast('@')
            if (!info.contains(':')) info = b64(info)
            val addr = body.substringAfterLast('@')
            val s = server("address" to addr.substringBeforeLast(':').trim('[', ']'), "port" to addr.substringAfterLast(':').toInt(),
                "method" to info.substringBefore(':'), "password" to Uri.decode(info.substringAfter(':')))
            return server("protocol" to "shadowsocks", "settings" to server("servers" to JSONArray().put(s)))
        }
        val u = Uri.parse(link)
        val id = u.userInfo ?: error("لینک کانفیگ نادرست است")
        val host = u.host ?: error("آدرس سرور ندارد")
        val st = stream { u.getQueryParameter(it).orEmpty() }
        return when (u.scheme) {
            "vless" -> {
                val user = server("id" to id, "encryption" to (u.getQueryParameter("encryption") ?: "none"),
                    "flow" to u.getQueryParameter("flow").orEmpty())
                val vnext = server("address" to host, "port" to u.port, "users" to JSONArray().put(user))
                server("protocol" to "vless", "settings" to server("vnext" to JSONArray().put(vnext)), "streamSettings" to st)
            }
            "trojan" -> {
                if (u.getQueryParameter("security") == null) st.put("security", "tls")
                val s = server("address" to host, "port" to u.port, "password" to id)
                server("protocol" to "trojan", "settings" to server("servers" to JSONArray().put(s)), "streamSettings" to st)
            }
            else -> error("این نوع لینک پشتیبانی نمی‌شود")
        }
    }

    private fun stream(q: (String) -> String): JSONObject {
        val net = q("type").ifEmpty { "tcp" }
        val sec = q("security").ifEmpty { "none" }
        val s = server("network" to net, "security" to sec)
        val sni = q("sni").ifEmpty { q("host") }
        val fp = q("fp").ifEmpty { "chrome" }
        if (sec == "tls") s.put("tlsSettings", server("serverName" to sni, "fingerprint" to fp))
        if (sec == "reality") s.put("realitySettings", server("serverName" to sni, "fingerprint" to fp,
            "publicKey" to q("pbk"), "shortId" to q("sid"), "spiderX" to q("spx")))
        val path = q("path").ifEmpty { "/" }
        when (net) {
            "ws" -> s.put("wsSettings", server("path" to path, "host" to q("host")))
            "grpc" -> s.put("grpcSettings", server("serviceName" to q("serviceName")))
            "httpupgrade" -> s.put("httpupgradeSettings", server("path" to path, "host" to q("host")))
            "xhttp" -> s.put("xhttpSettings", server("path" to path, "host" to q("host"), "mode" to q("mode").ifEmpty { "auto" }))
        }
        return s
    }
}
