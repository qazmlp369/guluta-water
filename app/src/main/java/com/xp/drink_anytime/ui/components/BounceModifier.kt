package com.xp.drink_anytime.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.launch

private val BounceReleaseSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMedium,
)

private val BouncePressSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessHigh,
)

private class BounceScaleNode(
    var pressedScale: Float,
    var enabled: Boolean,
) : DelegatingNode(), LayoutModifierNode {

    private val scale = Animatable(1f)

    @Suppress("unused")
    private val pointerInputNode = delegate(
        SuspendingPointerInputModifierNode {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                if (!enabled) return@awaitEachGesture
                val target = pressedScale
                coroutineScope.launch { scale.animateTo(target, BouncePressSpec) }
                waitForUpOrCancellation()
                coroutineScope.launch { scale.animateTo(1f, BounceReleaseSpec) }
            }
        }
    )

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }

    fun resetIfDisabled() {
        if (!enabled && scale.value != 1f && isAttached) {
            coroutineScope.launch { scale.snapTo(1f) }
        }
    }
}

private data class BounceScaleElement(
    val pressedScale: Float,
    val enabled: Boolean,
) : ModifierNodeElement<BounceScaleNode>() {
    override fun create(): BounceScaleNode = BounceScaleNode(pressedScale, enabled)

    override fun update(node: BounceScaleNode) {
        node.pressedScale = pressedScale
        node.enabled = enabled
        node.resetIfDisabled()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "bounceScale"
        properties["pressedScale"] = pressedScale
        properties["enabled"] = enabled
    }
}

/**
 * 极简高性能苹果级弹性按压修饰符（原生 Modifier.Node 实现）：
 * - 彻底摒弃昂贵的 `Modifier.composed` 子槽表开销，0 Subcomposition、完全可跳过重组；
 * - 缩放值直接在 `placeWithLayer` 内读取 `Animatable.value`，按压与回弹全程 **0 次 Composition 重组**！
 */
fun Modifier.bounceClickable(
    pressedScale: Float = 0.93f,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this
    .then(BounceScaleElement(pressedScale = pressedScale, enabled = enabled))
    .clickable(
        interactionSource = null,
        indication = null,
        enabled = enabled,
        onClick = onClick,
    )

/**
 * 支持单击 + 长按的零重组原生 Modifier.Node Q 弹按压修饰符（用于快捷杯量：单击秒记、长按改数）。
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bounceCombinedClickable(
    pressedScale: Float = 0.93f,
    enabled: Boolean = true,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
): Modifier = this
    .then(BounceScaleElement(pressedScale = pressedScale, enabled = enabled))
    .combinedClickable(
        interactionSource = null,
        indication = null,
        enabled = enabled,
        onLongClick = onLongClick,
        onClick = onClick,
    )
