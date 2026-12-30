package com.visualc5x.langox

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import org.json.JSONObject

class SettingsActivity : Activity() {
    private lateinit var col: LinearLayout
    private var netChanged = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Store.flag("secure", true)) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        build()
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun build() {
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(32)) }
        col.addView(label(Ui.text(this, "settings|تنظیمات", 24f), "settings|تنظیمات", 26))

        section("route|اتصال")
        val modes = listOf("direct" to "مستقیم", "proxy" to "پروکسی", "config" to "کانفیگ VLESS و بقیه", "tor" to "شبکه Tor")
        choice("network|حالت اتصال", modes.map { it.second }, modes.indexOfFirst { it.first == Store.str("mode", "direct") }) {
            Store.set("mode", modes[it].first); netChanged = true
        }
        item("link|آدرس پروکسی", Store.str("proxy").ifEmpty { "socks5://host:port یا http://user:pass@host:port" }) {
            ask("آدرس پروکسی", Store.str("proxy")) { Store.set("proxy", it); netChanged = true }
        }
        item("plus|افزودن کانفیگ", "vless، vmess، trojan، ss. هر خط یک لینک") {
            ask("لینک‌ها", "", multi = true) { text ->
                val list = Store.list("configs")
                var bad = 0
                text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { link ->
                    try {
                        Net.parse(link)
                        val name = android.net.Uri.decode(link.substringAfter('#', "")).ifEmpty { link.substringBefore("://") + " " + (list.size + 1) }
                        list.add(JSONObject().put("name", name).put("link", link))
                    } catch (e: Exception) { bad++ }
                }
                Store.saveList("configs", list); netChanged = true
                if (bad > 0) toast("$bad لینک نادرست بود")
            }
        }
        val configs = Store.list("configs")
        if (configs.isNotEmpty()) {
            val active = Store.str("active", "0").toInt().coerceIn(0, configs.size - 1)
            choice("list|کانفیگ فعال", configs.map { it.getString("name") }, active) { Store.set("active", it.toString()); netChanged = true }
            item("trash_2|حذف کانفیگ فعال", configs[active].getString("name")) {
                Store.saveList("configs", configs.filterIndexed { i, _ -> i != active }); Store.set("active", "0"); netChanged = true; build()
            }
        }
        toggle("layers|Tor از داخل کانفیگ فعال", "torChain", false, net = true)

        section("search|جستجو")
        val names = Search.all().map { it.name }
        choice("globe|موتور جستجو", names, names.indexOf(Search.current().name)) { Store.set("engine", names[it]) }
        item("file_code|موتور سفارشی", Store.str("custom").ifEmpty { "آدرسی که %s دارد" }) {
            ask("آدرس با %s", Store.str("custom")) { Store.set("custom", it) }
        }
        toggle("eye_off|Safe Search", "safe", false)

        section("shield|حریم خصوصی و امنیت")
        toggle("shield|مسدودکننده تبلیغ و ردیاب", "adblock", true)
        toggle("code|اجرای JavaScript", "js", true)
        toggle("lock|فقط HTTPS", "https", true)
        toggle("eraser|حذف پارامترهای ردیابی", "strip", true)
        toggle("fingerprint|ضد اثر انگشت مرورگر", "antifp", true)
        toggle("timer|قفل خودکار هنگام خروج", "autolock", true)
        toggle("flame|پاک‌سازی هنگام خروج از برنامه", "autowipe", false)
        toggle("camera_off|جلوگیری از اسکرین‌شات", "secure", true)
        toggle("layers|نگه داشتن تب‌ها بعد از بستن", "restore", false)
        item("key|رمز برنامه", if (Store.locked) "فعال. خالی ذخیره کنید تا حذف شود" else "غیرفعال") {
            ask("رمز جدید", "", password = true) { Store.setPassword(it) }
        }

        section("type|ظاهر و اعلان")
        choice("type|فونت", Ui.fonts.map { it.first }, Ui.fonts.indexOfFirst { it.second == Store.str("font", "vazirmatn") }) {
            Store.set("font", Ui.fonts[it].second)
        }
        toggle("bell|اعلان", "notify", false)

        setContentView(ScrollView(this).apply { setBackgroundColor(Ui.BG); fitsSystemWindows = true; addView(col) })
        Ui.fadeIn(col)
    }

    /** Titles are written as "icon|text". */
    private fun <T : TextView> label(v: T, spec: String, size: Int = 20): T {
        val res = resources.getIdentifier("i_" + spec.substringBefore('|'), "drawable", packageName)
        v.text = spec.substringAfter('|')
        if (res != 0) Ui.withIcon(v, res, size)
        return v
    }

    private fun section(t: String) = col.addView(label(Ui.text(this, t, 13f, Ui.DIM), t, 16), Ui.row(this, col, top = 24))

    private fun item(title: String, sub: String, onClick: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.box(context)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(label(Ui.text(context, title), title))
            addView(Ui.text(context, sub, 12f, Ui.DIM).apply { maxLines = 2 })
            setOnClickListener { onClick() }
        }
        col.addView(box, Ui.row(this, col))
    }

    private fun toggle(title: String, key: String, def: Boolean, net: Boolean = false) {
        val s = Switch(this).apply {
            typeface = Ui.font(context); setTextColor(Ui.FG); textSize = 15f
            isChecked = Store.flag(key, def)
            background = Ui.box(context)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(12), dp(14))
            setOnCheckedChangeListener { _, v -> Store.set(key, v); if (net) netChanged = true }
        }
        label(s, title)
        col.addView(s, Ui.row(this, col))
    }

    private fun choice(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) =
        item(title, options.getOrElse(selected) { "" }) {
            AlertDialog.Builder(this).setTitle(title.substringAfter('|'))
                .setSingleChoiceItems(options.toTypedArray(), selected) { d, i -> onPick(i); d.dismiss(); build() }.show()
        }

    private fun ask(title: String, value: String, multi: Boolean = false, password: Boolean = false, done: (String) -> Unit) {
        val e = EditText(this).apply {
            setText(value)
            inputType = InputType.TYPE_CLASS_TEXT or when {
                password -> InputType.TYPE_TEXT_VARIATION_PASSWORD
                multi -> InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_TEXT_VARIATION_URI
            }
            if (multi) { minLines = 4; maxLines = 8 }
        }
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("ذخیره") { _, _ -> done(e.text.toString().trim()); build() }
            .setNegativeButton("لغو", null).show()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onStop() {
        super.onStop()
        if (netChanged) {
            netChanged = false
            Net.apply(applicationContext)
            if (Net.error.isNotEmpty()) toast(Net.error)
        }
    }
}
