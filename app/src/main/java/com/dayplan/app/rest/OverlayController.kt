package com.dayplan.app.rest

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator

/**
 * 把绿边挂到 WindowManager 上。
 * 关键点：NOT_TOUCHABLE —— 否则整个屏幕点不动。
 */
class OverlayController(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: EdgeGlowView? = null
    private var animator: ValueAnimator? = null
    private var relaxedMode = false
    private var breathMode = true

    val isShowing: Boolean get() = view != null

    fun canShow(): Boolean = Settings.canDrawOverlays(context)

    fun show(
        widthDp: Int,
        insetTopDp: Int,
        insetBottomDp: Int,
        cornerRadiusDp: Int,
        breathing: Boolean,
        relaxed: Boolean
    ) {
        if (view != null) {
            apply(widthDp, insetTopDp, insetBottomDp, cornerRadiusDp, breathing, relaxed)
            return
        }
        if (!canShow()) return

        val v = EdgeGlowView(context)
        val density = context.resources.displayMetrics.density
        v.glowWidthPx = widthDp * density
        v.insetTopPx = (insetTopDp * density).toInt()
        v.insetBottomPx = (insetBottomDp * density).toInt()
        v.cornerRadiusPx = cornerRadiusDp * density
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        try {
            wm.addView(v, params)
        } catch (e: Exception) {
            return
        }
        view = v
        relaxedMode = relaxed
        breathMode = breathing
        startBreath()
    }

    fun apply(
        widthDp: Int,
        insetTopDp: Int,
        insetBottomDp: Int,
        cornerRadiusDp: Int,
        breathing: Boolean,
        relaxed: Boolean
    ) {
        val v = view ?: return
        val density = context.resources.displayMetrics.density
        v.glowWidthPx = widthDp * density
        v.insetTopPx = (insetTopDp * density).toInt()
        v.insetBottomPx = (insetBottomDp * density).toInt()
        v.cornerRadiusPx = cornerRadiusDp * density
        relaxedMode = relaxed
        breathMode = breathing
        startBreath()
    }

    fun setRelaxed(relaxed: Boolean) {
        if (relaxedMode == relaxed) return
        relaxedMode = relaxed
        startBreath()
    }

    fun hide() {
        animator?.cancel()
        animator = null
        val v = view ?: return
        view = null
        try {
            wm.removeView(v)
        } catch (e: Exception) {
            // 窗口可能已被系统回收
        }
    }

    private fun startBreath() {
        animator?.cancel()
        animator = null
        val v = view ?: return

        val max = if (relaxedMode) 0.45f else 1f
        if (!breathMode) {
            v.alpha = max
            return
        }
        val min = max * 0.35f
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 3200L
        a.repeatCount = ValueAnimator.INFINITE
        a.repeatMode = ValueAnimator.REVERSE
        a.interpolator = LinearInterpolator()
        a.addUpdateListener { it ->
            val f = it.animatedValue as Float
            v.alpha = min + (max - min) * f
        }
        a.start()
        animator = a
    }
}
