package com.xp.drink_anytime.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.xp.drink_anytime.R
import com.xp.drink_anytime.reminder.DeviceRomAdapter
import com.xp.drink_anytime.reminder.DeviceRomFamily
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.widget.HydrationWidgetStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class WidgetGuideRequest(
    val style: HydrationWidgetStyle,
    val needXiaomiPermission: Boolean,
)

/**
 * 桌面卡片工坊与柔彩权限弹窗全局轻量事件桥：
 * 让桌面长按图标快捷方式（MainActivity）与 App 内任意按钮都能零耦合拉起统一高颜值 Compose UI。
 */
object WidgetStudioBridge {
    private val _showGallery = MutableStateFlow(false)
    val showGallery: StateFlow<Boolean> = _showGallery.asStateFlow()

    private val _pendingGuide = MutableStateFlow<WidgetGuideRequest?>(null)
    val pendingGuide: StateFlow<WidgetGuideRequest?> = _pendingGuide.asStateFlow()

    private val _homeNavigationTick = MutableStateFlow(0L)
    val homeNavigationTick: StateFlow<Long> = _homeNavigationTick.asStateFlow()

    fun openGallery() {
        _showGallery.value = true
    }

    fun closeGallery() {
        _showGallery.value = false
    }

    fun showGuide(style: HydrationWidgetStyle, needXiaomiPermission: Boolean) {
        _pendingGuide.value = WidgetGuideRequest(style, needXiaomiPermission)
    }

    fun dismissGuide() {
        _pendingGuide.value = null
    }

    fun navigateToHome() {
        _homeNavigationTick.value = System.nanoTime()
    }
}

/**
 * 「桌面小卡片工坊」苹果级弹簧抽屉：
 * 直观可视化预览全部 5 款多彩小卡片（4×2 / 4×1 / 2×2 / 2×1 / 1×2），点哪款一键添至桌面！
 */
@Composable
fun WidgetGallerySheet(
    onPickStyle: (HydrationWidgetStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val rom = remember { DeviceRomAdapter.currentRom() }

    SmoothBottomSheet(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f,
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
                        text = "桌面小卡片工坊",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "5 款多彩尺寸 · 桌面点一下秒记喝水，支持全安卓机型",
                        fontSize = 11.5.sp,
                        color = colors.inkSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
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
            verticalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            HydrationWidgetStyle.entries.forEach { style ->
                WidgetStylePreviewRow(
                    style = style,
                    onAddClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPickStyle(style)
                    },
                )
            }

            // 底部贴心全安卓品牌手势小贴士
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF4F7FC))
                    .border(1.dp, Color(0xFFE1EAF7), RoundedCornerShape(16.dp))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "💡 ${rom.brandDisplayName} 桌面手动添加路径",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2357B2),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = rom.manualWidgetPath,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun WidgetStylePreviewRow(
    style: HydrationWidgetStyle,
    onAddClick: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val (bgStart, bgEnd, borderCol, accentCol) = when (style) {
        HydrationWidgetStyle.LARGE_4X2 -> QuadColors(
            Color(0xFFEDF5FF), Color(0xFFE3F8EE), Color(0xFFC2DAFD), colors.blue,
        )
        HydrationWidgetStyle.BAR_4X1 -> QuadColors(
            Color(0xFFF8F5FF), Color(0xFFE5DDFF), Color(0xFFD0C4FE), colors.lavender,
        )
        HydrationWidgetStyle.COMPACT_2X2 -> QuadColors(
            Color(0xFFF2F8FF), Color(0xFFD9EBFF), Color(0xFFC2DAFD), Color(0xFF2E6EE5),
        )
        HydrationWidgetStyle.PILL_2X1 -> QuadColors(
            Color(0xFFFFF9F2), Color(0xFFFFE7D1), Color(0xFFFAD0AB), colors.peach,
        )
        HydrationWidgetStyle.VERTICAL_1X2 -> QuadColors(
            Color(0xFFF1FBF6), Color(0xFFD6F3E4), Color(0xFFB3E8D1), colors.mint,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            .border(1.1.dp, borderCol, RoundedCornerShape(20.dp))
            .bounceClickable(pressedScale = 0.98f, onClick = onAddClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
    ) {
        // 左侧迷你比例示意卡片
        MiniWidgetThumbnail(style = style, accent = accentCol)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = style.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .border(0.8.dp, borderCol, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = style.sizeBadge,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentCol,
                    )
                }
            }
            Text(
                text = style.subtitle,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = colors.inkSecondary,
                maxLines = 2,
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(accentCol)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = "添加",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun MiniWidgetThumbnail(
    style: HydrationWidgetStyle,
    accent: Color,
) {
    val (w, h) = when (style) {
        HydrationWidgetStyle.LARGE_4X2 -> 68.dp to 46.dp
        HydrationWidgetStyle.BAR_4X1 -> 68.dp to 28.dp
        HydrationWidgetStyle.COMPACT_2X2 -> 48.dp to 48.dp
        HydrationWidgetStyle.PILL_2X1 -> 58.dp to 28.dp
        HydrationWidgetStyle.VERTICAL_1X2 -> 34.dp to 54.dp
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = 68.dp, height = 54.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = w, height = h)
                .clip(RoundedCornerShape(11.dp))
                .background(Color.White.copy(alpha = 0.92f))
                .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(11.dp))
                .padding(4.dp),
        ) {
            when (style) {
                HydrationWidgetStyle.VERTICAL_1X2 -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        AsyncStickerImage(
                            drawableRes = R.drawable.pet_otter_4,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                }
                HydrationWidgetStyle.PILL_2X1,
                HydrationWidgetStyle.BAR_4X1,
                -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        AsyncStickerImage(
                            drawableRes = R.drawable.pet_otter_4,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(if (style == HydrationWidgetStyle.BAR_4X1) 24.dp else 18.dp)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                }
                else -> {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            AsyncStickerImage(
                                drawableRes = R.drawable.pet_otter_4,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(if (style == HydrationWidgetStyle.LARGE_4X2) 26.dp else 16.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.45f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(if (style == HydrationWidgetStyle.LARGE_4X2) 18.dp else 12.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.25f)),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                }
            }
        }
    }
}

private data class QuadColors(
    val start: Color,
    val end: Color,
    val border: Color,
    val accent: Color,
)

/**
 * 柔彩绘本风「添加桌面卡片指引」弹窗（全面替代生硬原生 AlertDialog，与「小獭来信」统一视觉语言）：
 * - 冰蓝薄荷暖杏渐变顶栏 + 手绘摇晃小水獭；
 * - 分步柔和卡片清晰说明「一键开权限直添」与「当前品牌手机免权限手势添加」。
 */
@Composable
fun WidgetPermissionGuideDialog(
    request: WidgetGuideRequest,
    onOpenPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ClearWaterThemeTokens.colors
    val rom = remember { DeviceRomAdapter.currentRom() }
    val enterAnim = remember(request) { Animatable(0f) }
    val waveAnim = remember(request) { Animatable(0f) }

    LaunchedEffect(request) {
        launch {
            enterAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            )
        }
        launch {
            waveAnim.animateTo(-7f, tween(120))
            waveAnim.animateTo(7f, tween(140))
            waveAnim.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
        }
    }

    BackHandler(onBack = onDismiss)

    val cardShape = remember { RoundedCornerShape(28.dp) }
    val headerBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFE6F3FF), Color(0xFFECFBF4), Color(0xFFFFF5EC)),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val a = 0.42f * enterAnim.value.coerceIn(0f, 1f)
                if (a > 0.002f) drawRect(Color(0xFF0F172A).copy(alpha = a))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 352.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = enterAnim.value.coerceIn(0f, 1.06f)
                    val sc = lerp(0.88f, 1f, p)
                    scaleX = sc
                    scaleY = sc
                    alpha = p.coerceIn(0f, 1f)
                }
                .clip(cardShape)
                .background(Color(0xFFFCFDFF))
                .border(1.2.dp, Color.White, cardShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            // 1. 绘本柔彩渐变顶栏 + 小水獭打招呼
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.86f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AntIcons.Close,
                        contentDescription = "关闭",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 44.dp, top = 18.dp, bottom = 16.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                            .border(1.dp, colors.blueBorder.copy(alpha = 0.65f), CircleShape)
                            .graphicsLayer { rotationZ = waveAnim.value },
                    ) {
                        AsyncStickerImage(
                            drawableRes = R.drawable.pet_otter_4,
                            contentDescription = "咕噜獭提示",
                            modifier = Modifier.size(46.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${request.style.sizeBadge} 桌面小卡片",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.blue,
                            )
                        }
                        Text(
                            text = "把「${request.style.title}」放上桌面",
                            fontSize = 15.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.ink,
                        )
                    }
                }
            }

            // 2. 分步柔彩卡片说明区
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                if (request.needXiaomiPermission) {
                    GuideStepBox(
                        badge = "方式 1 · 推荐",
                        title = "开启权限后 1 秒直添到桌面",
                        body = if (rom == DeviceRomFamily.XIAOMI_HYPEROS) {
                            "点下方「前往开启权限」勾选「桌面快捷方式」（建议顺便打开「锁屏显示」与「后台弹出界面」），回来点一下就能秒落桌。"
                        } else {
                            "点下方「前往开启权限」允许添加桌面快捷方式后，即可在 App 内一键将卡片放到桌面。"
                        },
                        bgColor = Color(0xFFF1F7FF),
                        borderColor = colors.blueBorder,
                        accentColor = Color(0xFF2357B2),
                    )
                }

                GuideStepBox(
                    badge = if (request.needXiaomiPermission) "方式 2 · 免开权限" else "${rom.brandDisplayName} 添加方法",
                    title = "在桌面手动拖出任意尺寸卡片",
                    body = rom.manualWidgetPath,
                    bgColor = Color(0xFFF2FBF6),
                    borderColor = colors.mintBorder,
                    accentColor = Color(0xFF15805B),
                )

                Spacer(modifier = Modifier.height(2.dp))

                // 3. 饱满渐变胶囊主按钮
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(colors.blue, Color(0xFF2E6EE5))),
                        )
                        .bounceClickable(pressedScale = 0.96f) {
                            if (request.needXiaomiPermission) {
                                onOpenPermission()
                            } else {
                                onDismiss()
                            }
                        },
                ) {
                    Text(
                        text = if (request.needXiaomiPermission) "前往开启「桌面快捷方式」" else "好哒，这就去桌面添加",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }

                if (request.needXiaomiPermission) {
                    Text(
                        text = "先用桌面双指捏合添加",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideStepBox(
    badge: String,
    title: String,
    body: String,
    bgColor: Color,
    borderColor: Color,
    accentColor: Color,
) {
    val colors = ClearWaterThemeTokens.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = badge,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                )
            }
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            )
        }
        Text(
            text = body,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            color = colors.inkSecondary,
        )
    }
}
