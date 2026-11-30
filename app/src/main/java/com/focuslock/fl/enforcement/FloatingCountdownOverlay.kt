package com.focuslock.fl.enforcement

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

class FloatingCountdownOverlay(context: Context) {

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var pillContainer: FrameLayout? = null
    private var pillTextView: TextView? = null
    private var instantShieldView: FrameLayout? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun showOrUpdatePill(text: String, isEmergency: Boolean) {
        if (!canDrawOverlays()) return
        mainHandler.post {
            try {
                if (pillContainer == null) {
                    val container = FrameLayout(appContext)
                    val bg = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        setColor(if (isEmergency) Color.parseColor("#E67F1D1D") else Color.parseColor("#E614532D"))
                        setStroke(dp(1), if (isEmergency) Color.parseColor("#F87171") else Color.parseColor("#4ADE80"))
                    }
                    container.background = bg

                    val tv = TextView(appContext).apply {
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        typeface = Typeface.MONOSPACE
                        setPadding(dp(14), dp(7), dp(14), dp(7))
                    }
                    container.addView(tv)

                    val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    }

                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        layoutType,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.END
                        x = dp(12)
                        y = dp(48)
                    }

                    windowManager.addView(container, params)
                    pillContainer = container
                    pillTextView = tv
                } else {
                    val bg = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        setColor(if (isEmergency) Color.parseColor("#E67F1D1D") else Color.parseColor("#E614532D"))
                        setStroke(dp(1), if (isEmergency) Color.parseColor("#F87171") else Color.parseColor("#4ADE80"))
                    }
                    pillContainer?.background = bg
                }
                pillTextView?.text = text
            } catch (_: Throwable) {
            }
        }
    }

    fun hidePill() {
        mainHandler.post {
            pillContainer?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Throwable) {}
            }
            pillContainer = null
            pillTextView = null
        }
    }

    /**
     * Phủ tấm chắn đen tức thì trong 350ms để che nội dung ứng dụng bị chặn trong lúc chuyển về FocusSpaceActivity.
     */
    fun flashInstantShield() {
        if (!canDrawOverlays()) return
        mainHandler.post {
            if (instantShieldView != null) return@post
            try {
                val shield = FrameLayout(appContext).apply {
                    setBackgroundColor(Color.parseColor("#080808"))
                }
                val label = TextView(appContext).apply {
                    text = "FL • ĐANG TRONG PHIÊN TẬP TRUNG"
                    setTextColor(Color.parseColor("#A1A1AA"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.MONOSPACE
                    gravity = Gravity.CENTER
                }
                shield.addView(
                    label,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )

                val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    layoutType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE
                )

                windowManager.addView(shield, params)
                instantShieldView = shield

                mainHandler.postDelayed({
                    instantShieldView?.let { v ->
                        try {
                            windowManager.removeView(v)
                        } catch (_: Throwable) {}
                    }
                    instantShieldView = null
                }, 420L)
            } catch (_: Throwable) {
            }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            appContext.resources.displayMetrics
        ).toInt()
    }
}
