package com.dayplan.app.rest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 生效时段开始了，把前台服务拉起来。 */
class WindowAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = RestStore(context)
        if (!store.enabled) return
        WindowAlarm.schedule(context, store.activeStart, store.activeEnd)
        if (TimeWindow.contains(store.activeStart, store.activeEnd)) {
            RestService.send(context, RestService.ACTION_START)
        }
    }
}
