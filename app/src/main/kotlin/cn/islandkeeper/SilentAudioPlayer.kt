package cn.islandkeeper

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack

/**
 * 「真实但完全无声」的音频流 —— 整个方案成败的关键。
 *
 * 为什么必须是真流：
 * 只调用 MediaSession.setPlaybackState(STATE_PLAYING) 而不产生任何实际音频输出，
 * 在原生 Android 上也许能骗过通知栏，但国产 ROM / AudioManager / Doze 往往会把它判为
 * 「空会话」并停止把它列为活跃音源，原子岛随之消失。AudioTrack 处于 PLAYSTATE_PLAYING
 * 且持续 write，系统音频栈里就存在一条货真价实的 USAGE_MEDIA 播放轨。
 *
 * 为什么选 AudioTrack 而不是「静音 WAV + MediaPlayer」：
 * 1) 不需要打包/生成音频文件，不需要解码器，没有 prepare/loop 的生命周期坑；
 * 2) 写入的 PCM 全是 0，音量天然为 0，再叠加 setVolume(0f) 双保险；
 * 3) 缓冲区取 1 秒，write 一次阻塞约 1 秒，CPU 唤醒频率约 1Hz，功耗远低于
 *    MediaPlayer 循环解码，也不会长期持有 PARTIAL_WAKE_LOCK。
 *
 * 为什么不申请音频焦点（默认 A 模式）：
 * 静音流与其他 App 的媒体并行存在即可，不 requestAudioFocus 就不会压低/打断用户听歌。
 * 焦点是否申请由 IslandService 依据配置决定，本类只负责出声（无声）。
 */
class SilentAudioPlayer {

    @Volatile private var running = false
    @Volatile private var bytesWritten = 0L
    private var track: AudioTrack? = null
    private var writer: Thread? = null

    fun start(): Boolean {
        if (running && track?.playState == AudioTrack.PLAYSTATE_PLAYING) return true

        val minBuffer = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            KeeperState.lastError = "AudioTrack.getMinBufferSize 返回 $minBuffer"
            KeeperState.audioTrackState = "初始化失败"
            return false
        }

        // 44100Hz * 1 声道 * 16bit = 88200 字节/秒，取其作为缓冲区 => 约 1 秒写一次
        val bufferBytes = maxOf(minBuffer * 4, SAMPLE_RATE * 2)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        return try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            // 双保险：数据全 0 已是无声，再显式把音量置 0，杜绝任何 ROM 混音异常导致漏音
            t.setVolume(0f)
            t.play()

            track = t
            running = true
            bytesWritten = 0L

            KeeperState.audioTrackState = "PLAYSTATE_PLAYING"
            KeeperState.audioTrackSessionId = t.audioSessionId
            KeeperState.audioTrackBytesWritten = 0L

            val chunk = ShortArray(bufferBytes / 2)   // 全 0 初始化，即静音 PCM
            writer = Thread({ writeLoop(t, chunk) }, "island-silent-pcm").apply {
                isDaemon = true
                start()
            }
            true
        } catch (e: Throwable) {
            KeeperState.lastError = "AudioTrack 启动失败: ${e.javaClass.simpleName} ${e.message ?: ""}"
            KeeperState.audioTrackState = "启动失败"
            runCatching { track?.release() }
            track = null
            running = false
            false
        }
    }

    private fun writeLoop(t: AudioTrack, zeros: ShortArray) {
        while (running) {
            try {
                if (t.playState != AudioTrack.PLAYSTATE_PLAYING) break
                // WRITE_BLOCKING：写完约 1 秒才返回，天然低功耗
                val written = t.write(zeros, 0, zeros.size, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                bytesWritten += written.toLong() * 2L
                KeeperState.audioTrackBytesWritten = bytesWritten
                KeeperState.audioTrackState = "PLAYSTATE_PLAYING"
            } catch (e: Throwable) {
                // stop() 时 pause/flush/stop/release 会让阻塞中的 write 抛异常，是正常退出路径
                if (running) {
                    KeeperState.lastError = "AudioTrack.write: ${e.javaClass.simpleName}"
                }
                break
            }
        }
        KeeperState.audioTrackState = if (running) "写入线程退出" else "已停止"
    }

    /** 彻底释放：顺序很重要，先让阻塞的 write 退出，再 release，避免 ANR / native 崩溃 */
    fun stop() {
        running = false
        val t = track
        runCatching { t?.pause() }
        runCatching { t?.flush() }
        runCatching { t?.stop() }
        runCatching { writer?.interrupt() }
        writer = null
        runCatching { t?.release() }
        track = null
        KeeperState.audioTrackState = "已释放"
        KeeperState.audioTrackSessionId = -1
    }

    fun isPlaying(): Boolean =
        running && track?.playState == AudioTrack.PLAYSTATE_PLAYING

    companion object {
        const val SAMPLE_RATE = 44100
        const val USAGE_FOR_FOCUS = AudioManager.AUDIOFOCUS_GAIN
    }
}
