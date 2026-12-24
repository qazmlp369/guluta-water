package com.xp.drink_anytime.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.ui.home.DashboardCard
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GrowthDayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 成长型 · 喝水养成「饮水记录」卡片（严格吸收参考图 1 绘本养成质感 + 柔彩 Dashboard 秩序）：
 * - 4 个成长阶段（0-25% / 25-50% / 50-75% / 75-100%）随喝水进度自动进化高清手绘萌宠
 * - 事件驱动轻盈呼吸：喝水喂食后开心弹跳并轻晃 2 轮后自然停稳，首页静置 0 帧空转、0 后台 GPU 积压！
 * - 首次数据库就位直接静态呈现进度弧与当前阶段插画，杜绝冷启动假动画重排与闪烁。
 */
@Composable
fun MascotGrowthRecordCard(
    mascot: MascotConfig,
    todayEffectiveMl: Int,
    dailyGoalMl: Int,
    records: List<HydrationRecord>,
    weekGoalDots: List<Boolean>,
    feedImpulseKey: Int,
    isLoaded: Boolean = true,
    @Suppress("UNUSED_PARAMETER") pauseIdleAnimation: Boolean = false,
    onOpenWorkshop: () -> Unit,
    onRequestDeleteRecord: (HydrationRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.CHINA) }

    val progressFraction = (todayEffectiveMl.toFloat() / dailyGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    val percent = ((todayEffectiveMl * 100f) / dailyGoalMl.coerceAtLeast(1)).toInt()
    val stage = growthStageIndex(percent)
    val goalCups = (dailyGoalMl / 250).coerceIn(4, 16)

    var showRecordsDrawer by remember { mutableStateOf(false) }
    var justDrank by remember { mutableStateOf(false) }
    val bounceAnim = remember { Animatable(1f) }
    val bobAnim = remember { Animatable(0f) }

    LaunchedEffect(feedImpulseKey) {
        if (feedImpulseKey > 0) {
            justDrank = true
            launch {
                bounceAnim.snapTo(1.12f)
                bounceAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 260f),
                )
            }
            launch {
                repeat(2) {
                    bobAnim.animateTo(-3.2f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
                    bobAnim.animateTo(1.6f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
                }
                bobAnim.animateTo(0f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
            }
            delay(2600)
            justDrank = false
        }
    }

    var arcInitialized by remember { mutableStateOf(false) }
    val arcAnim = remember { Animatable(progressFraction) }
    LaunchedEffect(progressFraction, isLoaded) {
        if (!isLoaded) {
            arcAnim.snapTo(progressFraction)
        } else if (!arcInitialized) {
            arcAnim.snapTo(progressFraction)
            arcInitialized = true
        } else {
            arcAnim.animateTo(
                targetValue = progressFraction,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }

    // 卡片背景随萌宠工坊氛围底色微调，默认是温暖奶油清绿绘本风
    val (cardStart, cardEnd, cardBorder) = when (mascot.colorStyle) {
        MascotColorStyle.CREAM_BLUE -> Triple(Color(0xFFF6FAFF), Color(0xFFEAF3FF), colors.blueBorder)
        MascotColorStyle.MINT_LEAF -> Triple(Color(0xFFF3FBF6), Color(0xFFE2F6EB), colors.mintBorder)
        MascotColorStyle.PEACH_APRICOT -> Triple(Color(0xFFFFFAF4), Color(0xFFFFEFE0), colors.peachBorder)
        MascotColorStyle.LAVENDER_MIST -> Triple(Color(0xFFF9F7FF), Color(0xFFEEE9FF), colors.lavenderBorder)
        MascotColorStyle.MOCHI_WHITE -> Triple(Color(0xFFFFFFFF), Color(0xFFF9FAFC), colors.hairline)
        MascotColorStyle.RAINBOW_BY_DRINK -> Triple(Color(0xFFFDFCF6), Color(0xFFF1F7E9), Color(0xFFD5E6C3))
    }

    DashboardCard(
        tintStart = cardStart,
        tintEnd = cardEnd,
        borderColor = cardBorder,
        paddingHorizontal = 15.dp,
        paddingVertical = 14.dp,
        modifier = modifier,
    ) {
        // 1. 顶部栏：饮水记录 + 今日已喝 X 杯 > + 换伙伴
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AntIcons.Chart,
                    contentDescription = null,
                    tint = Color(0xFF567A44),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "饮水记录",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFE4F2D7))
                        .bounceClickable { onOpenWorkshop() }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${mascot.displayName} ▾",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF476B36),
                    )
                }
            }

            Text(
                text = "今日已喝 ${records.size} 杯 ${if (showRecordsDrawer) "▴" else ">"}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4B6B3B),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showRecordsDrawer = !showRecordsDrawer
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. 绘本成长主舞台（小草坡 + 半圆弧成长环 + 左侧气泡 + 居中手绘小动物 + 右侧目标杯数）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            // 草坡 + 小雏菊 + 半圆弧进度光环（使用 drawWithCache 预缓存路径与渐变，零每帧对象分配）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val hill = Path().apply {
                            moveTo(0f, h * 0.86f)
                            quadraticTo(w * 0.5f, h * 0.64f, w, h * 0.86f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        val hillBrush = Brush.verticalGradient(
                            listOf(Color(0xFFD5ECBA), Color(0xFFE7F5D6)),
                            startY = h * 0.68f,
                            endY = h,
                        )
                        val flowerLeft = Offset(w * 0.20f, h * 0.86f)
                        val flowerRight = Offset(w * 0.80f, h * 0.84f)
                        val flowerOuterR = 4.5.dp.toPx()
                        val flowerInnerR = 2.dp.toPx()

                        val arcSize = 136.dp.toPx()
                        val arcTopLeft = Offset((w - arcSize) / 2f, h * 0.14f)
                        val arcDim = Size(arcSize, arcSize)
                        val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        val arcBrush = Brush.horizontalGradient(
                            listOf(Color(0xFFC5E578), Color(0xFF7BC468), Color(0xFF4FB27E))
                        )

                        onDrawBehind {
                            drawPath(path = hill, brush = hillBrush)
                            drawCircle(Color.White, radius = flowerOuterR, center = flowerLeft)
                            drawCircle(Color(0xFFF6C64C), radius = flowerInnerR, center = flowerLeft)
                            drawCircle(Color.White, radius = flowerOuterR, center = flowerRight)
                            drawCircle(Color(0xFFF6C64C), radius = flowerInnerR, center = flowerRight)

                            drawArc(
                                color = Color(0x1C659A46),
                                startAngle = 195f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcDim,
                                style = stroke,
                            )
                            drawArc(
                                brush = arcBrush,
                                startAngle = 195f,
                                sweepAngle = (150f * arcAnim.value).coerceAtLeast(10f),
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcDim,
                                style = stroke,
                            )
                        }
                    },
            )

            // 左侧手绘温暖对话气泡
            val speech = growthStageSpeech(stage, justDrank, mascot.displayName)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 2.dp)
                    .width(108.dp)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                    .background(Color(0xFFFFFCEB))
                    .border(1.dp, Color(0xFFE6DEBD), RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                    .padding(horizontal = 9.dp, vertical = 8.dp),
            ) {
                Text(
                    text = speech,
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF474E3D),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 右侧「目标 X 杯」小旗徽章
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.78f))
                    .border(1.dp, Color(0xFFE4EDDA), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = AntIcons.Trophy,
                    contentDescription = null,
                    tint = Color(0xFF75B559),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = "目标", fontSize = 10.sp, color = colors.inkTertiary)
                Text(
                    text = "$goalCups 杯",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF3E5930),
                )
            }

            // 居中高清手绘成长萌宠（所有喂食回弹与轻晃位移全部推迟到 graphicsLayer GPU 层，0 Layout 重排，静置 0 帧空转！）
            val targetStageRes = mascotStageDrawable(mascot.species, stage)
            var stageAnimArmed by remember { mutableStateOf(false) }
            var settledStageRes by remember { mutableIntStateOf(0) }
            if (isLoaded) {
                if (settledStageRes == 0) {
                    settledStageRes = targetStageRes
                } else if (targetStageRes != settledStageRes && !stageAnimArmed) {
                    stageAnimArmed = true
                }
            }
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .graphicsLayer {
                        translationY = bobAnim.value * density
                        scaleX = bounceAnim.value
                        scaleY = bounceAnim.value
                    }
                    .bounceClickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenWorkshop()
                    },
            ) {
                if (stageAnimArmed) {
                    AnimatedContent(
                        targetState = targetStageRes,
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(initialScale = 0.88f)) togetherWith fadeOut(tween(180)) },
                        label = "petStageArt",
                    ) { resId ->
                        AsyncStickerImage(
                            drawableRes = resId,
                            contentDescription = mascot.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(126.dp),
                        )
                    }
                } else {
                    AsyncStickerImage(
                        drawableRes = targetStageRes,
                        contentDescription = mascot.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(126.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. 四阶段成长进化预览条（直观呈现 0-25% → 25-50% → 50-75% → 75-100%）
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            (0..3).forEach { sIdx ->
                val isCurrent = sIdx == stage
                val isReached = sIdx <= stage
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isCurrent) Color.White else Color.White.copy(alpha = 0.56f)
                        )
                        .border(
                            width = if (isCurrent) 1.4.dp else 0.8.dp,
                            color = if (isCurrent) Color(0xFF7AC05F) else Color(0x160F172A),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .padding(vertical = 6.dp, horizontal = 3.dp),
                ) {
                    AsyncStickerImage(
                        drawableRes = mascotStageDrawable(mascot.species, sIdx),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(34.dp)
                            .alpha(if (isReached) 1f else 0.42f),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = growthStageRangeLabel(sIdx),
                        fontSize = 9.5.sp,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isCurrent) Color(0xFF3E6C2E) else colors.inkTertiary,
                    )
                    Text(
                        text = growthStageTitle(sIdx),
                        fontSize = 8.5.sp,
                        color = if (isCurrent) Color(0xFF537B42) else colors.inkTertiary.copy(alpha = 0.8f),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. 周一至周日柔和打卡打勾条（呼应参考图 1 底条）
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.82f))
                .border(0.8.dp, Color(0x120F172A), RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            GrowthDayLabels.forEachIndexed { idx, label ->
                val done = weekGoalDots.getOrElse(idx) { false }
                val isToday = idx == weekGoalDots.lastIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isToday) "今日" else "周$label",
                        fontSize = 9.5.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isToday) Color(0xFF476B36) else colors.inkTertiary,
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (done) Color(0xFF9ED172) else Color.Transparent)
                            .border(
                                width = 1.5.dp,
                                color = when {
                                    done -> Color(0xFF9ED172)
                                    isToday -> colors.blue
                                    else -> Color(0xFFD5DCE4)
                                },
                                shape = CircleShape,
                            ),
                    ) {
                        if (done) {
                            Icon(
                                imageVector = AntIcons.CheckPlain,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }

        // 5. 展开后的今日饮水流水（点「今日已喝 X 杯 >」即可查看/撤销）
        AnimatedVisibility(visible = showRecordsDrawer) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .border(0.8.dp, colors.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (records.isEmpty()) {
                    Text(
                        text = "今天还没有饮水记录，快去上面喝第一杯吧~",
                        fontSize = 12.sp,
                        color = colors.inkTertiary,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    records.forEachIndexed { idx, rec ->
                        if (idx > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.hairline,
                                modifier = Modifier.padding(vertical = 7.dp),
                            )
                        }
                        val drinkTint = colors.drinkColor(rec.drinkType)
                        val drinkSoft = colors.drinkSoft(rec.drinkType)
                        val drinkTxt = colors.drinkText(rec.drinkType)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onRequestDeleteRecord(rec) }
                                .padding(vertical = 2.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(drinkTint)
                                )
                                Spacer(modifier = Modifier.width(9.dp))
                                Column {
                                    Text(
                                        text = rec.drinkType.displayName,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = "${timeFmt.format(Date(rec.timestamp))}${if (rec.rawAmountMl != rec.effectiveAmountMl) " · 实饮 ${rec.rawAmountMl}ml" else ""}",
                                        fontSize = 10.5.sp,
                                        color = colors.inkTertiary,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(drinkSoft)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "+${rec.effectiveAmountMl} ml",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = drinkTxt,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "撤销",
                                    fontSize = 11.sp,
                                    color = colors.inkTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
