package com.hussain.carmind.data.preferences

import com.hussain.carmind.domain.alerts.ConditionalAlertDefaults
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.ui.theme.CarMindColorPalette
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.CustomThemePaletteSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Car Display text/KPI scale factor for mobile vs car head units.
 */
enum class CarDisplayScale(
    val scaleFactor: Float,
    val titleArabic: String,
    val shortTitleArabic: String
) {
    NORMAL(1.0f, "عادي للجوال (1.0x)", "عادي 1.0x"),
    LARGE(1.18f, "كبير لشاشة السيارة (1.18x)", "كبير 1.18x"),
    EXTRA_LARGE(1.35f, "ضخم جداً (1.35x)", "ضخم 1.35x")
}

/**
 * Navigation bar placement strategy.
 */
enum class NavigationLayoutMode(val titleArabic: String) {
    AUTO("تلقائي"),
    SIDE_ALWAYS("جانبي دائماً"),
    BOTTOM_ALWAYS("سفلي دائماً")
}

/**
 * Home hub card visual style options.
 */
enum class HomeCardsStyle(
    val titleArabic: String,
    val subtitleArabic: String
) {
    VIBRANT_COLORED("بطاقات ملونة", "ألوان متدرجة نابضة لكل مركز"),
    THEME_MATCHED("متناغمة مع الثيم", "تستخدم ألوان العالم اللوني النشط"),
    BOLD_OUTLINED("عالية التباين", "إطار واضح وأيقونة كبيرة لقراءة خاطفة")
}

data class CustomThemeConfig(
    val backgroundHex: String = CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX,
    val cardHex: String = CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX,
    val accentHex: String = CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX,
    val textHex: String? = null
)

data class SavedUserTheme(
    val id: String,
    val name: String,
    val config: CustomThemeConfig
)

object ThemeConfigJsonSerializer {
    fun customToJson(config: CustomThemeConfig): String {
        return JSONObject().apply {
            put("bg", CarThemePresets.normalizeHexOrDefault(config.backgroundHex, CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX))
            put("card", CarThemePresets.normalizeHexOrDefault(config.cardHex, CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX))
            put("accent", CarThemePresets.normalizeHexOrDefault(config.accentHex, CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX))
            if (!config.textHex.isNullOrBlank()) {
                CarThemePresets.normalizeHexOrNull(config.textHex)?.let { put("text", it) }
            }
        }.toString()
    }

    fun customFromJson(raw: String?): CustomThemeConfig? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            CustomThemeConfig(
                backgroundHex = CarThemePresets.normalizeHexOrDefault(
                    obj.optString("bg", ""),
                    CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX
                ),
                cardHex = CarThemePresets.normalizeHexOrDefault(
                    obj.optString("card", ""),
                    CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX
                ),
                accentHex = CarThemePresets.normalizeHexOrDefault(
                    obj.optString("accent", ""),
                    CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX
                ),
                textHex = CarThemePresets.normalizeHexOrNull(obj.optString("text", ""))
            )
        }.getOrNull()
    }

    fun savedListToJson(list: List<SavedUserTheme>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("bg", CarThemePresets.normalizeHexOrDefault(item.config.backgroundHex, CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX))
                    put("card", CarThemePresets.normalizeHexOrDefault(item.config.cardHex, CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX))
                    put("accent", CarThemePresets.normalizeHexOrDefault(item.config.accentHex, CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX))
                    CarThemePresets.normalizeHexOrNull(item.config.textHex)?.let { put("text", it) }
                }
            )
        }
        return arr.toString()
    }

    fun savedListFromJson(raw: String?): List<SavedUserTheme> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    add(
                        SavedUserTheme(
                            id = id,
                            name = name,
                            config = CustomThemeConfig(
                                backgroundHex = CarThemePresets.normalizeHexOrDefault(
                                    obj.optString("bg", ""),
                                    CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX
                                ),
                                cardHex = CarThemePresets.normalizeHexOrDefault(
                                    obj.optString("card", ""),
                                    CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX
                                ),
                                accentHex = CarThemePresets.normalizeHexOrDefault(
                                    obj.optString("accent", ""),
                                    CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX
                                ),
                                textHex = CarThemePresets.normalizeHexOrNull(obj.optString("text", ""))
                            )
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Selected OBD engine mode.
 */
enum class ObdEngineMode {
    MOCK,
    BLUETOOTH
}

/**
 * Selected Bluetooth connection transport strategy for OBD-II hardware adapters.
 */
enum class BluetoothConnectionMode(val titleArabic: String, val subtitleArabic: String) {
    AUTO(
        titleArabic = "تلقائي (الأضمن)",
        subtitleArabic = "يختار المسار الأذكى تلقائياً ويتحوّل بين Classic و BLE في نفس الضغطة عند الحاجة"
    ),
    CLASSIC_SPP(
        titleArabic = "كلاسيك (SPP)",
        subtitleArabic = "يجرّب قنوات RFCOMM الكلاسيكية المباشرة فقط بدون إقران إجباري"
    ),
    BLE_GATT(
        titleArabic = "بلوتوث 4.0 (BLE)",
        subtitleArabic = "يفتح قناة BLE GATT مباشرة مع اكتشاف خدمات ELM327 التلقائي"
    )
}

/**
 * Selected MAF (Mass Air Flow) calculation and fuel estimation strategy.
 */
enum class MafCalculationMode {
    /** Uses direct ECU PID 0110 MAF readings (scaled by calibration factor). */
    DIRECT_SENSOR,
    /** Estimates airflow from Engine Displacement, RPM, and Volumetric Efficiency. */
    ESTIMATED_SPEED_DENSITY,
    /** Uses PID 0110 when available (> 0 g/s), otherwise falls back to engine displacement estimation. */
    HYBRID_AUTO
}

/**
 * Selected speed and distance calculation source.
 */
enum class SpeedDistanceSource(val titleArabic: String, val subtitleArabic: String) {
    ECU(
        titleArabic = "كمبيوتر السيارة (OBD2 ECU)",
        subtitleArabic = "يعتمد على قراءة سرعة السيارة المباشرة من حساس المركبة (افتراضي)."
    ),
    GPS(
        titleArabic = "نظام تحديد المواقع (GPS)",
        subtitleArabic = "يستخدم ECU تلقائياً عند التوقف أو عدم توفر إشارة GPS."
    )
}

/**
 * Direct-launch destination or overlay when OBD connects automatically.
 */
enum class AutoLaunchTarget(val titleArabic: String) {
    HOME("الرئيسية"),
    DASHBOARD("لوحة القيادة"),
    DASHBOARD_FULLSCREEN("لوحة القيادة (شاشة كاملة)"),
    FLOATING_HUD("تشغيل النافذة العائمة تلقائياً")
}

/**
 * When RPM Shift Light activates.
 */
enum class ShiftLightActivationMode(val titleArabic: String) {
    PERFORMANCE_AND_SPORT("في التسارع ومود السبورت"),
    PERFORMANCE_ONLY("في التسارع فقط"),
    DASHBOARD_AND_PERFORMANCE("في لوحة القيادة والتسارع"),
    OFF("مطفأ")
}

/**
 * Visual presentation style for RPM Shift Light.
 */
enum class ShiftLightDisplayStyle(val titleArabic: String) {
    F1_TOP_BAR("شريط F1 علوي"),
    FULL_SCREEN_BORDER_FLASH("وميض حواف الشاشة الكاملة")
}

/**
 * Redline flash color for RPM Shift Light.
 */
enum class ShiftLightFlashColor(val titleArabic: String, val hex: String) {
    RED("أحمر", "#FF2E4C"),
    BLUE("أزرق", "#00B0FF")
}

/**
 * Floating Mini-HUD size presets.
 */
enum class FloatingHudSize(val titleArabic: String) {
    SMALL("صغير"),
    MEDIUM("متوسط"),
    LARGE("كبير")
}

/**
 * Floating Mini-HUD sensor stack layout orientation.
 */
enum class FloatingHudLayout(val titleArabic: String) {
    HORIZONTAL("أفقي"),
    VERTICAL("عمودي")
}

/**
 * Visibility and ordering preference for a single card in the Home screen grid.
 */
data class HomeCardPreference(
    val id: String,
    val visible: Boolean = true
)

/**
 * Stable identifiers and default ordering for Home screen's 6 clean hub cards.
 */
object HomeCardIds {
    const val DASHBOARD = "dashboard"
    const val TRIPS_FUEL = "trips"
    const val DIAGNOSTICS = "diagnostics"
    const val PERFORMANCE = "performance"
    const val AI_ADVISOR = "ai_advisor"
    const val GARAGE_MAINTENANCE = "maintenance"

    // Legacy IDs kept for backward-compatible preference & backup migration only
    const val TRIPS = TRIPS_FUEL
    const val MAINTENANCE = GARAGE_MAINTENANCE
    const val DTC = DIAGNOSTICS
    const val MONITOR = DIAGNOSTICS
    const val CHARTS = DIAGNOSTICS
    const val ENGINE_HISTORY = DIAGNOSTICS
    const val FUEL_STATS = TRIPS_FUEL
    const val DRIVING_STYLE = TRIPS_FUEL

    val DEFAULT_ORDER: List<String> = listOf(
        DASHBOARD,
        TRIPS_FUEL,
        DIAGNOSTICS,
        PERFORMANCE,
        AI_ADVISOR,
        GARAGE_MAINTENANCE
    )

    private val LEGACY_MAP: Map<String, String> = mapOf(
        "dashboard" to DASHBOARD,
        "trips" to TRIPS_FUEL,
        "fuel_stats" to TRIPS_FUEL,
        "driving_style" to TRIPS_FUEL,
        "diagnostics" to DIAGNOSTICS,
        "dtc" to DIAGNOSTICS,
        "monitor" to DIAGNOSTICS,
        "charts" to DIAGNOSTICS,
        "engine_history" to DIAGNOSTICS,
        "performance" to PERFORMANCE,
        "ai_advisor" to AI_ADVISOR,
        "maintenance" to GARAGE_MAINTENANCE
    )

    fun defaultCards(): List<HomeCardPreference> =
        DEFAULT_ORDER.map { HomeCardPreference(id = it, visible = true) }

    fun reconcile(saved: List<HomeCardPreference>): List<HomeCardPreference> {
        if (saved.isEmpty()) return defaultCards()
        val seen = HashSet<String>(DEFAULT_ORDER.size)
        val result = ArrayList<HomeCardPreference>(DEFAULT_ORDER.size)
        for (item in saved) {
            val mappedId = LEGACY_MAP[item.id] ?: continue
            if (seen.add(mappedId)) {
                result.add(HomeCardPreference(id = mappedId, visible = item.visible))
            }
        }
        for (id in DEFAULT_ORDER) {
            if (seen.add(id)) {
                result.add(HomeCardPreference(id = id, visible = true))
            }
        }
        if (result.none { it.visible }) {
            result[0] = result[0].copy(visible = true)
        }
        return result
    }
}

/**
 * Selectable metrics for the 3 Home header summary tiles.
 */
object HomeSummaryMetricIds {
    const val TRIP_AVG_FUEL_ECONOMY = "trip_avg_fuel_economy"
    const val COOLANT_TEMP = "coolant_temp"
    const val AVG_SPEED = "avg_speed"
    const val BATTERY_VOLTAGE = "battery_voltage"
    const val FUEL_FLOW = "fuel_flow"
    const val RPM = "rpm"
    const val DISTANCE_KM = "distance_km"
    const val INSTANT_FUEL_ECONOMY = "fuel_economy"
    const val STFT = "stft"
    const val LTFT = "ltft"

    val ALL_ORDERED: List<String> = listOf(
        TRIP_AVG_FUEL_ECONOMY,
        COOLANT_TEMP,
        AVG_SPEED,
        BATTERY_VOLTAGE,
        FUEL_FLOW,
        RPM,
        DISTANCE_KM,
        INSTANT_FUEL_ECONOMY,
        STFT,
        LTFT
    )

    val DEFAULT_IDS: List<String> = listOf(
        TRIP_AVG_FUEL_ECONOMY,
        COOLANT_TEMP,
        AVG_SPEED
    )

    fun reconcile(ids: List<String>): List<String> {
        val valid = ALL_ORDERED.toSet()
        val picked = ArrayList<String>(3)
        for (id in ids) {
            if (id in valid && id !in picked) {
                picked.add(id)
                if (picked.size == 3) return picked
            }
        }
        for (fallback in DEFAULT_IDS) {
            if (fallback !in picked) {
                picked.add(fallback)
                if (picked.size == 3) return picked
            }
        }
        return DEFAULT_IDS
    }
}

/**
 * Persisted CarMind configuration stored in Jetpack DataStore.
 */
data class CarMindPreferences(
    val engineMode: ObdEngineMode = ObdEngineMode.MOCK,
    val bluetoothConnectionMode: BluetoothConnectionMode = BluetoothConnectionMode.AUTO,
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val vehicleName: String = DEFAULT_VEHICLE_NAME,
    val pollingIntervalMs: Long = DEFAULT_POLLING_INTERVAL_MS,
    val autoReconnect: Boolean = true,
    val geminiApiKey: String = "",
    val engineDisplacementLiters: Float = DEFAULT_ENGINE_DISPLACEMENT_LITERS,
    val fuelPricePerLiter: Float = DEFAULT_FUEL_PRICE_PER_LITER,
    val mafCalculationMode: MafCalculationMode = MafCalculationMode.DIRECT_SENSOR,
    val mafVolumetricEfficiencyPercent: Int = DEFAULT_VOLUMETRIC_EFFICIENCY_PERCENT,
    val mafCalibrationFactor: Float = DEFAULT_MAF_CALIBRATION_FACTOR,
    val pinnedSensorIds: Set<String> = emptySet(),
    val autoStartOnBoot: Boolean = true,
    val tripResumeGraceMinutes: Int = DEFAULT_TRIP_RESUME_GRACE_MINUTES,
    val voiceAlertsEnabled: Boolean = true,
    val coolantAlertThresholdC: Int = DEFAULT_COOLANT_ALERT_THRESHOLD_C,
    val batteryLowAlertThresholdV: Float = DEFAULT_BATTERY_LOW_ALERT_THRESHOLD_V,
    val overspeedThresholdKmh: Int = DEFAULT_OVERSPEED_THRESHOLD_KMH,
    val dfcoDetectionEnabled: Boolean = true,
    val speedDistanceSource: SpeedDistanceSource = SpeedDistanceSource.ECU,
    val homeCards: List<HomeCardPreference> = HomeCardIds.defaultCards(),
    val homeGridColumns: Int = DEFAULT_HOME_GRID_COLUMNS,
    val homeCardCompact: Boolean = false,
    val showHomeSummaryCard: Boolean = true,
    val homeSummaryMetricIds: List<String> = HomeSummaryMetricIds.DEFAULT_IDS,
    val geminiFastModel: String = DEFAULT_GEMINI_FAST_MODEL,
    val geminiDeepModel: String = DEFAULT_GEMINI_DEEP_MODEL,
    val aiAutoSyncEnabled: Boolean = true,
    val gpsRouteRecordingEnabled: Boolean = true,
    // Batch 2 Upgrade: Theme, Shift Light, Floating Mini-HUD, Auto-Launch, Warm-Up, End-of-Trip Popup, Conditional Alerts
    val themeAccentColorHex: String = DEFAULT_THEME_ACCENT_HEX,
    val autoLaunchTarget: AutoLaunchTarget = AutoLaunchTarget.HOME,
    val shiftLightWarningRpm: Int = DEFAULT_SHIFT_WARNING_RPM,
    val shiftLightRedlineRpm: Int = DEFAULT_SHIFT_REDLINE_RPM,
    val shiftLightActivationMode: ShiftLightActivationMode = ShiftLightActivationMode.PERFORMANCE_AND_SPORT,
    val shiftLightDisplayStyle: ShiftLightDisplayStyle = ShiftLightDisplayStyle.F1_TOP_BAR,
    val shiftLightFlashColor: ShiftLightFlashColor = ShiftLightFlashColor.RED,
    val shiftLightAudioEnabled: Boolean = true,
    val floatingHudEnabled: Boolean = false,
    val floatingHudAutoOnDangerOnly: Boolean = false,
    val liteGraphicsMode: Boolean = false,
    val floatingHudSensorIds: List<String> = DEFAULT_FLOATING_HUD_SENSOR_IDS,
    val floatingHudSize: FloatingHudSize = FloatingHudSize.MEDIUM,
    val floatingHudOpacityPercent: Int = DEFAULT_FLOATING_HUD_OPACITY_PERCENT,
    val floatingHudLayout: FloatingHudLayout = FloatingHudLayout.HORIZONTAL,
    val floatingHudPositionLocked: Boolean = false,
    val floatingHudPosX: Int = DEFAULT_FLOATING_HUD_POS_X,
    val floatingHudPosY: Int = DEFAULT_FLOATING_HUD_POS_Y,
    val warmUpBannerEnabled: Boolean = true,
    val warmUpTargetTempC: Int = DEFAULT_WARM_UP_TARGET_TEMP_C,
    val endOfTripPopupEnabled: Boolean = true,
    val conditionalAlertRules: List<ConditionalAlertRule> = ConditionalAlertDefaults.builtInRules(),
    // Visual Upgrade Batch 1 (v1.1): 10 Full Visual Themes + Theme Studio + Sunlight Boost + Car Scale + Nav Layout + Home Style
    val selectedThemeId: String = CarThemeCatalog.DEFAULT_THEME_ID,
    val customThemeConfig: CustomThemeConfig = CustomThemeConfig(),
    val savedCustomThemes: List<SavedUserTheme> = emptyList(),
    val autoDayNightEnabled: Boolean = false,
    val autoDayThemeId: String = CarThemeCatalog.DEFAULT_DAY_THEME_ID,
    val autoNightThemeId: String = CarThemeCatalog.DEFAULT_NIGHT_THEME_ID,
    val sunlightBoostActive: Boolean = false,
    val carDisplayScale: CarDisplayScale = CarDisplayScale.NORMAL,
    val navigationLayoutMode: NavigationLayoutMode = NavigationLayoutMode.AUTO,
    val homeCardsStyle: HomeCardsStyle = HomeCardsStyle.THEME_MATCHED,
    val surfaceTexture: SurfaceTexture = SurfaceTexture.CLEAN_MATTE,
    val customAccentOverrideHex: String? = null,
    val customNeedleOverrideHex: String? = null,
    val customWarningOverrideHex: String? = null,
    val customDangerOverrideHex: String? = null,
    val updateManifestUrl: String = DEFAULT_UPDATE_MANIFEST_URL,
    // v1.5: Auto-launch opt-in (OFF by default), persisted supported PIDs per vehicle, custom presets, app-wide Arabic font
    val autoLaunchOnEngineStart: Boolean = false,
    val knownSupportedSensorsByVehicle: Map<Long, Set<String>> = emptyMap(),
    val customDashboardPresets: List<CustomDashboardPreset> = emptyList(),
    val appFontStyle: TitleFontStyle = TitleFontStyle.CAIRO
) {
    fun resolvePalette(
        isSportMode: Boolean,
        hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    ): CarMindColorPalette = CarThemeCatalog.resolvePalette(
        selectedThemeId = selectedThemeId,
        customSpec = CustomThemePaletteSpec(
            id = CarThemeCatalog.THEME_CUSTOM,
            name = "ثيم مخصص",
            backgroundHex = customThemeConfig.backgroundHex,
            cardHex = customThemeConfig.cardHex,
            accentHex = customThemeConfig.accentHex,
            textHex = customThemeConfig.textHex
        ),
        savedSpecs = savedCustomThemes.map {
            CustomThemePaletteSpec(
                id = it.id,
                name = it.name,
                backgroundHex = it.config.backgroundHex,
                cardHex = it.config.cardHex,
                accentHex = it.config.accentHex,
                textHex = it.config.textHex
            )
        },
        isSportMode = isSportMode,
        sunlightBoostActive = sunlightBoostActive,
        autoDayNightEnabled = autoDayNightEnabled,
        autoDayThemeId = autoDayThemeId,
        autoNightThemeId = autoNightThemeId,
        hourOfDay = hourOfDay,
        accentOverrideHex = customAccentOverrideHex,
        needleOverrideHex = customNeedleOverrideHex,
        warningOverrideHex = customWarningOverrideHex,
        dangerOverrideHex = customDangerOverrideHex
    )

    companion object {
        const val DEFAULT_THEME_ACCENT_HEX = CarThemePresets.DEFAULT_ACCENT_HEX
        const val DEFAULT_SHIFT_WARNING_RPM = 4800
        const val MIN_SHIFT_WARNING_RPM = 2500
        const val MAX_SHIFT_WARNING_RPM = 7500
        const val DEFAULT_SHIFT_REDLINE_RPM = 5800
        const val MIN_SHIFT_REDLINE_RPM = 3000
        const val MAX_SHIFT_REDLINE_RPM = 8500
        val DEFAULT_FLOATING_HUD_SENSOR_IDS: List<String> = listOf(
            "coolant_temp",
            "speed",
            "battery_voltage"
        )
        const val DEFAULT_FLOATING_HUD_OPACITY_PERCENT = 88
        const val MIN_FLOATING_HUD_OPACITY_PERCENT = 30
        const val MAX_FLOATING_HUD_OPACITY_PERCENT = 100
        const val DEFAULT_FLOATING_HUD_POS_X = 36
        const val DEFAULT_FLOATING_HUD_POS_Y = 120
        const val DEFAULT_WARM_UP_TARGET_TEMP_C = 78
        const val MIN_WARM_UP_TARGET_TEMP_C = 60
        const val MAX_WARM_UP_TARGET_TEMP_C = 92
        const val DEFAULT_VEHICLE_NAME = "سيارتي • 1.6L"
        const val DEFAULT_HOME_GRID_COLUMNS = 0 // 0 = Automatic responsive
        const val DEFAULT_GEMINI_FAST_MODEL = "gemini-2.5-flash"
        const val DEFAULT_GEMINI_DEEP_MODEL = "gemini-2.5-pro"
        const val DEFAULT_POLLING_INTERVAL_MS = 250L
        const val MIN_POLLING_INTERVAL_MS = 50L
        const val MAX_POLLING_INTERVAL_MS = 2000L
        const val DEFAULT_UPDATE_MANIFEST_URL = ""

        const val DEFAULT_ENGINE_DISPLACEMENT_LITERS = 1.6f
        const val MIN_ENGINE_DISPLACEMENT_LITERS = 0.5f
        const val MAX_ENGINE_DISPLACEMENT_LITERS = 8.0f

        const val DEFAULT_FUEL_PRICE_PER_LITER = 2.18f
        const val MIN_FUEL_PRICE_PER_LITER = 0.1f
        const val MAX_FUEL_PRICE_PER_LITER = 100.0f

        const val DEFAULT_VOLUMETRIC_EFFICIENCY_PERCENT = 85
        const val MIN_VOLUMETRIC_EFFICIENCY_PERCENT = 50
        const val MAX_VOLUMETRIC_EFFICIENCY_PERCENT = 120

        const val DEFAULT_MAF_CALIBRATION_FACTOR = 1.0f
        const val MIN_MAF_CALIBRATION_FACTOR = 0.5f
        const val MAX_MAF_CALIBRATION_FACTOR = 1.5f

        const val DEFAULT_TRIP_RESUME_GRACE_MINUTES = 10
        const val MIN_TRIP_RESUME_GRACE_MINUTES = 1
        const val MAX_TRIP_RESUME_GRACE_MINUTES = 30

        const val DEFAULT_COOLANT_ALERT_THRESHOLD_C = 103
        const val MIN_COOLANT_ALERT_THRESHOLD_C = 95
        const val MAX_COOLANT_ALERT_THRESHOLD_C = 118

        const val DEFAULT_BATTERY_LOW_ALERT_THRESHOLD_V = 12.2f
        const val MIN_BATTERY_LOW_ALERT_THRESHOLD_V = 11.2f
        const val MAX_BATTERY_LOW_ALERT_THRESHOLD_V = 12.6f

        const val DEFAULT_OVERSPEED_THRESHOLD_KMH = 120
        const val MIN_OVERSPEED_THRESHOLD_KMH = 60
        const val MAX_OVERSPEED_THRESHOLD_KMH = 220
    }
}

/**
 * Repository contract for persisting and observing CarMind preferences.
 */
interface UserPreferencesRepository {
    val preferences: Flow<CarMindPreferences>
    val dashboardConfig: Flow<DashboardConfig>
    val performanceRecords: Flow<List<PerformanceRunRecord>>
        get() = emptyFlow()

    suspend fun setEngineMode(mode: ObdEngineMode)
    suspend fun setBluetoothConnectionMode(mode: BluetoothConnectionMode) {}
    suspend fun setLastConnectedDevice(address: String, name: String)
    suspend fun clearLastConnectedDevice()
    suspend fun setVehicleName(name: String) {}
    suspend fun setPollingIntervalMs(intervalMs: Long)
    suspend fun setAutoReconnect(enabled: Boolean)
    suspend fun setGeminiApiKey(apiKey: String)
    suspend fun setEngineDisplacementLiters(liters: Float)
    suspend fun setFuelPricePerLiter(pricePerLiter: Float)
    suspend fun setMafCalculationMode(mode: MafCalculationMode)
    suspend fun setMafVolumetricEfficiencyPercent(percent: Int)
    suspend fun setMafCalibrationFactor(factor: Float)
    suspend fun togglePinnedSensor(sensorId: String)
    suspend fun setPinnedSensors(sensorIds: Set<String>)
    suspend fun saveDashboardConfig(config: DashboardConfig)
    suspend fun savePerformanceRecords(records: List<PerformanceRunRecord>) {}
    suspend fun setAutoStartOnBoot(enabled: Boolean) {}
    suspend fun setTripResumeGraceMinutes(minutes: Int) {}
    suspend fun setVoiceAlertsEnabled(enabled: Boolean) {}
    suspend fun setCoolantAlertThresholdC(tempC: Int) {}
    suspend fun setBatteryLowAlertThresholdV(voltage: Float) {}
    suspend fun setOverspeedThresholdKmh(speedKmh: Int) {}
    suspend fun setDfcoDetectionEnabled(enabled: Boolean) {}
    suspend fun setSpeedDistanceSource(source: SpeedDistanceSource) {}
    suspend fun saveHomeCards(cards: List<HomeCardPreference>) {}
    suspend fun setHomeGridColumns(columns: Int) {}
    suspend fun setHomeCardCompact(compact: Boolean) {}
    suspend fun setShowHomeSummaryCard(show: Boolean) {}
    suspend fun setHomeSummaryMetrics(metricIds: List<String>) {}
    suspend fun setGeminiFastModel(modelId: String) {}
    suspend fun setGeminiDeepModel(modelId: String) {}
    suspend fun setAiAutoSyncEnabled(enabled: Boolean) {}
    suspend fun setGpsRouteRecordingEnabled(enabled: Boolean) {}
    suspend fun setThemeAccentColorHex(hex: String) {}
    suspend fun setAutoLaunchTarget(target: AutoLaunchTarget) {}
    suspend fun setShiftLightWarningRpm(rpm: Int) {}
    suspend fun setShiftLightRedlineRpm(rpm: Int) {}
    suspend fun setShiftLightActivationMode(mode: ShiftLightActivationMode) {}
    suspend fun setShiftLightDisplayStyle(style: ShiftLightDisplayStyle) {}
    suspend fun setShiftLightFlashColor(color: ShiftLightFlashColor) {}
    suspend fun setShiftLightAudioEnabled(enabled: Boolean) {}
    suspend fun setFloatingHudEnabled(enabled: Boolean) {}
    suspend fun setFloatingHudSensorIds(sensorIds: List<String>) {}
    suspend fun setFloatingHudSize(size: FloatingHudSize) {}
    suspend fun setFloatingHudOpacityPercent(percent: Int) {}
    suspend fun setFloatingHudLayout(layout: FloatingHudLayout) {}
    suspend fun setFloatingHudPositionLocked(locked: Boolean) {}
    suspend fun setFloatingHudPosition(x: Int, y: Int) {}
    suspend fun setWarmUpBannerEnabled(enabled: Boolean) {}
    suspend fun setWarmUpTargetTempC(tempC: Int) {}
    suspend fun setEndOfTripPopupEnabled(enabled: Boolean) {}
    suspend fun setFloatingHudAutoOnDangerOnly(enabled: Boolean) {}
    suspend fun setLiteGraphicsMode(enabled: Boolean) {}
    suspend fun saveConditionalAlertRules(rules: List<ConditionalAlertRule>) {}
    suspend fun setSelectedThemeId(themeId: String) {}
    suspend fun setCustomThemeConfig(config: CustomThemeConfig) {}
    suspend fun saveSavedCustomThemes(themes: List<SavedUserTheme>) {}
    suspend fun setAutoDayNightEnabled(enabled: Boolean) {}
    suspend fun setAutoDayThemeId(themeId: String) {}
    suspend fun setAutoNightThemeId(themeId: String) {}
    suspend fun setSunlightBoostActive(active: Boolean) {}
    suspend fun setCarDisplayScale(scale: CarDisplayScale) {}
    suspend fun setNavigationLayoutMode(mode: NavigationLayoutMode) {}
    suspend fun setHomeCardsStyle(style: HomeCardsStyle) {}
    suspend fun setSurfaceTexture(texture: SurfaceTexture) {}
    suspend fun setThemeColorOverrides(
        accentHex: String?,
        needleHex: String?,
        warningHex: String?,
        dangerHex: String?
    ) {}
    suspend fun setUpdateManifestUrl(url: String) {}
    suspend fun setAutoLaunchOnEngineStart(enabled: Boolean) {}
    suspend fun setKnownSupportedSensors(vehicleId: Long, sensorIds: Set<String>) {}
    suspend fun saveCustomDashboardPresets(presets: List<CustomDashboardPreset>) {}
    suspend fun setAppFontStyle(style: TitleFontStyle) {}
}
