package com.visualc5x.langox

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.webkit.WebView
import android.widget.LinearLayout

/** A small movable browser window over other apps. */
class FloatService : Service() {
    private var root: LinearLayout? = null
    private var web: WebView? = null

    override fun onBind(i: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        close()
        val wm = getSystemService(WindowManager::class.java)
        fun dp(v: Int) = Ui.dp(this, v)
        val lp = WindowManager.LayoutParams(dp(280), dp(380), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                (if (Store.flag("secure", true)) WindowManager.LayoutParams.FLAG_SECURE else 0),
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = dp(40); y = dp(120) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.box(context, Ui.BG, 18)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val w = Web.create(this).apply { webViewClient = Web.Client() }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = Ui.text(this, "  Lango X", 13f).apply { typeface = Ui.brand(context) }
        header.addView(title, LinearLayout.LayoutParams(0, dp(36), 1f))
        var small = false
        header.addView(Ui.text(this, "  —  ", 16f).apply {
            setOnClickListener {
                small = !small
                w.visibility = if (small) View.GONE else View.VISIBLE
                lp.width = dp(if (small) 160 else 280)
                lp.height = dp(if (small) 44 else 380)
                wm.updateViewLayout(box, lp)
            }
        })
        header.addView(android.widget.ImageView(this).apply {
            setImageDrawable(Ui.icon(context, R.drawable.i_x)); setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { stopSelf() }
        }, LinearLayout.LayoutParams(dp(36), dp(36)))
        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f
        header.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX - tx).toInt(); lp.y = sy + (e.rawY - ty).toInt()
                    wm.updateViewLayout(box, lp)
                }
            }
            true
        }
        box.addView(header)
        box.addView(w, LinearLayout.LayoutParams(-1, 0, 1f))
        wm.addView(box, lp)
        root = box; web = w
        val url = intent.getStringExtra("url").orEmpty().ifEmpty { Search.current().url.substringBefore('?') }
        if (Net.safeToLoad()) Net.whenReady { if (web === w) w.loadUrl(Web.clean(url), Web.headers) }
        Ui.fadeIn(box)
        return START_NOT_STICKY
    }

    private fun close() {
        root?.let { getSystemService(WindowManager::class.java).removeView(it) }
        web?.destroy()
        root = null; web = null
    }

    override fun onDestroy() { close(); super.onDestroy() }
}
