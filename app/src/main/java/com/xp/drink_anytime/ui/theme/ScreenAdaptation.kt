package com.xp.drink_anytime.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 全形态窗口级屏幕适配引擎（支持手机竖屏 / 横屏 / 自由小窗 / 左右分屏 / 折叠屏 / 平板）：
 *
 * 原理（基于 Compose 官方 `LocalWindowInfo.current.containerSize` 当前窗口真实像素）：
 * 1. **手机竖屏与窄小窗 / 分屏**：将当前窗口宽度锚定为 375dp，无论 360dp 老机型、412dp 2K 旗舰还是半屏小窗，
 *    卡片间距与字号等比精准呈现，绝不因读取整块物理屏宽度而在小窗里放大挤爆；
 * 2. **手机横屏 / 宽扁分屏**：改以短边（竖屏宽度）锚定 375dp 密度，横过来后字号和按钮与竖屏 100% 一致，
 *    绝不把界面按长边放大成“放大镜”，并配合上层 `widthIn(max = 520.dp)` 优雅居中展示；
 * 3. **平板 / 折叠屏展开态**（窗口短边真实 dp >= 560dp）：按 460dp 舒展比例并封顶于原生密度的 1.15 倍，避免大屏过度放大；
 * 4. **系统大字体防撑爆**：将 `fontScale` 安全限幅在 `0.92f ~ 1.08f`。
 */
@Immutable
data class ScreenAdaptMetrics(
    val designWidthDp: Float = 375f,
    val designHeightDp: Float = 823f,
    val logicalWidthDp: Float = 375f,
    val logicalHeightDp: Float = 823f,
    val heightScale: Float = 1f,
    val isLandscape: Boolean = false,
    val isWideLayout: Boolean = false,
) {
    /** 纵向弹性高度，限制在安全区间内避免拉伸失真 */
    fun vDp(base: Float): Dp = (base * heightScale.coerceIn(0.84f, 1.12f)).dp
}

data class ScreenAdaptationResult(
    val density: Float,
    val fontScale: Float,
    val metrics: ScreenAdaptMetrics,
)

/**
 * 纯函数计算窗口级适配结果（零 Android Context 依赖，便于纯 JVM 单测覆盖全部设备形态）。
 */
fun computeScreenAdaptation(
    windowWidthPx: Int,
    windowHeightPx: Int,
    baseDensity: Float,
    baseFontScale: Float,
    designWidthDp: Float = 375f,
    designHeightDp: Float = 823f,
): ScreenAdaptationResult {
    val safeW = windowWidthPx.coerceAtLeast(1)
    val safeH = windowHeightPx.coerceAtLeast(1)
    val safeBaseDensity = baseDensity.coerceAtLeast(1f)
    val rawWidthDp = safeW / safeBaseDensity
    val rawHeightDp = safeH / safeBaseDensity
    val shortestRawDp = minOf(rawWidthDp, rawHeightDp)
    val isLandscape = safeW > safeH

    val (targetBaseWidthDp, rawAdaptedDensity) = when {
        // 平板 / 折叠屏展开态：短边已达大屏门槛，保持清爽原生比例，绝不过度放大
        shortestRawDp >= 560f -> {
            val capped = (minOf(safeW, safeH) / 460f).coerceAtMost(safeBaseDensity * 1.15f)
            460f to capped
        }
        // 手机横屏或宽扁分屏：按短边锚定 375dp，杜绝用长边计算导致界面巨大化
        isLandscape -> {
            designWidthDp to (minOf(safeW, safeH) / designWidthDp)
        }
        // 手机竖屏全屏 & 小米自由小窗 / 左右分屏窄窗：严格按当前窗口真实像素宽度等比锚定 375dp
        else -> {
            designWidthDp to (safeW / designWidthDp)
        }
    }

    // 自由小窗下允许密度温和下探至 0.95f 保证 375dp 完整容下；高分屏最高允许 5.5f
    val adaptedDensity = rawAdaptedDensity.coerceIn(0.95f, 5.5f)
    val safeFontScale = baseFontScale.coerceIn(0.92f, 1.08f)
    val logicalWidth = safeW / adaptedDensity
    val logicalHeight = safeH / adaptedDensity

    return ScreenAdaptationResult(
        density = adaptedDensity,
        fontScale = safeFontScale,
        metrics = ScreenAdaptMetrics(
            designWidthDp = targetBaseWidthDp,
            designHeightDp = designHeightDp,
            logicalWidthDp = logicalWidth,
            logicalHeightDp = logicalHeight,
            heightScale = (logicalHeight / designHeightDp).coerceIn(0.82f, 1.15f),
            isLandscape = isLandscape,
            isWideLayout = logicalWidth >= 520f,
        ),
    )
}

val LocalScreenAdapt = staticCompositionLocalOf { ScreenAdaptMetrics() }

@Composable
fun ProvideScreenAdaptation(
    designWidthDp: Float = 375f,
    designHeightDp: Float = 823f,
    content: @Composable () -> Unit,
) {
    val windowSize = LocalWindowInfo.current.containerSize
    val resources = LocalResources.current
    val currentDensity = LocalDensity.current

    val fallbackMetrics = resources.displayMetrics
    val widthPx = if (windowSize.width > 0) windowSize.width else fallbackMetrics.widthPixels.coerceAtLeast(1)
    val heightPx = if (windowSize.height > 0) windowSize.height else fallbackMetrics.heightPixels.coerceAtLeast(1)
    val baseDensity = currentDensity.density
    val fontScale = currentDensity.fontScale

    val result = remember(
        widthPx,
        heightPx,
        baseDensity,
        fontScale,
        designWidthDp,
        designHeightDp,
    ) {
        computeScreenAdaptation(
            windowWidthPx = widthPx,
            windowHeightPx = heightPx,
            baseDensity = baseDensity,
            baseFontScale = fontScale,
            designWidthDp = designWidthDp,
            designHeightDp = designHeightDp,
        )
    }

    val adaptedDensityObj = remember(result.density, result.fontScale) {
        Density(density = result.density, fontScale = result.fontScale)
    }

    CompositionLocalProvider(
        LocalDensity provides adaptedDensityObj,
        LocalScreenAdapt provides result.metrics,
        content = content,
    )
}
