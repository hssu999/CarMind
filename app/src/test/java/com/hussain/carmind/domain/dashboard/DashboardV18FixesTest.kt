package com.hussain.carmind.domain.dashboard

import androidx.compose.ui.graphics.Color
import com.hussain.carmind.ui.screens.dashboard.computeWideSemiArcGeometry
import com.hussain.carmind.ui.screens.dashboard.resolveFullWidgetColors
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardV18FixesTest {

    @Test
    fun `semi-arc geometry has zero overlaps and centers cleanly in portrait and landscape`() {
        val density = 2.5f
        val portraitCases = listOf(
            100f * density to 135f * density,
            160f * density to 160f * density,
            156f * density to 132f * density
        )
        val landscapeCases = listOf(
            180f * density to 90f * density,
            220f * density to 80f * density,
            140f * density to 70f * density
        )
        val tinyCase = 48f * density to 36f * density

        (portraitCases + landscapeCases + tinyCase).forEach { (w, h) ->
            val labelH = 18f
            val g = computeWideSemiArcGeometry(
                widthPx = w,
                heightPx = h,
                strokeScale = 1.0f,
                visualScale = 1.0f,
                showScaleNumbers = true,
                labelHeightPx = labelH,
                densityPxPerDp = density
            )

            assertTrue("strokePx must be finite & > 0 for ${w}x$h", g.strokePx.isFinite() && g.strokePx > 0f)
            assertTrue("radiusPx must be finite & > 0 for ${w}x$h", g.radiusPx.isFinite() && g.radiusPx > 0f)
            assertTrue("readoutWidthPx must be finite & > 0 for ${w}x$h", g.readoutWidthPx.isFinite() && g.readoutWidthPx > 0f)
            assertTrue("readoutHeightPx must be finite & > 0 for ${w}x$h", g.readoutHeightPx.isFinite() && g.readoutHeightPx > 0f)
            assertTrue("readout must stay within canvas width for ${w}x$h", g.readoutLeftPx >= 0f && g.readoutLeftPx + g.readoutWidthPx <= w + 0.5f)
            assertTrue("readout must stay within canvas height for ${w}x$h", g.readoutTopPx >= 0f && g.readoutTopPx + g.readoutHeightPx <= h + 0.5f)

            if (w >= 100f * density && h >= 70f * density) {
                val arcInnerTop = g.arcTopLeftY + g.strokePx * 0.5f + g.majorTickLenPx
                assertTrue(
                    "Readout top (${g.readoutTopPx}) must stay below inner arc + major ticks ($arcInnerTop) for ${w}x$h",
                    g.readoutTopPx > arcInnerTop
                )

                val arcOuterTop = g.arcTopLeftY - g.strokePx * 0.5f
                val topLabelCenterY = g.centerY - g.outerLabelRadiusPx
                val topLabelBottomY = topLabelCenterY + labelH * 0.5f
                assertTrue(
                    "Top tick label bottom ($topLabelBottomY) must sit cleanly above outer arc top ($arcOuterTop) for ${w}x$h",
                    topLabelBottomY < arcOuterTop
                )
            }
        }

        // Tall portrait card must not have a huge empty black void above the arc assembly
        val tallW = 100f * density
        val tallH = 170f * density
        val tallGeom = computeWideSemiArcGeometry(
            widthPx = tallW,
            heightPx = tallH,
            strokeScale = 1.0f,
            visualScale = 1.0f,
            showScaleNumbers = true,
            labelHeightPx = 18f,
            densityPxPerDp = density
        )
        val topMargin = tallGeom.arcTopLeftY - tallGeom.strokePx * 0.5f
        assertTrue(
            "Arc top margin ($topMargin) in tall portrait card should be balanced (< 55% height)",
            topMargin < tallH * 0.55f
        )
    }

    @Test
    fun `explicit text colors are honored on default theme, sport mode, and custom card backgrounds`() {
        val customValueHex = "#FFB300"
        val customUnitHex = "#A855F7"
        val customTitleHex = "#00E676"
        val widget = WidgetConfig(
            id = "w_coolant",
            sensorId = SensorCatalog.ID_COOLANT,
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.WIDE_SEMI_ARC,
                minValue = 20f,
                maxValue = 130f,
                zonesEnabled = false,
                fullCardAlertFill = false,
                valueStyle = TextElementStyle(colorHex = customValueHex, fontSizeSp = 24f, isBold = true),
                unitStyle = TextElementStyle(colorHex = customUnitHex, fontSizeSp = 12f, isItalic = true),
                titleStyle = TextElementStyle(colorHex = customTitleHex, fontSizeSp = 13f)
            )
        )

        val defaultColors = resolveFullWidgetColors(
            widget = widget,
            calibratedValue = 90f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.DefaultPalette
        )
        assertEquals(Color(0xFFFFB300), defaultColors.primaryText)
        assertEquals(Color(0xFFA855F7), defaultColors.unitText)
        assertEquals(Color(0xFF00E676), defaultColors.secondaryText)

        val sportPalette = CarThemeCatalog.DefaultPalette.copy(isSportMode = true)
        val sportColors = resolveFullWidgetColors(
            widget = widget,
            calibratedValue = 90f,
            isConnected = true,
            isSupported = true,
            palette = sportPalette
        )
        assertEquals(Color(0xFFFFB300), sportColors.primaryText)
        assertEquals(Color(0xFFA855F7), sportColors.unitText)
        assertEquals(Color(0xFF00E676), sportColors.secondaryText)

        val customCardWidget = widget.copy(
            style = widget.style.copy(customCardColorHex = "#0D2137")
        )
        val customCardColors = resolveFullWidgetColors(
            widget = customCardWidget,
            calibratedValue = 90f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.DefaultPalette
        )
        assertEquals(Color(0xFFFFB300), customCardColors.primaryText)
        assertEquals(Color(0xFFA855F7), customCardColors.unitText)
        assertEquals(Color(0xFF00E676), customCardColors.secondaryText)

        // Low-contrast text matching card background must still auto-correct for legibility
        val invisibleTextWidget = widget.copy(
            style = widget.style.copy(
                customCardColorHex = "#0D2137",
                valueStyle = widget.style.valueStyle.copy(colorHex = "#0D2137")
            )
        )
        val fallbackColors = resolveFullWidgetColors(
            widget = invisibleTextWidget,
            calibratedValue = 90f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.DefaultPalette
        )
        assertEquals(Color.White, fallbackColors.primaryText)
    }

    @Test
    fun `bright white F0F6FC value color is no longer discarded as a stock default`() {
        val widget = WidgetConfig(
            id = "w_test_white",
            sensorId = SensorCatalog.ID_COOLANT,
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.WIDE_SEMI_ARC,
                customCardColorHex = "#1E1233",
                zonesEnabled = false,
                valueStyle = TextElementStyle(colorHex = "#F0F6FC", fontSizeSp = 24f)
            )
        )
        val colors = resolveFullWidgetColors(
            widget = widget,
            calibratedValue = 85f,
            isConnected = true,
            isSupported = true,
            palette = CarThemeCatalog.DefaultPalette
        )
        assertEquals(Color(0xFFF0F6FC), colors.primaryText)
    }
}
