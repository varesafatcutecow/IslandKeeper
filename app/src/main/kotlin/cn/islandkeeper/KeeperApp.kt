package cn.islandkeeper

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager

/**
 * 应用入口：只负责建通知渠道。
 *
 * 为什么渠道在这里建：渠道必须在发第一条通知之前创建，且 IMPORTANCE 一旦被用户手动改过，
 * 代码再次 createNotificationChannel 无法把它改回来（这是 Android 8+ 的刻意设计）。
 * 因此常驻渠道首次就建成 IMPORTANCE_LOW + 无声音 + 无震动，尽量避免打扰用户；
 * 诊断页会检测用户是否把它降级成 IMPORTANCE_NONE，并给出手动改回的入口。
 */
class KeeperApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return

        // 常驻通知渠道：低重要性、静默、锁屏公开（锁屏要显示随身听卡片 / 岛，VISIBILITY_PUBLIC 必需）
        val keeper = NotificationChannel(
            CHANNEL_KEEPER,
            getString(R.string.channel_keeper),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_keeper_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(keeper)

        // 兜底提醒渠道：仅在「后台启动 FGS 被系统拒绝」时发一次，需要用户看见并点一下，
        // 所以这里用 IMPORTANCE_HIGH（但仍无声音，只是会弹一下）。
        val restore = NotificationChannel(
            CHANNEL_RESTORE,
            getString(R.string.channel_restore),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_restore_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(restore)
    }

    companion object {
        const val CHANNEL_KEEPER = "island_keeper"
        const val CHANNEL_RESTORE = "island_restore"
        const val NOTIFICATION_ID = 1001
        const val RESTORE_NOTIFICATION_ID = 1002
    }
}
