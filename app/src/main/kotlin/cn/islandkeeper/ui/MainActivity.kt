package cn.islandkeeper.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import cn.islandkeeper.IslandService
import cn.islandkeeper.KeeperApp

/**
 * v1.1 入口：Compose 全屏液态玻璃界面。
 * 服务层（IslandService / MediaSession / AudioTrack）保持 v1.0 不变，只换 UI 壳。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 内容延伸到状态栏/导航栏下方，玻璃才能折射整张底图
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ensureNotificationPermission()
        setContent { IslandKeeperApp() }
        handleRestore(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRestore(intent)
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9)
        }
    }

    /** 后台启动 FGS 被拒时兜底通知的点击：此时 Activity 已可见，重启服务合规 */
    private fun handleRestore(intent: Intent?) {
        if (intent?.getBooleanExtra(IslandService.EXTRA_FROM_RESTORE, false) != true) return
        intent.removeExtra(IslandService.EXTRA_FROM_RESTORE)
        getSystemService(NotificationManager::class.java)
            ?.cancel(KeeperApp.RESTORE_NOTIFICATION_ID)
        window.decorView.post {
            try {
                IslandService.startFromUi(this)
            } catch (_: Throwable) {
            }
        }
    }
}
