package com.visualc5x.langox

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.PermissionRequest
import android.webkit.GeolocationPermissions
import org.json.JSONArray
import org.json.JSONObject

class Tab(var web: WebView? = null, var title: String = "تب جدید", var url: String = "", var icon: Bitmap? = null)

class MainActivity : Activity() {
    private val tabs = mutableListOf<Tab>()
    private var cur = 0
    private var sub = 0
    private var unlocked = false
    private lateinit var content: FrameLayout
    private lateinit var address: EditText
    private lateinit var tabButton: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(state: Bundle?) {
        super.onCreate(null)
        // Keep pages out of screenshots and the recent apps preview.
        if (Store.flag("secure", true)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        highRefresh()
        if (Store.flag("restore", false)) {
            val a = JSONArray(Store.str("tabs", "[]"))
            for (i in 0 until a.length()) a.getJSONObject(i).let { tabs.add(Tab(title = it.getString("t"), url = it.getString("u"))) }
        }
        if (tabs.isEmpty()) tabs.add(Tab())
        build()
        if (Store.locked) askPassword() else start()
    }

    @Suppress("DEPRECATION")
    private fun highRefresh() {
        val best = windowManager.defaultDisplay.supportedModes.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredRefreshRate = best.refreshRate }
    }

    private fun start() {
        unlocked = true
        content.visibility = View.VISIBLE
        show(cur)
        notification()
    }

    private var internal = false
    private var asking = false

    private fun askPassword() {
        if (asking) return
        asking = true
        unlocked = false
        content.visibility = View.INVISIBLE
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val d = AlertDialog.Builder(this).setTitle("رمز Lango X").setView(input).setCancelable(false)
            .setMessage("اگر رمز را فراموش کرده‌اید، برنامه را پاک و دوباره نصب کنید.")
            .setPositiveButton("ورود", null).setNegativeButton("خروج") { _, _ -> finishAndRemoveTask() }.show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val wait = (Store.str("lockUntil", "0").toLong() - System.currentTimeMillis()) / 1000
            when {
                wait > 0 -> input.error = "$wait ثانیه صبر کنید"
                Store.checkPassword(input.text.toString()) -> {
                    Store.set("fails", "0"); asking = false; d.dismiss(); start()
                }
                else -> {
                    val fails = Store.str("fails", "0").toInt() + 1
                    Store.set("fails", fails.toString())
                    // Each wrong try after the third waits longer.
                    if (fails >= 3) Store.set("lockUntil", (System.currentTimeMillis() + (fails - 2) * 30_000L).toString())
                    input.error = "رمز اشتباه است"
                }
            }
        }
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun button(res: Int, label: String, onClick: () -> Unit) = ImageButton(this).apply {
        setImageDrawable(Ui.icon(context, res))
        contentDescription = label
        background = null
        minimumWidth = dp(42); minimumHeight = dp(42)
        setOnClickListener { onClick() }
    }

    private fun build() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.BG); fitsSystemWindows = true }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        address = EditText(this).apply {
            hint = "جستجو یا آدرس"
            setSingleLine()
            textSize = 14f
            typeface = Ui.font(context)
            setTextColor(Ui.FG); setHintTextColor(Ui.DIM)
            background = Ui.box(context, radius = 22)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setOnEditorActionListener { _, _, _ -> go(text.toString()); true }
        }
        tabButton = Ui.text(this, "1", 13f).apply {
            gravity = Gravity.CENTER; background = Ui.box(context, radius = 10); setOnClickListener { showTabs() }
        }
        bar.addView(button(R.drawable.i_home, "خانه") { open("") })
        bar.addView(address, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(tabButton, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginStart = dp(6) })
        bar.addView(button(R.drawable.i_more_vertical, "منو") { menu() })
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        content = FrameLayout(this)
        root.addView(bar)
        root.addView(progress, LinearLayout.LayoutParams(MATCH_PARENT, dp(2)))
        root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun menu() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val d = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(list) }).create()
        fun row(res: Int, label: String, action: () -> Unit) {
            val v = Ui.text(this, label).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = Ui.box(context)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setOnClickListener { d.dismiss(); action() }
            }
            Ui.withIcon(v, res)
            list.addView(v, Ui.row(this, list))
        }
        row(R.drawable.i_settings, "تنظیمات") { internal = true; startActivity(Intent(this, SettingsActivity::class.java)) }
        row(R.drawable.i_plus, "تب جدید") { newTab() }
        row(R.drawable.i_rotate_cw, "بارگذاری دوباره") { tabs[cur].web?.reload() }
        row(R.drawable.i_picture_in_picture_2, "پنجره شناور") { float() }
        row(R.drawable.i_bookmark_plus, "افزودن به میانبرها") { addShortcut(tabs[cur].title, tabs[cur].url) }
        row(R.drawable.i_user_x, "هویت جدید") { newIdentity() }
        row(R.drawable.i_shield, "بررسی IP") { newTab(); open("https://check.torproject.org") }
        row(R.drawable.i_flame, "پاک‌سازی و خروج") { panic() }
        d.show()
    }

    /** Closes every tab, erases site data and restarts the tunnel. */
    private fun newIdentity() {
        stopService(Intent(this, FloatService::class.java))
        clearSession()
        Net.apply(applicationContext)
        show(0)
        toast("نشست تازه شروع شد")
    }

    private fun clearSession() {
        Web.wipe(tabs.firstNotNullOfOrNull { it.web })
        content.removeAllViews()
        tabs.forEach { it.web?.destroy() }
        tabs.clear()
        tabs.add(Tab())
        cur = 0
        Store.set("tabs", "[]")
    }

    private fun go(text: String) {
        if (text.isBlank()) return
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(address.windowToken, 0)
        address.clearFocus()
        open(Search.resolve(text, sub))
    }

    private fun open(url: String) {
        val t = tabs[cur]
        if (url.isEmpty()) {
            t.web?.destroy(); t.web = null; t.url = ""; t.title = "تب جدید"; t.icon = null
            show(cur); return
        }
        if (!Net.safeToLoad()) { toast(Net.error); return }
        val target = Web.clean(url)
        t.url = target
        val web = t.web ?: makeWeb(t)
        show(cur)
        Net.whenReady { if (t.web === web) web.loadUrl(target, Web.headers) }
    }

    private fun makeWeb(t: Tab): WebView = Web.create(this).also { w ->
        t.web = w
        w.webViewClient = object : Web.Client() {
            override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                t.url = url
                if (t === tabs[cur]) address.setText(url)
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) {
                if (t === tabs[cur]) { progress.progress = p; progress.visibility = if (p < 100) View.VISIBLE else View.INVISIBLE }
            }
            override fun onReceivedTitle(v: WebView, title: String) { t.title = title }
            override fun onReceivedIcon(v: WebView, icon: Bitmap) { t.icon = icon }
            // Sites never get camera, microphone or location.
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
                callback.invoke(origin, false, false)
        }
    }

    private fun show(i: Int) {
        cur = i
        val t = tabs[i]
        tabButton.text = tabs.size.toString()
        address.setText(t.url)
        progress.visibility = View.INVISIBLE
        content.removeAllViews()
        if (t.url.isEmpty()) content.addView(home())
        else {
            val restored = t.web == null
            val w = t.web ?: makeWeb(t)
            content.addView(w, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            if (restored && Net.safeToLoad()) Net.whenReady { if (t.web === w) w.loadUrl(t.url, Web.headers) }
        }
        Ui.fadeIn(content)
    }

    private fun home(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }
        col.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_fg)
            background = Ui.box(context, 0xFF000000.toInt(), 36)
        }, LinearLayout.LayoutParams(dp(128), dp(128)))
        col.addView(Ui.text(this, "Lango X", 34f).apply { typeface = Ui.brand(context) }, Ui.row(this, col, WRAP_CONTENT, 18))
        col.addView(Ui.text(this, "بدون تاریخچه · " + mapOf("direct" to "اتصال مستقیم", "proxy" to "پروکسی",
            "config" to "کانفیگ", "tor" to "Tor")[Store.str("mode", "direct")], 12f, Ui.DIM), Ui.row(this, col, WRAP_CONTENT, 4))
        if (Net.error.isNotEmpty()) col.addView(Ui.text(this, Net.error, 13f, 0xFFE5A0A0.toInt()), Ui.row(this, col, WRAP_CONTENT))

        val search = EditText(this).apply {
            hint = "جستجو با " + Search.current().name
            setSingleLine(); textSize = 15f; typeface = Ui.font(context)
            setTextColor(Ui.FG); setHintTextColor(Ui.DIM)
            background = Ui.box(context, radius = 28)
            setPadding(dp(22), dp(16), dp(22), dp(16))
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            setOnEditorActionListener { _, _, _ -> go(text.toString()); true }
        }
        search.setCompoundDrawablesRelative(null, null, Ui.icon(this, R.drawable.i_search, 22), null)
        search.setOnTouchListener { v, e ->
            val rtl = v.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val onIcon = if (rtl) e.x < dp(56) else e.x > v.width - dp(56)
            if (e.action == MotionEvent.ACTION_UP && onIcon) { go(search.text.toString()); true } else false
        }
        col.addView(search, Ui.row(this, col, top = 24))

        val chips = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val views = mutableListOf<TextView>()
        fun paint() = views.forEachIndexed { i, v -> v.alpha = if (i == sub) 1f else 0.45f }
        Search.subs.forEachIndexed { i, s ->
            val chip = Ui.chip(this, s) { sub = i; paint() }
            views.add(chip)
            chips.addView(chip, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(3); marginEnd = dp(3) })
        }
        paint()
        col.addView(chips, Ui.row(this, col, top = 12))
        col.addView(Ui.chip(this, "موتور جستجو: " + Search.current().name) {
            val names = Search.all().map { it.name }.toTypedArray()
            AlertDialog.Builder(this).setItems(names) { _, i -> Store.set("engine", names[i]); show(cur) }.show()
        }.also { Ui.withIcon(it, R.drawable.i_globe, 16) }, Ui.row(this, col, WRAP_CONTENT, 12))

        val grid = GridLayout(this).apply { columnCount = 4 }
        val shortcuts = Store.list("shortcuts")
        shortcuts.forEachIndexed { i, s ->
            val name = s.getString("name")
            grid.addView(tile(name.take(1).uppercase(), name, { open(s.getString("url")) }) {
                AlertDialog.Builder(this).setMessage("$name حذف شود؟")
                    .setPositiveButton("حذف") { _, _ -> Store.saveList("shortcuts", shortcuts.filterIndexed { x, _ -> x != i }); show(cur) }
                    .setNegativeButton("نه", null).show()
            })
        }
        if (shortcuts.size < 10) grid.addView(tile("＋", "افزودن", { addShortcut("", "") }))
        col.addView(grid, Ui.row(this, col, WRAP_CONTENT, 28))
        return ScrollView(this).apply { addView(col) }
    }

    private fun tile(letter: String, label: String, onClick: () -> Unit, onLong: (() -> Unit)? = null) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(Ui.text(context, letter, 20f).apply { gravity = Gravity.CENTER; background = Ui.box(context, radius = 18) },
                LinearLayout.LayoutParams(dp(54), dp(54)))
            addView(Ui.text(context, label, 11f, Ui.DIM).apply { gravity = Gravity.CENTER; maxLines = 1 },
                LinearLayout.LayoutParams(dp(62), WRAP_CONTENT))
            setOnClickListener { onClick() }
            if (onLong != null) setOnLongClickListener { onLong(); true }
        }

    private fun addShortcut(name: String, url: String) {
        val list = Store.list("shortcuts")
        if (list.size >= 10) { toast("حداکثر ۱۰ میانبر"); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), 0, dp(20), 0) }
        val n = EditText(this).apply { hint = "اسم"; setText(if (url.isEmpty()) "" else name) }
        val u = EditText(this).apply { hint = "آدرس"; setText(url); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        box.addView(n); box.addView(u)
        AlertDialog.Builder(this).setTitle("میانبر جدید").setView(box).setPositiveButton("ذخیره") { _, _ ->
            var a = u.text.toString().trim()
            if (a.isEmpty()) return@setPositiveButton
            if (!a.contains("://")) a = "https://$a"
            list.add(JSONObject().put("name", n.text.toString().ifBlank { Web.host(a) }).put("url", a))
            Store.saveList("shortcuts", list)
            if (tabs[cur].url.isEmpty()) show(cur)
        }.setNegativeButton("لغو", null).show()
    }

    private fun newTab() { tabs.add(Tab()); show(tabs.size - 1) }

    private fun showTabs() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val d = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(list) })
            .setPositiveButton("تب جدید") { _, _ -> newTab() }.create()
        tabs.forEachIndexed { i, t ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = Ui.box(context, stroke = if (i == cur) Ui.FG else Ui.LINE)
                setPadding(dp(14), dp(8), dp(4), dp(8))
                setOnClickListener { d.dismiss(); show(i) }
            }
            row.addView(ImageView(this).apply {
                setImageDrawable(t.icon?.let { BitmapDrawable(resources, it) } ?: getDrawable(R.drawable.ic_stat))
            }, LinearLayout.LayoutParams(dp(22), dp(22)))
            row.addView(Ui.text(this, t.title, 14f).apply { maxLines = 1; setPadding(dp(12), 0, dp(12), 0) },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(button(R.drawable.i_x, "بستن") {
                d.dismiss()
                t.web?.let { content.removeView(it); it.destroy() }
                tabs.removeAt(i)
                if (tabs.isEmpty()) tabs.add(Tab())
                if (i < cur) cur--
                show(cur.coerceIn(0, tabs.size - 1))
                showTabs()
            })
            list.addView(row, Ui.row(this, list))
        }
        d.show()
    }

    private fun float() {
        if (!Settings.canDrawOverlays(this)) {
            toast("اجازه نمایش روی برنامه‌ها را بدهید")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        internal = true
        startService(Intent(this, FloatService::class.java).putExtra("url", tabs[cur].url))
        moveTaskToBack(true)
    }

    private fun notification() {
        val nm = getSystemService(NotificationManager::class.java)
        if (!Store.flag("notify", false)) { nm.cancel(1); return }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        nm.createNotificationChannel(NotificationChannel("lx", "Lango X", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(1, Notification.Builder(this, "lx").setSmallIcon(R.drawable.ic_stat).setContentTitle("Lango X")
            .setContentText("مرور خصوصی باز است").setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(pi).setOngoing(true).build())
    }

    private fun panic() {
        stopService(Intent(this, FloatService::class.java))
        Web.wipe(tabs.firstNotNullOfOrNull { it.web })
        tabs.forEach { it.web?.destroy() }
        tabs.clear()
        Store.set("tabs", "[]")
        getSystemService(NotificationManager::class.java).cancel(1)
        finishAndRemoveTask()
    }

    private fun toast(s: String) { if (s.isNotEmpty()) Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }

    override fun onRestart() {
        super.onRestart()
        internal = false
        if (unlocked) { show(cur); notification() } else if (Store.locked) askPassword()
    }

    override fun onStop() {
        super.onStop()
        if (!unlocked || tabs.isEmpty()) return
        val left = !internal && !isChangingConfigurations
        if (left && Store.flag("autowipe", false)) { clearSession(); show(0) }
        if (left && Store.locked && Store.flag("autolock", true)) { unlocked = false; content.visibility = View.INVISIBLE }
        val saved = if (Store.flag("restore", false))
            tabs.filter { it.url.isNotEmpty() }.map { JSONObject().put("t", it.title).put("u", it.url) } else emptyList()
        Store.saveList("tabs", saved)
    }

    override fun onDestroy() {
        if (isFinishing) {
            tabs.forEach { it.web?.destroy() }
            Web.wipe(null)
            getSystemService(NotificationManager::class.java).cancel(1)
        }
        super.onDestroy()
    }

    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        if (code != KeyEvent.KEYCODE_BACK || tabs.isEmpty()) return super.onKeyDown(code, e)
        val w = tabs[cur].web
        when {
            w != null && w.canGoBack() -> w.goBack()
            tabs[cur].url.isNotEmpty() -> open("")
            else -> moveTaskToBack(true)
        }
        return true
    }
}
