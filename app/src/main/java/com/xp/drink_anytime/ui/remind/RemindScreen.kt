package com.xp.drink_anytime.ui.remind

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSlotStatus
import com.xp.drink_anytime.reminder.ReminderHealthInspector
import com.xp.drink_anytime.reminder.ReminderHealthStatus
import com.xp.drink_anytime.ui.components.IosSwitch
import com.xp.drink_anytime.ui.components.PeekingPetSticker
import com.xp.drink_anytime.ui.components.ReminderSoundSheet
import com.xp.drink_anytime.ui.components.SmoothBottomSheet
import com.xp.drink_anytime.ui.components.TactileRulerSheet
import com.xp.drink_anytime.ui.components.bounceClickable
import com.xp.drink_anytime.ui.home.DashboardCard
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterSegmentedPill
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.ui.theme.LocalPageActive
import kotlinx.coroutines.delay
import java.util.Locale

private val SprintFlame = Color(0xFFEA580C)
private val SprintCoral = Color(0xFFF43F5E)
private val SprintGoldText = Color(0xFF9A3412)
private val SprintBorder = Color(0xFFFDBA74)

/**
 * 02 · 提醒控制面板：
 * - 日常模式：冰蓝柔彩 + 胖小鸟提醒员；真实依据今日饮水记录区分「已喝 / 未喝」
 * - 冲刺模式：丝滑升级换肤为「燃橙珊瑚鎏金能量态」+ 萌宠变身「绑必胜头带发誓努力水獭」+ 能量气泡
 * - 全参数自由自定义：提醒时段、提醒间隔、午休免打扰时段、冲刺水量与时长全部可调可直输
 */
@Composable
fun RemindScreen(
    onOpenReminderPreview: (Int) -> Unit,
    onSprintModeChanged: (Boolean) -> Unit = {},
    viewModel: RemindViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val testBanner by viewModel.testStatusBanner.collectAsStateWithLifecycle()
    val modeBanner by viewModel.modeNoticeBanner.collectAsStateWithLifecycle()
    val colors = ClearWaterThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val pageActive = LocalPageActive.current
    val isSprint = state.mode == ReminderMode.SPRINT

    var healthStatus by remember { mutableStateOf(ReminderHealthInspector.inspect(context)) }
    var resumeCheckTick by remember { mutableIntStateOf(0) }
    var showWearableGuide by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                healthStatus = ReminderHealthInspector.inspect(context)
                resumeCheckTick++
                viewModel.refreshOnForeground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 关键修复：小米/OPPO 手机管家写入「电池无限制」白名单存在 300~800ms 异步跨进程延迟，
    // 返回 App 后于 +350ms / +950ms 自动静默复检两次，彻底解决首次返回未变绿的问题！
    LaunchedEffect(resumeCheckTick, pageActive) {
        if (!pageActive) return@LaunchedEffect
        healthStatus = ReminderHealthInspector.inspect(context)
        if (!healthStatus.allGreen) {
            delay(350L)
            healthStatus = ReminderHealthInspector.inspect(context)
        }
        if (!healthStatus.allGreen) {
            delay(600L)
            healthStatus = ReminderHealthInspector.inspect(context)
        }
    }

    LaunchedEffect(testBanner) {
        if (!testBanner.isNullOrBlank()) {
            delay(4_500L)
            viewModel.clearTestStatusBanner()
        }
    }

    LaunchedEffect(modeBanner) {
        if (!modeBanner.isNullOrBlank()) {
            delay(5_500L)
            viewModel.clearModeNoticeBanner()
        }
    }

    LaunchedEffect(isSprint) {
        onSprintModeChanged(isSprint)
    }

    var showWakeWindowSheet by remember { mutableStateOf(false) }
    var showIntervalSheet by remember { mutableStateOf(false) }
    var showNoonSheet by remember { mutableStateOf(false) }
    var showSprintSheet by remember { mutableStateOf(false) }
    var showSoundSheet by remember { mutableStateOf(false) }
    var showReminderVolumeSheet by remember { mutableStateOf(false) }
    val anySheetOpen = showWakeWindowSheet || showIntervalSheet || showNoonSheet ||
        showSprintSheet || showSoundSheet || showReminderVolumeSheet

    // 日常 ↔ 冲刺丝滑变身色彩动画
    val heroStart by animateColorAsState(
        targetValue = if (isSprint) Color(0xFFFFDEC8) else Color(0xFFE2EEFF),
        animationSpec = tween(420),
        label = "heroStart",
    )
    val heroMid by animateColorAsState(
        targetValue = if (isSprint) Color(0xFFFFD8DF) else Color(0xFFECE6FF),
        animationSpec = tween(420),
        label = "heroMid",
    )
    val heroEnd by animateColorAsState(
        targetValue = if (isSprint) Color(0xFFFFF0C4) else Color(0xFFFFEAD6),
        animationSpec = tween(420),
        label = "heroEnd",
    )
    val heroBorder by animateColorAsState(
        targetValue = if (isSprint) SprintBorder else colors.blueBorder,
        animationSpec = tween(420),
        label = "heroBorder",
    )
    val primaryAccent by animateColorAsState(
        targetValue = if (isSprint) SprintFlame else colors.blue,
        animationSpec = tween(420),
        label = "remindPrimary",
    )

    // 冲刺模式下发誓萌宠的元气蓄力微律动（休眠 Tab 或抽屉打开时自动暂停，0 后台功耗）
    val sprintBobState = if (isSprint && pageActive && !anySheetOpen) {
        val sprintPulse = rememberInfiniteTransition(label = "sprintPulse")
        sprintPulse.animateFloat(
            initialValue = 0f,
            targetValue = -4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 680),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sprintBob",
        )
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 86.dp),
        ) {
            // 1. 顶栏 + 日常 / 冲刺升级分段胶囊
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            ) {
                Column {
                    Text(
                        text = if (isSprint) "高能冲刺引擎 · 火力全开" else "智能节律引擎",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSprint) SprintFlame else colors.inkSecondary,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = if (isSprint) "冲刺喝水模式" else "喝水提醒",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSprint) Color(0xFF7C2D12) else colors.ink,
                        letterSpacing = (-0.4).sp,
                    )
                }

                ClearWaterSegmentedPill(
                    options = listOf("日常", "冲刺"),
                    selectedIndex = if (isSprint) 1 else 0,
                    onSelect = { idx ->
                        if (idx == 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectMode(ReminderMode.BIO)
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.selectMode(ReminderMode.SPRINT)
                        }
                    },
                    trackColor = if (isSprint) Color(0xFFFDE2D2) else Color(0xFFE3E8F2),
                    indicatorColors = listOf(colors.surface, SprintFlame),
                    activeTextColors = listOf(colors.blue, Color.White),
                    segmentMinWidth = 52.dp,
                )
            }

            // 2. 主控卡（日常冰蓝紫杏 ↔ 冲刺燃橙鎏金升级变身 + 萌宠情绪变身）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isSprint) 20.dp else 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    0.0f to heroStart,
                                    0.55f to heroMid,
                                    1.0f to heroEnd,
                                )
                            )
                        )
                        .border(if (isSprint) 1.5.dp else 1.dp, heroBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSprint && state.reminderEnabled) SprintFlame.copy(alpha = 0.14f)
                                    else Color.White.copy(alpha = 0.90f)
                                )
                                .border(
                                    width = if (isSprint) 1.dp else 0.dp,
                                    color = if (isSprint) SprintBorder else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (state.reminderEnabled) primaryAccent else colors.inkTertiary)
                            )
                            Text(
                                text = when {
                                    !state.reminderEnabled -> "已静音"
                                    isSprint && state.sprintDeferredToNextWindow -> "冲刺已顺延 · 等待进入提醒时段"
                                    isSprint -> "冲刺升级中 · 立誓喝够 ${state.sprintGoalMl}ml"
                                    else -> "运行中 · 喝完自动顺延"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    !state.reminderEnabled -> colors.inkSecondary
                                    isSprint -> SprintFlame
                                    else -> Color(0xFF2563EB)
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(9.dp))

                        Text(
                            text = state.nextTimeLabel,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSprint) Color(0xFF7C2D12) else colors.ink,
                            letterSpacing = (-0.8).sp,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = state.nextCountdownText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSprint) SprintGoldText else colors.inkSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    IosSwitch(
                        checked = state.reminderEnabled,
                        onCheckedChange = { viewModel.toggleMaster(it) },
                        activeColor = primaryAccent,
                    )
                }

                // 右上角萌宠随日常/冲刺情绪变身！
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-10).dp, y = if (isSprint) (-30).dp else (-22).dp)
                        .zIndex(2f),
                ) {
                    if (isSprint) {
                        Box(
                            modifier = Modifier
                                .offset(y = (-4).dp)
                                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 3.dp))
                                .background(Color.White.copy(alpha = 0.96f))
                                .border(1.2.dp, SprintBorder, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 3.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "立誓冲刺！绝不偷懒",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = SprintFlame,
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = isSprint,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(
                                initialScale = 0.65f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            )) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 0.75f))
                        },
                        label = "remindPetMood",
                    ) { sprintActive ->
                        if (sprintActive) {
                            PeekingPetSticker(
                                drawableRes = R.drawable.sticker_sprint_otter,
                                contentDescription = "发誓努力冲刺水獭",
                                size = 56.dp,
                                modifier = Modifier.graphicsLayer {
                                    translationY = sprintBobState?.value ?: 0f
                                },
                            )
                        } else {
                            PeekingPetSticker(
                                drawableRes = R.drawable.sticker_chibi_bird,
                                contentDescription = "小鸟提醒员",
                                size = 44.dp,
                            )
                        }
                    }
                }
            }

            // 3. 今日提醒节点横向时间带（真实对照今日喝水记录，绝不把未喝的早上标成已喝！）
            DashboardCard(
                tintStart = if (isSprint) Color(0xFFFFFAF5) else null,
                tintEnd = if (isSprint) Color(0xFFFFF2E8) else null,
                borderColor = if (isSprint) SprintBorder.copy(alpha = 0.7f) else null,
            ) {
                val doneCount = state.timelineSlots.count { it.status == ReminderSlotStatus.DONE }
                val activeTotal = state.timelineSlots.count { it.status != ReminderSlotStatus.QUIET }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isSprint) "冲刺脉冲计划" else "今日提醒节点",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSprint) Color(0xFF7C2D12) else colors.ink,
                    )
                    Text(
                        text = if (isSprint) {
                            val activeCount = state.timelineSlots.size
                            if (activeCount < state.sprintPlan.reminderCount) {
                                "时段内 $activeCount/${state.sprintPlan.reminderCount} 波 · 每次 ${state.sprintPlan.doseMl}ml"
                            } else {
                                "共 $activeCount 波 · 每次 ${state.sprintPlan.doseMl}ml"
                            }
                        } else {
                            "真实已喝 $doneCount / $activeTotal"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSprint) SprintFlame else colors.mint,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    state.timelineSlots.forEach { slot ->
                        val isDone = slot.status == ReminderSlotStatus.DONE
                        val isMissed = slot.status == ReminderSlotStatus.MISSED
                        val isQuiet = slot.status == ReminderSlotStatus.QUIET
                        val isNext = slot.status == ReminderSlotStatus.NEXT

                        val bg = when {
                            isDone -> colors.mintSoft
                            isNext && isSprint -> Color(0xFFFFE4D6)
                            isNext -> colors.peachSoft
                            isMissed -> Color(0xFFF3F5F9)
                            isQuiet -> Color(0xFFECEFF6)
                            isSprint -> Color(0xFFFFF7F0)
                            else -> Color(0xFFF5F7FB)
                        }
                        val borderCol = when {
                            isDone -> colors.mintBorder
                            isNext && isSprint -> SprintFlame.copy(alpha = 0.55f)
                            isNext -> colors.peachBorder
                            isMissed -> Color(0xFFE2E7F0)
                            isSprint -> SprintBorder.copy(alpha = 0.5f)
                            else -> colors.hairline
                        }
                        val timeCol = when {
                            isDone -> Color(0xFF15805B)
                            isNext && isSprint -> SprintFlame
                            isNext -> Color(0xFFC25E17)
                            isMissed -> colors.inkTertiary
                            else -> colors.ink
                        }
                        val stCol = when {
                            isDone -> Color(0xFF1E8F67)
                            isNext && isSprint -> SprintCoral
                            isNext -> colors.peach
                            isMissed -> colors.inkTertiary.copy(alpha = 0.85f)
                            isSprint -> SprintGoldText
                            else -> colors.inkTertiary
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(66.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = slot.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = timeCol,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = slot.subText ?: when {
                                    isDone -> "已喝"
                                    isMissed -> "未喝"
                                    isQuiet -> "午休"
                                    isNext -> "下一波"
                                    else -> "待饮"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = stCol,
                            )
                        }
                    }
                }
            }

            // 4. 日常 2 列粉彩自定义参数卡 OR 冲刺高能燃橙控制卡（全部支持弹窗自定义！）
            if (!isSprint) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DashboardCard(
                        tintStart = colors.blueCardStart,
                        tintEnd = colors.blueCardEnd,
                        borderColor = colors.blueBorder,
                        paddingHorizontal = 14.dp,
                        paddingVertical = 13.dp,
                        modifier = Modifier
                            .weight(1f)
                            .bounceClickable(pressedScale = 0.96f) { showWakeWindowSheet = true },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("提醒时段", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2357B2))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.86f)),
                            ) {
                                Icon(AntIcons.Clock, null, tint = colors.blue, modifier = Modifier.size(13.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(9.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "%02d:%02d – %02d:%02d",
                                state.startHour,
                                state.startMinute,
                                state.endHour,
                                state.endMinute,
                            ),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF132D5E),
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("轻点自定义时间段", fontSize = 10.5.sp, color = Color(0xFF5375AD))
                    }

                    DashboardCard(
                        tintStart = colors.lavenderCardStart,
                        tintEnd = colors.lavenderCardEnd,
                        borderColor = colors.lavenderBorder,
                        paddingHorizontal = 14.dp,
                        paddingVertical = 13.dp,
                        modifier = Modifier
                            .weight(1f)
                            .bounceClickable(pressedScale = 0.96f) { showIntervalSheet = true },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("提醒间隔", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5642C7))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.86f)),
                            ) {
                                Icon(AntIcons.Bolt, null, tint = colors.lavender, modifier = Modifier.size(13.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = state.intervalMinutes.toString(),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF281D66),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "分钟",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF5642C7),
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("轻点自由输入间隔", fontSize = 10.5.sp, color = Color(0xFF7264BE))
                    }
                }
            } else {
                DashboardCard(
                    tintStart = Color(0xFFFFEFE3),
                    tintEnd = Color(0xFFFFE2D4),
                    borderColor = SprintBorder,
                    modifier = Modifier.bounceClickable(pressedScale = 0.98f) { showSprintSheet = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "专注冲刺：${state.sprintDurationHours} 小时补充 ${state.sprintGoalMl} ml",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF7C2D12),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.9f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "自定义",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SprintFlame,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "自动拆分 ${state.sprintPlan.reminderCount} 次 · 每次约 ${state.sprintPlan.doseMl} ml（每 ${state.sprintPlan.intervalMinutes} 分钟）",
                        fontSize = 11.5.sp,
                        color = SprintGoldText,
                    )

                    // 冲刺模式提醒时段保护提示（常驻可点击改时段；超点/夜间/午休时醒目提醒用户！）
                    val windowBannerText = modeBanner ?: state.sprintWindowNotice
                    val rangeSummary = String.format(
                        Locale.US,
                        "%02d:%02d – %02d:%02d",
                        state.startHour,
                        state.startMinute,
                        state.endHour,
                        state.endMinute,
                    )
                    Spacer(modifier = Modifier.height(9.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.90f))
                            .border(
                                width = 1.dp,
                                color = if (windowBannerText != null) SprintFlame.copy(alpha = 0.50f) else SprintBorder.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .bounceClickable(pressedScale = 0.98f) { showWakeWindowSheet = true }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "受提醒时段 $rangeSummary 保护",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF9A3412),
                            )
                            Text(
                                text = "改时段 ›",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SprintFlame,
                            )
                        }
                        Text(
                            text = windowBannerText ?: "冲刺同样遵守起止时间与午休免打扰，夜间绝不误响",
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = if (windowBannerText != null) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (windowBannerText != null) SprintFlame else SprintGoldText,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintStepChip("-200ml", Modifier.weight(1f)) { viewModel.adjustSprintGoal(-200) }
                        SprintStepChip("+200ml", Modifier.weight(1f)) { viewModel.adjustSprintGoal(200) }
                        SprintStepChip("-1小时", Modifier.weight(1f)) { viewModel.adjustSprintHours(-1) }
                        SprintStepChip("+1小时", Modifier.weight(1f)) { viewModel.adjustSprintHours(1) }
                    }
                }
            }

            // 5. 分组偏好开关卡（午休免打扰也支持轻点自定义起止时段！）
            DashboardCard {
                val noonRangeText = String.format(
                    Locale.US,
                    "%02d:%02d – %02d:%02d 静音顺延 · 轻点改时段",
                    state.noonQuietStartMinutes / 60,
                    state.noonQuietStartMinutes % 60,
                    state.noonQuietEndMinutes / 60,
                    state.noonQuietEndMinutes % 60,
                )
                PreferenceSwitchRow(
                    icon = AntIcons.Moon,
                    iconBg = colors.mintSoft,
                    iconTint = colors.mint,
                    switchColor = colors.mint,
                    title = "午休免打扰",
                    subtitle = noonRangeText,
                    checked = state.noonQuietEnabled,
                    onRowClick = { showNoonSheet = true },
                    onCheckedChange = { viewModel.toggleNoonQuiet(it) },
                )

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.hairline,
                    modifier = Modifier.padding(vertical = 12.dp),
                )

                PreferenceSwitchRow(
                    icon = AntIcons.Sound,
                    iconBg = colors.peachSoft,
                    iconTint = colors.peach,
                    switchColor = if (isSprint) SprintFlame else colors.peach,
                    title = "提醒声音 & 震动",
                    subtitle = "${state.soundDisplayLabel} · 轻点换铃声/录音",
                    checked = state.soundEnabled || state.vibrationEnabled,
                    onRowClick = { showSoundSheet = true },
                    onCheckedChange = { viewModel.toggleSoundAndVibration(it) },
                )

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.hairline,
                    modifier = Modifier.padding(vertical = 12.dp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showReminderVolumeSheet = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.blueSoft),
                        ) {
                            Icon(AntIcons.Water, null, tint = colors.blue, modifier = Modifier.size(15.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "单次建议饮水量",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                            )
                            Text(
                                text = "亮屏提醒、通知栏与手表默认水量 · 轻点自定义",
                                fontSize = 10.5.sp,
                                color = colors.inkTertiary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.blueSoft)
                            .border(1.dp, colors.blueBorder, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "${state.preferredReminderMl} ml ›",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.blue,
                        )
                    }
                }
            }

            // 6. 提醒权限体检 + 锁屏/智能手表一键实测控制台
            ReminderHealthAndTestCard(
                health = healthStatus,
                isSprint = isSprint,
                testBanner = testBanner,
                showWearableGuide = showWearableGuide,
                onToggleWearableGuide = { showWearableGuide = !showWearableGuide },
                onFixNotification = { ReminderHealthInspector.openNotificationSettings(context) },
                onFixExactAlarm = { ReminderHealthInspector.openExactAlarmSettings(context) },
                onFixFullScreen = { ReminderHealthInspector.openFullScreenIntentSettings(context) },
                onFixBattery = { ReminderHealthInspector.openBatteryOptimizationSettings(context) },
                onFixRomExtra = { ReminderHealthInspector.openRomPermissionSettings(context) },
                onTestNotificationNow = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.sendImmediateTestNotification()
                },
                onTestFiveSecAlarm = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.scheduleFiveSecondLockscreenTest()
                },
                onOpenReminderPreview = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenReminderPreview(state.defaultPreviewMl)
                },
            )
        }
    }

    // 自定义「提醒时段」抽屉
    if (showWakeWindowSheet) {
        TimeRangeCustomizerSheet(
            title = "自定义提醒时段",
            subtitle = "可点常用预设，或直接输入任意开始与结束时间",
            initialStartMin = state.startHour * 60 + state.startMinute,
            initialEndMin = state.endHour * 60 + state.endMinute,
            minStartMin = 0,
            maxEndMin = 23 * 60 + 55,
            minGapMinutes = 60,
            presets = listOf(
                Triple("早起族", 7 * 60, 21 * 60),
                Triple("上班族", 8 * 60 + 30, 22 * 60),
                Triple("夜猫子", 10 * 60, 23 * 60 + 30),
            ),
            accentColor = colors.blue,
            onDismiss = { showWakeWindowSheet = false },
            onConfirm = { sMin, eMin ->
                viewModel.updateWakeWindow(sMin / 60, sMin % 60, eMin / 60, eMin % 60)
                showWakeWindowSheet = false
            },
        )
    }

    // 自定义「午休免打扰时段」抽屉
    if (showNoonSheet) {
        TimeRangeCustomizerSheet(
            title = "自定义午休免打扰时段",
            subtitle = "该时段内暂停提醒，结束后自动顺延推送",
            initialStartMin = state.noonQuietStartMinutes,
            initialEndMin = state.noonQuietEndMinutes,
            minStartMin = 10 * 60,
            maxEndMin = 18 * 60,
            minGapMinutes = 30,
            presets = listOf(
                Triple("12:00–13:30", 12 * 60, 13 * 60 + 30),
                Triple("12:30–14:00", 12 * 60 + 30, 14 * 60),
                Triple("13:00–14:30", 13 * 60, 14 * 60 + 30),
            ),
            accentColor = colors.mint,
            onDismiss = { showNoonSheet = false },
            onConfirm = { sMin, eMin ->
                viewModel.updateNoonQuietWindow(sMin, eMin)
                showNoonSheet = false
            },
        )
    }

    // 自定义「提醒间隔」抽屉
    if (showIntervalSheet) {
        IntervalCustomizerSheet(
            initialMinutes = state.intervalMinutes,
            onDismiss = { showIntervalSheet = false },
            onConfirm = { mins ->
                viewModel.updateIntervalMinutes(mins)
                showIntervalSheet = false
            },
        )
    }

    // 自定义「冲刺目标与时长」抽屉
    if (showSprintSheet) {
        SprintCustomizerSheet(
            initialGoalMl = state.sprintGoalMl,
            initialHours = state.sprintDurationHours,
            onDismiss = { showSprintSheet = false },
            onConfirm = { goalMl, hrs ->
                viewModel.updateSprintConfig(goalMl, hrs)
                showSprintSheet = false
            },
        )
    }

    // 自定义「提醒提示音（系统铃声 / 本地音频 / 现场录音）」工坊抽屉
    if (showSoundSheet) {
        ReminderSoundSheet(
            currentType = state.soundType,
            currentUri = state.customSoundUri,
            currentName = state.soundDisplayLabel,
            onSelectSound = { type, uriOrPath, name ->
                viewModel.updateCustomReminderSound(type, uriOrPath, name)
            },
            onDismiss = { showSoundSheet = false },
        )
    }

    // 自定义「单次建议饮水量」（最低支持 10 ml，适配女生小口慢饮习惯）
    if (showReminderVolumeSheet) {
        TactileRulerSheet(
            title = "自定义单次建议饮水量",
            subtitle = "设置后亮屏弹窗、通知横幅与手表一键喝水均默认推荐此水量（10–1000 ml）",
            initialValue = state.preferredReminderMl,
            minValue = 10,
            maxValue = 1000,
            stepValue = 10,
            majorInterval = 100,
            quickPresets = listOf(30, 50, 80, 100, 150, 250),
            showStepButtons = true,
            confirmLabel = { "保存为默认建议 $it ml" },
            onDismiss = { showReminderVolumeSheet = false },
            onConfirm = { vol ->
                viewModel.updatePreferredReminderMl(vol)
                showReminderVolumeSheet = false
            },
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    switchColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onRowClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .then(if (onRowClick != null) Modifier.clickable { onRowClick() } else Modifier),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(15.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                Text(text = subtitle, fontSize = 10.5.sp, color = colors.inkTertiary)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            activeColor = switchColor,
        )
    }
}

@Composable
private fun SprintStepChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.90f))
            .border(1.dp, SprintBorder, RoundedCornerShape(10.dp))
            .bounceClickable { onClick() },
    ) {
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SprintFlame)
    }
}

/**
 * 通用时间段自定义底部抽屉（已迁移至零冲突 SmoothBottomSheet）
 */
@Composable
private fun TimeRangeCustomizerSheet(
    title: String,
    subtitle: String,
    initialStartMin: Int,
    initialEndMin: Int,
    minStartMin: Int,
    maxEndMin: Int,
    minGapMinutes: Int,
    presets: List<Triple<String, Int, Int>>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (startMin: Int, endMin: Int) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    var startMin by remember { mutableIntStateOf(initialStartMin) }
    var endMin by remember { mutableIntStateOf(initialEndMin) }

    fun setStart(newStart: Int) {
        val safe = newStart.coerceIn(minStartMin, maxEndMin - minGapMinutes)
        startMin = safe
        if (endMin < safe + minGapMinutes) {
            endMin = (safe + minGapMinutes).coerceAtMost(maxEndMin)
        }
    }

    fun setEnd(newEnd: Int) {
        val safe = newEnd.coerceIn(minStartMin + minGapMinutes, maxEndMin)
        endMin = safe
        if (startMin > safe - minGapMinutes) {
            startMin = (safe - minGapMinutes).coerceAtLeast(minStartMin)
        }
    }

    SmoothBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(text = title, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.ink)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 11.5.sp, color = colors.inkTertiary)

            Spacer(modifier = Modifier.height(14.dp))

            // 快捷预设条
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                presets.forEach { (label, s, e) ->
                    val active = startMin == s && endMin == e
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) accentColor.copy(alpha = 0.14f) else Color(0xFFF4F6FA))
                            .border(
                                width = if (active) 1.2.dp else 1.dp,
                                color = if (active) accentColor else colors.hairline,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .bounceClickable {
                                startMin = s
                                endMin = e
                            }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) accentColor else colors.inkSecondary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TimeInputRow(
                label = "开始时间",
                totalMinutes = startMin,
                accentColor = accentColor,
                onChange = { setStart(it) },
            )

            Spacer(modifier = Modifier.height(10.dp))

            TimeInputRow(
                label = "结束时间",
                totalMinutes = endMin,
                accentColor = accentColor,
                onChange = { setEnd(it) },
            )

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
                    .bounceClickable { onConfirm(startMin, endMin) },
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "保存时段 %02d:%02d – %02d:%02d",
                        startMin / 60,
                        startMin % 60,
                        endMin / 60,
                        endMin % 60,
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TimeInputRow(
    label: String,
    totalMinutes: Int,
    accentColor: Color,
    onChange: (Int) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val hh = totalMinutes / 60
    val mm = totalMinutes % 60
    var hourText by remember(hh) { mutableStateOf(String.format(Locale.US, "%02d", hh)) }
    var minText by remember(mm) { mutableStateOf(String.format(Locale.US, "%02d", mm)) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF6F8FC))
            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.ink)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MiniAdjustChip("-30m", accentColor) { onChange(totalMinutes - 30) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                BasicTextField(
                    value = hourText,
                    onValueChange = { raw ->
                        val d = raw.filter { it.isDigit() }.take(2)
                        hourText = d
                        d.toIntOrNull()?.let { parsedH ->
                            if (parsedH in 0..23) onChange(parsedH * 60 + mm)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.width(26.dp),
                )
                Text(":", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = accentColor)
                BasicTextField(
                    value = minText,
                    onValueChange = { raw ->
                        val d = raw.filter { it.isDigit() }.take(2)
                        minText = d
                        d.toIntOrNull()?.let { parsedM ->
                            if (parsedM in 0..59) onChange(hh * 60 + parsedM)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.width(26.dp),
                )
            }
            MiniAdjustChip("+30m", accentColor) { onChange(totalMinutes + 30) }
        }
    }
}

/**
 * 自定义提醒间隔抽屉（已迁移至零冲突 SmoothBottomSheet）
 */
@Composable
private fun IntervalCustomizerSheet(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    var minutes by remember { mutableIntStateOf(initialMinutes.coerceIn(10, 240)) }
    var text by remember { mutableStateOf(initialMinutes.coerceIn(10, 240).toString()) }

    fun sync(v: Int) {
        val safe = v.coerceIn(10, 240)
        minutes = safe
        text = safe.toString()
    }

    SmoothBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text("自定义提醒间隔", fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.ink)
            Spacer(modifier = Modifier.height(2.dp))
            Text("支持直接键盘输入 10–240 任意分钟数", fontSize = 11.5.sp, color = colors.inkTertiary)

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniAdjustChip("−5", colors.lavender) { sync(minutes - 5) }
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.lavenderCardStart)
                        .border(1.2.dp, colors.lavenderBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }.take(3)
                            text = d
                            d.toIntOrNull()?.let { if (it in 10..240) minutes = it }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.ink,
                            textAlign = TextAlign.Center,
                        ),
                        cursorBrush = SolidColor(colors.lavender),
                        modifier = Modifier.width(86.dp),
                    )
                    Text(
                        text = "分钟",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.lavender,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                MiniAdjustChip("+5", colors.lavender) { sync(minutes + 5) }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val presets = listOf(15, 30, 45, 60, 90, 120)
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                presets.forEach { preset ->
                    val active = minutes == preset
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) colors.lavenderSoft else Color(0xFFF4F6FA))
                            .border(
                                width = if (active) 1.2.dp else 1.dp,
                                color = if (active) colors.lavender else colors.hairline,
                                shape = RoundedCornerShape(11.dp),
                            )
                            .bounceClickable { sync(preset) }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = "${preset}m",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) colors.lavender else colors.inkSecondary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val finalMins = (text.toIntOrNull() ?: minutes).coerceIn(10, 240)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.lavender)
                    .bounceClickable { onConfirm(finalMins) },
            ) {
                Text(
                    text = "设为每 $finalMins 分钟提醒",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * 自定义冲刺目标与时长抽屉（已迁移至零冲突 SmoothBottomSheet）
 */
@Composable
private fun SprintCustomizerSheet(
    initialGoalMl: Int,
    initialHours: Int,
    onDismiss: () -> Unit,
    onConfirm: (goalMl: Int, hours: Int) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    var goalMl by remember { mutableIntStateOf(initialGoalMl.coerceIn(300, 4000)) }
    var goalText by remember { mutableStateOf(initialGoalMl.coerceIn(300, 4000).toString()) }
    var hours by remember { mutableIntStateOf(initialHours.coerceIn(1, 12)) }

    SmoothBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text("自定义冲刺计划", fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7C2D12))
            Spacer(modifier = Modifier.height(2.dp))
            Text("设定短时补水冲刺目标（300–4000 ml）与持续小时数", fontSize = 11.5.sp, color = colors.inkTertiary)

            Spacer(modifier = Modifier.height(14.dp))

            // 冲刺水量直输行
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFF5EE))
                    .border(1.dp, SprintBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text("冲刺饮水量", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C2D12))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniAdjustChip("-100", SprintFlame) {
                        goalMl = (goalMl - 100).coerceAtLeast(300)
                        goalText = goalMl.toString()
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, SprintBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        BasicTextField(
                            value = goalText,
                            onValueChange = { raw ->
                                val d = raw.filter { it.isDigit() }.take(4)
                                goalText = d
                                d.toIntOrNull()?.let { if (it in 300..4000) goalMl = it }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(SprintFlame),
                            modifier = Modifier.width(50.dp),
                        )
                        Text("ml", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SprintFlame)
                    }
                    MiniAdjustChip("+100", SprintFlame) {
                        goalMl = (goalMl + 100).coerceAtMost(4000)
                        goalText = goalMl.toString()
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 冲刺小时数行
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFF5EE))
                    .border(1.dp, SprintBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text("冲刺时长", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C2D12))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniAdjustChip("-1h", SprintFlame) { hours = (hours - 1).coerceAtLeast(1) }
                    Text(
                        text = "$hours 小时",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        modifier = Modifier.width(58.dp),
                        textAlign = TextAlign.Center,
                    )
                    MiniAdjustChip("+1h", SprintFlame) { hours = (hours + 1).coerceAtMost(12) }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val finalGoal = (goalText.toIntOrNull() ?: goalMl).coerceIn(300, 4000)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SprintFlame)
                    .bounceClickable { onConfirm(finalGoal, hours) },
            ) {
                Text(
                    text = "立誓冲刺：$hours 小时喝够 $finalGoal ml",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MiniAdjustChip(label: String, accentColor: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color.White)
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
            .bounceClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Text(text = label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accentColor)
    }
}

/**
 * 提醒体检 & 真机实测控制台：
 * - 实时检查 4 项核心权限（通知 / 精准闹钟 / 锁屏全屏弹窗 / 电池防杀后台），红灯一键直达系统开关；
 * - 提供「立刻发测试通知（测横幅/手表）」「5 秒后真闹钟（点完立刻锁屏测亮屏）」「预览锁屏页」3 项演练；
 * - 内置折叠式「智能手表 / 手环 & 锁屏配置指南」，帮用户 10 秒配通小米/华为/OPPO 穿戴提醒。
 */
@Composable
private fun ReminderHealthAndTestCard(
    health: ReminderHealthStatus,
    isSprint: Boolean,
    testBanner: String?,
    showWearableGuide: Boolean,
    onToggleWearableGuide: () -> Unit,
    onFixNotification: () -> Unit,
    onFixExactAlarm: () -> Unit,
    onFixFullScreen: () -> Unit,
    onFixBattery: () -> Unit,
    onFixRomExtra: () -> Unit,
    onTestNotificationNow: () -> Unit,
    onTestFiveSecAlarm: () -> Unit,
    onOpenReminderPreview: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    DashboardCard(
        tintStart = if (health.allGreen) Color(0xFFF3FBF7) else Color(0xFFFFFAF3),
        tintEnd = if (health.allGreen) Color(0xFFE7F6EE) else Color(0xFFFFF1E4),
        borderColor = if (health.allGreen) colors.mintBorder else colors.peachBorder,
        paddingHorizontal = 14.dp,
        paddingVertical = 14.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "提醒体检 · 锁屏与手表实测",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (health.allGreen) {
                        "全部核心权限全绿，准点亮屏与手表同步就绪"
                    } else {
                        "有 ${health.issueCount} 项待开启（轻点橙色项直达系统设置）"
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (health.allGreen) Color(0xFF15805B) else Color(0xFFC25E17),
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (health.allGreen) colors.mintSoft else colors.peachSoft)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (health.allGreen) "全绿" else "待修 ${health.issueCount}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (health.allGreen) Color(0xFF15805B) else Color(0xFFC25E17),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2×2 权限状态胶囊矩阵
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PermissionStatusChip(
                label = "通知与手环",
                granted = health.notificationGranted,
                onClick = onFixNotification,
                modifier = Modifier.weight(1f),
            )
            PermissionStatusChip(
                label = "精准准点闹钟",
                granted = health.exactAlarmGranted,
                onClick = onFixExactAlarm,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PermissionStatusChip(
                label = "锁屏全屏弹窗",
                granted = health.fullScreenIntentGranted,
                onClick = onFixFullScreen,
                modifier = Modifier.weight(1f),
            )
            PermissionStatusChip(
                label = "电池防杀后台",
                granted = health.ignoringBatteryOpt,
                onClick = onFixBattery,
                modifier = Modifier.weight(1f),
            )
        }

        // 全安卓主流品牌 ROM 专属后台/锁屏权限直达（小米 / OPPO / vivo / 华为 / 荣耀自动匹配）
        if (health.showRomExtraEntry) {
            Spacer(modifier = Modifier.height(7.dp))
            PermissionStatusChip(
                label = health.romFamily.romPermissionChipTitle,
                granted = health.romExtraPermissionGranted,
                onClick = onFixRomExtra,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!testBanner.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.92f))
                    .border(1.dp, colors.blueBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
            ) {
                Text(
                    text = testBanner,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2357B2),
                )
            }
        }

        Spacer(modifier = Modifier.height(11.dp))

        // 双实测快捷按钮：横幅/手表即测 + 5秒真闹钟（可立刻锁屏演练）
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.White)
                    .border(1.dp, colors.mintBorder, RoundedCornerShape(13.dp))
                    .bounceClickable(pressedScale = 0.95f, onClick = onTestNotificationNow),
            ) {
                Text(
                    text = "发测试通知（测手表）",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF15805B),
                    maxLines = 1,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (isSprint) Color(0xFFFFE4D2) else colors.blueSoft)
                    .border(1.dp, if (isSprint) SprintBorder else colors.blueBorder, RoundedCornerShape(13.dp))
                    .bounceClickable(pressedScale = 0.95f, onClick = onTestFiveSecAlarm),
            ) {
                Text(
                    text = "5秒真闹钟（测锁屏）",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSprint) SprintFlame else Color(0xFF2357B2),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 全屏滑屏打卡演练入口
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (isSprint) SprintFlame else colors.blue)
                .bounceClickable(pressedScale = 0.96f, onClick = onOpenReminderPreview),
        ) {
            Icon(
                imageVector = AntIcons.Bell,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isSprint) "预览冲刺锁屏滑动打卡页" else "预览锁屏滑动打卡页",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 可折叠的智能手表/手环 & 锁屏配置指南
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleWearableGuide)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = "智能手表 / 手环 & ${health.romFamily.brandDisplayName} 锁屏如何开启？",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.inkSecondary,
            )
            Text(
                text = if (showWearableGuide) "收起 ▴" else "展开 ▾",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.blue,
            )
        }

        if (showWearableGuide) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.86f))
                    .border(0.8.dp, colors.hairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "1. 智能手表/手环：打开「小米运动健康 / 华为运动健康 / 欢太健康」→ 设备 → 消息通知 → 勾选「咕噜獭」，即可抬腕同步震动并支持快捷打卡。",
                    fontSize = 10.5.sp,
                    lineHeight = 15.5.sp,
                    color = colors.inkSecondary,
                )
                Text(
                    text = "2. 锁屏全屏弹窗：已适配不弹密码框直接滑屏打卡；${health.romFamily.romLockscreenGuide}",
                    fontSize = 10.5.sp,
                    lineHeight = 15.5.sp,
                    color = colors.inkSecondary,
                )
                Text(
                    text = "3. 一分钟自测：点上方「5秒真闹钟」后立刻按电源键锁屏，5 秒后即可亲眼看到亮屏弹窗与手表震动。",
                    fontSize = 10.5.sp,
                    lineHeight = 15.5.sp,
                    color = Color(0xFF2357B2),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusChip(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClearWaterThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.90f))
            .border(
                width = 1.dp,
                color = if (granted) colors.mintBorder else colors.peachBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .bounceClickable(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (granted) colors.mint else colors.peach),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                maxLines = 1,
            )
        }
        Text(
            text = if (granted) "已开" else "去开 ›",
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (granted) Color(0xFF15805B) else Color(0xFFC25E17),
        )
    }
}
