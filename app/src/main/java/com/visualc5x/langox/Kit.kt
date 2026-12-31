package com.visualc5x.langox

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.*

class Item(val icon: Drawable?, val label: String, val sub: String = "", val selected: Boolean = false, val action: () -> Unit)

class Badge(private val letter: String, private val color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val r = RectF(bounds)
        paint.shader = LinearGradient(r.left, r.top, r.right, r.bottom, color, Color.BLACK.blend(color, 0.55f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, r.width() * 0.3f, r.width() * 0.3f, paint)
        paint.shader = null
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = r.height() * if (letter.length > 1) 0.42f else 0.55f
        canvas.drawText(letter, r.centerX(), r.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
    }
    private fun Int.blend(other: Int, t: Float) = Color.rgb(
        (Color.red(this) * (1 - t) + Color.red(other) * t).toInt(),
        (Color.green(this) * (1 - t) + Color.green(other) * t).toInt(),
        (Color.blue(this) * (1 - t) + Color.blue(other) * t).toInt())
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

object Kit {
    private val open = mutableListOf<Dialog>()

    fun closeAll() = open.toList().forEach { it.dismiss() }

    private fun dp(c: Context, v: Int) = Ui.dp(c, v)

    fun panel(a: Activity, title: String, icon: Int, fromTop: Boolean = false, cancelable: Boolean = true,
              onClose: () -> Unit = {}, fill: (LinearLayout, Dialog) -> Unit): Dialog {
        val d = Dialog(a)
        val body = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.box(a, 0xFF141417.toInt(), 26)
            setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14))
        }
        val head = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(a, 6), 0, 0, dp(a, 6)) }
        head.addView(Ui.text(a, title, 17f).apply { gravity = Gravity.CENTER_VERTICAL; Ui.withIcon(this, icon, 20) },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (cancelable) head.addView(ImageView(a).apply {
            setImageDrawable(Ui.icon(a, R.drawable.i_x, tint = Ui.DIM))
            setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8))
            setOnClickListener { d.dismiss() }
            Ui.press(this, circle = true)
        }, LinearLayout.LayoutParams(dp(a, 36), dp(a, 36)))
        card.addView(head)
        val height = a.resources.displayMetrics.heightPixels
        val scroll = object : ScrollView(a) {
            override fun onMeasure(w: Int, h: Int) =
                super.onMeasure(w, MeasureSpec.makeMeasureSpec((height * 0.72f).toInt(), MeasureSpec.AT_MOST))
        }
        scroll.addView(body)
        card.addView(scroll)
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        d.setContentView(card)
        d.setCancelable(cancelable)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(0))
            val width = minOf(a.resources.displayMetrics.widthPixels - dp(a, 24), dp(a, 380))
            setLayout(width, WRAP_CONTENT)
            setGravity(if (fromTop) Gravity.TOP or Gravity.END else Gravity.CENTER)
            if (fromTop) attributes = attributes.apply { x = dp(a, 10); y = dp(a, 10) }
            setWindowAnimations(0)
            setDimAmount(0.65f)
            if (Store.flag("secure", true)) addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        d.setOnDismissListener { open.remove(d); onClose() }
        fill(body, d)
        card.alpha = 0f
        card.scaleX = 0.86f; card.scaleY = 0.86f
        card.post {
            card.pivotX = if (fromTop) card.width.toFloat() else card.width / 2f
            card.pivotY = if (fromTop) 0f else card.height / 2f
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        }
        open.add(d)
        d.show()
        return d
    }

    fun row(c: Context, item: Item, trailing: View? = null): View {
        val row = LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(c, if (item.selected) 0xFF26262C.toInt() else Ui.CARD, 18, if (item.selected) Ui.FG else Ui.LINE)
            setPadding(dp(c, 14), dp(c, 12), dp(c, 12), dp(c, 12))
            setOnClickListener { item.action() }
        }
        Ui.press(row)
        item.icon?.let { row.addView(ImageView(c).apply { setImageDrawable(it) }, LinearLayout.LayoutParams(dp(c, 28), dp(c, 28))) }
        val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(c, 12), 0, dp(c, 8), 0) }
        texts.addView(Ui.text(c, item.label, 14.5f))
        if (item.sub.isNotEmpty()) texts.addView(Ui.text(c, item.sub, 11.5f, Ui.DIM).apply { maxLines = 2 })
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val end = trailing ?: if (item.selected) ImageView(c).apply { setImageDrawable(Ui.icon(c, R.drawable.i_check)) } else null
        end?.let { row.addView(it) }
        return row
    }

    fun list(a: Activity, title: String, icon: Int, items: List<Item>, fromTop: Boolean = false, onClose: () -> Unit = {}) =
        panel(a, title, icon, fromTop, onClose = onClose) { body, d ->
            items.forEach { item ->
                val wrapped = Item(item.icon, item.label, item.sub, item.selected) { d.dismiss(); item.action() }
                body.addView(row(a, wrapped), Ui.row(a, body))
            }
        }

    fun switch(c: Context, on: Boolean): View = object : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(c, 46), dp(c, 26))
        override fun onDraw(canvas: Canvas) {
            val h = height.toFloat()
            paint.color = if (on) Ui.FG else Ui.LINE
            canvas.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, paint)
            paint.color = if (on) Ui.BG else Ui.DIM
            canvas.drawCircle(if (on) width - h / 2 else h / 2, h / 2, h / 2 - dp(c, 4), paint)
        }
    }

    fun button(c: Context, label: String, icon: Int, onClick: () -> Unit) = LinearLayout(c).apply {
        background = Ui.box(c, Ui.FG, 22, Ui.FG)
        gravity = Gravity.CENTER
        setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12))
        addView(ImageView(c).apply { setImageDrawable(Ui.icon(c, icon, 18, Ui.BG)) },
            LinearLayout.LayoutParams(dp(c, 18), dp(c, 18)).apply { marginEnd = dp(c, 8) })
        addView(Ui.text(c, label, 14f, Ui.BG).apply { includeFontPadding = false })
        setOnClickListener { onClick() }
        Ui.press(this, 22)
    }

    fun field(c: Context, hint: String, value: String = "", type: Int = InputType.TYPE_TEXT_VARIATION_URI) = EditText(c).apply {
        this.hint = hint
        imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        setText(value)
        inputType = InputType.TYPE_CLASS_TEXT or type
        typeface = Ui.font(c)
        textSize = 14f
        setTextColor(Ui.FG); setHintTextColor(Ui.DIM)
        background = Ui.box(c, radius = 16)
        setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
    }

    fun ask(a: Activity, title: String, value: String = "", multi: Boolean = false, password: Boolean = false, done: (String) -> Unit) {
        panel(a, title, R.drawable.i_pencil) { body, d ->
            val type = when {
                password -> InputType.TYPE_TEXT_VARIATION_PASSWORD
                multi -> InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_TEXT_VARIATION_URI
            }
            val input = field(a, title, value, type)
            if (multi) { input.minLines = 4; input.maxLines = 8 }
            body.addView(input, Ui.row(a, body))
            body.addView(button(a, "Save", R.drawable.i_check) { d.dismiss(); done(input.text.toString().trim()) }, Ui.row(a, body, top = 12))
        }
    }

    fun expander(a: Activity, icon: Drawable, label: String, onOpen: (() -> Unit) -> Unit): View {
        val box = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(a, radius = 22)
            setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8))
        }
        box.addView(ImageView(a).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(dp(a, 24), dp(a, 24)))
        val text = Ui.text(a, label, 13f).apply { setSingleLine(); setPadding(dp(a, 8), 0, dp(a, 4), 0); alpha = 0f }
        box.addView(text, LinearLayout.LayoutParams(0, WRAP_CONTENT))
        var busy = false
        fun animate(show: Boolean, end: () -> Unit) {
            text.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            val full = text.measuredWidth
            ValueAnimator.ofFloat(if (show) 0f else 1f, if (show) 1f else 0f).apply {
                duration = 230
                addUpdateListener {
                    val t = it.animatedValue as Float
                    text.layoutParams = text.layoutParams.apply { width = (full * t).toInt() }
                    text.alpha = t
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) = end()
                })
                start()
            }
        }
        Ui.press(box, 22)
        box.setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            animate(true) {
                box.postDelayed({
                    if (box.isAttachedToWindow) onOpen { animate(false) {}; busy = false } else busy = false
                }, 140)
            }
        }
        return box
    }

    fun toast(c: Context, s: String) { if (s.isNotEmpty()) Toast.makeText(c, s, Toast.LENGTH_SHORT).show() }
}
