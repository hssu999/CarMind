package com.hussain.carmind.domain.dashboard

import androidx.compose.ui.graphics.Color
import com.hussain.carmind.data.dashboard.DashboardConfigJsonSerializer
import com.hussain.carmind.data.dashboard.DashboardTemplateCategory
import com.hussain.carmind.data.dashboard.DashboardTemplateId
import com.hussain.carmind.data.dashboard.DashboardTemplates
import com.hussain.carmind.ui.screens.dashboard.isWidgetAlertBreached
import com.hussain.carmind.ui.screens.dashboard.resolveFullWidgetColors
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardV14Test {

    @Test
    fun `parked or zero fuel economy suppresses false red alert even with legacy red zone`() {
        val legacyFuelWidget = WidgetConfig(
            id = "w_trip_avg",
            sensorId = SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY,
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.GIANT_DIGITAL,
                minValue = 0f,
                maxValue = 25f,
                zonesEnabled = true,
                zones = listOf(
                    GaugeZone(0f, 5f, "#FF3B5C"),
                    GaugeZone(5f, 12f, "#FFB300"),
                    GaugeZone(12f, 25f, "#00E676")
                ),
                fullCardAlertFill = true
            ),
            alert = WidgetAlertConfig(
                enabled = true,
                lowerThreshold = 4.0f,
                visualAlertEnabled = true
            )
        )

        // When parked (speed == 0)
        assertFalse(
            isWidgetAlertBreached(
                widget = legacyFuelWidget,
                calibratedValue = 0.0f,
                isConnected = true,
                isSupported = true,
                vehicleSpeedKmh = 0
            )
        )
        val parkedColors = resolveFullWidgetColors(
            widget = legacyFuelWidget,
            calibratedValue = 2.0f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.CobaltPro,
            vehicleSpeedKmh = 0
        )
        assertFalse(parkedColors.isAlertFilled)
        assertEquals(TelemetrySeverity.NORMAL, parkedColors.semanticSeverity)

        // When reading is 0.0 km/L even if speed is null
        val zeroColors = resolveFullWidgetColors(
            widget = legacyFuelWidget,
            calibratedValue = 0.0f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.CobaltPro,
            vehicleSpeedKmh = null
        )
        assertFalse(zeroColors.isAlertFilled)
        assertEquals(TelemetrySeverity.NORMAL, zeroColors.semanticSeverity)

        // When actually moving with genuinely low economy, warning/alert still triggers
        val movingAlert = isWidgetAlertBreached(
            widget = legacyFuelWidget,
            calibratedValue = 3.2f,
            isConnected = true,
            isSupported = true,
            vehicleSpeedKmh = 45
        )
        assertTrue(movingAlert)
    }

    @Test
    fun `bright yellow warning card enforces high-contrast dark foreground`() {
        val batteryWidget = WidgetConfig(
            id = "w_batt",
            sensorId = SensorCatalog.ID_BATTERY,
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.STATUS_PILL,
                minValue = 10f,
                maxValue = 16f,
                zonesEnabled = true,
                zones = listOf(
                    GaugeZone(10f, 11.8f, "#FF3B5C"),
                    GaugeZone(11.8f, 12.4f, "#FFB300"),
                    GaugeZone(12.4f, 14.7f, "#00E676")
                ),
                fullCardAlertFill = true
            )
        )

        val warningColors = resolveFullWidgetColors(
            widget = batteryWidget,
            calibratedValue = 12.2f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.CobaltPro
        )
        assertEquals(TelemetrySeverity.WARNING, warningColors.semanticSeverity)
        assertTrue(warningColors.isAlertFilled)

        val contrastStart = CarThemeCatalog.contrastRatio(warningColors.primaryText, warningColors.cardBgStart)
        val contrastEnd = CarThemeCatalog.contrastRatio(warningColors.primaryText, warningColors.cardBgEnd ?: warningColors.cardBgStart)
        val secondaryContrast = CarThemeCatalog.contrastRatio(warningColors.secondaryText, warningColors.cardBgStart)
        assertTrue("Expected primary contrast >= 7.0 on warning start, got $contrastStart", contrastStart >= 7.0f)
        assertTrue("Expected primary contrast >= 7.0 on warning end, got $contrastEnd", contrastEnd >= 7.0f)
        assertTrue("Expected secondary contrast >= 5.5 on warning start, got $secondaryContrast", secondaryContrast >= 5.5f)
        assertEquals(Color(0xFF090D14), warningColors.primaryText)
    }

    @Test
    fun `expanded template library has 26 unique presets across all 5 categories`() {
        val all = DashboardTemplateId.entries
        assertTrue("Expected at least 24 templates, got ${all.size}", all.size >= 24)
        assertEquals(26, all.size)
        assertEquals(all.size, all.map { it.id }.distinct().size)

        DashboardTemplateCategory.entries
            .filter { it != DashboardTemplateCategory.ALL }
            .forEach { category ->
                val count = all.count { it.category == category }
                assertTrue("Category ${category.name} should have >= 4 templates, got $count", count >= 4)
            }

        all.forEach { tpl ->
            val page = DashboardTemplates.createPageFromTemplate(tpl)
            assertTrue("Template ${tpl.id} must have widgets", page.widgets.isNotEmpty())
            assertEquals(
                "Template ${tpl.id} must have unique widget IDs",
                page.widgets.size,
                page.widgets.map { it.id }.distinct().size
            )
        }
    }

    @Test
    fun `json serializer round-trips all v14 widget style fields and new layouts`() {
        val original = DashboardConfig(
            activePageId = "p1",
            pages = listOf(
                DashboardPage(
                    id = "p1",
                    title = "تجربة",
                    layoutStyle = DashboardLayoutStyle.CENTER_HERO_COCKPIT,
                    widgets = listOf(
                        WidgetConfig(
                            id = "w1",
                            sensorId = SensorCatalog.ID_RPM,
                            style = WidgetStyle(
                                displayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
                                numberFontStyle = NumberFontStyle.FUTURISTIC_HUD,
                                titleFontStyle = TitleFontStyle.IBM_PLEX_ARABIC,
                                useScaleX1000 = true,
                                scaleNumberSizeSp = 11.5f,
                                gaugeThicknessScale = 1.4f,
                                gaugeVisualScale = 1.15f,
                                statsFontSizeSp = 16.0f,
                                cardHeightScale = 1.25f
                            )
                        )
                    )
                ),
                DashboardPage(
                    id = "p2",
                    title = "HUD",
                    layoutStyle = DashboardLayoutStyle.HUD_MINIMAL_STRIP,
                    widgets = emptyList()
                )
            )
        )

        val json = DashboardConfigJsonSerializer.toJson(original)
        val restored = DashboardConfigJsonSerializer.fromJson(json)
        assertNotNull(restored)
        assertEquals(DashboardLayoutStyle.CENTER_HERO_COCKPIT, restored!!.pages[0].layoutStyle)
        assertEquals(DashboardLayoutStyle.HUD_MINIMAL_STRIP, restored.pages[1].layoutStyle)

        val st = restored.pages[0].widgets[0].style
        assertEquals(NumberFontStyle.FUTURISTIC_HUD, st.numberFontStyle)
        assertEquals(TitleFontStyle.IBM_PLEX_ARABIC, st.titleFontStyle)
        assertTrue(st.useScaleX1000)
        assertEquals(11.5f, st.scaleNumberSizeSp, 0.01f)
        assertEquals(1.4f, st.gaugeThicknessScale, 0.01f)
        assertEquals(1.15f, st.gaugeVisualScale, 0.01f)
        assertEquals(16.0f, st.statsFontSizeSp, 0.01f)
        assertEquals(1.25f, st.cardHeightScale, 0.01f)

        // Legacy JSON missing new v1.4 fields should deserialize cleanly with defaults
        val legacyJson = """
            {"version":2,"activePageId":"legacy","pages":[{"id":"legacy","title":"قديم","rows":2,"columns":3,"autoColumns":true,"widgets":[{"id":"wl","sensorId":"rpm","colSpan":1,"style":{"displayStyle":"CLASSIC_DIAL","minValue":0,"maxValue":7500}}]}]}
        """.trimIndent()
        val legacyRestored = DashboardConfigJsonSerializer.fromJson(legacyJson)
        assertNotNull(legacyRestored)
        val legacyStyle = legacyRestored!!.pages[0].widgets[0].style
        assertEquals(TitleFontStyle.CAIRO, legacyStyle.titleFontStyle)
        assertFalse(legacyStyle.useScaleX1000)
        assertEquals(1.0f, legacyStyle.gaugeThicknessScale, 0.01f)
    }
}
