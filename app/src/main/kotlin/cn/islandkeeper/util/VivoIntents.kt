package cn.islandkeeper.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import cn.islandkeeper.KeeperApp

/**
 * vivo / i管家 设置页跳转封装。
 *
 * 为什么用「候选组件名 + resolveActivity 逐个尝试」：
 * OriginOS 各版本、vivo 与 iQOO 的 i管家包名/Activity 名并不统一，且属于未公开的私有界面，
 * 硬编码唯一组件在多数机型上会 ActivityNotFoundException。
 * 尝试失败一律降级到「系统应用详情页 + 手动路径文字」，不假装能跳。
 */
object VivoIntents {

    private val MANAGER_CANDIDATES = listOf(
        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.activity.StartupManagerActivity"),
        ComponentName("com.iqoo.secure", "com.iqoo.secure.MainActivity"),
        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.activity.PermissionActivity"),
        ComponentName("com.vivo.abe", "com.vivo.abe.activity.ABEActivity"),
        ComponentName("com.vivo.abe", "com.vivo.abe.MainActivity"),
        ComponentName("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity"),
        ComponentName("com.android.settings", "com.android.settings.Settings")
    )

    private val ATOM_CANDIDATES = listOf(
        ComponentName("com.vivo.music", "com.vivo.music.ui.MusicMainActivity"),
        ComponentName("com.vivo.music", "com.vivo.music.activity.MainActivity"),
        ComponentName("com.bbk.music", "com.bbk.music.ui.MusicMainActivity"),
        ComponentName("com.android.systemui", "com.android.systemui.media.MediaSettingsActivity")
    )

    /** 尽力打开 i管家的自启动/后台管理页；失败则打开本 App 的系统应用详情页 */
    fun openVivoManager(context: Context): Boolean {
        for (cn in MANAGER_CANDIDATES) {
            val intent = Intent().setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                try {
                    context.startActivity(intent)
                    return true
                } catch (_: Throwable) {
                    // 继续尝试下一个候选
                }
            }
        }
        return openAppDetails(context)
    }

    /** 尽力打开原子随身听 / vivo 音乐；失败返回 false，由 UI 提示下拉控制中心手动进入 */
    fun openAtomSettings(context: Context): Boolean {
        for (cn in ATOM_CANDIDATES) {
            val intent = Intent().setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                try {
                    context.startActivity(intent)
                    return true
                } catch (_: Throwable) {
                }
            }
        }
        // 再退一步：打开 vivo 音乐的 launcher 入口（若安装）
        val launch = context.packageManager.getLaunchIntentForPackage("com.vivo.music")
        if (launch != null) {
            return try {
                context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Throwable) {
                false
            }
        }
        return false
    }

    fun openAppDetails(context: Context): Boolean = try {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + context.packageName)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        false
    }

    fun openBatteryOptimization(context: Context): Boolean = try {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:" + context.packageName)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        openAppDetails(context)
    }

    /** 用户把常驻渠道降级成静默/关闭时，直接跳到该渠道设置页 */
    fun openChannelSettings(context: Context, channelId: String = KeeperApp.CHANNEL_KEEPER): Boolean = try {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        openAppDetails(context)
    }

    fun toast(context: Context, msg: String) {
        Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()
    }
}
