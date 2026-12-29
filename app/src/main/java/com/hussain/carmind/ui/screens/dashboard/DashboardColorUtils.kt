package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarMindColorPalette
import com.hussain.carmind.ui.theme.CarMindFonts
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.LocalCarColorPalette
import com.hussain.carmind.ui.theme.LocalCarDisplayScale
import java.util.Locale

data class ColorSwatchOption(
    val hex: String,
    val nameArabic: String
)

val AutomotiveColorSwatches: List<ColorSwatchOption> = listOf(
    ColorSwatchOption("#00E5FF", "سماوي نيون"),
    ColorSwatchOption("#00E676", "أخضر ساطع"),
    ColorSwatchOption("#10B981", "زمردي"),
    ColorSwatchOption("#FFB300", "كهرماني"),
    ColorSwatchOption("#FF6D00", "برتقالي رياضي"),
    ColorSwatchOption("#FF3B5C", "أحمر قرمزي"),
    ColorSwatchOption("#A855F7", "بنفسجي"),
    ColorSwatchOption("#3B82F6", "أزرق كهربائي"),
    ColorSwatchOption("#F0F6FC", "أبيض ناصع"),
    ColorSwatchOption("#9BA8B7", "فضي هادئ"),
    ColorSwatchOption("#253140", "رمادي حدود"),
    ColorSwatchOption("#1D2632", "مسار داكن"),
    ColorSwatchOption("#121821", "سطح داكن"),
    ColorSwatchOption("#0B0F14", "أسود قيادة"),
    ColorSwatchOption("#071B24", "أزرق ليلي عميق"),
    ColorSwatchOption("#241019", "خمري داكن")
)

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    val cleaned = hex.trim().removePrefix("#")
    val normalized = when (cleaned.length) {
        6 -> "FF$cleaned"
        8 -> cleaned
        else -> return fallback
    }
    return runCatching {
        Color(normalized.toLong(16).toInt())
    }.getOrElse { fallback }
}

fun normalizeHexInputOrNull(input: String): String? {
    val cleaned = input.trim().removePrefix("#").uppercase(Locale.US)
    val isHexDigits = cleaned.all { it in '0'..'9' || it in 'A'..'F' }
    if (!isHexDigits) return null
    return when (cleaned.length) {
        6 -> "#$cleaned"
        8 -> "#$cleaned"
        else -> null
    }
}

fun Color.toHexRgbString(): String {
    val argb = this.toArgb()
    val rgb = argb and 0x00FFFFFF
    return String.format(Locale.US, "#%06X", rgb)
}

@Composable
fun rememberGaugeAnimationSpec(
    smoothness: GaugeSmoothnessPreset,
    liteMode: Boolean
): AnimationSpec<Float> = remember(smoothness, liteMode) {
    if (liteMode) {
        tween(durationMillis = smoothness.tweenDurationMs, easing = FastOutSlowInEasing)
    } else {
        spring(dampingRatio = smoothness.dampingRatio, stiffness = smoothness.stiffness)
    }
}

/**
 * Pure continuous color morphing engine (`lerp`) interpolating smoothly across sensor ranges
 * (e.g. Cold Blue -> Optimal Cyan/Green -> Warm Amber -> Danger Red) instead of harsh jumps.
 */
object DynamicColorMorpher {
    val ColdBlue = Color(0xFF38BDF8)
    val OptimalGreen = Color(0xFF10B981)
    val WarmAmber = Color(0xFFF59E0B)
    val DangerRed = Color(0xFFFF3B5C)

    fun resolveMorphedColor(
        sensorId: String,
        value: Float,
        minValue: Float,
        maxValue: Float,
        zones: List<GaugeZone>,
        fallbackAccent: Color
    ): Color {
        if (!value.isFinite()) return fallbackAccent

        // Prefer smooth interpolation between user/sensor-defined gauge zones if >= 2 zones exist.
        if (zones.size >= 2) {
            val sortedStops = zones
                .filter { it.startValue.isFinite() && it.endValue.isFinite() }
                .sortedBy { it.startValue }
                .map { z ->
                    val mid = (z.startValue + z.endValue) * 0.5f
                    mid to parseHexColorOrDefault(z.colorHex, fallbackAccent)
                }
            if (sortedStops.size >= 2) {
                return interpolateStops(value, sortedStops)
            }
        }

        val normalizedId = sensorId.lowercase(Locale.US)
        return when {
            normalizedId == SensorCatalog.ID_COOLANT ||
                normalizedId == SensorCatalog.ID_INTAKE_AIR_TEMP ||
                normalizedId.contains("tft") ||
                normalizedId.contains("trans") -> {
                interpolateStops(
                    value,
                    listOf(
                        40f to ColdBlue,
                        78f to Color(0xFF06B6D4),
                        92f to OptimalGreen,
                        102f to WarmAmber,
                        112f to DangerRed
                    )
                )
            }

            normalizedId == SensorCatalog.ID_BATTERY ||
                normalizedId == SensorCatalog.ID_CONTROL_MODULE_VOLTAGE -> {
                interpolateStops(
                    value,
                    listOf(
                        11.6f to DangerRed,
                        12.2f to WarmAmber,
                        13.6f to OptimalGreen,
                        14.6f to OptimalGreen,
                        15.2f to WarmAmber
                    )
                )
            }

            else -> {
                val safeRange = (maxValue - minValue).takeIf { it.isFinite() && it > 0.0001f } ?: 100f
                val frac = ((value - minValue) / safeRange).coerceIn(0f, 1f)
                interpolateStops(
                    frac,
                    listOf(
                        0.0f to fallbackAccent,
                        0.55f to OptimalGreen,
                        0.80f to WarmAmber,
                        0.95f to DangerRed
                    )
                )
            }
        }
    }

    fun interpolateStops(value: Float, stops: List<Pair<Float, Color>>): Color {
        if (stops.isEmpty()) return ColdBlue
        if (stops.size == 1) return stops.first().second
        val sorted = stops.sortedBy { it.first }
        if (value <= sorted.first().first) return sorted.first().second
        if (value >= sorted.last().first) return sorted.last().second

        for (i in 0 until sorted.lastIndex) {
            val (v0, c0) = sorted[i]
            val (v1, c1) = sorted[i + 1]
            if (value >= v0 && value <= v1) {
                val span = v1 - v0
                val t = if (span <= 0.0001f) 0f else ((value - v0) / span).coerceIn(0f, 1f)
                return lerp(c0, c1, t)
            }
        }
        return sorted.last().second
    }
}

fun resolveZoneColor(
    value: Float?,
    zones: List<GaugeZone>,
    fallback: Color
): Color {
    if (value == null || zones.isEmpty()) return fallback
    val matched = zones.firstOrNull { value >= it.startValue && value <= it.endValue }
        ?: zones.lastOrNull { value >= it.endValue }
        ?: zones.firstOrNull { value < it.startValue }
    return matched?.let { parseHexColorOrDefault(it.colorHex, fallback) } ?: fallback
}

fun isFuelEconomySensorId(sensorId: String): Boolean =
    sensorId == SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY ||
        sensorId == SensorCatalog.ID_FUEL_ECONOMY ||
        sensorId == SensorCatalog.ID_FUEL_CONSUMPTION

fun isParkedOrZeroFuelEconomy(
    sensorId: String,
    calibratedValue: Float?,
    vehicleSpeedKmh: Int? = null
): Boolean {
    if (!isFuelEconomySensorId(sensorId)) return false
    if (vehicleSpeedKmh != null && vehicleSpeedKmh <= 0) return true
    return calibratedValue == null || calibratedValue <= 0.05f
}

fun isWidgetAlertBreached(
    widget: WidgetConfig,
    calibratedValue: Float?,
    isConnected: Boolean,
    isSupported: Boolean = true,
    vehicleSpeedKmh: Int? = null
): Boolean {
    if (!isConnected || !isSupported || calibratedValue == null) return false
    if (widget.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) return false
    if (isParkedOrZeroFuelEconomy(widget.sensorId, calibratedValue, vehicleSpeedKmh)) return false
    val alert = widget.alert
    if (!alert.enabled) return false
    val upperHit = alert.upperThreshold != null && calibratedValue >= alert.upperThreshold
    val ignoreRpmZeroMin = widget.sensorId == SensorCatalog.ID_RPM && calibratedValue <= 0.5f
    val lowerHit = !ignoreRpmZeroMin && alert.lowerThreshold != null && calibratedValue <= alert.lowerThreshold
    return upperHit || lowerHit
}

@Composable
fun TextElementStyle.toComposeTextStyle(
    isNumeric: Boolean,
    numberFontStyle: NumberFontStyle = NumberFontStyle.BOLD_MODERN,
    titleFontStyle: TitleFontStyle = TitleFontStyle.CAIRO
): TextStyle {
    val displayScale = LocalCarDisplayScale.current.coerceIn(1.0f, 1.24f)
    val sunlightBoost = LocalCarColorPalette.current.isSunlightBoost
    val sizeSp = (fontSizeSp.coerceIn(8f, 64f) * displayScale).coerceIn(8f, 70f)
    val fontFamily = if (isNumeric) {
        CarMindFonts.numberFontFamily(numberFontStyle)
    } else {
        CarMindFonts.titleFontFamily(titleFontStyle)
    }
    val weight = if (isNumeric) {
        when {
            sunlightBoost -> FontWeight.Black
            isBold -> FontWeight.ExtraBold
            else -> FontWeight.Normal
        }
    } else {
        when {
            isBold || sunlightBoost -> FontWeight.Bold
            else -> FontWeight.Normal
        }
    }
    // For bundled TTFs, synthetic skew in Modifier.syntheticItalicSlant provides consistent slant
    // without double-skewing; keep native FontStyle.Italic only for system sans-serif titles.
    val styleItalic = !isNumeric && titleFontStyle == TitleFontStyle.SYSTEM_DEFAULT && isItalic
    return TextStyle(
        fontFamily = fontFamily,
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * (if (isNumeric) 1.06f else 1.14f)).sp,
        fontWeight = weight,
        fontStyle = if (styleItalic) FontStyle.Italic else FontStyle.Normal,
        fontFeatureSettings = if (isNumeric && numberFontStyle != NumberFontStyle.DIGITAL_7_SEGMENT) "tnum" else null,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
}

/**
 * Curated independent card color swatches (high contrast & vibrant automotive presets).
 */
val CardBackgroundSwatches: List<ColorSwatchOption> = listOf(
    ColorSwatchOption("#0D2137", "أزرق سباق"),
    ColorSwatchOption("#0B291E", "أخضر إيكو"),
    ColorSwatchOption("#2E1709", "برتقالي حرارة"),
    ColorSwatchOption("#2C0E18", "أحمر قرمزي"),
    ColorSwatchOption("#1E1233", "بنفسجي ليلي"),
    ColorSwatchOption("#1A2332", "تيتانيوم داكن"),
    ColorSwatchOption("#064E3B", "زمردي مشبع"),
    ColorSwatchOption("#1D4ED8", "أزرق نيون"),
    ColorSwatchOption("#F59E0B", "كهرماني نهار"),
    ColorSwatchOption("#E2E8F0", "أبيض ثلجي")
)

data class ResolvedWidgetRenderColors(
    val cardBgStart: Color,
    val cardBgEnd: Color?,
    val border: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val unitText: Color,
    val accent: Color,
    val track: Color,
    val pointer: Color,
    val activeZoneOrSemanticColor: Color,
    val semanticSeverity: TelemetrySeverity,
    val isAlertFilled: Boolean
)

fun classifySemanticColorSeverity(color: Color?): TelemetrySeverity {
    if (color == null) return TelemetrySeverity.NORMAL
    val r = color.red
    val g = color.green
    val b = color.blue
    return when {
        r >= 0.72f && g <= 0.45f && b <= 0.48f -> TelemetrySeverity.DANGER
        r >= 0.72f && g in 0.46f..0.88f && b <= 0.36f -> TelemetrySeverity.WARNING
        g >= 0.58f && r <= 0.42f -> TelemetrySeverity.OPTIMAL
        else -> TelemetrySeverity.NORMAL
    }
}

fun resolveFullWidgetColors(
    widget: WidgetConfig,
    calibratedValue: Float?,
    isConnected: Boolean,
    isSupported: Boolean,
    palette: CarMindColorPalette,
    vehicleSpeedKmh: Int? = null,
    isStandby: Boolean = false,
    globalDynamicMorphing: Boolean = false
): ResolvedWidgetRenderColors {
    val style = widget.style
    val customNorm = normalizeHexInputOrNull(style.customCardColorHex.orEmpty())
    val hasCustomCardColor = customNorm != null && !palette.isSunlightBoost

    val baseBgStart = if (hasCustomCardColor) {
        parseHexColorOrDefault(customNorm, palette.cardBackground)
    } else {
        resolveWidgetCardBgStart(style.backgroundColorHex, palette)
    }

    val basePrimary = if (hasCustomCardColor) {
        val normPrimary = normalizeHexInputOrNull(style.valueStyle.colorHex)
        val isExplicitPrimary = normPrimary != null && normPrimary !in STOCK_PRIMARY_TEXT_HEXES
        if (isExplicitPrimary) {
            val parsed = parseHexColorOrDefault(normPrimary, palette.textPrimary)
            if (CarThemeCatalog.contrastRatio(parsed, baseBgStart) >= 2.2f) {
                parsed
            } else {
                CarThemeCatalog.computeAutoTextColor(baseBgStart)
            }
        } else {
            CarThemeCatalog.computeAutoTextColor(baseBgStart)
        }
    } else {
        resolveWidgetPrimaryTextColor(style.valueStyle.colorHex, baseBgStart, palette)
    }

    val baseSecondary = if (hasCustomCardColor) {
        val normSecondary = normalizeHexInputOrNull(style.titleStyle.colorHex)
        val isExplicitSecondary = normSecondary != null && normSecondary !in STOCK_SECONDARY_TEXT_HEXES
        if (isExplicitSecondary) {
            val parsed = parseHexColorOrDefault(normSecondary, palette.textSecondary)
            if (CarThemeCatalog.contrastRatio(parsed, baseBgStart) >= 2.0f) {
                parsed
            } else {
                CarThemeCatalog.blendColors(baseBgStart, CarThemeCatalog.computeAutoTextColor(baseBgStart), 0.80f)
            }
        } else {
            CarThemeCatalog.blendColors(baseBgStart, CarThemeCatalog.computeAutoTextColor(baseBgStart), 0.80f)
        }
    } else {
        resolveWidgetSecondaryTextColor(style.titleStyle.colorHex, baseBgStart, palette)
    }

    val baseAccent = resolveWidgetAccentColor(style.gaugeAccentColorHex, baseBgStart, palette)
    val baseTrack = if (hasCustomCardColor) {
        CarThemeCatalog.blendColors(baseBgStart, CarThemeCatalog.computeAutoTextColor(baseBgStart), 0.16f)
    } else {
        resolveWidgetTrackColor(style.gaugeTrackColorHex, palette)
    }
    val baseUnit = if (hasCustomCardColor) {
        val normUnit = normalizeHexInputOrNull(style.unitStyle.colorHex)
        val isExplicitUnit = normUnit != null &&
            normUnit !in STOCK_ACCENT_HEXES &&
            normUnit !in STOCK_SECONDARY_TEXT_HEXES
        if (isExplicitUnit) {
            val parsed = parseHexColorOrDefault(normUnit, palette.primaryAccent)
            if (CarThemeCatalog.contrastRatio(parsed, baseBgStart) >= 2.0f) {
                parsed
            } else {
                CarThemeCatalog.computeAutoTextColor(baseBgStart)
            }
        } else {
            if (CarThemeCatalog.contrastRatio(baseAccent, baseBgStart) >= 2.8f) baseAccent else basePrimary
        }
    } else {
        resolveWidgetUnitColor(style.unitStyle.colorHex, baseBgStart, palette)
    }
    val baseBorder = if (hasCustomCardColor) {
        CarThemeCatalog.blendColors(baseBgStart, basePrimary, 0.25f)
    } else {
        resolveWidgetBorderColor(style.borderColorHex, palette)
    }
    val baseBgEnd = if (hasCustomCardColor) {
        val targetShift = if (basePrimary == Color.White) Color.Black else Color.White
        CarThemeCatalog.blendColors(baseBgStart, targetShift, 0.15f)
    } else {
        resolveWidgetCardBgEnd(style.backgroundGradientEndHex, style.backgroundColorHex, baseBgStart, palette)
    }

    val suppressFuelEcoAlert = isParkedOrZeroFuelEconomy(
        sensorId = widget.sensorId,
        calibratedValue = calibratedValue,
        vehicleSpeedKmh = vehicleSpeedKmh
    )
    val alertBreached = if (suppressFuelEcoAlert) {
        false
    } else {
        isWidgetAlertBreached(widget, calibratedValue, isConnected, isSupported, vehicleSpeedKmh)
    }
    val zoneColor = if (!suppressFuelEcoAlert &&
        isConnected && isSupported && style.zonesEnabled && calibratedValue != null && style.zones.isNotEmpty()
    ) {
        resolveZoneColor(calibratedValue, style.zones, baseAccent)
    } else {
        null
    }
    val semanticSeverity = when {
        !isConnected || !isSupported || calibratedValue == null -> TelemetrySeverity.INACTIVE
        suppressFuelEcoAlert -> TelemetrySeverity.NORMAL
        alertBreached -> TelemetrySeverity.DANGER
        zoneColor != null -> classifySemanticColorSeverity(zoneColor)
        else -> TelemetrySeverity.NORMAL
    }

    val isStatusPill = style.displayStyle == WidgetDisplayStyle.STATUS_PILL
    val shouldAlertFill = !isStandby && !suppressFuelEcoAlert && isConnected && isSupported && style.fullCardAlertFill &&
        (semanticSeverity == TelemetrySeverity.DANGER || semanticSeverity == TelemetrySeverity.WARNING)

    if (shouldAlertFill || (isStatusPill && isConnected && isSupported && !isStandby)) {
        val fillStart = when (semanticSeverity) {
            TelemetrySeverity.DANGER -> Color(0xFFDC2626)
            TelemetrySeverity.WARNING -> Color(0xFFFBBF24)
            TelemetrySeverity.OPTIMAL -> Color(0xFF16A34A)
            TelemetrySeverity.NORMAL -> if (isStatusPill) Color(0xFF0284C7) else baseBgStart
            TelemetrySeverity.INACTIVE -> baseBgStart
        }
        val fillEnd = when (semanticSeverity) {
            TelemetrySeverity.DANGER -> Color(0xFF991B1B)
            TelemetrySeverity.WARNING -> Color(0xFFF59E0B)
            TelemetrySeverity.OPTIMAL -> Color(0xFF14532D)
            TelemetrySeverity.NORMAL -> if (isStatusPill) Color(0xFF0369A1) else baseBgEnd
            TelemetrySeverity.INACTIVE -> baseBgEnd
        }
        val isBrightFill = semanticSeverity == TelemetrySeverity.WARNING ||
            CarThemeCatalog.computeAutoTextColor(fillStart) != Color.White
        val autoText = if (isBrightFill) Color(0xFF090D14) else Color.White
        val autoSecondary = if (isBrightFill) Color(0xFF1E293B) else CarThemeCatalog.blendColors(fillStart, autoText, 0.88f)
        val contrastTrack = autoText.copy(alpha = if (isBrightFill) 0.22f else 0.26f)
        val fillBorder = if (semanticSeverity == TelemetrySeverity.WARNING) {
            Color(0xFF78350F)
        } else {
            CarThemeCatalog.blendColors(fillStart, autoText, 0.35f)
        }
        val pointer = when (style.needleThemeMode) {
            NeedleThemeMode.RACING_RED -> if (semanticSeverity == TelemetrySeverity.DANGER) Color.White else Color(0xFFB91C1C)
            NeedleThemeMode.THEME_ACCENT -> autoText
            NeedleThemeMode.ARC_ONLY_NO_NEEDLE -> Color.Transparent
        }
        return ResolvedWidgetRenderColors(
            cardBgStart = fillStart,
            cardBgEnd = fillEnd,
            border = fillBorder,
            primaryText = autoText,
            secondaryText = autoSecondary,
            unitText = autoText,
            accent = autoText,
            track = contrastTrack,
            pointer = pointer,
            activeZoneOrSemanticColor = autoText,
            semanticSeverity = semanticSeverity,
            isAlertFilled = shouldAlertFill
        )
    }

    val useMorphing = !isStandby &&
        (style.dynamicColorMorphing || globalDynamicMorphing) &&
        !suppressFuelEcoAlert &&
        isConnected && isSupported && calibratedValue != null

    val morphedColor = if (useMorphing && calibratedValue != null) {
        DynamicColorMorpher.resolveMorphedColor(
            sensorId = widget.sensorId,
            value = calibratedValue,
            minValue = style.minValue,
            maxValue = style.maxValue,
            zones = if (style.zonesEnabled) style.zones else emptyList(),
            fallbackAccent = baseAccent
        )
    } else {
        null
    }

    val activeSweepColor = when {
        isStandby -> palette.warningColor.copy(alpha = 0.72f)
        !isConnected || !isSupported -> baseSecondary
        morphedColor != null -> morphedColor
        zoneColor != null -> zoneColor
        else -> baseAccent
    }
    val pointerColor = when (style.needleThemeMode) {
        NeedleThemeMode.RACING_RED -> Color(0xFFFF2E4C)
        NeedleThemeMode.THEME_ACCENT -> morphedColor ?: baseAccent
        NeedleThemeMode.ARC_ONLY_NO_NEEDLE -> Color.Transparent
    }
    return ResolvedWidgetRenderColors(
        cardBgStart = baseBgStart,
        cardBgEnd = baseBgEnd,
        border = baseBorder,
        primaryText = basePrimary,
        secondaryText = baseSecondary,
        unitText = baseUnit,
        accent = baseAccent,
        track = baseTrack,
        pointer = pointerColor,
        activeZoneOrSemanticColor = activeSweepColor,
        semanticSeverity = semanticSeverity,
        isAlertFilled = false
    )
}

private val STOCK_DASHBOARD_BG_HEXES = setOf(
    "#0B0F14", "#0A0D12", "#0D1117", "#090D14", "#05070A", "#071B24"
)
private val STOCK_CARD_BG_HEXES = setOf(
    "#121821", "#111722", "#101622", "#131A24", "#161B22", "#1C232D", "#0F172A", "#0E1520", "#141923"
)
private val STOCK_BORDER_HEXES = setOf(
    "#253140", "#243040", "#2B3544", "#21262D", "#1F2A38", "#1D2632"
)
private val STOCK_TRACK_HEXES = setOf(
    "#1D2632", "#242C37", "#253140", "#1E293B"
)
private val STOCK_PRIMARY_TEXT_HEXES = setOf(
    "#E6EDF3", "#FFFFFF", "#F8FAFC"
)
private val STOCK_SECONDARY_TEXT_HEXES = setOf(
    "#9BA8B7", "#9BA3B0", "#CBD5E1", "#94A3B8"
)
private val STOCK_ACCENT_HEXES = setOf(
    "#00E5FF", "#38BDF8"
)
private val STOCK_POINTER_HEXES = setOf(
    "#F0F6FC", "#FFFFFF", "#FF2E4C", "#FF3B5C", "#00E5FF"
)

fun resolveDashboardBackgroundColor(
    rawHex: String?,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.background
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    return if (norm == null || norm in STOCK_DASHBOARD_BG_HEXES) {
        palette.background
    } else {
        parseHexColorOrDefault(norm, palette.background)
    }
}

fun resolveWidgetCardBgStart(
    rawHex: String?,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.cardBackground
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    return if (norm == null || norm in STOCK_CARD_BG_HEXES) {
        palette.cardBackground
    } else {
        parseHexColorOrDefault(norm, palette.cardBackground)
    }
}

fun resolveWidgetCardBgEnd(
    rawEndHex: String?,
    rawStartHex: String?,
    resolvedStart: Color,
    palette: CarMindColorPalette
): Color? {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.cardGradientEnd
    val startNorm = normalizeHexInputOrNull(rawStartHex.orEmpty())
    val endNorm = normalizeHexInputOrNull(rawEndHex.orEmpty())
    return when {
        startNorm == null || startNorm in STOCK_CARD_BG_HEXES -> palette.cardGradientEnd
        endNorm == null -> null
        endNorm in STOCK_CARD_BG_HEXES -> palette.cardGradientEnd
        else -> parseHexColorOrDefault(endNorm, resolvedStart)
    }
}

fun resolveWidgetBorderColor(
    rawHex: String?,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.cardBorder
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    return if (norm == null || norm in STOCK_BORDER_HEXES) {
        palette.cardBorder
    } else {
        parseHexColorOrDefault(norm, palette.cardBorder)
    }
}

fun resolveWidgetTrackColor(
    rawHex: String?,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.gaugeTrack
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    return if (norm == null || norm in STOCK_TRACK_HEXES) {
        palette.gaugeTrack
    } else {
        parseHexColorOrDefault(norm, palette.gaugeTrack)
    }
}

fun resolveWidgetAccentColor(
    rawHex: String?,
    cardBg: Color,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.primaryAccent
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    if (norm == null || norm in STOCK_ACCENT_HEXES) return palette.primaryAccent
    val parsed = parseHexColorOrDefault(norm, palette.primaryAccent)
    return if (CarThemeCatalog.contrastRatio(parsed, cardBg) < 2.1f) {
        if (CarThemeCatalog.computeAutoTextColor(cardBg) == Color.White) {
            CarThemeCatalog.blendColors(parsed, Color.White, 0.35f)
        } else {
            CarThemeCatalog.blendColors(parsed, Color(0xFF0F172A), 0.38f)
        }
    } else {
        parsed
    }
}

fun resolveWidgetPointerColor(
    rawHex: String?,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost || palette.isSportMode) return palette.needleColor
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    return if (norm == null || norm in STOCK_POINTER_HEXES) {
        palette.needleColor
    } else {
        parseHexColorOrDefault(norm, palette.needleColor)
    }
}

fun resolveWidgetPrimaryTextColor(
    rawHex: String?,
    cardBg: Color,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost) return palette.textPrimary
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    if (norm == null || norm in STOCK_PRIMARY_TEXT_HEXES) return palette.textPrimary
    val parsed = parseHexColorOrDefault(norm, palette.textPrimary)
    return if (CarThemeCatalog.contrastRatio(parsed, cardBg) < 2.2f) {
        CarThemeCatalog.computeAutoTextColor(cardBg)
    } else {
        parsed
    }
}

fun resolveWidgetSecondaryTextColor(
    rawHex: String?,
    cardBg: Color,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost) return palette.textSecondary
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    if (norm == null || norm in STOCK_SECONDARY_TEXT_HEXES) return palette.textSecondary
    val parsed = parseHexColorOrDefault(norm, palette.textSecondary)
    return if (CarThemeCatalog.contrastRatio(parsed, cardBg) < 2.0f) {
        CarThemeCatalog.blendColors(cardBg, CarThemeCatalog.computeAutoTextColor(cardBg), 0.80f)
    } else {
        parsed
    }
}

fun resolveWidgetUnitColor(
    rawHex: String?,
    cardBg: Color,
    palette: CarMindColorPalette
): Color {
    if (palette.isSunlightBoost) return palette.primaryAccent
    val norm = normalizeHexInputOrNull(rawHex.orEmpty())
    if (norm == null || norm in STOCK_ACCENT_HEXES || norm in STOCK_SECONDARY_TEXT_HEXES) {
        return palette.primaryAccent
    }
    val parsed = parseHexColorOrDefault(norm, palette.primaryAccent)
    return if (CarThemeCatalog.contrastRatio(parsed, cardBg) < 2.0f) {
        palette.primaryAccent
    } else {
        parsed
    }
}
