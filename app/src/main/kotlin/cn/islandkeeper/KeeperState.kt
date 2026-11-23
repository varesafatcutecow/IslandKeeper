package cn.islandkeeper

import java.util.concurrent.CopyOnWriteArrayList

/**
 * 进程内诊断状态快照。
 *
 * 用单例而不是 Binder：诊断页只做只读展示，服务与页面在同一进程，
 * 单例 + @Volatile 足够，也避免为了一个排障页面引入 bound service 的复杂度。
 * 进程被杀后状态自然归零，诊断页会同时用 ActivityManager 交叉验证服务是否真的在跑。
 */
object KeeperState {

    @Volatile var serviceRunning = false
    @Volatile var sessionActive = false
    @Volatile var playbackState: String = "STATE_NONE"
    @Volatile var playbackPositionMs: Long = 0L
    @Volatile var audioTrackState: String = "未创建"
    @Volatile var audioTrackSessionId: Int = -1
    @Volatile var audioTrackBytesWritten: Long = 0L
    @Volatile var focusMode: String = "-"
    @Volatile var audioFocusGranted: Boolean? = null
    @Volatile var heartbeatCount: Long = 0L
    @Volatile var lastHeartbeatAt: Long = 0L
    @Volatile var lastAction: String = "-"
    @Volatile var lastError: String = "无"
    @Volatile var startAt: Long = 0L

    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }

    fun notifyChanged() {
        listeners.forEach { runCatching { it.invoke() } }
    }

    fun markStopped() {
        serviceRunning = false
        sessionActive = false
        playbackState = "STATE_STOPPED"
        playbackPositionMs = 0L
        audioTrackState = "已释放"
        audioTrackSessionId = -1
        audioTrackBytesWritten = 0L
        focusMode = "-"
        audioFocusGranted = null
        heartbeatCount = 0L
        lastHeartbeatAt = 0L
        startAt = 0L
        notifyChanged()
    }
}
