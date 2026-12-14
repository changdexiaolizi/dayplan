package com.dayplan.app.rest

/**
 * 服务与界面之间的内存镜像。服务每秒更新，界面直接读，避免读到十秒前的旧值。
 */
object RestState {
    @Volatile var running: Boolean = false
    @Volatile var usedMs: Long = 0L
    @Volatile var breakEndsAt: Long = 0L
    @Volatile var nextBreakMin: Int = 20
    @Volatile var paused: Boolean = false
    @Volatile var inWindow: Boolean = true
    @Volatile var segments: String = "[]"
    @Volatile var rounds: Int = 0
}
