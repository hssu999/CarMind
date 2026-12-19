package com.hussain.carmind.data.dashboard

import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetAlertConfig
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.ui.state.SensorCatalog

enum class DashboardTemplateCategory(val titleArabic: String) {
    ALL("الكل"),
    OEM("طبلون الوكالة"),
    PERFORMANCE("الأداء والسباق"),
    THERMAL_HEALTH("الحرارة والميكانيكا"),
    MINIMAL_NIGHT_HUD("الليل والـ HUD"),
    ECO("التوفير والإيكو")
}

enum class DashboardTemplateId(
    val id: String,
    val titleArabic: String,
    val descriptionArabic: String,
    val badgeText: String,
    val accentHex: String,
    val category: DashboardTemplateCategory,
    val layoutStyle: DashboardLayoutStyle
) {
    // ===== OEM (6) =====
    DAILY_BALANCED(
        id = "daily_balanced",
        titleArabic = "القيادة اليومية المتوازن",
        descriptionArabic = "سرعة، RPM، حرارة، متوسط كفاءة الرحلة، بطارية، ومعدل الوقود L/h",
        badgeText = "6 عناصر",
        accentHex = "#00E5FF",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    TWIN_DIAL_OEM(
        id = "twin_dial_oem",
        titleArabic = "طبلون الوكالة المزدوج",
        descriptionArabic = "عدادان كلاسيكيان للسرعة والـ RPM يميناً ويساراً مع مؤشرات الحرارة والبطارية بالوسط",
        badgeText = "6 عناصر",
        accentHex = "#38BDF8",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT
    ),
    OEM_LUXURY_CENTER_TACH(
        id = "oem_luxury_center_tach",
        titleArabic = "عداد دوران مركزي فاخر",
        descriptionArabic = "RPM كبير في المنتصف بأسلوب بورش مع السرعة والحرارة والبطارية والوقود على الجانبين",
        badgeText = "5 عناصر",
        accentHex = "#F59E0B",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT
    ),
    OEM_DIGITAL_VIRTUAL_COCKPIT(
        id = "oem_digital_virtual",
        titleArabic = "كوكبيت رقمي (Virtual Cockpit)",
        descriptionArabic = "مظهر أودي/فولكسفاجن الحديث بحلقتين سميكتين للسرعة وRPM وقراءات وسطية واضحة",
        badgeText = "6 عناصر",
        accentHex = "#22D3EE",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT
    ),
    OEM_HIGHWAY_CRUISER(
        id = "oem_highway_cruiser",
        titleArabic = "رحلات الخطوط السريعة",
        descriptionArabic = "سرعة ومتوسط الكفاءة بالحجم الكبير مع الحرارة والبطارية وتوقيت الإشعال ومعدل الوقود",
        badgeText = "6 عناصر",
        accentHex = "#38BDF8",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK
    ),
    OEM_CLASSIC_GRAND_TOURER(
        id = "oem_classic_gt",
        titleArabic = "جراند تورر الكلاسيكي",
        descriptionArabic = "عدادات متكاملة للقيادة الطويلة مع منحنى الجهد وحرارة السحب والوقود المتبقي",
        badgeText = "8 عناصر",
        accentHex = "#94A3B8",
        category = DashboardTemplateCategory.OEM,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),

    // ===== PERFORMANCE (6) =====
    SUPERCAR_TRACK(
        id = "supercar_track",
        titleArabic = "طبلون السباق الأفقي",
        descriptionArabic = "شريط RPM عريض بتدرج الردلاين، سرعة عملاقة بالوسط، وحساسات الأداء بالأسفل",
        badgeText = "8 عناصر",
        accentHex = "#FF2E4C",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.SUPERCAR_LINEAR
    ),
    SPORT_RACING(
        id = "sport_racing",
        titleArabic = "السباق الرياضي (Sport)",
        descriptionArabic = "عداد RPM عريض، سرعة، فتحة الثروتل TPS، حمل المحرك، القدرة HP، والحرارة",
        badgeText = "6 عناصر",
        accentHex = "#FF2E4C",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    PORSCHE_GT_CENTER_REV(
        id = "porsche_gt_center_rev",
        titleArabic = "كوكبيت GT المركزي",
        descriptionArabic = "عداد RPM عملاق ×1000 بالمنتصف مع القدرة HP والعزم وحرارة التبريد والضغط",
        badgeText = "5 عناصر",
        accentHex = "#EF4444",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT
    ),
    DRAG_STRIP_TELEMETRY(
        id = "drag_strip_telemetry",
        titleArabic = "تليميتري التسارع (Drag)",
        descriptionArabic = "سرعة ودوران بالحجم الضخم مع TPS والحمل والعزم والقدرة لمتابعة الانطلاقة",
        badgeText = "6 عناصر",
        accentHex = "#FF6B00",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK
    ),
    TURBO_BOOST_COCKPIT(
        id = "turbo_boost_cockpit",
        titleArabic = "مراقبة التيربو والسحب",
        descriptionArabic = "عدادان جانبيان لـ RPM وMAP مع حرارة هواء السحب IAT وتوقيت الإشعال والوقود AFR",
        badgeText = "6 عناصر",
        accentHex = "#F97316",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT
    ),
    FULL_BLEED_WALL_PRESET(
        id = "full_bleed_wall",
        titleArabic = "جدار البلاط الكامل",
        descriptionArabic = "بلاطات ملتصقة بفاصل 1dp تستغل 100% من الشاشة على طريقة Car Scanner",
        badgeText = "8 عناصر",
        accentHex = "#F59E0B",
        category = DashboardTemplateCategory.PERFORMANCE,
        layoutStyle = DashboardLayoutStyle.FULL_BLEED_WALL
    ),

    // ===== THERMAL & MECHANICAL HEALTH (5) =====
    MECHANIC_CHECK(
        id = "mechanic_check",
        titleArabic = "فحص الميكانيكي",
        descriptionArabic = "حرارة التبريد والسحب IAT، تدفق MAF، STFT/LTFT، البطارية، MAP، وتوقيت الإشعال",
        badgeText = "8 عناصر",
        accentHex = "#F59E0B",
        category = DashboardTemplateCategory.THERMAL_HEALTH,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    THERMAL_GUARD_PRO(
        id = "thermal_guard_pro",
        titleArabic = "حارس الحرارة الشامل",
        descriptionArabic = "مراقبة مركّزة لحرارة التبريد وحرارة الكاتاليز وحرارة السحب والجو الخارجي والجهد",
        badgeText = "6 عناصر",
        accentHex = "#EF4444",
        category = DashboardTemplateCategory.THERMAL_HEALTH,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK
    ),
    FUEL_TRIM_INJECTION_LAB(
        id = "fuel_trim_lab",
        titleArabic = "مختبر تصحيح الوقود والحقن",
        descriptionArabic = "منحنيات حية لـ STFT/LTFT ومجموع التصحيح وحساسات الأكسجين O2 وMAF ونسبة AFR",
        badgeText = "8 عناصر",
        accentHex = "#00E5FF",
        category = DashboardTemplateCategory.THERMAL_HEALTH,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    ELECTRICAL_ALTERNATOR_WATCH(
        id = "electrical_watch",
        titleArabic = "مراقبة البطارية والدينمو",
        descriptionArabic = "جهد البطارية وجهد كمبيوتر السيارة ECU بالحجم الكبير مع منحنيات الشحن وRPM",
        badgeText = "5 عناصر",
        accentHex = "#FBBF24",
        category = DashboardTemplateCategory.THERMAL_HEALTH,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK
    ),
    TOWING_DESERT_HEAVY_DUTY(
        id = "towing_desert_hd",
        titleArabic = "الصحراء والأحمال الثقيلة",
        descriptionArabic = "تصميم للطرق الصحراوية والقطر: RPM وحرارة التبريد بالجانبين والحمل والبطارية بالوسط",
        badgeText = "6 عناصر",
        accentHex = "#D97706",
        category = DashboardTemplateCategory.THERMAL_HEALTH,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT
    ),

    // ===== MINIMAL / NIGHT HUD (5) =====
    MINIMALIST_NIGHT(
        id = "minimalist_night",
        titleArabic = "الليل الهادئ (Minimalist)",
        descriptionArabic = "أرقام رقمية عملاقة ونظيفة للسرعة والـ RPM والحرارة والبطارية بدون زحمة",
        badgeText = "4 عناصر",
        accentHex = "#CBD5E1",
        category = DashboardTemplateCategory.MINIMAL_NIGHT_HUD,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    WINDSHIELD_HUD_PURE(
        id = "windshield_hud_pure",
        titleArabic = "HUD الزجاج الأمامي الصافي",
        descriptionArabic = "سرعة عملاقة بخط مستقبلي مع RPM والحرارة بأقل إجهاد للعين ليلاً",
        badgeText = "3 عناصر",
        accentHex = "#38BDF8",
        category = DashboardTemplateCategory.MINIMAL_NIGHT_HUD,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP
    ),
    STEALTH_TWO_GAUGE(
        id = "stealth_two_gauge",
        titleArabic = "ثنائي الليل الخفي",
        descriptionArabic = "عدادان فقط بأكبر حجم ممكن: السرعة ودورات المحرك لتركيز تام على الطريق",
        badgeText = "2 عنصران",
        accentHex = "#E2E8F0",
        category = DashboardTemplateCategory.MINIMAL_NIGHT_HUD,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP
    ),
    NIGHT_HIGHWAY_QUARTET(
        id = "night_highway_quartet",
        titleArabic = "رباعي السفر الليلي",
        descriptionArabic = "سرعة، حرارة التبريد، مستوى الوقود، وجهد البطارية بتباين مريح وأرقام واضحة",
        badgeText = "4 عناصر",
        accentHex = "#10B981",
        category = DashboardTemplateCategory.MINIMAL_NIGHT_HUD,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP
    ),
    CYBER_7SEG_RETRO(
        id = "cyber_7seg_retro",
        titleArabic = "ريـترو 7-Segment LED",
        descriptionArabic = "طبلون رقمي كلاسيكي بأسلوب سيارات الثمانينات بخط DSEG7 الحقيقي وتغطية كاملة",
        badgeText = "6 عناصر",
        accentHex = "#00E676",
        category = DashboardTemplateCategory.MINIMAL_NIGHT_HUD,
        layoutStyle = DashboardLayoutStyle.FULL_BLEED_WALL
    ),

    // ===== ECO (4) =====
    ECO_SAVER(
        id = "eco_saver",
        titleArabic = "توفير الوقود (Eco)",
        descriptionArabic = "متوسط الكفاءة، الكفاءة اللحظية، معدل الوقود L/h، تصحيح STFT/LTFT، والسرعة",
        badgeText = "6 عناصر",
        accentHex = "#10B981",
        category = DashboardTemplateCategory.ECO,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    ),
    ECO_TRIP_COACH(
        id = "eco_trip_coach",
        titleArabic = "مدرب التوفير الذكي",
        descriptionArabic = "متوسط كفاءة الرحلة في المنتصف مع الاستهلاك اللحظي والتكلفة بالساعة ومستوى الخزان",
        badgeText = "5 عناصر",
        accentHex = "#34D399",
        category = DashboardTemplateCategory.ECO,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT
    ),
    CITY_COMMUTE_SAVER(
        id = "city_commute_saver",
        titleArabic = "مشاوير المدينة والزحام",
        descriptionArabic = "تتبع معدل الوقود بالساعة وتكلفة الساعة مع دعسة البنزين والسرعة وكفاءة الرحلة",
        badgeText = "6 عناصر",
        accentHex = "#22C55E",
        category = DashboardTemplateCategory.ECO,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK
    ),
    HYPERMILING_PRO(
        id = "hypermiling_pro",
        titleArabic = "القيادة الاقتصادية القصوى",
        descriptionArabic = "كل مؤشرات التوفير معاً: km/L، L/100km، L/h، TPS، الحمل، وSTFT/LTFT",
        badgeText = "8 عناصر",
        accentHex = "#059669",
        category = DashboardTemplateCategory.ECO,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS
    )
}

/**
 * Generates ready-to-edit [DashboardPage] layouts across 26 curated presets and 7 responsive layouts.
 */
object DashboardTemplates {

    fun isSportPage(page: DashboardPage): Boolean {
        val t = page.title.lowercase()
        return page.id.startsWith("page_sport") ||
            page.id.startsWith("page_supercar") ||
            page.id.startsWith("page_porsche_gt") ||
            page.id.startsWith("page_drag_strip") ||
            page.id.startsWith("page_turbo_boost") ||
            t.contains("سبورت") ||
            t.contains("سباق") ||
            t.contains("sport")
    }

    fun createPageFromTemplate(
        templateId: DashboardTemplateId,
        accentColorHex: String = templateId.accentHex
    ): DashboardPage {
        val stamp = System.currentTimeMillis()
        val pageId = when (templateId) {
            DashboardTemplateId.SPORT_RACING -> "page_sport_$stamp"
            DashboardTemplateId.SUPERCAR_TRACK -> "page_supercar_$stamp"
            else -> "page_${templateId.id}_$stamp"
        }
        return when (templateId) {
            // OEM
            DashboardTemplateId.DAILY_BALANCED -> buildDailyBalancedPage(pageId, accentColorHex)
            DashboardTemplateId.TWIN_DIAL_OEM -> buildTwinDialOemPage(pageId, accentColorHex)
            DashboardTemplateId.OEM_LUXURY_CENTER_TACH -> buildOemLuxuryCenterTachPage(pageId)
            DashboardTemplateId.OEM_DIGITAL_VIRTUAL_COCKPIT -> buildOemVirtualCockpitPage(pageId)
            DashboardTemplateId.OEM_HIGHWAY_CRUISER -> buildOemHighwayCruiserPage(pageId)
            DashboardTemplateId.OEM_CLASSIC_GRAND_TOURER -> buildOemGrandTourerPage(pageId)
            // PERFORMANCE
            DashboardTemplateId.SUPERCAR_TRACK -> buildSupercarTrackPage(pageId)
            DashboardTemplateId.SPORT_RACING -> buildSportRacingPage(pageId)
            DashboardTemplateId.PORSCHE_GT_CENTER_REV -> buildPorscheGtCenterRevPage(pageId)
            DashboardTemplateId.DRAG_STRIP_TELEMETRY -> buildDragStripPage(pageId)
            DashboardTemplateId.TURBO_BOOST_COCKPIT -> buildTurboBoostPage(pageId)
            DashboardTemplateId.FULL_BLEED_WALL_PRESET -> buildFullBleedWallPage(pageId, accentColorHex)
            // THERMAL & HEALTH
            DashboardTemplateId.MECHANIC_CHECK -> buildMechanicCheckPage(pageId)
            DashboardTemplateId.THERMAL_GUARD_PRO -> buildThermalGuardProPage(pageId)
            DashboardTemplateId.FUEL_TRIM_INJECTION_LAB -> buildFuelTrimLabPage(pageId)
            DashboardTemplateId.ELECTRICAL_ALTERNATOR_WATCH -> buildElectricalWatchPage(pageId)
            DashboardTemplateId.TOWING_DESERT_HEAVY_DUTY -> buildTowingDesertPage(pageId)
            // MINIMAL / NIGHT HUD
            DashboardTemplateId.MINIMALIST_NIGHT -> buildMinimalistNightPage(pageId)
            DashboardTemplateId.WINDSHIELD_HUD_PURE -> buildWindshieldHudPurePage(pageId)
            DashboardTemplateId.STEALTH_TWO_GAUGE -> buildStealthTwoGaugePage(pageId)
            DashboardTemplateId.NIGHT_HIGHWAY_QUARTET -> buildNightHighwayQuartetPage(pageId)
            DashboardTemplateId.CYBER_7SEG_RETRO -> buildCyber7SegRetroPage(pageId)
            // ECO
            DashboardTemplateId.ECO_SAVER -> buildEcoSaverPage(pageId)
            DashboardTemplateId.ECO_TRIP_COACH -> buildEcoTripCoachPage(pageId)
            DashboardTemplateId.CITY_COMMUTE_SAVER -> buildCityCommuteSaverPage(pageId)
            DashboardTemplateId.HYPERMILING_PRO -> buildHypermilingProPage(pageId)
        }
    }

    private fun nextWidgetId(prefix: String, index: Int): String =
        "w_${prefix}_${index}_${System.nanoTime()}"

    private fun w(
        prefix: String,
        idx: Int,
        sensorId: String,
        displayStyle: WidgetDisplayStyle,
        accentHex: String,
        numberFont: NumberFontStyle = NumberFontStyle.BOLD_MODERN,
        titleFont: TitleFontStyle = TitleFontStyle.CAIRO,
        colSpan: Int = 1,
        useX1000: Boolean = sensorId == SensorCatalog.ID_RPM,
        showStats: Boolean = true
    ): WidgetConfig {
        val base = SensorCatalog.createDefaultWidgetConfig(
            sensorId = sensorId,
            displayStyle = displayStyle,
            globalAccentColorHex = accentHex
        )
        return base.copy(
            id = nextWidgetId(prefix, idx),
            colSpan = colSpan,
            style = base.style.copy(
                numberFontStyle = numberFont,
                titleFontStyle = titleFont,
                useScaleX1000 = useX1000,
                useScaleKAbbreviation = false,
                showMax = if (showStats) base.style.showMax else false,
                showMin = false,
                showAvg = false
            )
        )
    }

    private fun buildDailyBalancedPage(pageId: String, accentHex: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "القيادة اليومية المتوازن",
        rows = 2,
        columns = 3,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        widgets = listOf(
            w("daily", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.CLASSIC_DIAL, accentHex, NumberFontStyle.RACING_ITALIC),
            w("daily", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, accentHex, NumberFontStyle.BOLD_MODERN, useX1000 = true),
            w("daily", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("daily", 3, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.VERTICAL_PILL, "#10B981"),
            w("daily", 4, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, accentHex),
            w("daily", 5, SensorCatalog.ID_FUEL_FLOW, WidgetDisplayStyle.GIANT_DIGITAL, "#F59E0B")
        )
    )

    private fun buildTwinDialOemPage(pageId: String, accentHex: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "طبلون الوكالة المزدوج",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT,
        twinDialSwapped = false,
        widgets = listOf(
            w("twin", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.CLASSIC_DIAL, accentHex, NumberFontStyle.RACING_ITALIC, TitleFontStyle.ALMARAI),
            w("twin", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#FF2E4C", NumberFontStyle.BOLD_MODERN, TitleFontStyle.ALMARAI, useX1000 = true),
            w("twin", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981", titleFont = TitleFontStyle.ALMARAI),
            w("twin", 3, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.ALMARAI),
            w("twin", 4, SensorCatalog.ID_FUEL_LEVEL, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B", titleFont = TitleFontStyle.ALMARAI),
            w("twin", 5, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.GIANT_DIGITAL, accentHex, titleFont = TitleFontStyle.ALMARAI)
        )
    )

    private fun buildOemLuxuryCenterTachPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "عداد دوران مركزي فاخر",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT,
        widgets = listOf(
            w("lux", 0, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#F59E0B", NumberFontStyle.BOLD_MODERN, TitleFontStyle.TAJAWAL, useX1000 = true),
            w("lux", 1, SensorCatalog.ID_SPEED, WidgetDisplayStyle.GIANT_DIGITAL, "#F8FAFC", NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.TAJAWAL),
            w("lux", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981", titleFont = TitleFontStyle.TAJAWAL),
            w("lux", 3, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.TAJAWAL),
            w("lux", 4, SensorCatalog.ID_FUEL_LEVEL, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B", titleFont = TitleFontStyle.TAJAWAL)
        )
    )

    private fun buildOemVirtualCockpitPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "كوكبيت رقمي",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT,
        widgets = listOf(
            w("virt", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.BOLD_RING, "#22D3EE", NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.IBM_PLEX_ARABIC),
            w("virt", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.BOLD_RING, "#38BDF8", NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.IBM_PLEX_ARABIC, useX1000 = true),
            w("virt", 2, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.GIANT_DIGITAL, "#10B981", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("virt", 3, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#22D3EE", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("virt", 4, SensorCatalog.ID_FUEL_LEVEL, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("virt", 5, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.IBM_PLEX_ARABIC)
        )
    )

    private fun buildOemHighwayCruiserPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "رحلات الخطوط السريعة",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK,
        widgets = listOf(
            w("hwy", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.BOLD_RING, "#38BDF8", NumberFontStyle.RACING_ITALIC, TitleFontStyle.CAIRO),
            w("hwy", 1, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.GIANT_DIGITAL, "#10B981", NumberFontStyle.BOLD_MODERN, TitleFontStyle.CAIRO),
            w("hwy", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("hwy", 3, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#38BDF8"),
            w("hwy", 4, SensorCatalog.ID_TIMING_ADVANCE, WidgetDisplayStyle.WIDE_SEMI_ARC, "#22D3EE"),
            w("hwy", 5, SensorCatalog.ID_FUEL_FLOW, WidgetDisplayStyle.GIANT_DIGITAL, "#F59E0B")
        )
    )

    private fun buildOemGrandTourerPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "جراند تورر الكلاسيكي",
        rows = 2,
        columns = 4,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        widgets = listOf(
            w("gt", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.CLASSIC_DIAL, "#CBD5E1", NumberFontStyle.BOLD_MODERN, TitleFontStyle.TAJAWAL),
            w("gt", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#F59E0B", NumberFontStyle.BOLD_MODERN, TitleFontStyle.TAJAWAL, useX1000 = true),
            w("gt", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.WIDE_SEMI_ARC, "#10B981", titleFont = TitleFontStyle.TAJAWAL),
            w("gt", 3, SensorCatalog.ID_FUEL_LEVEL, WidgetDisplayStyle.VERTICAL_PILL, "#F59E0B", titleFont = TitleFontStyle.TAJAWAL),
            w("gt", 4, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.LIVE_SPARKLINE, "#38BDF8", titleFont = TitleFontStyle.TAJAWAL),
            w("gt", 5, SensorCatalog.ID_INTAKE_AIR_TEMP, WidgetDisplayStyle.GRADUATED_BAR, "#22D3EE", titleFont = TitleFontStyle.TAJAWAL),
            w("gt", 6, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.GIANT_DIGITAL, "#10B981", titleFont = TitleFontStyle.TAJAWAL),
            w("gt", 7, SensorCatalog.ID_AMBIENT_AIR_TEMP, WidgetDisplayStyle.GIANT_DIGITAL, "#CBD5E1", titleFont = TitleFontStyle.TAJAWAL)
        )
    )

    private fun buildSupercarTrackPage(pageId: String): DashboardPage {
        val raceRed = "#FF2E4C"
        return DashboardPage(
            id = pageId,
            title = "طبلون السباق الأفقي",
            rows = 2,
            columns = 4,
            autoColumns = false,
            layoutStyle = DashboardLayoutStyle.SUPERCAR_LINEAR,
            widgets = listOf(
                w("super", 0, SensorCatalog.ID_RPM, WidgetDisplayStyle.GRADUATED_BAR, raceRed, NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC, useX1000 = true),
                w("super", 1, SensorCatalog.ID_SPEED, WidgetDisplayStyle.GIANT_DIGITAL, "#00E5FF", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
                w("super", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981", titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("super", 3, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, raceRed, titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("super", 4, SensorCatalog.ID_MAP_PRESSURE, WidgetDisplayStyle.BOLD_RING, "#F59E0B", titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("super", 5, SensorCatalog.ID_TIMING_ADVANCE, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF", titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("super", 6, SensorCatalog.ID_ESTIMATED_POWER, WidgetDisplayStyle.GIANT_DIGITAL, raceRed, NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
                w("super", 7, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.RUBIK_ARABIC)
            )
        )
    }

    private fun buildSportRacingPage(pageId: String): DashboardPage {
        val sportRed = "#FF2E4C"
        val sportZonesRpm = listOf(
            GaugeZone(0f, 4800f, "#10B981"),
            GaugeZone(4800f, 5800f, "#F59E0B"),
            GaugeZone(5800f, 7500f, sportRed)
        )
        return DashboardPage(
            id = pageId,
            title = "السباق الرياضي",
            rows = 2,
            columns = 4,
            autoColumns = true,
            layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
            widgets = listOf(
                WidgetConfig(
                    id = nextWidgetId("sport", 0),
                    sensorId = SensorCatalog.ID_RPM,
                    colSpan = 2,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
                        decimalPlaces = 0,
                        minValue = 0f,
                        maxValue = 7500f,
                        scaleStep = 1000f,
                        useScaleX1000 = true,
                        pointerStyle = GaugePointerStyle.ARC_FILL_AND_NEEDLE,
                        needleThemeMode = NeedleThemeMode.RACING_RED,
                        numberFontStyle = NumberFontStyle.RACING_ITALIC,
                        titleFontStyle = TitleFontStyle.RUBIK_ARABIC,
                        gaugeAccentColorHex = sportRed,
                        unitStyle = TextElementStyle(colorHex = sportRed, fontSizeSp = 12f, placement = TextPlacement.BOTTOM),
                        zonesEnabled = true,
                        zones = sportZonesRpm,
                        borderColorHex = "#4C1D28",
                        showMax = true
                    )
                ),
                w("sport", 1, SensorCatalog.ID_SPEED, WidgetDisplayStyle.BOLD_RING, sportRed, NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
                w("sport", 2, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, sportRed, titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("sport", 3, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.WIDE_SEMI_ARC, sportRed, titleFont = TitleFontStyle.RUBIK_ARABIC),
                w("sport", 4, SensorCatalog.ID_ESTIMATED_POWER, WidgetDisplayStyle.GIANT_DIGITAL, sportRed, NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
                WidgetConfig(
                    id = nextWidgetId("sport", 5),
                    sensorId = SensorCatalog.ID_COOLANT,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.GRADUATED_BAR,
                        decimalPlaces = 0,
                        minValue = 20f,
                        maxValue = 130f,
                        titleFontStyle = TitleFontStyle.RUBIK_ARABIC,
                        gaugeAccentColorHex = "#10B981",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(20f, 65f, "#38BDF8"),
                            GaugeZone(65f, 104f, "#10B981"),
                            GaugeZone(104f, 112f, "#F59E0B"),
                            GaugeZone(112f, 130f, sportRed)
                        ),
                        showMax = true
                    ),
                    alert = WidgetAlertConfig(
                        enabled = true,
                        upperThreshold = 108f,
                        visualAlertEnabled = true,
                        audioAlertEnabled = true,
                        toneType = AlertToneType.ALARM
                    )
                )
            )
        )
    }

    private fun buildPorscheGtCenterRevPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "كوكبيت GT المركزي",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT,
        widgets = listOf(
            w("pgt", 0, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#EF4444", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC, useX1000 = true),
            w("pgt", 1, SensorCatalog.ID_ESTIMATED_POWER, WidgetDisplayStyle.GIANT_DIGITAL, "#F59E0B", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
            w("pgt", 2, SensorCatalog.ID_ESTIMATED_TORQUE, WidgetDisplayStyle.GIANT_DIGITAL, "#FF6B00", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
            w("pgt", 3, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981", titleFont = TitleFontStyle.RUBIK_ARABIC),
            w("pgt", 4, SensorCatalog.ID_MAP_PRESSURE, WidgetDisplayStyle.BOLD_RING, "#EF4444", titleFont = TitleFontStyle.RUBIK_ARABIC)
        )
    )

    private fun buildDragStripPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "تليميتري التسارع",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK,
        widgets = listOf(
            w("drag", 0, SensorCatalog.ID_SPEED, WidgetDisplayStyle.GIANT_DIGITAL, "#FF6B00", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC),
            w("drag", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.BOLD_RING, "#FF2E4C", NumberFontStyle.RACING_ITALIC, TitleFontStyle.RUBIK_ARABIC, useX1000 = true),
            w("drag", 2, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, "#FF6B00"),
            w("drag", 3, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.WIDE_SEMI_ARC, "#F59E0B"),
            w("drag", 4, SensorCatalog.ID_ESTIMATED_TORQUE, WidgetDisplayStyle.GIANT_DIGITAL, "#FF2E4C", NumberFontStyle.RACING_ITALIC),
            w("drag", 5, SensorCatalog.ID_ESTIMATED_POWER, WidgetDisplayStyle.GIANT_DIGITAL, "#00E5FF", NumberFontStyle.RACING_ITALIC)
        )
    )

    private fun buildTurboBoostPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "مراقبة التيربو والسحب",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT,
        widgets = listOf(
            w("turbo", 0, SensorCatalog.ID_MAP_PRESSURE, WidgetDisplayStyle.CLASSIC_DIAL, "#F97316", NumberFontStyle.RACING_ITALIC, TitleFontStyle.IBM_PLEX_ARABIC),
            w("turbo", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#FF2E4C", NumberFontStyle.BOLD_MODERN, TitleFontStyle.IBM_PLEX_ARABIC, useX1000 = true),
            w("turbo", 2, SensorCatalog.ID_INTAKE_AIR_TEMP, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("turbo", 3, SensorCatalog.ID_LAMBDA_AFR, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("turbo", 4, SensorCatalog.ID_TIMING_ADVANCE, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("turbo", 5, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981", titleFont = TitleFontStyle.IBM_PLEX_ARABIC)
        )
    )

    private fun buildFullBleedWallPage(pageId: String, accentHex: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "جدار البلاط الكامل",
        rows = 2,
        columns = 4,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.FULL_BLEED_WALL,
        widgets = listOf(
            w("wall", 0, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, accentHex, useX1000 = true),
            w("wall", 1, SensorCatalog.ID_SPEED, WidgetDisplayStyle.GIANT_DIGITAL, "#00E5FF", NumberFontStyle.RACING_ITALIC),
            w("wall", 2, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("wall", 3, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981"),
            w("wall", 4, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, "#F59E0B"),
            w("wall", 5, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.BOLD_RING, accentHex),
            w("wall", 6, SensorCatalog.ID_STFT, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF"),
            w("wall", 7, SensorCatalog.ID_FUEL_ECONOMY, WidgetDisplayStyle.WIDE_SEMI_ARC, "#10B981")
        )
    )

    private fun buildMechanicCheckPage(pageId: String): DashboardPage {
        val mechAmber = "#F59E0B"
        return DashboardPage(
            id = pageId,
            title = "فحص الميكانيكي",
            rows = 2,
            columns = 4,
            autoColumns = true,
            layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
            widgets = listOf(
                w("mech", 0, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
                w("mech", 1, SensorCatalog.ID_INTAKE_AIR_TEMP, WidgetDisplayStyle.VERTICAL_PILL, mechAmber),
                w("mech", 2, SensorCatalog.ID_MAF, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF"),
                w("mech", 3, SensorCatalog.ID_STFT, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF"),
                w("mech", 4, SensorCatalog.ID_LTFT, WidgetDisplayStyle.STATUS_PILL, "#10B981"),
                w("mech", 5, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.GIANT_DIGITAL, "#10B981"),
                w("mech", 6, SensorCatalog.ID_MAP_PRESSURE, WidgetDisplayStyle.WIDE_SEMI_ARC, mechAmber),
                w("mech", 7, SensorCatalog.ID_TIMING_ADVANCE, WidgetDisplayStyle.BOLD_RING, mechAmber)
            )
        )
    }

    private fun buildThermalGuardProPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "حارس الحرارة الشامل",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK,
        widgets = listOf(
            w("thrm", 0, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.WIDE_SEMI_ARC, "#EF4444", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("thrm", 1, SensorCatalog.ID_CATALYST_TEMP, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("thrm", 2, SensorCatalog.ID_INTAKE_AIR_TEMP, WidgetDisplayStyle.GRADUATED_BAR, "#F97316", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("thrm", 3, SensorCatalog.ID_AMBIENT_AIR_TEMP, WidgetDisplayStyle.GIANT_DIGITAL, "#38BDF8", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("thrm", 4, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.IBM_PLEX_ARABIC),
            w("thrm", 5, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.BOLD_RING, "#F59E0B", titleFont = TitleFontStyle.IBM_PLEX_ARABIC)
        )
    )

    private fun buildFuelTrimLabPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "مختبر تصحيح الوقود",
        rows = 2,
        columns = 4,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        widgets = listOf(
            w("trim", 0, SensorCatalog.ID_STFT, WidgetDisplayStyle.LIVE_SPARKLINE, "#00E5FF", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 1, SensorCatalog.ID_LTFT, WidgetDisplayStyle.LIVE_SPARKLINE, "#10B981", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 2, SensorCatalog.ID_TOTAL_TRIM, WidgetDisplayStyle.STATUS_PILL, "#F59E0B", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 3, SensorCatalog.ID_LAMBDA_AFR, WidgetDisplayStyle.WIDE_SEMI_ARC, "#00E676", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 4, SensorCatalog.ID_O2_B1S1, WidgetDisplayStyle.LIVE_SPARKLINE, "#38BDF8", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 5, SensorCatalog.ID_O2_B1S2, WidgetDisplayStyle.LIVE_SPARKLINE, "#22D3EE", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 6, SensorCatalog.ID_MAF, WidgetDisplayStyle.GRADUATED_BAR, "#00E5FF", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC),
            w("trim", 7, SensorCatalog.ID_FUEL_PRESSURE, WidgetDisplayStyle.BOLD_RING, "#F59E0B", NumberFontStyle.CRISP_MONO, TitleFontStyle.IBM_PLEX_ARABIC)
        )
    )

    private fun buildElectricalWatchPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "مراقبة البطارية والدينمو",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK,
        widgets = listOf(
            w("elec", 0, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#FBBF24", NumberFontStyle.CRISP_MONO, TitleFontStyle.ALMARAI),
            w("elec", 1, SensorCatalog.ID_CONTROL_MODULE_VOLTAGE, WidgetDisplayStyle.LIVE_SPARKLINE, "#38BDF8", NumberFontStyle.CRISP_MONO, TitleFontStyle.ALMARAI),
            w("elec", 2, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#00E5FF", useX1000 = true),
            w("elec", 3, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("elec", 4, SensorCatalog.ID_ENGINE_RUNTIME, WidgetDisplayStyle.GIANT_DIGITAL, "#94A3B8")
        )
    )

    private fun buildTowingDesertPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "الصحراء والأحمال الثقيلة",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.TWIN_DIAL_COCKPIT,
        widgets = listOf(
            w("tow", 0, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.CLASSIC_DIAL, "#EF4444", NumberFontStyle.BOLD_MODERN, TitleFontStyle.ALMARAI),
            w("tow", 1, SensorCatalog.ID_RPM, WidgetDisplayStyle.CLASSIC_DIAL, "#F59E0B", NumberFontStyle.BOLD_MODERN, TitleFontStyle.ALMARAI, useX1000 = true),
            w("tow", 2, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.GRADUATED_BAR, "#F97316", titleFont = TitleFontStyle.ALMARAI),
            w("tow", 3, SensorCatalog.ID_BATTERY, WidgetDisplayStyle.STATUS_PILL, "#10B981", titleFont = TitleFontStyle.ALMARAI),
            w("tow", 4, SensorCatalog.ID_INTAKE_AIR_TEMP, WidgetDisplayStyle.GRADUATED_BAR, "#D97706", titleFont = TitleFontStyle.ALMARAI),
            w("tow", 5, SensorCatalog.ID_AMBIENT_AIR_TEMP, WidgetDisplayStyle.GIANT_DIGITAL, "#FBBF24", titleFont = TitleFontStyle.ALMARAI)
        )
    )

    private fun cleanNightDigital(
        prefix: String,
        sensorId: String,
        index: Int,
        fontStyle: NumberFontStyle = NumberFontStyle.DIGITAL_7_SEGMENT,
        titleFont: TitleFontStyle = TitleFontStyle.TAJAWAL,
        accentHex: String = "#CBD5E1"
    ): WidgetConfig {
        val base = SensorCatalog.createDefaultWidgetConfig(
            sensorId = sensorId,
            displayStyle = WidgetDisplayStyle.GIANT_DIGITAL,
            globalAccentColorHex = accentHex,
            titleSizeSp = 13f,
            valueSizeSp = 38f,
            unitSizeSp = 12f
        )
        return base.copy(
            id = nextWidgetId(prefix, index),
            style = base.style.copy(
                zonesEnabled = false,
                numberFontStyle = fontStyle,
                titleFontStyle = titleFont,
                useScaleX1000 = sensorId == SensorCatalog.ID_RPM,
                backgroundColorHex = "#0B0F14",
                borderColorHex = "#1E2631",
                valueStyle = base.style.valueStyle.copy(
                    colorHex = "#E2E8F0",
                    fontSizeSp = 38f,
                    isBold = true,
                    placement = TextPlacement.CENTER
                ),
                titleStyle = base.style.titleStyle.copy(
                    colorHex = "#64748B",
                    fontSizeSp = 13f,
                    isBold = false,
                    placement = TextPlacement.TOP
                ),
                unitStyle = base.style.unitStyle.copy(
                    colorHex = accentHex,
                    fontSizeSp = 12f,
                    placement = TextPlacement.BOTTOM
                ),
                showMin = false,
                showMax = false,
                showAvg = false
            )
        )
    }

    private fun buildMinimalistNightPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "الليل الهادئ",
        rows = 2,
        columns = 2,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        widgets = listOf(
            cleanNightDigital("night", SensorCatalog.ID_SPEED, 0),
            cleanNightDigital("night", SensorCatalog.ID_RPM, 1),
            cleanNightDigital("night", SensorCatalog.ID_COOLANT, 2),
            cleanNightDigital("night", SensorCatalog.ID_BATTERY, 3)
        )
    )

    private fun buildWindshieldHudPurePage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "HUD الزجاج الأمامي",
        rows = 1,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP,
        widgets = listOf(
            cleanNightDigital("hud", SensorCatalog.ID_SPEED, 0, NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.IBM_PLEX_ARABIC, "#38BDF8"),
            cleanNightDigital("hud", SensorCatalog.ID_RPM, 1, NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.IBM_PLEX_ARABIC, "#00E5FF"),
            cleanNightDigital("hud", SensorCatalog.ID_COOLANT, 2, NumberFontStyle.FUTURISTIC_HUD, TitleFontStyle.IBM_PLEX_ARABIC, "#10B981")
        )
    )

    private fun buildStealthTwoGaugePage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "ثنائي الليل الخفي",
        rows = 1,
        columns = 2,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP,
        widgets = listOf(
            cleanNightDigital("stealth", SensorCatalog.ID_SPEED, 0, NumberFontStyle.BOLD_MODERN, TitleFontStyle.CAIRO, "#E2E8F0"),
            cleanNightDigital("stealth", SensorCatalog.ID_RPM, 1, NumberFontStyle.BOLD_MODERN, TitleFontStyle.CAIRO, "#38BDF8")
        )
    )

    private fun buildNightHighwayQuartetPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "رباعي السفر الليلي",
        rows = 2,
        columns = 2,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP,
        widgets = listOf(
            cleanNightDigital("nq", SensorCatalog.ID_SPEED, 0, NumberFontStyle.RACING_ITALIC, TitleFontStyle.TAJAWAL, "#10B981"),
            cleanNightDigital("nq", SensorCatalog.ID_COOLANT, 1, NumberFontStyle.RACING_ITALIC, TitleFontStyle.TAJAWAL, "#38BDF8"),
            cleanNightDigital("nq", SensorCatalog.ID_FUEL_LEVEL, 2, NumberFontStyle.RACING_ITALIC, TitleFontStyle.TAJAWAL, "#F59E0B"),
            cleanNightDigital("nq", SensorCatalog.ID_BATTERY, 3, NumberFontStyle.RACING_ITALIC, TitleFontStyle.TAJAWAL, "#10B981")
        )
    )

    private fun buildCyber7SegRetroPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "ريـترو 7-Segment LED",
        rows = 2,
        columns = 3,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.FULL_BLEED_WALL,
        widgets = listOf(
            cleanNightDigital("c7s", SensorCatalog.ID_SPEED, 0, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#00E676"),
            cleanNightDigital("c7s", SensorCatalog.ID_RPM, 1, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#00E676"),
            cleanNightDigital("c7s", SensorCatalog.ID_COOLANT, 2, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#00E5FF"),
            cleanNightDigital("c7s", SensorCatalog.ID_BATTERY, 3, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#FFB300"),
            cleanNightDigital("c7s", SensorCatalog.ID_FUEL_LEVEL, 4, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#00E676"),
            cleanNightDigital("c7s", SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, 5, NumberFontStyle.DIGITAL_7_SEGMENT, TitleFontStyle.IBM_PLEX_ARABIC, "#00E676")
        )
    )

    private fun buildEcoSaverPage(pageId: String): DashboardPage {
        val ecoGreen = "#10B981"
        return DashboardPage(
            id = pageId,
            title = "توفير الوقود (Eco)",
            rows = 2,
            columns = 3,
            autoColumns = true,
            layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
            widgets = listOf(
                w("eco", 0, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.BOLD_RING, ecoGreen),
                w("eco", 1, SensorCatalog.ID_FUEL_ECONOMY, WidgetDisplayStyle.GRADUATED_BAR, ecoGreen),
                w("eco", 2, SensorCatalog.ID_FUEL_FLOW, WidgetDisplayStyle.GIANT_DIGITAL, ecoGreen),
                w("eco", 3, SensorCatalog.ID_STFT, WidgetDisplayStyle.LIVE_SPARKLINE, ecoGreen),
                w("eco", 4, SensorCatalog.ID_LTFT, WidgetDisplayStyle.STATUS_PILL, ecoGreen),
                w("eco", 5, SensorCatalog.ID_SPEED, WidgetDisplayStyle.WIDE_SEMI_ARC, ecoGreen)
            )
        )
    }

    private fun buildEcoTripCoachPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "مدرب التوفير الذكي",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT,
        widgets = listOf(
            w("ecoc", 0, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.BOLD_RING, "#34D399", NumberFontStyle.BOLD_MODERN, TitleFontStyle.CAIRO),
            w("ecoc", 1, SensorCatalog.ID_FUEL_ECONOMY, WidgetDisplayStyle.VERTICAL_PILL, "#10B981"),
            w("ecoc", 2, SensorCatalog.ID_FUEL_COST_HOUR, WidgetDisplayStyle.GIANT_DIGITAL, "#F59E0B"),
            w("ecoc", 3, SensorCatalog.ID_FUEL_LEVEL, WidgetDisplayStyle.GRADUATED_BAR, "#22C55E"),
            w("ecoc", 4, SensorCatalog.ID_SPEED, WidgetDisplayStyle.WIDE_SEMI_ARC, "#34D399")
        )
    )

    private fun buildCityCommuteSaverPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "مشاوير المدينة والزحام",
        rows = 2,
        columns = 3,
        autoColumns = false,
        layoutStyle = DashboardLayoutStyle.SPLIT_COMMAND_DECK,
        widgets = listOf(
            w("city", 0, SensorCatalog.ID_FUEL_FLOW, WidgetDisplayStyle.GIANT_DIGITAL, "#22C55E", NumberFontStyle.BOLD_MODERN, TitleFontStyle.TAJAWAL),
            w("city", 1, SensorCatalog.ID_FUEL_COST_HOUR, WidgetDisplayStyle.GIANT_DIGITAL, "#F59E0B", NumberFontStyle.BOLD_MODERN, TitleFontStyle.TAJAWAL),
            w("city", 2, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, "#10B981"),
            w("city", 3, SensorCatalog.ID_SPEED, WidgetDisplayStyle.WIDE_SEMI_ARC, "#38BDF8"),
            w("city", 4, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("city", 5, SensorCatalog.ID_COOLANT, WidgetDisplayStyle.STATUS_PILL, "#10B981")
        )
    )

    private fun buildHypermilingProPage(pageId: String): DashboardPage = DashboardPage(
        id = pageId,
        title = "القيادة الاقتصادية القصوى",
        rows = 2,
        columns = 4,
        autoColumns = true,
        layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        widgets = listOf(
            w("hyp", 0, SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY, WidgetDisplayStyle.BOLD_RING, "#059669"),
            w("hyp", 1, SensorCatalog.ID_FUEL_ECONOMY, WidgetDisplayStyle.GRADUATED_BAR, "#10B981"),
            w("hyp", 2, SensorCatalog.ID_FUEL_CONSUMPTION, WidgetDisplayStyle.GRADUATED_BAR, "#F59E0B"),
            w("hyp", 3, SensorCatalog.ID_FUEL_FLOW, WidgetDisplayStyle.GIANT_DIGITAL, "#10B981"),
            w("hyp", 4, SensorCatalog.ID_TPS, WidgetDisplayStyle.VERTICAL_PILL, "#34D399"),
            w("hyp", 5, SensorCatalog.ID_ENGINE_LOAD, WidgetDisplayStyle.WIDE_SEMI_ARC, "#059669"),
            w("hyp", 6, SensorCatalog.ID_STFT, WidgetDisplayStyle.LIVE_SPARKLINE, "#22C55E"),
            w("hyp", 7, SensorCatalog.ID_LTFT, WidgetDisplayStyle.STATUS_PILL, "#10B981")
        )
    )
}
