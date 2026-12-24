package com.xp.drink_anytime.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.reminder.ReminderSoundPlayer
import com.xp.drink_anytime.reminder.VoiceReminderRecorder
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 柔彩绘本风「自定义提醒声音」工坊抽屉：
 * 支持 4 种声音来源 + 一键试听：
 * 1. 默认清脆提示音
 * 2. 系统自带铃声库（原生 RingtonePicker）
 * 3. 导入手机本地音频（MP3/M4A/WAV/OGG 安全持久化）
 * 4. 现场录制最长 15 秒专属喝水语音（AAC 高清人声）
 */
@Composable
fun ReminderSoundSheet(
    currentType: ReminderSoundType,
    currentUri: String,
    currentName: String,
    onSelectSound: (type: ReminderSoundType, uriOrPath: String, displayName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val recorder = remember(context) { VoiceReminderRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val existingVoiceFile = remember(context, currentUri, isRecording) {
        ReminderSoundPlayer.getVoiceRecordFile(context).takeIf { it.isFile && it.length() > 512L }
    }

    DisposableEffect(Unit) {
        onDispose {
            ReminderSoundPlayer.stop()
            recorder.cancel()
        }
    }

    fun previewSound(type: ReminderSoundType, uriOrPath: String) {
        isPreviewPlaying = true
        scope.launch(Dispatchers.IO) {
            ReminderSoundPlayer.playSource(context, type, uriOrPath) {
                isPreviewPlaying = false
            }
        }
    }

    fun finishVoiceRecording() {
        if (!isRecording) return
        isRecording = false
        val result = recorder.stopAndCommit()
        result.onSuccess { (path, secs) ->
            val label = "我的专属语音 (${secs}s)"
            onSelectSound(ReminderSoundType.VOICE_RECORD, path, label)
            statusNotice = "录制成功并已设为提醒声音！正在为你试听…"
            previewSound(ReminderSoundType.VOICE_RECORD, path)
        }.onFailure { err ->
            statusNotice = err.message ?: "录音保存失败，请重试"
        }
    }

    // 录音实时读秒 + 15 秒自动封顶保存
    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        recordSeconds = 0
        while (isRecording && recordSeconds < 15) {
            delay(1_000L)
            recordSeconds += 1
        }
        if (isRecording) {
            finishVoiceRecording()
        }
    }

    fun beginVoiceRecording() {
        ReminderSoundPlayer.stop()
        isPreviewPlaying = false
        recorder.startRecording().onSuccess {
            isRecording = true
            statusNotice = "正在录制专属喝水提示音… 说完点「完成录制」即可保存"
        }.onFailure { err ->
            statusNotice = "无法启动麦克风：${err.message ?: "请检查录音权限"}"
        }
    }

    // 1. 系统自带铃声选择器
    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = res.data ?: return@rememberLauncherForActivityResult
        val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (pickedUri != null) {
            val title = ReminderSoundPlayer.resolveRingtoneTitle(context, pickedUri)
            onSelectSound(ReminderSoundType.SYSTEM_RINGTONE, pickedUri.toString(), "系统 · $title")
            statusNotice = "已选用系统铃声「$title」"
            previewSound(ReminderSoundType.SYSTEM_RINGTONE, pickedUri.toString())
        } else {
            onSelectSound(ReminderSoundType.DEFAULT, "", ReminderSoundType.DEFAULT.label)
            statusNotice = "已恢复默认清脆提示音"
        }
    }

    // 2. 本地音频文件导入选择器
    val audioDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        statusNotice = "正在导入本地音频…"
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                ReminderSoundPlayer.importLocalAudio(context, pickedUri)
            }
            imported.onSuccess { (path, title) ->
                val label = "音频 · $title"
                onSelectSound(ReminderSoundType.LOCAL_AUDIO, path, label)
                statusNotice = "已导入「$title」并设为提醒声音！"
                previewSound(ReminderSoundType.LOCAL_AUDIO, path)
            }.onFailure { err ->
                statusNotice = err.message ?: "音频导入失败，请换一个 MP3/M4A/WAV 文件"
            }
        }
    }

    // 3. 动态录音权限请求（按需触发，点录音才弹）
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            beginVoiceRecording()
        } else {
            statusNotice = "未开启麦克风权限，无法录制专属语音"
        }
    }

    SmoothBottomSheet(
        onDismiss = {
            ReminderSoundPlayer.stop()
            if (isRecording) recorder.cancel()
            onDismiss()
        },
        maxHeightFraction = 0.86f,
        headerContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义提醒提示音",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "当前生效：$currentName",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.blue,
                        maxLines = 1,
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isPreviewPlaying) colors.dangerSoft else colors.blueSoft)
                        .border(
                            1.dp,
                            if (isPreviewPlaying) colors.danger.copy(alpha = 0.35f) else colors.blueBorder,
                            CircleShape,
                        )
                        .bounceClickable(pressedScale = 0.94f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isPreviewPlaying) {
                                ReminderSoundPlayer.stop()
                                isPreviewPlaying = false
                            } else {
                                previewSound(currentType, currentUri)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (isPreviewPlaying) "停止试听" else "试听当前",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPreviewPlaying) colors.danger else Color(0xFF2357B2),
                    )
                }
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            if (!statusNotice.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFFF1F7FF))
                        .border(1.dp, colors.blueBorder, RoundedCornerShape(13.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = statusNotice.orEmpty(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2357B2),
                    )
                }
            }

            // 1. 默认清脆提示音
            SoundOptionCard(
                title = "默认清脆提示音",
                subtitle = "系统自带轻盈通知音，清脆不刺耳",
                badge = "推荐",
                selected = currentType == ReminderSoundType.DEFAULT,
                bgStart = colors.blueCardStart,
                bgEnd = colors.blueCardEnd,
                borderColor = colors.blueBorder,
                accentColor = colors.blue,
                actionLabel = if (currentType == ReminderSoundType.DEFAULT) "试听" else "选用",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSound(ReminderSoundType.DEFAULT, "", ReminderSoundType.DEFAULT.label)
                    statusNotice = "已切换为默认清脆提示音"
                    previewSound(ReminderSoundType.DEFAULT, "")
                },
            )

            // 2. 选择系统自带铃声库
            SoundOptionCard(
                title = "系统自带铃声",
                subtitle = if (currentType == ReminderSoundType.SYSTEM_RINGTONE) {
                    "当前：$currentName · 轻点更换其他铃声"
                } else {
                    "打开手机自带铃声库，任选通知音或闹钟铃声"
                },
                badge = "系统库",
                selected = currentType == ReminderSoundType.SYSTEM_RINGTONE,
                bgStart = colors.mintCardStart,
                bgEnd = colors.mintCardEnd,
                borderColor = colors.mintBorder,
                accentColor = colors.mint,
                actionLabel = "去挑选",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ReminderSoundPlayer.stop()
                    isPreviewPlaying = false
                    val existingUri = if (currentType == ReminderSoundType.SYSTEM_RINGTONE && currentUri.isNotBlank()) {
                        runCatching { Uri.parse(currentUri) }.getOrNull()
                    } else {
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    }
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择咕噜獭提醒铃声")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        if (existingUri != null) {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                        }
                    }
                    runCatching { ringtoneLauncher.launch(intent) }.onFailure {
                        statusNotice = "当前系统未提供铃声选择器，可尝试「导入本地音频」或「录制语音」"
                    }
                },
            )

            // 3. 导入手机本地音频文件
            SoundOptionCard(
                title = "导入本地音频文件",
                subtitle = if (currentType == ReminderSoundType.LOCAL_AUDIO) {
                    "当前：$currentName · 轻点更换音频"
                } else {
                    "支持 MP3 / M4A / WAV / OGG（自动持久保存，最长播放 15 秒）"
                },
                badge = "本地音频",
                selected = currentType == ReminderSoundType.LOCAL_AUDIO,
                bgStart = colors.lavenderCardStart,
                bgEnd = colors.lavenderCardEnd,
                borderColor = colors.lavenderBorder,
                accentColor = colors.lavender,
                actionLabel = "选文件",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ReminderSoundPlayer.stop()
                    isPreviewPlaying = false
                    runCatching {
                        audioDocLauncher.launch(arrayOf("audio/*"))
                    }.onFailure {
                        statusNotice = "无法打开系统文件选择器"
                    }
                },
            )

            // 4. 现场录制专属提醒语音（暖杏蜜桃绘本录音卡）
            val voiceSelected = currentType == ReminderSoundType.VOICE_RECORD
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(colors.peachCardStart, colors.peachCardEnd)))
                    .border(
                        width = if (voiceSelected || isRecording) 1.5.dp else 1.dp,
                        color = if (isRecording) Color(0xFFF43F5E) else if (voiceSelected) colors.peach else colors.peachBorder,
                        shape = RoundedCornerShape(20.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "现场录制专属语音",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.ink,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = if (isRecording) {
                                        String.format(Locale.US, "录音中 00:%02d / 00:15", recordSeconds)
                                    } else if (voiceSelected) {
                                        "使用中"
                                    } else {
                                        "最长 15s"
                                    },
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isRecording) Color(0xFFE11D48) else Color(0xFFC25E17),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (isRecording) {
                                "请对着手机麦克风说一句喝水提醒，例如「该喝一杯温水啦~」"
                            } else if (existingVoiceFile != null) {
                                "已有一段专属录音，可直接选用试听或重新录制"
                            } else {
                                "录一句自己或家人的温柔提醒，到点亮屏自动播放"
                            },
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = Color(0xFF8C4A19),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) Color(0xFFE11D48) else colors.peach)
                            .bounceClickable(pressedScale = 0.95f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (isRecording) {
                                    finishVoiceRecording()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        beginVoiceRecording()
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                    ) {
                        Text(
                            text = if (isRecording) "完成录制并保存" else if (existingVoiceFile != null) "重新录制语音" else "开始录制语音",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }

                    if (!isRecording && existingVoiceFile != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f))
                                .border(1.dp, colors.peachBorder, CircleShape)
                                .bounceClickable(pressedScale = 0.95f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val path = existingVoiceFile.absolutePath
                                    val label = if (voiceSelected && currentName.isNotBlank()) currentName else "我的专属语音"
                                    onSelectSound(ReminderSoundType.VOICE_RECORD, path, label)
                                    statusNotice = "已选用专属录音，正在试听…"
                                    previewSound(ReminderSoundType.VOICE_RECORD, path)
                                }
                                .padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = if (voiceSelected) "试听录音" else "选用录音",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFC25E17),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SoundOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    bgStart: Color,
    bgEnd: Color,
    borderColor: Color,
    accentColor: Color,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else borderColor,
                shape = RoundedCornerShape(18.dp),
            )
            .bounceClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = if (selected) "使用中" else badge,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                    )
                }
            }
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = colors.inkSecondary,
                maxLines = 2,
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (selected) accentColor else Color.White.copy(alpha = 0.92f))
                .border(1.dp, if (selected) Color.Transparent else borderColor, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = actionLabel,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color.White else accentColor,
            )
        }
    }
}
