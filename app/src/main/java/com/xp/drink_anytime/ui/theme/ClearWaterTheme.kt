package com.xp.drink_anytime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xp.drink_anytime.domain.model.AppThemePalette
import com.xp.drink_anytime.domain.model.DrinkType

/**
 * 澄水 ClearWater — 柔彩极简 Dashboard 色板（真机 OLED/LCD 精调版）
 * 保持温润低饱和高级感的同时，确保手机屏幕一眼可辨「淡冰蓝 / 淡薄荷绿 / 淡蜜桃杏 / 淡薰衣草紫」四大功能色区。
 */
@Immutable
data class ClearWaterColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val hairline: Color,

    val accent: Color,
    val accentDeep: Color,
    val accentSoft: Color,

    // 1. 补水冰蓝系
    val blue: Color,
    val blueSoft: Color,
    val blueCardStart: Color,
    val blueCardEnd: Color,
    val blueBorder: Color,

    // 2. 节律薄荷绿系
    val mint: Color,
    val mintSoft: Color,
    val mintCardStart: Color,
    val mintCardEnd: Color,
    val mintBorder: Color,

    // 3. 提醒暖杏橘系
    val peach: Color,
    val peachSoft: Color,
    val peachCardStart: Color,
    val peachCardEnd: Color,
    val peachBorder: Color,

    // 4. 活力薰衣草紫系
    val lavender: Color,
    val lavenderSoft: Color,
    val lavenderCardStart: Color,
    val lavenderCardEnd: Color,
    val lavenderBorder: Color,

    val danger: Color,
    val dangerSoft: Color,
) {
    fun drinkColor(type: DrinkType): Color = when (type) {
        DrinkType.WATER, DrinkType.SPARKLING -> blue
        DrinkType.TEA -> mint
        DrinkType.COFFEE -> peach
        DrinkType.ELECTROLYTE -> lavender
    }

    fun drinkSoft(type: DrinkType): Color = when (type) {
        DrinkType.WATER, DrinkType.SPARKLING -> blueSoft
        DrinkType.TEA -> mintSoft
        DrinkType.COFFEE -> peachSoft
        DrinkType.ELECTROLYTE -> lavenderSoft
    }

    fun drinkText(type: DrinkType): Color = when (type) {
        DrinkType.WATER, DrinkType.SPARKLING -> Color(0xFF2563EB)
        DrinkType.TEA -> Color(0xFF15805B)
        DrinkType.COFFEE -> Color(0xFFC25E17)
        DrinkType.ELECTROLYTE -> Color(0xFF634FE0)
    }
}

val SoftDashboardColors = ClearWaterColors(
    background = Color(0xFFEEF1F7),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFE9EDF5),
    ink = Color(0xFF141B29),
    inkSecondary = Color(0xFF525D73),
    inkTertiary = Color(0xFF8B97AD),
    hairline = Color(0x140F172A),

    accent = Color(0xFF4484F4),
    accentDeep = Color(0xFF2E6EE5),
    accentSoft = Color(0xFFDFEBFD),

    // 柔彩冰蓝卡片（真机清晰透亮）
    blue = Color(0xFF4484F4),
    blueSoft = Color(0xFFDFEBFD),
    blueCardStart = Color(0xFFF0F6FF),
    blueCardEnd = Color(0xFFDCEBFF),
    blueBorder = Color(0xFFC2DAFD),

    // 柔彩薄荷绿卡片
    mint = Color(0xFF2DA87E),
    mintSoft = Color(0xFFD9F5E8),
    mintCardStart = Color(0xFFECFBF4),
    mintCardEnd = Color(0xFFD6F4E6),
    mintBorder = Color(0xFFB3E8D1),

    // 柔彩蜜桃暖杏卡片
    peach = Color(0xFFEA893D),
    peachSoft = Color(0xFFFFE9D4),
    peachCardStart = Color(0xFFFFF6ED),
    peachCardEnd = Color(0xFFFFE6CE),
    peachBorder = Color(0xFFFAD0AB),

    // 柔彩薰衣草紫卡片
    lavender = Color(0xFF8373F3),
    lavenderSoft = Color(0xFFE9E4FF),
    lavenderCardStart = Color(0xFFF5F2FF),
    lavenderCardEnd = Color(0xFFE6DFFF),
    lavenderBorder = Color(0xFFD0C4FE),

    danger = Color(0xFFE11D48),
    dangerSoft = Color(0xFFFFEEF1),
)

val LocalClearWaterColors = staticCompositionLocalOf { SoftDashboardColors }

object ClearWaterThemeTokens {
    val colors: ClearWaterColors
        @Composable
        get() = LocalClearWaterColors.current

    val adapt: ScreenAdaptMetrics
        @Composable
        get() = LocalScreenAdapt.current
}

private val ClearWaterTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
)

private val ClearWaterLightColorScheme = lightColorScheme(
    primary = SoftDashboardColors.accent,
    onPrimary = Color.White,
    primaryContainer = SoftDashboardColors.accentSoft,
    onPrimaryContainer = SoftDashboardColors.ink,
    background = SoftDashboardColors.background,
    onBackground = SoftDashboardColors.ink,
    surface = SoftDashboardColors.surface,
    onSurface = SoftDashboardColors.ink,
    surfaceVariant = SoftDashboardColors.surfaceMuted,
    onSurfaceVariant = SoftDashboardColors.inkSecondary,
    error = SoftDashboardColors.danger,
    outline = SoftDashboardColors.hairline,
)

@Composable
fun ClearWaterTheme(
    @Suppress("UNUSED_PARAMETER") palette: AppThemePalette = AppThemePalette.NATURAL_EDITORIAL,
    content: @Composable () -> Unit,
) {
    ProvideScreenAdaptation {
        CompositionLocalProvider(LocalClearWaterColors provides SoftDashboardColors) {
            MaterialTheme(
                colorScheme = ClearWaterLightColorScheme,
                typography = ClearWaterTypography,
                content = content,
            )
        }
    }
}
