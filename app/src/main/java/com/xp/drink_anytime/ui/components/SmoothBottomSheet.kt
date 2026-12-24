package com.xp.drink_anytime.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import kotlinx.coroutines.launch

private val SmoothSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * 零嵌套滚动冲突、GPU 弹簧驱动的苹果级底部抽屉：
 *
 * 根除 Material3 `ModalBottomSheet` 在高内容 + `verticalScroll` + 自定义屏幕密度下
 * 向上滑动时产生的 AnchoredDraggable 嵌套滚动回弹死循环跳动与掉帧问题：
 * 1. 全程在 `graphicsLayer` GPU 层执行入场/退场与拖动位移，0 布局重排；
 * 2. 下滑关闭手势严格限定在顶部把手区，与中间 `verticalScroll` 滚动区彻底解耦；
 * 3. 透传主窗口 `LocalDensity`，确保独立 Dialog 窗口内字号/比例与主界面 100% 一致；
 * 4. 原生支持 `imePadding()`，键盘弹出丝滑上推不抖动。
 */
@Composable
fun SmoothBottomSheet(
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.88f,
    containerColor: Color = ClearWaterThemeTokens.colors.surface,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hostDensity = LocalDensity.current
    val hostColors = ClearWaterThemeTokens.colors
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val scope = rememberCoroutineScope()

    val windowHeightDp = remember(windowHeightPx, hostDensity) {
        if (windowHeightPx > 0) with(hostDensity) { windowHeightPx.toDp() } else 760.dp
    }
    val maxSheetHeight = (windowHeightDp * maxHeightFraction).coerceAtLeast(260.dp)
    val initialSlidePx = remember(hostDensity) { with(hostDensity) { 420.dp.toPx() } }
    val dismissThresholdPx = remember(hostDensity) { with(hostDensity) { 96.dp.toPx() } }

    val scrimAlpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(initialSlidePx) }
    var dismissing by remember { mutableStateOf(false) }

    fun animateDismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            launch { scrimAlpha.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) }
            offsetY.animateTo(initialSlidePx, tween(190, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        launch { scrimAlpha.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    Dialog(
        onDismissRequest = { animateDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        CompositionLocalProvider(LocalDensity provides hostDensity) {
            BackHandler(enabled = !dismissing) { animateDismiss() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // 半透明背景遮罩（仅在 GPU graphicsLayer 修改 alpha，0 重组）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha.value * 0.42f }
                        .background(Color(0xFF0F172A))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { animateDismiss() },
                )

                // 抽屉主体（仅在 GPU graphicsLayer 驱动位移，宽屏/横屏限宽居中不拉伸成横幅）
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight)
                        .graphicsLayer { translationY = offsetY.value.coerceAtLeast(0f) }
                        .clip(SmoothSheetShape)
                        .background(containerColor)
                        .navigationBarsPadding(),
                ) {
                    // 仅顶部把手及可选固定标题区响应下滑关闭手势，与下方滚动完全隔离
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val next = (offsetY.value + dragAmount).coerceAtLeast(0f)
                                        scope.launch { offsetY.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        if (offsetY.value > dismissThresholdPx) {
                                            animateDismiss()
                                        } else {
                                            scope.launch {
                                                offsetY.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = Spring.StiffnessMedium,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                        }
                                    },
                                )
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 6.dp)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(hostColors.ink.copy(alpha = 0.16f)),
                        )
                        if (headerContent != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                content = headerContent,
                            )
                        }
                    }

                    // 中间主体内容（外层可按需自行包 verticalScroll，永不与抽屉手势打架）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        content = content,
                    )

                    // 可选底部常驻操作区（固定贴底，随时可点）
                    if (bottomBar != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            bottomBar()
                        }
                    }
                }
            }
        }
    }
}
