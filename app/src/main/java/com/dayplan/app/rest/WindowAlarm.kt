package com.dayplan.app.rest

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * 时段结束后服务会停掉，靠一个精确闹钟在下一个时段开始时把服务叫醒。
 */
object WindowAlarm {

    const val ACTION_START_WINDOW = "com.dayplan.app.START_WINDOW"
    private const val REQ = 1101

    fun schedule(context: Context, startMin: Int, endMin: Int) {
        if (startMin == endMin) return // 全天，不需要叫醒
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = nextStartMillis(startMin, endMin)
        val pi = pending(context)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            am.cancel(pending(context))
        } catch (e: Exception) {
            // 没有闹钟可取消
        }
    }

    fun nextStartMillis(
        startMin: Int,
        endMin: Int,
        now: Long = System.currentTimeMillis()
    ): Long {
        val safe = startMin.coerceIn(0, 1439)
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, safe / 60)
        cal.set(Calendar.MINUTE, safe % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= now) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQ,
        Intent(context, WindowAlarmReceiver::class.java).setAction(ACTION_START_WINDOW),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
