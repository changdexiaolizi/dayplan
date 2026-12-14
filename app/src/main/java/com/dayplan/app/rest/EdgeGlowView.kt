package com.dayplan.app.rest

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * 四边绿色光晕。
 * 四条带子都画满整个矩形，转角处重叠——不能各自截断，否则转角会有缺口。
 * 圆角用 DST_IN 遮罩裁出来，跟着手机屏幕的弧边走。
 * 只画一次；呼吸动画由外层改 View.alpha，不触发 onDraw。
 */
class EdgeGlowView(context: Context) : View(context) {

    var glowWidthPx: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var insetTopPx: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    var insetBottomPx: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    var cornerRadiusPx: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val glowColor = Color.parseColor("#2BFF7A")
    private val clearColor = 0x002BFF7A
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = glowColor
    }
    private val rect = RectF()

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        val t = glowWidthPx
        if (t <= 0f) return

        val left = 0f
        val top = insetTopPx.toFloat()
        val right = width.toFloat()
        val bottom = (height - insetBottomPx).toFloat()
        if (right - left <= t * 2f || bottom - top <= t * 2f) return

        rect.set(left, top, right, bottom)
        val radius = cornerRadiusPx
            .coerceAtLeast(0f)
            .coerceAtMost(minOf(right - left, bottom - top) / 2f)

        val clipped = radius > 0f
        if (clipped) {
            canvas.saveLayer(left, top, right, bottom, null)
        }

        // 上下两条：横向铺满
        paint.shader = LinearGradient(
            0f, top, 0f, top + t, glowColor, clearColor, Shader.TileMode.CLAMP
        )
        canvas.drawRect(left, top, right, top + t, paint)

        paint.shader = LinearGradient(
            0f, bottom, 0f, bottom - t, glowColor, clearColor, Shader.TileMode.CLAMP
        )
        canvas.drawRect(left, bottom - t, right, bottom, paint)

        // 左右两条：纵向铺满（从 top 一直画到 bottom，转角才连得上）
        paint.shader = LinearGradient(
            left, 0f, left + t, 0f, glowColor, clearColor, Shader.TileMode.CLAMP
        )
        canvas.drawRect(left, top, left + t, bottom, paint)

        paint.shader = LinearGradient(
            right, 0f, right - t, 0f, glowColor, clearColor, Shader.TileMode.CLAMP
        )
        canvas.drawRect(right - t, top, right, bottom, paint)

        paint.shader = null

        if (clipped) {
            maskPaint.color = Color.BLACK
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            canvas.drawRoundRect(rect, radius, radius, maskPaint)
            maskPaint.xfermode = null
            canvas.restore()
        }

        // 最外侧一条亮线，同样走圆角
        linePaint.strokeWidth = dp(2f)
        val h = linePaint.strokeWidth / 2f
        rect.set(left + h, top + h, right - h, bottom - h)
        canvas.drawRoundRect(rect, radius, radius, linePaint)
    }
}
