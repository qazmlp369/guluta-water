package com.xp.drink_anytime.reminder

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.UserSettings
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * 咕噜獭统一提醒音频引擎与专属语音录制工具：
 * 1. 支持 4 种声音来源：默认清脆提示音 / 系统铃声库 URI / 导入本地音频文件 / 现场录制 AAC 语音；
 * 2. 单例互斥播放（每次起播自动停旧，杜绝通知+锁屏页双响重影），默认最长播放 15 秒自动停止；
 * 3. 采用 `AudioAttributes.USAGE_ALARM` 清晰通道，锁屏亮屏 100% 发声，不再被国产机通知通道降级吞声！
 */
object ReminderSoundPlayer {

    private const val MAX_PLAY_DURATION_MS = 15_000L
    private const val MAX_IMPORT_BYTES = 12L * 1024L * 1024L
    private const val SOUNDS_DIR = "reminder_sounds"
    private const val VOICE_FILE_NAME = "voice_reminder.m4a"
    private const val CUSTOM_AUDIO_PREFIX = "custom_audio"

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val playGeneration = AtomicLong(0L)
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var activeAutoStopRunnable: Runnable? = null
    @Volatile
    private var playing: Boolean = false
    @Volatile
    private var lastPlayStartMs: Long = 0L

    fun isPlaying(): Boolean = playing && (System.currentTimeMillis() - lastPlayStartMs < MAX_PLAY_DURATION_MS)

    /** 按当前 [UserSettings] 播放用户选定的提醒提示音（自动回退系统默认音，零崩溃）。 */
    fun play(
        context: Context,
        settings: UserSettings,
        onCompleted: (() -> Unit)? = null,
    ) {
        if (!settings.soundEnabled) return
        playSource(
            context = context,
            type = settings.reminderSoundType,
            uriOrPath = settings.customSoundUri,
            onCompleted = onCompleted,
        )
    }

    /** 试听或播放指定来源的提示音（支持试听按钮与实际提醒共用同一链路，带代次守卫彻底防连点竞态）。 */
    fun playSource(
        context: Context,
        type: ReminderSoundType,
        uriOrPath: String,
        onCompleted: (() -> Unit)? = null,
    ) {
        val appCtx = context.applicationContext
        stop()
        val gen = playGeneration.incrementAndGet()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val started = when (type) {
            ReminderSoundType.LOCAL_AUDIO,
            ReminderSoundType.VOICE_RECORD,
            -> {
                val file = File(uriOrPath)
                if (uriOrPath.isNotBlank() && file.isFile && file.length() > 0L) {
                    playLocalFile(file, attrs, gen, onCompleted)
                } else {
                    playDefaultNotification(appCtx, attrs, gen, onCompleted)
                }
            }
            ReminderSoundType.SYSTEM_RINGTONE -> {
                val parsed = uriOrPath.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (parsed != null) {
                    playUri(appCtx, parsed, attrs, gen, onCompleted) ||
                        playDefaultNotification(appCtx, attrs, gen, onCompleted)
                } else {
                    playDefaultNotification(appCtx, attrs, gen, onCompleted)
                }
            }
            ReminderSoundType.DEFAULT -> playDefaultNotification(appCtx, attrs, gen, onCompleted)
        }

        if (started && playGeneration.get() == gen) {
            val stopTask = Runnable {
                if (playGeneration.get() == gen) {
                    stop()
                    onCompleted?.invoke()
                }
            }
            synchronized(lock) {
                activeAutoStopRunnable?.let { mainHandler.removeCallbacks(it) }
                activeAutoStopRunnable = stopTask
            }
            mainHandler.postDelayed(stopTask, MAX_PLAY_DURATION_MS)
        } else if (playGeneration.get() == gen) {
            mainHandler.post {
                if (playGeneration.get() == gen) onCompleted?.invoke()
            }
        }
    }

    fun stop() {
        playGeneration.incrementAndGet()
        synchronized(lock) {
            activeAutoStopRunnable?.let { mainHandler.removeCallbacks(it) }
            activeAutoStopRunnable = null
            playing = false
            runCatching {
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) mp.stop()
                    mp.reset()
                    mp.release()
                }
            }
            mediaPlayer = null
            runCatching { ringtone?.stop() }
            ringtone = null
        }
    }

    private fun stopIfGenerationMatches(gen: Long, onCompleted: (() -> Unit)?) {
        if (playGeneration.get() != gen) return
        stop()
        mainHandler.post { onCompleted?.invoke() }
    }

    private fun playLocalFile(
        file: File,
        attrs: AudioAttributes,
        gen: Long,
        onCompleted: (() -> Unit)?,
    ): Boolean = runCatching {
        val mp = MediaPlayer().apply {
            setAudioAttributes(attrs)
            setDataSource(file.absolutePath)
            setOnCompletionListener { stopIfGenerationMatches(gen, onCompleted) }
            setOnErrorListener { _, _, _ ->
                stopIfGenerationMatches(gen, onCompleted)
                true
            }
            prepare()
        }
        synchronized(lock) {
            if (playGeneration.get() != gen) {
                runCatching { mp.release() }
                return false
            }
            mp.start()
            mediaPlayer = mp
            playing = true
            lastPlayStartMs = System.currentTimeMillis()
        }
        true
    }.getOrDefault(false)

    private fun playUri(
        context: Context,
        uri: Uri,
        attrs: AudioAttributes,
        gen: Long,
        onCompleted: (() -> Unit)?,
    ): Boolean {
        val mpOk = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(context, uri)
                setOnCompletionListener { stopIfGenerationMatches(gen, onCompleted) }
                setOnErrorListener { _, _, _ ->
                    stopIfGenerationMatches(gen, onCompleted)
                    true
                }
                prepare()
            }
            synchronized(lock) {
                if (playGeneration.get() != gen) {
                    runCatching { mp.release() }
                    return false
                }
                mp.start()
                mediaPlayer = mp
                playing = true
                lastPlayStartMs = System.currentTimeMillis()
            }
            true
        }.getOrDefault(false)
        if (mpOk) return true

        // 兜底：部分系统铃声受 URI 访问策略限制时，通过原生 Ringtone 播放
        return runCatching {
            val rt = RingtoneManager.getRingtone(context, uri) ?: return false
            rt.audioAttributes = attrs
            synchronized(lock) {
                if (playGeneration.get() != gen) return false
                rt.play()
                ringtone = rt
                playing = true
                lastPlayStartMs = System.currentTimeMillis()
            }
            true
        }.getOrDefault(false)
    }

    private fun playDefaultNotification(
        context: Context,
        attrs: AudioAttributes,
        gen: Long,
        onCompleted: (() -> Unit)?,
    ): Boolean {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return false
        return playUri(context, uri, attrs, gen, onCompleted)
    }

    /** 将系统文件选择器选出的本地音频安全拷贝到 App 私有目录，避免后续外部权限失效。 */
    fun importLocalAudio(context: Context, sourceUri: Uri): Result<Pair<String, String>> = runCatching {
        val rawName = queryDisplayName(context, sourceUri).ifBlank { "自定义音频.mp3" }
        val ext = rawName.substringAfterLast('.', "mp3")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(6)
            .ifBlank { "mp3" }
        val dir = ensureSoundsDir(context)
        dir.listFiles()?.forEach { old ->
            if (old.name.startsWith(CUSTOM_AUDIO_PREFIX)) old.delete()
        }
        val destFile = File(dir, "$CUSTOM_AUDIO_PREFIX.$ext")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                val buf = ByteArray(16 * 1024)
                var copied = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    copied += read
                    if (copied > MAX_IMPORT_BYTES) {
                        throw IllegalArgumentException("音频文件超过 12MB，请选择较短的提示音频")
                    }
                    output.write(buf, 0, read)
                }
                output.flush()
            }
        } ?: throw IllegalStateException("无法读取所选音频文件")
        if (destFile.length() <= 0L) {
            destFile.delete()
            throw IllegalStateException("所选音频文件为空")
        }
        val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "自定义音频" }.take(28)
        destFile.absolutePath to cleanTitle
    }

    fun getVoiceRecordFile(context: Context): File = File(ensureSoundsDir(context), VOICE_FILE_NAME)

    fun resolveRingtoneTitle(context: Context, uri: Uri): String = runCatching {
        RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.trim().orEmpty()
    }.getOrDefault("").ifBlank { "系统铃声" }

    private fun queryDisplayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0).orEmpty() else ""
        }.orEmpty()
    }.getOrDefault("")

    private fun ensureSoundsDir(context: Context): File =
        File(context.applicationContext.filesDir, SOUNDS_DIR).apply { mkdirs() }
}

/**
 * 极简安全语音录制器（AAC / M4A 清晰人声，最长 15 秒）：
 * 供「自定义提醒声音」抽屉内一键录制专属喝水提示语音。
 */
class VoiceReminderRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startMillis: Long = 0L

    fun startRecording(): Result<File> = runCatching {
        ReminderSoundPlayer.stop()
        releaseQuietly()

        val target = ReminderSoundPlayer.getVoiceRecordFile(context)
        val tmp = File(target.parentFile, "voice_recording_tmp.m4a")
        if (tmp.exists()) tmp.delete()

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context.applicationContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(44100)
        mr.setAudioEncodingBitRate(96000)
        // 留出 1.5s 安全缓冲，避免与 UI 15 秒倒计时自动提交同时到达引发 MediaRecorder 底层提前停录赛跑
        mr.setMaxDuration(16_500)
        mr.setOutputFile(tmp.absolutePath)
        mr.prepare()
        mr.start()

        recorder = mr
        outputFile = tmp
        startMillis = System.currentTimeMillis()
        tmp
    }

    /** 结束录音并将临时文件原子落盘为正式语音文件，返回 `(绝对路径, 时长秒数)`。 */
    fun stopAndCommit(): Result<Pair<String, Int>> = runCatching {
        val elapsedSec = (((System.currentTimeMillis() - startMillis) + 500L) / 1000L).toInt().coerceIn(1, 15)
        val mr = recorder ?: throw IllegalStateException("录音尚未开始")
        val tmp = outputFile ?: throw IllegalStateException("未找到录音文件")
        try {
            mr.stop()
        } finally {
            releaseQuietly()
        }
        if (!tmp.isFile || tmp.length() < 512L) {
            tmp.delete()
            throw IllegalStateException("录音时间太短，请按住多说 1~2 秒再试")
        }
        val dest = ReminderSoundPlayer.getVoiceRecordFile(context)
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        dest.absolutePath to elapsedSec
    }

    fun cancel() {
        val tmp = outputFile
        releaseQuietly()
        runCatching { tmp?.delete() }
    }

    private fun releaseQuietly() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
    }
}
