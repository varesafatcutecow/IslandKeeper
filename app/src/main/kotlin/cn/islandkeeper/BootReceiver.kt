package cn.islandkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机自启 / 应用更新后恢复。
 *
 * 重要（Android 12 / 14 / 15 / 16 / 17 的现实限制）：
 * 从 API 31 起，应用在后台调用 startForegroundService 会抛
 * BackgroundServiceStartNotAllowedException；API 34 起 mediaPlayback 类型 FGS
 * 又增加了 while-in-use 约束，BOOT_COMPLETED 属于典型的「后台启动」场景，多数机型会被拒。
 * 另外 Android 15+ 还对 FGS 运行时长（如 dataSync/mediaProcessing 24h 上限）做了限制，
 * 不过 mediaPlayback 不在该限时清单内，本项目靠 FGS + 电池白名单长期运行。
 *
 * 因此这里不使用任何反射/隐藏 API 绕过，只做合规兜底：
 * 被拒时发一条通知，用户点一下打开 MainActivity，在用户可见的前台重新启动服务。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        // 用户主动关闭过就不再自启，尊重用户意图
        if (!KeeperPrefs(context).serviceEnabled) return

        try {
            context.startForegroundService(
                Intent(context, IslandService::class.java).setAction(IslandService.ACTION_START)
            )
        } catch (e: Throwable) {
            KeeperState.lastError = "开机自启被系统拒绝: ${e.javaClass.simpleName}"
            IslandService.postRestoreNotification(context)
        }
    }
}
