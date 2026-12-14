package com.dayplan.app.rest

import java.time.LocalTime

/**
 * 生效时段，用「一天中的分钟数」表示：[startMin, endMin)。
 * start == end 视为全天。例：510 / 1380 → 08:30 起，到 22:59 止。
 */
object TimeWindow {

    fun contains(startMin: Int, endMin: Int, now: LocalTime = LocalTime.now()): Boolean {
        val s = startMin.coerceIn(0, 1439)
        val e = endMin.coerceIn(0, 1439)
        if (s == e) return true
        val nowMin = now.hour * 60 + now.minute
        return if (s < e) {
            nowMin >= s && nowMin < e
        } else {
            // 跨零点
            nowMin >= s || nowMin < e
        }
    }
}
