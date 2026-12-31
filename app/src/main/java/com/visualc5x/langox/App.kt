package com.visualc5x.langox

import android.app.Application
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.StateListAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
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
        java.io.File(applicationInfo.dataDir, "app_webview").deleteRecursively()
        cacheDir.deleteRecursively()
        AdBlock.load(this)
        Suggest.load(this)
        Net.apply(this)
    }
}

object Store {
    lateinit var p: SharedPreferences
    fun init(c: Context) { p = c.getSharedPreferences("lx", Context.MODE_PRIVATE) }
    fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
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

class Kind(val name: String, val icon: Int, val words: String = "", val media: String = "")

class Engine(val name: String, val url: String, val safeOff: String = "")

object Search {
    val engines = listOf(
        Engine("Lango", "https://lite.duckduckgo.com/lite/?q=%s", "&kp=-2"),
        Engine("Google", "https://www.google.com/search?q=%s", "&safe=off"),
        Engine("Brave", "https://search.brave.com/search?q=%s", "&safesearch=off"),
        Engine("Bing", "https://www.bing.com/search?q=%s", "&adlt=off"),
        Engine("DuckDuckGo", "https://duckduckgo.com/?q=%s", "&kp=-2"),
        Engine("Yahoo", "https://search.yahoo.com/search?p=%s", "&vm=p"),
        Engine("Yandex", "https://yandex.com/search/?text=%s"),
        Engine("Startpage", "https://www.startpage.com/sp/search?query=%s", "&qadf=none"),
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
        Engine("Spotify", "https://open.spotify.com/search/%s"),
        Engine("SoundCloud", "https://soundcloud.com/search?q=%s"),
        Engine("Reddit", "https://www.reddit.com/search/?q=%s"),
        Engine("Stack Overflow", "https://stackoverflow.com/search?q=%s"),
        Engine("GitLab", "https://gitlab.com/search?search=%s"),
        Engine("npm", "https://www.npmjs.com/search?q=%s"),
        Engine("PyPI", "https://pypi.org/search/?q=%s"),
        Engine("Google Play", "https://play.google.com/store/search?q=%s"),
        Engine("Steam", "https://store.steampowered.com/search/?term=%s"),
        Engine("IMDb", "https://www.imdb.com/find/?q=%s"),
        Engine("Pinterest", "https://www.pinterest.com/search/pins/?q=%s"),
        Engine("Twitch", "https://www.twitch.tv/search?term=%s"),
        Engine("X", "https://x.com/search?q=%s"),
        Engine("Amazon", "https://www.amazon.com/s?k=%s"),
        Engine("eBay", "https://www.ebay.com/sch/i.html?_nkw=%s"),
        Engine("Aparat", "https://www.aparat.com/search/%s"),
    )
    val kinds = listOf(
        Kind("Web", R.drawable.i_globe),
        Kind("Images", R.drawable.i_image, media = "images"),
        Kind("GIFs", R.drawable.i_film, "gif", "images"),
        Kind("Videos", R.drawable.i_video, media = "videos"),
        Kind("News", R.drawable.i_newspaper, media = "news"),
        Kind("Shorts", R.drawable.i_clapperboard, "shorts", "videos"),
        Kind("Stickers", R.drawable.i_sticker, "sticker", "images"),
        Kind("Wallpapers", R.drawable.i_wallpaper, "wallpaper", "images"),
        Kind("PNG", R.drawable.i_shapes, "transparent png", "images"),
        Kind("Icons", R.drawable.i_box, "icon svg", "images"),
        Kind("Memes", R.drawable.i_smile, "meme", "images"),
        Kind("Music", R.drawable.i_music, "music"),
        Kind("PDF", R.drawable.i_file_text, "filetype:pdf"),
        Kind("Books", R.drawable.i_book, "book"),
        Kind("Papers", R.drawable.i_graduation_cap, "research paper"),
        Kind("Code", R.drawable.i_code, "source code github"),
        Kind("Maps", R.drawable.i_map, "map"),
        Kind("Shopping", R.drawable.i_shopping_bag, "buy price"),
        Kind("Forums", R.drawable.i_message_circle, "forum discussion"),
        Kind("Social", R.drawable.i_users, "profile social"),
    )
    val picked = mutableListOf(kinds[0])

    fun toggle(k: Kind) {
        if (k in picked) picked.remove(k)
        else {
            if (k.name == "Web") picked.clear() else picked.removeAll { it.name == "Web" }
            if (picked.size == 2) picked.removeAt(0)
            picked.add(k)
        }
        if (picked.isEmpty()) picked.add(kinds[0])
    }

    fun all(): List<Engine> {
        val custom = Store.str("custom")
        return if (custom.contains("%s")) engines + Engine("Custom", custom) else engines
    }
    private val colors = intArrayOf(0xFFE8643C.toInt(), 0xFF3B82F6.toInt(), 0xFF10B981.toInt(), 0xFF8B5CF6.toInt(),
        0xFFEF4444.toInt(), 0xFF0EA5E9.toInt(), 0xFFD97706.toInt(), 0xFFDB2777.toInt())
    fun color(name: String) = colors[Math.floorMod(name.hashCode(), colors.size)]
    fun badge(c: Context, e: Engine): Drawable {
        if (e.name == "Lango") return LayerDrawable(arrayOf(Ui.box(c, 0xFF000000.toInt(), 8), c.getDrawable(R.drawable.ic_fg)!!))
        return try {
            c.assets.open("engines/${e.name}.png").use { BitmapDrawable(c.resources, BitmapFactory.decodeStream(it)!!) }
        } catch (ex: Exception) { Badge(e.name.take(1), color(e.name)) }
    }
    fun forUrl(url: String): Engine? {
        val host = Uri.parse(url).host.orEmpty()
        fun domain(e: Engine) = Uri.parse(e.url).host.orEmpty().removePrefix("www.").removePrefix("search.")
        return engines.drop(1).filter { host == domain(it) || host.endsWith("." + domain(it)) }.maxByOrNull { domain(it).length }
    }
    fun current() = all().firstOrNull { it.name == Store.str("engine") } ?: engines[0]

    fun resolve(input: String): String {
        val t = input.trim()
        if (t.startsWith("http://") || t.startsWith("https://")) return t
        val plain = picked.all { it.name == "Web" }
        if (!t.contains(' ') && t.contains('.') && plain) return "https://$t"
        val e = current()
        val words = (listOf(t) + picked.map { it.words }).filter { it.isNotEmpty() }.joinToString(" ")
        val q = Uri.encode(words)
        val media = picked.firstOrNull { it.media.isNotEmpty() }?.media.orEmpty()
        var url = when {
            media.isEmpty() -> e.url.replace("%s", q)
            e.name == "Google" -> "https://www.google.com/search?q=$q&tbm=" +
                mapOf("images" to "isch", "videos" to "vid", "news" to "nws")[media] +
                if (picked.any { it.name == "GIFs" }) "&tbs=itp:animated" else ""
            e.name == "Bing" -> "https://www.bing.com/$media/search?q=$q"
            e.name == "Brave" -> "https://search.brave.com/$media?q=$q"
            e.name == "DuckDuckGo" || e.name == "Lango" -> "https://duckduckgo.com/?q=$q&iax=$media&ia=$media"
            else -> e.url.replace("%s", Uri.encode("$words $media"))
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

    val fonts = listOf("JetBrains Mono" to "jetbrains", "IBM Plex Mono" to "plexmono", "Vazirmatn" to "vazirmatn", "System" to "")
    fun font(c: Context): Typeface {
        val f = Store.str("font", "jetbrains")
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
        press(this, 20)
    }
    fun icon(c: Context, res: Int, size: Int = 20, tint: Int = FG) = c.getDrawable(res)!!.mutate().apply {
        setTint(tint); setBounds(0, 0, dp(c, size), dp(c, size))
    }
    fun withIcon(v: TextView, res: Int, size: Int = 20) {
        v.setCompoundDrawablesRelative(icon(v.context, res, size), null, null, null)
        v.compoundDrawablePadding = dp(v.context, 12)
    }
    fun press(v: View, radius: Int = 18, circle: Boolean = false) {
        v.isClickable = true
        val mask = box(v.context, 0xFFFFFFFF.toInt(), radius)
        if (circle) mask.shape = GradientDrawable.OVAL
        v.foreground = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), null, mask)
        v.stateListAnimator = StateListAnimator().apply {
            fun to(x: Float) = AnimatorSet().apply {
                playTogether(ObjectAnimator.ofFloat(v, "scaleX", x), ObjectAnimator.ofFloat(v, "scaleY", x))
                duration = 110
            }
            addState(intArrayOf(android.R.attr.state_pressed), to(0.94f))
            addState(intArrayOf(), to(1f))
        }
    }
    fun fadeIn(v: View) { v.alpha = 0f; v.animate().alpha(1f).setDuration(220).start() }
    fun row(c: Context, v: View, w: Int = ViewGroup.LayoutParams.MATCH_PARENT, top: Int = 8) =
        android.widget.LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(c, top) }
}
