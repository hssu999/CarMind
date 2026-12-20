package com.hussain.carmind.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.alerts.ConditionalAlertJsonSerializer
import com.hussain.carmind.data.dashboard.DashboardConfigJsonSerializer
import com.hussain.carmind.data.dashboard.DashboardDefaults
import com.hussain.carmind.data.performance.PerformanceHistoryJsonSerializer
import com.hussain.carmind.domain.alerts.ConditionalAlertDefaults
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarThemePresets
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val DATASTORE_NAME = "carmind_preferences"

val Context.carMindDataStore: DataStore<Preferences> by preferencesDataStore(name = DATASTORE_NAME)

/**
 * Jetpack DataStore implementation of [UserPreferencesRepository].
 * Every read and write runs strictly on [DispatcherProvider.io].
 */
class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider
) : UserPreferencesRepository {

    private object Keys {
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val BLUETOOTH_CONNECTION_MODE = stringPreferencesKey("bluetooth_connection_mode")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val VEHICLE_NAME = stringPreferencesKey("vehicle_name")
        val POLLING_INTERVAL_MS = longPreferencesKey("polling_interval_ms")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val ENGINE_DISPLACEMENT_LITERS = floatPreferencesKey("engine_displacement_liters")
        val FUEL_PRICE_PER_LITER = floatPreferencesKey("fuel_price_per_liter")
        val MAF_CALCULATION_MODE = stringPreferencesKey("maf_calculation_mode")
        val MAF_VOLUMETRIC_EFFICIENCY_PERCENT = intPreferencesKey("maf_volumetric_efficiency_percent")
        val MAF_CALIBRATION_FACTOR = floatPreferencesKey("maf_calibration_factor")
        val PINNED_SENSOR_IDS = stringSetPreferencesKey("pinned_sensor_ids")
        val DASHBOARD_CONFIG_JSON = stringPreferencesKey("dashboard_config_json")
        val PERFORMANCE_RECORDS_JSON = stringPreferencesKey("performance_records_json")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val TRIP_RESUME_GRACE_MINUTES = intPreferencesKey("trip_resume_grace_minutes")
        val VOICE_ALERTS_ENABLED = booleanPreferencesKey("voice_alerts_enabled")
        val COOLANT_ALERT_THRESHOLD_C = intPreferencesKey("coolant_alert_threshold_c")
        val BATTERY_LOW_ALERT_THRESHOLD_V = floatPreferencesKey("battery_low_alert_threshold_v")
        val OVERSPEED_THRESHOLD_KMH = intPreferencesKey("overspeed_threshold_kmh")
        val DFCO_DETECTION_ENABLED = booleanPreferencesKey("dfco_detection_enabled")
        val SPEED_DISTANCE_SOURCE = stringPreferencesKey("speed_distance_source")
        val HOME_CARDS_JSON = stringPreferencesKey("home_cards_json")
        val HOME_GRID_COLUMNS = intPreferencesKey("home_grid_columns")
        val HOME_CARD_COMPACT = booleanPreferencesKey("home_card_compact")
        val SHOW_HOME_SUMMARY_CARD = booleanPreferencesKey("show_home_summary_card")
        val HOME_SUMMARY_METRICS = stringPreferencesKey("home_summary_metrics")
        val GEMINI_FAST_MODEL = stringPreferencesKey("gemini_fast_model")
        val GEMINI_DEEP_MODEL = stringPreferencesKey("gemini_deep_model")
        val AI_AUTO_SYNC_ENABLED = booleanPreferencesKey("ai_auto_sync_enabled")
        val GPS_ROUTE_RECORDING_ENABLED = booleanPreferencesKey("gps_route_recording_enabled")
        val THEME_ACCENT_COLOR_HEX = stringPreferencesKey("theme_accent_color_hex")
        val AUTO_LAUNCH_TARGET = stringPreferencesKey("auto_launch_target")
        val SHIFT_LIGHT_WARNING_RPM = intPreferencesKey("shift_light_warning_rpm")
        val SHIFT_LIGHT_REDLINE_RPM = intPreferencesKey("shift_light_redline_rpm")
        val SHIFT_LIGHT_ACTIVATION_MODE = stringPreferencesKey("shift_light_activation_mode")
        val SHIFT_LIGHT_DISPLAY_STYLE = stringPreferencesKey("shift_light_display_style")
        val SHIFT_LIGHT_FLASH_COLOR = stringPreferencesKey("shift_light_flash_color")
        val SHIFT_LIGHT_AUDIO_ENABLED = booleanPreferencesKey("shift_light_audio_enabled")
        val FLOATING_HUD_ENABLED = booleanPreferencesKey("floating_hud_enabled")
        val FLOATING_HUD_AUTO_ON_DANGER_ONLY = booleanPreferencesKey("floating_hud_auto_on_danger_only")
        val LITE_GRAPHICS_MODE = booleanPreferencesKey("lite_graphics_mode")
        val FLOATING_HUD_SENSOR_IDS = stringPreferencesKey("floating_hud_sensor_ids")
        val FLOATING_HUD_SIZE = stringPreferencesKey("floating_hud_size")
        val FLOATING_HUD_OPACITY_PERCENT = intPreferencesKey("floating_hud_opacity_percent")
        val FLOATING_HUD_LAYOUT = stringPreferencesKey("floating_hud_layout")
        val FLOATING_HUD_POSITION_LOCKED = booleanPreferencesKey("floating_hud_position_locked")
        val FLOATING_HUD_POS_X = intPreferencesKey("floating_hud_pos_x")
        val FLOATING_HUD_POS_Y = intPreferencesKey("floating_hud_pos_y")
        val WARM_UP_BANNER_ENABLED = booleanPreferencesKey("warm_up_banner_enabled")
        val WARM_UP_TARGET_TEMP_C = intPreferencesKey("warm_up_target_temp_c")
        val END_OF_TRIP_POPUP_ENABLED = booleanPreferencesKey("end_of_trip_popup_enabled")
        val CONDITIONAL_ALERT_RULES_JSON = stringPreferencesKey("conditional_alert_rules_json")
        val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
        val CUSTOM_THEME_CONFIG_JSON = stringPreferencesKey("custom_theme_config_json")
        val SAVED_CUSTOM_THEMES_JSON = stringPreferencesKey("saved_custom_themes_json")
        val AUTO_DAY_NIGHT_ENABLED = booleanPreferencesKey("auto_day_night_enabled")
        val AUTO_DAY_THEME_ID = stringPreferencesKey("auto_day_theme_id")
        val AUTO_NIGHT_THEME_ID = stringPreferencesKey("auto_night_theme_id")
        val SUNLIGHT_BOOST_ACTIVE = booleanPreferencesKey("sunlight_boost_active")
        val CAR_DISPLAY_SCALE = stringPreferencesKey("car_display_scale")
        val NAVIGATION_LAYOUT_MODE = stringPreferencesKey("navigation_layout_mode")
        val HOME_CARDS_STYLE = stringPreferencesKey("home_cards_style")
        val SURFACE_TEXTURE = stringPreferencesKey("surface_texture")
        val THEME_ACCENT_OVERRIDE_HEX = stringPreferencesKey("theme_accent_override_hex")
        val THEME_NEEDLE_OVERRIDE_HEX = stringPreferencesKey("theme_needle_override_hex")
        val THEME_WARNING_OVERRIDE_HEX = stringPreferencesKey("theme_warning_override_hex")
        val THEME_DANGER_OVERRIDE_HEX = stringPreferencesKey("theme_danger_override_hex")
        val UPDATE_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        val AUTO_LAUNCH_ON_ENGINE_START = booleanPreferencesKey("auto_launch_on_engine_start")
        val KNOWN_SUPPORTED_PIDS_BY_VEHICLE_JSON = stringPreferencesKey("known_supported_pids_by_vehicle_json")
        val CUSTOM_DASHBOARD_PRESETS_JSON = stringPreferencesKey("custom_dashboard_presets_json")
        val APP_FONT_STYLE = stringPreferencesKey("app_font_style")
    }

    override val preferences: Flow<CarMindPreferences> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            val rawMode = prefs[Keys.ENGINE_MODE]
            val engineMode = ObdEngineMode.entries.firstOrNull { it.name == rawMode }
                ?: ObdEngineMode.MOCK
            val rawBtConnMode = prefs[Keys.BLUETOOTH_CONNECTION_MODE]
            val btConnMode = BluetoothConnectionMode.entries.firstOrNull { it.name == rawBtConnMode }
                ?: BluetoothConnectionMode.AUTO
            val rawInterval = prefs[Keys.POLLING_INTERVAL_MS]
                ?: CarMindPreferences.DEFAULT_POLLING_INTERVAL_MS
            val rawMafMode = prefs[Keys.MAF_CALCULATION_MODE]
            val mafMode = MafCalculationMode.entries.firstOrNull { it.name == rawMafMode }
                ?: MafCalculationMode.DIRECT_SENSOR
            val rawSpeedSource = prefs[Keys.SPEED_DISTANCE_SOURCE]
            val speedSource = SpeedDistanceSource.entries.firstOrNull { it.name == rawSpeedSource }
                ?: SpeedDistanceSource.ECU
            val autoLaunchTarget = AutoLaunchTarget.entries.firstOrNull {
                it.name == prefs[Keys.AUTO_LAUNCH_TARGET]
            } ?: AutoLaunchTarget.HOME
            val shiftActivation = ShiftLightActivationMode.entries.firstOrNull {
                it.name == prefs[Keys.SHIFT_LIGHT_ACTIVATION_MODE]
            } ?: ShiftLightActivationMode.PERFORMANCE_AND_SPORT
            val shiftDisplayStyle = ShiftLightDisplayStyle.entries.firstOrNull {
                it.name == prefs[Keys.SHIFT_LIGHT_DISPLAY_STYLE]
            } ?: ShiftLightDisplayStyle.F1_TOP_BAR
            val shiftFlashColor = ShiftLightFlashColor.entries.firstOrNull {
                it.name == prefs[Keys.SHIFT_LIGHT_FLASH_COLOR]
            } ?: ShiftLightFlashColor.RED
            val hudSize = FloatingHudSize.entries.firstOrNull {
                it.name == prefs[Keys.FLOATING_HUD_SIZE]
            } ?: FloatingHudSize.MEDIUM
            val hudLayout = FloatingHudLayout.entries.firstOrNull {
                it.name == prefs[Keys.FLOATING_HUD_LAYOUT]
            } ?: FloatingHudLayout.HORIZONTAL
            val warnRpm = (prefs[Keys.SHIFT_LIGHT_WARNING_RPM] ?: CarMindPreferences.DEFAULT_SHIFT_WARNING_RPM)
                .coerceIn(CarMindPreferences.MIN_SHIFT_WARNING_RPM, CarMindPreferences.MAX_SHIFT_WARNING_RPM)
            val redlineRpm = (prefs[Keys.SHIFT_LIGHT_REDLINE_RPM] ?: CarMindPreferences.DEFAULT_SHIFT_REDLINE_RPM)
                .coerceIn(
                    maxOf(CarMindPreferences.MIN_SHIFT_REDLINE_RPM, warnRpm + 200),
                    CarMindPreferences.MAX_SHIFT_REDLINE_RPM
                )

            CarMindPreferences(
                engineMode = engineMode,
                bluetoothConnectionMode = btConnMode,
                lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS]?.takeIf { it.isNotBlank() },
                lastDeviceName = prefs[Keys.LAST_DEVICE_NAME]?.takeIf { it.isNotBlank() },
                vehicleName = prefs[Keys.VEHICLE_NAME]?.takeIf { it.isNotBlank() }
                    ?: CarMindPreferences.DEFAULT_VEHICLE_NAME,
                pollingIntervalMs = rawInterval.coerceIn(
                    CarMindPreferences.MIN_POLLING_INTERVAL_MS,
                    CarMindPreferences.MAX_POLLING_INTERVAL_MS
                ),
                autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
                geminiApiKey = prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty(),
                engineDisplacementLiters = clampFinite(
                    value = prefs[Keys.ENGINE_DISPLACEMENT_LITERS],
                    defaultValue = CarMindPreferences.DEFAULT_ENGINE_DISPLACEMENT_LITERS,
                    min = CarMindPreferences.MIN_ENGINE_DISPLACEMENT_LITERS,
                    max = CarMindPreferences.MAX_ENGINE_DISPLACEMENT_LITERS
                ),
                fuelPricePerLiter = clampFinite(
                    value = prefs[Keys.FUEL_PRICE_PER_LITER],
                    defaultValue = CarMindPreferences.DEFAULT_FUEL_PRICE_PER_LITER,
                    min = CarMindPreferences.MIN_FUEL_PRICE_PER_LITER,
                    max = CarMindPreferences.MAX_FUEL_PRICE_PER_LITER
                ),
                mafCalculationMode = mafMode,
                mafVolumetricEfficiencyPercent = (
                    prefs[Keys.MAF_VOLUMETRIC_EFFICIENCY_PERCENT]
                        ?: CarMindPreferences.DEFAULT_VOLUMETRIC_EFFICIENCY_PERCENT
                    ).coerceIn(
                        CarMindPreferences.MIN_VOLUMETRIC_EFFICIENCY_PERCENT,
                        CarMindPreferences.MAX_VOLUMETRIC_EFFICIENCY_PERCENT
                    ),
                mafCalibrationFactor = clampFinite(
                    value = prefs[Keys.MAF_CALIBRATION_FACTOR],
                    defaultValue = CarMindPreferences.DEFAULT_MAF_CALIBRATION_FACTOR,
                    min = CarMindPreferences.MIN_MAF_CALIBRATION_FACTOR,
                    max = CarMindPreferences.MAX_MAF_CALIBRATION_FACTOR
                ),
                pinnedSensorIds = prefs[Keys.PINNED_SENSOR_IDS].orEmpty(),
                autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
                tripResumeGraceMinutes = (
                    prefs[Keys.TRIP_RESUME_GRACE_MINUTES]
                        ?: CarMindPreferences.DEFAULT_TRIP_RESUME_GRACE_MINUTES
                    ).coerceIn(
                        CarMindPreferences.MIN_TRIP_RESUME_GRACE_MINUTES,
                        CarMindPreferences.MAX_TRIP_RESUME_GRACE_MINUTES
                    ),
                voiceAlertsEnabled = prefs[Keys.VOICE_ALERTS_ENABLED] ?: true,
                coolantAlertThresholdC = (
                    prefs[Keys.COOLANT_ALERT_THRESHOLD_C]
                        ?: CarMindPreferences.DEFAULT_COOLANT_ALERT_THRESHOLD_C
                    ).coerceIn(
                        CarMindPreferences.MIN_COOLANT_ALERT_THRESHOLD_C,
                        CarMindPreferences.MAX_COOLANT_ALERT_THRESHOLD_C
                    ),
                batteryLowAlertThresholdV = clampFinite(
                    value = prefs[Keys.BATTERY_LOW_ALERT_THRESHOLD_V],
                    defaultValue = CarMindPreferences.DEFAULT_BATTERY_LOW_ALERT_THRESHOLD_V,
                    min = CarMindPreferences.MIN_BATTERY_LOW_ALERT_THRESHOLD_V,
                    max = CarMindPreferences.MAX_BATTERY_LOW_ALERT_THRESHOLD_V
                ),
                overspeedThresholdKmh = (
                    prefs[Keys.OVERSPEED_THRESHOLD_KMH]
                        ?: CarMindPreferences.DEFAULT_OVERSPEED_THRESHOLD_KMH
                    ).coerceIn(
                        CarMindPreferences.MIN_OVERSPEED_THRESHOLD_KMH,
                        CarMindPreferences.MAX_OVERSPEED_THRESHOLD_KMH
                    ),
                dfcoDetectionEnabled = prefs[Keys.DFCO_DETECTION_ENABLED] ?: true,
                speedDistanceSource = speedSource,
                homeCards = parseHomeCardsJson(prefs[Keys.HOME_CARDS_JSON]),
                homeGridColumns = (prefs[Keys.HOME_GRID_COLUMNS] ?: CarMindPreferences.DEFAULT_HOME_GRID_COLUMNS)
                    .let { if (it in 2..4) it else 0 },
                homeCardCompact = prefs[Keys.HOME_CARD_COMPACT] ?: false,
                showHomeSummaryCard = prefs[Keys.SHOW_HOME_SUMMARY_CARD] ?: true,
                homeSummaryMetricIds = parseHomeSummaryMetrics(prefs[Keys.HOME_SUMMARY_METRICS]),
                geminiFastModel = prefs[Keys.GEMINI_FAST_MODEL]?.trim()?.takeIf { it.isNotBlank() }
                    ?: CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL,
                geminiDeepModel = prefs[Keys.GEMINI_DEEP_MODEL]?.trim()?.takeIf { it.isNotBlank() }
                    ?: CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL,
                aiAutoSyncEnabled = prefs[Keys.AI_AUTO_SYNC_ENABLED] ?: true,
                gpsRouteRecordingEnabled = prefs[Keys.GPS_ROUTE_RECORDING_ENABLED] ?: true,
                themeAccentColorHex = CarThemePresets.normalizeHexOrDefault(
                    prefs[Keys.THEME_ACCENT_COLOR_HEX],
                    CarMindPreferences.DEFAULT_THEME_ACCENT_HEX
                ),
                autoLaunchTarget = autoLaunchTarget,
                shiftLightWarningRpm = warnRpm,
                shiftLightRedlineRpm = redlineRpm,
                shiftLightActivationMode = shiftActivation,
                shiftLightDisplayStyle = shiftDisplayStyle,
                shiftLightFlashColor = shiftFlashColor,
                shiftLightAudioEnabled = prefs[Keys.SHIFT_LIGHT_AUDIO_ENABLED] ?: true,
                floatingHudEnabled = prefs[Keys.FLOATING_HUD_ENABLED] ?: false,
                floatingHudAutoOnDangerOnly = prefs[Keys.FLOATING_HUD_AUTO_ON_DANGER_ONLY] ?: false,
                liteGraphicsMode = prefs[Keys.LITE_GRAPHICS_MODE] ?: false,
                floatingHudSensorIds = parseFloatingHudSensors(prefs[Keys.FLOATING_HUD_SENSOR_IDS]),
                floatingHudSize = hudSize,
                floatingHudOpacityPercent = (prefs[Keys.FLOATING_HUD_OPACITY_PERCENT]
                    ?: CarMindPreferences.DEFAULT_FLOATING_HUD_OPACITY_PERCENT)
                    .coerceIn(
                        CarMindPreferences.MIN_FLOATING_HUD_OPACITY_PERCENT,
                        CarMindPreferences.MAX_FLOATING_HUD_OPACITY_PERCENT
                    ),
                floatingHudLayout = hudLayout,
                floatingHudPositionLocked = prefs[Keys.FLOATING_HUD_POSITION_LOCKED] ?: false,
                floatingHudPosX = prefs[Keys.FLOATING_HUD_POS_X] ?: CarMindPreferences.DEFAULT_FLOATING_HUD_POS_X,
                floatingHudPosY = prefs[Keys.FLOATING_HUD_POS_Y] ?: CarMindPreferences.DEFAULT_FLOATING_HUD_POS_Y,
                warmUpBannerEnabled = prefs[Keys.WARM_UP_BANNER_ENABLED] ?: true,
                warmUpTargetTempC = (prefs[Keys.WARM_UP_TARGET_TEMP_C]
                    ?: CarMindPreferences.DEFAULT_WARM_UP_TARGET_TEMP_C)
                    .coerceIn(
                        CarMindPreferences.MIN_WARM_UP_TARGET_TEMP_C,
                        CarMindPreferences.MAX_WARM_UP_TARGET_TEMP_C
                    ),
                endOfTripPopupEnabled = prefs[Keys.END_OF_TRIP_POPUP_ENABLED] ?: true,
                conditionalAlertRules = ConditionalAlertJsonSerializer.fromJson(
                    prefs[Keys.CONDITIONAL_ALERT_RULES_JSON]
                ) ?: ConditionalAlertDefaults.builtInRules(),
                selectedThemeId = prefs[Keys.SELECTED_THEME_ID]
                    ?.takeIf { it.isNotBlank() }
                    ?: CarThemeCatalog.DEFAULT_THEME_ID,
                customThemeConfig = ThemeConfigJsonSerializer.customFromJson(
                    prefs[Keys.CUSTOM_THEME_CONFIG_JSON]
                ) ?: CustomThemeConfig(),
                savedCustomThemes = ThemeConfigJsonSerializer.savedListFromJson(
                    prefs[Keys.SAVED_CUSTOM_THEMES_JSON]
                ),
                autoDayNightEnabled = prefs[Keys.AUTO_DAY_NIGHT_ENABLED] ?: false,
                autoDayThemeId = prefs[Keys.AUTO_DAY_THEME_ID]
                    ?.takeIf { it.isNotBlank() }
                    ?: CarThemeCatalog.DEFAULT_DAY_THEME_ID,
                autoNightThemeId = prefs[Keys.AUTO_NIGHT_THEME_ID]
                    ?.takeIf { it.isNotBlank() }
                    ?: CarThemeCatalog.DEFAULT_NIGHT_THEME_ID,
                sunlightBoostActive = prefs[Keys.SUNLIGHT_BOOST_ACTIVE] ?: false,
                carDisplayScale = CarDisplayScale.entries.firstOrNull {
                    it.name == prefs[Keys.CAR_DISPLAY_SCALE]
                } ?: CarDisplayScale.NORMAL,
                navigationLayoutMode = NavigationLayoutMode.entries.firstOrNull {
                    it.name == prefs[Keys.NAVIGATION_LAYOUT_MODE]
                } ?: NavigationLayoutMode.AUTO,
                homeCardsStyle = HomeCardsStyle.entries.firstOrNull {
                    it.name == prefs[Keys.HOME_CARDS_STYLE]
                } ?: HomeCardsStyle.THEME_MATCHED,
                surfaceTexture = SurfaceTexture.entries.firstOrNull {
                    it.name == prefs[Keys.SURFACE_TEXTURE]
                } ?: SurfaceTexture.CLEAN_MATTE,
                customAccentOverrideHex = CarThemePresets.normalizeHexOrNull(
                    prefs[Keys.THEME_ACCENT_OVERRIDE_HEX]
                ),
                customNeedleOverrideHex = CarThemePresets.normalizeHexOrNull(
                    prefs[Keys.THEME_NEEDLE_OVERRIDE_HEX]
                ),
                customWarningOverrideHex = CarThemePresets.normalizeHexOrNull(
                    prefs[Keys.THEME_WARNING_OVERRIDE_HEX]
                ),
                customDangerOverrideHex = CarThemePresets.normalizeHexOrNull(
                    prefs[Keys.THEME_DANGER_OVERRIDE_HEX]
                ),
                updateManifestUrl = prefs[Keys.UPDATE_MANIFEST_URL]
                    ?: CarMindPreferences.DEFAULT_UPDATE_MANIFEST_URL,
                autoLaunchOnEngineStart = prefs[Keys.AUTO_LAUNCH_ON_ENGINE_START] ?: false,
                knownSupportedSensorsByVehicle = parseKnownSupportedMap(
                    prefs[Keys.KNOWN_SUPPORTED_PIDS_BY_VEHICLE_JSON]
                ),
                customDashboardPresets = DashboardConfigJsonSerializer.customPresetsFromJson(
                    prefs[Keys.CUSTOM_DASHBOARD_PRESETS_JSON]
                ),
                appFontStyle = TitleFontStyle.entries.firstOrNull {
                    it.name == prefs[Keys.APP_FONT_STYLE]
                } ?: TitleFontStyle.CAIRO
            )
        }
        .flowOn(dispatcherProvider.io)

    override val dashboardConfig: Flow<DashboardConfig> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            DashboardConfigJsonSerializer.fromJson(prefs[Keys.DASHBOARD_CONFIG_JSON])
                ?: DashboardDefaults.createDefaultDashboardConfig()
        }
        .flowOn(dispatcherProvider.io)

    override val performanceRecords: Flow<List<PerformanceRunRecord>> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            PerformanceHistoryJsonSerializer.fromJson(prefs[Keys.PERFORMANCE_RECORDS_JSON])
        }
        .flowOn(dispatcherProvider.io)

    override suspend fun setEngineMode(mode: ObdEngineMode) {
        editOnIo { prefs -> prefs[Keys.ENGINE_MODE] = mode.name }
    }

    override suspend fun setBluetoothConnectionMode(mode: BluetoothConnectionMode) {
        editOnIo { prefs -> prefs[Keys.BLUETOOTH_CONNECTION_MODE] = mode.name }
    }

    override suspend fun setLastConnectedDevice(address: String, name: String) {
        editOnIo { prefs ->
            prefs[Keys.LAST_DEVICE_ADDRESS] = address
            prefs[Keys.LAST_DEVICE_NAME] = name
        }
    }

    override suspend fun clearLastConnectedDevice() {
        editOnIo { prefs ->
            prefs.remove(Keys.LAST_DEVICE_ADDRESS)
            prefs.remove(Keys.LAST_DEVICE_NAME)
        }
    }

    override suspend fun setVehicleName(name: String) {
        val sanitized = name.trim()
        editOnIo { prefs ->
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.VEHICLE_NAME)
            } else {
                prefs[Keys.VEHICLE_NAME] = sanitized
            }
        }
    }

    override suspend fun setPollingIntervalMs(intervalMs: Long) {
        val clamped = intervalMs.coerceIn(
            CarMindPreferences.MIN_POLLING_INTERVAL_MS,
            CarMindPreferences.MAX_POLLING_INTERVAL_MS
        )
        editOnIo { prefs -> prefs[Keys.POLLING_INTERVAL_MS] = clamped }
    }

    override suspend fun setAutoReconnect(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.AUTO_RECONNECT] = enabled }
    }

    override suspend fun setGeminiApiKey(apiKey: String) {
        val sanitized = apiKey.trim()
        editOnIo { prefs ->
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
            } else {
                prefs[Keys.GEMINI_API_KEY] = sanitized
            }
        }
    }

    override suspend fun setEngineDisplacementLiters(liters: Float) {
        val clamped = clampFinite(
            value = liters,
            defaultValue = CarMindPreferences.DEFAULT_ENGINE_DISPLACEMENT_LITERS,
            min = CarMindPreferences.MIN_ENGINE_DISPLACEMENT_LITERS,
            max = CarMindPreferences.MAX_ENGINE_DISPLACEMENT_LITERS
        )
        editOnIo { prefs -> prefs[Keys.ENGINE_DISPLACEMENT_LITERS] = clamped }
    }

    override suspend fun setFuelPricePerLiter(pricePerLiter: Float) {
        val clamped = clampFinite(
            value = pricePerLiter,
            defaultValue = CarMindPreferences.DEFAULT_FUEL_PRICE_PER_LITER,
            min = CarMindPreferences.MIN_FUEL_PRICE_PER_LITER,
            max = CarMindPreferences.MAX_FUEL_PRICE_PER_LITER
        )
        editOnIo { prefs -> prefs[Keys.FUEL_PRICE_PER_LITER] = clamped }
    }

    override suspend fun setMafCalculationMode(mode: MafCalculationMode) {
        editOnIo { prefs -> prefs[Keys.MAF_CALCULATION_MODE] = mode.name }
    }

    override suspend fun setMafVolumetricEfficiencyPercent(percent: Int) {
        val clamped = percent.coerceIn(
            CarMindPreferences.MIN_VOLUMETRIC_EFFICIENCY_PERCENT,
            CarMindPreferences.MAX_VOLUMETRIC_EFFICIENCY_PERCENT
        )
        editOnIo { prefs -> prefs[Keys.MAF_VOLUMETRIC_EFFICIENCY_PERCENT] = clamped }
    }

    override suspend fun setMafCalibrationFactor(factor: Float) {
        val clamped = clampFinite(
            value = factor,
            defaultValue = CarMindPreferences.DEFAULT_MAF_CALIBRATION_FACTOR,
            min = CarMindPreferences.MIN_MAF_CALIBRATION_FACTOR,
            max = CarMindPreferences.MAX_MAF_CALIBRATION_FACTOR
        )
        editOnIo { prefs -> prefs[Keys.MAF_CALIBRATION_FACTOR] = clamped }
    }

    override suspend fun togglePinnedSensor(sensorId: String) {
        editOnIo { prefs ->
            val current = prefs[Keys.PINNED_SENSOR_IDS].orEmpty().toMutableSet()
            if (!current.add(sensorId)) {
                current.remove(sensorId)
            }
            prefs[Keys.PINNED_SENSOR_IDS] = current
        }
    }

    override suspend fun setPinnedSensors(sensorIds: Set<String>) {
        editOnIo { prefs -> prefs[Keys.PINNED_SENSOR_IDS] = sensorIds }
    }

    override suspend fun saveDashboardConfig(config: DashboardConfig) {
        val json = DashboardConfigJsonSerializer.toJson(config)
        editOnIo { prefs -> prefs[Keys.DASHBOARD_CONFIG_JSON] = json }
    }

    override suspend fun savePerformanceRecords(records: List<PerformanceRunRecord>) {
        val json = PerformanceHistoryJsonSerializer.toJson(records)
        editOnIo { prefs -> prefs[Keys.PERFORMANCE_RECORDS_JSON] = json }
    }

    override suspend fun setAutoStartOnBoot(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    override suspend fun setTripResumeGraceMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            CarMindPreferences.MIN_TRIP_RESUME_GRACE_MINUTES,
            CarMindPreferences.MAX_TRIP_RESUME_GRACE_MINUTES
        )
        editOnIo { prefs -> prefs[Keys.TRIP_RESUME_GRACE_MINUTES] = clamped }
    }

    override suspend fun setVoiceAlertsEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.VOICE_ALERTS_ENABLED] = enabled }
    }

    override suspend fun setCoolantAlertThresholdC(tempC: Int) {
        val clamped = tempC.coerceIn(
            CarMindPreferences.MIN_COOLANT_ALERT_THRESHOLD_C,
            CarMindPreferences.MAX_COOLANT_ALERT_THRESHOLD_C
        )
        editOnIo { prefs -> prefs[Keys.COOLANT_ALERT_THRESHOLD_C] = clamped }
    }

    override suspend fun setBatteryLowAlertThresholdV(voltage: Float) {
        val clamped = clampFinite(
            value = voltage,
            defaultValue = CarMindPreferences.DEFAULT_BATTERY_LOW_ALERT_THRESHOLD_V,
            min = CarMindPreferences.MIN_BATTERY_LOW_ALERT_THRESHOLD_V,
            max = CarMindPreferences.MAX_BATTERY_LOW_ALERT_THRESHOLD_V
        )
        editOnIo { prefs -> prefs[Keys.BATTERY_LOW_ALERT_THRESHOLD_V] = clamped }
    }

    override suspend fun setOverspeedThresholdKmh(speedKmh: Int) {
        val clamped = speedKmh.coerceIn(
            CarMindPreferences.MIN_OVERSPEED_THRESHOLD_KMH,
            CarMindPreferences.MAX_OVERSPEED_THRESHOLD_KMH
        )
        editOnIo { prefs -> prefs[Keys.OVERSPEED_THRESHOLD_KMH] = clamped }
    }

    override suspend fun setDfcoDetectionEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.DFCO_DETECTION_ENABLED] = enabled }
    }

    override suspend fun setSpeedDistanceSource(source: SpeedDistanceSource) {
        editOnIo { prefs -> prefs[Keys.SPEED_DISTANCE_SOURCE] = source.name }
    }

    override suspend fun saveHomeCards(cards: List<HomeCardPreference>) {
        val reconciled = HomeCardIds.reconcile(cards)
        val array = JSONArray()
        reconciled.forEach { card ->
            array.put(
                JSONObject().apply {
                    put("id", card.id)
                    put("v", card.visible)
                }
            )
        }
        editOnIo { prefs -> prefs[Keys.HOME_CARDS_JSON] = array.toString() }
    }

    override suspend fun setHomeGridColumns(columns: Int) {
        val normalized = if (columns in 2..4) columns else 0
        editOnIo { prefs -> prefs[Keys.HOME_GRID_COLUMNS] = normalized }
    }

    override suspend fun setHomeCardCompact(compact: Boolean) {
        editOnIo { prefs -> prefs[Keys.HOME_CARD_COMPACT] = compact }
    }

    override suspend fun setShowHomeSummaryCard(show: Boolean) {
        editOnIo { prefs -> prefs[Keys.SHOW_HOME_SUMMARY_CARD] = show }
    }

    override suspend fun setHomeSummaryMetrics(metricIds: List<String>) {
        val reconciled = HomeSummaryMetricIds.reconcile(metricIds)
        editOnIo { prefs -> prefs[Keys.HOME_SUMMARY_METRICS] = reconciled.joinToString(",") }
    }

    override suspend fun setGeminiFastModel(modelId: String) {
        val clean = modelId.trim().removePrefix("models/")
        editOnIo { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.GEMINI_FAST_MODEL)
            } else {
                prefs[Keys.GEMINI_FAST_MODEL] = clean
            }
        }
    }

    override suspend fun setGeminiDeepModel(modelId: String) {
        val clean = modelId.trim().removePrefix("models/")
        editOnIo { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.GEMINI_DEEP_MODEL)
            } else {
                prefs[Keys.GEMINI_DEEP_MODEL] = clean
            }
        }
    }

    override suspend fun setAiAutoSyncEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.AI_AUTO_SYNC_ENABLED] = enabled }
    }

    override suspend fun setGpsRouteRecordingEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.GPS_ROUTE_RECORDING_ENABLED] = enabled }
    }

    override suspend fun setThemeAccentColorHex(hex: String) {
        val normalized = CarThemePresets.normalizeHexOrDefault(hex, CarMindPreferences.DEFAULT_THEME_ACCENT_HEX)
        editOnIo { prefs -> prefs[Keys.THEME_ACCENT_COLOR_HEX] = normalized }
    }

    override suspend fun setAutoLaunchTarget(target: AutoLaunchTarget) {
        editOnIo { prefs -> prefs[Keys.AUTO_LAUNCH_TARGET] = target.name }
    }

    override suspend fun setShiftLightWarningRpm(rpm: Int) {
        val clamped = rpm.coerceIn(
            CarMindPreferences.MIN_SHIFT_WARNING_RPM,
            CarMindPreferences.MAX_SHIFT_WARNING_RPM
        )
        editOnIo { prefs ->
            prefs[Keys.SHIFT_LIGHT_WARNING_RPM] = clamped
            val currentRedline = prefs[Keys.SHIFT_LIGHT_REDLINE_RPM] ?: CarMindPreferences.DEFAULT_SHIFT_REDLINE_RPM
            if (currentRedline < clamped + 200) {
                prefs[Keys.SHIFT_LIGHT_REDLINE_RPM] = (clamped + 200).coerceAtMost(CarMindPreferences.MAX_SHIFT_REDLINE_RPM)
            }
        }
    }

    override suspend fun setShiftLightRedlineRpm(rpm: Int) {
        val clamped = rpm.coerceIn(
            CarMindPreferences.MIN_SHIFT_REDLINE_RPM,
            CarMindPreferences.MAX_SHIFT_REDLINE_RPM
        )
        editOnIo { prefs ->
            prefs[Keys.SHIFT_LIGHT_REDLINE_RPM] = clamped
            val currentWarn = prefs[Keys.SHIFT_LIGHT_WARNING_RPM] ?: CarMindPreferences.DEFAULT_SHIFT_WARNING_RPM
            if (currentWarn > clamped - 200) {
                prefs[Keys.SHIFT_LIGHT_WARNING_RPM] = (clamped - 200).coerceAtLeast(CarMindPreferences.MIN_SHIFT_WARNING_RPM)
            }
        }
    }

    override suspend fun setShiftLightActivationMode(mode: ShiftLightActivationMode) {
        editOnIo { prefs -> prefs[Keys.SHIFT_LIGHT_ACTIVATION_MODE] = mode.name }
    }

    override suspend fun setShiftLightDisplayStyle(style: ShiftLightDisplayStyle) {
        editOnIo { prefs -> prefs[Keys.SHIFT_LIGHT_DISPLAY_STYLE] = style.name }
    }

    override suspend fun setShiftLightFlashColor(color: ShiftLightFlashColor) {
        editOnIo { prefs -> prefs[Keys.SHIFT_LIGHT_FLASH_COLOR] = color.name }
    }

    override suspend fun setShiftLightAudioEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.SHIFT_LIGHT_AUDIO_ENABLED] = enabled }
    }

    override suspend fun setFloatingHudEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_ENABLED] = enabled }
    }

    override suspend fun setFloatingHudSensorIds(sensorIds: List<String>) {
        val cleaned = sensorIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
            .ifEmpty { CarMindPreferences.DEFAULT_FLOATING_HUD_SENSOR_IDS }
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_SENSOR_IDS] = cleaned.joinToString(",") }
    }

    override suspend fun setFloatingHudSize(size: FloatingHudSize) {
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_SIZE] = size.name }
    }

    override suspend fun setFloatingHudOpacityPercent(percent: Int) {
        val clamped = percent.coerceIn(
            CarMindPreferences.MIN_FLOATING_HUD_OPACITY_PERCENT,
            CarMindPreferences.MAX_FLOATING_HUD_OPACITY_PERCENT
        )
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_OPACITY_PERCENT] = clamped }
    }

    override suspend fun setFloatingHudLayout(layout: FloatingHudLayout) {
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_LAYOUT] = layout.name }
    }

    override suspend fun setFloatingHudPositionLocked(locked: Boolean) {
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_POSITION_LOCKED] = locked }
    }

    override suspend fun setFloatingHudPosition(x: Int, y: Int) {
        editOnIo { prefs ->
            prefs[Keys.FLOATING_HUD_POS_X] = x
            prefs[Keys.FLOATING_HUD_POS_Y] = y
        }
    }

    override suspend fun setWarmUpBannerEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.WARM_UP_BANNER_ENABLED] = enabled }
    }

    override suspend fun setWarmUpTargetTempC(tempC: Int) {
        val clamped = tempC.coerceIn(
            CarMindPreferences.MIN_WARM_UP_TARGET_TEMP_C,
            CarMindPreferences.MAX_WARM_UP_TARGET_TEMP_C
        )
        editOnIo { prefs -> prefs[Keys.WARM_UP_TARGET_TEMP_C] = clamped }
    }

    override suspend fun setEndOfTripPopupEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.END_OF_TRIP_POPUP_ENABLED] = enabled }
    }

    override suspend fun setFloatingHudAutoOnDangerOnly(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.FLOATING_HUD_AUTO_ON_DANGER_ONLY] = enabled }
    }

    override suspend fun setLiteGraphicsMode(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.LITE_GRAPHICS_MODE] = enabled }
    }

    override suspend fun saveConditionalAlertRules(rules: List<ConditionalAlertRule>) {
        val json = ConditionalAlertJsonSerializer.toJson(rules)
        editOnIo { prefs -> prefs[Keys.CONDITIONAL_ALERT_RULES_JSON] = json }
    }

    override suspend fun setSelectedThemeId(themeId: String) {
        val cleaned = themeId.trim().ifEmpty { CarThemeCatalog.DEFAULT_THEME_ID }
        editOnIo { prefs -> prefs[Keys.SELECTED_THEME_ID] = cleaned }
    }

    override suspend fun setCustomThemeConfig(config: CustomThemeConfig) {
        val json = ThemeConfigJsonSerializer.customToJson(config)
        editOnIo { prefs -> prefs[Keys.CUSTOM_THEME_CONFIG_JSON] = json }
    }

    override suspend fun saveSavedCustomThemes(themes: List<SavedUserTheme>) {
        val json = ThemeConfigJsonSerializer.savedListToJson(themes)
        editOnIo { prefs -> prefs[Keys.SAVED_CUSTOM_THEMES_JSON] = json }
    }

    override suspend fun setAutoDayNightEnabled(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.AUTO_DAY_NIGHT_ENABLED] = enabled }
    }

    override suspend fun setAutoDayThemeId(themeId: String) {
        val cleaned = themeId.trim().ifEmpty { CarThemeCatalog.DEFAULT_DAY_THEME_ID }
        editOnIo { prefs -> prefs[Keys.AUTO_DAY_THEME_ID] = cleaned }
    }

    override suspend fun setAutoNightThemeId(themeId: String) {
        val cleaned = themeId.trim().ifEmpty { CarThemeCatalog.DEFAULT_NIGHT_THEME_ID }
        editOnIo { prefs -> prefs[Keys.AUTO_NIGHT_THEME_ID] = cleaned }
    }

    override suspend fun setSunlightBoostActive(active: Boolean) {
        editOnIo { prefs -> prefs[Keys.SUNLIGHT_BOOST_ACTIVE] = active }
    }

    override suspend fun setCarDisplayScale(scale: CarDisplayScale) {
        editOnIo { prefs -> prefs[Keys.CAR_DISPLAY_SCALE] = scale.name }
    }

    override suspend fun setNavigationLayoutMode(mode: NavigationLayoutMode) {
        editOnIo { prefs -> prefs[Keys.NAVIGATION_LAYOUT_MODE] = mode.name }
    }

    override suspend fun setHomeCardsStyle(style: HomeCardsStyle) {
        editOnIo { prefs -> prefs[Keys.HOME_CARDS_STYLE] = style.name }
    }

    override suspend fun setSurfaceTexture(texture: SurfaceTexture) {
        editOnIo { prefs -> prefs[Keys.SURFACE_TEXTURE] = texture.name }
    }

    override suspend fun setThemeColorOverrides(
        accentHex: String?,
        needleHex: String?,
        warningHex: String?,
        dangerHex: String?
    ) {
        val normAccent = CarThemePresets.normalizeHexOrNull(accentHex)
        val normNeedle = CarThemePresets.normalizeHexOrNull(needleHex)
        val normWarning = CarThemePresets.normalizeHexOrNull(warningHex)
        val normDanger = CarThemePresets.normalizeHexOrNull(dangerHex)
        editOnIo { prefs ->
            if (normAccent != null) prefs[Keys.THEME_ACCENT_OVERRIDE_HEX] = normAccent
            else prefs.remove(Keys.THEME_ACCENT_OVERRIDE_HEX)

            if (normNeedle != null) prefs[Keys.THEME_NEEDLE_OVERRIDE_HEX] = normNeedle
            else prefs.remove(Keys.THEME_NEEDLE_OVERRIDE_HEX)

            if (normWarning != null) prefs[Keys.THEME_WARNING_OVERRIDE_HEX] = normWarning
            else prefs.remove(Keys.THEME_WARNING_OVERRIDE_HEX)

            if (normDanger != null) prefs[Keys.THEME_DANGER_OVERRIDE_HEX] = normDanger
            else prefs.remove(Keys.THEME_DANGER_OVERRIDE_HEX)
        }
    }

    override suspend fun setUpdateManifestUrl(url: String) {
        editOnIo { prefs -> prefs[Keys.UPDATE_MANIFEST_URL] = url.trim() }
    }

    override suspend fun setAutoLaunchOnEngineStart(enabled: Boolean) {
        editOnIo { prefs -> prefs[Keys.AUTO_LAUNCH_ON_ENGINE_START] = enabled }
    }

    override suspend fun setKnownSupportedSensors(vehicleId: Long, sensorIds: Set<String>) {
        val cleaned = sensorIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        editOnIo { prefs ->
            val current = parseKnownSupportedMap(prefs[Keys.KNOWN_SUPPORTED_PIDS_BY_VEHICLE_JSON])
                .toMutableMap()
            val merged = (current[vehicleId].orEmpty() + cleaned)
            if (merged.isEmpty()) {
                current.remove(vehicleId)
            } else {
                current[vehicleId] = merged
            }
            prefs[Keys.KNOWN_SUPPORTED_PIDS_BY_VEHICLE_JSON] = encodeKnownSupportedMap(current)
        }
    }

    override suspend fun saveCustomDashboardPresets(presets: List<CustomDashboardPreset>) {
        val json = DashboardConfigJsonSerializer.customPresetsToJson(presets)
        editOnIo { prefs -> prefs[Keys.CUSTOM_DASHBOARD_PRESETS_JSON] = json }
    }

    override suspend fun setAppFontStyle(style: TitleFontStyle) {
        editOnIo { prefs -> prefs[Keys.APP_FONT_STYLE] = style.name }
    }

    private fun parseKnownSupportedMap(raw: String?): Map<Long, Set<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val vehicleId = key.toLongOrNull() ?: continue
                    val arr = obj.optJSONArray(key) ?: continue
                    val set = buildSet {
                        for (i in 0 until arr.length()) {
                            val item = arr.optString(i, "").trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                    if (set.isNotEmpty()) put(vehicleId, set)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeKnownSupportedMap(map: Map<Long, Set<String>>): String {
        val root = JSONObject()
        map.forEach { (vehicleId, sensors) ->
            if (sensors.isNotEmpty()) {
                val arr = JSONArray()
                sensors.sorted().forEach { arr.put(it) }
                root.put(vehicleId.toString(), arr)
            }
        }
        return root.toString()
    }

    private fun parseFloatingHudSensors(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return CarMindPreferences.DEFAULT_FLOATING_HUD_SENSOR_IDS
        val list = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
        return list.ifEmpty { CarMindPreferences.DEFAULT_FLOATING_HUD_SENSOR_IDS }
    }

    private fun parseHomeSummaryMetrics(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return HomeSummaryMetricIds.DEFAULT_IDS
        val tokens = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return HomeSummaryMetricIds.reconcile(tokens)
    }

    private fun parseHomeCardsJson(raw: String?): List<HomeCardPreference> {
        if (raw.isNullOrBlank()) return HomeCardIds.defaultCards()
        val parsed = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                    val visible = obj.optBoolean("v", true)
                    add(HomeCardPreference(id = id, visible = visible))
                }
            }
        }.getOrDefault(emptyList())
        return HomeCardIds.reconcile(parsed)
    }

    private suspend inline fun editOnIo(
        crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit
    ) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { prefs ->
                block(prefs)
            }
        }
    }

    private fun clampFinite(
        value: Float?,
        defaultValue: Float,
        min: Float,
        max: Float
    ): Float {
        if (value == null || !value.isFinite()) return defaultValue
        return value.coerceIn(min, max)
    }
}
