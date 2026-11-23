package cn.islandkeeper.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import cn.islandkeeper.KeeperPrefs
import cn.islandkeeper.R
import java.io.FileOutputStream

/**
 * 生成写入 MediaMetadata 的封面 Bitmap。
 *
 * 关键约束：
 * 1) 必须是软件位图（ARGB_8888）。HARDWARE 位图跨 Binder 给系统媒体框架会抛异常。
 * 2) 控制在 256x256。MediaMetadata 走 Binder，图太大容易触发 TransactionTooLarge
 *    或被系统缩放成糊图，256 在原子岛/锁屏卡片上已经足够清晰。
 */
object CoverPresets {

    const val SIZE = 256

    fun labels(): List<String> = listOf(
        "内置 · 主子图标（你发的图）",
        "内置 · 极光紫",
        "内置 · 墨黑",
        "内置 · 薄荷",
        "自定义 · 相册图片"
    )

    fun values(): List<String> = listOf(
        KeeperPrefs.COVER_MUSE,
        KeeperPrefs.COVER_AURORA,
        KeeperPrefs.COVER_INK,
        KeeperPrefs.COVER_MINT,
        KeeperPrefs.COVER_CUSTOM
    )

    /** 按当前配置产出封面；任何异常都回退到内置图，绝不让岛上图标为空 */
    fun build(context: Context, prefs: KeeperPrefs): Bitmap = try {
        when (prefs.cover) {
            KeeperPrefs.COVER_AURORA -> gradient(0xFF7B4BFF.toInt(), 0xFF20C6C6.toInt(), "∞")
            KeeperPrefs.COVER_INK -> gradient(0xFF20222E.toInt(), 0xFF4A4E63.toInt(), "◈")
            KeeperPrefs.COVER_MINT -> gradient(0xFF43C6A0.toInt(), 0xFFB6E36B.toInt(), "♪")
            KeeperPrefs.COVER_CUSTOM -> {
                val custom = decodeCustom(context, prefs)
                custom ?: decodeMuse(context)
            }
            else -> decodeMuse(context)
        }
    } catch (e: Throwable) {
        decodeMuse(context)
    }

    private fun decodeMuse(context: Context): Bitmap {
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.preset_muse)
            ?: Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        return centerSquare(raw)
    }

    private fun decodeCustom(context: Context, prefs: KeeperPrefs): Bitmap? {
        val f = prefs.customCoverFile
        if (!f.exists()) return null
        val raw = BitmapFactory.decodeFile(f.absolutePath) ?: return null
        return centerSquare(raw)
    }

    private fun gradient(start: Int, end: Int, symbol: String): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, SIZE.toFloat(), SIZE.toFloat(),
                start, end, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), bg)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = SIZE * 0.46f
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL
        }
        val fm = text.fontMetrics
        val baseline = SIZE / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(symbol, SIZE / 2f, baseline, text)
        return bmp
    }

    /** 居中裁正方形 + 缩放，避免拉伸变形 */
    private fun centerSquare(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height)
        val left = (src.width - side) / 2
        val top = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, left, top, side, side)
        val scaled = if (cropped.width == SIZE) cropped
        else Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true)
        // 保证不是 HARDWARE 配置，且是可被 Binder 传递的普通位图
        return scaled.copy(Bitmap.Config.ARGB_8888, false)
    }

    /**
     * 相册选图后调用：ImageDecoder 会处理 EXIF 旋转，解码成 256 的软件位图并落到内部文件。
     * 不保存原始 Uri 权限，重启/换机后依然能读。
     */
    fun saveCustom(context: Context, uri: Uri): Boolean = try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(SIZE * 2, SIZE * 2)
        }
        val final = centerSquare(decoded)
        FileOutputStream(KeeperPrefs(context).customCoverFile).use { out ->
            final.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
    } catch (e: Throwable) {
        false
    }
}
