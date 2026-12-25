package com.xp.drink_anytime.reminder

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.ui.components.MinimalPulseBars
import com.xp.drink_anytime.ui.components.SlideToHydrateTrack
import com.xp.drink_anytime.ui.components.TactileRulerSheet
import com.xp.drink_anytime.ui.components.bounceClickable
import com.xp.drink_anytime.ui.components.bounceCombinedClickable
import com.xp.drink_anytime.ui.components.mascotThumbnailDrawable
import com.xp.drink_anytime.ui.theme.ClearWaterTheme
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * 04 · 柔彩极简全屏锁屏提醒页（四色极淡云雾光晕 + 呼吸声波条 + 三档杯量 + 阻尼滑动记杯）
 */
@AndroidEntryPoint
class ReminderActivity : ComponentActivity() {

    @Inject lateinit var hydrationRepository: HydrationRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var notificationHelper: ReminderNotificationHelper

    private var vibrator: Vibrator? = null
    private var actionHandled: Boolean = false
    private val reminderSession = MutableStateFlow(ReminderPromptSession(initialMl = 250, triggerMillis = 0L))

    override fun onCreate(savedInstanceState: Bundle?) {
        enableLockScreenDisplay()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // 关键修复：绝对不要在 onCreate 立刻撤回通知，否则蓝牙手环/手表根本来不及同步震动！
        // 仅在用户点击「滑动喝水 / 10 分钟后 / 跳过」后撤回。
        handleReminderIntent(intent)

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
            val session by reminderSession.collectAsStateWithLifecycle()

            ClearWaterTheme {
                CalmDashboardReminderContent(
                    session = session,
                    mascot = settings.mascot,
                    quickCupVolumes = settings.quickCupVolumes,
                    onUpdateQuickCupSlot = { slotIndex, newMl ->
                        lifecycleScope.launch {
                            settingsRepository.updateQuickCupVolume(slotIndex, newMl)
                            settingsRepository.updateSelectedVolume(newMl)
                            reminderScheduler.syncSchedule()
                            HydrationWidgetUpdater.refreshAllAsync(this@ReminderActivity)
                        }
                    },
                    onSavePreferredReminderMl = { newMl ->
                        lifecycleScope.launch {
                            settingsRepository.updateSelectedVolume(newMl)
                            reminderScheduler.syncSchedule()
                        }
                    },
                    onConfirmDrink = { ml ->
                        if (actionHandled) return@CalmDashboardReminderContent
                        actionHandled = true
                        stopAlert()
                        notificationHelper.dismissReminderNotification()
                        lifecycleScope.launch {
                            settingsRepository.updateSelectedVolume(ml)
                            hydrationRepository.addRecord(ml, DrinkType.WATER)
                            reminderScheduler.syncSchedule()
                            HydrationWidgetUpdater.refreshAllAsync(this@ReminderActivity)
                            finish()
                        }
                    },
                    onSnooze = { ml ->
                        if (actionHandled) return@CalmDashboardReminderContent
                        actionHandled = true
                        stopAlert()
                        notificationHelper.dismissReminderNotification()
                        lifecycleScope.launch {
                            reminderScheduler.scheduleSnooze(delayMinutes = 10, suggestedMl = ml)
                            HydrationWidgetUpdater.refreshAllAsync(this@ReminderActivity)
                            finish()
                        }
                    },
                    onSkip = {
                        if (actionHandled) return@CalmDashboardReminderContent
                        actionHandled = true
                        stopAlert()
                        notificationHelper.dismissReminderNotification()
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleReminderIntent(intent)
    }

    private fun handleReminderIntent(incoming: Intent?) {
        actionHandled = false
        val rawSuggested = incoming?.getIntExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, -1) ?: -1
        val initialMl = if (rawSuggested > 0) rawSuggested.coerceIn(10, 1000) else 250
        val fromNotification = incoming?.getBooleanExtra(ReminderReceiver.EXTRA_FROM_NOTIFICATION, false) == true
        val triggerNow = System.currentTimeMillis()
        reminderSession.value = ReminderPromptSession(
            initialMl = initialMl,
            triggerMillis = triggerNow,
        )

        // 锁屏/亮屏拉起与手动预览统一使用 ReminderSoundPlayer：
        // 若由 ReminderReceiver 刚刚触发且正在响铃则直接复用绝不双响，若未在播则立即补播（100% 有声！）
        lifecycleScope.launch {
            val settings = settingsRepository.getSnapshot()
            if (rawSuggested <= 0) {
                val prefMl = settings.selectedVolumeMl.coerceIn(10, 1000)
                if (reminderSession.value.triggerMillis == triggerNow && reminderSession.value.initialMl != prefMl) {
                    reminderSession.value = ReminderPromptSession(initialMl = prefMl, triggerMillis = triggerNow)
                }
            }
            if (settings.soundEnabled && (!fromNotification || !ReminderSoundPlayer.isPlaying())) {
                ReminderSoundPlayer.play(applicationContext, settings)
            }
            if (!fromNotification && settings.vibrationEnabled) {
                vibrateOnce()
            }
        }
    }

    override fun onDestroy() {
        stopAlert()
        super.onDestroy()
    }

    private fun enableLockScreenDisplay() {
        // 关键修复：不调用 requestDismissKeyguard()，避免锁屏响铃时强行弹出系统密码键盘挡住滑屏喝水页！
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
    }

    private fun vibrateOnce() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.takeIf { it.hasVibrator() }?.let { v ->
            val pattern = longArrayOf(0, 240, 220, 240)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, -1)
            }
        }
    }

    private fun stopAlert() {
        ReminderSoundPlayer.stop()
        runCatching { vibrator?.cancel() }
        vibrator = null
    }
}

private data class ReminderPromptSession(
    val initialMl: Int,
    val triggerMillis: Long,
)

@Composable
private fun CalmDashboardReminderContent(
    session: ReminderPromptSession,
    mascot: MascotConfig,
    quickCupVolumes: List<Int>,
    onUpdateQuickCupSlot: (slotIndex: Int, newMl: Int) -> Unit,
    onSavePreferredReminderMl: (Int) -> Unit,
    onConfirmDrink: (Int) -> Unit,
    onSnooze: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    var selectedMl by remember(session.triggerMillis, session.initialMl) {
        mutableIntStateOf(session.initialMl.coerceIn(10, 1000))
    }
    var showCustomMlSheet by remember { mutableStateOf(false) }
    var editingPresetSlot by remember { mutableStateOf<Int?>(null) }

    val presetOptions = remember(quickCupVolumes) {
        if (quickCupVolumes.size >= 3) quickCupVolumes.take(3) else listOf(150, 250, 400)
    }
    val isCustomSelected = selectedMl !in presetOptions
    val nowTime = remember(session.triggerMillis) {
        SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(session.triggerMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor(0xFFF7F8FC))
    ) {
        // 四色极淡云雾光晕氛围底
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.width * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.blue.copy(alpha = 0.16f), ComposeColor.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.18f),
                    radius = r,
                ),
                radius = r,
                center = Offset(size.width * 0.22f, size.height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.peach.copy(alpha = 0.14f), ComposeColor.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.28f),
                    radius = r,
                ),
                radius = r,
                center = Offset(size.width * 0.84f, size.height * 0.28f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.mint.copy(alpha = 0.13f), ComposeColor.Transparent),
                    center = Offset(size.width * 0.26f, size.height * 0.78f),
                    radius = r,
                ),
                radius = r,
                center = Offset(size.width * 0.26f, size.height * 0.78f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.lavender.copy(alpha = 0.14f), ComposeColor.Transparent),
                    center = Offset(size.width * 0.80f, size.height * 0.82f),
                    radius = r,
                ),
                radius = r,
                center = Offset(size.width * 0.80f, size.height * 0.82f),
            )
        }

        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // 极矮屏（16:9 老机型、折叠屏小外屏、横屏或自由小窗）自动启用紧凑留白 + 丝滑滚动，
            // 确保底部快捷杯量与滑动打卡轨永远清晰完整、绝不挤出边界；普通高屏保持原汁原味疏朗布局
            val isCompactHeight = maxHeight < 640.dp
            val verticalPad = if (isCompactHeight) 14.dp else 28.dp
            val topHeaderPad = if (isCompactHeight) 6.dp else 24.dp
            val clockSize = if (isCompactHeight) 44.sp else 56.sp
            val mascotSize = if (isCompactHeight) 84.dp else 116.dp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = verticalPad),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = topHeaderPad),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ComposeColor.White.copy(alpha = 0.88f))
                            .border(1.dp, colors.hairline, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.blue)
                        )
                        Text(
                            text = "咕噜獭 · 智能补水节律",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 18.dp))

                    Text(
                        text = nowTime,
                        fontSize = clockSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        letterSpacing = (-2).sp,
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                    Text(
                        text = "起身喝一杯温水吧",
                        fontSize = if (isCompactHeight) 18.sp else 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "小口慢饮更易吸收 · 建议补充 $selectedMl ml",
                        fontSize = 13.sp,
                        color = colors.inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                // 专属手绘绘本萌宠 + 四色柔和呼吸音浪条
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = if (isCompactHeight) 10.dp else 0.dp),
                ) {
                    Image(
                        painter = painterResource(mascotThumbnailDrawable(mascot.species)),
                        contentDescription = mascot.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(mascotSize),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${mascot.displayName}等你喝水啦~",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkSecondary,
                    )
                    if (!isCompactHeight) {
                        Spacer(modifier = Modifier.height(10.dp))
                        MinimalPulseBars()
                    }
                }

                // 底部极净交互卡片
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(18.dp, RoundedCornerShape(26.dp), spotColor = ComposeColor(0x16141B29))
                        .clip(RoundedCornerShape(26.dp))
                        .background(ComposeColor.White.copy(alpha = 0.94f))
                        .border(1.dp, ComposeColor.White, RoundedCornerShape(26.dp))
                        .padding(if (isCompactHeight) 14.dp else 18.dp),
                ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "快捷选择本次饮水量",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkSecondary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "轻点选择 · 点「自定义」或长按前三档自由改小口容量",
                        fontSize = 10.5.sp,
                        color = colors.inkTertiary,
                        textAlign = TextAlign.Center,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    presetOptions.forEachIndexed { idx, vol ->
                        val active = selectedMl == vol
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) colors.blueSoft else ComposeColor(0xFFF8F9FC))
                                .border(
                                    width = if (active) 1.5.dp else 0.8.dp,
                                    color = if (active) colors.blue.copy(alpha = 0.42f) else colors.hairline,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .bounceCombinedClickable(
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        editingPresetSlot = idx
                                    },
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedMl = vol
                                    },
                                )
                                .padding(vertical = 10.dp, horizontal = 2.dp),
                        ) {
                            Text(
                                text = "${vol}ml",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) colors.blue else colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // 第 4 枚：自定义小口 / 任意容量按钮（锁屏免解锁也可单手调！）
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1.08f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCustomSelected) colors.blueSoft else colors.peachSoft.copy(alpha = 0.55f))
                            .border(
                                width = if (isCustomSelected) 1.5.dp else 1.dp,
                                color = if (isCustomSelected) colors.blue.copy(alpha = 0.46f) else colors.peachBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .bounceClickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showCustomMlSheet = true
                            }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                    ) {
                        Text(
                            text = if (isCustomSelected) "${selectedMl}ml ✎" else "自定义",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isCustomSelected) colors.blue else ComposeColor(0xFFC25E00),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                SlideToHydrateTrack(
                    label = "向右滑动 · 记入 $selectedMl ml",
                    resetKey = session.triggerMillis,
                    onCompleted = { onConfirmDrink(selectedMl) },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "10 分钟后再提醒",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkSecondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSnooze(selectedMl) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        text = "跳过本次",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkTertiary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSkip() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        }

        // 自定义本次饮水量抽屉（内置女生小口快选胶囊 + ±10ml 单手按钮 + 刻度尺 + 可选数字输入）
        if (showCustomMlSheet) {
            TactileRulerSheet(
                title = "自定义本次饮水量",
                subtitle = "小口慢饮更舒服（支持 10–1000 ml，锁屏可直接点胶囊或 ± 微调）",
                initialValue = selectedMl,
                minValue = 10,
                maxValue = 1000,
                stepValue = 10,
                majorInterval = 100,
                quickPresets = listOf(30, 50, 80, 100, 120, 150),
                showStepButtons = true,
                confirmLabel = { "设为 $it ml 并记住习惯" },
                secondaryLabel = { "仅本次 $it ml" },
                onSecondaryConfirm = { vol ->
                    selectedMl = vol
                    showCustomMlSheet = false
                },
                onDismiss = { showCustomMlSheet = false },
                onConfirm = { vol ->
                    selectedMl = vol
                    onSavePreferredReminderMl(vol)
                    showCustomMlSheet = false
                },
            )
        }

        // 长按前 3 档快捷按钮时，直接修改并永久保存该档杯量（同步首页与桌面卡片）
        editingPresetSlot?.let { slotIdx ->
            val slotNames = listOf("第 1 档（小口）", "第 2 档（常用）", "第 3 档（大杯）")
            val slotName = slotNames.getOrElse(slotIdx) { "常用档" }
            val currentSlotVol = presetOptions.getOrElse(slotIdx) { selectedMl }
            TactileRulerSheet(
                title = "修改「$slotName」容量",
                subtitle = "保存后首页、亮屏提醒页与桌面小卡片同步更新",
                initialValue = currentSlotVol,
                minValue = 10,
                maxValue = 1000,
                stepValue = 10,
                majorInterval = 100,
                quickPresets = listOf(30, 50, 80, 100, 150, 250),
                showStepButtons = true,
                confirmLabel = { "保存为 $it ml 并选中" },
                onDismiss = { editingPresetSlot = null },
                onConfirm = { vol ->
                    selectedMl = vol
                    onUpdateQuickCupSlot(slotIdx, vol)
                    editingPresetSlot = null
                },
            )
        }
    }
}
