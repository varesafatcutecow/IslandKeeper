package cn.islandkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager

/**
 * 媒体键 / 拔插耳机接收器。
 *
 * 常规音乐 App 在这里会 pause()，但对本项目而言「暂停 = 岛消失」。
 * 所以收到任何按键或 AUDIO_BECOMING_NOISY 都绝不真暂停，只把会话重新推回 PLAYING。
 * 我们的音频本来就是全 0 的静音流，继续播放不会打扰任何人。
 */
class MediaButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_MEDIA_BUTTON,
            AudioManager.ACTION_AUDIO_BECOMING_NOISY -> {
                IslandService.requestResume(context)
            }
        }
    }
}
