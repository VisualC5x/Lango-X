package com.visualc5x.langox

import android.app.Activity
import android.app.Dialog
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

object Omni {
    fun show(a: Activity, url: String, title: String, shortcuts: List<Pair<String, String>>, onGo: (String) -> Unit): Dialog {
        fun dp(v: Int) = Ui.dp(a, v)
        val d = Dialog(a, R.style.Lx)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            fitsSystemWindows = true
            setPadding(dp(10), dp(10), dp(10), 0)
        }
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        val input = EditText(a).apply {
            hint = "Search " + Search.current().name + " or type URL"
            setSingleLine()
            textSize = 15f
            typeface = Ui.font(a)
            setTextColor(Ui.FG); setHintTextColor(Ui.DIM)
            background = null
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        fun submit(text: String) { d.dismiss(); onGo(text) }
        input.setOnEditorActionListener { _, _, _ -> submit(input.text.toString()); true }

        fun icon(res: Int, label: String, onClick: () -> Unit) = ImageView(a).apply {
            setImageDrawable(Ui.icon(a, res))
            contentDescription = label
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            setOnClickListener { onClick() }
            Ui.press(this, 21)
        }

        val box = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(a, radius = 28)
            setPadding(dp(14), dp(6), dp(8), dp(6))
        }
        box.addView(ImageView(a).apply { setImageDrawable(Search.badge(a, Search.current())) }, LinearLayout.LayoutParams(dp(28), dp(28)))
        box.addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        box.addView(icon(R.drawable.i_x, "Clear") { if (input.text.isEmpty()) d.dismiss() else input.setText("") })
        root.addView(box)

        if (url.isNotEmpty()) {
            val actions = LinearLayout(a)
            actions.addView(icon(R.drawable.i_share_2, "Share") {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, url)
                a.startActivity(android.content.Intent.createChooser(send, "Share"))
            })
            actions.addView(icon(R.drawable.i_copy, "Copy") { Media.copyText(a, url) })
            actions.addView(icon(R.drawable.i_pencil, "Edit") { input.setText(url); input.setSelection(url.length) })
            val current = Item(Search.forUrl(url)?.let { Search.badge(a, it) } ?: Ui.icon(a, R.drawable.i_globe), title, url) { submit(url) }
            root.addView(Kit.row(a, current, actions), Ui.row(a, root))
        }

        fun refresh(text: String) {
            list.removeAllViews()
            val rows = mutableListOf<Item>()
            shortcuts.filter { text.isBlank() || it.first.contains(text, true) || it.second.contains(text, true) }
                .forEach { (name, link) ->
                    rows.add(Item(Badge(name.take(1).uppercase(), Search.color(name)), name, link) { submit(link) })
                }
            if (text.isNotBlank()) {
                rows.add(0, Item(Ui.icon(a, R.drawable.i_search), text) { submit(text) })
                Suggest.complete(text).forEach { s -> rows.add(Item(Ui.icon(a, R.drawable.i_search), s) { submit(s) }) }
            }
            rows.take(10).forEach { item ->
                val fill = icon(R.drawable.i_arrow_up_left, "Fill") {
                    val value = item.sub.ifEmpty { item.label }
                    input.setText(value)
                    input.setSelection(value.length)
                }
                list.addView(Kit.row(a, item, fill), Ui.row(a, list, top = 4))
            }
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = refresh(s.toString())
        })
        refresh("")
        root.addView(ScrollView(a).apply { addView(list) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        d.setContentView(root)
        d.window?.apply {
            setLayout(MATCH_PARENT, MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            if (Store.flag("secure", true)) addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        d.show()
        input.requestFocus()
        return d
    }
}
