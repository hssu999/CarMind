package com.hussain.carmind.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Tabular-numeral styles (`tnum`) prevent digit jitter at 60fps and obey the 1-second glance rule.
 */
object CarTypography {
    val NumericHero = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = "tnum"
    )

    val NumericLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        fontFeatureSettings = "tnum"
    )

    val NumericMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum"
    )

    val NumericSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum"
    )
}

/**
 * Display-scale-aware typography helpers driven by [LocalCarDisplayScale] (1.0x / 1.18x / 1.35x)
 * and strengthened font weight when Sunlight Boost is active.
 */
object CarScaledTypography {
    fun scaleStyle(
        base: TextStyle,
        scale: Float,
        forceBoldForSunlight: Boolean = false
    ): TextStyle {
        val clampedScale = scale.coerceIn(1.0f, 1.40f)
        val scaledFont = (base.fontSize.value * clampedScale).sp
        val scaledLine = if (base.lineHeight.isSp) {
            (base.lineHeight.value * clampedScale).sp
        } else {
            (base.fontSize.value * clampedScale * 1.18f).sp
        }
        val weight = if (forceBoldForSunlight) {
            when (base.fontWeight) {
                FontWeight.Bold -> FontWeight.ExtraBold
                FontWeight.SemiBold -> FontWeight.Bold
                else -> FontWeight.SemiBold
            }
        } else {
            base.fontWeight
        }
        return base.copy(
            fontSize = scaledFont,
            lineHeight = scaledLine,
            fontWeight = weight
        )
    }

    @Composable
    fun numericHero(): TextStyle =
        scaleStyle(CarTypography.NumericHero, LocalCarDisplayScale.current, LocalCarColorPalette.current.isSunlightBoost)

    @Composable
    fun numericLarge(): TextStyle =
        scaleStyle(CarTypography.NumericLarge, LocalCarDisplayScale.current, LocalCarColorPalette.current.isSunlightBoost)

    @Composable
    fun numericMedium(): TextStyle =
        scaleStyle(CarTypography.NumericMedium, LocalCarDisplayScale.current, LocalCarColorPalette.current.isSunlightBoost)

    @Composable
    fun numericSmall(): TextStyle =
        scaleStyle(CarTypography.NumericSmall, LocalCarDisplayScale.current, LocalCarColorPalette.current.isSunlightBoost)

    @Composable
    fun sensorTitle(): TextStyle =
        scaleStyle(
            Typography.titleMedium,
            LocalCarDisplayScale.current.coerceAtMost(1.26f),
            LocalCarColorPalette.current.isSunlightBoost
        )

    @Composable
    fun sensorLabel(): TextStyle =
        scaleStyle(
            Typography.bodyMedium,
            LocalCarDisplayScale.current.coerceAtMost(1.25f),
            LocalCarColorPalette.current.isSunlightBoost
        )
}

val Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)
