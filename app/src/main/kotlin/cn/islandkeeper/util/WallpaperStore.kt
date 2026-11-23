package cn.islandkeeper.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import cn.islandkeeper.KeeperPrefs
import cn.islandkeeper.R
import java.io.File
import java.io.FileOutputStream

/**
 * v1.1 自定义底图。
 *
 * 为什么必须有底图：液态玻璃的 vibrancy / blur / lens 都是对「下层像素」做折射，
 * 纯色或暗淡背景上几乎看不出边缘色散与放大，玻璃会显得像一块普通半透明卡片。
 * 因此内置一张高饱和、多光斑的绚丽壁纸作为默认底图，并允许用户换成自己的图。
 *
 * 图片统一落到内部私有文件（而不是保存 Uri）：Uri 的持久化读权限在部分国产 ROM
 * 重启后会失效，而壁纸是每次冷启动都要读的。
 */
object WallpaperStore {

    private const val FILE_NAME = "wallpaper_custom.jpg"
    private const val MAX_W = 1440
    private const val MAX_H = 2560

    fun customFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    /** 读取当前生效的底图：自定义优先，异常或文件缺失时回退内置绚丽壁纸 */
    fun load(context: Context, prefs: KeeperPrefs): ImageBitmap {
        val app = context.applicationContext
        return try {
            val f = customFile(app)
            val bmp = if (prefs.wallpaperCustom && f.exists()) {
                BitmapFactory.decodeFile(f.absolutePath)
            } else {
                null
            }
            (bmp ?: BitmapFactory.decodeResource(app.resources, R.drawable.wallpaper_default))
                .asImageBitmap()
        } catch (_: Throwable) {
            BitmapFactory.decodeResource(app.resources, R.drawable.wallpaper_default).asImageBitmap()
        }
    }

    /** 相册选图后：解码 → 等比缩放到不超过 1440x2560 → 写内部文件 */
    fun save(context: Context, uri: Uri): Boolean = try {
        val app = context.applicationContext
        val source = ImageDecoder.createSource(app.contentResolver, uri)
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(MAX_W, MAX_H)
        }
        val argb = if (decoded.config == Bitmap.Config.ARGB_8888) decoded
        else decoded.copy(Bitmap.Config.ARGB_8888, false)
        FileOutputStream(customFile(app)).use { out ->
            argb.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        if (argb !== decoded) argb.recycle()
        decoded.recycle()
        true
    } catch (_: Throwable) {
        false
    }

    fun reset(context: Context) {
        runCatching { customFile(context.applicationContext).delete() }
    }
}
