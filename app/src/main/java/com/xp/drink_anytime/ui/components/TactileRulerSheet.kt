package com.xp.drink_anytime.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 胶片刻度尺 + 直接数字键盘输入底部抽屉（已迁移至零冲突 SmoothBottomSheet）：
 * - 弹键盘输入目标与体重时丝滑上推、绝不抖动跳动；
 * - 刻度尺横向拖拽与抽屉把手纵向拖拽完全解耦。
 */
@Composable
fun TactileRulerSheet(
    title: String,
    subtitle: String,
    initialValue: Int,
    minValue: Int,
    maxValue: Int,
    stepValue: Int,
    majorInterval: Int,
    confirmLabel: (Int) -> String,
    secondaryLabel: ((Int) -> String)? = null,
    onSecondaryConfirm: ((Int) -> Unit)? = null,
    quickPresets: List<Int> = emptyList(),
    showStepButtons: Boolean = false,
    weightKg: Int? = null,
    onApplyWeightRecommendation: ((Int) -> Unit)? = null,
    onConfirmWithWeight: ((goalMl: Int, weightKg: Int) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current

    var currentValue by remember(initialValue) { mutableIntStateOf(initialValue.coerceIn(minValue, maxValue)) }
    var valueInputText by remember(initialValue) { mutableStateOf(initialValue.coerceIn(minValue, maxValue).toString()) }

    var currentWeight by remember(weightKg) { mutableIntStateOf((weightKg ?: 60).coerceIn(30, 220)) }
    var weightInputText by remember(weightKg) { mutableStateOf((weightKg ?: 60).coerceIn(30, 220).toString()) }

    var dragResidualPx by remember { mutableFloatStateOf(0f) }
    val tickSpacingPx = with(LocalDensity.current) { 10.dp.toPx() }

    fun syncValue(newVal: Int) {
        val safe = newVal.coerceIn(minValue, maxValue)
        currentValue = safe
        valueInputText = safe.toString()
    }

    fun applyWeight(kg: Int) {
        val safeKg = kg.coerceIn(30, 220)
        currentWeight = safeKg
        val rec = (((safeKg * 33) / 50) * 50).coerceIn(minValue, maxValue)
        syncValue(rec)
    }

    SmoothBottomSheet(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f,
        headerContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = colors.inkTertiary,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted)
                        .clickable { onDismiss() },
                ) {
                    Icon(
                        imageVector = AntIcons.Close,
                        contentDescription = "关闭",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            // 可直接点击键盘输入的主数值显示框
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showStepButtons) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.blueSoft)
                                .border(1.dp, colors.blueBorder, RoundedCornerShape(12.dp))
                                .bounceClickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    syncValue(currentValue - stepValue)
                                },
                        ) {
                            Text(
                                text = "−",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.blue,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.blueCardStart)
                            .border(1.2.dp, colors.blueBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        BasicTextField(
                            value = valueInputText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                valueInputText = digits
                                digits.toIntOrNull()?.let { parsed ->
                                    if (parsed in minValue..maxValue) {
                                        currentValue = parsed
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                                letterSpacing = (-1.2).sp,
                                fontFeatureSettings = "tnum",
                            ),
                            cursorBrush = SolidColor(colors.blue),
                            modifier = Modifier.width(120.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "ml",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.blue,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    if (showStepButtons) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.blueSoft)
                                .border(1.dp, colors.blueBorder, RoundedCornerShape(12.dp))
                                .bounceClickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    syncValue(currentValue + stepValue)
                                },
                        ) {
                            Text(
                                text = "+",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.blue,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "点上方数字可直接键盘输入（$minValue–$maxValue ml），或左右滑动微调",
                    fontSize = 10.5.sp,
                    color = colors.inkTertiary,
                )
            }

            Spacer(Modifier.height(14.dp))

            // 胶片刻度尺轨道
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceMuted.copy(alpha = 0.65f))
                    .pointerInput(minValue, maxValue, stepValue) {
                        detectHorizontalDragGestures(
                            onDragEnd = { dragResidualPx = 0f },
                            onDragCancel = { dragResidualPx = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragResidualPx += dragAmount
                                val stepsMoved = (-dragResidualPx / tickSpacingPx).toInt()
                                if (stepsMoved != 0) {
                                    dragResidualPx += stepsMoved * tickSpacingPx
                                    val next = (currentValue + stepsMoved * stepValue).coerceIn(minValue, maxValue)
                                    if (next != currentValue) {
                                        syncValue(next)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(68.dp)) {
                    val centerX = size.width / 2f
                    val baseY = size.height - 14.dp.toPx()
                    val halfTicks = (size.width / tickSpacingPx / 2f).roundToInt() + 2

                    for (i in -halfTicks..halfTicks) {
                        val tickVal = currentValue + i * stepValue
                        if (tickVal < minValue || tickVal > maxValue) continue
                        val x = centerX + i * tickSpacingPx
                        val isMajor = tickVal % majorInterval == 0
                        val tickHeight = if (isMajor) 26.dp.toPx() else 14.dp.toPx()
                        val distRatio = (abs(i) / halfTicks.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val alpha = (1f - distRatio * 0.72f).coerceIn(0.15f, 1f)

                        drawLine(
                            color = colors.ink.copy(alpha = if (isMajor) 0.45f * alpha else 0.18f * alpha),
                            start = Offset(x, baseY),
                            end = Offset(x, baseY - tickHeight),
                            strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    drawLine(
                        color = colors.blue,
                        start = Offset(centerX, baseY + 4.dp.toPx()),
                        end = Offset(centerX, 12.dp.toPx()),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // 小口/常用快选胶囊（锁屏免键盘单手 1 秒切换）
            if (quickPresets.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickPresets.chunked(3).forEach { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowItems.forEach { preset ->
                                val active = currentValue == preset
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.blueSoft else colors.surfaceMuted.copy(alpha = 0.72f))
                                        .border(
                                            width = if (active) 1.3.dp else 0.8.dp,
                                            color = if (active) colors.blue.copy(alpha = 0.48f) else colors.hairline,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .bounceClickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            syncValue(preset)
                                        }
                                        .padding(vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "$preset ml",
                                        fontSize = 12.5.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) colors.blue else colors.inkSecondary,
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 体重科学推荐区（支持 30–220kg 直接键盘输入）
            if (weightKg != null && (onApplyWeightRecommendation != null || onConfirmWithWeight != null)) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.mintCardStart)
                        .border(1.dp, colors.mintBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "按体重科学推荐目标",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF155E44),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "直接输入体重（30–220kg）按 33ml/kg 推算",
                            fontSize = 10.5.sp,
                            color = Color(0xFF3E7B64),
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SmallStepButton("−") {
                            val nextKg = (currentWeight - 5).coerceAtLeast(30)
                            weightInputText = nextKg.toString()
                            applyWeight(nextKg)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .border(1.dp, colors.mintBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            BasicTextField(
                                value = weightInputText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    weightInputText = digits
                                    digits.toIntOrNull()?.let { kg ->
                                        if (kg in 30..220) {
                                            applyWeight(kg)
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                ),
                                cursorBrush = SolidColor(colors.mint),
                                modifier = Modifier.width(34.dp),
                            )
                            Text(
                                text = "kg",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.mint,
                            )
                        }
                        SmallStepButton("+") {
                            val nextKg = (currentWeight + 5).coerceAtMost(220)
                            weightInputText = nextKg.toString()
                            applyWeight(nextKg)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            val finalValue = (valueInputText.toIntOrNull() ?: currentValue).coerceIn(minValue, maxValue)

            if (secondaryLabel != null && onSecondaryConfirm != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceMuted)
                            .bounceClickable { onSecondaryConfirm(finalValue) }
                    ) {
                        Text(
                            text = secondaryLabel(finalValue),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkSecondary,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.blue)
                            .bounceClickable { onConfirm(finalValue) }
                    ) {
                        Text(
                            text = confirmLabel(finalValue),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.blue)
                        .bounceClickable {
                            val finalWeight = (weightInputText.toIntOrNull() ?: currentWeight).coerceIn(30, 220)
                            if (weightKg != null && onConfirmWithWeight != null) {
                                onConfirmWithWeight(finalValue, finalWeight)
                            } else {
                                if (weightKg != null && onApplyWeightRecommendation != null && finalWeight != weightKg) {
                                    onApplyWeightRecommendation(finalWeight)
                                }
                                onConfirm(finalValue)
                            }
                        }
                ) {
                    Text(
                        text = confirmLabel(finalValue),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SmallStepButton(symbol: String, onClick: () -> Unit) {
    val colors = ClearWaterThemeTokens.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, colors.mintBorder, RoundedCornerShape(8.dp))
            .bounceClickable(onClick = onClick)
    ) {
        Text(text = symbol, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.mint)
    }
}
