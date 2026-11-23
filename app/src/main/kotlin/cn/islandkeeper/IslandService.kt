package cn.islandkeeper

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import cn.islandkeeper.ui.MainActivity
import cn.islandkeeper.util.CoverPresets

/**
 * 常驻引擎：前台服务 + MediaStyle 常驻通知 + 活跃 MediaSession + 真实无声 AudioTrack 流。
 *
 * 本类不做任何 UI 绘制。岛是 vivo 原子随身听读到「活跃媒体会话」后由 SystemUI 原生渲染的，
 * 我们只负责把标题/副标题/封面写进 MediaMetadata，并让会话长期处于 STATE_PLAYING。
 *
 * 「常驻」的三个关键点：
 * 1) 真实音频流（SilentAudioPlayer）—— 防止被判为空会话；
 * 2) 2~5 秒心跳重发 PlaybackState 且 position 持续变化 —— 防止 ROM 判定会话过期；
 * 3) START_STICKY + onTaskRemoved 兜底重启 —— 进程被回收后能回来。
 */
class IslandService : Service() {

    private lateinit var prefs: KeeperPrefs
    private var session: MediaSession? = null
    private var player: SilentAudioPlayer? = null
    private var coverBitmap: Bitmap? = null
    private var focusRequest: AudioFocusRequest? = null
    private var startAt = 0L

    private val handler = Handler(Looper.getMainLooper())
    private var heartbeat: Runnable? = null

    private val audioManager: AudioManager by lazy {
        getSystemService(AudioManager::class.java)!!
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeeperPrefs(this)
        KeeperState.lastAction = "onCreate"
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_STOP -> {
                fullStop("用户关闭")
                START_NOT_STICKY   // 用户主动关闭，不要让系统把服务拉回来
            }
            ACTION_APPLY_CONTENT -> {
                if (KeeperState.serviceRunning) refreshContent()
                START_STICKY
            }
            ACTION_RESUME -> {
                if (KeeperState.serviceRunning) resumePlayback()
                START_STICKY
            }
            else -> {
                // null = START_STICKY 被系统重启；ACTION_START = 用户/磁贴/通知点击启动
                startEngine()
                START_STICKY
            }
        }
    }

    // ---------------------------------------------------------------- 启动

    private fun startEngine() {
        // 幂等：划掉任务卡片 / 磁贴连点时可能重复收到 ACTION_START，
        // 不重复创建 AudioTrack（否则会多出播放轨、释放时漏掉）。
        if (KeeperState.serviceRunning && player?.isPlaying() == true) {
            runCatching {
                startForeground(
                    KeeperApp.NOTIFICATION_ID, buildNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            }
            refreshContent()
            startHeartbeat()
            return
        }

        try {
            // 1) 会话与内容先准备好
            ensureSession()
            coverBitmap = CoverPresets.build(this, prefs)
            session?.setMetadata(buildMetadata())
            session?.setSessionActivity(buildSessionActivity())

            // 2) 立刻进入前台（startForegroundService 后必须 5 秒内调用，且必须带 mediaPlayback 类型）
            startForeground(
                KeeperApp.NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )

            // 3) 真实但完全无声的音频流
            val p = SilentAudioPlayer()
            player = p
            val audioOk = p.start()

            // 4) 激活会话并长期保持 PLAYING —— 岛出现的直接触发条件
            session?.isActive = true
            startAt = SystemClock.elapsedRealtime()
            publishPlaybackState(PlaybackState.STATE_PLAYING, 0L)

            // 5) 音频焦点策略（默认 A 不抢）
            applyFocusMode()

            // 6) 心跳
            startHeartbeat()

            prefs.serviceEnabled = true
            KeeperState.serviceRunning = true
            KeeperState.sessionActive = true
            KeeperState.startAt = System.currentTimeMillis()
            KeeperState.lastAction = if (audioOk) "已启动" else "已启动（音频流初始化异常，见诊断）"
            if (!audioOk) KeeperState.lastError = "AudioTrack 未启动：会话可能被 ROM 判为空"
            KeeperState.notifyChanged()
        } catch (e: Throwable) {
            // Android 12+ 后台启动 FGS 会抛 BackgroundServiceStartNotAllowedException；
            // Android 14+ 对 mediaPlayback 类型的后台启动更严格。不做反射/隐藏 API 绕过，
            // 只做合规兜底：发通知让用户点一下，由前台 Activity 重新启动。
            KeeperState.lastError = "startEngine: ${e.javaClass.simpleName} ${e.message ?: ""}"
            KeeperState.lastAction = "启动被系统拒绝"
            KeeperState.notifyChanged()
            postRestoreNotification(this)
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
        }
    }

    private fun ensureSession() {
        if (session != null) return
        val s = MediaSession(this, "IslandKeeper").apply {
            setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { resumePlayback() }
                override fun onPause() { resumePlayback() }  // 吃掉暂停：一旦真暂停岛就会掉
                override fun onStop() { resumePlayback() }
                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    resumePlayback()
                    return true
                }
            })
            // 媒体键 PendingIntent：系统把按键派发给活跃会话，我们收到后不暂停
            setMediaButtonReceiver(
                PendingIntent.getBroadcast(
                    this@IslandService, 11,
                    Intent(this@IslandService, MediaButtonReceiver::class.java)
                        .setAction(Intent.ACTION_MEDIA_BUTTON),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }
        session = s
    }

    // ---------------------------------------------------------------- 内容刷新

    /** 主界面改文案/图标后调用：重读配置、重建 Metadata、刷新通知，立即触发岛刷新，无需重启服务 */
    private fun refreshContent() {
        coverBitmap = CoverPresets.build(this, prefs)
        session?.setMetadata(buildMetadata())
        session?.setSessionActivity(buildSessionActivity())
        getSystemService(NotificationManager::class.java)
            ?.notify(KeeperApp.NOTIFICATION_ID, buildNotification())
        // 重新推一次 PLAYING：部分 ROM 只在 PlaybackState 变化时才重读 Metadata
        publishPlaybackState(PlaybackState.STATE_PLAYING)
        // 焦点模式 / 心跳周期也是可即时生效的配置，顺带重设（不重启服务、不重建 AudioTrack）
        applyFocusMode()
        startHeartbeat()
        KeeperState.lastAction = "内容已刷新"
        KeeperState.notifyChanged()
    }

    private fun buildMetadata(): MediaMetadata {
        val art = coverBitmap ?: CoverPresets.build(this, prefs)
        // DISPLAY_ICON 系统建议小图，给 96px；ALBUM_ART / ART 给 256px
        val smallIcon = Bitmap.createScaledBitmap(art, 96, 96, true)
        return MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, prefs.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, prefs.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, prefs.album)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, prefs.title)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, prefs.artist)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION, prefs.album)
            // 不同 ROM / 系统版本读的字段不一样，三个图标字段都写同一张图最稳
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
            .putBitmap(MediaMetadata.METADATA_KEY_ART, art)
            .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, smallIcon)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, 3_600_000L)
            .build()
    }

    private fun buildSessionActivity(): PendingIntent? {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return when (prefs.clickAction) {
            KeeperPrefs.CLICK_NONE -> null
            KeeperPrefs.CLICK_TARGET -> {
                val launch = packageManager.getLaunchIntentForPackage(prefs.targetPackage)
                if (launch != null) {
                    PendingIntent.getActivity(this, 21, launch, flags)
                } else {
                    appPendingIntent(flags)  // 包名无效时优雅回退到打开本 App
                }
            }
            else -> appPendingIntent(flags)
        }
    }

    private fun appPendingIntent(flags: Int): PendingIntent =
        PendingIntent.getActivity(
            this, 20,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags
        )

    private fun buildNotification(): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stopIntent = PendingIntent.getBroadcast(
            this, 22,
            Intent(this, ActionReceiver::class.java).setAction(ACTION_STOP),
            flags
        )
        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(session?.sessionToken)
            .setShowActionsInCompactView(0)

        // MediaStyle 通知必须与 sessionToken 关联，系统/原子随身听据此识别同一会话
        return Notification.Builder(this, KeeperApp.CHANNEL_KEEPER)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle(prefs.title)
            .setContentText(prefs.artist)
            .setSubText(prefs.album)
            .setLargeIcon(coverBitmap)
            .setContentIntent(appPendingIntent(flags))
            .setVisibility(Notification.VISIBILITY_PUBLIC)  // 锁屏显示需要
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setStyle(mediaStyle)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_action_stop),
                    getString(R.string.notif_stop),
                    stopIntent
                ).build()
            )
            .build()
    }

    // ---------------------------------------------------------------- PlaybackState / 心跳

    private fun publishPlaybackState(state: Int, position: Long = SystemClock.elapsedRealtime() - startAt) {
        val ps = PlaybackState.Builder()
            .setState(state, position, if (state == PlaybackState.STATE_PLAYING) 1.0f else 0.0f)
            .setActions(
                PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                    PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
            )
            .setBufferedPosition(0L)
            .build()
        session?.setPlaybackState(ps)
        KeeperState.playbackState = when (state) {
            PlaybackState.STATE_PLAYING -> "STATE_PLAYING"
            PlaybackState.STATE_PAUSED -> "STATE_PAUSED"
            PlaybackState.STATE_STOPPED -> "STATE_STOPPED"
            PlaybackState.STATE_NONE -> "STATE_NONE"
            else -> "STATE_$state"
        }
        KeeperState.playbackPositionMs = position
        KeeperState.sessionActive = session?.isActive == true
    }

    private fun startHeartbeat() {
        heartbeat?.let { handler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                if (!KeeperState.serviceRunning) return

                // 定时关闭 / 仅充电策略
                if (shouldStopByPolicy()) {
                    fullStop(KeeperState.lastAction)
                    return
                }

                // 关键：周期性重发 PlaybackState，position 持续推进，
                // 让 ROM 看到会话「活着且在变化」，避免长时间无变化被判过期后岛消失。
                publishPlaybackState(
                    PlaybackState.STATE_PLAYING,
                    SystemClock.elapsedRealtime() - startAt
                )
                KeeperState.heartbeatCount++
                KeeperState.lastHeartbeatAt = System.currentTimeMillis()

                // 每隔 3 个心跳刷一次通知，避免每 2~5 秒打扰状态栏
                if (KeeperState.heartbeatCount % 3L == 0L) {
                    getSystemService(NotificationManager::class.java)
                        ?.notify(KeeperApp.NOTIFICATION_ID, buildNotification())
                }

                // 流被 ROM 冻结/杀掉时自愈（不新建服务，只重拉 AudioTrack）
                if (player?.isPlaying() != true) {
                    KeeperState.lastError = "AudioTrack 意外停止，已重拉"
                    player?.stop()
                    player?.start()
                }

                KeeperState.notifyChanged()
                handler.postDelayed(this, prefs.heartbeatSeconds * 1000L)
            }
        }
        heartbeat = r
        handler.postDelayed(r, prefs.heartbeatSeconds * 1000L)
    }

    private fun shouldStopByPolicy(): Boolean {
        val minutes = prefs.timerMinutes
        if (minutes > 0 && SystemClock.elapsedRealtime() - startAt >= minutes * 60_000L) {
            KeeperState.lastAction = "定时关闭（${minutes} 分钟）"
            return true
        }
        if (prefs.chargeOnly && !isCharging()) {
            KeeperState.lastAction = "仅充电时常驻：已拔电"
            return true
        }
        return false
    }

    /**
     * 读 ACTION_BATTERY_CHANGED 的 sticky 广播判断是否插着电。
     * 用 registerReceiver(null, filter) 只取 sticky、不注册常驻接收器，
     * 因此不触发 Android 13+ 动态注册必须声明 RECEIVER_EXPORTED/NOT_EXPORTED 的限制。
     */
    private fun isCharging(): Boolean {
        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }

    /** 媒体键 / 拔耳机 / 系统发来 PAUSE 时：不真暂停，立即把状态推回 PLAYING */
    private fun resumePlayback() {
        if (!KeeperState.serviceRunning) return
        if (player?.isPlaying() != true) {
            player?.stop()
            player?.start()
        }
        session?.isActive = true
        publishPlaybackState(PlaybackState.STATE_PLAYING)
        KeeperState.lastAction = "收到媒体键/NOISY，已恢复 PLAYING"
        KeeperState.notifyChanged()
    }

    // ---------------------------------------------------------------- 音频焦点

    private fun applyFocusMode() {
        releaseFocus()
        if (prefs.focusMode == KeeperPrefs.FOCUS_GAIN) {
            KeeperState.focusMode = "B 激进 AUDIOFOCUS_GAIN"
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .setAcceptsDelayedFocusGain(false)
                // 焦点丢失也不停止：静音流继续存在，岛才不会掉
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = req
            val result = audioManager.requestAudioFocus(req)
            KeeperState.audioFocusGranted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            // 模式 A（默认）：完全不申请焦点，用户听歌/看视频不受影响
            KeeperState.focusMode = "A 不抢焦点（推荐）"
            KeeperState.audioFocusGranted = null
        }
    }

    private fun releaseFocus() {
        focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }

    // ---------------------------------------------------------------- 彻底关闭

    /** 释放所有资源（不含 stopSelf，供 onDestroy 复用） */
    private fun releaseAll(reason: String) {
        heartbeat?.let { handler.removeCallbacks(it) }
        heartbeat = null
        releaseFocus()

        // 顺序很关键：先让会话失活、状态置停，岛才会「立即」消失，
        // 然后再释放流与通知。若只 kill 服务，SystemUI 可能还缓存着岛。
        runCatching { publishPlaybackState(PlaybackState.STATE_STOPPED, 0L) }
        runCatching { session?.setPlaybackState(null) }   // 等价于 STATE_NONE
        runCatching { session?.isActive = false }
        runCatching { session?.release() }
        session = null

        player?.stop()
        player = null
        coverBitmap = null

        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java)?.cancel(KeeperApp.NOTIFICATION_ID)

        prefs.serviceEnabled = false   // 关闭后开机自启 / 任务移除不再拉起
        KeeperState.lastAction = reason
        KeeperState.markStopped()
    }

    private fun fullStop(reason: String) {
        releaseAll(reason)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 划掉最近任务卡片：START_STICKY 通常会把服务拉回来，
        // 但 Android 12+ 限制后台启动 FGS，因此主动尝试一次，失败走通知兜底。
        if (prefs.serviceEnabled) {
            try {
                startForegroundService(
                    Intent(this, IslandService::class.java).setAction(ACTION_START)
                )
            } catch (e: Throwable) {
                KeeperState.lastError = "onTaskRemoved: ${e.javaClass.simpleName}"
                postRestoreNotification(this)
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // 进程结束或系统回收时也要把会话置为 inactive，避免留下「幽灵岛」
        if (KeeperState.serviceRunning || session != null) releaseAll("onDestroy")
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "cn.islandkeeper.ACTION_START"
        const val ACTION_STOP = "cn.islandkeeper.ACTION_STOP"
        const val ACTION_APPLY_CONTENT = "cn.islandkeeper.ACTION_APPLY_CONTENT"
        const val ACTION_RESUME = "cn.islandkeeper.ACTION_RESUME"
        const val EXTRA_FROM_RESTORE = "from_restore"

        /** 仅从用户可见交互（Activity / 磁贴 / 通知点击）调用，满足 Android 12+ FGS 启动限制 */
        fun startFromUi(context: Context) {
            context.startForegroundService(
                Intent(context, IslandService::class.java).setAction(ACTION_START)
            )
        }

        fun requestStop(context: Context) {
            try {
                context.startService(Intent(context, IslandService::class.java).setAction(ACTION_STOP))
            } catch (_: Throwable) {
                // 服务已经不在了，忽略
            }
        }

        fun requestApplyContent(context: Context) {
            if (!KeeperState.serviceRunning) return
            try {
                context.startService(
                    Intent(context, IslandService::class.java).setAction(ACTION_APPLY_CONTENT)
                )
            } catch (_: Throwable) {
            }
        }

        fun requestResume(context: Context) {
            if (!KeeperState.serviceRunning) return
            try {
                context.startService(Intent(context, IslandService::class.java).setAction(ACTION_RESUME))
            } catch (_: Throwable) {
            }
        }

        /**
         * 后台启动 FGS 被拒时的合规兜底：发一条通知，用户点一下打开 MainActivity，
         * 由前台 Activity 自动重新 startForegroundService。
         * 不使用反射/隐藏 API/双进程守护等灰产手段。
         */
        fun postRestoreNotification(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val pi = PendingIntent.getActivity(
                context, 30,
                Intent(context, MainActivity::class.java)
                    .putExtra(EXTRA_FROM_RESTORE, true)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = Notification.Builder(context, KeeperApp.CHANNEL_RESTORE)
                .setSmallIcon(R.drawable.ic_stat_island)
                .setContentTitle(context.getString(R.string.restore_title))
                .setContentText(context.getString(R.string.restore_text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(KeeperApp.RESTORE_NOTIFICATION_ID, n)
        }
    }
}
