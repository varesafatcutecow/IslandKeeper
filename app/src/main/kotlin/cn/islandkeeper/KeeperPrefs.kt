package cn.islandkeeper

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * 全部配置的唯一来源（SharedPreferences）。
 *
 * 为什么服务不缓存配置而是每次刷新都重新读：
 * 用户在主界面改文案/图标后，只需给服务发一条 ACTION_APPLY_CONTENT，
 * 服务重读这里并重建 MediaMetadata + 通知即可「立即生效、无需重启服务」。
 */
class KeeperPrefs(context: Context) {

    private val app = context.applicationContext
    private val sp: SharedPreferences = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var title: String
        get() = sp.getString(K_TITLE, "♾ 常驻中") ?: "♾ 常驻中"
        set(v) = sp.edit().putString(K_TITLE, v).apply()

    var artist: String
        get() = sp.getString(K_ARTIST, "IslandKeeper · 无声常驻") ?: "IslandKeeper · 无声常驻"
        set(v) = sp.edit().putString(K_ARTIST, v).apply()

    var album: String
        get() = sp.getString(K_ALBUM, "媒体会话投放器") ?: "媒体会话投放器"
        set(v) = sp.edit().putString(K_ALBUM, v).apply()

    /** 封面来源：内置预设或用户相册图片 */
    var cover: String
        get() = sp.getString(K_COVER, COVER_MUSE) ?: COVER_MUSE
        set(v) = sp.edit().putString(K_COVER, v).apply()

    /** 音频焦点模式，默认 A（不抢焦点） */
    var focusMode: String
        get() = sp.getString(K_FOCUS, FOCUS_NONE) ?: FOCUS_NONE
        set(v) = sp.edit().putString(K_FOCUS, v).apply()

    /** 点击岛 / 通知的行为 */
    var clickAction: String
        get() = sp.getString(K_CLICK, CLICK_APP) ?: CLICK_APP
        set(v) = sp.edit().putString(K_CLICK, v).apply()

    var targetPackage: String
        get() = sp.getString(K_TARGET, "") ?: ""
        set(v) = sp.edit().putString(K_TARGET, v).apply()

    /** 仅充电时常驻 */
    var chargeOnly: Boolean
        get() = sp.getBoolean(K_CHARGE_ONLY, false)
        set(v) = sp.edit().putBoolean(K_CHARGE_ONLY, v).apply()

    /** 定时关闭分钟数，0 = 不启用 */
    var timerMinutes: Int
        get() = sp.getInt(K_TIMER, 0)
        set(v) = sp.edit().putInt(K_TIMER, v).apply()

    /** 会话心跳周期（秒），限制在 2~5 秒：太快耗电，太慢可能被 ROM 判定会话过期 */
    var heartbeatSeconds: Int
        get() = sp.getInt(K_HEARTBEAT, 3).coerceIn(2, 5)
        set(v) = sp.edit().putInt(K_HEARTBEAT, v.coerceIn(2, 5)).apply()

    /** 用户是否主动开启了常驻（开机自启与任务移除重启都以此为准） */
    var serviceEnabled: Boolean
        get() = sp.getBoolean(K_ENABLED, false)
        set(v) = sp.edit().putBoolean(K_ENABLED, v).apply()

    var setupDone: Boolean
        get() = sp.getBoolean(K_SETUP, false)
        set(v) = sp.edit().putBoolean(K_SETUP, v).apply()

    // ---------------- v1.1 液态玻璃参数 ----------------
    // 四个默认值全部拉满 = 官方 GlassPlayground 的「单块玻璃满配」，
    // 对应滑杆 valueRange 的上界：blur 32dp、两个折射 1.0、色散 1.0(>0 即开)。
    var glassBlurDp: Float
        get() = sp.getFloat(K_G_BLUR, 32f)
        set(v) = sp.edit().putFloat(K_G_BLUR, v).apply()

    var glassRefractionHeight: Float
        get() = sp.getFloat(K_G_HEIGHT, 1f)
        set(v) = sp.edit().putFloat(K_G_HEIGHT, v).apply()

    var glassRefractionAmount: Float
        get() = sp.getFloat(K_G_AMOUNT, 1f)
        set(v) = sp.edit().putFloat(K_G_AMOUNT, v).apply()

    var glassChromatic: Float
        get() = sp.getFloat(K_G_CHROMA, 1f)
        set(v) = sp.edit().putFloat(K_G_CHROMA, v).apply()

    /** 可拖拽放大镜 / 悬浮检视球开关 */
    var magnifierEnabled: Boolean
        get() = sp.getBoolean(K_MAGNIFIER, true)
        set(v) = sp.edit().putBoolean(K_MAGNIFIER, v).apply()

    /** 是否使用用户自定义底图（false = 内置绚丽壁纸） */
    var wallpaperCustom: Boolean
        get() = sp.getBoolean(K_WALLPAPER, false)
        set(v) = sp.edit().putBoolean(K_WALLPAPER, v).apply()

    /** 把四个玻璃参数一次性恢复为满配 */
    fun fullGlass() {
        sp.edit()
            .putFloat(K_G_BLUR, 32f)
            .putFloat(K_G_HEIGHT, 1f)
            .putFloat(K_G_AMOUNT, 1f)
            .putFloat(K_G_CHROMA, 1f)
            .apply()
    }

    /** 自定义封面统一落到内部私有文件，避免依赖 Uri 持久化权限在重启后失效 */
    val customCoverFile: File
        get() = File(app.filesDir, "cover_custom.png")

    companion object {
        const val PREF_NAME = "islandkeeper"

        const val COVER_MUSE = "muse"        // 用户提供的 App 图标
        const val COVER_AURORA = "aurora"    // 内置渐变预设
        const val COVER_INK = "ink"
        const val COVER_MINT = "mint"
        const val COVER_CUSTOM = "custom"

        const val FOCUS_NONE = "none"        // A：不申请音频焦点
        const val FOCUS_GAIN = "gain"        // B：AUDIOFOCUS_GAIN（激进）

        const val CLICK_APP = "app"
        const val CLICK_TARGET = "target"
        const val CLICK_NONE = "none"

        private const val K_TITLE = "title"
        private const val K_ARTIST = "artist"
        private const val K_ALBUM = "album"
        private const val K_COVER = "cover"
        private const val K_FOCUS = "focus"
        private const val K_CLICK = "click"
        private const val K_TARGET = "target"
        private const val K_CHARGE_ONLY = "chargeOnly"
        private const val K_TIMER = "timer"
        private const val K_HEARTBEAT = "heartbeat"
        private const val K_ENABLED = "enabled"
        private const val K_SETUP = "setupDone"

        private const val K_G_BLUR = "gBlur"
        private const val K_G_HEIGHT = "gHeight"
        private const val K_G_AMOUNT = "gAmount"
        private const val K_G_CHROMA = "gChroma"
        private const val K_MAGNIFIER = "magnifier"
        private const val K_WALLPAPER = "wallpaperCustom"
    }
}
