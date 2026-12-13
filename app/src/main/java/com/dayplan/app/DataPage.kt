package com.dayplan.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** 第二页：点「开始今天」之后，每两小时一格，按时间线往下排。 */
class DataPage(private val act: MainActivity) {
    private val scroll = ScrollView(act)
    private val col = LinearLayout(act)
    val view: View = scroll
    private var lastCount = -1
    private var lastSlotView: View? = null

    init {
        scroll.isFillViewport = true
        scroll.setBackgroundColor(C.BG)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(act.dp(14), act.dp(6), act.dp(14), act.dp(28))
        scroll.addView(
            col,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    fun refresh() {
        Store.ensureDay()
        render()
    }

    fun openSlot(i: Int) {
        if (Store.started()) showEditor(i)
    }

    private fun slotCount(): Int {
        val start = Store.startAt()
        val end = Store.endAt()
        val ref = if (end > 0) end else System.currentTimeMillis()
        if (start <= 0L || ref <= start) return 0
        val n = ((ref - start + Reminders.SLOT_MS - 1) / Reminders.SLOT_MS).toInt()
        return n.coerceIn(0, Reminders.MAX_SLOT)
    }

    private fun render() {
        val keep = scroll.scrollY
        col.removeAllViews()
        val now = System.currentTimeMillis()
        val started = Store.started()

        val head = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, act.dp(6), 0, act.dp(10))
        }
        head.addView(act.tv("阶段记录", 22f, C.INK, true))
        if (started) {
            head.addView(act.tv("开始于 " + Fmt.hm(Store.startAt()) + " · 每 2 小时一格", 13f, C.SUB))
        } else {
            head.addView(act.tv("还没开始，先在「默认」页点开始", 13f, C.SUB))
        }
        col.addView(head)

        if (!started) {
            val box = Box(act)
            box.body.addView(act.tv("点「开始今天」之后，这里会按时间往下排格子：", 13.5f, C.SUB))
            box.body.addView(act.tv("09:00 – 11:00　这格干了什么", 13.5f, C.INK).apply {
                setPadding(0, act.dp(8), 0, 0)
            })
            box.body.addView(act.tv("11:00 – 13:00　…", 13.5f, C.INK).apply {
                setPadding(0, act.dp(4), 0, 0)
            })
            box.body.addView(act.tv("每格到点会弹提醒，没写的也能自己补。", 12.5f, C.SUB).apply {
                setPadding(0, act.dp(10), 0, 0)
            })
            col.addView(box)
            renderHistory()
            scroll.post { scroll.scrollTo(0, keep) }
            return
        }

        val n = slotCount()
        var filled = 0
        for (i in 0 until n) if (Store.slotText(i).isNotEmpty()) filled++
        val summary = Box(act)
        summary.body.addView(
            act.tv(
                if (n == 0) "刚刚开始，第一格还没结束" else "已记录 $filled / $n 格",
                15f, C.INK, true
            )
        )
        if (Store.running()) {
            val nextK = ((now - Store.startAt()) / Reminders.SLOT_MS).toInt() + 1
            val nextAt = Store.startAt() + nextK * Reminders.SLOT_MS
            summary.line("下一格 " + Fmt.hm(nextAt) + " · 还剩 " + Fmt.dur(nextAt - now), 12.5f, C.SUB)
        } else {
            summary.line("时间线已停在 " + Fmt.hm(Store.endAt()), 12.5f, C.SUB)
        }
        col.addView(summary)

        lastSlotView = null
        for (i in 0 until n) {
            val v = slotRow(i, now)
            if (i == n - 1) lastSlotView = v
            col.addView(v)
        }

        renderHistory()
        if (n != lastCount) {
            lastCount = n
            scroll.post {
                val v = lastSlotView ?: return@post
                scroll.smoothScrollTo(0, (v.top - act.dp(70)).coerceAtLeast(0))
            }
        } else {
            scroll.post { scroll.scrollTo(0, keep) }
        }
    }

    private fun slotRow(i: Int, now: Long): View {
        val start = Store.startAt()
        val from = start + i * Reminders.SLOT_MS
        val to = from + Reminders.SLOT_MS
        val running = Store.running()
        val current = running && i == slotCount() - 1
        val text = Store.slotText(i)

        val box = Box(act)
        val head = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(
            act.tv(Fmt.hm(from) + " – " + Fmt.hm(to), 15f, C.INK, true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        val tag = when {
            text.isNotEmpty() -> "已记录"
            current -> "进行中"
            else -> "补记"
        }
        head.addView(act.chip(tag, if (current) C.WARN else C.SOFT, if (current) Color.WHITE else C.ACCENT))
        box.body.addView(head)

        val body = act.tv(text.ifEmpty { if (current) "这 2 小时在做什么？" else "没写，点开补一句" }, 13.5f, if (text.isEmpty()) C.SUB else C.INK)
        body.setPadding(0, act.dp(8), 0, 0)
        box.body.addView(body)

        box.setOnClickListener { showEditor(i) }
        return box
    }

    private fun renderHistory() {
        val hist = Store.history()
        if (hist.length() == 0) return
        val title = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, act.dp(12), 0, act.dp(6))
        }
        title.addView(act.tv("之前几天", 13.5f, C.SUB, true))
        col.addView(title)

        for (i in 0 until minOf(hist.length(), 7)) {
            val o = hist.optJSONObject(i) ?: continue
            val slots = o.optJSONObject("slots") ?: continue
            var cnt = 0
            val keys = slots.keys()
            while (keys.hasNext()) if (slots.optString(keys.next()).isNotEmpty()) cnt++
            val box = Box(act)
            val start = o.optLong("start", 0L)
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(
                act.tv(o.optString("date") + (if (start > 0) " · 开始 " + Fmt.hm(start) else ""), 14f, C.INK),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(act.chip("记录 $cnt 格"))
            box.body.addView(row)
            box.setOnClickListener { showHistory(o) }
            col.addView(box)
        }
    }

    private fun showEditor(i: Int) {
        val start = Store.startAt()
        val from = start + i * Reminders.SLOT_MS
        val to = from + Reminders.SLOT_MS
        val et = EditText(act).apply {
            setText(Store.slotText(i))
            hint = "这一阶段干了什么？写一句就行"
            minLines = 3
            gravity = Gravity.TOP
            setTextColor(C.INK)
            setHintTextColor(C.SUB)
            setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10))
            background = GradientDrawable().apply {
                cornerRadius = act.dp(10).toFloat()
                setColor(C.INPUT)
                setStroke(act.dp(1), C.LINE)
            }
        }
        val wrap = FrameLayout(act).apply {
            setPadding(act.dp(20), act.dp(8), act.dp(20), 0)
        }
        wrap.addView(
            et,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = act.dp(8) }
        )
        AlertDialog.Builder(act)
            .setTitle(Fmt.hm(from) + " – " + Fmt.hm(to))
            .setView(wrap)
            .setPositiveButton("保存") { _, _ ->
                Store.setSlotText(i, et.text.toString().trim())
                render()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showHistory(o: org.json.JSONObject) {
        val slots = o.optJSONObject("slots") ?: return
        val lines = StringBuilder()
        val keys = slots.keys().asSequence().toList().sortedBy { it.toIntOrNull() ?: 0 }
        for (k in keys) {
            val t = slots.optString(k)
            if (t.isEmpty()) continue
            val idx = k.toIntOrNull() ?: continue
            val from = o.optLong("start", 0L) + idx * Reminders.SLOT_MS
            lines.append(Fmt.hm(from)).append("  ").append(t).append("\n\n")
        }
        if (lines.isEmpty()) lines.append("这天没有记录。")
        AlertDialog.Builder(act)
            .setTitle(o.optString("date"))
            .setMessage(lines.toString().trim())
            .setPositiveButton("好", null)
            .show()
    }
}
