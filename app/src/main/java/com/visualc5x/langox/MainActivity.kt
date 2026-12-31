package com.visualc5x.langox

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class Tab(var web: WebView? = null, var title: String = "New tab", var url: String = "", var icon: Bitmap? = null)

class MainActivity : Activity() {
    private val tabs = mutableListOf<Tab>()
    private var cur = 0
    private var omni: android.app.Dialog? = null
    private var unlocked = false
    private var asking = false
    private lateinit var content: FrameLayout
    private lateinit var address: EditText
    private lateinit var tabButton: TextView
    private lateinit var progress: ProgressBar
    private lateinit var hintBar: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(null)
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
        if (Store.flag("updates", true)) Updater.check(this, silent = true)
    }

    private fun askPassword() {
        if (asking) return
        asking = true
        unlocked = false
        content.visibility = View.INVISIBLE
        omni?.dismiss()
        Kit.closeAll()
        Kit.panel(this, "Unlock Lango X", R.drawable.i_lock, cancelable = false) { body, d ->
            val input = Kit.field(this, "Password", type = InputType.TYPE_TEXT_VARIATION_PASSWORD)
            body.addView(input, Ui.row(this, body))
            body.addView(Ui.text(this, "Forgot it? Uninstall the app. All data is erased.", 11.5f, Ui.DIM), Ui.row(this, body))
            body.addView(Kit.button(this, "Unlock", R.drawable.i_key) {
                val wait = (Store.str("lockUntil", "0").toLong() - System.currentTimeMillis()) / 1000
                when {
                    wait > 0 -> input.error = "Wait $wait seconds"
                    Store.checkPassword(input.text.toString()) -> {
                        Store.set("fails", "0"); asking = false; d.dismiss(); start()
                    }
                    else -> {
                        val fails = Store.str("fails", "0").toInt() + 1
                        Store.set("fails", fails.toString())
                        if (fails >= 3) Store.set("lockUntil", (System.currentTimeMillis() + (fails - 2) * 30_000L).toString())
                        input.error = "Wrong password"
                    }
                }
            }, Ui.row(this, body, top = 12))
            d.setOnKeyListener { _, code, _ ->
                if (code == KeyEvent.KEYCODE_BACK) { moveTaskToBack(true); true } else false
            }
        }
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun button(res: Int, label: String, onClick: () -> Unit) = ImageButton(this).apply {
        setImageDrawable(Ui.icon(context, res))
        contentDescription = label
        background = null
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        setOnClickListener { onClick() }
        Ui.press(this, circle = true)
    }

    private fun input(hint: String, onGo: (String) -> Unit) = EditText(this).apply {
        this.hint = hint
        setSingleLine()
        textSize = 14f
        typeface = Ui.font(context)
        setTextColor(Ui.FG); setHintTextColor(Ui.DIM)
        imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        setOnEditorActionListener { _, _, _ -> onGo(text.toString()); true }
    }

    private fun build() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.BG); fitsSystemWindows = true }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        address = input("Search or type URL") { go(it) }.apply {
            isFocusable = false
            setOnClickListener { openOmni() }
            setCompoundDrawablesRelative(Ui.icon(context, R.drawable.i_settings_2, 18, Ui.DIM), null, null, null)
            compoundDrawablePadding = dp(10)
            background = Ui.box(context, radius = 22)
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        tabButton = Ui.text(this, "1", 13f).apply {
            gravity = Gravity.CENTER; background = Ui.box(context, radius = 10); setOnClickListener { showTabs() }
            Ui.press(this, 10)
        }
        bar.addView(button(R.drawable.i_house, "Home") { open("") })
        bar.addView(address, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(button(R.drawable.i_plus, "New tab") { newTab() })
        bar.addView(tabButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        bar.addView(button(R.drawable.i_more_vertical, "Menu") { menu() })
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        hintBar = Ui.text(this, "", 13f).apply {
            background = Ui.box(context, radius = 14)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            visibility = View.GONE
            Ui.withIcon(this, R.drawable.i_search, 16)
        }
        content = FrameLayout(this)
        root.addView(bar)
        root.addView(progress, LinearLayout.LayoutParams(MATCH_PARENT, dp(2)))
        root.addView(hintBar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginStart = dp(8); marginEnd = dp(8) })
        root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun openOmni() {
        if (!unlocked) return
        val t = tabs[cur]
        val saved = Store.list("shortcuts").map { it.getString("name") to it.getString("url") }
        omni = Omni.show(this, t.url, t.title, saved) { go(it) }
    }

    private fun kindsPanel() {
        Kit.panel(this, "Search type (up to 2)", R.drawable.i_search, onClose = { if (unlocked) show(cur) }) { body, d ->
            fun draw() {
                body.removeAllViews()
                Search.kinds.forEach { k ->
                    val on = k in Search.picked
                    body.addView(Kit.row(this, Item(ic(k.icon), k.name, selected = on) { Search.toggle(k); draw() }), Ui.row(this, body, top = 6))
                }
                body.addView(Kit.button(this, "Done", R.drawable.i_check) { d.dismiss() }, Ui.row(this, body, top = 12))
            }
            draw()
        }
    }

    private fun settings() {
        SettingsPanel(this, { newTab(); open(it) }) { if (unlocked) { show(cur); notification() } }.show()
    }

    private fun ic(res: Int) = Ui.icon(this, res)

    private fun menu() = Kit.list(this, "Menu", R.drawable.i_more_vertical, listOf(
        Item(ic(R.drawable.i_settings), "Settings") { settings() },
        Item(ic(R.drawable.i_plus), "New tab") { newTab() },
        Item(ic(R.drawable.i_rotate_cw), "Reload") { tabs[cur].web?.reload() },
        Item(ic(R.drawable.i_arrow_right), "Forward") { tabs[cur].web?.goForward() },
        Item(ic(R.drawable.i_picture_in_picture_2), "Floating window") { float() },
        Item(ic(R.drawable.i_bookmark_plus), "Add to shortcuts") { addShortcut(tabs[cur].title, tabs[cur].url) },
        Item(ic(R.drawable.i_user_x), "New identity") { newIdentity() },
        Item(ic(R.drawable.i_shield_check), "Check my IP") { ipCheck() },
        Item(ic(R.drawable.i_power), "Wipe and exit") { panic() },
    ))

    private fun ipCheck() { newTab(); open("https://check.torproject.org") }

    private fun newIdentity() {
        stopService(Intent(this, FloatService::class.java))
        clearSession()
        Net.apply(applicationContext)
        show(0)
        Kit.toast(this, "Fresh session started")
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

    private fun hideKeyboard(v: View) {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
        v.clearFocus()
    }

    private fun go(text: String) {
        if (text.isBlank()) return
        hideKeyboard(address)
        open(Search.resolve(text))
        if (!Store.flag("suggest", true)) return
        Thread {
            val fixed = Suggest.fix(text) ?: return@Thread
            runOnUiThread {
                if (isDestroyed || !unlocked) return@runOnUiThread
                hintBar.text = "Did you mean: $fixed ?"
                hintBar.visibility = View.VISIBLE
                Ui.fadeIn(hintBar)
                hintBar.setOnClickListener { hintBar.visibility = View.GONE; open(Search.resolve(fixed)) }
            }
        }.start()
    }

    private fun open(url: String) {
        hintBar.visibility = View.GONE
        val t = tabs[cur]
        if (url.isEmpty()) {
            t.web?.destroy(); t.web = null; t.url = ""; t.title = "New tab"; t.icon = null
            show(cur); return
        }
        if (!Net.safeToLoad()) { Kit.toast(this, Net.error); return }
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
                if (!url.startsWith("http")) return
                t.url = url
                t.icon = null
                if (t === tabs.getOrNull(cur)) address.setText(url)
            }
        }
        w.setOnLongClickListener {
            val type = w.hitTestResult.type
            if (type == WebView.HitTestResult.EDIT_TEXT_TYPE) return@setOnLongClickListener false
            w.evaluateJavascript(Web.AT_TOUCH) { result -> mediaMenu(w, result) }
            type == WebView.HitTestResult.IMAGE_TYPE || type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) {
                if (t === tabs.getOrNull(cur)) { progress.progress = p; progress.visibility = if (p < 100) View.VISIBLE else View.INVISIBLE }
            }
            override fun onReceivedTitle(v: WebView, title: String) { t.title = title }
            override fun onReceivedIcon(v: WebView, icon: Bitmap) { t.icon = icon }
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
                callback.invoke(origin, false, false)
        }
    }

    private fun mediaMenu(w: WebView, result: String) {
        if (!unlocked || !result.startsWith("{")) return
        val found = JSONObject(result)
        val image = found.optString("image")
        val video = found.optString("video")
        val link = found.optString("link")
        val agent = w.settings.userAgentString
        val media = video.ifEmpty { image }
        val items = mutableListOf<Item>()
        if (link.startsWith("http")) {
            items.add(Item(ic(R.drawable.i_plus), "Open link in new tab") { newTab(); open(link) })
            items.add(Item(ic(R.drawable.i_link), "Copy link address") { Media.copyText(this, link) })
        }
        if (media.isNotEmpty()) {
            val kind = if (video.isNotEmpty()) "video" else if (image.substringBefore('?').endsWith(".gif", true)) "GIF" else "image"
            if (media.startsWith("http")) {
                items.add(Item(ic(R.drawable.i_copy), "Open $kind in new tab") { newTab(); open(media) })
                items.add(Item(ic(R.drawable.i_link), "Copy $kind address") { Media.copyText(this, media) })
            }
            if (video.isEmpty()) {
                items.add(Item(ic(R.drawable.i_image), "Preview $kind") { preview(media, agent) })
                items.add(Item(ic(R.drawable.i_copy), "Copy $kind") { Media.copyImage(this, media, agent) })
                if (media.startsWith("http")) items.add(Item(ic(R.drawable.i_search), "Search $kind with Google Lens") {
                    newTab(); open("https://lens.google.com/uploadbyurl?url=" + Uri.encode(media))
                })
            }
            items.add(Item(ic(R.drawable.i_download), "Download $kind") { Media.download(this, media, agent) })
            items.add(Item(ic(R.drawable.i_arrow_right), "Share $kind") { Media.share(this, media, agent) })
        }
        if (items.isEmpty()) return
        Kit.list(this, Web.host(media.ifEmpty { link }).take(40), R.drawable.i_image, items)
    }

    private fun preview(url: String, agent: String) {
        Kit.panel(this, "Preview", R.drawable.i_image) { body, _ ->
            val view = Web.create(this)
            view.settings.userAgentString = agent
            view.webViewClient = Web.Client()
            body.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, dp(360)))
            val safe = android.text.TextUtils.htmlEncode(url)
            view.loadDataWithBaseURL(tabs[cur].url,
                "<body style='margin:0;background:#000;display:flex;height:100vh;align-items:center'><img src='$safe' style='width:100%'></body>",
                "text/html", "utf-8", null)
        }
    }

    private fun show(i: Int) {
        cur = i.coerceIn(0, tabs.size - 1)
        val t = tabs[cur]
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
            setPadding(dp(18), dp(28), dp(18), dp(28))
        }
        col.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_fg)
            background = Ui.box(context, 0xFF000000.toInt(), 32)
        }, LinearLayout.LayoutParams(dp(112), dp(112)))
        col.addView(Ui.text(this, "Lango X", 32f).apply { typeface = Ui.brand(context) }, Ui.row(this, col, WRAP_CONTENT, 14))
        col.addView(View(this).apply { setBackgroundColor(Ui.FG) }, LinearLayout.LayoutParams(dp(120), dp(3)).apply { topMargin = dp(4) })
        col.addView(Ui.text(this, "Super Private Browser", 12f, Ui.DIM), Ui.row(this, col, WRAP_CONTENT, 8))
        if (Net.error.isNotEmpty()) col.addView(Ui.text(this, Net.error, 13f, 0xFFE5A0A0.toInt()), Ui.row(this, col, WRAP_CONTENT))

        val searchBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(context, radius = 30)
            setPadding(dp(8), dp(6), dp(6), dp(6))
        }
        val engines = Search.all()
        searchBox.addView(Kit.expander(this, Search.badge(this, Search.current()), Search.current().name) { closed ->
            Kit.list(this, "Search engine", R.drawable.i_globe, engines.map { e ->
                Item(Search.badge(this, e), e.name, selected = e.name == Search.current().name) { Store.set("engine", e.name); show(cur) }
            }, onClose = closed)
        })
        val search = input("Search privately") { go(it) }.apply { background = null; setPadding(dp(10), dp(10), dp(6), dp(10)) }
        searchBox.addView(search, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        searchBox.addView(button(R.drawable.i_search, "Search") { go(search.text.toString()) })
        col.addView(searchBox, Ui.row(this, col, top = 22))

        val types = Ui.chip(this, Search.picked.joinToString(" + ") { it.name }) { kindsPanel() }
        types.setCompoundDrawablesRelative(Ui.icon(this, Search.picked[0].icon, 16), null, Ui.icon(this, R.drawable.i_list, 16), null)
        types.compoundDrawablePadding = dp(10)
        col.addView(types, Ui.row(this, col, WRAP_CONTENT, 12))

        label(col, "QUICK ACTIONS")
        grid(col, listOf(
            Triple(ic(R.drawable.i_plus), "New tab") { newTab() },
            Triple(ic(R.drawable.i_copy), "Tabs") { showTabs() },
            Triple(ic(R.drawable.i_user_x), "Identity") { newIdentity() },
            Triple(ic(R.drawable.i_shield_check), "My IP") { ipCheck() },
            Triple(ic(R.drawable.i_picture_in_picture_2), "Float") { float() },
            Triple(ic(R.drawable.i_key), "Lock") { lockNow() },
            Triple(ic(R.drawable.i_settings), "Settings") { settings() },
            Triple(ic(R.drawable.i_power), "Exit") { panic() },
        ))

        label(col, "CONNECTION")
        val modes = listOf("direct" to "Direct", "proxy" to "Proxy", "config" to "Config", "tor" to "Tor")
        val now = modes.firstOrNull { it.first == Store.str("mode", "direct") } ?: modes[0]
        val status = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(context)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        status.addView(Kit.expander(this, ic(R.drawable.i_route), now.second) { closed ->
            Kit.list(this, "Connection", R.drawable.i_route, modes.map { m ->
                Item(ic(R.drawable.i_network), m.second, selected = m == now) {
                    Store.set("mode", m.first); Net.apply(applicationContext); show(cur)
                }
            }, onClose = closed)
        })
        status.addView(Ui.text(this, "${AdBlock.count.get()} trackers blocked", 12f, Ui.DIM).apply { gravity = Gravity.END },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        col.addView(status, Ui.row(this, col))

        label(col, "SHORTCUTS")
        val shortcuts = Store.list("shortcuts")
        val tiles = shortcuts.mapIndexed { i, s ->
            val name = s.getString("name")
            val letter: android.graphics.drawable.Drawable = Badge(name.take(1).uppercase(), Search.color(name))
            Triple(letter, name) { open(s.getString("url")) }
        }.toMutableList()
        if (shortcuts.size < 10) tiles.add(Triple(ic(R.drawable.i_plus), "Add") { addShortcut("", "") })
        grid(col, tiles) { i ->
            if (i >= shortcuts.size) return@grid
            Kit.list(this, shortcuts[i].getString("name"), R.drawable.i_bookmark_plus, listOf(
                Item(ic(R.drawable.i_trash_2), "Remove shortcut") {
                    Store.saveList("shortcuts", shortcuts.filterIndexed { x, _ -> x != i }); show(cur)
                }))
        }
        return ScrollView(this).apply { addView(col) }
    }

    private fun label(col: LinearLayout, text: String) =
        col.addView(Ui.text(this, text, 11f, Ui.DIM).apply { gravity = Gravity.CENTER }, Ui.row(this, col, top = 24))

    private fun grid(col: LinearLayout, tiles: List<Triple<android.graphics.drawable.Drawable, String, () -> Unit>>,
                     onLong: ((Int) -> Unit)? = null) {
        tiles.chunked(4).forEachIndexed { r, part ->
            val row = LinearLayout(this).apply { weightSum = 4f; gravity = Gravity.CENTER_HORIZONTAL }
            part.forEachIndexed { c, (icon, name, action) ->
                val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
                cell.addView(ImageView(this).apply {
                    setImageDrawable(icon)
                    background = Ui.box(context, radius = 18)
                    val pad = if (icon is Badge) dp(9) else dp(16)
                    setPadding(pad, pad, pad, pad)
                    contentDescription = name
                    setOnClickListener { action() }
                    if (onLong != null) setOnLongClickListener { onLong(r * 4 + c); true }
                    Ui.press(this)
                }, LinearLayout.LayoutParams(dp(56), dp(56)))
                cell.addView(Ui.text(this, name, 11f, Ui.DIM).apply { gravity = Gravity.CENTER; maxLines = 1 },
                    LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
                row.addView(cell, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            }
            col.addView(row, Ui.row(this, col, top = 10))
        }
    }

    private fun lockNow() {
        if (Store.locked) askPassword() else Kit.toast(this, "Set a password in Settings first")
    }

    private fun addShortcut(name: String, url: String) {
        val list = Store.list("shortcuts")
        if (list.size >= 10) { Kit.toast(this, "Up to 10 shortcuts"); return }
        Kit.panel(this, "New shortcut", R.drawable.i_bookmark_plus) { body, d ->
            val n = Kit.field(this, "Name", if (url.isEmpty()) "" else name, InputType.TYPE_TEXT_VARIATION_NORMAL)
            val u = Kit.field(this, "Address", url)
            body.addView(n, Ui.row(this, body))
            body.addView(u, Ui.row(this, body))
            body.addView(Kit.button(this, "Create", R.drawable.i_check) {
                var a = u.text.toString().trim()
                if (a.isEmpty()) return@button
                if (!a.contains("://")) a = "https://$a"
                list.add(JSONObject().put("name", n.text.toString().ifBlank { Web.host(a) }).put("url", a))
                Store.saveList("shortcuts", list)
                d.dismiss()
                if (tabs[cur].url.isEmpty()) show(cur)
            }, Ui.row(this, body, top = 12))
        }
    }

    private fun newTab() { tabs.add(Tab()); hintBar.visibility = View.GONE; show(tabs.size - 1) }

    private fun showTabs() {
        Kit.panel(this, "Tabs", R.drawable.i_copy) { body, d ->
            tabs.forEachIndexed { i, t ->
                val icon: android.graphics.drawable.Drawable = t.icon?.let { BitmapDrawable(resources, it) }
                    ?: Search.forUrl(t.url)?.let { Search.badge(this, it) }
                    ?: if (t.url.isEmpty()) Search.badge(this, Search.engines[0])
                    else Badge(Web.host(t.url).removePrefix("www.").take(1).uppercase(), Search.color(Web.host(t.url)))
                val close = ImageView(this).apply {
                    setImageDrawable(ic(R.drawable.i_x))
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    Ui.press(this, circle = true)
                    setOnClickListener {
                        d.dismiss()
                        t.web?.let { w -> content.removeView(w); w.destroy() }
                        tabs.removeAt(i)
                        if (tabs.isEmpty()) tabs.add(Tab())
                        if (i < cur) cur--
                        show(cur)
                        showTabs()
                    }
                }
                body.addView(Kit.row(this, Item(icon, t.title, t.url.take(60), i == cur) { d.dismiss(); show(i) }, close), Ui.row(this, body))
            }
            body.addView(Kit.button(this, "New tab", R.drawable.i_plus) { d.dismiss(); newTab() }, Ui.row(this, body, top = 14))
        }
    }

    private fun float() {
        if (!Settings.canDrawOverlays(this)) {
            Kit.toast(this, "Allow display over other apps")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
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
            .setContentText("Private session is open").setVisibility(Notification.VISIBILITY_SECRET)
            .setContentIntent(pi).setOngoing(true).build())
    }

    private fun panic() {
        stopService(Intent(this, FloatService::class.java))
        clearSession()
        tabs.clear()
        getSystemService(NotificationManager::class.java).cancel(1)
        finishAndRemoveTask()
    }

    override fun onRestart() {
        super.onRestart()
        if (unlocked) { show(cur); notification() } else if (Store.locked) askPassword()
    }

    override fun onStop() {
        super.onStop()
        if (!unlocked || tabs.isEmpty()) return
        val left = !isChangingConfigurations
        if (left && Store.flag("autowipe", false)) { Kit.closeAll(); clearSession(); show(0) }
        val saved = if (Store.flag("restore", false))
            tabs.filter { it.url.isNotEmpty() }.map { JSONObject().put("t", it.title).put("u", it.url) } else emptyList()
        Store.saveList("tabs", saved)
    }

    override fun onDestroy() {
        omni?.dismiss()
        Kit.closeAll()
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
