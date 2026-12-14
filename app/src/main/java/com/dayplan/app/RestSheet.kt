package com.dayplan.app

import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.dayplan.app.rest.ForegroundDetector
import com.dayplan.app.rest.RestService
import com.dayplan.app.rest.RestState
import com.dayplan.app.rest.RestStore
import com.dayplan.app.rest.TimeWindow
import com.dayplan.app.rest.WindowAlarm
import com.google.android.material.button.MaterialButton
import java.util.Locale

/** 绿边休息的完整设置面板。 */
object RestSheet {

    fun show(act: MainActivity, onDone: (() -> Unit)? = null) {
        val store = RestStore(act)
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(4), act.dp(18), act.dp(8))
        }

        val status = act.tv("", 17f, C.INK, true)
        val detail = act.tv("", 12.5f, C.SUB)
        col.addView(status)
        col.addView(detail.apply { setPadding(0, act.dp(4), 0, 0) })

        val sw = Switch(act).apply {
            text = "启用计时"
            textSize = 15f
            isChecked = store.enabled
            setPadding(0, act.dp(12), 0, act.dp(4))
        }
        sw.setOnCheckedChangeListener { _, checked ->
            store.enabled = checked
            if (checked) {
                WindowAlarm.schedule(act, store.activeStart, store.activeEnd)
                if (TimeWindow.contains(store.activeStart, store.activeEnd)) {
                    RestService.send(act, RestService.ACTION_START)
                } else {
                    toast(act, "现在不在时段内，" + hh(store.activeStart) + " 会自动开始")
                }
            } else {
                WindowAlarm.cancel(act)
                RestService.send(act, RestService.ACTION_STOP)
            }
            onDone?.invoke()
        }
        col.addView(sw)

        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn(act, "测试绿边") {
            RestService.send(act, RestService.ACTION_START)
            RestService.send(act, RestService.ACTION_TEST)
            toast(act, "绿边只亮 10 秒，看看四周")
        })
        row.addView(btn(act, "立刻休息") {
            RestService.send(act, RestService.ACTION_START)
            RestService.send(act, RestService.ACTION_REST_NOW)
            onDone?.invoke()
        })
        row.addView(btn(act, "跳过本次") {
            RestService.send(act, RestService.ACTION_START)
            RestService.send(act, RestService.ACTION_SKIP)
            onDone?.invoke()
        })
        col.addView(row)

        col.addView(section(act, "生效时段"))
        col.addView(slider(act, "开始", 0, 47, store.activeStart / 30, { hh(it * 30) }) { v ->
            store.activeStart = v * 30
            WindowAlarm.schedule(act, store.activeStart, store.activeEnd)
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        col.addView(slider(act, "结束", 0, 47, store.activeEnd / 30, { hh(it * 30) }) { v ->
            store.activeEnd = v * 30
            WindowAlarm.schedule(act, store.activeStart, store.activeEnd)
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        col.addView(act.tv("结束时间不含：23:00 整就停。时段外服务自动关，到点自动起来。", 11.5f, C.SUB)
            .apply { setPadding(0, act.dp(4), 0, 0) })

        col.addView(section(act, "光晕样子"))
        col.addView(slider(act, "宽度", 6, 40, store.glowWidthDp) { v ->
            store.glowWidthDp = v
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        col.addView(slider(act, "顶部内缩", 0, 80, store.insetTopDp.coerceAtLeast(0)) { v ->
            store.insetTopDp = v
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        col.addView(slider(act, "底部内缩", 0, 80, store.insetBottomDp) { v ->
            store.insetBottomDp = v
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        col.addView(slider(act, "圆角", 0, 60, store.cornerDp) { v ->
            store.cornerDp = v
            RestService.send(act, RestService.ACTION_REFRESH)
        })
        val breathSw = Switch(act).apply {
            text = "呼吸动画"
            textSize = 14f
            isChecked = store.breath
            setPadding(0, act.dp(10), 0, act.dp(2))
        }
        breathSw.setOnCheckedChangeListener { _, checked ->
            store.breath = checked
            RestService.send(act, RestService.ACTION_REFRESH)
        }
        col.addView(breathSw)

        col.addView(section(act, "权限"))
        col.addView(permRow(act, "悬浮窗", "把绿边画在别的 App 上面，必开", { hasOverlay(act) }) {
            runCatching {
                act.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + act.packageName))
                )
            }
        })
        col.addView(permRow(act, "通知", "常驻显示已用时间和休息倒计时", { notifOn(act) }) {
            runCatching {
                act.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, act.packageName)
                )
            }
        })
        col.addView(permRow(act, "忽略电池优化", "不然锁屏后容易被清掉", { batteryFree(act) }) {
            runCatching {
                act.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + act.packageName))
                )
            }
        })
        col.addView(permRow(act, "使用情况访问", "识别看视频/打游戏，自动减弱绿边", { ForegroundDetector(act).hasPermission() }) {
            runCatching { act.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            col.addView(permRow(act, "精确闹钟", "时段开始准点自动启动", { exactOn(act) }) {
                runCatching {
                    act.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + act.packageName))
                    )
                }
            })
        }

        col.addView(section(act, "小米上的额外设置"))
        col.addView(act.tv("手机管家 → 自启动：打开本应用；应用管理 → 其他权限 → 后台弹出界面：允许；省电策略：无限制。", 11.5f, C.SUB))
        col.addView(act.tv("原来的「绿边休息」App 请卸载或停用，两个一起跑会重复计时。", 11.5f, C.WARN)
            .apply { setPadding(0, act.dp(8), 0, 0) })

        val sv = ScrollView(act).apply { isFillViewport = true }
        sv.addView(
            col,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )

        val dlg = AlertDialog.Builder(act)
            .setTitle("绿边休息")
            .setView(sv)
            .setPositiveButton("完成", null)
            .create()

        val handler = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                val s = statusText(act, store)
                status.text = s.first
                detail.text = s.second
                handler.postDelayed(this, 1000L)
            }
        }
        dlg.setOnDismissListener {
            handler.removeCallbacks(tick)
            onDone?.invoke()
        }
        dlg.show()
        tick.run()
    }

    private fun statusText(act: Context, store: RestStore): Pair<String, String> {
        val now = System.currentTimeMillis()
        if (!store.enabled) {
            return "未启用" to "打开「启用计时」后，满 1 小时屏幕四周会挂绿边休息。"
        }
        if (!TimeWindow.contains(store.activeStart, store.activeEnd)) {
            return "不在时段内" to "服务已停止，${hh(store.activeStart)} 自动开始、${hh(store.activeEnd)} 自动关闭。"
        }
        if (!RestState.running) {
            return "等待启动" to "服务没起来，把开关关掉再打开一次。"
        }
        if (RestState.paused) {
            return "已暂停" to "计时暂停中，点通知里的「继续」恢复。"
        }
        if (RestState.breakEndsAt > now) {
            val left = (RestState.breakEndsAt - now + 59_999L) / 60_000L
            return "该休息了 · 还剩 $left 分钟" to "绿边正在屏幕四周呼吸，通知里可以跳过。"
        }
        val usedMin = RestState.usedMs / 60_000L
        val leftMin = (RestService.HOUR_MS - RestState.usedMs).coerceAtLeast(0L) / 60_000L
        return "已用 $usedMin 分" to "距下次绿边 $leftMin 分钟 · 今天 ${RestState.rounds} 轮"
    }

    private fun btn(act: MainActivity, label: String, onClick: () -> Unit): View =
        MaterialButton(act).apply {
            text = label
            textSize = 12.5f
            isAllCaps = false
            cornerRadius = act.dp(12)
            minimumHeight = act.dp(40)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = act.dp(6) }
            setOnClickListener { onClick() }
        }

    private fun section(act: MainActivity, text: String): TextView =
        act.tv(text, 12.5f, C.ACCENT, true).apply { setPadding(0, act.dp(18), 0, act.dp(2)) }

    private fun slider(
        act: MainActivity,
        label: String,
        min: Int,
        max: Int,
        initial: Int,
        format: (Int) -> String = { "$it dp" },
        onChange: (Int) -> Unit
    ): View {
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, act.dp(6), 0, act.dp(2))
        }
        val valueText = act.tv("", 12.5f, C.SUB)
        fun sync(v: Int) {
            valueText.text = "$label：${format(v)}"
        }
        sync(initial)
        val bar = SeekBar(act).apply {
            this.max = (max - min).coerceAtLeast(1)
            progress = (initial - min).coerceIn(0, this.max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    sync(p + min)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    onChange((seekBar?.progress ?: 0) + min)
                }
            })
        }
        col.addView(valueText)
        col.addView(bar)
        return col
    }

    private fun permRow(
        act: MainActivity,
        title: String,
        desc: String,
        ok: () -> Boolean,
        onClick: () -> Unit
    ): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, act.dp(9), 0, act.dp(9))
            isClickable = true
            setOnClickListener { onClick() }
        }
        val texts = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(act.tv(title, 14f, C.INK))
        texts.addView(act.tv(desc, 11.5f, C.SUB))
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val allowed = ok()
        row.addView(act.tv(if (allowed) "已开" else "去开 ›", 13f, if (allowed) C.ACCENT else C.WARN))
        return row
    }

    private fun hh(minuteOfDay: Int): String {
        val m = minuteOfDay.coerceIn(0, 1439)
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    private fun hasOverlay(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    private fun notifOn(ctx: Context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun batteryFree(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    private fun exactOn(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun toast(ctx: Context, text: String) {
        Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
    }
}
