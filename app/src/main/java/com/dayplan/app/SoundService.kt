package com.dayplan.app

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File

/** 白噪音 / 本地音乐，循环播放，音量浅浅淡入。 */
class SoundService : Service() {

    companion object {
        const val A_START = "dayplan.sound.START"
        const val A_STOP = "dayplan.sound.STOP"
        const val EXTRA = "mode"
        const val WINDOW_MS = 30 * 60 * 1000L
        private const val NID = 3

        fun start(ctx: Context, mode: String) {
            val i = Intent(ctx, SoundService::class.java).setAction(A_START).putExtra(EXTRA, mode)
            runCatching { ContextCompat.startForegroundService(ctx, i) }
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, SoundService::class.java).setAction(A_STOP)
            runCatching { ctx.startService(i) }
        }
    }

    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var generation = 0
    private val stopTask = Runnable {
        release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == A_STOP) {
            release()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(NID, buildNotification())
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        play(intent?.getStringExtra(EXTRA) ?: Store.sound())
        return START_NOT_STICKY
    }

    private fun play(mode: String) {
        release()
        if (mode == "off") {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        // 白噪音只在按下开始后的 30 分钟内放
        val left = Store.startAt() + WINDOW_MS - System.currentTimeMillis()
        if (!Store.started() || left <= 0L) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        val p = MediaPlayer()
        try {
            when (mode) {
                "music" -> {
                    val uri = Store.musicUri()
                    if (uri.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return
                    }
                    p.setDataSource(this, Uri.parse(uri))
                }
                else -> {
                    val file = "sounds/$mode.wav"
                    try {
                        assets.openFd(file).use { afd ->
                            p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        }
                    } catch (e: Exception) {
                        val cache = File(cacheDir, "$mode.wav")
                        if (!cache.exists() || cache.length() == 0L) {
                            assets.open(file).use { ins ->
                                cache.outputStream().use { ins.copyTo(it) }
                            }
                        }
                        p.setDataSource(cache.absolutePath)
                    }
                }
            }
            p.isLooping = true
            p.setVolume(0f, 0f)
            p.prepare()
            p.start()
            player = p
            fadeIn()
            handler.postDelayed(stopTask, left)
        } catch (e: Exception) {
            runCatching { p.release() }
            player = null
        }
    }

    private fun fadeIn() {
        generation++
        val gen = generation
        var step = 0
        val target = 0.55f
        val r = object : Runnable {
            override fun run() {
                if (gen != generation) return
                step++
                val v = target * step / 12f
                runCatching { player?.setVolume(v, v) }
                if (step < 12) handler.postDelayed(this, 220)
            }
        }
        handler.postDelayed(r, 220)
    }

    private fun release() {
        generation++
        handler.removeCallbacksAndMessages(null)
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 9100,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 9101,
            Intent(this, SoundService::class.java).setAction(A_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Reminders.CH_SOUND)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("白噪音播放中")
            .setContentText("开始后 30 分钟自动停，点这里回到日程")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, "关闭声音", stop)
            .build()
    }
}
