package com.xp.drink_anytime.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens

data class UndoToastData(
    val id: Long,
    val recordId: Long,
    val drinkType: DrinkType,
    val title: String,
    val subtitle: String,
)

@Composable
fun TopUndoToast(
    data: UndoToastData?,
    onUndo: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(1f) }

    LaunchedEffect(data?.id) {
        if (data != null) {
            progress.snapTo(1f)
            progress.animateTo(0f, animationSpec = tween(durationMillis = 4000, easing = LinearEasing))
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = data != null,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
            initialOffsetY = { -it - 40 },
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            animationSpec = tween(220),
            targetOffsetY = { -it - 40 },
        ) + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        if (data != null) {
            val shape = RoundedCornerShape(18.dp)
            val tint = colors.drinkColor(data.drinkType)
            val tintSoft = colors.drinkSoft(data.drinkType)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 14.dp,
                        shape = shape,
                        ambientColor = colors.ink.copy(alpha = 0.10f),
                        spotColor = colors.ink.copy(alpha = 0.12f),
                    )
                    .clip(shape)
                    .background(colors.surface.copy(alpha = 0.98f))
                    .border(0.8.dp, tint.copy(alpha = 0.20f), shape)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tintSoft),
                        ) {
                            Icon(
                                imageVector = AntIcons.forDrink(data.drinkType),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = data.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = data.subtitle,
                                fontSize = 11.sp,
                                color = colors.inkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(tintSoft)
                            .bounceClickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUndo(data.recordId)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "撤销",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.drinkText(data.drinkType),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(tint.copy(alpha = 0.78f))
                )
            }
        }
    }
}
