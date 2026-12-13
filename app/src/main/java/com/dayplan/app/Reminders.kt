package com.dayplan.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 两个提醒：每日 8:30 的「安排一下」和开始后每 2 小时的「记录一下」。 */
object Reminders {
    const val CH_SLOT = "slot"
    const val CH_DAY = "day"
    const val CH_SOUND = "sound"
    const val SLOT_MS = 2 * 60 * 60 * 1000L
    const val MAX_SLOT = 10
    const val A_SLOT = "dayplan.SLOT"
    const val A_DAY = "dayplan.DAY"
    const val A_MIDNIGHT = "dayplan.MIDNIGHT"
    private const val REQ_SLOT = 7001
    private const val REQ_DAY = 7002
    private const val REQ_MID = 7003

    /** 两小时提醒只到 22:00。 */
    fun cutoff(): Long =
        LocalDate.now().atTime(22, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun init(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CH_SLOT, "每两小时记录", NotificationManager.IMPORTANCE_HIGH)
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_DAY, "每日安排提醒", NotificationManager.IMPORTANCE_DEFAULT)
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_SOUND, "白噪音播放", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun pi(ctx: Context, action: String, req: Int, index: Int = -1): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(action)
        if (index >= 0) i.putExtra("index", index)
        return PendingIntent.getBroadcast(
            ctx, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(ctx: Context, at: Long, pi: PendingIntent, clock: Boolean = false) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (!exact) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            return
        }
        if (clock) {
            val show = PendingIntent.getActivity(
                ctx, 777, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi) }
                .onFailure { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
            return
        }
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun scheduleSlotAt(ctx: Context, at: Long, index: Int) {
        if (index < 1 || index > MAX_SLOT) return
        if (at > cutoff()) return
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pending = pi(ctx, A_SLOT, REQ_SLOT, index)
        am.cancel(pending)
        setAlarm(ctx, at, pending, clock = true)
        Store.setNextSlotAt(at)
    }

    /** 按开始时间推算下一个 2 小时节点，22:00 之后不再排。 */
    fun scheduleNext(ctx: Context) {
        if (!Store.running()) {
            cancelSlot(ctx)
            return
        }
        val start = Store.startAt()
        val now = System.currentTimeMillis()
        if (start <= 0L) return
        var k = ((now - start) / SLOT_MS).toInt() + 1
        while (start + k * SLOT_MS <= now + 60_000L) k++
        if (k > MAX_SLOT) return
        val at = start + k * SLOT_MS
        if (at > cutoff()) {
            cancelSlot(ctx)
            return
        }
        scheduleSlotAt(ctx, at, k)
    }

    /** 每天 0 点：自动结束今天。 */
    fun scheduleMidnight(ctx: Context) {
        val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(ctx, next, pi(ctx, A_MIDNIGHT, REQ_MID))
    }

    /** 设置页里的「试一下」：立刻弹一条，验证通知通道。 */
    fun test(ctx: Context) {
        val n = NotificationCompat.Builder(ctx, CH_SLOT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("测试：提醒能弹出来")
            .setContentText("看到这条说明通知权限和通道是通的")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        notify(ctx, 99, n)
    }

    fun cancelSlot(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi(ctx, A_SLOT, REQ_SLOT, 1))
        Store.setNextSlotAt(0L)
    }

    fun scheduleDaily(ctx: Context) {
        cancelDaily(ctx)
        if (!Store.alarmOn()) return
        val now = LocalDateTime.now()
        var t = now.toLocalDate().atTime(Store.alarmHour(), Store.alarmMin())
        if (!t.isAfter(now)) t = t.plusDays(1)
        val at = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(ctx, at, pi(ctx, A_DAY, REQ_DAY), clock = true)
    }

    fun cancelDaily(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi(ctx, A_DAY, REQ_DAY))
    }

    fun showSlot(ctx: Context, k: Int) {
        val start = Store.startAt()
        val from = start + (k - 1) * SLOT_MS
        val to = start + k * SLOT_MS
        val i = Intent(ctx, MainActivity::class.java)
            .putExtra("page", 1)
            .putExtra("slot", k - 1)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val content = PendingIntent.getActivity(
            ctx, 9000 + k, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CH_SLOT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("记录一下：${Fmt.hm(from)} – ${Fmt.hm(to)}")
            .setContentText("这一阶段干了什么？写一句就行")
            .setStyle(NotificationCompat.BigTextStyle().bigText("这一阶段干了什么？点开写一句，数据页会按时间线排好。"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(content)
            .build()
        notify(ctx, 11, n)
    }

    fun showDaily(ctx: Context) {
        val i = Intent(ctx, MainActivity::class.java)
            .putExtra("page", 0)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val content = PendingIntent.getActivity(
            ctx, 9001, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CH_DAY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("早上好")
            .setContentText("季节 · 天气 · 穿衣 · 卫生 · 喝水吃早餐 · 安排今天")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(content)
            .build()
        notify(ctx, 12, n)
    }

    private fun notify(ctx: Context, id: Int, n: android.app.Notification) {
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}
