package com.hussain.carmind.domain.dashboard

/**
 * 8 distinct high-contrast gauge shapes + optional blank grid spacer for CarMind v1.1.
 */
enum class WidgetDisplayStyle(val titleArabic: String) {
    CLASSIC_DIAL("عداد كلاسيكي مُدرّج"),
    GIANT_DIGITAL("بطاقة رقمية عملاقة"),
    GRADUATED_BAR("شريط أفقي مُدرّج"),
    BOLD_RING("حلقة سميكة حديثة"),
    WIDE_SEMI_ARC("نصف قوس واضح"),
    VERTICAL_PILL("كبسولة عمودية"),
    LIVE_SPARKLINE("منحنى حيّ 30ث"),
    STATUS_PILL("بطاقة مؤشر الحالة"),
    EMPTY_SPACE("فراغ");

    companion object {
        val GAUGE_SHAPES: List<WidgetDisplayStyle> = listOf(
            CLASSIC_DIAL,
            GIANT_DIGITAL,
            GRADUATED_BAR,
            BOLD_RING,
            WIDE_SEMI_ARC,
            VERTICAL_PILL,
            LIVE_SPARKLINE,
            STATUS_PILL
        )

        fun fromPersistedName(
            rawName: String?,
            legacyOrientation: WidgetOrientation = WidgetOrientation.HORIZONTAL
        ): WidgetDisplayStyle = when (rawName?.trim()?.uppercase()) {
            "CLASSIC_DIAL", "CIRCULAR_GAUGE" -> CLASSIC_DIAL
            "GIANT_DIGITAL", "DIGITAL_TEXT" -> GIANT_DIGITAL
            "GRADUATED_BAR" -> GRADUATED_BAR
            "BOLD_RING" -> BOLD_RING
            "WIDE_SEMI_ARC", "SEMI_CIRCULAR_GAUGE" -> WIDE_SEMI_ARC
            "VERTICAL_PILL" -> VERTICAL_PILL
            "PROGRESS_BAR" -> if (legacyOrientation == WidgetOrientation.VERTICAL) VERTICAL_PILL else GRADUATED_BAR
            "LIVE_SPARKLINE", "LINE_CHART" -> LIVE_SPARKLINE
            "STATUS_PILL", "COLOR_INDICATOR" -> STATUS_PILL
            "EMPTY_SPACE" -> EMPTY_SPACE
            else -> CLASSIC_DIAL
        }
    }
}

/**
 * 4 distinct cockpit layout styles selectable per dashboard page.
 */
enum class DashboardLayoutStyle(
    val titleArabic: String,
    val subtitleArabic: String
) {
    CARPLAY_CARDS(
        titleArabic = "بطاقات حديثة",
        subtitleArabic = "بطاقات منفصلة بزوايا دائرية ناعمة وتباين عالٍ"
    ),
    FULL_BLEED_WALL(
        titleArabic = "جدار البلاط الكامل",
        subtitleArabic = "بلاطات ملتصقة بفاصل 1dp تستغل 100% من مساحة الشاشة"
    ),
    TWIN_DIAL_COCKPIT(
        titleArabic = "طبلون الوكالة المزدوج",
        subtitleArabic = "عدادان دائريان للسرعة وRPM يميناً ويساراً مع مؤشرات وسطية"
    ),
    SUPERCAR_LINEAR(
        titleArabic = "طبلون السباق الأفقي",
        subtitleArabic = "شريط RPM عريض مقوّس بالأعلى وسرعة عملاقة بالوسط"
    ),
    CENTER_HERO_COCKPIT(
        titleArabic = "كوكبيت البطل المركزي",
        subtitleArabic = "عداد مركزي ضخم في المنتصف مع مؤشرات جانبية متوازنة"
    ),
    SPLIT_COMMAND_DECK(
        titleArabic = "لوحة القيادة المنقسمة",
        subtitleArabic = "قسمان متوازنان: مؤشران رئيسيان كبار + لوحة حساسات جانبية"
    ),
    HUD_MINIMAL_STRIP(
        titleArabic = "شريط HUD الزجاجي",
        subtitleArabic = "تخطيط رقمي نقي وعريض للقيادة الليلية والانعكاس الزجاجي"
    )
}

/**
 * 4 lightweight Canvas-drawn surface textures synchronized with Theme Studio & Backups.
 */
enum class SurfaceTexture(
    val titleArabic: String,
    val subtitleArabic: String
) {
    CLEAN_MATTE(
        titleArabic = "مطفي صافي",
        subtitleArabic = "سطح نظيف خالٍ من الانعكاس — الأفضل للشمس المباشرة"
    ),
    VIBRANT_GRADIENT(
        titleArabic = "تدرج لوني مشبع",
        subtitleArabic = "عمق لوني غني بطابع بطاقات Car Scanner"
    ),
    CARBON_FIBER(
        titleArabic = "ألياف الكربون",
        subtitleArabic = "نقشة كربون رياضية خفيفة (تُطفأ تلقائياً في الوضع الخفيف)"
    ),
    BRUSHED_TITANIUM(
        titleArabic = "تيتانيوم مصقول",
        subtitleArabic = "خطوط ولمعة معدن مصقول للعدادات (تُطفأ في الوضع الخفيف)"
    )
}

/**
 * 5 distinct bundled SIL OFL live numeric font styles (including genuine 7-Segment LED & motorsport italic).
 */
enum class NumberFontStyle(
    val titleArabic: String,
    val shortTitleArabic: String
) {
    BOLD_MODERN("عريض حديث (Chakra)", "عريض حديث"),
    RACING_ITALIC("رياضي مائل (Barlow)", "رياضي مائل"),
    DIGITAL_7_SEGMENT("رقمي LED (DSEG7)", "رقمي 7-Seg"),
    CRISP_MONO("هندسي ثابت (JetBrains)", "هندسي ثابت"),
    FUTURISTIC_HUD("مستقبلي HUD (Orbitron)", "مستقبلي HUD")
}

/**
 * Separate Arabic title & label font styles bundled in `res/font/` for clean automotive readability.
 */
enum class TitleFontStyle(
    val titleArabic: String,
    val shortTitleArabic: String
) {
    CAIRO("القاهرة الحديث (Cairo)", "القاهرة"),
    TAJAWAL("تجوّل الأنيق (Tajawal)", "تجوّل"),
    ALMARAI("المراعي الواضح (Almarai)", "المراعي"),
    IBM_PLEX_ARABIC("تقني هندسي (IBM Plex)", "هندسي"),
    RUBIK_ARABIC("رياضي ممتلئ (Rubik)", "رياضي"),
    SYSTEM_DEFAULT("خط النظام الافتراضي", "النظام")
}

/**
 * Simplified needle & fill presentation modes for dial/arc widgets.
 */
enum class NeedleThemeMode(val titleArabic: String) {
    RACING_RED("إبرة سباق حمراء"),
    THEME_ACCENT("إبرة بلون الثيم"),
    ARC_ONLY_NO_NEEDLE("قوس تعبئة بدون إبرة")
}

enum class WidgetOrientation(val titleArabic: String) {
    VERTICAL("عمودي"),
    HORIZONTAL("أفقي")
}

enum class GaugePointerStyle(val titleArabic: String) {
    NEEDLE("إبرة"),
    TRIANGLE("مثلث"),
    ARC_FILL("تعبئة"),
    ARC_FILL_AND_NEEDLE("تعبئة + إبرة")
}

enum class TextPlacement(val titleArabic: String) {
    TOP("أعلى"),
    BOTTOM("أسفل"),
    START("بداية"),
    END("نهاية"),
    CENTER("وسط"),
    HIDDEN("مخفي")
}

enum class AlertToneType(val titleArabic: String) {
    BEEP("صفير"),
    CHIME("جرس"),
    ALARM("إنذار"),
    DOUBLE_ALERT("تنبيه مزدوج"),
    WHISTLE("صافرة")
}

data class TextElementStyle(
    val colorHex: String = "#E6EDF3",
    val fontSizeSp: Float = 16f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val placement: TextPlacement = TextPlacement.TOP
)

data class GaugeZone(
    val startValue: Float,
    val endValue: Float,
    val colorHex: String
)

/**
 * Smoothness physics presets for live gauge needle, arc, and bar interpolation (v1.5).
 */
enum class GaugeSmoothnessPreset(
    val titleArabic: String,
    val subtitleArabic: String,
    val stiffness: Float,
    val dampingRatio: Float,
    val tweenDurationMs: Int
) {
    FAST("سريع", "استجابة فورية للسباق", 520f, 0.88f, 90),
    BALANCED("متوازن", "انسيابية طبلون الوكالة", 240f, 0.84f, 200),
    ULTRA_SMOOTH("ناعم جداً", "حركة مخملية بدون اهتزاز", 110f, 0.90f, 340)
}

/**
 * Granular checkboxes for the Widget Format Painter (`"نسخ تنسيق العداد"`).
 */
data class StyleCopyFlags(
    val colors: Boolean = true,
    val fonts: Boolean = true,
    val sizesAndThickness: Boolean = true,
    val scaleAndStats: Boolean = true,
    val includeDisplayStyle: Boolean = false
) {
    val copyAll: Boolean
        get() = colors && fonts && sizesAndThickness && scaleAndStats
}

/**
 * User-saved dashboard page preset stored under `"قوالبي الخاصة"`.
 */
data class CustomDashboardPreset(
    val id: String,
    val name: String,
    val savedAtMs: Long = System.currentTimeMillis(),
    val page: DashboardPage
)

/**
 * Scope selector for `"التنسيق الشامل (تطبيق على الجميع)"`.
 */
enum class GlobalStyleScope(val titleArabic: String, val subtitleArabic: String) {
    CURRENT_PAGE("الصفحة الحالية فقط", "تطبيق على جميع عدادات هذه الصفحة"),
    ALL_DASHBOARD_PAGES("كل صفحات الطبلون", "تطبيق على كل صفحات لوحة القيادة"),
    ENTIRE_APP_AND_GAUGES("كامل التطبيق والعدادات", "يشمل خطوط كامل التطبيق + كل العدادات")
}

/**
 * Batch style request applied by `"التنسيق الشامل"`.
 */
data class GlobalBatchStyleRequest(
    val scope: GlobalStyleScope = GlobalStyleScope.ALL_DASHBOARD_PAGES,
    val applyArabicFont: Boolean = false,
    val arabicFontStyle: TitleFontStyle = TitleFontStyle.CAIRO,
    val applyNumberFont: Boolean = false,
    val numberFontStyle: NumberFontStyle = NumberFontStyle.BOLD_MODERN,
    val applyMultipliers: Boolean = false,
    val tickLabelSizeMultiplier: Float = 1.0f,
    val thicknessMultiplier: Float = 1.0f,
    val valueSizeMultiplier: Float = 1.0f,
    val labelAndStatSizeMultiplier: Float = 1.0f,
    val applyCardAndStats: Boolean = false,
    val cornerRadiusDp: Int = 18,
    val borderOpacity: Float = 0.72f,
    val showMin: Boolean = false,
    val showAvg: Boolean = false,
    val showMax: Boolean = false,
    val useRpmX1000Scale: Boolean = true
)

/**
 * 1-tap Undo snapshot captured before any global batch style or import operation.
 */
data class GlobalStyleUndoSnapshot(
    val dashboardConfig: DashboardConfig,
    val appFontStyle: TitleFontStyle,
    val capturedAtMs: Long = System.currentTimeMillis()
)

data class WidgetStyle(
    val displayStyle: WidgetDisplayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
    val orientation: WidgetOrientation = WidgetOrientation.VERTICAL,
    val titleStyle: TextElementStyle = TextElementStyle(
        colorHex = "#9BA8B7",
        fontSizeSp = 13f,
        isBold = true,
        isItalic = false,
        placement = TextPlacement.TOP
    ),
    val valueStyle: TextElementStyle = TextElementStyle(
        colorHex = "#E6EDF3",
        fontSizeSp = 26f,
        isBold = true,
        isItalic = false,
        placement = TextPlacement.CENTER
    ),
    val unitStyle: TextElementStyle = TextElementStyle(
        colorHex = "#00E5FF",
        fontSizeSp = 12f,
        isBold = false,
        isItalic = false,
        placement = TextPlacement.BOTTOM
    ),
    val decimalPlaces: Int = 0,
    val calibrationOffset: Float = 0f,
    val minValue: Float = 0f,
    val maxValue: Float = 100f,
    val pointerStyle: GaugePointerStyle = GaugePointerStyle.ARC_FILL_AND_NEEDLE,
    val gaugeStartAngle: Float = 135f,
    val gaugeSweepAngle: Float = 270f,
    val gaugeTrackColorHex: String = "#1D2632",
    val gaugeAccentColorHex: String = "#00E5FF",
    val pointerColorHex: String = "#FF2E4C",
    val zonesEnabled: Boolean = true,
    val zones: List<GaugeZone> = emptyList(),
    val backgroundColorHex: String = "#121821",
    val backgroundGradientEndHex: String? = null,
    val borderColorHex: String = "#253140",
    val cornerRadiusDp: Int = 18,
    val showMin: Boolean = false,
    val showMax: Boolean = false,
    val showAvg: Boolean = false,
    // Visual Upgrade Batch 2 (v1.1)
    val customCardColorHex: String? = null,
    val numberFontStyle: NumberFontStyle = NumberFontStyle.BOLD_MODERN,
    val needleThemeMode: NeedleThemeMode = NeedleThemeMode.RACING_RED,
    val showScaleNumbers: Boolean = true,
    val scaleStep: Float? = null,
    val useScaleKAbbreviation: Boolean = false,
    val showPingMs: Boolean = false,
    val fullCardAlertFill: Boolean = true,
    // Visual & Typography Controls (v1.4)
    val titleFontStyle: TitleFontStyle = TitleFontStyle.CAIRO,
    val useScaleX1000: Boolean = false,
    val scaleNumberSizeSp: Float = 8.5f,
    val gaugeThicknessScale: Float = 1.0f,
    val gaugeVisualScale: Float = 1.0f,
    val statsFontSizeSp: Float = 13.5f,
    val cardHeightScale: Float = 1.0f,
    // v1.5 Visual & Matte/Glass Upgrades
    val dynamicColorMorphing: Boolean = false,
    val borderOpacity: Float = 0.72f
)

data class WidgetAlertConfig(
    val enabled: Boolean = false,
    val upperThreshold: Float? = null,
    val lowerThreshold: Float? = null,
    val visualAlertEnabled: Boolean = true,
    val visualAlertColorHex: String = "#FF3B5C",
    val audioAlertEnabled: Boolean = false,
    val toneType: AlertToneType = AlertToneType.BEEP,
    val cooldownSeconds: Int = 5
)

data class WidgetConfig(
    val id: String,
    val sensorId: String,
    val customTitle: String? = null,
    val customUnit: String? = null,
    val colSpan: Int = 1,
    val style: WidgetStyle = WidgetStyle(),
    val alert: WidgetAlertConfig = WidgetAlertConfig()
) {
    val normalizedColSpan: Int
        get() = colSpan.coerceIn(1, 2)
}

data class DashboardPage(
    val id: String,
    val title: String,
    val rows: Int = 2,
    val columns: Int = 3,
    val autoColumns: Boolean = true,
    val layoutStyle: DashboardLayoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
    val twinDialSwapped: Boolean = false,
    val widgets: List<WidgetConfig> = emptyList()
)

data class DashboardGlobalSettings(
    val keepScreenOn: Boolean = true,
    val backgroundColorHex: String = "#0B0F14",
    val globalAccentColorHex: String = "#00E5FF",
    val globalTitleSizeSp: Float = 13f,
    val globalValueSizeSp: Float = 26f,
    val globalUnitSizeSp: Float = 12f,
    val hudModeEnabled: Boolean = false,
    val showPageTabs: Boolean = false,
    val showConnectionBanner: Boolean = false,
    val gridSpacingDp: Int = 10,
    val autoSwitchPageOnAlert: Boolean = false,
    val autoFitScreenHeight: Boolean = false,
    val surfaceTexture: SurfaceTexture = SurfaceTexture.CLEAN_MATTE,
    // v1.5 Visual & Layout Controls
    val gaugeSmoothness: GaugeSmoothnessPreset = GaugeSmoothnessPreset.BALANCED,
    val globalDynamicColorMorphing: Boolean = false,
    val safeMarginHorizontalDp: Int = 8,
    val safeMarginVerticalDp: Int = 6
)

enum class CopyStyleScope(val titleArabic: String, val descriptionArabic: String) {
    SAME_TYPE_IN_PAGE(
        titleArabic = "نفس النوع بالصفحة",
        descriptionArabic = "نسخ المظهر والألوان إلى العناصر ذات نفس نوع العرض في هذه الصفحة"
    ),
    ALL_IN_PAGE(
        titleArabic = "كل الصفحة",
        descriptionArabic = "نسخ المظهر والألوان والخطوط إلى جميع عناصر الصفحة الحالية"
    ),
    ALL_PAGES(
        titleArabic = "كل الصفحات",
        descriptionArabic = "تطبيق هذا النمط على جميع العناصر في كافة صفحات اللوحة"
    )
}

data class DashboardConfig(
    val version: Int = CURRENT_VERSION,
    val activePageId: String,
    val pages: List<DashboardPage>,
    val globalSettings: DashboardGlobalSettings = DashboardGlobalSettings()
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

data class WidgetRuntimeStats(
    val min: Float,
    val max: Float,
    val avg: Float,
    val sampleCount: Int
)
