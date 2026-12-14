package com.dayplan.app.rest

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * 用「使用情况访问」权限猜当前前台应用，判断是不是看视频/打游戏。
 * 没授权时一路返回 false，绿边照常全亮。
 */
class ForegroundDetector(private val context: Context) {

    private val usm =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun hasPermission(): Boolean {
        val manager = usm ?: return false
        val now = System.currentTimeMillis()
        val stats = try {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 120_000L, now)
        } catch (e: Exception) {
            null
        }
        return !stats.isNullOrEmpty()
    }

    fun currentPackage(): String? {
        val manager = usm ?: return null
        val now = System.currentTimeMillis()
        val events = try {
            manager.queryEvents(now - 90_000L, now)
        } catch (e: Exception) {
            return null
        } ?: return null

        var best: String? = null
        var bestTs = 0L
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.timeStamp >= bestTs) {
                bestTs = e.timeStamp
                best = e.packageName
            }
        }
        return best
    }

    fun isRelaxed(pkg: String): Boolean {
        if (RELAXED.contains(pkg)) return true
        return try {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            info.category == ApplicationInfo.CATEGORY_GAME
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        private val RELAXED = setOf(
            "com.google.android.youtube",
            "tv.danmaku.bili",
            "com.ss.android.ugc.aweme",
            "com.ss.android.ugc.aweme.lite",
            "com.smile.gifmaker",
            "com.tencent.qqlive",
            "com.qiyi.video",
            "com.youku.phone",
            "com.netflix.mediaclient",
            "com.miui.videoplayer",
            "org.videolan.vlc",
            "com.tencent.qqmusic",
            "com.netease.cloudmusic"
        )
    }
}
