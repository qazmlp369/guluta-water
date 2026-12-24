package com.xp.drink_anytime.ui.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.model.Achievement
import com.xp.drink_anytime.ui.components.PeekingPetSticker
import com.xp.drink_anytime.ui.components.SmoothBottomSheet
import com.xp.drink_anytime.ui.components.WidgetStudioBridge
import com.xp.drink_anytime.ui.components.bounceClickable
import com.xp.drink_anytime.ui.home.DashboardCard
import com.xp.drink_anytime.ui.home.LegendDot
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterSegmentedPill
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.widget.HydrationWidgetStyle
import kotlinx.coroutines.delay
import java.util.Locale

private val PastelBarPalette = listOf(
    Color(0xFF9EC5FE),
    Color(0xFF7FD9B8),
    Color(0xFF56C69D),
    Color(0xFFF9B87D),
    Color(0xFFF699B8),
    Color(0xFFB3A6FA),
    Color(0xFF7DD3FC),
)

private val StatsWeekLabels = listOf("W1", "W2", "W3", "本周")

/**
 * 03 · 数据统计面板（周 / 月 / 年三维度 + GPU 弹簧滑动切换 + 6 阶柔彩彩虹打卡热力）
 */
@Composable
fun StatsScreen(
    remoteCapabilitiesEnabled: Boolean = false,
    appVersionName: String = "2.0.0",
    checkingUpdate: Boolean = false,
    updateCheckMessage: String? = null,
    hasAnnouncement: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    onClearUpdateMessage: () -> Unit = {},
    onOpenAnnouncement: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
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

    LaunchedEffect(updateCheckMessage) {
        if (!updateCheckMessage.isNullOrBlank()) {
            delay(3_200L)
            onClearUpdateMessage()
        }
    }

    val defaultSelectedIdx = remember(state.range, state.bars) {
        val currentIdx = state.bars.indexOfLast { it.isCurrent }
        if (currentIdx >= 0) currentIdx else (state.bars.size - 1).coerceAtLeast(0)
    }
    var selectedIdx by remember(state.range, state.bars.size) { mutableIntStateOf(defaultSelectedIdx) }
    var focusedHeatCell by remember(state.range) { mutableStateOf<HeatmapDayCell?>(null) }
    var focusedYearMonth by remember(state.range) { mutableStateOf<YearlyMonthHeatCell?>(null) }
    var showBadgesSheet by remember { mutableStateOf(false) }
    var focusedBadge by remember { mutableStateOf<Achievement?>(null) }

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
            // 1. 顶栏 + 周 / 月 / 年三段胶囊切换
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            ) {
                Column {
                    Text(
                        text = "水合洞察",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkSecondary,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "饮水统计",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        letterSpacing = (-0.4).sp,
                    )
                }

                ClearWaterSegmentedPill(
                    options = StatsRange.entries.map { it.label },
                    selectedIndex = StatsRange.entries.indexOf(state.range).coerceAtLeast(0),
                    onSelect = { idx ->
                        val target = StatsRange.entries.getOrElse(idx) { StatsRange.WEEK }
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectRange(target)
                    },
                    indicatorColors = listOf(colors.surface, colors.surface, colors.surface),
                    activeTextColors = listOf(colors.blue, colors.mint, colors.lavender),
                    segmentMinWidth = 42.dp,
                )
            }

            // 2. 3 列清晰柔彩 KPI 卡（淡冰蓝 / 淡薄荷绿 / 淡蜜桃杏）
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val growthPrefix = if (state.growthPercent >= 0) "↑" else "↓"
                KpiMiniCard(
                    label = when (state.range) {
                        StatsRange.WEEK -> "周日均补水"
                        StatsRange.MONTH -> "月日均补水"
                        StatsRange.YEAR -> "年日均补水"
                    },
                    value = String.format(Locale.US, "%.2f L", state.averageMl / 1000f),
                    sub = "$growthPrefix ${kotlin.math.abs(state.growthPercent)}%",
                    titleColor = Color(0xFF2357B2),
                    valueColor = Color(0xFF132D5E),
                    subColor = colors.blue,
                    tintStart = colors.blueCardStart,
                    tintEnd = colors.blueCardEnd,
                    borderColor = colors.blueBorder,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = when (state.range) {
                        StatsRange.WEEK -> "周达标率"
                        StatsRange.MONTH -> "月达标率"
                        StatsRange.YEAR -> "年达标率"
                    },
                    value = "${state.goalHitRatePercent}%",
                    sub = "${state.goalHitDays} / ${state.goalTotalDays} 天",
                    titleColor = Color(0xFF1F6E53),
                    valueColor = Color(0xFF103E2E),
                    subColor = colors.mint,
                    tintStart = colors.mintCardStart,
                    tintEnd = colors.mintCardEnd,
                    borderColor = colors.mintBorder,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = "勋章解锁",
                    value = "${state.unlockedCount} / ${state.achievements.size}",
                    sub = "查看全部",
                    titleColor = Color(0xFF9C4D14),
                    valueColor = Color(0xFF4A250A),
                    subColor = colors.peach,
                    tintStart = colors.peachCardStart,
                    tintEnd = colors.peachCardEnd,
                    borderColor = colors.peachBorder,
                    modifier = Modifier
                        .weight(1f)
                        .bounceClickable(pressedScale = 0.95f) { showBadgesSheet = true },
                )
            }

            // 3. 补水趋势柱状卡（支持周 7 日 / 月 7 段 / 年 12 月）+ 顶边蹲着嫩芽小青蛇彩蛋
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                DashboardCard {
                    val safeSelIdx = selectedIdx.coerceIn(0, (state.bars.size - 1).coerceAtLeast(0))
                    val selectedBar = state.bars.getOrNull(safeSelIdx)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = when (state.range) {
                                StatsRange.WEEK -> "近 7 日补水趋势"
                                StatsRange.MONTH -> "近 28 日分段趋势"
                                StatsRange.YEAR -> "${state.currentYear} 年各月日均趋势"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                        if (selectedBar != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.blueSoft)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = selectedBar.detailBadge.ifEmpty {
                                        "${selectedBar.fullLabel} · ${selectedBar.effectiveMl} ml"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2563EB),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val maxVal = maxOf(
                        state.dailyGoalMl,
                        state.bars.maxOfOrNull { it.effectiveMl } ?: state.dailyGoalMl,
                    ).coerceAtLeast(500)
                    val goalRatio = (state.dailyGoalMl.toFloat() / maxVal).coerceIn(0.25f, 0.95f)
                    val isYearMode = state.range == StatsRange.YEAR

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(146.dp)
                    ) {
                        val lineOffsetFraction = (1f - goalRatio * 0.78f).coerceIn(0.14f, 0.72f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 22.dp)
                        ) {
                            val y = size.height * lineOffsetFraction
                            drawLine(
                                color = colors.blue.copy(alpha = 0.38f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.blueSoft)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "日标 %.1fL", state.dailyGoalMl / 1000f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 22.dp),
                        ) {
                            val barShape = RoundedCornerShape(if (isYearMode) 5.dp else 8.dp)
                            state.bars.forEachIndexed { idx, point ->
                                val ratio = (point.effectiveMl.toFloat() / maxVal).coerceIn(0.10f, 1f)
                                val animRatioState = animateFloatAsState(
                                    targetValue = ratio,
                                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 280f),
                                    label = "dashBar_$idx",
                                )
                                val isSel = idx == safeSelIdx
                                val barColor = if (isSel) {
                                    if (isYearMode) colors.lavender else colors.blue
                                } else {
                                    PastelBarPalette[idx % PastelBarPalette.size]
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedIdx = idx
                                        },
                                ) {
                                    // GPU 原生 scaleY（锚点在底部），切页和切换周期时 0 次布局重排！
                                    Box(
                                        contentAlignment = Alignment.BottomCenter,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(
                                                    when {
                                                        isYearMode && isSel -> 13.dp
                                                        isYearMode -> 10.dp
                                                        isSel -> 21.dp
                                                        else -> 18.dp
                                                    }
                                                )
                                                .fillMaxHeight(0.86f)
                                                .graphicsLayer {
                                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                                    scaleY = animRatioState.value
                                                }
                                                .clip(barShape)
                                                .background(barColor)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = if (isYearMode) "${idx + 1}" else point.shortLabel,
                                        fontSize = if (isYearMode) 9.5.sp else 10.5.sp,
                                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSel) barColor else colors.inkTertiary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                PeekingPetSticker(
                    drawableRes = R.drawable.sticker_chibi_snake,
                    contentDescription = "嫩芽小青蛇",
                    size = 42.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-16).dp, y = (-22).dp)
                        .zIndex(2f),
                )
            }

            // 4. 饮品结构卡（柔和薰衣草粉彩渐韵）
            DashboardCard(
                tintStart = colors.lavenderCardStart,
                tintEnd = colors.lavenderCardEnd,
                borderColor = colors.lavenderBorder,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = when (state.range) {
                            StatsRange.WEEK -> "本周饮品结构"
                            StatsRange.MONTH -> "近 28 天饮品结构"
                            StatsRange.YEAR -> "${state.currentYear} 全年饮品结构"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E2270),
                    )
                    Text(
                        text = String.format(Locale.US, "总计 %.1f L", state.totalLiters),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF5D4BC6),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.80f))
                        .padding(2.dp),
                ) {
                    state.drinkDistribution.forEach { slice ->
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(slice.percent.coerceAtLeast(1).toFloat())
                                .clip(CircleShape)
                                .background(colors.drinkColor(slice.drinkType))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    state.drinkDistribution.forEach { slice ->
                        LegendDot(
                            label = "${slice.drinkType.shortName} ${slice.percent}%",
                            color = colors.drinkColor(slice.drinkType),
                        )
                    }
                }
            }

            // 5. 多彩柔光打卡热力卡（周/月显示近 4 周 28 天 6 色阶彩虹热力，年显示全年 12 月多彩热力卡）
            DashboardCard {
                if (state.range == StatsRange.YEAR) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${state.currentYear} 全年多彩热力",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.lavenderSoft)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = focusedYearMonth?.let {
                                    String.format(
                                        Locale.US,
                                        "%s · %.1fL · 达标%d天",
                                        it.monthLabel,
                                        it.totalLiters,
                                        it.reachedDays,
                                    )
                                } ?: "全年达标 ${state.yearlyTotalReachedDays} 天",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF5D4BC6),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    state.yearlyHeatCells.chunked(4).forEach { rowMonths ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp),
                        ) {
                            rowMonths.forEach { cell ->
                                val bg = rainbowHeatColor(cell.avgRatio)
                                val isDarkText = cell.avgRatio < 0.90f
                                val selected = focusedYearMonth?.monthNumber == cell.monthNumber
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bg)
                                        .border(
                                            width = if (selected || cell.isCurrentMonth) 1.5.dp else 0.dp,
                                            color = if (selected) colors.ink else if (cell.isCurrentMonth) colors.blue else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            focusedYearMonth = cell
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                ) {
                                    Text(
                                        text = cell.monthLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkText) colors.ink else Color.White,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (cell.totalLiters > 0f) String.format(Locale.US, "%.1fL", cell.totalLiters) else "—",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDarkText) colors.inkSecondary else Color.White.copy(alpha = 0.92f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "近 4 周多彩打卡热力",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (focusedHeatCell != null) colors.peachSoft else colors.mintSoft)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = focusedHeatCell?.let {
                                    "${it.dateLabel} · ${it.effectiveMl} ml (${(it.ratio * 100).toInt()}%)"
                                } ?: "达标 ${state.heatmapGoalReachedCount} / 28 天",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (focusedHeatCell != null) Color(0xFFC25E17) else Color(0xFF15805B),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val rows = state.heatmapCells.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEachIndexed { rIdx, rowCells ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = StatsWeekLabels.getOrElse(rIdx) { "" },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkSecondary,
                                    modifier = Modifier.width(26.dp),
                                )
                                rowCells.forEach { cell ->
                                    val cellColor = rainbowHeatColor(cell.ratio)
                                    val isFocused = focusedHeatCell?.dateLabel == cell.dateLabel
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(19.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(cellColor)
                                            .border(
                                                width = if (isFocused || cell.isToday) 1.5.dp else 0.dp,
                                                color = when {
                                                    isFocused -> colors.ink
                                                    cell.isToday -> colors.blue
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(6.dp),
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                focusedHeatCell = cell
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 6 阶多巴胺柔彩热力图例（彻底告别单调纯绿！）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "轻点色块看详情",
                        fontSize = 10.sp,
                        color = colors.inkTertiary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("少", fontSize = 9.5.sp, color = colors.inkTertiary)
                        HeatLegendSwatch(Color(0xFFE9EDF5))
                        HeatLegendSwatch(Color(0xFF93C5FD))
                        HeatLegendSwatch(Color(0xFF5EEAD4))
                        HeatLegendSwatch(Color(0xFFFB923C))
                        HeatLegendSwatch(Color(0xFFF472B6))
                        HeatLegendSwatch(Color(0xFFA78BFA))
                        Text("爆棚", fontSize = 9.5.sp, color = Color(0xFF7C3AED), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 6. 桌面小卡片工坊入口（5 款多彩尺寸可视化挑选，全安卓通用）
            DashboardCard(
                tintStart = Color(0xFFEDF5FF),
                tintEnd = Color(0xFFE7F8F0),
                borderColor = colors.blueBorder,
                paddingHorizontal = 15.dp,
                paddingVertical = 13.dp,
                modifier = Modifier.bounceClickable(pressedScale = 0.98f) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    WidgetStudioBridge.openGallery()
                },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "桌面小卡片工坊 · 5 款多彩样式",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.ink,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "竖屏萌宠杯 / 元气补水条 / 小獭养成盒 / 秒喝栏 / 补水站",
                            fontSize = 10.5.sp,
                            color = colors.inkSecondary,
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.blue)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "挑选卡片",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(9.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val chipColors = listOf(
                        colors.blueSoft to Color(0xFF2357B2),
                        colors.lavenderSoft to Color(0xFF5642C7),
                        Color(0xFFE3F0FF) to Color(0xFF2563EB),
                        colors.peachSoft to Color(0xFFC25E17),
                        colors.mintSoft to Color(0xFF15805B),
                    )
                    HydrationWidgetStyle.entries.forEachIndexed { idx, style ->
                        val (bg, fg) = chipColors[idx % chipColors.size]
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(bg)
                                .padding(vertical = 4.dp),
                        ) {
                            Text(
                                text = style.sizeBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = fg,
                            )
                        }
                    }
                }
            }

            // 7. 咕噜獭版本信息卡（开源纯净版显示离线安全标识；个人云端版支持在线检查更新与重看公告）
            DashboardCard(
                paddingHorizontal = 15.dp,
                paddingVertical = 12.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "咕噜獭 · v$appVersionName",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (remoteCapabilitiesEnabled) {
                                updateCheckMessage ?: "支持在线公告与版本更新检测"
                            } else {
                                "纯净离线开源版 · 零联网权限 · 数据仅存本机"
                            },
                            fontSize = 10.5.sp,
                            color = if (remoteCapabilitiesEnabled && updateCheckMessage != null) colors.blue else colors.inkTertiary,
                            maxLines = 1,
                        )
                    }

                    if (remoteCapabilitiesEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (hasAnnouncement) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.mintSoft)
                                        .border(1.dp, colors.mintBorder, CircleShape)
                                        .bounceClickable { onOpenAnnouncement() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "公告",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF15805B),
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.blueSoft)
                                    .border(1.dp, colors.blueBorder, CircleShape)
                                    .bounceClickable(enabled = !checkingUpdate) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCheckUpdate()
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = if (checkingUpdate) "检查中…" else "检查更新",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2357B2),
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.mintSoft)
                                .border(1.dp, colors.mintBorder, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "纯离线",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF15805B),
                            )
                        }
                    }
                }
            }
        }
    }

    // 20 枚饮水勋章抽屉（已迁移至零冲突 SmoothBottomSheet，固定标题 + 流畅滚动）
    if (showBadgesSheet) {
        SmoothBottomSheet(
            onDismiss = { showBadgesSheet = false },
            maxHeightFraction = 0.80f,
            headerContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "饮水成就勋章",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                    )
                    Text(
                        text = "已解锁 ${state.unlockedCount} / ${state.achievements.size}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.blue,
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                val badgeSofts = listOf(colors.blueSoft, colors.mintSoft, colors.peachSoft, colors.lavenderSoft)
                val badgeTints = listOf(colors.blue, colors.mint, colors.peach, colors.lavender)
                state.achievements.chunked(4).forEachIndexed { rowIdx, rowBadges ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        rowBadges.forEachIndexed { colIdx, badge ->
                            val paletteIdx = (rowIdx + colIdx) % 4
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (badge.isUnlocked) badgeSofts[paletteIdx] else colors.surfaceMuted)
                                    .clickable { focusedBadge = badge }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                            ) {
                                Icon(
                                    imageVector = AntIcons.forAchievement(badge.iconKey),
                                    contentDescription = badge.title,
                                    tint = if (badge.isUnlocked) badgeTints[paletteIdx] else colors.inkTertiary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = badge.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (badge.isUnlocked) FontWeight.Bold else FontWeight.Normal,
                                    color = if (badge.isUnlocked) colors.ink else colors.inkTertiary,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(4 - rowBadges.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    focusedBadge?.let { badge ->
        AlertDialog(
            onDismissRequest = { focusedBadge = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = colors.surface,
            title = {
                Text(badge.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.ink)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(badge.description, fontSize = 13.sp, color = colors.inkSecondary)
                    Text(
                        text = if (badge.isUnlocked) "已达成解锁" else "当前进度：${badge.currentValue} / ${badge.targetValue}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (badge.isUnlocked) colors.mint else colors.blue,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { focusedBadge = null }) {
                    Text("知道了", color = colors.blue, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

/**
 * 6 阶多彩柔光热力色阶：云雾灰 → 晴空浅蓝 → 薄荷青绿 → 元气蜜桃橙 → 樱花草莓粉 → 星耀薰衣草紫
 */
private fun rainbowHeatColor(ratio: Float): Color = when {
    ratio >= 1.45f -> Color(0xFFA78BFA) // 超额爆棚 · 星耀紫
    ratio >= 1.15f -> Color(0xFFF472B6) // 充沛补水 · 草莓粉
    ratio >= 0.95f -> Color(0xFFFB923C) // 完美达标 · 蜜桃橙
    ratio >= 0.55f -> Color(0xFF5EEAD4) // 过半加油 · 薄荷青
    ratio > 0.04f -> Color(0xFF93C5FD)  // 起步记录 · 晴空蓝
    else -> Color(0xFFE9EDF5)           // 未记录 · 云雾灰
}

@Composable
private fun HeatLegendSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(11.dp)
            .clip(RoundedCornerShape(3.5.dp))
            .background(color)
    )
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    sub: String,
    titleColor: Color,
    valueColor: Color,
    subColor: Color,
    tintStart: Color,
    tintEnd: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    DashboardCard(
        tintStart = tintStart,
        tintEnd = tintEnd,
        borderColor = borderColor,
        paddingHorizontal = 11.dp,
        paddingVertical = 12.dp,
        modifier = modifier,
    ) {
        Text(text = label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = titleColor)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = sub, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = subColor)
    }
}
