
package com.autodraw.app

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val v = TextView(this).apply {
            text = "绘"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.rgb(91,75,220)) }
            setOnClickListener { startActivity(Intent(this@FloatingService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val p = WindowManager.LayoutParams(58,58,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = 24; y = 220
        }
        bubble = v; params = p
        try { wm.addView(v,p) } catch (_: Exception) {}
        var downX=0f; var downY=0f; var startX=0; var startY=0
        v.setOnTouchListener { _, e ->
            when(e.action) {
                0 -> { downX=e.rawX; downY=e.rawY; startX=p.x; startY=p.y; true }
                1 -> { if (kotlin.math.abs(e.rawX-downX)<8 && kotlin.math.abs(e.rawY-downY)<8) v.performClick(); true }
                2 -> { p.x=startX+(e.rawX-downX).toInt(); p.y=startY+(e.rawY-downY).toInt(); try { wm.updateViewLayout(v,p) } catch (_:Exception) {}; true }
                else -> true
            }
        }
    }
    override fun onDestroy() { bubble?.let { try { wm.removeView(it) } catch (_:Exception) {} }; bubble=null; super.onDestroy() }
}
