package com.dayplan.app

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object C {
    val BG = 0xFF121417.toInt()
    val CARD = 0xFF1B2026.toInt()
    val INK = 0xFFE8EBEF.toInt()
    val SUB = 0xFF98A1AB.toInt()
    val ACCENT = 0xFF63B892.toInt()
    val BTN = 0xFF2F6B57.toInt()
    val SOFT = 0xFF1E2A24.toInt()
    val LINE = 0xFF2A3038.toInt()
    val WARN = 0xFFB4543A.toInt()
    val INPUT = 0xFF20262D.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.tv(text: String = "", size: Float = 14f, color: Int = C.INK, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(Typeface.DEFAULT_BOLD)
    }

fun Context.chip(text: String, bg: Int = C.SOFT, fg: Int = C.ACCENT, onTap: (() -> Unit)? = null): TextView =
    tv(text, 13f, fg).apply {
        setPadding(dp(10), dp(5), dp(10), dp(5))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(bg)
        }
        if (onTap != null) {
            isClickable = true
            setOnClickListener { onTap() }
        }
    }

class Box(ctx: Context) : MaterialCardView(ctx) {
    val body: LinearLayout = LinearLayout(ctx)

    init {
        radius = ctx.dp(16).toFloat()
        cardElevation = 0f
        setCardBackgroundColor(C.CARD)
        strokeWidth = ctx.dp(1)
        strokeColor = C.LINE
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(ctx.dp(14), ctx.dp(12), ctx.dp(14), ctx.dp(13))
        addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = ctx.dp(10)
        }
    }

    fun title(t: String, right: View? = null): Box {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(context.tv(t, 15f, C.INK, true), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (right != null) row.addView(right)
        body.addView(row)
        return this
    }

    fun line(t: String, size: Float = 13.5f, color: Int = C.SUB): TextView {
        val v = context.tv(t, size, color)
        v.setPadding(0, context.dp(7), 0, 0)
        body.addView(v)
        return v
    }

    fun space(h: Int = 6): Box {
        body.addView(View(context), LinearLayout.LayoutParams(1, context.dp(h)))
        return this
    }
}

object Fmt {
    private val hmFmt = SimpleDateFormat("HH:mm", Locale.CHINA)
    private val mdFmt = SimpleDateFormat("M 月 d 日 EEEE", Locale.CHINA)

    fun hm(ms: Long): String = hmFmt.format(Date(ms))
    fun md(ms: Long): String = mdFmt.format(Date(ms))

    fun dur(ms: Long): String {
        val total = (ms / 60000).toInt()
        val h = total / 60
        val m = total % 60
        return if (h > 0) "$h 小时 $m 分" else "$m 分钟"
    }
}
