package com.dayplan.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        when (intent.action) {
            Reminders.A_SLOT -> {
                Store.setLastSlotAt(System.currentTimeMillis())
                if (!Store.running()) return
                val k = intent.getIntExtra("index", 1)
                Reminders.showSlot(ctx, k)
                Reminders.scheduleNext(ctx)
            }
            Reminders.A_MIDNIGHT -> {
                Store.endAtMidnight()
                SoundService.stop(ctx)
                Reminders.cancelSlot(ctx)
                Reminders.scheduleMidnight(ctx)
            }
            Reminders.A_DAY -> {
                Reminders.showDaily(ctx)
                Reminders.scheduleDaily(ctx)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        Store.init(ctx)
        Reminders.init(ctx)
        if (Store.alarmOn()) Reminders.scheduleDaily(ctx)
        Reminders.scheduleMidnight(ctx)
        if (Store.running()) Reminders.scheduleNext(ctx)
    }
}
