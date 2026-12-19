package com.hussain.carmind.data.dashboard

import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.WidgetAlertConfig
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.ui.state.SensorCatalog

/**
 * Provides curated automotive-grade default dashboard pages showcasing the 8 v1.1 gauge shapes:
 * 1. القيادة اليومية (Daily Driving — 8 balanced widgets filling 4x2 grid completely)
 * 2. صحة المحرك والوقود (Engine Health & Fuel)
 */
object DashboardDefaults {

    const val PAGE_DAILY_DRIVING_ID = "page_daily_driving"
    const val PAGE_ENGINE_HEALTH_ID = "page_engine_health"

    fun createDefaultDashboardConfig(): DashboardConfig {
        val dailyPage = DashboardPage(
            id = PAGE_DAILY_DRIVING_ID,
            title = "القيادة اليومية",
            rows = 2,
            columns = 4,
            autoColumns = true,
            layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
            widgets = listOf(
                WidgetConfig(
                    id = "w_daily_rpm",
                    sensorId = SensorCatalog.ID_RPM,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
                        decimalPlaces = 0,
                        minValue = 0f,
                        maxValue = 7500f,
                        pointerStyle = GaugePointerStyle.ARC_FILL_AND_NEEDLE,
                        needleThemeMode = NeedleThemeMode.RACING_RED,
                        showScaleNumbers = true,
                        scaleStep = 1000f,
                        useScaleX1000 = true,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(0f, 5000f, "#00E676"),
                            GaugeZone(5000f, 6200f, "#FFB300"),
                            GaugeZone(6200f, 7500f, "#FF3B5C")
                        ),
                        showMax = true
                    ),
                    alert = WidgetAlertConfig(
                        enabled = true,
                        upperThreshold = 6200f,
                        visualAlertEnabled = true,
                        audioAlertEnabled = false,
                        toneType = AlertToneType.BEEP
                    )
                ),
                WidgetConfig(
                    id = "w_daily_speed",
                    sensorId = SensorCatalog.ID_SPEED,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
                        decimalPlaces = 0,
                        minValue = 0f,
                        maxValue = 220f,
                        pointerStyle = GaugePointerStyle.ARC_FILL_AND_NEEDLE,
                        needleThemeMode = NeedleThemeMode.THEME_ACCENT,
                        numberFontStyle = NumberFontStyle.RACING_ITALIC,
                        showScaleNumbers = true,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(0f, 120f, "#00E5FF"),
                            GaugeZone(120f, 160f, "#FFB300"),
                            GaugeZone(160f, 220f, "#FF3B5C")
                        ),
                        showMax = true,
                        showAvg = true
                    )
                ),
                WidgetConfig(
                    id = "w_daily_coolant",
                    sensorId = SensorCatalog.ID_COOLANT,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.GRADUATED_BAR,
                        orientation = WidgetOrientation.HORIZONTAL,
                        decimalPlaces = 0,
                        minValue = 20f,
                        maxValue = 130f,
                        showScaleNumbers = true,
                        gaugeAccentColorHex = "#00E676",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(20f, 60f, "#00E5FF"),
                            GaugeZone(60f, 104f, "#00E676"),
                            GaugeZone(104f, 112f, "#FFB300"),
                            GaugeZone(112f, 130f, "#FF3B5C")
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
                ),
                WidgetConfig(
                    id = "w_daily_fuel_economy",
                    sensorId = SensorCatalog.ID_FUEL_ECONOMY,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.VERTICAL_PILL,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 1,
                        minValue = 0f,
                        maxValue = 25f,
                        gaugeAccentColorHex = "#00E676",
                        zonesEnabled = false,
                        showAvg = true
                    )
                ),
                WidgetConfig(
                    id = "w_daily_battery",
                    sensorId = SensorCatalog.ID_BATTERY,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.STATUS_PILL,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 1,
                        minValue = 10f,
                        maxValue = 16f,
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(10f, 11.9f, "#FF3B5C"),
                            GaugeZone(11.9f, 12.6f, "#FFB300"),
                            GaugeZone(12.6f, 14.9f, "#00E676"),
                            GaugeZone(14.9f, 16f, "#FF3B5C")
                        ),
                        valueStyle = TextElementStyle(
                            colorHex = "#00E676",
                            fontSizeSp = 28f,
                            isBold = true,
                            placement = TextPlacement.CENTER
                        ),
                        showMin = true
                    ),
                    alert = WidgetAlertConfig(
                        enabled = true,
                        lowerThreshold = 11.8f,
                        upperThreshold = 15.0f,
                        visualAlertEnabled = true,
                        audioAlertEnabled = true,
                        toneType = AlertToneType.DOUBLE_ALERT
                    )
                ),
                WidgetConfig(
                    id = "w_daily_tps",
                    sensorId = SensorCatalog.ID_TPS,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.WIDE_SEMI_ARC,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 0,
                        minValue = 0f,
                        maxValue = 100f,
                        gaugeStartAngle = 180f,
                        gaugeSweepAngle = 180f,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(0f, 82f, "#00E5FF"),
                            GaugeZone(82f, 94f, "#FFB300"),
                            GaugeZone(94f, 100f, "#FF3B5C")
                        ),
                        showMax = true
                    )
                ),
                WidgetConfig(
                    id = "w_daily_engine_load",
                    sensorId = SensorCatalog.ID_ENGINE_LOAD,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.BOLD_RING,
                        decimalPlaces = 0,
                        minValue = 0f,
                        maxValue = 100f,
                        pointerStyle = GaugePointerStyle.ARC_FILL,
                        gaugeStartAngle = 135f,
                        gaugeSweepAngle = 270f,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(0f, 82f, "#00E676"),
                            GaugeZone(82f, 94f, "#FFB300"),
                            GaugeZone(94f, 100f, "#FF3B5C")
                        ),
                        showAvg = true
                    )
                ),
                WidgetConfig(
                    id = "w_daily_fuel_cost",
                    sensorId = SensorCatalog.ID_FUEL_COST_HOUR,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.GIANT_DIGITAL,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 2,
                        minValue = 0f,
                        maxValue = 50f,
                        zonesEnabled = false,
                        valueStyle = TextElementStyle(
                            colorHex = "#FFB300",
                            fontSizeSp = 28f,
                            isBold = true,
                            placement = TextPlacement.CENTER
                        ),
                        showAvg = true
                    )
                )
            )
        )

        val engineHealthPage = DashboardPage(
            id = PAGE_ENGINE_HEALTH_ID,
            title = "صحة المحرك والوقود",
            rows = 2,
            columns = 4,
            autoColumns = true,
            layoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
            widgets = listOf(
                WidgetConfig(
                    id = "w_health_stft",
                    sensorId = SensorCatalog.ID_STFT,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.LIVE_SPARKLINE,
                        decimalPlaces = 1,
                        minValue = -25f,
                        maxValue = 25f,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = false,
                        showMin = true,
                        showMax = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_ltft",
                    sensorId = SensorCatalog.ID_LTFT,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.LIVE_SPARKLINE,
                        decimalPlaces = 1,
                        minValue = -25f,
                        maxValue = 25f,
                        gaugeAccentColorHex = "#00E676",
                        zonesEnabled = false,
                        showMin = true,
                        showMax = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_total_trim",
                    sensorId = SensorCatalog.ID_TOTAL_TRIM,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.STATUS_PILL,
                        decimalPlaces = 1,
                        minValue = -25f,
                        maxValue = 25f,
                        zonesEnabled = true,
                        zones = listOf(
                            GaugeZone(-25f, -12f, "#FF3B5C"),
                            GaugeZone(-12f, -7f, "#FFB300"),
                            GaugeZone(-7f, 7f, "#00E676"),
                            GaugeZone(7f, 12f, "#FFB300"),
                            GaugeZone(12f, 25f, "#FF3B5C")
                        )
                    ),
                    alert = WidgetAlertConfig(
                        enabled = true,
                        lowerThreshold = -12f,
                        upperThreshold = 12f,
                        visualAlertEnabled = true,
                        audioAlertEnabled = false,
                        toneType = AlertToneType.CHIME
                    )
                ),
                WidgetConfig(
                    id = "w_health_maf",
                    sensorId = SensorCatalog.ID_MAF,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.WIDE_SEMI_ARC,
                        decimalPlaces = 1,
                        minValue = 0f,
                        maxValue = 150f,
                        gaugeStartAngle = 180f,
                        gaugeSweepAngle = 180f,
                        pointerStyle = GaugePointerStyle.ARC_FILL_AND_NEEDLE,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = false,
                        showMax = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_consumption",
                    sensorId = SensorCatalog.ID_FUEL_CONSUMPTION,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.GRADUATED_BAR,
                        orientation = WidgetOrientation.HORIZONTAL,
                        decimalPlaces = 1,
                        minValue = 0f,
                        maxValue = 30f,
                        gaugeAccentColorHex = "#FFB300",
                        zonesEnabled = false,
                        showAvg = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_fuel_flow",
                    sensorId = SensorCatalog.ID_FUEL_FLOW,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.GIANT_DIGITAL,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 2,
                        minValue = 0f,
                        maxValue = 25f,
                        zonesEnabled = false,
                        valueStyle = TextElementStyle(
                            colorHex = "#00E5FF",
                            fontSizeSp = 28f,
                            isBold = true,
                            placement = TextPlacement.CENTER
                        ),
                        showAvg = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_iat",
                    sensorId = SensorCatalog.ID_INTAKE_AIR_TEMP,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.VERTICAL_PILL,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 0,
                        minValue = -10f,
                        maxValue = 90f,
                        gaugeAccentColorHex = "#00E5FF",
                        zonesEnabled = false,
                        showMax = true
                    )
                ),
                WidgetConfig(
                    id = "w_health_timing",
                    sensorId = SensorCatalog.ID_TIMING_ADVANCE,
                    colSpan = 1,
                    style = WidgetStyle(
                        displayStyle = WidgetDisplayStyle.BOLD_RING,
                        orientation = WidgetOrientation.VERTICAL,
                        decimalPlaces = 1,
                        minValue = -20f,
                        maxValue = 55f,
                        gaugeAccentColorHex = "#00E676",
                        zonesEnabled = false,
                        showAvg = true
                    )
                )
            )
        )

        return DashboardConfig(
            version = DashboardConfig.CURRENT_VERSION,
            activePageId = PAGE_DAILY_DRIVING_ID,
            pages = listOf(dailyPage, engineHealthPage),
            globalSettings = DashboardGlobalSettings()
        )
    }
}
