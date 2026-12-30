package com.visualc5x.langox

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

object Media {
    fun fetch(url: String, agent: String, cookies: Boolean = true, use: (InputStream, String) -> Unit) {
        if (url.startsWith("data:")) {
            val mime = url.substring(5).substringBefore(';')
            use(Base64.decode(url.substringAfter(','), Base64.DEFAULT).inputStream(), mime)
            return
        }
        if (!url.startsWith("http")) error("This stream cannot be saved")
        if (!Net.safeToLoad()) error("Connection is not protected")
        val proxy = if (Net.port == 0) Proxy.NO_PROXY
        else Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved("127.0.0.1", Net.port))
        val c = URL(url).openConnection(proxy) as HttpURLConnection
        c.setRequestProperty("User-Agent", agent)
        c.connectTimeout = 20000
        c.readTimeout = 30000
        if (cookies) CookieManager.getInstance().getCookie(url)?.let { c.setRequestProperty("Cookie", it) }
        try {
            if (c.responseCode !in 200..299) error("Server answered ${c.responseCode}")
            c.inputStream.use { use(it, c.contentType.orEmpty().substringBefore(';')) }
        } finally { c.disconnect() }
    }

    private fun name(url: String, mime: String): String {
        if (!url.startsWith("data:")) return URLUtil.guessFileName(url, null, mime)
        return "lango." + (MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin")
    }

    private fun run(a: Activity, work: () -> String) {
        Kit.toast(a, "Working...")
        Thread {
            val message = try { work() } catch (e: Exception) { e.message ?: "Failed" }
            a.runOnUiThread { Kit.toast(a, message) }
        }.start()
    }

    fun download(a: Activity, url: String, agent: String) = run(a) {
        fetch(url, agent) { input: InputStream, mime: String ->
            val file = name(url, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val target = a.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Cannot create file")
                a.contentResolver.openOutputStream(target)!!.use { input.copyTo(it) }
            } else {
                File(a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), file).outputStream().use { input.copyTo(it) }
            }
        }
        "Saved to Downloads"
    }

    private fun cached(c: Context, url: String, agent: String): Uri {
        val dir = File(c.cacheDir, "share").apply { mkdirs() }
        var out: File? = null
        fetch(url, agent) { input: InputStream, mime: String ->
            out = File(dir, name(url, mime)).also { f -> f.outputStream().use { input.copyTo(it) } }
        }
        return FileProvider.getUriForFile(c, c.packageName + ".files", out!!)
    }

    fun copyImage(a: Activity, url: String, agent: String) = run(a) {
        val uri = cached(a, url, agent)
        a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(a.contentResolver, "image", uri))
        "Image copied"
    }

    fun share(a: Activity, url: String, agent: String) = run(a) {
        val uri = cached(a, url, agent)
        val send = Intent(Intent.ACTION_SEND).setType(a.contentResolver.getType(uri) ?: "*/*")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        a.startActivity(Intent.createChooser(send, "Share"))
        "Ready to share"
    }

    fun copyText(c: Context, text: String) {
        c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("link", text).apply {
            description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        })
        Kit.toast(c, "Link copied")
    }
}
