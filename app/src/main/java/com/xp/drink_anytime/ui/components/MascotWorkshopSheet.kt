package com.xp.drink_anytime.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens

private val PreviewCardGradient = Brush.linearGradient(
    listOf(Color(0xFFFDFCF5), Color(0xFFEFF8E5))
)

/**
 * 「绘本萌宠养成工坊」底部抽屉（已重构至 SmoothBottomSheet）：
 * - 顶栏固定 + 底部「领养并应用」常驻固定 + 中间丝滑独立滚动区，彻底杜绝往上滑卡顿与循环上下跳动！
 * - 6 款高精度手绘萌宠全部拥有独立 4 阶段进化形态。
 */
@Composable
fun MascotWorkshopSheet(
    initialConfig: MascotConfig,
    onDismiss: () -> Unit,
    onSave: (MascotSpecies, MascotColorStyle, String) -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current

    var species by remember { mutableStateOf(initialConfig.species) }
    var colorStyle by remember { mutableStateOf(initialConfig.colorStyle) }
    var nickname by remember { mutableStateOf(initialConfig.nickname) }

    SmoothBottomSheet(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f,
        headerContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "领养你的喝水小伙伴",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "每喝一杯水，小伙伴都会变得更健康、更开心！",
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
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface),
            ) {
                HorizontalDivider(thickness = 0.6.dp, color = colors.hairline)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.blue)
                        .bounceClickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSave(species, colorStyle, nickname)
                        },
                ) {
                    Text(
                        text = "领养并应用",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        },
    ) {
        // 中间内容区独立滚动，绝不与外层抽屉争抢滑动事件
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // 1. 当前选中萌宠 4 阶段实时成长预览条
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PreviewCardGradient)
                    .border(1.dp, Color(0xFFD5E6C3), RoundedCornerShape(20.dp))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
            ) {
                (0..3).forEach { stageIdx ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AsyncStickerImage(
                            drawableRes = mascotStageDrawable(species, stageIdx),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(54.dp),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = growthStageRangeLabel(stageIdx),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4B6D38),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. 6 款手绘萌宠自由选（2 行 × 3 列）
            Text(
                text = "选择养成主角",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            MascotSpecies.entries.chunked(3).forEach { rowSpecies ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    rowSpecies.forEach { item ->
                        val active = species == item
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) colors.mintCardStart else Color(0xFFF6F8FC))
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) colors.mint else colors.hairline,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .bounceClickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    species = item
                                }
                                .padding(vertical = 9.dp, horizontal = 6.dp),
                        ) {
                            AsyncStickerImage(
                                drawableRes = mascotThumbnailDrawable(item),
                                contentDescription = item.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(50.dp),
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = item.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color(0xFF15805B) else colors.ink,
                            )
                            Text(
                                text = item.tagline,
                                fontSize = 9.sp,
                                color = colors.inkTertiary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. 养成卡片氛围底色
            Text(
                text = "养成卡片氛围底色",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            MascotColorStyle.entries.chunked(3).forEach { rowStyles ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    rowStyles.forEach { style ->
                        val active = colorStyle == style
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.blueSoft else Color(0xFFF6F8FC))
                                .border(
                                    width = if (active) 1.4.dp else 1.dp,
                                    color = if (active) colors.blue else colors.hairline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .bounceClickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    colorStyle = style
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            MoodSwatchDot(style)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = style.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (active) Color(0xFF2563EB) else colors.inkSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. 专属昵称
            Text(
                text = "小伙伴昵称（可选）",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF5F7FB))
                    .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                if (nickname.isEmpty()) {
                    Text(
                        text = "默认叫「${species.defaultNickname}」，可输入自定义昵称...",
                        fontSize = 13.sp,
                        color = colors.inkTertiary,
                    )
                }
                BasicTextField(
                    value = nickname,
                    onValueChange = { if (it.length <= 10) nickname = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    ),
                    cursorBrush = SolidColor(colors.blue),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MoodSwatchDot(style: MascotColorStyle) {
    val color = when (style) {
        MascotColorStyle.RAINBOW_BY_DRINK -> Color(0xFFA9D97A)
        MascotColorStyle.CREAM_BLUE -> Color(0xFF7EB4FA)
        MascotColorStyle.MINT_LEAF -> Color(0xFF68CFA9)
        MascotColorStyle.PEACH_APRICOT -> Color(0xFFF5AE72)
        MascotColorStyle.LAVENDER_MIST -> Color(0xFFA698FA)
        MascotColorStyle.MOCHI_WHITE -> Color(0xFFFDFBF7)
    }
    Box(
        modifier = Modifier
            .size(13.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.8.dp, Color(0x220F172A), CircleShape)
    )
}
