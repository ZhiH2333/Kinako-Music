package com.example.music.lyrics

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class FloatingLyricsService : Service() {
    private var overlay: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_TEXT).orEmpty()
        ensureOverlay()
        overlay?.text = text.ifBlank { "♪" }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        overlay?.let {
            runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        }
        overlay = null
        super.onDestroy()
    }

    private fun ensureOverlay() {
        if (overlay != null) return
        val view = TextView(this).apply {
            typeface = androidx.core.content.res.ResourcesCompat.getFont(context, com.example.music.R.font.kinako_round)
            setTextColor(Color.WHITE)
            textSize = 18f
            setShadowLayer(8f, 0f, 0f, Color.BLACK)
            setPadding(24, 12, 24, 12)
        }
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 180
        }
        (getSystemService(WINDOW_SERVICE) as WindowManager).addView(view, params)
        overlay = view
    }

    companion object {
        const val EXTRA_TEXT = "text"
        const val ACTION_STOP = "stop"
    }
}
