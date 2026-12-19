package com.hussain.carmind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class CarThemePreset(
    val id: String,
    val nameArabic: String,
    val hex: String
)

/**
 * Legacy accent hex helper utilities preserved for HEX parsing/normalization and saved palettes.
 */
object CarThemePresets {
    const val DEFAULT_ACCENT_HEX = "#38BDF8"
    const val SPORT_MODE_ACCENT_HEX = "#FF2E4C"

    val ALL: List<CarThemePreset> = listOf(
        CarThemePreset("cyber_cyan", "سايبر سماوي", "#00E5FF"),
        CarThemePreset("cobalt_sky", "أزرق ملكي", "#38BDF8"),
        CarThemePreset("racing_red", "أحمر سباقات", "#E11D48"),
        CarThemePreset("emerald_green", "أخضر زمردي", "#10B981"),
        CarThemePreset("classic_amber", "كهرماني فاخر", "#F59E0B"),
        CarThemePreset("ocean_cyan", "تركواز محيطي", "#22D3EE"),
        CarThemePreset("cosmic_violet", "بنفسجي فضائي", "#C084FC"),
        CarThemePreset("sunset_coral", "وردي نيوني", "#FB7185"),
        CarThemePreset("sport_orange", "برتقالي رياضي", "#FF6B00"),
        CarThemePreset("daylight_blue", "أزرق نهاري", "#0284C7"),
        CarThemePreset("lime_green", "أخضر ليموني", "#84CC16"),
        CarThemePreset("titanium_silver", "فضي تيتانيوم", "#CBD5E1")
    )

    fun normalizeHexOrDefault(raw: String?, fallback: String = DEFAULT_ACCENT_HEX): String {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim().removePrefix("#").uppercase(Locale.US)
        val valid = cleaned.all { it in '0'..'9' || it in 'A'..'F' }
        if (!valid) return fallback
        return when (cleaned.length) {
            6 -> "#$cleaned"
            8 -> "#${cleaned.takeLast(6)}"
            else -> fallback
        }
    }

    fun normalizeHexOrNull(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("#").uppercase(Locale.US)
        val valid = cleaned.all { it in '0'..'9' || it in 'A'..'F' }
        if (!valid) return null
        return when (cleaned.length) {
            6 -> "#$cleaned"
            8 -> "#${cleaned.takeLast(6)}"
            else -> null
        }
    }

    fun parseColorOrDefault(hex: String?, fallback: Color = Color(0xFF00E5FF)): Color {
        val norm = normalizeHexOrNull(hex) ?: return fallback
        val rgb = norm.removePrefix("#")
        return runCatching { Color(("FF$rgb").toLong(16).toInt()) }.getOrElse { fallback }
    }

    fun parseArgbIntOrDefault(hex: String?, fallbackArgb: Int = 0xFF00E5FF.toInt()): Int {
        val norm = normalizeHexOrNull(hex) ?: return fallbackArgb
        val rgb = norm.removePrefix("#")
        return runCatching { ("FF$rgb").toLong(16).toInt() }.getOrElse { fallbackArgb }
    }

    fun findPresetName(hex: String): String {
        val norm = normalizeHexOrDefault(hex)
        return ALL.firstOrNull { it.hex.equals(norm, ignoreCase = true) }?.nameArabic ?: "لون مخصص"
    }
}

/**
 * Visual category grouping for CarMind's expanded theme catalog.
 */
enum class CarThemeCategory(val titleArabic: String) {
    ALL("الكل"),
    DAYLIGHT("نهاري واضح"),
    NIGHT("ليلي مريح"),
    SPORT("سباق وعدادات"),
    RICH("ألوان فاخرة"),
    MINIMAL("بسيط ونقي")
}

/**
 * Full visual world color palette driving the entire CarMind UI (backgrounds, cards, borders,
 * accents, gauge needles, typography, and semantic alerts).
 */
@Immutable
data class CarMindColorPalette(
    val id: String,
    val nameArabic: String,
    val subtitleArabic: String,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val cardBackground: Color,
    val cardGradientEnd: Color,
    val cardBorder: Color,
    val borderSubtle: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val primaryContainer: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val needleColor: Color,
    val dangerColor: Color,
    val dangerContainer: Color,
    val onDanger: Color,
    val successColor: Color,
    val successContainer: Color,
    val onSuccess: Color,
    val warningColor: Color,
    val warningContainer: Color,
    val onWarning: Color,
    val gaugeTrack: Color,
    val gaugeTickMajor: Color,
    val gaugeTickMinor: Color,
    val isLight: Boolean,
    val category: CarThemeCategory = CarThemeCategory.RICH,
    val isSportMode: Boolean = false,
    val isSunlightBoost: Boolean = false
)

/**
 * Lightweight custom theme spec passed to palette resolution without coupling to preferences storage.
 */
@Immutable
data class CustomThemePaletteSpec(
    val id: String,
    val name: String,
    val backgroundHex: String,
    val cardHex: String,
    val accentHex: String,
    val textHex: String? = null
)

/**
 * Catalog of all curated CarMind Full Visual Themes + Sport Mode + Sunlight Boost + Custom Auto-Contrast builder.
 */
object CarThemeCatalog {
    const val THEME_DAYLIGHT_WHITE = "daylight_white"
    const val THEME_COBALT_PRO = "cobalt_pro"
    const val THEME_TITANIUM_SILVER = "titanium_silver"
    const val THEME_MAZDA_CRIMSON = "mazda_crimson"
    const val THEME_DEEP_EMERALD = "deep_emerald"
    const val THEME_LUXURY_AMBER = "luxury_amber"
    const val THEME_OCEAN_TEAL = "ocean_teal"
    const val THEME_COSMIC_VIOLET = "cosmic_violet"
    const val THEME_SUNSET_CORAL = "sunset_coral"
    const val THEME_OLED_HIGH_CONTRAST = "oled_high_contrast"
    const val THEME_DESERT_SAND_LIGHT = "desert_sand_light"
    const val THEME_ARCTIC_ICE_LIGHT = "arctic_ice_light"
    const val THEME_EMERALD_DAYLIGHT = "emerald_daylight"
    const val THEME_WARM_PAPER_MINIMAL = "warm_paper_minimal"
    const val THEME_NIGHT_VISION_GREEN = "night_vision_green"
    const val THEME_RED_COCKPIT_STEALTH = "red_cockpit_stealth"
    const val THEME_MIDNIGHT_SAPPHIRE = "midnight_sapphire"
    const val THEME_MOONLIGHT_SLATE = "moonlight_slate"
    const val THEME_PORSCHE_GUARDS = "porsche_guards"
    const val THEME_M_PERFORMANCE = "m_performance"
    const val THEME_LAMBORGHINI_LIME = "lamborghini_lime"
    const val THEME_FERRARI_ROSSO = "ferrari_rosso"
    const val THEME_GTR_CARBON_ORANGE = "gtr_carbon_orange"
    const val THEME_COPPER_BRONZE = "copper_bronze"
    const val THEME_OBSIDIAN_GOLD = "obsidian_gold"
    const val THEME_ELECTRIC_EV = "electric_ev"
    const val THEME_NORDIC_MINIMAL = "nordic_minimal"
    const val THEME_GRAPHITE_MONO = "graphite_mono"
    const val THEME_CUSTOM = "custom"
    const val SAVED_THEME_PREFIX = "saved:"

    const val DEFAULT_THEME_ID = THEME_COBALT_PRO
    const val DEFAULT_DAY_THEME_ID = THEME_DAYLIGHT_WHITE
    const val DEFAULT_NIGHT_THEME_ID = THEME_MAZDA_CRIMSON

    const val DEFAULT_CUSTOM_BG_HEX = "#111827"
    const val DEFAULT_CUSTOM_CARD_HEX = "#1E293B"
    const val DEFAULT_CUSTOM_ACCENT_HEX = "#38BDF8"

    val CUSTOM_QUICK_BG_SWATCHES: List<String> = listOf(
        "#F1F5F9", "#E2E8F0", "#071A40", "#181A1F", "#05231B",
        "#1A1208", "#06242E", "#160D2B", "#230B18", "#000000"
    )

    val CUSTOM_QUICK_CARD_SWATCHES: List<String> = listOf(
        "#FFFFFF", "#F8FAFC", "#FEF9C3", "#0F3D91", "#232730",
        "#0B4635", "#2B1D0E", "#0C4A5E", "#2A1854", "#141923"
    )

    val CUSTOM_QUICK_ACCENT_SWATCHES: List<String> = listOf(
        "#0284C7", "#38BDF8", "#2563EB", "#E11D48", "#10B981",
        "#F59E0B", "#22D3EE", "#C084FC", "#FB7185", "#00E5FF"
    )

    val CUSTOM_QUICK_TEXT_SWATCHES: List<String> = listOf(
        "#FFFFFF", "#0F172A", "#FFF7ED", "#DBEAFE", "#D1FAE5",
        "#FCE7F3", "#FACC15", "#38BDF8"
    )

    // 1) النهاري النقي (Daylight White — InfoCar Style)
    val DaylightWhite = CarMindColorPalette(
        id = THEME_DAYLIGHT_WHITE,
        nameArabic = "النهاري النقي",
        subtitleArabic = "ستايل InfoCar • ناصع وواضح للشمس",
        background = Color(0xFFF1F5F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE2E8F0),
        surfaceHighlight = Color(0xFFCBD5E1),
        cardBackground = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFF8FAFC),
        cardBorder = Color(0xFFCBD5E1),
        borderSubtle = Color(0xFFDCE3EC),
        primaryAccent = Color(0xFF0284C7),
        secondaryAccent = Color(0xFF0369A1),
        primaryContainer = Color(0xFFE0F2FE),
        onAccent = Color.White,
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF475569),
        needleColor = Color(0xFFDC2626),
        dangerColor = Color(0xFFDC2626),
        dangerContainer = Color(0xFFFEE2E2),
        onDanger = Color.White,
        successColor = Color(0xFF059669),
        successContainer = Color(0xFFD1FAE5),
        onSuccess = Color.White,
        warningColor = Color(0xFFD97706),
        warningContainer = Color(0xFFFEF3C7),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFFCBD5E1),
        gaugeTickMajor = Color(0xFF334155),
        gaugeTickMinor = Color(0xFF64748B),
        isLight = true
    )

    // 2) الأزرق الملكي (Cobalt Pro — Car Scanner Style)
    val CobaltPro = CarMindColorPalette(
        id = THEME_COBALT_PRO,
        nameArabic = "الأزرق الملكي",
        subtitleArabic = "ستايل Car Scanner • أزرق متدرج مشرق",
        background = Color(0xFF071A40),
        surface = Color(0xFF0A2458),
        surfaceElevated = Color(0xFF0E3275),
        surfaceHighlight = Color(0xFF15449A),
        cardBackground = Color(0xFF0F3D91),
        cardGradientEnd = Color(0xFF0A2A6B),
        cardBorder = Color(0xFF3B82F6),
        borderSubtle = Color(0xFF1E4EAE),
        primaryAccent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF60A5FA),
        primaryContainer = Color(0xFF0C357A),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFDBEAFE),
        textMuted = Color(0xFFBFDBFE),
        needleColor = Color(0xFFFF2A3C),
        dangerColor = Color(0xFFFF3B5C),
        dangerContainer = Color(0xFF4A0F22),
        onDanger = Color.White,
        successColor = Color(0xFF10B981),
        successContainer = Color(0xFF093A34),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF422F09),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF184699),
        gaugeTickMajor = Color(0xFFBAE6FD),
        gaugeTickMinor = Color(0xFF60A5FA),
        isLight = false
    )

    // 3) الفضي المعدني النهاري (Titanium Silver)
    val TitaniumSilver = CarMindColorPalette(
        id = THEME_TITANIUM_SILVER,
        nameArabic = "الفضي المعدني النهاري",
        subtitleArabic = "ألمنيوم هادئ بنصوص فحمية عميقة",
        background = Color(0xFFE2E8F0),
        surface = Color(0xFFF1F5F9),
        surfaceElevated = Color(0xFFCBD5E1),
        surfaceHighlight = Color(0xFFB8C4D4),
        cardBackground = Color(0xFFF8FAFC),
        cardGradientEnd = Color(0xFFEDF2F7),
        cardBorder = Color(0xFF94A3B8),
        borderSubtle = Color(0xFFCBD5E1),
        primaryAccent = Color(0xFF2563EB),
        secondaryAccent = Color(0xFF1D4ED8),
        primaryContainer = Color(0xFFDBEAFE),
        onAccent = Color.White,
        textPrimary = Color(0xFF1E293B),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF475569),
        needleColor = Color(0xFFDC2626),
        dangerColor = Color(0xFFDC2626),
        dangerContainer = Color(0xFFFEE2E2),
        onDanger = Color.White,
        successColor = Color(0xFF059669),
        successContainer = Color(0xFFD1FAE5),
        onSuccess = Color.White,
        warningColor = Color(0xFFD97706),
        warningContainer = Color(0xFFFEF3C7),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFFCBD5E1),
        gaugeTickMajor = Color(0xFF1E293B),
        gaugeTickMinor = Color(0xFF64748B),
        isLight = true
    )

    // 4) كوكبيت مازدا الرياضي (Mazda Crimson)
    val MazdaCrimson = CarMindColorPalette(
        id = THEME_MAZDA_CRIMSON,
        nameArabic = "كوكبيت مازدا الرياضي",
        subtitleArabic = "فحمي دافئ بحدود فضية وأحمر مازدا",
        background = Color(0xFF181A1F),
        surface = Color(0xFF1F2229),
        surfaceElevated = Color(0xFF2B303A),
        surfaceHighlight = Color(0xFF363C49),
        cardBackground = Color(0xFF232730),
        cardGradientEnd = Color(0xFF1C2028),
        cardBorder = Color(0xFF8C96A6),
        borderSubtle = Color(0xFF414957),
        primaryAccent = Color(0xFFE11D48),
        secondaryAccent = Color(0xFFFB7185),
        primaryContainer = Color(0xFF471222),
        onAccent = Color.White,
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFE2E8F0),
        textMuted = Color(0xFFCBD5E1),
        needleColor = Color(0xFFE11D48),
        dangerColor = Color(0xFFFF3B5C),
        dangerContainer = Color(0xFF4A101E),
        onDanger = Color.White,
        successColor = Color(0xFF10B981),
        successContainer = Color(0xFF0C3328),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFF59E0B),
        warningContainer = Color(0xFF3D2A09),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF323845),
        gaugeTickMajor = Color(0xFFE2E8F0),
        gaugeTickMinor = Color(0xFF64748B),
        isLight = false
    )

    // 5) الزمردي الكامل (Deep Emerald)
    val DeepEmerald = CarMindColorPalette(
        id = THEME_DEEP_EMERALD,
        nameArabic = "الزمردي الكامل",
        subtitleArabic = "غابة داكنة وبطاقات زمردية متدرجة",
        background = Color(0xFF05231B),
        surface = Color(0xFF083227),
        surfaceElevated = Color(0xFF0E4F3D),
        surfaceHighlight = Color(0xFF14644E),
        cardBackground = Color(0xFF0B4635),
        cardGradientEnd = Color(0xFF073125),
        cardBorder = Color(0xFF1AA37C),
        borderSubtle = Color(0xFF11634C),
        primaryAccent = Color(0xFF10B981),
        secondaryAccent = Color(0xFF34D399),
        primaryContainer = Color(0xFF0A3E2F),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFD1FAE5),
        textMuted = Color(0xFFA7F3D0),
        needleColor = Color(0xFF34D399),
        dangerColor = Color(0xFFFF4D6D),
        dangerContainer = Color(0xFF471222),
        onDanger = Color.White,
        successColor = Color(0xFF34D399),
        successContainer = Color(0xFF0B4535),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF40300A),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF125A45),
        gaugeTickMajor = Color(0xFFA7F3D0),
        gaugeTickMinor = Color(0xFF1F7D61),
        isLight = false
    )

    // 6) الكهرماني الفاخر (Luxury Amber — BMW / Porsche Style)
    val LuxuryAmber = CarMindColorPalette(
        id = THEME_LUXURY_AMBER,
        nameArabic = "الكهرماني الفاخر",
        subtitleArabic = "ستايل BMW / Porsche • دافئ لليل",
        background = Color(0xFF1A1208),
        surface = Color(0xFF23180B),
        surfaceElevated = Color(0xFF362411),
        surfaceHighlight = Color(0xFF473017),
        cardBackground = Color(0xFF2B1D0E),
        cardGradientEnd = Color(0xFF20150A),
        cardBorder = Color(0xFFAA6818),
        borderSubtle = Color(0xFF523618),
        primaryAccent = Color(0xFFF59E0B),
        secondaryAccent = Color(0xFFFBBF24),
        primaryContainer = Color(0xFF452C0A),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFF7ED),
        textSecondary = Color(0xFFFED7AA),
        textMuted = Color(0xFFFDBA74),
        needleColor = Color(0xFFF59E0B),
        dangerColor = Color(0xFFFF4557),
        dangerContainer = Color(0xFF4D1318),
        onDanger = Color.White,
        successColor = Color(0xFF22C55E),
        successContainer = Color(0xFF133A1D),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF4A3309),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF422C14),
        gaugeTickMajor = Color(0xFFFED7AA),
        gaugeTickMinor = Color(0xFF784E21),
        isLight = false
    )

    // 7) الأزرق المحيطي (Ocean Teal)
    val OceanTeal = CarMindColorPalette(
        id = THEME_OCEAN_TEAL,
        nameArabic = "الأزرق المحيطي",
        subtitleArabic = "بحري غني ولمسات سماوية ساطعة",
        background = Color(0xFF06242E),
        surface = Color(0xFF093442),
        surfaceElevated = Color(0xFF10556B),
        surfaceHighlight = Color(0xFF156984),
        cardBackground = Color(0xFF0C4A5E),
        cardGradientEnd = Color(0xFF083544),
        cardBorder = Color(0xFF1E9BB8),
        borderSubtle = Color(0xFF146179),
        primaryAccent = Color(0xFF22D3EE),
        secondaryAccent = Color(0xFF67E8F9),
        primaryContainer = Color(0xFF0B4154),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFCFFAFE),
        textMuted = Color(0xFFA5F3FC),
        needleColor = Color(0xFF22D3EE),
        dangerColor = Color(0xFFFF4D6D),
        dangerContainer = Color(0xFF4B1224),
        onDanger = Color.White,
        successColor = Color(0xFF2DD4BF),
        successContainer = Color(0xFF0C4544),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF40310B),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF145E77),
        gaugeTickMajor = Color(0xFFCFFAFE),
        gaugeTickMinor = Color(0xFF227B99),
        isLight = false
    )

    // 8) البنفسجي الفضائي (Cosmic Violet)
    val CosmicViolet = CarMindColorPalette(
        id = THEME_COSMIC_VIOLET,
        nameArabic = "البنفسجي الفضائي",
        subtitleArabic = "ليلي بنفسجي متدرج وأرجواني مشرق",
        background = Color(0xFF160D2B),
        surface = Color(0xFF1F123D),
        surfaceElevated = Color(0xFF341F66),
        surfaceHighlight = Color(0xFF432982),
        cardBackground = Color(0xFF2A1854),
        cardGradientEnd = Color(0xFF1E113D),
        cardBorder = Color(0xFF8B5CF6),
        borderSubtle = Color(0xFF482B8A),
        primaryAccent = Color(0xFFC084FC),
        secondaryAccent = Color(0xFFE879F9),
        primaryContainer = Color(0xFF391E70),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFF3E8FF),
        textMuted = Color(0xFFE9D5FF),
        needleColor = Color(0xFFE879F9),
        dangerColor = Color(0xFFFF4D6D),
        dangerContainer = Color(0xFF4D1125),
        onDanger = Color.White,
        successColor = Color(0xFF34D399),
        successContainer = Color(0xFF123F38),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF422C10),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF3D2477),
        gaugeTickMajor = Color(0xFFF3E8FF),
        gaugeTickMinor = Color(0xFF6B46BD),
        isLight = false
    )

    // 9) الوردي النيوني (Sunset Coral)
    val SunsetCoral = CarMindColorPalette(
        id = THEME_SUNSET_CORAL,
        nameArabic = "الوردي النيوني",
        subtitleArabic = "عنابي غني وإضاءة مرجانية واضحة",
        background = Color(0xFF230B18),
        surface = Color(0xFF310F21),
        surfaceElevated = Color(0xFF56193A),
        surfaceHighlight = Color(0xFF6A2148),
        cardBackground = Color(0xFF45142E),
        cardGradientEnd = Color(0xFF300D20),
        cardBorder = Color(0xFFD94A82),
        borderSubtle = Color(0xFF6E244B),
        primaryAccent = Color(0xFFFB7185),
        secondaryAccent = Color(0xFFF472B6),
        primaryContainer = Color(0xFF5E1B3B),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFFFE4E6),
        textMuted = Color(0xFFFECDD3),
        needleColor = Color(0xFFFB7185),
        dangerColor = Color(0xFFFF2E4C),
        dangerContainer = Color(0xFF5C0D20),
        onDanger = Color.White,
        successColor = Color(0xFF34D399),
        successContainer = Color(0xFF143E32),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF4C2C10),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF611E42),
        gaugeTickMajor = Color(0xFFFFE4E6),
        gaugeTickMinor = Color(0xFF9E3A6B),
        isLight = false
    )

    // 10) التباين الليلي الفائق (OLED High-Contrast)
    val OledHighContrast = CarMindColorPalette(
        id = THEME_OLED_HIGH_CONTRAST,
        nameArabic = "التباين الليلي الفائق",
        subtitleArabic = "OLED صافي بحدود ساطعة وأرقام مضيئة",
        background = Color(0xFF000000),
        surface = Color(0xFF0B0E14),
        surfaceElevated = Color(0xFF1B2230),
        surfaceHighlight = Color(0xFF242E40),
        cardBackground = Color(0xFF141923),
        cardGradientEnd = Color(0xFF0B0F16),
        cardBorder = Color(0xFF56729B),
        borderSubtle = Color(0xFF2C3B52),
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF60A5FA),
        primaryContainer = Color(0xFF0B2F3D),
        onAccent = Color(0xFF0F172A),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFE2E8F0),
        textMuted = Color(0xFFCBD5E1),
        needleColor = Color(0xFFFF2E4C),
        dangerColor = Color(0xFFFF3B5C),
        dangerContainer = Color(0xFF420D19),
        onDanger = Color.White,
        successColor = Color(0xFF10B981),
        successContainer = Color(0xFF0A3327),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFFB300),
        warningContainer = Color(0xFF3B2805),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF253042),
        gaugeTickMajor = Color(0xFFFFFFFF),
        gaugeTickMinor = Color(0xFF64748B),
        isLight = false
    )

    // Sport Mode Palette — always high-contrast racing crimson cockpit
    val SportModePalette = CarMindColorPalette(
        id = "sport_mode",
        nameArabic = "وضع السبورت الرياضي",
        subtitleArabic = "تباين حلبات سباق أحمر عالي الوضوح",
        background = Color(0xFF14070C),
        surface = Color(0xFF1E0910),
        surfaceElevated = Color(0xFF330F1B),
        surfaceHighlight = Color(0xFF441424),
        cardBackground = Color(0xFF280B15),
        cardGradientEnd = Color(0xFF19070D),
        cardBorder = Color(0xFFFF4D6D),
        borderSubtle = Color(0xFF6E1D33),
        primaryAccent = Color(0xFFFF2E4C),
        secondaryAccent = Color(0xFFFF758F),
        primaryContainer = Color(0xFF541122),
        onAccent = Color.White,
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFFFE4E8),
        textMuted = Color(0xFFFECDD3),
        needleColor = Color(0xFFFF2E4C),
        dangerColor = Color(0xFFFF2E4C),
        dangerContainer = Color(0xFF590D1D),
        onDanger = Color.White,
        successColor = Color(0xFF10B981),
        successContainer = Color(0xFF14382A),
        onSuccess = Color(0xFF0F172A),
        warningColor = Color(0xFFFBBF24),
        warningContainer = Color(0xFF4A2E08),
        onWarning = Color(0xFF0F172A),
        gaugeTrack = Color(0xFF4A1826),
        gaugeTickMajor = Color(0xFFFFFFFF),
        gaugeTickMinor = Color(0xFF9E445A),
        isLight = false,
        isSportMode = true
    )

    // Sunlight Boost Palette — Maximum daylight readability override
    val SunlightBoostPalette = DaylightWhite.copy(
        id = "sunlight_boost",
        nameArabic = "وضع الشمس الحارقة",
        subtitleArabic = "أقصى تباين وسطوع لقراءة الشمس المباشرة",
        background = Color(0xFFF8FAFC),
        cardBackground = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFFFFFFF),
        cardBorder = Color(0xFF475569),
        borderSubtle = Color(0xFF94A3B8),
        primaryAccent = Color(0xFF0369A1),
        secondaryAccent = Color(0xFF0284C7),
        primaryContainer = Color(0xFFBAE6FD),
        textPrimary = Color(0xFF000000),
        textSecondary = Color(0xFF0F172A),
        textMuted = Color(0xFF334155),
        gaugeTrack = Color(0xFFCBD5E1),
        gaugeTickMajor = Color(0xFF000000),
        gaugeTickMinor = Color(0xFF475569),
        isLight = true,
        category = CarThemeCategory.DAYLIGHT,
        isSunlightBoost = true
    )

    private fun deriveAutomotivePalette(
        id: String,
        nameArabic: String,
        subtitleArabic: String,
        category: CarThemeCategory,
        isLight: Boolean,
        background: Color,
        cardBackground: Color,
        primaryAccent: Color,
        needleColor: Color,
        textPrimary: Color? = null,
        cardBorder: Color? = null,
        dangerColor: Color = if (isLight) Color(0xFFDC2626) else Color(0xFFFF3B5C),
        successColor: Color = if (isLight) Color(0xFF059669) else Color(0xFF10B981),
        warningColor: Color = if (isLight) Color(0xFFD97706) else Color(0xFFFBBF24)
    ): CarMindColorPalette {
        val resolvedText = textPrimary ?: if (isLight) Color(0xFF0F172A) else Color(0xFFFFFFFF)
        val secondaryText = blendColors(cardBackground, resolvedText, 0.82f)
        val mutedText = blendColors(cardBackground, resolvedText, 0.66f)
        val surface = if (isLight) {
            blendColors(background, Color.White, 0.55f)
        } else {
            blendColors(background, cardBackground, 0.45f)
        }
        val surfaceElevated = if (isLight) {
            blendColors(cardBackground, background, 0.45f)
        } else {
            blendColors(cardBackground, Color.White, 0.08f)
        }
        val surfaceHighlight = if (isLight) {
            blendColors(cardBackground, background, 0.65f)
        } else {
            blendColors(cardBackground, Color.White, 0.14f)
        }
        val cardGradientEnd = if (isLight) {
            blendColors(cardBackground, Color(0xFFCBD5E1), 0.18f)
        } else {
            blendColors(cardBackground, Color.Black, 0.28f)
        }
        val resolvedBorder = cardBorder ?: if (isLight) {
            blendColors(cardBackground, Color(0xFF475569), 0.42f)
        } else {
            blendColors(blendColors(cardBackground, primaryAccent, 0.34f), Color.White, 0.16f)
        }
        val borderSubtle = if (isLight) {
            blendColors(cardBackground, Color(0xFF64748B), 0.26f)
        } else {
            blendColors(cardBackground, Color.White, 0.18f)
        }
        val secondaryAccent = if (isLight) {
            blendColors(primaryAccent, Color.Black, 0.18f)
        } else {
            blendColors(primaryAccent, Color.White, 0.22f)
        }
        val primaryContainer = blendColors(cardBackground, primaryAccent, if (isLight) 0.14f else 0.24f)
        val dangerContainer = blendColors(cardBackground, dangerColor, if (isLight) 0.13f else 0.24f)
        val successContainer = blendColors(cardBackground, successColor, if (isLight) 0.13f else 0.24f)
        val warningContainer = blendColors(cardBackground, warningColor, if (isLight) 0.14f else 0.24f)
        val gaugeTrack = if (isLight) {
            blendColors(cardBackground, Color(0xFF94A3B8), 0.42f)
        } else {
            blendColors(cardBackground, Color.White, 0.16f)
        }
        val gaugeTickMinor = if (isLight) {
            blendColors(cardBackground, Color(0xFF475569), 0.45f)
        } else {
            blendColors(cardBackground, Color.White, 0.30f)
        }

        return CarMindColorPalette(
            id = id,
            nameArabic = nameArabic,
            subtitleArabic = subtitleArabic,
            background = background,
            surface = surface,
            surfaceElevated = surfaceElevated,
            surfaceHighlight = surfaceHighlight,
            cardBackground = cardBackground,
            cardGradientEnd = cardGradientEnd,
            cardBorder = resolvedBorder,
            borderSubtle = borderSubtle,
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            primaryContainer = primaryContainer,
            onAccent = computeOnColor(primaryAccent),
            textPrimary = resolvedText,
            textSecondary = secondaryText,
            textMuted = mutedText,
            needleColor = needleColor,
            dangerColor = dangerColor,
            dangerContainer = dangerContainer,
            onDanger = computeOnColor(dangerColor),
            successColor = successColor,
            successContainer = successContainer,
            onSuccess = computeOnColor(successColor),
            warningColor = warningColor,
            warningContainer = warningContainer,
            onWarning = computeOnColor(warningColor),
            gaugeTrack = gaugeTrack,
            gaugeTickMajor = secondaryText,
            gaugeTickMinor = gaugeTickMinor,
            isLight = isLight,
            category = category
        )
    }

    // 11) الصحراوي النهاري (Desert Sand Light)
    val DesertSandLight = deriveAutomotivePalette(
        id = THEME_DESERT_SAND_LIGHT,
        nameArabic = "الصحراوي النهاري",
        subtitleArabic = "رملي دافئ مخفف للوهج في شمس الظهر",
        category = CarThemeCategory.DAYLIGHT,
        isLight = true,
        background = Color(0xFFF5EFE6),
        cardBackground = Color(0xFFFFFDF9),
        primaryAccent = Color(0xFFB45309),
        needleColor = Color(0xFFDC2626),
        textPrimary = Color(0xFF1C1917),
        cardBorder = Color(0xFFD6C7B2)
    )

    // 12) الجليدي الساطع (Arctic Ice Light)
    val ArcticIceLight = deriveAutomotivePalette(
        id = THEME_ARCTIC_ICE_LIGHT,
        nameArabic = "الجليدي الساطع",
        subtitleArabic = "سماوي نقي ووضوح ممتاز لشاشات السيارة",
        category = CarThemeCategory.DAYLIGHT,
        isLight = true,
        background = Color(0xFFE6F3FA),
        cardBackground = Color(0xFFFFFFFF),
        primaryAccent = Color(0xFF0369A1),
        needleColor = Color(0xFFEA580C),
        textPrimary = Color(0xFF0C4A6E),
        cardBorder = Color(0xFF93C5FD)
    )

    // 13) النعناعي النهاري (Emerald Daylight)
    val EmeraldDaylight = deriveAutomotivePalette(
        id = THEME_EMERALD_DAYLIGHT,
        nameArabic = "النعناعي النهاري",
        subtitleArabic = "أخضر نقي مريح للعين في القيادة النهارية",
        category = CarThemeCategory.DAYLIGHT,
        isLight = true,
        background = Color(0xFFECFDF5),
        cardBackground = Color(0xFFFFFFFF),
        primaryAccent = Color(0xFF059669),
        needleColor = Color(0xFFE11D48),
        textPrimary = Color(0xFF064E3B),
        cardBorder = Color(0xFFA7F3D0)
    )

    // 14) الورقي الهادئ (Warm Paper Minimal)
    val WarmPaperMinimal = deriveAutomotivePalette(
        id = THEME_WARM_PAPER_MINIMAL,
        nameArabic = "الورقي البسيط",
        subtitleArabic = "تبسيط نهاري نظيف بدون تشتيت",
        category = CarThemeCategory.MINIMAL,
        isLight = true,
        background = Color(0xFFFAF8F5),
        cardBackground = Color(0xFFFFFFFF),
        primaryAccent = Color(0xFF334155),
        needleColor = Color(0xFFD97706),
        textPrimary = Color(0xFF0F172A),
        cardBorder = Color(0xFFD6D3D1)
    )

    // 15) الرؤية الليلية HUD (Night Vision Green)
    val NightVisionGreen = deriveAutomotivePalette(
        id = THEME_NIGHT_VISION_GREEN,
        nameArabic = "الرؤية الليلية HUD",
        subtitleArabic = "أخضر خافت على أسود لقيادة ليلية مريحة",
        category = CarThemeCategory.NIGHT,
        isLight = false,
        background = Color(0xFF030905),
        cardBackground = Color(0xFF08160C),
        primaryAccent = Color(0xFF22C55E),
        needleColor = Color(0xFF4ADE80),
        textPrimary = Color(0xFFDCFCE7),
        cardBorder = Color(0xFF166534)
    )

    // 16) قمرة المقاتلة الليلية (Red Cockpit Stealth)
    val RedCockpitStealth = deriveAutomotivePalette(
        id = THEME_RED_COCKPIT_STEALTH,
        nameArabic = "قمرة المقاتلة الليلية",
        subtitleArabic = "أحمر خافت يحافظ على رؤية الطريق ليلاً",
        category = CarThemeCategory.NIGHT,
        isLight = false,
        background = Color(0xFF090304),
        cardBackground = Color(0xFF150609),
        primaryAccent = Color(0xFFEF4444),
        needleColor = Color(0xFFFF3B30),
        textPrimary = Color(0xFFFEE2E2),
        cardBorder = Color(0xFF7F1D1D)
    )

    // 17) ياقوت منتصف الليل (Midnight Sapphire)
    val MidnightSapphire = deriveAutomotivePalette(
        id = THEME_MIDNIGHT_SAPPHIRE,
        nameArabic = "ياقوت منتصف الليل",
        subtitleArabic = "كحلي عميق متزن وأزرق مشرق ناعم",
        category = CarThemeCategory.NIGHT,
        isLight = false,
        background = Color(0xFF050B18),
        cardBackground = Color(0xFF0C1730),
        primaryAccent = Color(0xFF60A5FA),
        needleColor = Color(0xFF38BDF8),
        textPrimary = Color(0xFFF0F9FF),
        cardBorder = Color(0xFF1E3A8A)
    )

    // 18) السحابي الليلي (Moonlight Slate)
    val MoonlightSlate = deriveAutomotivePalette(
        id = THEME_MOONLIGHT_SLATE,
        nameArabic = "السحابي الليلي",
        subtitleArabic = "رمادي مزرق هادئ بتباين لافت للنظر",
        category = CarThemeCategory.NIGHT,
        isLight = false,
        background = Color(0xFF11151C),
        cardBackground = Color(0xFF1C222D),
        primaryAccent = Color(0xFF93C5FD),
        needleColor = Color(0xFFF97316),
        textPrimary = Color(0xFFF8FAFC),
        cardBorder = Color(0xFF475569)
    )

    // 19) بورش كرونو (Porsche Guards)
    val PorscheGuards = deriveAutomotivePalette(
        id = THEME_PORSCHE_GUARDS,
        nameArabic = "بورش كرونو الرياضي",
        subtitleArabic = "طابع سباق أسود مطفي وأحمر وإبرة صفراء",
        category = CarThemeCategory.SPORT,
        isLight = false,
        background = Color(0xFF0E0E10),
        cardBackground = Color(0xFF1A1A1F),
        primaryAccent = Color(0xFFFF3B30),
        needleColor = Color(0xFFFACC15),
        textPrimary = Color(0xFFFFFFFF),
        cardBorder = Color(0xFF52525B)
    )

    // 20) إم سبورت (M Performance)
    val MPerformance = deriveAutomotivePalette(
        id = THEME_M_PERFORMANCE,
        nameArabic = "أسلوب M الرياضي",
        subtitleArabic = "أزرق سماوي ساطع وإبرة قرمزية داكنة",
        category = CarThemeCategory.SPORT,
        isLight = false,
        background = Color(0xFF0A0F18),
        cardBackground = Color(0xFF131C2B),
        primaryAccent = Color(0xFF00A8E8),
        needleColor = Color(0xFFFF1E42),
        textPrimary = Color(0xFFFFFFFF),
        cardBorder = Color(0xFF2563EB)
    )

    // 21) لامبو نيون (Lamborghini Lime)
    val LamborghiniLime = deriveAutomotivePalette(
        id = THEME_LAMBORGHINI_LIME,
        nameArabic = "لامبو فيردي نيون",
        subtitleArabic = "كربون داكن وأخضر ليموني ساطع للعدادات",
        category = CarThemeCategory.SPORT,
        isLight = false,
        background = Color(0xFF090B09),
        cardBackground = Color(0xFF141914),
        primaryAccent = Color(0xFF84CC16),
        needleColor = Color(0xFFA3E635),
        textPrimary = Color(0xFFF7FEE7),
        cardBorder = Color(0xFF4D7C0F)
    )

    // 22) فيراري روسو (Ferrari Rosso)
    val FerrariRosso = deriveAutomotivePalette(
        id = THEME_FERRARI_ROSSO,
        nameArabic = "روسو مودينا الكلاسيكي",
        subtitleArabic = "أصفر حلبات وإبرة سباق حمراء واضحة",
        category = CarThemeCategory.SPORT,
        isLight = false,
        background = Color(0xFF0C0A09),
        cardBackground = Color(0xFF191614),
        primaryAccent = Color(0xFFFACC15),
        needleColor = Color(0xFFEF4444),
        textPrimary = Color(0xFFFFFFFF),
        cardBorder = Color(0xFF78716C)
    )

    // 23) GT-R كربون برتقالي (GT-R Carbon Orange)
    val GtRCarbonOrange = deriveAutomotivePalette(
        id = THEME_GTR_CARBON_ORANGE,
        nameArabic = "تيربو كربون برتقالي",
        subtitleArabic = "فحمي داكن ولمسات GT برتقالية حادة",
        category = CarThemeCategory.SPORT,
        isLight = false,
        background = Color(0xFF0F1014),
        cardBackground = Color(0xFF1A1C24),
        primaryAccent = Color(0xFFFF6B00),
        needleColor = Color(0xFFFF8A00),
        textPrimary = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFEA580C)
    )

    // 24) النحاسي الفاخر (Copper Bronze)
    val CopperBronze = deriveAutomotivePalette(
        id = THEME_COPPER_BRONZE,
        nameArabic = "النحاسي البرونزي",
        subtitleArabic = "إسبريسو دافئ ولمسات معدنية برونزية",
        category = CarThemeCategory.RICH,
        isLight = false,
        background = Color(0xFF18110D),
        cardBackground = Color(0xFF261A13),
        primaryAccent = Color(0xFFE07A5F),
        needleColor = Color(0xFFF4A261),
        textPrimary = Color(0xFFFFF7ED),
        cardBorder = Color(0xFF9A3412)
    )

    // 25) الأسود الذهبي (Obsidian Gold)
    val ObsidianGold = deriveAutomotivePalette(
        id = THEME_OBSIDIAN_GOLD,
        nameArabic = "الأوبسيديان الذهبي",
        subtitleArabic = "أسود فخم بحدود وتفاصيل ذهبية لامعة",
        category = CarThemeCategory.RICH,
        isLight = false,
        background = Color(0xFF0A0908),
        cardBackground = Color(0xFF171411),
        primaryAccent = Color(0xFFEAB308),
        needleColor = Color(0xFFF59E0B),
        textPrimary = Color(0xFFFEFCE8),
        cardBorder = Color(0xFFA16207)
    )

    // 26) الكهربائي المستقبلي (Electric EV)
    val ElectricEV = deriveAutomotivePalette(
        id = THEME_ELECTRIC_EV,
        nameArabic = "سايبر سيان الكهربائي",
        subtitleArabic = "أزرق مستقبلي وتوهج سيان فائق الوضوح",
        category = CarThemeCategory.RICH,
        isLight = false,
        background = Color(0xFF06131F),
        cardBackground = Color(0xFF0B2236),
        primaryAccent = Color(0xFF00F0FF),
        needleColor = Color(0xFF38BDF8),
        textPrimary = Color(0xFFECFEFF),
        cardBorder = Color(0xFF0284C7)
    )

    // 27) الأسكندنافي البسيط (Nordic Minimal)
    val NordicMinimal = deriveAutomotivePalette(
        id = THEME_NORDIC_MINIMAL,
        nameArabic = "الأسكندنافي البسيط",
        subtitleArabic = "رمادي مطفي هادئ بأناقة بسيطة ونظيفة",
        category = CarThemeCategory.MINIMAL,
        isLight = false,
        background = Color(0xFF141619),
        cardBackground = Color(0xFF1E2126),
        primaryAccent = Color(0xFFCBD5E1),
        needleColor = Color(0xFF38BDF8),
        textPrimary = Color(0xFFF8FAFC),
        cardBorder = Color(0xFF475569)
    )

    // 28) الجرافيتي الأحادي (Graphite Mono)
    val GraphiteMono = deriveAutomotivePalette(
        id = THEME_GRAPHITE_MONO,
        nameArabic = "الجرافيتي الأحادي",
        subtitleArabic = "أحادية احترافية بتباين أبيض وأسود ناصع",
        category = CarThemeCategory.MINIMAL,
        isLight = false,
        background = Color(0xFF0D0E10),
        cardBackground = Color(0xFF17191C),
        primaryAccent = Color(0xFFE2E8F0),
        needleColor = Color(0xFFFFFFFF),
        textPrimary = Color(0xFFFFFFFF),
        cardBorder = Color(0xFF64748B)
    )

    val FULL_THEMES: List<CarMindColorPalette> = listOf(
        DaylightWhite.copy(category = CarThemeCategory.DAYLIGHT),
        DesertSandLight,
        ArcticIceLight,
        EmeraldDaylight,
        TitaniumSilver.copy(category = CarThemeCategory.DAYLIGHT),
        WarmPaperMinimal,
        CobaltPro.copy(category = CarThemeCategory.RICH),
        MazdaCrimson.copy(category = CarThemeCategory.SPORT),
        PorscheGuards,
        MPerformance,
        FerrariRosso,
        GtRCarbonOrange,
        LamborghiniLime,
        DeepEmerald.copy(category = CarThemeCategory.RICH),
        LuxuryAmber.copy(category = CarThemeCategory.NIGHT),
        MidnightSapphire,
        NightVisionGreen,
        RedCockpitStealth,
        MoonlightSlate,
        OledHighContrast.copy(category = CarThemeCategory.NIGHT),
        OceanTeal.copy(category = CarThemeCategory.RICH),
        ElectricEV,
        CosmicViolet.copy(category = CarThemeCategory.RICH),
        SunsetCoral.copy(category = CarThemeCategory.RICH),
        CopperBronze,
        ObsidianGold,
        NordicMinimal,
        GraphiteMono
    )

    val DefaultPalette: CarMindColorPalette = CobaltPro

    fun findBuiltInById(id: String?): CarMindColorPalette? =
        FULL_THEMES.firstOrNull { it.id == id }

    fun blendColors(from: Color, to: Color, fraction: Float): Color {
        val f = fraction.coerceIn(0f, 1f)
        return Color(
            red = from.red * (1f - f) + to.red * f,
            green = from.green * (1f - f) + to.green * f,
            blue = from.blue * (1f - f) + to.blue * f,
            alpha = from.alpha * (1f - f) + to.alpha * f
        )
    }

    fun contrastRatio(c1: Color, c2: Color): Float {
        val l1 = c1.luminance()
        val l2 = c2.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    /**
     * Auto-Contrast rule using Color.luminance(): selects #0F172A on bright/yellow/white surfaces
     * and pure #FFFFFF on dark surfaces.
     */
    fun computeAutoTextColor(surfaceColor: Color): Color {
        val darkInk = Color(0xFF0F172A)
        return if (surfaceColor.luminance() > 0.32f ||
            contrastRatio(darkInk, surfaceColor) > contrastRatio(Color.White, surfaceColor) + 1.2f
        ) {
            darkInk
        } else {
            Color.White
        }
    }

    fun computeOnColor(background: Color): Color = computeAutoTextColor(background)

    fun colorToHexRgb(color: Color): String {
        val rgb = color.toArgb() and 0x00FFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }

    fun buildCustomPalette(
        backgroundHex: String,
        cardHex: String,
        accentHex: String,
        textHex: String? = null,
        id: String = THEME_CUSTOM,
        nameArabic: String = "ثيم مخصص",
        subtitleArabic: String = "ألوانك المختارة مع التباين الذكي"
    ): CarMindColorPalette {
        val bg = CarThemePresets.parseColorOrDefault(backgroundHex, Color(0xFF111827))
        val card = CarThemePresets.parseColorOrDefault(cardHex, Color(0xFF1E293B))
        val accent = CarThemePresets.parseColorOrDefault(accentHex, Color(0xFF38BDF8))

        val isLightCard = computeAutoTextColor(card) == Color(0xFF0F172A)
        val isLightBg = bg.luminance() > 0.34f
        val isLightOverall = isLightCard

        val manualText = CarThemePresets.normalizeHexOrNull(textHex)?.let {
            CarThemePresets.parseColorOrDefault(it)
        }
        val primaryText = manualText ?: if (isLightCard) Color(0xFF0F172A) else Color.White
        val secondaryText = blendColors(card, primaryText, 0.80f)
        val mutedText = blendColors(card, primaryText, 0.65f)

        val surface = if (isLightBg) {
            blendColors(bg, Color.White, 0.50f)
        } else {
            blendColors(bg, card, 0.45f)
        }
        val surfaceElevated = if (isLightCard) {
            blendColors(card, bg, 0.45f)
        } else {
            blendColors(card, Color.White, 0.08f)
        }
        val surfaceHighlight = if (isLightCard) {
            blendColors(card, bg, 0.65f)
        } else {
            blendColors(card, Color.White, 0.14f)
        }
        val cardGradientEnd = if (isLightCard) {
            blendColors(card, Color(0xFFCBD5E1), 0.18f)
        } else {
            blendColors(card, Color.Black, 0.28f)
        }
        val cardBorder = if (isLightCard) {
            blendColors(card, Color(0xFF475569), 0.45f)
        } else {
            blendColors(blendColors(card, accent, 0.35f), Color.White, 0.18f)
        }
        val borderSubtle = if (isLightCard) {
            blendColors(card, Color(0xFF64748B), 0.28f)
        } else {
            blendColors(card, Color.White, 0.22f)
        }

        val secondaryAccent = if (isLightCard) {
            blendColors(accent, Color.Black, 0.16f)
        } else {
            blendColors(accent, Color.White, 0.24f)
        }
        val primaryContainer = blendColors(card, accent, if (isLightCard) 0.14f else 0.24f)
        val onAccent = computeOnColor(accent)

        val danger = if (isLightCard) Color(0xFFDC2626) else Color(0xFFFF3B5C)
        val success = if (isLightCard) Color(0xFF059669) else Color(0xFF10B981)
        val warning = if (isLightCard) Color(0xFFD97706) else Color(0xFFFBBF24)

        val dangerContainer = blendColors(card, danger, if (isLightCard) 0.13f else 0.24f)
        val successContainer = blendColors(card, success, if (isLightCard) 0.13f else 0.24f)
        val warningContainer = blendColors(card, warning, if (isLightCard) 0.14f else 0.24f)

        val gaugeTrack = if (isLightCard) {
            blendColors(card, Color(0xFF94A3B8), 0.42f)
        } else {
            blendColors(card, Color.White, 0.16f)
        }
        val gaugeMajor = secondaryText
        val gaugeMinor = if (isLightCard) {
            blendColors(card, Color(0xFF475569), 0.45f)
        } else {
            blendColors(card, Color.White, 0.32f)
        }

        return CarMindColorPalette(
            id = id,
            nameArabic = nameArabic,
            subtitleArabic = subtitleArabic,
            background = bg,
            surface = surface,
            surfaceElevated = surfaceElevated,
            surfaceHighlight = surfaceHighlight,
            cardBackground = card,
            cardGradientEnd = cardGradientEnd,
            cardBorder = cardBorder,
            borderSubtle = borderSubtle,
            primaryAccent = accent,
            secondaryAccent = secondaryAccent,
            primaryContainer = primaryContainer,
            onAccent = onAccent,
            textPrimary = primaryText,
            textSecondary = secondaryText,
            textMuted = mutedText,
            needleColor = accent,
            dangerColor = danger,
            dangerContainer = dangerContainer,
            onDanger = computeOnColor(danger),
            successColor = success,
            successContainer = successContainer,
            onSuccess = computeOnColor(success),
            warningColor = warning,
            warningContainer = warningContainer,
            onWarning = computeOnColor(warning),
            gaugeTrack = gaugeTrack,
            gaugeTickMajor = gaugeMajor,
            gaugeTickMinor = gaugeMinor,
            isLight = isLightOverall
        )
    }

    fun isDaytimeHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean =
        hourOfDay in 6..17

    fun resolveThemeById(
        themeId: String,
        customSpec: CustomThemePaletteSpec,
        savedSpecs: List<CustomThemePaletteSpec>
    ): CarMindColorPalette {
        if (themeId == THEME_CUSTOM) {
            return buildCustomPalette(
                backgroundHex = customSpec.backgroundHex,
                cardHex = customSpec.cardHex,
                accentHex = customSpec.accentHex,
                textHex = customSpec.textHex,
                id = THEME_CUSTOM,
                nameArabic = "ثيم مخصص"
            )
        }
        if (themeId.startsWith(SAVED_THEME_PREFIX)) {
            val savedId = themeId.removePrefix(SAVED_THEME_PREFIX)
            val saved = savedSpecs.firstOrNull { it.id == savedId }
            if (saved != null) {
                return buildCustomPalette(
                    backgroundHex = saved.backgroundHex,
                    cardHex = saved.cardHex,
                    accentHex = saved.accentHex,
                    textHex = saved.textHex,
                    id = "$SAVED_THEME_PREFIX${saved.id}",
                    nameArabic = saved.name,
                    subtitleArabic = "ثيم محفوظ من اختيارك"
                )
            }
        }
        return findBuiltInById(themeId) ?: DefaultPalette
    }

    /**
     * Applies optional user-chosen Accent, Needle, Warning, and Danger color overrides
     * while preserving contrast (`onAccent`, `onWarning`, `onDanger`, and subtle containers).
     */
    fun applyColorOverrides(
        base: CarMindColorPalette,
        accentOverrideHex: String? = null,
        needleOverrideHex: String? = null,
        warningOverrideHex: String? = null,
        dangerOverrideHex: String? = null
    ): CarMindColorPalette {
        val accentHex = CarThemePresets.normalizeHexOrNull(accentOverrideHex)
        val needleHex = CarThemePresets.normalizeHexOrNull(needleOverrideHex)
        val warningHex = CarThemePresets.normalizeHexOrNull(warningOverrideHex)
        val dangerHex = CarThemePresets.normalizeHexOrNull(dangerOverrideHex)
        if (accentHex == null && needleHex == null && warningHex == null && dangerHex == null) {
            return base
        }

        val resolvedAccent = accentHex?.let { CarThemePresets.parseColorOrDefault(it, base.primaryAccent) }
            ?: base.primaryAccent
        val resolvedSecondaryAccent = if (accentHex != null) {
            if (base.isLight) blendColors(resolvedAccent, Color.Black, 0.16f)
            else blendColors(resolvedAccent, Color.White, 0.22f)
        } else {
            base.secondaryAccent
        }
        val resolvedPrimaryContainer = if (accentHex != null) {
            blendColors(base.cardBackground, resolvedAccent, if (base.isLight) 0.14f else 0.24f)
        } else {
            base.primaryContainer
        }

        val resolvedNeedle = needleHex?.let { CarThemePresets.parseColorOrDefault(it, base.needleColor) }
            ?: base.needleColor

        val resolvedWarning = warningHex?.let { CarThemePresets.parseColorOrDefault(it, base.warningColor) }
            ?: base.warningColor
        val resolvedWarningContainer = if (warningHex != null) {
            blendColors(base.cardBackground, resolvedWarning, if (base.isLight) 0.14f else 0.24f)
        } else {
            base.warningContainer
        }

        val resolvedDanger = dangerHex?.let { CarThemePresets.parseColorOrDefault(it, base.dangerColor) }
            ?: base.dangerColor
        val resolvedDangerContainer = if (dangerHex != null) {
            blendColors(base.cardBackground, resolvedDanger, if (base.isLight) 0.13f else 0.24f)
        } else {
            base.dangerContainer
        }

        return base.copy(
            primaryAccent = resolvedAccent,
            secondaryAccent = resolvedSecondaryAccent,
            primaryContainer = resolvedPrimaryContainer,
            onAccent = computeOnColor(resolvedAccent),
            needleColor = resolvedNeedle,
            warningColor = resolvedWarning,
            warningContainer = resolvedWarningContainer,
            onWarning = computeOnColor(resolvedWarning),
            dangerColor = resolvedDanger,
            dangerContainer = resolvedDangerContainer,
            onDanger = computeOnColor(resolvedDanger)
        )
    }

    fun resolvePalette(
        selectedThemeId: String,
        customSpec: CustomThemePaletteSpec,
        savedSpecs: List<CustomThemePaletteSpec>,
        isSportMode: Boolean = false,
        sunlightBoostActive: Boolean = false,
        autoDayNightEnabled: Boolean = false,
        autoDayThemeId: String = DEFAULT_DAY_THEME_ID,
        autoNightThemeId: String = DEFAULT_NIGHT_THEME_ID,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        accentOverrideHex: String? = null,
        needleOverrideHex: String? = null,
        warningOverrideHex: String? = null,
        dangerOverrideHex: String? = null
    ): CarMindColorPalette {
        if (isSportMode) return SportModePalette
        if (sunlightBoostActive) return SunlightBoostPalette

        val effectiveId = if (autoDayNightEnabled) {
            if (isDaytimeHour(hourOfDay)) autoDayThemeId else autoNightThemeId
        } else {
            selectedThemeId
        }
        val base = resolveThemeById(effectiveId, customSpec, savedSpecs)
        return applyColorOverrides(
            base = base,
            accentOverrideHex = accentOverrideHex,
            needleOverrideHex = needleOverrideHex,
            warningOverrideHex = warningOverrideHex,
            dangerOverrideHex = dangerOverrideHex
        )
    }
}

/**
 * Dynamic automotive palette container synchronized with the currently active Full Visual Theme,
 * Custom Theme, Sport Mode, or Sunlight Boost.
 */
object CarColors {
    private var activePaletteState by mutableStateOf(CarThemeCatalog.DefaultPalette)

    val activePalette: CarMindColorPalette
        get() = activePaletteState

    val Background: Color
        get() = activePaletteState.background

    val Surface: Color
        get() = activePaletteState.surface

    val SurfaceElevated: Color
        get() = activePaletteState.surfaceElevated

    val SurfaceHighlight: Color
        get() = activePaletteState.surfaceHighlight

    val CardBackground: Color
        get() = activePaletteState.cardBackground

    val CardGradientEnd: Color
        get() = activePaletteState.cardGradientEnd

    val Border: Color
        get() = activePaletteState.cardBorder

    val BorderSubtle: Color
        get() = activePaletteState.borderSubtle

    // Primary Accent (kept as `Cyan` alias for full compatibility across existing screens)
    val Cyan: Color
        get() = activePaletteState.primaryAccent

    val SecondaryAccent: Color
        get() = activePaletteState.secondaryAccent

    val CyanContainer: Color
        get() = activePaletteState.primaryContainer

    val OnAccent: Color
        get() = activePaletteState.onAccent

    val Needle: Color
        get() = activePaletteState.needleColor

    // Semantic Status Colors tuned for active light/dark world
    val Emerald: Color
        get() = activePaletteState.successColor

    val EmeraldContainer: Color
        get() = activePaletteState.successContainer

    val OnEmerald: Color
        get() = activePaletteState.onSuccess

    val Amber: Color
        get() = activePaletteState.warningColor

    val AmberContainer: Color
        get() = activePaletteState.warningContainer

    val OnAmber: Color
        get() = activePaletteState.onWarning

    val Crimson: Color
        get() = activePaletteState.dangerColor

    val CrimsonContainer: Color
        get() = activePaletteState.dangerContainer

    val OnDanger: Color
        get() = activePaletteState.onDanger

    // Typography & Iconography
    val TextPrimary: Color
        get() = activePaletteState.textPrimary

    val TextSecondary: Color
        get() = activePaletteState.textSecondary

    val TextMuted: Color
        get() = activePaletteState.textMuted

    // Gauge track & tick colors
    val GaugeTrack: Color
        get() = activePaletteState.gaugeTrack

    val GaugeTickMajor: Color
        get() = activePaletteState.gaugeTickMajor

    val GaugeTickMinor: Color
        get() = activePaletteState.gaugeTickMinor

    val IsLight: Boolean
        get() = activePaletteState.isLight

    val IsSportMode: Boolean
        get() = activePaletteState.isSportMode

    val IsSunlightBoost: Boolean
        get() = activePaletteState.isSunlightBoost

    fun contrastForegroundFor(background: Color): Color =
        CarThemeCatalog.computeOnColor(background)

    fun computeAccentContainer(accent: Color): Color =
        CarThemeCatalog.blendColors(activePaletteState.cardBackground, accent, 0.22f)

    fun computeOnAccent(accent: Color): Color =
        CarThemeCatalog.computeOnColor(accent)

    fun applyPalette(palette: CarMindColorPalette) {
        if (activePaletteState != palette) {
            activePaletteState = palette
        }
    }

    fun applyDynamicAccent(accent: Color) {
        val current = activePaletteState
        if (current.primaryAccent != accent) {
            activePaletteState = current.copy(
                primaryAccent = accent,
                secondaryAccent = CarThemeCatalog.blendColors(accent, if (current.isLight) Color.Black else Color.White, 0.2f),
                primaryContainer = computeAccentContainer(accent),
                onAccent = computeOnAccent(accent),
                needleColor = accent
            )
        }
    }

    fun Color.toHexRgb(): String {
        val rgb = this.toArgb() and 0x00FFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }
}
