package com.xp.drink_anytime.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 柔彩四色呼吸声波条（全屏锁屏提醒视觉中心，零大圆盘）
 */
@Composable
fun MinimalPulseBars(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "pulse_bars")
    val heights = listOf(24.dp, 44.dp, 60.dp, 44.dp, 26.dp)
    val delays = listOf(0, 150, 300, 450, 600)
    val barColors = listOf(
        Color(0xFFA396FA),
        Color(0xFF639CF8),
        Color(0xFF4E8DF5),
        Color(0xFF52C49A),
        Color(0xFFF2A86B),
    )

    Row(
        modifier = modifier.height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        heights.forEachIndexed { idx, baseHeight ->
            val scale by infinite.animateFloat(
                initialValue = 0.56f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 780, delayMillis = delays[idx], easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar_scale_$idx",
            )
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(baseHeight)
                    .graphicsLayer { scaleY = scale }
                    .clip(CircleShape)
                    .background(barColors[idx])
            )
        }
    }
}

/**
 * 柔彩冰川蓝「向右滑动 · 记入 xxx ml」阻尼滑轨
 */
@Composable
fun SlideToHydrateTrack(
    label: String,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any = Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val knobSize = 46.dp
    val trackPadding = 4.dp
    val offsetX = remember(resetKey) { Animatable(0f) }
    var triggered by remember(resetKey) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(CircleShape)
            .background(colors.blueSoft)
            .padding(trackPadding)
    ) {
        val maxDragPx = with(density) { (maxWidth - knobSize).toPx().coerceAtLeast(1f) }
        val progress = (offsetX.value / maxDragPx).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(knobSize + with(density) { offsetX.value.toDp() })
                .clip(CircleShape)
                .background(colors.blue.copy(alpha = 0.14f + progress * 0.16f))
        )

        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = colors.blue,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = 24.dp)
                .alpha(1f - progress * 0.85f),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .size(knobSize)
                .shadow(8.dp, CircleShape, spotColor = colors.blue.copy(alpha = 0.35f))
                .clip(CircleShape)
                .background(colors.blue)
                .pointerInput(maxDragPx, resetKey) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (triggered) return@detectHorizontalDragGestures
                            scope.launch {
                                if (offsetX.value >= maxDragPx * 0.72f) {
                                    triggered = true
                                    offsetX.animateTo(maxDragPx, spring(dampingRatio = 0.82f, stiffness = 500f))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCompleted()
                                } else {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 420f))
                                }
                            }
                        },
                        onDragCancel = {
                            if (triggered) return@detectHorizontalDragGestures
                            scope.launch {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 420f))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (triggered) return@detectHorizontalDragGestures
                            change.consume()
                            val next = (offsetX.value + dragAmount).coerceIn(0f, maxDragPx)
                            scope.launch { offsetX.snapTo(next) }
                        },
                    )
                },
        ) {
            Icon(
                imageVector = AntIcons.ArrowRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
