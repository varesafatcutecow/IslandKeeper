package cn.islandkeeper.ui

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import cn.islandkeeper.IslandService
import cn.islandkeeper.KeeperApp
import cn.islandkeeper.KeeperPrefs

/** 用 ActivityManager 交叉验证服务是否真的在跑（KeeperState 在进程重启后会归零） */
fun isServiceRunning(context: Context): Boolean = try {
    val am = context.getSystemService(ActivityManager::class.java)
    am?.getRunningServices(Int.MAX_VALUE)?.any {
        it.service.className == IslandService::class.java.name
    } ?: false
} catch (_: Throwable) {
    false
}

/** 向导项状态（只读） */
fun checkSetupItems(context: Context): List<Pair<String, Boolean>> {
    val nm = context.getSystemService(NotificationManager::class.java)
    val notifOk = if (Build.VERSION.SDK_INT >= 33) {
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED &&
            (nm?.areNotificationsEnabled() ?: false)
    } else {
        nm?.areNotificationsEnabled() ?: false
    }
    val pm = context.getSystemService(PowerManager::class.java)
    val batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    val channel = nm?.getNotificationChannel(KeeperApp.CHANNEL_KEEPER)
    val channelOk = channel != null && channel.importance != NotificationManager.IMPORTANCE_NONE
    return listOf(
        "通知权限" to notifOk,
        "忽略电池优化" to batteryOk,
        "常驻通知渠道未被关闭" to channelOk
    )
}

fun prefsOf(context: Context): KeeperPrefs = KeeperPrefs(context.applicationContext)
