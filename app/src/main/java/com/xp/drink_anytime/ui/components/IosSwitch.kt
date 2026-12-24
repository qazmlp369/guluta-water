package com.xp.drink_anytime.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = ClearWaterThemeTokens.colors.blue,
) {
    val haptic = LocalHapticFeedback.current

    val trackColorState = animateColorAsState(
        targetValue = if (checked) activeColor else Color(0xFFDCE2EC),
        animationSpec = tween(220),
        label = "ios_switch_track",
    )
    val knobOffsetState = animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "ios_switch_knob",
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .width(44.dp)
            .height(26.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(trackColorState.value) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffsetState.value.roundToPx(), 0) }
                .size(20.dp)
                .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.14f))
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
