package cn.islandkeeper.ui

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.PowerManager
import cn.islandkeeper.KeeperApp
import cn.islandkeeper.KeeperState

/** 诊断页文本（v1.1 内嵌在「参数」Tab，每秒重组一次） */
fun buildDiagnostics(context: Context, running: Boolean): String {
    val sb = StringBuilder()
    val yn = { b: Boolean -> if (b) "是 ✅" else "否 ⚠" }

    sb.append("服务 ActivityManager : ${yn(running)}\n")
    sb.append("进程内 serviceRunning: ${yn(KeeperState.serviceRunning)}\n")
    sb.append("MediaSession active  : ${yn(KeeperState.sessionActive)}\n")
    sb.append("PlaybackState        : ${KeeperState.playbackState}\n")
    sb.append("position             : ${KeeperState.playbackPositionMs} ms\n")
    sb.append("心跳次数 / 最后动作  : ${KeeperState.heartbeatCount} / ${KeeperState.lastAction}\n")
    sb.append("AudioTrack           : ${KeeperState.audioTrackState}\n")
    sb.append("静音 PCM 已写入      : ${KeeperState.audioTrackBytesWritten} bytes\n")
    sb.append("音频焦点             : ${KeeperState.focusMode}\n")
    sb.append("最近错误             : ${KeeperState.lastError}\n")

    val pm = context.getSystemService(PowerManager::class.java)
    sb.append("\n忽略电池优化        : ${yn(pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false)}\n")
    val nm = context.getSystemService(NotificationManager::class.java)
    val ch = nm?.getNotificationChannel(KeeperApp.CHANNEL_KEEPER)
    sb.append("通知总开关           : ${yn(nm?.areNotificationsEnabled() ?: false)}\n")
    sb.append("常驻渠道 importance : ${ch?.importance ?: "未创建"}\n")

    val am = context.getSystemService(AudioManager::class.java)
    val active = am?.activePlaybackConfigurations ?: emptyList()
    val media = active.count { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }
    sb.append("系统活跃播放 / MEDIA : ${active.size} / $media\n")
    active.take(3).forEachIndexed { i, cfg ->
        sb.append("  #$i usage=${cfg.audioAttributes.usage} contentType=${cfg.audioAttributes.contentType}\n")
    }

    sb.append("\n结论：")
    sb.append(
        when {
            !running -> "服务未运行，去「开关信息」打开。"
            !KeeperState.sessionActive -> "会话未 active，看最近错误。"
            KeeperState.audioTrackState != "PLAYSTATE_PLAYING" -> "无声流不在播放，心跳会自动重拉。"
            media == 0 -> "系统没看到 USAGE_MEDIA 播放，可试 B 激进焦点。"
            else -> "本地三项正常；岛不显示基本是 vivo 音源白名单问题。"
        }
    )
    return sb.toString()
}
