package com.xp.drink_anytime.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 机械逐位纵滚 Odometer 数字翻牌组件（冷启动零开销按需激活版）：
 * - 冷启动首帧与初次数据库就位阶段直接渲染单节点静态 `Text`（0 个 `AnimatedContent` 状态机、0 假动画跳变）；
 * - 一旦用户真实喝水或撤销导致数值发生变化，立即无痕切入逐位物理弹簧纵滚翻牌动画！
 */
@Composable
fun OdometerNumber(
    value: Int,
    color: Color,
    fontSize: TextUnit = 44.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily = FontFamily.SansSerif,
    letterSpacing: TextUnit = (-1.2).sp,
    isLoaded: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val safeVal = value.coerceAtLeast(0)
    var settledBaseline by remember { mutableIntStateOf(-1) }
    var animationArmed by remember { mutableStateOf(false) }

    if (isLoaded) {
        if (settledBaseline < 0) {
            settledBaseline = safeVal
        } else if (safeVal != settledBaseline && !animationArmed) {
            animationArmed = true
        }
    }

    val textStyle = remember(color, fontSize, fontWeight, fontFamily, letterSpacing) {
        TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            fontFeatureSettings = "lnum, tnum",
        )
    }

    val text = safeVal.toString()

    if (!animationArmed) {
        Text(
            text = text,
            style = textStyle,
            modifier = modifier,
        )
        return
    }

    var previous by remember { mutableIntStateOf(settledBaseline.coerceAtLeast(0)) }
    val increasing = safeVal >= previous
    SideEffect { previous = safeVal }

    Row(modifier = modifier) {
        text.forEachIndexed { index, char ->
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    val direction = if (increasing) 1 else -1
                    val enterSpec = spring<androidx.compose.ui.unit.IntOffset>(
                        dampingRatio = 0.78f,
                        stiffness = 380f - index * 18f,
                    )
                    (slideInVertically(animationSpec = enterSpec) { h -> direction * h } + fadeIn())
                        .togetherWith(
                            slideOutVertically(animationSpec = enterSpec) { h -> -direction * h } + fadeOut()
                        )
                        .using(SizeTransform(clip = true))
                },
                label = "odometer_digit_$index",
            ) { targetChar ->
                Text(
                    text = targetChar.toString(),
                    style = textStyle,
                )
            }
        }
    }
}
