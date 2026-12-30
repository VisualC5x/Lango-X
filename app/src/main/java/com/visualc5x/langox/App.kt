package com.visualc5x.langox

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        // Anything WebView left behind (for example after the process was killed) is removed before use.
        java.io.File(applicationInfo.dataDir, "app_webview").deleteRecursively()
        cacheDir.deleteRecursively()
        AdBlock.load(this)
        Net.apply(this)
    }
}

/** Settings only. Browsing history is never written. */
object Store {
    lateinit var p: SharedPreferences
    fun init(c: Context) { p = c.getSharedPreferences("lx", Context.MODE_PRIVATE) }
    fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
    // Values that could identify the user or a server are encrypted with a hardware backed key.
    private val secret = setOf("configs", "proxy", "shortcuts", "tabs", "custom")
    fun str(k: String, d: String = ""): String {
        val v = p.getString(k, null) ?: return d
        return if (k in secret) Vault.open(v) ?: d else v
    }
    fun set(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()
    fun set(k: String, v: String) = p.edit().putString(k, if (k in secret) Vault.seal(v) else v).apply()

    fun list(k: String): MutableList<JSONObject> {
        val a = JSONArray(str(k, "[]"))
        return MutableList(a.length()) { a.getJSONObject(it) }
    }
    fun saveList(k: String, l: List<JSONObject>) = set(k, JSONArray(l).toString())

    private fun hash(pass: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pass.toCharArray(), salt, 120_000, 256)
        val h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(h, Base64.NO_WRAP)
    }
    val locked get() = str("pass").isNotEmpty()
    fun setPassword(pass: String) {
        if (pass.isEmpty()) { set("pass", ""); return }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        set("pass", Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + hash(pass, salt))
    }
    fun checkPassword(pass: String): Boolean {
        val (s, h) = str("pass").split(":")
        return hash(pass, Base64.decode(s, Base64.NO_WRAP)) == h
    }
}

/** AES-256-GCM with a key that never leaves the Android Keystore. */
object Vault {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("lx", null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("lx", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }
    fun seal(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray()), Base64.NO_WRAP)
    }
    fun open(data: String): String? = try {
        val b = Base64.decode(data, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        String(c.doFinal(b, 12, b.size - 12))
    } catch (e: Exception) { null }
}

class Engine(val name: String, val url: String, val safeOff: String = "")

object Search {
    val engines = listOf(
        Engine("DuckDuckGo", "https://duckduckgo.com/?q=%s", "&kp=-2"),
        Engine("Google", "https://www.google.com/search?q=%s", "&safe=off"),
        Engine("Bing", "https://www.bing.com/search?q=%s", "&adlt=off"),
        Engine("Brave", "https://search.brave.com/search?q=%s", "&safesearch=off"),
        Engine("Startpage", "https://www.startpage.com/sp/search?query=%s", "&qadf=none"),
        Engine("Yahoo", "https://search.yahoo.com/search?p=%s", "&vm=p"),
        Engine("Yandex", "https://yandex.com/search/?text=%s"),
        Engine("Qwant", "https://www.qwant.com/?q=%s", "&s=0"),
        Engine("Ecosia", "https://www.ecosia.org/search?q=%s"),
        Engine("Mojeek", "https://www.mojeek.com/search?q=%s", "&safe=0"),
        Engine("Swisscows", "https://swisscows.com/en/web?query=%s"),
        Engine("MetaGer", "https://metager.org/meta/meta.ger3?eingabe=%s"),
        Engine("Baidu", "https://www.baidu.com/s?wd=%s"),
        Engine("Naver", "https://search.naver.com/search.naver?query=%s"),
        Engine("Seznam", "https://search.seznam.cz/?q=%s"),
        Engine("Ask", "https://www.ask.com/web?q=%s"),
        Engine("Wikipedia", "https://www.wikipedia.org/w/index.php?search=%s"),
        Engine("YouTube", "https://www.youtube.com/results?search_query=%s"),
        Engine("GitHub", "https://github.com/search?q=%s"),
    )
    val subs = listOf("وب", "تصاویر", "ویدیو", "اخبار")

    fun all(): List<Engine> {
        val custom = Store.str("custom")
        return if (custom.contains("%s")) engines + Engine("سفارشی", custom) else engines
    }
    fun current() = all().firstOrNull { it.name == Store.str("engine") } ?: engines[0]

    /** Turns typed text into a URL: an address is opened, anything else is searched. */
    fun resolve(input: String, sub: Int): String {
        val t = input.trim()
        if (t.startsWith("http://") || t.startsWith("https://")) return t
        if (!t.contains(' ') && t.contains('.') && sub == 0) return "https://$t"
        val e = current()
        val q = Uri.encode(t)
        val kind = listOf("", "images", "videos", "news").getOrElse(sub) { "" }
        var url = when {
            sub == 0 -> e.url.replace("%s", q)
            e.name == "Google" -> "https://www.google.com/search?q=$q&tbm=" + listOf("", "isch", "vid", "nws")[sub]
            e.name == "Bing" -> "https://www.bing.com/$kind/search?q=$q"
            e.name == "Brave" -> "https://search.brave.com/$kind?q=$q"
            e.name == "DuckDuckGo" -> "https://duckduckgo.com/?q=$q&iax=$kind&ia=$kind"
            else -> e.url.replace("%s", Uri.encode("$t $kind"))
        }
        if (!Store.flag("safe", false)) url += e.safeOff
        return url
    }
}

object Ui {
    const val BG = 0xFF0B0B0C.toInt()
    const val CARD = 0xFF18181B.toInt()
    const val LINE = 0xFF2A2A2F.toInt()
    const val FG = 0xFFEDEDEF.toInt()
    const val DIM = 0xFF8B8B93.toInt()

    val fonts = listOf("JetBrains Mono" to "jetbrains", "IBM Plex Mono" to "plexmono", "Vazirmatn" to "vazirmatn", "سیستم" to "")
    fun font(c: Context): Typeface {
        val f = Store.str("font", "vazirmatn")
        return if (f.isEmpty()) Typeface.DEFAULT else Typeface.createFromAsset(c.assets, "fonts/$f.ttf")
    }
    fun brand(c: Context): Typeface = Typeface.createFromAsset(c.assets, "fonts/jetbrains.ttf")
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()
    fun box(c: Context, color: Int = CARD, radius: Int = 16, stroke: Int = LINE) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(c, radius).toFloat(); setStroke(dp(c, 1), stroke)
    }
    fun text(c: Context, s: String, size: Float = 15f, color: Int = FG) = TextView(c).apply {
        text = s; textSize = size; setTextColor(color); typeface = font(c)
    }
    fun chip(c: Context, s: String, onClick: () -> Unit) = text(c, s, 13f).apply {
        background = box(c, radius = 20)
        setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8))
        setOnClickListener { onClick() }
    }
    fun icon(c: Context, res: Int, size: Int = 20, tint: Int = FG) = c.getDrawable(res)!!.mutate().apply {
        setTint(tint); setBounds(0, 0, dp(c, size), dp(c, size))
    }
    fun withIcon(v: TextView, res: Int, size: Int = 20) {
        v.setCompoundDrawablesRelative(icon(v.context, res, size), null, null, null)
        v.compoundDrawablePadding = dp(v.context, 12)
    }
    fun fadeIn(v: View) { v.alpha = 0f; v.animate().alpha(1f).setDuration(220).start() }
    fun row(c: Context, v: View, w: Int = ViewGroup.LayoutParams.MATCH_PARENT, top: Int = 8) =
        android.widget.LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(c, top) }
}
