package com.hussain.carmind.ui.state

import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.WidgetAlertConfig
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.ui.common.CarBidi
import kotlin.math.roundToInt

data class SensorMetadata(
    val id: String,
    val titleArabic: String,
    val shortTitleAr: String = titleArabic,
    val dashboardTitleArabic: String = shortTitleAr,
    val codeLabel: String,
    val pidTag: String,
    val defaultUnit: String,
    val category: SensorCategory,
    val defaultMin: Float,
    val defaultMax: Float,
    val defaultDecimals: Int,
    val defaultZones: List<GaugeZone>,
    val defaultUpperAlert: Float? = null,
    val defaultLowerAlert: Float? = null,
    val supportsSignedDisplay: Boolean = false,
    val defaultScaleStep: Float? = null
)

/**
 * Unified 38-sensor OBD-II & derived telemetry catalog for Live Monitor and Dashboard Widgets.
 */
object SensorCatalog {

    const val ID_RPM = "rpm"
    const val ID_SPEED = "speed"
    const val ID_COOLANT = "coolant_temp"
    const val ID_STFT = "stft"
    const val ID_LTFT = "ltft"
    const val ID_TOTAL_TRIM = "total_trim"
    const val ID_STFT_BANK2 = "stft_bank2"
    const val ID_LTFT_BANK2 = "ltft_bank2"
    const val ID_MAF = "maf"
    const val ID_ESTIMATED_MAF = "estimated_maf"
    const val ID_BATTERY = "battery_voltage"
    const val ID_CONTROL_MODULE_VOLTAGE = "control_module_voltage"
    const val ID_FUEL_ECONOMY = "fuel_economy"
    const val ID_TRIP_AVG_FUEL_ECONOMY = "trip_avg_fuel_economy"
    const val ID_FUEL_CONSUMPTION = "fuel_consumption"
    const val ID_FUEL_FLOW = "fuel_flow"
    const val ID_FUEL_COST_HOUR = "fuel_cost_hour"
    const val ID_TPS = "tps"
    const val ID_ENGINE_LOAD = "engine_load"
    const val ID_ABSOLUTE_LOAD = "absolute_load"
    const val ID_INTAKE_AIR_TEMP = "intake_air_temp"
    const val ID_TIMING_ADVANCE = "timing_advance"
    const val ID_MAP_PRESSURE = "map_pressure"
    const val ID_BARO_PRESSURE = "baro_pressure"
    const val ID_FUEL_PRESSURE = "fuel_pressure"
    const val ID_FUEL_RAIL_PRESSURE = "fuel_rail_pressure"
    const val ID_FUEL_RAIL_GAUGE_PRESSURE = "fuel_rail_gauge_pressure"
    const val ID_O2_B1S1 = "o2_b1s1"
    const val ID_O2_B1S2 = "o2_b1s2"
    const val ID_CATALYST_TEMP = "catalyst_temp"
    const val ID_AMBIENT_AIR_TEMP = "ambient_air_temp"
    const val ID_FUEL_LEVEL = "fuel_level"
    const val ID_LAMBDA_AFR = "lambda_afr"
    const val ID_ACCELERATOR_PEDAL = "accelerator_pedal"
    const val ID_ENGINE_RUNTIME = "engine_runtime"
    const val ID_MIL_DISTANCE = "mil_distance"
    const val ID_DIST_SINCE_CLEAR = "dist_since_clear"
    const val ID_ESTIMATED_TORQUE = "estimated_torque"
    const val ID_ESTIMATED_POWER = "estimated_power"

    private data class SensorEntry(
        val meta: SensorMetadata,
        val rawExtractor: (VehicleTelemetry, DerivedTelemetryMetrics) -> Float,
        val formattedExtractor: ((VehicleTelemetry, DerivedTelemetryMetrics, CarMindPreferences) -> String)? = null,
        val progressExtractor: ((VehicleTelemetry, DerivedTelemetryMetrics, CarMindPreferences) -> Float)? = null,
        val severityExtractor: (VehicleTelemetry, DerivedTelemetryMetrics, Boolean) -> TelemetrySeverity = { _, _, connected ->
            if (connected) TelemetrySeverity.NORMAL else TelemetrySeverity.INACTIVE
        },
        val statusExtractor: (VehicleTelemetry, DerivedTelemetryMetrics, Boolean, TelemetrySeverity) -> String = { _, _, connected, _ ->
            if (connected) "قراءة حية" else "بانتظار الاتصال"
        }
    )

    private val trimZones = listOf(
        GaugeZone(-25f, -10f, "#FF3B5C"),
        GaugeZone(-10f, -5f, "#FFB300"),
        GaugeZone(-5f, 5f, "#00E676"),
        GaugeZone(5f, 10f, "#FFB300"),
        GaugeZone(10f, 25f, "#FF3B5C")
    )

    private val percentZones = listOf(
        GaugeZone(0f, 82f, "#00E5FF"),
        GaugeZone(82f, 94f, "#FFB300"),
        GaugeZone(94f, 100f, "#FF3B5C")
    )

    private val sensorEntries: List<SensorEntry> by lazy {
        listOf(
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_RPM,
                    titleArabic = "دورات المحرك",
                    shortTitleAr = "دورات المحرك",
                    codeLabel = "Engine RPM",
                    pidTag = "PID 010C",
                    defaultUnit = "RPM",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 7500f,
                    defaultDecimals = 0,
                    defaultScaleStep = 1000f,
                    defaultZones = listOf(
                        GaugeZone(0f, 5000f, "#00E676"),
                        GaugeZone(5000f, 6200f, "#FFB300"),
                        GaugeZone(6200f, 7500f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 6200f
                ),
                rawExtractor = { t, _ -> t.rpm.toFloat() },
                severityExtractor = { _, d, _ -> d.rpmSeverity },
                statusExtractor = { t, _, connected, sev ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        sev == TelemetrySeverity.DANGER -> "منطقة الخطر"
                        sev == TelemetrySeverity.WARNING -> "دوران مرتفع"
                        t.rpm < 950 -> "تباطؤ هادئ"
                        else -> "طبيعي"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_SPEED,
                    titleArabic = "سرعة المركبة",
                    shortTitleAr = "السرعة",
                    codeLabel = "Vehicle Speed",
                    pidTag = "PID 010D",
                    defaultUnit = "km/h",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 220f,
                    defaultDecimals = 0,
                    defaultScaleStep = 20f,
                    defaultZones = listOf(
                        GaugeZone(0f, 120f, "#00E5FF"),
                        GaugeZone(120f, 160f, "#FFB300"),
                        GaugeZone(160f, 220f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 160f
                ),
                rawExtractor = { t, _ -> t.speed.toFloat() },
                severityExtractor = { _, d, _ -> d.speedSeverity },
                statusExtractor = { t, _, connected, sev ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.speed == 0 -> "متوقف"
                        sev == TelemetrySeverity.DANGER -> "سرعة عالية جداً"
                        sev == TelemetrySeverity.WARNING -> "سرعة مرتفعة"
                        else -> "سير مستقر"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_COOLANT,
                    titleArabic = "حرارة سائل التبريد",
                    shortTitleAr = "حرارة التبريد",
                    codeLabel = "Coolant Temp",
                    pidTag = "PID 0105",
                    defaultUnit = "°C",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = 20f,
                    defaultMax = 130f,
                    defaultDecimals = 0,
                    defaultScaleStep = 20f,
                    defaultZones = listOf(
                        GaugeZone(20f, 60f, "#00E5FF"),
                        GaugeZone(60f, 104f, "#00E676"),
                        GaugeZone(104f, 112f, "#FFB300"),
                        GaugeZone(112f, 130f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 108f
                ),
                rawExtractor = { t, _ -> t.coolantTemp.toFloat() },
                severityExtractor = { _, d, _ -> d.coolantSeverity },
                statusExtractor = { t, _, connected, sev ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        sev == TelemetrySeverity.DANGER -> "ارتفاع حرج!"
                        sev == TelemetrySeverity.WARNING -> "حرارة مرتفعة"
                        t.coolantTemp < 60 -> "مرحلة التسخين"
                        else -> "حرارة مثالية"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_BATTERY,
                    titleArabic = "جهد البطارية والشحن",
                    shortTitleAr = "جهد البطارية",
                    codeLabel = "Battery Voltage",
                    pidTag = "ATRV / 0142",
                    defaultUnit = "V",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = 10f,
                    defaultMax = 16f,
                    defaultDecimals = 1,
                    defaultScaleStep = 1f,
                    defaultZones = listOf(
                        GaugeZone(10f, 11.8f, "#FF3B5C"),
                        GaugeZone(11.8f, 12.4f, "#FFB300"),
                        GaugeZone(12.4f, 14.7f, "#00E676"),
                        GaugeZone(14.7f, 16f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 15.0f,
                    defaultLowerAlert = 11.8f
                ),
                rawExtractor = { t, _ -> t.batteryVoltage },
                severityExtractor = { _, d, _ -> d.batterySeverity },
                statusExtractor = { t, _, connected, sev ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        sev == TelemetrySeverity.DANGER && t.batteryVoltage < 11.8f -> "جهد منخفض خطير"
                        sev == TelemetrySeverity.DANGER -> "شحن زائد خطر"
                        sev == TelemetrySeverity.WARNING -> "تحذير الجهد"
                        else -> "شحن سليم"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_CONTROL_MODULE_VOLTAGE,
                    titleArabic = "جهد وحدة التحكم (ECU)",
                    shortTitleAr = "جهد الكمبيوتر",
                    codeLabel = "Control Module Voltage",
                    pidTag = "PID 0142",
                    defaultUnit = "V",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = 10f,
                    defaultMax = 16f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(10f, 11.8f, "#FF3B5C"),
                        GaugeZone(11.8f, 12.4f, "#FFB300"),
                        GaugeZone(12.4f, 14.7f, "#00E676"),
                        GaugeZone(14.7f, 16f, "#FF3B5C")
                    ),
                    defaultLowerAlert = 11.8f
                ),
                rawExtractor = { t, _ -> t.controlModuleVoltage },
                severityExtractor = { t, _, connected ->
                    if (!connected) TelemetrySeverity.INACTIVE else TelemetryAnalytics.evaluateBattery(t.controlModuleVoltage)
                },
                statusExtractor = { t, _, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.controlModuleVoltage <= 0f -> "غير متاح"
                        t.controlModuleVoltage < 11.8f -> "جهد منخفض"
                        else -> "تغذية مستقرة"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_TPS,
                    titleArabic = "فتحة الثروتل (البوابة)",
                    shortTitleAr = "فتحة الثروتل",
                    codeLabel = "Throttle Position",
                    pidTag = "PID 0111",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 100f,
                    defaultDecimals = 1,
                    defaultScaleStep = 20f,
                    defaultZones = percentZones
                ),
                rawExtractor = { t, _ -> t.throttlePosition },
                statusExtractor = { t, _, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.throttlePosition > 75f -> "فتح واسع"
                        t.throttlePosition < 16f -> "وضع التباطؤ"
                        else -> "استجابة طبيعية"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ACCELERATOR_PEDAL,
                    titleArabic = "موضع دعسة البنزين",
                    shortTitleAr = "دعسة البنزين",
                    codeLabel = "Accelerator Pedal",
                    pidTag = "PID 0149",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 100f,
                    defaultDecimals = 1,
                    defaultZones = percentZones
                ),
                rawExtractor = { t, _ -> t.acceleratorPedalPercent }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ENGINE_LOAD,
                    titleArabic = "حمل المحرك المحسوب",
                    shortTitleAr = "حمل المحرك",
                    codeLabel = "Engine Load",
                    pidTag = "PID 0104",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 100f,
                    defaultDecimals = 1,
                    defaultScaleStep = 20f,
                    defaultZones = percentZones
                ),
                rawExtractor = { t, _ -> t.engineLoad },
                severityExtractor = { t, _, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        t.engineLoad >= 93f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                },
                statusExtractor = { t, _, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.engineLoad >= 88f -> "حمل مرتفع"
                        t.engineLoad <= 25f -> "حمل خفيف"
                        else -> "حمل متوسط"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ABSOLUTE_LOAD,
                    titleArabic = "الحمل المطلق للمحرك",
                    shortTitleAr = "الحمل المطلق",
                    codeLabel = "Absolute Load",
                    pidTag = "PID 0143",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 150f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(0f, 85f, "#00E5FF"),
                        GaugeZone(85f, 115f, "#FFB300"),
                        GaugeZone(115f, 150f, "#FF3B5C")
                    )
                ),
                rawExtractor = { t, _ -> t.absoluteLoadPercent }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_TIMING_ADVANCE,
                    titleArabic = "توقيت الإشعال",
                    shortTitleAr = "توقيت الشرارة",
                    codeLabel = "Timing Advance",
                    pidTag = "PID 010E",
                    defaultUnit = "°",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -20f,
                    defaultMax = 55f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(-20f, 0f, "#FFB300"),
                        GaugeZone(0f, 38f, "#00E676"),
                        GaugeZone(38f, 55f, "#00E5FF")
                    ),
                    supportsSignedDisplay = true
                ),
                rawExtractor = { t, _ -> t.timingAdvance }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_INTAKE_AIR_TEMP,
                    titleArabic = "حرارة هواء السحب (IAT)",
                    shortTitleAr = "حرارة السحب",
                    codeLabel = "Intake Air Temp",
                    pidTag = "PID 010F",
                    defaultUnit = "°C",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = -10f,
                    defaultMax = 90f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(-10f, 45f, "#00E676"),
                        GaugeZone(45f, 65f, "#FFB300"),
                        GaugeZone(65f, 90f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 65f
                ),
                rawExtractor = { t, _ -> t.intakeAirTemp.toFloat() },
                severityExtractor = { t, _, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        t.intakeAirTemp >= 65 -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_AMBIENT_AIR_TEMP,
                    titleArabic = "حرارة الهواء الخارجي",
                    shortTitleAr = "حرارة الجو",
                    codeLabel = "Ambient Air Temp",
                    pidTag = "PID 0146",
                    defaultUnit = "°C",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = -10f,
                    defaultMax = 60f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(-10f, 38f, "#00E5FF"),
                        GaugeZone(38f, 48f, "#FFB300"),
                        GaugeZone(48f, 60f, "#FF3B5C")
                    )
                ),
                rawExtractor = { t, _ -> t.ambientAirTemp.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_CATALYST_TEMP,
                    titleArabic = "حرارة دبة التلوث",
                    shortTitleAr = "حرارة الكاتاليز",
                    codeLabel = "Catalyst Temp B1S1",
                    pidTag = "PID 013C",
                    defaultUnit = "°C",
                    category = SensorCategory.THERMAL_ELECTRICAL,
                    defaultMin = 100f,
                    defaultMax = 1000f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(100f, 350f, "#00E5FF"),
                        GaugeZone(350f, 820f, "#00E676"),
                        GaugeZone(820f, 920f, "#FFB300"),
                        GaugeZone(920f, 1000f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 900f
                ),
                rawExtractor = { t, _ -> t.catalystTemp },
                severityExtractor = { t, _, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        t.catalystTemp >= 920f -> TelemetrySeverity.DANGER
                        t.catalystTemp >= 820f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_MAP_PRESSURE,
                    titleArabic = "ضغط مجمع السحب (MAP)",
                    shortTitleAr = "ضغط السحب",
                    codeLabel = "Intake MAP",
                    pidTag = "PID 010B",
                    defaultUnit = "kPa",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 10f,
                    defaultMax = 250f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(10f, 105f, "#00E5FF"),
                        GaugeZone(105f, 180f, "#00E676"),
                        GaugeZone(180f, 250f, "#FFB300")
                    )
                ),
                rawExtractor = { t, _ -> t.mapPressureKpa.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_BARO_PRESSURE,
                    titleArabic = "الضغط الجوي",
                    shortTitleAr = "الضغط الجوي",
                    codeLabel = "Barometric Pressure",
                    pidTag = "PID 0133",
                    defaultUnit = "kPa",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 70f,
                    defaultMax = 110f,
                    defaultDecimals = 0,
                    defaultZones = listOf(GaugeZone(70f, 110f, "#00E5FF"))
                ),
                rawExtractor = { t, _ -> t.barometricPressureKpa.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_PRESSURE,
                    titleArabic = "ضغط الوقود",
                    shortTitleAr = "ضغط الوقود",
                    codeLabel = "Fuel Pressure",
                    pidTag = "PID 010A",
                    defaultUnit = "kPa",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 765f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(0f, 250f, "#FFB300"),
                        GaugeZone(250f, 520f, "#00E676"),
                        GaugeZone(520f, 765f, "#FF3B5C")
                    )
                ),
                rawExtractor = { t, _ -> t.fuelPressureKpa.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_RAIL_PRESSURE,
                    titleArabic = "ضغط مسطرة الوقود",
                    shortTitleAr = "ضغط المسطرة",
                    codeLabel = "Fuel Rail Pressure",
                    pidTag = "PID 0122",
                    defaultUnit = "kPa",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 1200f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(0f, 800f, "#00E676"),
                        GaugeZone(800f, 1200f, "#FFB300")
                    )
                ),
                rawExtractor = { t, _ -> t.fuelRailPressureKpa }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_RAIL_GAUGE_PRESSURE,
                    titleArabic = "ضغط مسطرة الحقن المباشر",
                    shortTitleAr = "ضغط الحقن",
                    codeLabel = "Fuel Rail Gauge",
                    pidTag = "PID 0123",
                    defaultUnit = "kPa",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 25000f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(0f, 18000f, "#00E676"),
                        GaugeZone(18000f, 25000f, "#FFB300")
                    )
                ),
                rawExtractor = { t, _ -> t.fuelRailGaugePressureKpa.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_STFT,
                    titleArabic = "تصحيح الوقود قصير المدى",
                    shortTitleAr = "STFT قصير",
                    codeLabel = "STFT Bank 1",
                    pidTag = "PID 0106",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -25f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultScaleStep = 10f,
                    defaultZones = trimZones,
                    defaultUpperAlert = 12f,
                    defaultLowerAlert = -12f,
                    supportsSignedDisplay = true
                ),
                rawExtractor = { t, _ -> t.stft },
                severityExtractor = { _, d, _ -> d.stftSeverity },
                statusExtractor = { t, _, connected, sev -> fuelTrimStatusArabic(t.stft, connected, sev) }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_LTFT,
                    titleArabic = "تصحيح الوقود طويل المدى",
                    shortTitleAr = "LTFT طويل",
                    codeLabel = "LTFT Bank 1",
                    pidTag = "PID 0107",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -25f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultScaleStep = 10f,
                    defaultZones = trimZones,
                    defaultUpperAlert = 12f,
                    defaultLowerAlert = -12f,
                    supportsSignedDisplay = true
                ),
                rawExtractor = { t, _ -> t.ltft },
                severityExtractor = { _, d, _ -> d.ltftSeverity },
                statusExtractor = { t, _, connected, sev -> fuelTrimStatusArabic(t.ltft, connected, sev) }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_TOTAL_TRIM,
                    titleArabic = "مجموع تصحيح الوقود",
                    shortTitleAr = "إجمالي التصحيح",
                    codeLabel = "Total Fuel Trim",
                    pidTag = "STFT + LTFT",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -25f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultZones = trimZones,
                    defaultUpperAlert = 12f,
                    defaultLowerAlert = -12f,
                    supportsSignedDisplay = true
                ),
                rawExtractor = { _, d -> d.totalFuelTrimPercent },
                severityExtractor = { _, d, connected ->
                    if (!connected) TelemetrySeverity.INACTIVE
                    else TelemetryAnalytics.evaluateFuelTrim(d.totalFuelTrimPercent)
                },
                statusExtractor = { _, d, connected, sev ->
                    fuelTrimStatusArabic(d.totalFuelTrimPercent, connected, sev)
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_STFT_BANK2,
                    titleArabic = "تصحيح الوقود قصير Bank 2",
                    shortTitleAr = "STFT B2",
                    codeLabel = "STFT Bank 2",
                    pidTag = "PID 0108",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -25f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultZones = trimZones,
                    supportsSignedDisplay = true
                ),
                rawExtractor = { t, _ -> t.stftBank2 },
                severityExtractor = { t, _, connected ->
                    if (!connected) TelemetrySeverity.INACTIVE else TelemetryAnalytics.evaluateFuelTrim(t.stftBank2)
                },
                statusExtractor = { t, _, connected, sev -> fuelTrimStatusArabic(t.stftBank2, connected, sev) }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_LTFT_BANK2,
                    titleArabic = "تصحيح الوقود طويل Bank 2",
                    shortTitleAr = "LTFT B2",
                    codeLabel = "LTFT Bank 2",
                    pidTag = "PID 0109",
                    defaultUnit = "%",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = -25f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultZones = trimZones,
                    supportsSignedDisplay = true
                ),
                rawExtractor = { t, _ -> t.ltftBank2 },
                severityExtractor = { t, _, connected ->
                    if (!connected) TelemetrySeverity.INACTIVE else TelemetryAnalytics.evaluateFuelTrim(t.ltftBank2)
                },
                statusExtractor = { t, _, connected, sev -> fuelTrimStatusArabic(t.ltftBank2, connected, sev) }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_O2_B1S1,
                    titleArabic = "حساس الأكسجين B1S1",
                    shortTitleAr = "أكسجين B1S1",
                    codeLabel = "O2 Sensor B1S1",
                    pidTag = "PID 0114",
                    defaultUnit = "V",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 1.25f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 0.25f, "#00E5FF"),
                        GaugeZone(0.25f, 0.75f, "#00E676"),
                        GaugeZone(0.75f, 1.25f, "#FFB300")
                    )
                ),
                rawExtractor = { t, _ -> t.o2Bank1Sensor1Voltage }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_O2_B1S2,
                    titleArabic = "حساس الأكسجين B1S2",
                    shortTitleAr = "أكسجين B1S2",
                    codeLabel = "O2 Sensor B1S2",
                    pidTag = "PID 0115",
                    defaultUnit = "V",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 1.25f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 0.25f, "#00E5FF"),
                        GaugeZone(0.25f, 0.85f, "#00E676"),
                        GaugeZone(0.85f, 1.25f, "#FFB300")
                    )
                ),
                rawExtractor = { t, _ -> t.o2Bank1Sensor2Voltage }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_LAMBDA_AFR,
                    titleArabic = "نسبة الهواء للوقود (AFR)",
                    shortTitleAr = "نسبة AFR",
                    codeLabel = "Commanded AFR",
                    pidTag = "PID 0144",
                    defaultUnit = "AFR",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 10f,
                    defaultMax = 20f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(10f, 13.5f, "#FFB300"),
                        GaugeZone(13.5f, 15.2f, "#00E676"),
                        GaugeZone(15.2f, 20f, "#00E5FF")
                    )
                ),
                rawExtractor = { t, _ -> t.commandedAfr }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_MAF,
                    titleArabic = "تدفق كتلة الهواء الفعلي",
                    shortTitleAr = "تدفق الهواء",
                    codeLabel = "Effective MAF",
                    pidTag = "PID 0110",
                    defaultUnit = "g/s",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 150f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 100f, "#00E5FF"),
                        GaugeZone(100f, 130f, "#FFB300"),
                        GaugeZone(130f, 150f, "#FF3B5C")
                    )
                ),
                rawExtractor = { _, d -> d.effectiveMafGramsPerSec },
                progressExtractor = { _, d, p ->
                    val scaleMax = (p.engineDisplacementLiters * 50f).coerceAtLeast(60f)
                    (d.effectiveMafGramsPerSec / scaleMax).coerceIn(0f, 1f)
                },
                severityExtractor = { _, d, _ -> d.mafSeverity },
                statusExtractor = { _, d, connected, sev ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        d.isUsingEstimatedMaf -> "تقدير ${CarBidi.isolateLtr("Speed-Density")}"
                        sev == TelemetrySeverity.WARNING -> "تدفق هواء مرتفع"
                        else -> "قراءة مباشرة"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ESTIMATED_MAF,
                    titleArabic = "تقدير MAF النظري",
                    shortTitleAr = "MAF النظري",
                    codeLabel = "Calculated MAF",
                    pidTag = "CALC VE",
                    defaultUnit = "g/s",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 150f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 100f, "#00E5FF"),
                        GaugeZone(100f, 130f, "#FFB300"),
                        GaugeZone(130f, 150f, "#FF3B5C")
                    )
                ),
                rawExtractor = { _, d -> d.estimatedMafFromDisplacement },
                progressExtractor = { _, d, p ->
                    val scaleMax = (p.engineDisplacementLiters * 50f).coerceAtLeast(60f)
                    (d.estimatedMafFromDisplacement / scaleMax).coerceIn(0f, 1f)
                },
                statusExtractor = { _, _, connected, _ ->
                    if (connected) "مرجع سعة المحرك" else "بانتظار الاتصال"
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_LEVEL,
                    titleArabic = "مستوى خزان الوقود",
                    shortTitleAr = "مستوى الوقود",
                    codeLabel = "Fuel Tank Level",
                    pidTag = "PID 012F",
                    defaultUnit = "%",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 100f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(0f, 15f, "#FF3B5C"),
                        GaugeZone(15f, 30f, "#FFB300"),
                        GaugeZone(30f, 100f, "#00E676")
                    ),
                    defaultLowerAlert = 15f
                ),
                rawExtractor = { t, _ -> t.fuelLevelPercent },
                severityExtractor = { t, _, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        t.fuelLevelPercent > 0f && t.fuelLevelPercent <= 12f -> TelemetrySeverity.DANGER
                        t.fuelLevelPercent > 0f && t.fuelLevelPercent <= 25f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_ECONOMY,
                    titleArabic = "كفاءة استهلاك الوقود",
                    shortTitleAr = "كفاءة الوقود",
                    codeLabel = "Fuel Economy",
                    pidTag = "CALC km/L",
                    defaultUnit = "km/L",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultScaleStep = 5f,
                    defaultZones = listOf(
                        GaugeZone(0f, 0.05f, "#00E5FF"),
                        GaugeZone(0.05f, 4.5f, "#FFB300"),
                        GaugeZone(4.5f, 10.5f, "#00E5FF"),
                        GaugeZone(10.5f, 25f, "#00E676")
                    )
                ),
                rawExtractor = { _, d -> d.fuelEconomyKmPerL },
                formattedExtractor = { _, d, _ ->
                    if (d.fuelEconomyKmPerL > 0f) CarBidi.formatDecimal(d.fuelEconomyKmPerL, 1)
                    else CarBidi.isolateLtr("--")
                },
                severityExtractor = { _, d, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        d.fuelEconomyKmPerL <= 0f -> TelemetrySeverity.NORMAL
                        d.fuelEconomyKmPerL >= 10.5f -> TelemetrySeverity.OPTIMAL
                        d.fuelEconomyKmPerL < 4.5f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                },
                statusExtractor = { t, d, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.speed < 2 -> "المركبة متوقفة"
                        d.fuelEconomyKmPerL >= 10.5f -> "اقتصادية ممتازة"
                        d.fuelEconomyKmPerL < 4.5f -> "استهلاك مرتفع"
                        else -> "استهلاك معتدل"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_TRIP_AVG_FUEL_ECONOMY,
                    titleArabic = "متوسط كفاءة الرحلة",
                    shortTitleAr = "متوسط الكفاءة",
                    codeLabel = "Trip Avg km/L",
                    pidTag = "TRIP AVG",
                    defaultUnit = "km/L",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 25f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(0f, 0.05f, "#00E5FF"),
                        GaugeZone(0.05f, 4.5f, "#FFB300"),
                        GaugeZone(4.5f, 10.5f, "#00E5FF"),
                        GaugeZone(10.5f, 25f, "#00E676")
                    )
                ),
                rawExtractor = { _, d -> d.tripAvgFuelEconomyKmPerL },
                formattedExtractor = { _, d, _ ->
                    if (d.tripAvgFuelEconomyKmPerL > 0f) CarBidi.formatDecimal(d.tripAvgFuelEconomyKmPerL, 1)
                    else CarBidi.isolateLtr("--")
                },
                severityExtractor = { _, d, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        d.tripAvgFuelEconomyKmPerL <= 0f -> TelemetrySeverity.NORMAL
                        d.tripAvgFuelEconomyKmPerL >= 10.5f -> TelemetrySeverity.OPTIMAL
                        d.tripAvgFuelEconomyKmPerL < 4.5f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                },
                statusExtractor = { _, d, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        d.tripAvgFuelEconomyKmPerL <= 0f -> "بانتظار المسافة"
                        d.tripAvgFuelEconomyKmPerL >= 10.5f -> "متوسط ممتاز"
                        d.tripAvgFuelEconomyKmPerL < 4.5f -> "متوسط مرتفع"
                        else -> "متوسط الرحلة"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_CONSUMPTION,
                    titleArabic = "الاستهلاك لكل 100 كم",
                    shortTitleAr = "الاستهلاك",
                    codeLabel = "Consumption",
                    pidTag = "L/100km",
                    defaultUnit = "L/100km",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 30f,
                    defaultDecimals = 1,
                    defaultZones = listOf(
                        GaugeZone(0f, 0.05f, "#00E5FF"),
                        GaugeZone(0.05f, 11.5f, "#00E676"),
                        GaugeZone(11.5f, 18f, "#00E5FF"),
                        GaugeZone(18f, 30f, "#FFB300")
                    ),
                    defaultUpperAlert = 22f
                ),
                rawExtractor = { _, d -> d.fuelConsumptionLPer100Km },
                formattedExtractor = { _, d, _ ->
                    if (d.fuelConsumptionLPer100Km > 0f) CarBidi.formatDecimal(d.fuelConsumptionLPer100Km, 1)
                    else CarBidi.isolateLtr("--")
                },
                progressExtractor = { _, d, _ -> (d.fuelConsumptionLPer100Km / 20f).coerceIn(0f, 1f) },
                severityExtractor = { _, d, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        d.fuelConsumptionLPer100Km <= 0f -> TelemetrySeverity.NORMAL
                        d.fuelConsumptionLPer100Km <= 8.5f -> TelemetrySeverity.OPTIMAL
                        d.fuelConsumptionLPer100Km >= 14f -> TelemetrySeverity.WARNING
                        else -> TelemetrySeverity.NORMAL
                    }
                },
                statusExtractor = { t, d, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.speed < 2 -> "المركبة متوقفة"
                        d.fuelConsumptionLPer100Km <= 8.5f -> "ممتاز"
                        d.fuelConsumptionLPer100Km >= 14f -> "صرف مرتفع"
                        else -> "طبيعي"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_FLOW,
                    titleArabic = "استهلاك الوقود بالساعة",
                    shortTitleAr = "معدل الوقود",
                    codeLabel = "Fuel Flow Rate",
                    pidTag = "CALC L/h",
                    defaultUnit = "L/h",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 25f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 12f, "#00E5FF"),
                        GaugeZone(12f, 18f, "#FFB300"),
                        GaugeZone(18f, 25f, "#FF3B5C")
                    )
                ),
                rawExtractor = { _, d -> d.fuelFlowLitersPerHour },
                progressExtractor = { _, d, _ -> (d.fuelFlowLitersPerHour / 18f).coerceIn(0f, 1f) },
                statusExtractor = { _, d, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        d.fuelFlowLitersPerHour < 1.2f -> "صرف التباطؤ"
                        else -> "حساب لحظي"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_FUEL_COST_HOUR,
                    titleArabic = "تكلفة الوقود / ساعة",
                    shortTitleAr = "تكلفة الساعة",
                    codeLabel = "Fuel Cost / Hour",
                    pidTag = "PRICE",
                    defaultUnit = "ر.س/س",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 50f,
                    defaultDecimals = 2,
                    defaultZones = listOf(
                        GaugeZone(0f, 25f, "#00E676"),
                        GaugeZone(25f, 38f, "#FFB300"),
                        GaugeZone(38f, 50f, "#FF3B5C")
                    )
                ),
                rawExtractor = { _, d -> d.fuelCostPerHour },
                progressExtractor = { _, d, p ->
                    val maxCost = (15f * p.fuelPricePerLiter).coerceAtLeast(10f)
                    (d.fuelCostPerHour / maxCost).coerceIn(0f, 1f)
                },
                statusExtractor = { _, _, connected, _ ->
                    if (connected) "حسب تسعيرة الوقود" else "بانتظار الاتصال"
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ESTIMATED_TORQUE,
                    titleArabic = "العزم التقديري",
                    shortTitleAr = "العزم",
                    codeLabel = "Estimated Torque",
                    pidTag = "CALC N·m",
                    defaultUnit = "N·m",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 450f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(0f, 250f, "#00E5FF"),
                        GaugeZone(250f, 360f, "#00E676"),
                        GaugeZone(360f, 450f, "#FFB300")
                    )
                ),
                rawExtractor = { _, d -> d.estimatedTorqueNm },
                statusExtractor = { _, _, connected, _ ->
                    if (connected) "تقدير ديناميكي" else "بانتظار الاتصال"
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ESTIMATED_POWER,
                    titleArabic = "القدرة التقديرية",
                    shortTitleAr = "القدرة HP",
                    codeLabel = "Estimated Power",
                    pidTag = "CALC HP",
                    defaultUnit = "HP",
                    category = SensorCategory.ENGINE_FUEL,
                    defaultMin = 0f,
                    defaultMax = 350f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(0f, 180f, "#00E5FF"),
                        GaugeZone(180f, 280f, "#00E676"),
                        GaugeZone(280f, 350f, "#FFB300")
                    )
                ),
                rawExtractor = { _, d -> d.estimatedPowerHp },
                statusExtractor = { _, _, connected, _ ->
                    if (connected) "تقدير ديناميكي" else "بانتظار الاتصال"
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_ENGINE_RUNTIME,
                    titleArabic = "وقت تشغيل المحرك",
                    shortTitleAr = "زمن التشغيل",
                    codeLabel = "Engine Run Time",
                    pidTag = "PID 011F",
                    defaultUnit = "s",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 7200f,
                    defaultDecimals = 0,
                    defaultZones = listOf(GaugeZone(0f, 7200f, "#00E5FF"))
                ),
                rawExtractor = { t, _ -> t.engineRunTimeSeconds.toFloat() }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_MIL_DISTANCE,
                    titleArabic = "المسافة مع لمبة الأعطال",
                    shortTitleAr = "مسافة العطل",
                    codeLabel = "Distance w/ MIL",
                    pidTag = "PID 0121",
                    defaultUnit = "km",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 1000f,
                    defaultDecimals = 0,
                    defaultZones = listOf(
                        GaugeZone(0f, 1f, "#00E676"),
                        GaugeZone(1f, 1000f, "#FF3B5C")
                    ),
                    defaultUpperAlert = 1f
                ),
                rawExtractor = { t, _ -> t.distanceWithMilKm.toFloat() },
                severityExtractor = { t, _, connected ->
                    when {
                        !connected -> TelemetrySeverity.INACTIVE
                        t.distanceWithMilKm > 0 -> TelemetrySeverity.DANGER
                        else -> TelemetrySeverity.OPTIMAL
                    }
                },
                statusExtractor = { t, _, connected, _ ->
                    when {
                        !connected -> "بانتظار الاتصال"
                        t.distanceWithMilKm > 0 -> "لمبة الأعطال مضاءة!"
                        else -> "لا توجد أعطال مسجلة"
                    }
                }
            ),
            SensorEntry(
                meta = SensorMetadata(
                    id = ID_DIST_SINCE_CLEAR,
                    titleArabic = "المسافة منذ مسح الأعطال",
                    shortTitleAr = "بعد المسح",
                    codeLabel = "Dist Since Clear",
                    pidTag = "PID 0131",
                    defaultUnit = "km",
                    category = SensorCategory.PRESSURE_DIAGNOSTICS,
                    defaultMin = 0f,
                    defaultMax = 10000f,
                    defaultDecimals = 0,
                    defaultZones = listOf(GaugeZone(0f, 10000f, "#00E5FF"))
                ),
                rawExtractor = { t, _ -> t.distanceSinceClearKm.toFloat() }
            )
        )
    }

    @Volatile
    private var customEntries: List<SensorEntry> = emptyList()

    fun updateCustomPids(pids: List<CustomPidDefinition>) {
        customEntries = pids
            .filter { it.enabled && it.normalizedCommandHex.isNotBlank() }
            .map { pid ->
                val minV = minOf(pid.minVal, pid.maxVal)
                val maxV = maxOf(pid.minVal, pid.maxVal).let { if (it <= minV) minV + 100f else it }
                val range = (maxV - minV).coerceAtLeast(1f)
                val warnStart = minV + range * 0.72f
                val dangerStart = minV + range * 0.88f
                SensorEntry(
                    meta = SensorMetadata(
                        id = pid.sensorId,
                        titleArabic = pid.name,
                        codeLabel = pid.normalizedHeader?.let { "${pid.normalizedCommandHex} • $it" }
                            ?: pid.normalizedCommandHex,
                        pidTag = if (pid.normalizedCommandHex.length >= 6) {
                            "Mode 22 • ${pid.normalizedCommandHex}"
                        } else {
                            "PID ${pid.normalizedCommandHex}"
                        },
                        defaultUnit = pid.unit,
                        defaultMin = minV,
                        defaultMax = maxV,
                        defaultDecimals = 1,
                        supportsSignedDisplay = minV < 0f,
                        defaultZones = listOf(
                            GaugeZone(minV, warnStart, "#10B981"),
                            GaugeZone(warnStart, dangerStart, "#F59E0B"),
                            GaugeZone(dangerStart, maxV, "#FF3B5C")
                        ),
                        category = SensorCategory.CUSTOM_PIDS
                    ),
                    rawExtractor = { telemetry, _ ->
                        telemetry.customPidValues[pid.sensorId] ?: 0f
                    },
                    progressExtractor = { telemetry, _, _ ->
                        val v = telemetry.customPidValues[pid.sensorId] ?: minV
                        ((v - minV) / range).coerceIn(0f, 1f)
                    },
                    severityExtractor = { telemetry, _, isConnected ->
                        val v = telemetry.customPidValues[pid.sensorId]
                        when {
                            !isConnected || v == null -> TelemetrySeverity.INACTIVE
                            v >= dangerStart -> TelemetrySeverity.DANGER
                            v >= warnStart -> TelemetrySeverity.WARNING
                            else -> TelemetrySeverity.NORMAL
                        }
                    },
                    statusExtractor = { telemetry, _, isConnected, _ ->
                        when {
                            !isConnected -> "غير متصل"
                            telemetry.customPidValues.containsKey(pid.sensorId) -> "حساس مخصص نشط"
                            else -> "بانتظار الاستجابة"
                        }
                    }
                )
            }
    }

    private fun combinedEntries(): List<SensorEntry> {
        val extras = customEntries
        return if (extras.isEmpty()) sensorEntries else sensorEntries + extras
    }

    val allSensorMetadata: List<SensorMetadata>
        get() = combinedEntries().map { it.meta }

    private val entriesById: Map<String, SensorEntry> by lazy { sensorEntries.associateBy { it.meta.id } }

    fun findMetadata(sensorId: String): SensorMetadata? =
        entriesById[sensorId]?.meta ?: customEntries.firstOrNull { it.meta.id == sensorId }?.meta

    fun extractRawValues(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics
    ): Map<String, Float> {
        val entries = combinedEntries()
        return buildMap(entries.size) {
            for (entry in entries) {
                put(entry.meta.id, entry.rawExtractor(telemetry, derived))
            }
        }
    }

    fun extractNormalizedValues(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences
    ): Map<String, Float> {
        val entries = combinedEntries()
        return buildMap(entries.size) {
            for (entry in entries) {
                put(entry.meta.id, computeProgress(entry, telemetry, derived, preferences))
            }
        }
    }

    fun buildMonitorList(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences,
        isConnected: Boolean,
        historyBySensor: Map<String, List<Float>>,
        query: String,
        selectedCategory: SensorCategory,
        unsupportedSensorIds: Set<String> = emptySet(),
        sortSupportedFirst: Boolean = false
    ): List<SensorMonitorItem> {
        val trimmedQuery = query.trim().lowercase()
        val pinnedIds = preferences.pinnedSensorIds

        return combinedEntries().asSequence()
            .map { entry ->
                val meta = entry.meta
                val isSupported = !isConnected || meta.id !in unsupportedSensorIds
                val severity = if (!isSupported) {
                    TelemetrySeverity.INACTIVE
                } else {
                    entry.severityExtractor(telemetry, derived, isConnected)
                }
                val formattedValue = if (!isSupported) {
                    "غير مدعوم"
                } else {
                    entry.formattedExtractor?.invoke(telemetry, derived, preferences)
                        ?: formatCalibratedValue(
                            value = entry.rawExtractor(telemetry, derived),
                            decimalPlaces = meta.defaultDecimals,
                            signed = meta.supportsSignedDisplay
                        )
                }
                SensorMonitorItem(
                    id = meta.id,
                    titleArabic = meta.titleArabic,
                    codeLabel = meta.codeLabel,
                    pidTag = meta.pidTag,
                    formattedValue = formattedValue,
                    unit = if (isSupported) meta.defaultUnit else "",
                    normalizedProgress = if (isSupported) {
                        computeProgress(entry, telemetry, derived, preferences)
                    } else {
                        0f
                    },
                    history = if (isSupported) historyBySensor[meta.id].orEmpty() else emptyList(),
                    severity = severity,
                    statusArabic = if (!isSupported) {
                        "غير مدعوم من السيارة"
                    } else {
                        entry.statusExtractor(telemetry, derived, isConnected, severity)
                    },
                    category = meta.category,
                    isPinned = meta.id in pinnedIds,
                    isSupported = isSupported
                )
            }
            .filter { item ->
                val matchesCategory = when (selectedCategory) {
                    SensorCategory.ALL -> true
                    SensorCategory.PINNED -> item.isPinned
                    else -> item.category == selectedCategory
                }
                val matchesQuery = trimmedQuery.isEmpty() ||
                    item.titleArabic.lowercase().contains(trimmedQuery) ||
                    item.codeLabel.lowercase().contains(trimmedQuery) ||
                    item.pidTag.lowercase().contains(trimmedQuery) ||
                    item.unit.lowercase().contains(trimmedQuery)
                matchesCategory && matchesQuery
            }
            .let { seq ->
                if (sortSupportedFirst) {
                    seq.sortedWith(
                        compareByDescending<SensorMonitorItem> { it.isPinned }
                            .thenByDescending { it.isSupported }
                    )
                } else {
                    seq.sortedByDescending { it.isPinned }
                }
            }
            .toList()
    }

    private fun computeProgress(
        entry: SensorEntry,
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences
    ): Float {
        entry.progressExtractor?.let { return it(telemetry, derived, preferences) }
        val meta = entry.meta
        val raw = entry.rawExtractor(telemetry, derived)
        val range = (meta.defaultMax - meta.defaultMin).let { if (it <= 0.0001f) 1f else it }
        return ((raw - meta.defaultMin) / range).coerceIn(0f, 1f)
    }

    private fun fuelTrimStatusArabic(
        trimPercent: Float,
        connected: Boolean,
        severity: TelemetrySeverity
    ): String = when {
        !connected -> "بانتظار الاتصال"
        severity == TelemetrySeverity.DANGER && trimPercent > 0f -> "خليط فقير حرج"
        severity == TelemetrySeverity.DANGER -> "خليط غني حرج"
        severity == TelemetrySeverity.WARNING && trimPercent > 0f -> "ميل لزيادة الوقود"
        severity == TelemetrySeverity.WARNING -> "ميل لتقليل الوقود"
        else -> "احتراق متوازن"
    }

    fun createDefaultWidgetConfig(
        sensorId: String,
        displayStyle: WidgetDisplayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
        globalAccentColorHex: String = "#00E5FF",
        titleSizeSp: Float = 13f,
        valueSizeSp: Float = 26f,
        unitSizeSp: Float = 12f
    ): WidgetConfig {
        val meta = findMetadata(sensorId) ?: allSensorMetadata.first()
        val isSemi = displayStyle == WidgetDisplayStyle.WIDE_SEMI_ARC
        return WidgetConfig(
            id = "w_${sensorId}_${System.nanoTime()}",
            sensorId = meta.id,
            colSpan = 1,
            style = WidgetStyle(
                displayStyle = displayStyle,
                orientation = if (displayStyle == WidgetDisplayStyle.GRADUATED_BAR) {
                    WidgetOrientation.HORIZONTAL
                } else {
                    WidgetOrientation.VERTICAL
                },
                titleStyle = TextElementStyle(
                    colorHex = "#9BA8B7",
                    fontSizeSp = titleSizeSp,
                    isBold = true,
                    placement = TextPlacement.TOP
                ),
                valueStyle = TextElementStyle(
                    colorHex = "#E6EDF3",
                    fontSizeSp = valueSizeSp,
                    isBold = true,
                    placement = TextPlacement.CENTER
                ),
                unitStyle = TextElementStyle(
                    colorHex = globalAccentColorHex,
                    fontSizeSp = unitSizeSp,
                    isBold = false,
                    placement = TextPlacement.BOTTOM
                ),
                decimalPlaces = meta.defaultDecimals,
                minValue = meta.defaultMin,
                maxValue = meta.defaultMax,
                scaleStep = meta.defaultScaleStep,
                useScaleKAbbreviation = false,
                useScaleX1000 = meta.id == ID_RPM,
                pointerStyle = if (isSemi) GaugePointerStyle.ARC_FILL else GaugePointerStyle.ARC_FILL_AND_NEEDLE,
                gaugeStartAngle = if (isSemi) 180f else 135f,
                gaugeSweepAngle = if (isSemi) 180f else 270f,
                gaugeAccentColorHex = globalAccentColorHex,
                zonesEnabled = meta.defaultZones.isNotEmpty(),
                zones = meta.defaultZones,
                showMax = displayStyle != WidgetDisplayStyle.EMPTY_SPACE
            ),
            alert = WidgetAlertConfig(
                enabled = false,
                upperThreshold = meta.defaultUpperAlert,
                lowerThreshold = meta.defaultLowerAlert,
                visualAlertEnabled = true,
                audioAlertEnabled = false,
                toneType = AlertToneType.BEEP
            )
        )
    }

    fun formatCalibratedValue(
        value: Float,
        decimalPlaces: Int,
        signed: Boolean = false
    ): String {
        val clampedDecimals = decimalPlaces.coerceIn(0, 3)
        return when {
            signed -> CarBidi.formatSignedDecimal(value, clampedDecimals)
            clampedDecimals == 0 -> CarBidi.formatInt(roundToIntSafe(value))
            else -> CarBidi.formatDecimal(value, clampedDecimals)
        }
    }

    private fun roundToIntSafe(v: Float): Int = if (v.isFinite()) v.roundToInt() else 0
}
