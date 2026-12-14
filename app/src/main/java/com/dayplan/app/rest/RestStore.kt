package com.dayplan.app.rest

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 绿边休息的状态：当天累计亮屏时长、休息进度、红绿段时间线，以及各项设置。
 * 只在需要落盘时调用；每秒读 prefs 会拖慢 tick。
 */
class RestStore(context: Context) {

    private val p = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var day: String
        get() = p.getString(KEY_DAY, "") ?: ""
        set(v) = p.edit().putString(KEY_DAY, v).apply()

    var usedMs: Long
        get() = p.getLong(KEY_USED, 0L)
        set(v) = p.edit().putLong(KEY_USED, v).apply()

    var breakEndsAt: Long
        get() = p.getLong(KEY_BREAK_END, 0L)
        set(v) = p.edit().putLong(KEY_BREAK_END, v).apply()

    var nextBreakMin: Int
        get() = p.getInt(KEY_NEXT_MIN, 20)
        set(v) = p.edit().putInt(KEY_NEXT_MIN, v).apply()

    var enabled: Boolean
        get() = p.getBoolean(KEY_ENABLED, false)
        set(v) = p.edit().putBoolean(KEY_ENABLED, v).apply()

    var paused: Boolean
        get() = p.getBoolean(KEY_PAUSED, false)
        set(v) = p.edit().putBoolean(KEY_PAUSED, v).apply()

    var glowWidthDp: Int
        get() = p.getInt(KEY_GLOW, 16)
        set(v) = p.edit().putInt(KEY_GLOW, v).apply()

    /** 顶部内缩：0 表示贴到屏幕最上沿 */
    var insetTopDp: Int
        get() = p.getInt(KEY_INSET_TOP, 0)
        set(v) = p.edit().putInt(KEY_INSET_TOP, v).apply()

    var insetBottomDp: Int
        get() = p.getInt(KEY_INSET_BOTTOM, 0)
        set(v) = p.edit().putInt(KEY_INSET_BOTTOM, v).apply()

    var cornerDp: Int
        get() = p.getInt(KEY_CORNER, 28)
        set(v) = p.edit().putInt(KEY_CORNER, v).apply()

    var breath: Boolean
        get() = p.getBoolean(KEY_BREATH, true)
        set(v) = p.edit().putBoolean(KEY_BREATH, v).apply()

    /** 生效时段开始，一天中的分钟数，默认 08:30 */
    var activeStart: Int
        get() = p.getInt(KEY_ACTIVE_START, 510)
        set(v) = p.edit().putInt(KEY_ACTIVE_START, v).apply()

    /** 生效时段结束（不含），默认 23:00 */
    var activeEnd: Int
        get() = p.getInt(KEY_ACTIVE_END, 1380)
        set(v) = p.edit().putInt(KEY_ACTIVE_END, v).apply()

    /** 当天的红绿段：[{s:开始毫秒, e:结束毫秒或0, k:"w"亮屏 / "r"绿边}] */
    var segments: String
        get() = p.getString(KEY_SEGMENTS, "[]") ?: "[]"
        set(v) = p.edit().putString(KEY_SEGMENTS, v).apply()

    fun segArray(): org.json.JSONArray =
        runCatching { org.json.JSONArray(segments) }.getOrDefault(org.json.JSONArray())

    fun saveSegArray(a: org.json.JSONArray) {
        segments = a.toString()
    }

    /** 轮次 = 今天的绿色段个数。 */
    fun rounds(): Int {
        val a = segArray()
        var n = 0
        for (i in 0 until a.length()) {
            if (a.optJSONObject(i)?.optString("k") == "r") n++
        }
        return n
    }

    /** 跨天则清零所有当天进度。返回是否发生了跨天。 */
    fun rollDay(): Boolean {
        val today = today()
        if (day != today) {
            day = today
            usedMs = 0L
            breakEndsAt = 0L
            nextBreakMin = 20
            paused = false
            segments = "[]"
            return true
        }
        return false
    }

    companion object {
        private const val PREF = "rest"
        private const val KEY_DAY = "day"
        private const val KEY_USED = "used_ms"
        private const val KEY_BREAK_END = "break_ends_at"
        private const val KEY_NEXT_MIN = "next_break_min"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PAUSED = "paused"
        private const val KEY_GLOW = "glow_dp"
        private const val KEY_INSET_TOP = "inset_top_dp"
        private const val KEY_INSET_BOTTOM = "inset_bottom_dp"
        private const val KEY_CORNER = "corner_dp"
        private const val KEY_BREATH = "breath"
        private const val KEY_ACTIVE_START = "active_start"
        private const val KEY_ACTIVE_END = "active_end"
        private const val KEY_SEGMENTS = "segments"

        fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
