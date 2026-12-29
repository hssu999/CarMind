package com.hussain.carmind.data.preferences

import com.hussain.carmind.data.alerts.ConditionalAlertJsonSerializer
import com.hussain.carmind.data.dashboard.DashboardConfigJsonSerializer
import com.hussain.carmind.data.update.InAppUpdateManager
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.ui.theme.CarThemePresets
import org.json.JSONArray
import org.json.JSONObject

/**
 * Result of parsing an imported JSON backup file.
 */
data class CarMindBackupPayload(
    val preferences: CarMindPreferences,
    val dashboardConfig: DashboardConfig?
)

/**
 * Zero-dependency JSON serializer for exporting/importing CarMind app preferences,
 * Home grid layout preferences, and Dashboard pages/widgets via Android SAF.
 */
object CarMindBackupSerializer {

    private const val BACKUP_FORMAT_VERSION = 1
    const val MAX_BACKUP_JSON_CHARS = 2 * 1024 * 1024

    fun exportToJson(
        preferences: CarMindPreferences,
        dashboardConfig: DashboardConfig,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val homeCardsArr = JSONArray().apply {
            HomeCardIds.reconcile(preferences.homeCards).forEach { card ->
                put(
                    JSONObject().apply {
                        put("id", card.id)
                        put("visible", card.visible)
                    }
                )
            }
        }

        val prefsObj = JSONObject().apply {
            put("engineMode", preferences.engineMode.name)
            put("bluetoothConnectionMode", preferences.bluetoothConnectionMode.name)
            put("vehicleName", preferences.vehicleName)
            put("pollingIntervalMs", preferences.pollingIntervalMs)
            put("autoReconnect", preferences.autoReconnect)
            put("engineDisplacementLiters", preferences.engineDisplacementLiters.toDouble())
            put("fuelPricePerLiter", preferences.fuelPricePerLiter.toDouble())
            put("mafCalculationMode", preferences.mafCalculationMode.name)
            put("mafVolumetricEfficiencyPercent", preferences.mafVolumetricEfficiencyPercent)
            put("mafCalibrationFactor", preferences.mafCalibrationFactor.toDouble())
            put("pinnedSensorIds", JSONArray().apply {
                preferences.pinnedSensorIds.forEach { put(it) }
            })
            put("autoStartOnBoot", preferences.autoStartOnBoot)
            put("tripResumeGraceMinutes", preferences.tripResumeGraceMinutes)
            put("voiceAlertsEnabled", preferences.voiceAlertsEnabled)
            put("coolantAlertThresholdC", preferences.coolantAlertThresholdC)
            put("batteryLowAlertThresholdV", preferences.batteryLowAlertThresholdV.toDouble())
            put("overspeedThresholdKmh", preferences.overspeedThresholdKmh)
            put("dfcoDetectionEnabled", preferences.dfcoDetectionEnabled)
            put("speedDistanceSource", preferences.speedDistanceSource.name)
            put("homeCards", homeCardsArr)
            put("homeGridColumns", preferences.homeGridColumns)
            put("homeCardCompact", preferences.homeCardCompact)
            put("showHomeSummaryCard", preferences.showHomeSummaryCard)
            put("homeSummaryMetricIds", JSONArray().apply {
                HomeSummaryMetricIds.reconcile(preferences.homeSummaryMetricIds).forEach { put(it) }
            })
            put("geminiFastModel", preferences.geminiFastModel)
            put("geminiDeepModel", preferences.geminiDeepModel)
            put("aiAutoSyncEnabled", preferences.aiAutoSyncEnabled)
            put("gpsRouteRecordingEnabled", preferences.gpsRouteRecordingEnabled)
            put("themeAccentColorHex", preferences.themeAccentColorHex)
            put("autoLaunchTarget", preferences.autoLaunchTarget.name)
            put("shiftLightWarningRpm", preferences.shiftLightWarningRpm)
            put("shiftLightRedlineRpm", preferences.shiftLightRedlineRpm)
            put("shiftLightActivationMode", preferences.shiftLightActivationMode.name)
            put("shiftLightDisplayStyle", preferences.shiftLightDisplayStyle.name)
            put("shiftLightFlashColor", preferences.shiftLightFlashColor.name)
            put("shiftLightAudioEnabled", preferences.shiftLightAudioEnabled)
            put("floatingHudEnabled", preferences.floatingHudEnabled)
            put("floatingHudAutoOnDangerOnly", preferences.floatingHudAutoOnDangerOnly)
            put("liteGraphicsMode", preferences.liteGraphicsMode)
            put("floatingHudSensorIds", JSONArray().apply {
                preferences.floatingHudSensorIds.forEach { put(it) }
            })
            put("floatingHudSize", preferences.floatingHudSize.name)
            put("floatingHudOpacityPercent", preferences.floatingHudOpacityPercent)
            put("floatingHudLayout", preferences.floatingHudLayout.name)
            put("floatingHudPositionLocked", preferences.floatingHudPositionLocked)
            put("floatingHudPosX", preferences.floatingHudPosX)
            put("floatingHudPosY", preferences.floatingHudPosY)
            put("warmUpBannerEnabled", preferences.warmUpBannerEnabled)
            put("warmUpTargetTempC", preferences.warmUpTargetTempC)
            put("endOfTripPopupEnabled", preferences.endOfTripPopupEnabled)
            put("conditionalAlertRules", ConditionalAlertJsonSerializer.toJsonArray(preferences.conditionalAlertRules))
            put("selectedThemeId", preferences.selectedThemeId)
            put("customThemeConfigJson", ThemeConfigJsonSerializer.customToJson(preferences.customThemeConfig))
            put("savedCustomThemesJson", ThemeConfigJsonSerializer.savedListToJson(preferences.savedCustomThemes))
            put("autoDayNightEnabled", preferences.autoDayNightEnabled)
            put("autoDayThemeId", preferences.autoDayThemeId)
            put("autoNightThemeId", preferences.autoNightThemeId)
            put("sunlightBoostActive", preferences.sunlightBoostActive)
            put("carDisplayScale", preferences.carDisplayScale.name)
            put("navigationLayoutMode", preferences.navigationLayoutMode.name)
            put("homeCardsStyle", preferences.homeCardsStyle.name)
            put("surfaceTexture", preferences.surfaceTexture.name)
            put("customAccentOverrideHex", preferences.customAccentOverrideHex ?: "")
            put("customNeedleOverrideHex", preferences.customNeedleOverrideHex ?: "")
            put("customWarningOverrideHex", preferences.customWarningOverrideHex ?: "")
            put("customDangerOverrideHex", preferences.customDangerOverrideHex ?: "")
            put("updateManifestUrl", preferences.updateManifestUrl)
            put("autoLaunchOnEngineStart", preferences.autoLaunchOnEngineStart)
            put("appFontStyle", preferences.appFontStyle.name)
            put(
                "customDashboardPresetsJson",
                DashboardConfigJsonSerializer.customPresetsToJson(preferences.customDashboardPresets)
            )
        }

        val dashJson = JSONObject(DashboardConfigJsonSerializer.toJson(dashboardConfig))

        val root = JSONObject().apply {
            put("app", "CarMind")
            put("backupVersion", BACKUP_FORMAT_VERSION)
            put("exportedAtMs", exportedAtMs)
            put("preferences", prefsObj)
            put("dashboardConfig", dashJson)
        }
        return root.toString(2)
    }

    fun parseBackupJson(
        rawJson: String,
        currentPreferences: CarMindPreferences
    ): Result<CarMindBackupPayload> = runCatching {
        require(rawJson.length <= MAX_BACKUP_JSON_CHARS) {
            "حجم ملف النسخة الاحتياطية يتجاوز الحد المسموح (2 MB)."
        }
        val root = JSONObject(rawJson)
        val appTag = root.optString("app", "")
        require(appTag == "CarMind" || root.has("preferences") || root.has("dashboardConfig")) {
            "ملف النسخة الاحتياطية غير صالح أو لا يخص CarMind."
        }

        val prefsObj = root.optJSONObject("preferences")
        val restoredPrefs = if (prefsObj != null) {
            val rawMode = prefsObj.optString("engineMode", currentPreferences.engineMode.name)
            val engineMode = ObdEngineMode.entries.firstOrNull { it.name == rawMode }
                ?: currentPreferences.engineMode
            val rawBtConnMode = prefsObj.optString(
                "bluetoothConnectionMode",
                currentPreferences.bluetoothConnectionMode.name
            )
            val btConnMode = BluetoothConnectionMode.entries.firstOrNull { it.name == rawBtConnMode }
                ?: currentPreferences.bluetoothConnectionMode
            val rawMaf = prefsObj.optString("mafCalculationMode", currentPreferences.mafCalculationMode.name)
            val mafMode = MafCalculationMode.entries.firstOrNull { it.name == rawMaf }
                ?: currentPreferences.mafCalculationMode
            val rawSpeedSource = prefsObj.optString("speedDistanceSource", currentPreferences.speedDistanceSource.name)
            val speedSource = SpeedDistanceSource.entries.firstOrNull { it.name == rawSpeedSource }
                ?: currentPreferences.speedDistanceSource

            val pinnedSet = buildSet {
                val arr = prefsObj.optJSONArray("pinnedSensorIds")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotBlank()) add(s)
                    }
                } else {
                    addAll(currentPreferences.pinnedSensorIds)
                }
            }

            val parsedHomeCards = buildList {
                val arr = prefsObj.optJSONArray("homeCards")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                        add(HomeCardPreference(id = id, visible = obj.optBoolean("visible", true)))
                    }
                }
            }

            val colsRaw = prefsObj.optInt("homeGridColumns", currentPreferences.homeGridColumns)
            val safeCols = if (colsRaw in 2..4) colsRaw else 0

            currentPreferences.copy(
                engineMode = engineMode,
                bluetoothConnectionMode = btConnMode,
                vehicleName = prefsObj.optString("vehicleName", currentPreferences.vehicleName)
                    .trim()
                    .ifBlank { CarMindPreferences.DEFAULT_VEHICLE_NAME },
                pollingIntervalMs = prefsObj.optLong("pollingIntervalMs", currentPreferences.pollingIntervalMs)
                    .coerceIn(
                        CarMindPreferences.MIN_POLLING_INTERVAL_MS,
                        CarMindPreferences.MAX_POLLING_INTERVAL_MS
                    ),
                autoReconnect = prefsObj.optBoolean("autoReconnect", currentPreferences.autoReconnect),
                engineDisplacementLiters = prefsObj.optDouble(
                    "engineDisplacementLiters",
                    currentPreferences.engineDisplacementLiters.toDouble()
                ).toFloat().coerceIn(
                    CarMindPreferences.MIN_ENGINE_DISPLACEMENT_LITERS,
                    CarMindPreferences.MAX_ENGINE_DISPLACEMENT_LITERS
                ),
                fuelPricePerLiter = prefsObj.optDouble(
                    "fuelPricePerLiter",
                    currentPreferences.fuelPricePerLiter.toDouble()
                ).toFloat().coerceIn(
                    CarMindPreferences.MIN_FUEL_PRICE_PER_LITER,
                    CarMindPreferences.MAX_FUEL_PRICE_PER_LITER
                ),
                mafCalculationMode = mafMode,
                mafVolumetricEfficiencyPercent = prefsObj.optInt(
                    "mafVolumetricEfficiencyPercent",
                    currentPreferences.mafVolumetricEfficiencyPercent
                ).coerceIn(
                    CarMindPreferences.MIN_VOLUMETRIC_EFFICIENCY_PERCENT,
                    CarMindPreferences.MAX_VOLUMETRIC_EFFICIENCY_PERCENT
                ),
                mafCalibrationFactor = prefsObj.optDouble(
                    "mafCalibrationFactor",
                    currentPreferences.mafCalibrationFactor.toDouble()
                ).toFloat().coerceIn(
                    CarMindPreferences.MIN_MAF_CALIBRATION_FACTOR,
                    CarMindPreferences.MAX_MAF_CALIBRATION_FACTOR
                ),
                pinnedSensorIds = pinnedSet,
                autoStartOnBoot = prefsObj.optBoolean("autoStartOnBoot", currentPreferences.autoStartOnBoot),
                tripResumeGraceMinutes = prefsObj.optInt(
                    "tripResumeGraceMinutes",
                    currentPreferences.tripResumeGraceMinutes
                ).coerceIn(
                    CarMindPreferences.MIN_TRIP_RESUME_GRACE_MINUTES,
                    CarMindPreferences.MAX_TRIP_RESUME_GRACE_MINUTES
                ),
                voiceAlertsEnabled = prefsObj.optBoolean("voiceAlertsEnabled", currentPreferences.voiceAlertsEnabled),
                coolantAlertThresholdC = prefsObj.optInt(
                    "coolantAlertThresholdC",
                    currentPreferences.coolantAlertThresholdC
                ).coerceIn(
                    CarMindPreferences.MIN_COOLANT_ALERT_THRESHOLD_C,
                    CarMindPreferences.MAX_COOLANT_ALERT_THRESHOLD_C
                ),
                batteryLowAlertThresholdV = prefsObj.optDouble(
                    "batteryLowAlertThresholdV",
                    currentPreferences.batteryLowAlertThresholdV.toDouble()
                ).toFloat().coerceIn(
                    CarMindPreferences.MIN_BATTERY_LOW_ALERT_THRESHOLD_V,
                    CarMindPreferences.MAX_BATTERY_LOW_ALERT_THRESHOLD_V
                ),
                overspeedThresholdKmh = prefsObj.optInt(
                    "overspeedThresholdKmh",
                    currentPreferences.overspeedThresholdKmh
                ).coerceIn(
                    CarMindPreferences.MIN_OVERSPEED_THRESHOLD_KMH,
                    CarMindPreferences.MAX_OVERSPEED_THRESHOLD_KMH
                ),
                dfcoDetectionEnabled = prefsObj.optBoolean("dfcoDetectionEnabled", currentPreferences.dfcoDetectionEnabled),
                speedDistanceSource = speedSource,
                homeCards = if (parsedHomeCards.isNotEmpty()) {
                    HomeCardIds.reconcile(parsedHomeCards)
                } else {
                    currentPreferences.homeCards
                },
                homeGridColumns = safeCols,
                homeCardCompact = prefsObj.optBoolean("homeCardCompact", currentPreferences.homeCardCompact),
                showHomeSummaryCard = prefsObj.optBoolean("showHomeSummaryCard", currentPreferences.showHomeSummaryCard),
                homeSummaryMetricIds = prefsObj.optJSONArray("homeSummaryMetricIds")?.let { arr ->
                    val parsed = buildList {
                        for (i in 0 until arr.length()) {
                            val id = arr.optString(i, "").trim()
                            if (id.isNotEmpty()) add(id)
                        }
                    }
                    HomeSummaryMetricIds.reconcile(parsed)
                } ?: currentPreferences.homeSummaryMetricIds,
                geminiFastModel = prefsObj.optString("geminiFastModel", currentPreferences.geminiFastModel)
                    .trim()
                    .ifBlank { CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL },
                geminiDeepModel = prefsObj.optString("geminiDeepModel", currentPreferences.geminiDeepModel)
                    .trim()
                    .ifBlank { CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL },
                aiAutoSyncEnabled = prefsObj.optBoolean("aiAutoSyncEnabled", currentPreferences.aiAutoSyncEnabled),
                gpsRouteRecordingEnabled = prefsObj.optBoolean("gpsRouteRecordingEnabled", currentPreferences.gpsRouteRecordingEnabled),
                themeAccentColorHex = CarThemePresets.normalizeHexOrDefault(
                    prefsObj.optString("themeAccentColorHex", currentPreferences.themeAccentColorHex),
                    currentPreferences.themeAccentColorHex
                ),
                autoLaunchTarget = AutoLaunchTarget.entries.firstOrNull {
                    it.name == prefsObj.optString("autoLaunchTarget", currentPreferences.autoLaunchTarget.name)
                } ?: currentPreferences.autoLaunchTarget,
                shiftLightWarningRpm = prefsObj.optInt(
                    "shiftLightWarningRpm",
                    currentPreferences.shiftLightWarningRpm
                ).coerceIn(CarMindPreferences.MIN_SHIFT_WARNING_RPM, CarMindPreferences.MAX_SHIFT_WARNING_RPM),
                shiftLightRedlineRpm = prefsObj.optInt(
                    "shiftLightRedlineRpm",
                    currentPreferences.shiftLightRedlineRpm
                ).coerceIn(CarMindPreferences.MIN_SHIFT_REDLINE_RPM, CarMindPreferences.MAX_SHIFT_REDLINE_RPM),
                shiftLightActivationMode = ShiftLightActivationMode.entries.firstOrNull {
                    it.name == prefsObj.optString("shiftLightActivationMode", currentPreferences.shiftLightActivationMode.name)
                } ?: currentPreferences.shiftLightActivationMode,
                shiftLightDisplayStyle = ShiftLightDisplayStyle.entries.firstOrNull {
                    it.name == prefsObj.optString("shiftLightDisplayStyle", currentPreferences.shiftLightDisplayStyle.name)
                } ?: currentPreferences.shiftLightDisplayStyle,
                shiftLightFlashColor = ShiftLightFlashColor.entries.firstOrNull {
                    it.name == prefsObj.optString("shiftLightFlashColor", currentPreferences.shiftLightFlashColor.name)
                } ?: currentPreferences.shiftLightFlashColor,
                shiftLightAudioEnabled = prefsObj.optBoolean("shiftLightAudioEnabled", currentPreferences.shiftLightAudioEnabled),
                floatingHudEnabled = prefsObj.optBoolean("floatingHudEnabled", currentPreferences.floatingHudEnabled),
                floatingHudSensorIds = prefsObj.optJSONArray("floatingHudSensorIds")?.let { arr ->
                    buildList {
                        for (i in 0 until arr.length()) {
                            val id = arr.optString(i, "").trim()
                            if (id.isNotEmpty()) add(id)
                        }
                    }.distinct().take(4).ifEmpty { currentPreferences.floatingHudSensorIds }
                } ?: currentPreferences.floatingHudSensorIds,
                floatingHudSize = FloatingHudSize.entries.firstOrNull {
                    it.name == prefsObj.optString("floatingHudSize", currentPreferences.floatingHudSize.name)
                } ?: currentPreferences.floatingHudSize,
                floatingHudOpacityPercent = prefsObj.optInt(
                    "floatingHudOpacityPercent",
                    currentPreferences.floatingHudOpacityPercent
                ).coerceIn(
                    CarMindPreferences.MIN_FLOATING_HUD_OPACITY_PERCENT,
                    CarMindPreferences.MAX_FLOATING_HUD_OPACITY_PERCENT
                ),
                floatingHudLayout = FloatingHudLayout.entries.firstOrNull {
                    it.name == prefsObj.optString("floatingHudLayout", currentPreferences.floatingHudLayout.name)
                } ?: currentPreferences.floatingHudLayout,
                floatingHudPositionLocked = prefsObj.optBoolean(
                    "floatingHudPositionLocked",
                    currentPreferences.floatingHudPositionLocked
                ),
                floatingHudPosX = prefsObj.optInt("floatingHudPosX", currentPreferences.floatingHudPosX),
                floatingHudPosY = prefsObj.optInt("floatingHudPosY", currentPreferences.floatingHudPosY),
                warmUpBannerEnabled = prefsObj.optBoolean("warmUpBannerEnabled", currentPreferences.warmUpBannerEnabled),
                warmUpTargetTempC = prefsObj.optInt(
                    "warmUpTargetTempC",
                    currentPreferences.warmUpTargetTempC
                ).coerceIn(
                    CarMindPreferences.MIN_WARM_UP_TARGET_TEMP_C,
                    CarMindPreferences.MAX_WARM_UP_TARGET_TEMP_C
                ),
                endOfTripPopupEnabled = prefsObj.optBoolean(
                    "endOfTripPopupEnabled",
                    currentPreferences.endOfTripPopupEnabled
                ),
                floatingHudAutoOnDangerOnly = prefsObj.optBoolean(
                    "floatingHudAutoOnDangerOnly",
                    currentPreferences.floatingHudAutoOnDangerOnly
                ),
                liteGraphicsMode = prefsObj.optBoolean(
                    "liteGraphicsMode",
                    currentPreferences.liteGraphicsMode
                ),
                conditionalAlertRules = ConditionalAlertJsonSerializer.fromJsonArray(
                    prefsObj.optJSONArray("conditionalAlertRules")
                ) ?: currentPreferences.conditionalAlertRules,
                selectedThemeId = prefsObj.optString(
                    "selectedThemeId",
                    currentPreferences.selectedThemeId
                ).ifBlank { currentPreferences.selectedThemeId },
                customThemeConfig = ThemeConfigJsonSerializer.customFromJson(
                    prefsObj.optString("customThemeConfigJson", "")
                ) ?: currentPreferences.customThemeConfig,
                savedCustomThemes = if (prefsObj.has("savedCustomThemesJson")) {
                    ThemeConfigJsonSerializer.savedListFromJson(prefsObj.optString("savedCustomThemesJson", ""))
                } else {
                    currentPreferences.savedCustomThemes
                },
                autoDayNightEnabled = prefsObj.optBoolean(
                    "autoDayNightEnabled",
                    currentPreferences.autoDayNightEnabled
                ),
                autoDayThemeId = prefsObj.optString(
                    "autoDayThemeId",
                    currentPreferences.autoDayThemeId
                ).ifBlank { currentPreferences.autoDayThemeId },
                autoNightThemeId = prefsObj.optString(
                    "autoNightThemeId",
                    currentPreferences.autoNightThemeId
                ).ifBlank { currentPreferences.autoNightThemeId },
                sunlightBoostActive = prefsObj.optBoolean(
                    "sunlightBoostActive",
                    currentPreferences.sunlightBoostActive
                ),
                carDisplayScale = CarDisplayScale.entries.firstOrNull {
                    it.name == prefsObj.optString("carDisplayScale", currentPreferences.carDisplayScale.name)
                } ?: currentPreferences.carDisplayScale,
                navigationLayoutMode = NavigationLayoutMode.entries.firstOrNull {
                    it.name == prefsObj.optString("navigationLayoutMode", currentPreferences.navigationLayoutMode.name)
                } ?: currentPreferences.navigationLayoutMode,
                homeCardsStyle = HomeCardsStyle.entries.firstOrNull {
                    it.name == prefsObj.optString("homeCardsStyle", currentPreferences.homeCardsStyle.name)
                } ?: currentPreferences.homeCardsStyle,
                surfaceTexture = SurfaceTexture.entries.firstOrNull {
                    it.name == prefsObj.optString("surfaceTexture", currentPreferences.surfaceTexture.name)
                } ?: currentPreferences.surfaceTexture,
                customAccentOverrideHex = if (prefsObj.has("customAccentOverrideHex")) {
                    CarThemePresets.normalizeHexOrNull(prefsObj.optString("customAccentOverrideHex", ""))
                } else {
                    currentPreferences.customAccentOverrideHex
                },
                customNeedleOverrideHex = if (prefsObj.has("customNeedleOverrideHex")) {
                    CarThemePresets.normalizeHexOrNull(prefsObj.optString("customNeedleOverrideHex", ""))
                } else {
                    currentPreferences.customNeedleOverrideHex
                },
                customWarningOverrideHex = if (prefsObj.has("customWarningOverrideHex")) {
                    CarThemePresets.normalizeHexOrNull(prefsObj.optString("customWarningOverrideHex", ""))
                } else {
                    currentPreferences.customWarningOverrideHex
                },
                customDangerOverrideHex = if (prefsObj.has("customDangerOverrideHex")) {
                    CarThemePresets.normalizeHexOrNull(prefsObj.optString("customDangerOverrideHex", ""))
                } else {
                    currentPreferences.customDangerOverrideHex
                },
                updateManifestUrl = if (prefsObj.has("updateManifestUrl")) {
                    val candidate = prefsObj.optString("updateManifestUrl", "").trim()
                    if (candidate.isEmpty() || InAppUpdateManager.isHttpsUrl(candidate)) {
                        candidate
                    } else {
                        currentPreferences.updateManifestUrl
                    }
                } else {
                    currentPreferences.updateManifestUrl
                },
                autoLaunchOnEngineStart = prefsObj.optBoolean(
                    "autoLaunchOnEngineStart",
                    currentPreferences.autoLaunchOnEngineStart
                ),
                appFontStyle = TitleFontStyle.entries.firstOrNull {
                    it.name == prefsObj.optString("appFontStyle", currentPreferences.appFontStyle.name)
                } ?: currentPreferences.appFontStyle,
                customDashboardPresets = if (prefsObj.has("customDashboardPresetsJson")) {
                    DashboardConfigJsonSerializer.customPresetsFromJson(
                        prefsObj.optString("customDashboardPresetsJson", "")
                    )
                } else {
                    currentPreferences.customDashboardPresets
                }
            )
        } else {
            currentPreferences
        }

        val dashConfig = root.optJSONObject("dashboardConfig")?.let { obj ->
            DashboardConfigJsonSerializer.fromJson(obj.toString())
        }

        CarMindBackupPayload(
            preferences = restoredPrefs,
            dashboardConfig = dashConfig
        )
    }
}
