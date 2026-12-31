package com.visualc5x.langox

import android.app.Activity
import android.app.Dialog
import android.view.WindowManager
import android.widget.LinearLayout
import org.json.JSONObject

class SettingsPanel(private val a: Activity, private val openLink: (String) -> Unit, private val onClose: () -> Unit) {
    private lateinit var col: LinearLayout
    private var netChanged = false

    private val modes = listOf("direct" to "Direct", "proxy" to "Proxy", "config" to "Config (VLESS and more)", "tor" to "Tor network")

    private var panel: Dialog? = null

    fun show(): Dialog = Kit.panel(a, "Settings", R.drawable.i_settings, onClose = {
        if (netChanged) {
            Net.apply(a.applicationContext)
            Kit.toast(a, Net.error)
        }
        onClose()
    }) { body, d -> panel = d; col = body; build() }

    private fun build() {
        col.removeAllViews()
        section("Connection")
        val mode = modes.indexOfFirst { it.first == Store.str("mode", "direct") }.coerceAtLeast(0)
        choice("Connection mode", R.drawable.i_network, modes.map { Item(Ui.icon(a, R.drawable.i_route), it.second) {} }, mode) {
            Store.set("mode", modes[it].first); netChanged = true
        }
        item(R.drawable.i_link, "Proxy address", Store.str("proxy").ifEmpty { "socks5://host:port or http://user:pass@host:port" }) {
            Kit.ask(a, "Proxy address", Store.str("proxy")) { Store.set("proxy", it); netChanged = true; build() }
        }
        item(R.drawable.i_plus, "Add config", "vless, vmess, trojan, ss. One link per line") {
            Kit.ask(a, "Config links", multi = true) { text -> addConfigs(text); build() }
        }
        val configs = Store.list("configs")
        if (configs.isNotEmpty()) {
            val active = Store.str("active", "0").toInt().coerceIn(0, configs.size - 1)
            choice("Active config", R.drawable.i_list,
                configs.map { Item(Ui.icon(a, R.drawable.i_network), it.getString("name")) {} }, active) {
                Store.set("active", it.toString()); netChanged = true
            }
            item(R.drawable.i_trash_2, "Delete active config", configs[active].getString("name")) {
                Store.saveList("configs", configs.filterIndexed { i, _ -> i != active })
                Store.set("active", "0"); netChanged = true; build()
            }
        }
        toggle(R.drawable.i_layers, "Tor through active config", "torChain", false, net = true)

        section("Search")
        val engines = Search.all()
        choice("Search engine", R.drawable.i_globe, engines.map { Item(Search.badge(a, it), it.name) {} },
            engines.indexOfFirst { it.name == Search.current().name }) { Store.set("engine", engines[it].name) }
        item(R.drawable.i_file_code, "Custom engine", Store.str("custom").ifEmpty { "Any address containing %s" }) {
            Kit.ask(a, "Address with %s", Store.str("custom")) { Store.set("custom", it); build() }
        }
        toggle(R.drawable.i_eye_off, "Safe Search", "safe", false)
        toggle(R.drawable.i_search, "Did you mean suggestions", "suggest", true)

        section("Privacy and security")
        toggle(R.drawable.i_shield, "Ad and tracker blocker", "adblock", true)
        toggle(R.drawable.i_code, "JavaScript", "js", true)
        toggle(R.drawable.i_lock, "HTTPS only", "https", true)
        toggle(R.drawable.i_eraser, "Remove tracking parameters", "strip", true)
        toggle(R.drawable.i_fingerprint, "Anti fingerprinting", "antifp", true)
        toggle(R.drawable.i_flame, "Wipe when leaving", "autowipe", false)
        val blocked = Store.flag("secure", true)
        col.addView(Kit.row(a, Item(Ui.icon(a, R.drawable.i_camera_off), "Allow screenshots") {
            Store.set("secure", !blocked)
            listOfNotNull(a.window, panel?.window).forEach {
                if (blocked) it.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else it.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            build()
        }, Kit.switch(a, !blocked)), Ui.row(a, col))
        toggle(R.drawable.i_copy, "Keep tabs after closing", "restore", false)
        item(R.drawable.i_key, "App password", if (Store.locked) "On. Tap to change" else "Off") {
            Kit.ask(a, "New password", password = true) { Store.setPassword(it); build() }
        }

        if (Store.locked) item(R.drawable.i_trash_2, "Remove password", "Asks for the current password") {
            Kit.ask(a, "Current password", password = true) {
                if (Store.checkPassword(it)) { Store.setPassword(""); Kit.toast(a, "Password removed") }
                else Kit.toast(a, "Wrong password")
                build()
            }
        }

        section("Updates")
        toggle(R.drawable.i_bell, "Check on app start", "updates", true)
        item(R.drawable.i_download, "Check for update", "Installed version " + Updater.installed(a)) {
            Updater.check(a, silent = false)
        }

        item(R.drawable.i_link, "All releases", Updater.REPO + "/releases") { panel?.dismiss(); openLink(Updater.REPO + "/releases") }
        item(R.drawable.i_code, "Repository", Updater.REPO) { panel?.dismiss(); openLink(Updater.REPO) }

        section("Appearance")
        val font = Ui.fonts.indexOfFirst { it.second == Store.str("font", "jetbrains") }.coerceAtLeast(0)
        choice("Font", R.drawable.i_type, Ui.fonts.map { Item(Ui.icon(a, R.drawable.i_type), it.first) {} }, font) {
            Store.set("font", Ui.fonts[it].second)
        }
        toggle(R.drawable.i_bell, "Notification", "notify", false)
    }

    private fun addConfigs(text: String) {
        val list = Store.list("configs")
        var bad = 0
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { link ->
            try {
                Net.parse(link)
                val name = android.net.Uri.decode(link.substringAfter('#', ""))
                    .ifEmpty { link.substringBefore("://") + " " + (list.size + 1) }
                list.add(JSONObject().put("name", name).put("link", link))
            } catch (e: Exception) { bad++ }
        }
        Store.saveList("configs", list)
        netChanged = true
        if (bad > 0) Kit.toast(a, "$bad invalid link(s)")
    }

    private fun section(t: String) = col.addView(Ui.text(a, t.uppercase(), 11f, Ui.DIM), Ui.row(a, col, top = 18))

    private fun item(icon: Int, title: String, sub: String, onClick: () -> Unit) =
        col.addView(Kit.row(a, Item(Ui.icon(a, icon), title, sub) { onClick() }), Ui.row(a, col))

    private fun toggle(icon: Int, title: String, key: String, def: Boolean, net: Boolean = false) {
        val on = Store.flag(key, def)
        val row = Kit.row(a, Item(Ui.icon(a, icon), title) {
            Store.set(key, !on)
            if (net) netChanged = true
            build()
        }, Kit.switch(a, on))
        col.addView(row, Ui.row(a, col))
    }

    private fun choice(title: String, icon: Int, options: List<Item>, selected: Int, onPick: (Int) -> Unit) =
        item(icon, title, options.getOrNull(selected)?.label.orEmpty()) {
            Kit.list(a, title, icon, options.mapIndexed { i, o ->
                Item(o.icon, o.label, o.sub, i == selected) { onPick(i); build() }
            })
        }
}
