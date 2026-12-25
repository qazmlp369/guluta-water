package com.xp.drink_anytime.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.ui.components.MascotGrowthRecordCard
import com.xp.drink_anytime.ui.components.MascotWorkshopSheet
import com.xp.drink_anytime.ui.components.OdometerNumber
import com.xp.drink_anytime.ui.components.PeekingPetSticker
import com.xp.drink_anytime.ui.components.TactileRulerSheet
import com.xp.drink_anytime.ui.components.TopUndoToast
import com.xp.drink_anytime.ui.components.bounceClickable
import com.xp.drink_anytime.ui.components.bounceCombinedClickable
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.ui.theme.DashboardCardShape
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DashboardDrinkChoices = listOf(
    DrinkType.WATER to "纯水",
    DrinkType.TEA to "热茶",
    DrinkType.COFFEE to "咖啡",
    DrinkType.ELECTROLYTE to "电解质",
)

private val QuickSlotLabels = listOf("小口", "标准一杯", "大杯", "我的杯")
private val QuickSlotWeights = listOf(0.95f, 1.18f, 0.95f, 1.02f)
private val QuickSlotStickers = listOf(
    Triple(R.drawable.sticker_peek_puppy, "趴边小奶狗", 36.dp),
    Triple(R.drawable.sticker_peek_otter, "趴边小水獭", 38.dp),
    Triple(R.drawable.sticker_chibi_snake, "嫩芽小青蛇", 33.dp),
    Triple(R.drawable.sticker_chibi_bird, "云朵胖小鸟", 33.dp),
)

@Composable
fun HomeScreen(
    announcementDock: (@Composable () -> Unit)? = null,
    onOpenRemindTab: () -> Unit,
    onOpenStatsTab: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOnForeground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showGoalSheet by remember { mutableStateOf(false) }
    // null = 关闭，0..3 = 正在自定义对应快捷杯量格（第 3 格为「我的杯」）
    var editingQuickSlot by remember { mutableStateOf<Int?>(null) }
    var showMascotWorkshop by remember { mutableStateOf(false) }
    var recordPendingDelete by remember { mutableStateOf<HydrationRecord?>(null) }

    val fallbackDateHeader = remember {
        SimpleDateFormat("M月d日 · E", Locale.CHINA).format(Date())
    }
    val dateHeader = state.dateHeader.ifEmpty { fallbackDateHeader }

    val pct = ((state.todayEffectiveMl * 100f) / state.dailyGoalMl.coerceAtLeast(1)).toInt().coerceAtMost(999)
    val remainMl = (state.dailyGoalMl - state.todayEffectiveMl).coerceAtLeast(0)

    val anySheetOpen = showGoalSheet || editingQuickSlot != null || showMascotWorkshop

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
            // 1. 顶栏日期问候 + 下次提醒暖杏胶囊
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            ) {
                Column {
                    Text(
                        text = dateHeader,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkSecondary,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "今日补水概览",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        letterSpacing = (-0.4).sp,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    announcementDock?.invoke()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (state.reminderEnabled) colors.peachSoft else colors.surface)
                            .border(
                                width = 1.dp,
                                color = if (state.reminderEnabled) colors.peachBorder else colors.hairline,
                                shape = RoundedCornerShape(999.dp),
                            )
                            .bounceClickable { onOpenRemindTab() }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (state.reminderEnabled) colors.peach else colors.inkTertiary)
                        )
                        Text(
                            text = if (state.reminderEnabled) "${state.nextReminderTimeLabel} 提醒" else "提醒已静音",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.reminderEnabled) Color(0xFFC25E17) else colors.inkSecondary,
                        )
                    }
                }
            }

            // 2. 主 Hero 补水仪表卡（冰川浅蓝粉彩渐变 + 四色堆叠条）
            DashboardCard(
                tintStart = colors.blueCardStart,
                tintEnd = colors.blueCardEnd,
                borderColor = colors.blueBorder,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color.White.copy(alpha = 0.85f)),
                        ) {
                            Icon(AntIcons.Water, null, tint = colors.blue, modifier = Modifier.size(13.dp))
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "今日有效补水",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                    }
                    Text(
                        text = if (remainMl == 0) "今日目标已达成" else "距目标还差 $remainMl ml",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (remainMl == 0) colors.mint else Color(0xFF476999),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        OdometerNumber(
                            value = state.todayEffectiveMl,
                            color = colors.ink,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.4).sp,
                            isLoaded = state.isLoaded,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "/ ${state.dailyGoalMl} ml",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF5D769C),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (pct >= 100) colors.mint else colors.blue)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "$pct%",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                MultiColorStackedBar(
                    breakdown = state.todayBreakdown,
                    goalMl = state.dailyGoalMl,
                    isLoaded = state.isLoaded,
                )

                Spacer(modifier = Modifier.height(11.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot("纯水", colors.blue)
                        LegendDot("茶", colors.mint)
                        LegendDot("咖啡", colors.peach)
                        LegendDot("电解质", colors.lavender)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.85f))
                            .clickable { showGoalSheet = true }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "调目标",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB),
                        )
                    }
                }
            }

            // 3. 首页内嵌「一键秒记控制台」：4 个快捷格全部支持单击秒记 + 长按自由改数，第 4 格记忆「我的杯」
            val activeAccent by animateColorAsState(
                targetValue = colors.drinkColor(state.selectedDrink),
                animationSpec = tween(260),
                label = "primaryBtnTint",
            )
            val activeSoft by animateColorAsState(
                targetValue = colors.drinkSoft(state.selectedDrink),
                animationSpec = tween(260),
                label = "primaryBtnSoft",
            )
            val activeTextCol by animateColorAsState(
                targetValue = colors.drinkText(state.selectedDrink),
                animationSpec = tween(260),
                label = "primaryBtnText",
            )

            DashboardCard(
                paddingHorizontal = 14.dp,
                paddingVertical = 13.dp,
                borderColor = activeAccent.copy(alpha = 0.24f),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DashboardDrinkChoices.forEach { (drinkType, label) ->
                        val active = state.selectedDrink == drinkType ||
                            (drinkType == DrinkType.WATER && state.selectedDrink == DrinkType.SPARKLING)
                        val dotColor = colors.drinkColor(drinkType)
                        val bgColor by animateColorAsState(
                            targetValue = if (active) colors.drinkSoft(drinkType) else Color(0xFFF4F6FA),
                            animationSpec = tween(200),
                            label = "drinkChipBg",
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .border(
                                    width = if (active) 1.2.dp else 0.dp,
                                    color = if (active) dotColor.copy(alpha = 0.40f) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .bounceClickable(pressedScale = 0.94f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectDrink(drinkType)
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (active) colors.drinkText(drinkType) else colors.inkSecondary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // 4 个快捷杯量按钮：全员趴边小萌宠居中排排坐（留足上方留白，绝不遮挡饮品胶囊）
                val volumes = state.quickCupVolumes
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    volumes.forEachIndexed { idx, vol ->
                        val isMain = idx == 1
                        val (stickerRes, stickerDesc, stickerSize) = QuickSlotStickers[idx % QuickSlotStickers.size]
                        Box(modifier = Modifier.weight(QuickSlotWeights[idx])) {
                            QuickVolumeButton(
                                valueText = if (isMain) "+$vol ml" else "+$vol",
                                subText = QuickSlotLabels.getOrElse(idx) { "常用" },
                                primary = isMain,
                                accent = activeAccent,
                                softTint = activeSoft,
                                accentText = activeTextCol,
                                modifier = Modifier.fillMaxWidth(),
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    editingQuickSlot = idx
                                },
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.recordIntake(vol)
                                },
                            )
                            PeekingPetSticker(
                                drawableRes = stickerRes,
                                contentDescription = stickerDesc,
                                size = stickerSize,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = if (idx <= 1) (-26).dp else (-24).dp)
                                    .zIndex(2f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "轻点直接记杯 · 长按任意格改容量",
                        fontSize = 10.5.sp,
                        color = colors.inkTertiary,
                    )
                    Text(
                        text = "调「我的杯」",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeTextCol,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(activeSoft.copy(alpha = 0.72f))
                            .bounceClickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                editingQuickSlot = 3
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // 4. 2 列 Bento 粉彩仪表卡（顶边趴着 Q 版嫩芽小蛇与冰蓝胖小鸟彩蛋！）
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    DashboardCard(
                        tintStart = colors.mintCardStart,
                        tintEnd = colors.mintCardEnd,
                        borderColor = colors.mintBorder,
                        paddingHorizontal = 14.dp,
                        paddingVertical = 13.dp,
                        modifier = Modifier.bounceClickable(pressedScale = 0.96f) { onOpenStatsTab() },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "连续达标",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F6E53),
                            )
                            Spacer(modifier = Modifier.size(24.dp))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = state.streakDays.toString(),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF103E2E),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "天",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF28755A),
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            state.weekGoalDots.forEachIndexed { idx, reached ->
                                val isToday = idx == state.weekGoalDots.lastIndex
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            when {
                                                reached -> colors.mint
                                                isToday -> colors.blue
                                                else -> Color.White.copy(alpha = 0.78f)
                                            }
                                        )
                                )
                            }
                        }
                    }

                    // 蹲在薄荷绿达标卡右上边缘的糯米白獭举杯彩蛋（与上方 4 格不重样）
                    PeekingPetSticker(
                        drawableRes = R.drawable.pet_white_otter_4,
                        contentDescription = "糯米白獭",
                        size = 42.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-8).dp, y = (-16).dp)
                            .zIndex(2f),
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    DashboardCard(
                        tintStart = colors.peachCardStart,
                        tintEnd = colors.peachCardEnd,
                        borderColor = colors.peachBorder,
                        paddingHorizontal = 14.dp,
                        paddingVertical = 13.dp,
                        modifier = Modifier.bounceClickable(pressedScale = 0.96f) { onOpenRemindTab() },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "潮汐提醒",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF9C4D14),
                            )
                            Spacer(modifier = Modifier.size(24.dp))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = state.nextReminderCountdownValue,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4A250A),
                            )
                            if (state.nextReminderCountdownUnit.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = state.nextReminderCountdownUnit,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9C4D14),
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = state.reminderSubSummary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF9E6235),
                            maxLines = 1,
                        )
                    }

                    // 停在暖杏提醒卡右上边缘的酷酷耳机小企鹅（与上方 4 格不重样）
                    PeekingPetSticker(
                        drawableRes = R.drawable.pet_penguin_4,
                        contentDescription = "耳机企鹅",
                        size = 42.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-8).dp, y = (-16).dp)
                            .zIndex(2f),
                    )
                }
            }

            // 5. 成长型 · 喝水养成「饮水记录」卡片（4 阶段手绘小动物自动进化 + 每日打勾 + 展开记录撤销）
            MascotGrowthRecordCard(
                mascot = state.mascot,
                todayEffectiveMl = state.todayEffectiveMl,
                dailyGoalMl = state.dailyGoalMl,
                records = state.todayRecords,
                weekGoalDots = state.weekGoalDots,
                feedImpulseKey = state.feedImpulseKey,
                isLoaded = state.isLoaded,
                pauseIdleAnimation = anySheetOpen,
                onOpenWorkshop = { showMascotWorkshop = true },
                onRequestDeleteRecord = { recordPendingDelete = it },
            )
        }

        // 顶部 4 秒倒计时柔彩撤销条
        TopUndoToast(
            data = state.toastData,
            onUndo = { recordId -> viewModel.deleteRecord(recordId) },
            onDismiss = { viewModel.dismissToast() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    if (showGoalSheet) {
        TactileRulerSheet(
            title = "每日补水目标",
            subtitle = "支持直接键盘输入目标或体重（30–220kg），大基数也能一步到位",
            initialValue = state.dailyGoalMl,
            minValue = 500,
            maxValue = 6000,
            stepValue = 50,
            majorInterval = 250,
            confirmLabel = { "设定目标 $it ml" },
            weightKg = state.weightKg,
            onConfirmWithWeight = { goal, kg ->
                viewModel.updateDailyGoalAndWeight(goal, kg)
                showGoalSheet = false
            },
            onDismiss = { showGoalSheet = false },
            onConfirm = { goal ->
                viewModel.updateDailyGoal(goal)
                showGoalSheet = false
            },
        )
    }

    editingQuickSlot?.let { slotIdx ->
        val slotLabel = QuickSlotLabels.getOrElse(slotIdx) { "我的杯" }
        val initVol = state.quickCupVolumes.getOrElse(slotIdx) { 300 }
        TactileRulerSheet(
            title = "自定义「$slotLabel」容量",
            subtitle = "支持 10–1000ml，设置后首页、亮屏提醒与桌面卡片同步生效 · 当前饮品：${state.selectedDrink.displayName}",
            initialValue = initVol,
            minValue = 10,
            maxValue = 1000,
            stepValue = 10,
            majorInterval = 100,
            quickPresets = listOf(50, 80, 100, 150, 250, 350),
            showStepButtons = true,
            confirmLabel = { "记入并设为「$slotLabel」" },
            secondaryLabel = { if (slotIdx == 3) "仅记这一次" else "仅更新此格" },
            onSecondaryConfirm = { vol ->
                if (slotIdx == 3) {
                    viewModel.recordIntake(vol)
                } else {
                    viewModel.updateQuickCupSlot(slotIdx, vol, alsoRecordNow = false)
                }
                editingQuickSlot = null
            },
            onDismiss = { editingQuickSlot = null },
            onConfirm = { vol ->
                viewModel.updateQuickCupSlot(slotIdx, vol, alsoRecordNow = true)
                editingQuickSlot = null
            },
        )
    }

    if (showMascotWorkshop) {
        MascotWorkshopSheet(
            initialConfig = state.mascot,
            onDismiss = { showMascotWorkshop = false },
            onSave = { species, colorStyle, nickname ->
                viewModel.updateMascot(species, colorStyle, nickname)
                showMascotWorkshop = false
            },
        )
    }

    recordPendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { recordPendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = colors.surface,
            title = {
                Text(
                    text = "撤销这笔补水记录？",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                )
            },
            text = {
                Text(
                    text = "${record.drinkType.displayName} · 实饮 ${record.rawAmountMl} ml（有效 +${record.effectiveAmountMl} ml）",
                    fontSize = 13.sp,
                    color = colors.inkSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRecord(record.id)
                        recordPendingDelete = null
                    }
                ) {
                    Text("确认撤销", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { recordPendingDelete = null }) {
                    Text("保留", color = colors.inkSecondary)
                }
            },
        )
    }
}

@Composable
internal fun DashboardCard(
    modifier: Modifier = Modifier,
    tintStart: Color? = null,
    tintEnd: Color? = null,
    borderColor: Color? = null,
    paddingHorizontal: Dp = 16.dp,
    paddingVertical: Dp = 15.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val shape = DashboardCardShape
    val bgBrush = remember(tintStart, tintEnd, colors.surface) {
        when {
            tintStart != null && tintEnd != null -> Brush.linearGradient(listOf(tintStart, tintEnd))
            tintEnd != null -> Brush.linearGradient(listOf(colors.surface, tintEnd))
            else -> null
        }
    }
    val bgModifier = if (bgBrush != null) Modifier.background(bgBrush) else Modifier.background(colors.surface)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(bgModifier)
            .border(1.dp, borderColor ?: colors.hairline, shape)
            .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
        content = content,
    )
}

/**
 * 零重排、零重组单节点 Canvas 四色补水进度条：
 * - 首帧数据库就位直接 `snapTo` 静默呈现，杜绝冷启动 40 帧 `Modifier.weight()` 全行布局重排；
 * - 喝水增量时 4 段在 Draw 阶段平滑弹簧伸展，丝滑稳跑 120fps。
 */
@Composable
private fun MultiColorStackedBar(
    breakdown: DrinkBreakdown,
    goalMl: Int,
    isLoaded: Boolean = true,
) {
    val colors = ClearWaterThemeTokens.colors
    val sum = breakdown.waterMl + breakdown.teaMl + breakdown.coffeeMl + breakdown.electrolyteMl
    val denom = maxOf(goalMl, sum).coerceAtLeast(1).toFloat()

    val targetWater = breakdown.waterMl / denom
    val targetTea = breakdown.teaMl / denom
    val targetCoffee = breakdown.coffeeMl / denom
    val targetElec = breakdown.electrolyteMl / denom

    val animWater = remember { Animatable(targetWater) }
    val animTea = remember { Animatable(targetTea) }
    val animCoffee = remember { Animatable(targetCoffee) }
    val animElec = remember { Animatable(targetElec) }
    var barInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(targetWater, targetTea, targetCoffee, targetElec, isLoaded) {
        if (!isLoaded || !barInitialized) {
            animWater.snapTo(targetWater)
            animTea.snapTo(targetTea)
            animCoffee.snapTo(targetCoffee)
            animElec.snapTo(targetElec)
            if (isLoaded) barInitialized = true
        } else {
            val spec = spring<Float>(stiffness = Spring.StiffnessLow)
            launch { animWater.animateTo(targetWater, spec) }
            launch { animTea.animateTo(targetTea, spec) }
            launch { animCoffee.animateTo(targetCoffee, spec) }
            launch { animElec.animateTo(targetElec, spec) }
        }
    }

    val trackColor = Color.White.copy(alpha = 0.78f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp),
    ) {
        val h = size.height
        val trackRadius = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = trackColor, cornerRadius = trackRadius)

        val pad = 2.dp.toPx()
        val gap = 3.dp.toPx()
        val innerH = (h - pad * 2f).coerceAtLeast(1f)
        val innerW = (size.width - pad * 2f).coerceAtLeast(0f)
        val segRadius = CornerRadius(innerH / 2f, innerH / 2f)

        val w0 = animWater.value
        val w1 = animTea.value
        val w2 = animCoffee.value
        val w3 = animElec.value
        var activeCount = 0
        if (w0 > 0.005f) activeCount++
        if (w1 > 0.005f) activeCount++
        if (w2 > 0.005f) activeCount++
        if (w3 > 0.005f) activeCount++
        if (activeCount == 0) return@Canvas

        val usableW = (innerW - gap * (activeCount - 1)).coerceAtLeast(0f)
        var x = pad

        fun drawSegment(ratio: Float, color: Color) {
            if (ratio <= 0.005f) return
            val segW = (usableW * ratio).coerceAtLeast(innerH * 0.6f).coerceAtMost(innerW - (x - pad))
            if (segW > 0f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, pad),
                    size = Size(segW, innerH),
                    cornerRadius = segRadius,
                )
                x += segW + gap
            }
        }

        drawSegment(w0, colors.blue)
        drawSegment(w1, colors.mint)
        drawSegment(w2, colors.peach)
        drawSegment(w3, colors.lavender)
    }
}

@Composable
internal fun LegendDot(label: String, color: Color) {
    val colors = ClearWaterThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkSecondary,
        )
    }
}

@Composable
private fun QuickVolumeButton(
    valueText: String,
    subText: String,
    primary: Boolean,
    accent: Color,
    softTint: Color,
    accentText: Color,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(if (primary) accent else softTint.copy(alpha = 0.62f))
            .border(
                width = 1.dp,
                color = if (primary) Color.White.copy(alpha = 0.28f) else accent.copy(alpha = 0.18f),
                shape = shape,
            )
            .bounceCombinedClickable(
                pressedScale = 0.93f,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(vertical = 11.dp, horizontal = 4.dp),
    ) {
        Text(
            text = valueText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (primary) Color.White else accentText,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = if (primary) Color.White.copy(alpha = 0.88f) else accentText.copy(alpha = 0.72f),
            maxLines = 1,
        )
    }
}
