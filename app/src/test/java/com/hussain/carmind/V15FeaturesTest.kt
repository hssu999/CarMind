package com.hussain.carmind

import androidx.compose.ui.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.hussain.carmind.data.dashboard.DashboardConfigJsonSerializer
import com.hussain.carmind.data.dashboard.ThemeStylePackage
import com.hussain.carmind.data.dashboard.ThemeStyleShareCodec
import com.hussain.carmind.data.obd.AutoLaunchGate
import com.hussain.carmind.data.obd.EcuStandbyTracker
import com.hussain.carmind.data.obd.Elm327Protocol
import com.hussain.carmind.data.obd.StandbyProbeDecision
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.DashboardStyleCopier
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.GlobalBatchStyleRequest
import com.hussain.carmind.domain.dashboard.GlobalStyleBatchApplier
import com.hussain.carmind.domain.dashboard.GlobalStyleScope
import com.hussain.carmind.domain.dashboard.GlobalStyleUndoSnapshot
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.StyleCopyFlags
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.domain.obd.ObdConnectionPhase
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.connectionPhase
import com.hussain.carmind.ui.screens.dashboard.DynamicColorMorpher
import com.hussain.carmind.ui.screens.dashboard.resolveFullWidgetColors
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V15FeaturesTest {

    private val testDevice = ObdDevice(
        name = "vLinker FS",
        address = "00:1D:A5:00:11:22",
        isPaired = true,
        isLikelyObdAdapter = true
    )

    // --- PART 1: 3-State OBD Standby Machine, Auto-Launch Gate & False Unsupported Prevention ---

    @Test
    fun `connectionPhase maps states strictly to 3-state machine`() {
        assertEquals(ObdConnectionPhase.DISCONNECTED, ObdConnectionState.Disconnected.connectionPhase)
        assertEquals(
            ObdConnectionPhase.DISCONNECTED,
            ObdConnectionState.Connecting("vLinker", "00:11:22:33:44:55").connectionPhase
        )
        assertEquals(
            ObdConnectionPhase.DISCONNECTED,
            ObdConnectionState.Initializing("vLinker", "ATZ").connectionPhase
        )
        assertEquals(
            ObdConnectionPhase.DISCONNECTED,
            ObdConnectionState.Error(ObdError.ConnectionFailed("timeout")).connectionPhase
        )
        assertEquals(
            ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF,
            ObdConnectionState.AdapterStandbyIgnitionOff(testDevice, batteryVoltage = 12.4f).connectionPhase
        )
        assertEquals(
            ObdConnectionPhase.CONNECTED_ECU_LIVE,
            ObdConnectionState.Connected(testDevice, protocolDescription = "CAN 11/500").connectionPhase
        )
    }

    @Test
    fun `elm327 protocol identifies ECU unreachable responses`() {
        assertTrue(Elm327Protocol.isEcuUnreachableResponse("NO DATA"))
        assertTrue(Elm327Protocol.isEcuUnreachableResponse("UNABLE TO CONNECT"))
        assertTrue(Elm327Protocol.isEcuUnreachableResponse("BUS INIT: ...ERROR"))
        assertFalse(Elm327Protocol.isEcuUnreachableResponse("41 0C 1A F8"))
    }

    @Test
    fun `ecu standby tracker enters standby after threshold and prevents false unsupported`() {
        val tracker = EcuStandbyTracker(sleepCyclesThreshold = 3)

        assertFalse(tracker.recordPollingCycle(ecuAttempted = 4, ecuSucceeded = 0))
        assertEquals(1, tracker.currentNoEcuCycles)
        assertFalse(tracker.recordPollingCycle(ecuAttempted = 4, ecuSucceeded = 0))
        assertEquals(2, tracker.currentNoEcuCycles)
        assertTrue(tracker.recordPollingCycle(ecuAttempted = 4, ecuSucceeded = 0))
        assertEquals(3, tracker.currentNoEcuCycles)

        // Never mark sensors unsupported in standby, with 0 ECU successes, or when already known supported
        val known = setOf(SensorCatalog.ID_RPM, SensorCatalog.ID_SPEED)
        assertFalse(tracker.shouldMarkUnsupported(ecuSucceededInCycle = 3, sensorId = "custom_1", knownSupported = known, isStandby = true))
        assertFalse(tracker.shouldMarkUnsupported(ecuSucceededInCycle = 0, sensorId = "custom_1", knownSupported = known, isStandby = false))
        assertFalse(tracker.shouldMarkUnsupported(ecuSucceededInCycle = 3, sensorId = SensorCatalog.ID_RPM, knownSupported = known, isStandby = false))
        assertTrue(tracker.shouldMarkUnsupported(ecuSucceededInCycle = 3, sensorId = "custom_1", knownSupported = known, isStandby = false))

        // Successful cycle resets counter
        assertFalse(tracker.recordPollingCycle(ecuAttempted = 4, ecuSucceeded = 2))
        assertEquals(0, tracker.currentNoEcuCycles)
    }

    @Test
    fun `standby probe decisions and voltage wake threshold behave safely`() {
        val tracker = EcuStandbyTracker()
        assertEquals(
            StandbyProbeDecision.STAY_IN_STANDBY,
            tracker.evaluateStandbyProbe(transportAlive = true, adapterVoltage = 12.4f, ecuPingSucceeded = false)
        )
        assertEquals(
            StandbyProbeDecision.WAKE_TO_LIVE,
            tracker.evaluateStandbyProbe(transportAlive = true, adapterVoltage = 14.1f, ecuPingSucceeded = true)
        )
        assertEquals(
            StandbyProbeDecision.TRANSPORT_LOST,
            tracker.evaluateStandbyProbe(transportAlive = false, adapterVoltage = null, ecuPingSucceeded = false)
        )
        assertFalse(EcuStandbyTracker.isVoltageSuggestingIgnitionOn(12.6f))
        assertFalse(EcuStandbyTracker.isVoltageSuggestingIgnitionOn(null))
        assertTrue(EcuStandbyTracker.isVoltageSuggestingIgnitionOn(13.4f))
    }

    @Test
    fun `auto launch gate blocks focus stealing when OFF and triggers at most once per live session`() {
        val gateOff = AutoLaunchGate()
        assertFalse(gateOff.onConnectionStateChanged(ObdConnectionState.Disconnected, autoLaunchEnabled = false, isUiVisible = false))
        assertFalse(gateOff.onConnectionStateChanged(ObdConnectionState.AdapterStandbyIgnitionOff(testDevice, 12.4f), autoLaunchEnabled = false, isUiVisible = false))
        assertFalse(gateOff.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = false, isUiVisible = false))
        // Enabling mid-session must NOT retroactively steal focus
        assertFalse(gateOff.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = true, isUiVisible = false))

        val gateOn = AutoLaunchGate()
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.AdapterStandbyIgnitionOff(testDevice, 12.4f), autoLaunchEnabled = true, isUiVisible = false))
        // Genuine transition from STANDBY -> CONNECTED triggers once
        assertTrue(gateOn.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = true, isUiVisible = false))
        // Duplicate/retry events must NOT trigger again
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Error(ObdError.CommandTimeout("010C")), autoLaunchEnabled = true, isUiVisible = false))
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Connecting("vLinker", testDevice.address), autoLaunchEnabled = true, isUiVisible = false))
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = true, isUiVisible = false))

        // After genuine DISCONNECTED -> CONNECTED, triggers once again only if UI is hidden
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Disconnected, autoLaunchEnabled = true, isUiVisible = false))
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = true, isUiVisible = true))
        assertFalse(gateOn.onConnectionStateChanged(ObdConnectionState.Connected(testDevice), autoLaunchEnabled = true, isUiVisible = false))
    }

    @Test
    fun `standby gauge color resolution avoids unsupported error state`() {
        val coolantWidget = WidgetConfig(
            id = "w_coolant",
            sensorId = SensorCatalog.ID_COOLANT,
            style = WidgetStyle(minValue = 40f, maxValue = 120f)
        )
        val standbyColors = resolveFullWidgetColors(
            widget = coolantWidget,
            calibratedValue = null,
            isConnected = false,
            isSupported = false,
            isStandby = true,
            palette = CarThemeCatalog.CobaltPro
        )
        assertFalse(standbyColors.isAlertFilled)
    }

    // --- PART 4: Dynamic Color Morphing ---

    @Test
    fun `dynamic color morpher interpolates smoothly across thermal and voltage ramps and handles NaN`() {
        val cold = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_COOLANT,
            value = 35f,
            minValue = 40f,
            maxValue = 120f,
            zones = emptyList(),
            fallbackAccent = Color.White
        )
        val warmMid = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_COOLANT,
            value = 97f,
            minValue = 40f,
            maxValue = 120f,
            zones = emptyList(),
            fallbackAccent = Color.White
        )
        val danger = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_COOLANT,
            value = 125f,
            minValue = 40f,
            maxValue = 120f,
            zones = emptyList(),
            fallbackAccent = Color.White
        )
        assertEquals(DynamicColorMorpher.ColdBlue, cold)
        assertEquals(DynamicColorMorpher.DangerRed, danger)
        assertNotEquals(DynamicColorMorpher.OptimalGreen, warmMid)
        assertNotEquals(DynamicColorMorpher.WarmAmber, warmMid)
        assertTrue(warmMid.red in 0f..1f && warmMid.green in 0f..1f && warmMid.blue in 0f..1f)

        // Battery voltage ramp
        val deadBattery = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_BATTERY,
            value = 10.8f,
            minValue = 10f,
            maxValue = 16f,
            zones = emptyList(),
            fallbackAccent = Color.Cyan
        )
        val healthyAlternator = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_BATTERY,
            value = 14.0f,
            minValue = 10f,
            maxValue = 16f,
            zones = emptyList(),
            fallbackAccent = Color.Cyan
        )
        assertEquals(DynamicColorMorpher.DangerRed, deadBattery)
        assertEquals(DynamicColorMorpher.OptimalGreen, healthyAlternator)

        // NaN / Infinity safety
        val nanColor = DynamicColorMorpher.resolveMorphedColor(
            sensorId = SensorCatalog.ID_RPM,
            value = Float.NaN,
            minValue = 0f,
            maxValue = 8000f,
            zones = emptyList(),
            fallbackAccent = Color.Magenta
        )
        assertEquals(Color.Magenta, nanColor)
    }

    // --- PART 3: Global Batch Apply + Undo Snapshot ---

    @Test
    fun `global style batch applier respects scope, clamps multipliers, applies RPM x1000 only to RPM, and restores undo`() {
        val rpmWidget = WidgetConfig(
            id = "w_rpm",
            sensorId = SensorCatalog.ID_RPM,
            style = WidgetStyle(
                titleFontStyle = TitleFontStyle.CAIRO,
                numberFontStyle = NumberFontStyle.BOLD_MODERN,
                scaleNumberSizeSp = 15f,
                valueStyle = TextElementStyle(fontSizeSp = 55f),
                useScaleX1000 = false
            )
        )
        val speedWidget = WidgetConfig(
            id = "w_speed",
            sensorId = SensorCatalog.ID_SPEED,
            style = WidgetStyle(
                titleFontStyle = TitleFontStyle.CAIRO,
                numberFontStyle = NumberFontStyle.BOLD_MODERN,
                useScaleX1000 = false
            )
        )
        val page2Widget = WidgetConfig(
            id = "w_cool",
            sensorId = SensorCatalog.ID_COOLANT,
            style = WidgetStyle(titleFontStyle = TitleFontStyle.CAIRO)
        )
        val originalConfig = DashboardConfig(
            activePageId = "p1",
            pages = listOf(
                DashboardPage(id = "p1", title = "رئيسية", widgets = listOf(rpmWidget, speedWidget)),
                DashboardPage(id = "p2", title = "ثانية", widgets = listOf(page2Widget))
            )
        )
        val snapshot = GlobalStyleUndoSnapshot(originalConfig, TitleFontStyle.CAIRO)

        // Scope = CURRENT_PAGE must NOT change app font or page 2
        val (pageOnlyCfg, pageOnlyAppFont) = GlobalStyleBatchApplier.applyBatch(
            config = originalConfig,
            currentAppFont = TitleFontStyle.CAIRO,
            request = GlobalBatchStyleRequest(
                scope = GlobalStyleScope.CURRENT_PAGE,
                applyArabicFont = true,
                arabicFontStyle = TitleFontStyle.TAJAWAL,
                applyNumberFont = true,
                numberFontStyle = NumberFontStyle.FUTURISTIC_HUD,
                applyMultipliers = true,
                tickLabelSizeMultiplier = 2.5f, // clamped to 1.8f, final sp clamped to 16f
                valueSizeMultiplier = 2.5f,     // clamped to 1.8f, final sp clamped to 60f
                applyCardAndStats = true,
                cornerRadiusDp = 40,            // clamped to 32
                borderOpacity = 1.5f,           // clamped to 1f
                showMin = true,
                showMax = true,
                useRpmX1000Scale = true
            )
        )
        assertEquals(TitleFontStyle.CAIRO, pageOnlyAppFont)
        assertEquals(TitleFontStyle.TAJAWAL, pageOnlyCfg.pages[0].widgets[0].style.titleFontStyle)
        assertEquals(TitleFontStyle.CAIRO, pageOnlyCfg.pages[1].widgets[0].style.titleFontStyle)
        assertEquals(NumberFontStyle.FUTURISTIC_HUD, pageOnlyCfg.pages[0].widgets[0].style.numberFontStyle)
        assertEquals(16f, pageOnlyCfg.pages[0].widgets[0].style.scaleNumberSizeSp, 0.001f)
        assertEquals(60f, pageOnlyCfg.pages[0].widgets[0].style.valueStyle.fontSizeSp, 0.001f)
        assertEquals(32, pageOnlyCfg.pages[0].widgets[0].style.cornerRadiusDp)
        assertEquals(1f, pageOnlyCfg.pages[0].widgets[0].style.borderOpacity, 0.001f)
        assertTrue(pageOnlyCfg.pages[0].widgets[0].style.useScaleX1000)
        assertFalse(pageOnlyCfg.pages[0].widgets[1].style.useScaleX1000)

        // Scope = ENTIRE_APP_AND_GAUGES updates app font + all pages
        val (entireCfg, entireAppFont) = GlobalStyleBatchApplier.applyBatch(
            config = originalConfig,
            currentAppFont = TitleFontStyle.CAIRO,
            request = GlobalBatchStyleRequest(
                scope = GlobalStyleScope.ENTIRE_APP_AND_GAUGES,
                applyArabicFont = true,
                arabicFontStyle = TitleFontStyle.IBM_PLEX_ARABIC
            )
        )
        assertEquals(TitleFontStyle.IBM_PLEX_ARABIC, entireAppFont)
        assertEquals(TitleFontStyle.IBM_PLEX_ARABIC, entireCfg.pages[0].widgets[0].style.titleFontStyle)
        assertEquals(TitleFontStyle.IBM_PLEX_ARABIC, entireCfg.pages[1].widgets[0].style.titleFontStyle)

        // Undo snapshot restores exact pre-batch state
        assertEquals(originalConfig, snapshot.dashboardConfig)
        assertEquals(TitleFontStyle.CAIRO, snapshot.appFontStyle)
    }

    // --- PART 2: Format Painter, Clone, Custom Presets & 3-Way Sharing ---

    @Test
    fun `format painter copies selected groups while preserving target sensor identity and zones`() {
        val sourceStyle = WidgetStyle(
            gaugeAccentColorHex = "#FF6D00",
            borderOpacity = 0.35f,
            dynamicColorMorphing = true,
            numberFontStyle = NumberFontStyle.DIGITAL_7_SEGMENT,
            titleFontStyle = TitleFontStyle.ALMARAI,
            gaugeThicknessScale = 1.4f,
            showMin = true,
            showMax = true,
            displayStyle = WidgetDisplayStyle.CLASSIC_DIAL
        )
        val target = WidgetConfig(
            id = "w_tft",
            sensorId = "custom_tft",
            customTitle = "حرارة القير",
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.GRADUATED_BAR,
                minValue = 30f,
                maxValue = 130f,
                calibrationOffset = -2f,
                zones = listOf(GaugeZone(30f, 90f, "#10B981"), GaugeZone(90f, 130f, "#FF3B5C")),
                numberFontStyle = NumberFontStyle.CRISP_MONO
            )
        )

        val paintedColorsOnly = DashboardStyleCopier.applyFormatPainter(
            sourceStyle = sourceStyle,
            target = target,
            flags = StyleCopyFlags(
                colors = true,
                fonts = false,
                sizesAndThickness = false,
                scaleAndStats = false,
                includeDisplayStyle = false
            )
        )
        assertEquals("#FF6D00", paintedColorsOnly.style.gaugeAccentColorHex)
        assertEquals(0.35f, paintedColorsOnly.style.borderOpacity, 0.001f)
        assertTrue(paintedColorsOnly.style.dynamicColorMorphing)
        assertEquals(NumberFontStyle.CRISP_MONO, paintedColorsOnly.style.numberFontStyle)
        assertEquals(WidgetDisplayStyle.GRADUATED_BAR, paintedColorsOnly.style.displayStyle)
        assertEquals("custom_tft", paintedColorsOnly.sensorId)
        assertEquals(30f, paintedColorsOnly.style.minValue, 0.001f)
        assertEquals(130f, paintedColorsOnly.style.maxValue, 0.001f)
        assertEquals(-2f, paintedColorsOnly.style.calibrationOffset, 0.001f)
        assertEquals(2, paintedColorsOnly.style.zones.size)
    }

    @Test
    fun `clonePage creates distinct page and widget IDs without mutating source`() {
        val src = DashboardPage(
            id = "page_src",
            title = "سباق",
            widgets = listOf(
                WidgetConfig(id = "w1", sensorId = SensorCatalog.ID_RPM),
                WidgetConfig(id = "w2", sensorId = SensorCatalog.ID_SPEED)
            )
        )
        val cloned = DashboardStyleCopier.clonePage(src)
        assertNotEquals(src.id, cloned.id)
        assertEquals("سباق (نسخة)", cloned.title)
        assertEquals(2, cloned.widgets.size)
        assertNotEquals(src.widgets[0].id, cloned.widgets[0].id)
        assertNotEquals(src.widgets[1].id, cloned.widgets[1].id)
        assertEquals(SensorCatalog.ID_RPM, cloned.widgets[0].sensorId)
    }

    @Test
    fun `theme style share codec round trips JSON and CM1 QR payload and encodes valid ZXing matrix`() {
        val pkg = ThemeStylePackage(
            packageName = "ثيم الليل",
            selectedThemeId = CarThemeCatalog.CobaltPro.id,
            appFontStyle = TitleFontStyle.TAJAWAL,
            surfaceTexture = SurfaceTexture.CLEAN_MATTE,
            gaugeSmoothness = GaugeSmoothnessPreset.ULTRA_SMOOTH,
            gridSpacingDp = 12,
            safeMarginHorizontalDp = 10,
            safeMarginVerticalDp = 6,
            page = DashboardPage(
                id = "p_share",
                title = "مشاركة",
                widgets = listOf(
                    WidgetConfig(
                        id = "w_s1",
                        sensorId = SensorCatalog.ID_COOLANT,
                        style = WidgetStyle(dynamicColorMorphing = true, borderOpacity = 0.55f)
                    )
                )
            )
        )

        val json = ThemeStyleShareCodec.toJson(pkg)
        val fromJson = ThemeStyleShareCodec.fromJsonOrQrString(json).getOrThrow()
        assertEquals("ثيم الليل", fromJson.packageName)
        assertEquals(CarThemeCatalog.CobaltPro.id, fromJson.selectedThemeId)
        assertEquals(TitleFontStyle.TAJAWAL, fromJson.appFontStyle)
        assertEquals(GaugeSmoothnessPreset.ULTRA_SMOOTH, fromJson.gaugeSmoothness)
        assertEquals(12, fromJson.gridSpacingDp)
        assertEquals(10, fromJson.safeMarginHorizontalDp)
        assertEquals(6, fromJson.safeMarginVerticalDp)
        assertNotNull(fromJson.page)
        assertEquals(1, fromJson.page!!.widgets.size)
        assertTrue(fromJson.page!!.widgets[0].style.dynamicColorMorphing)

        val qrPayload = ThemeStyleShareCodec.encodeForQr(pkg)
        assertTrue(qrPayload.startsWith(ThemeStylePackage.QR_PREFIX))
        val fromQr = ThemeStyleShareCodec.fromJsonOrQrString(qrPayload).getOrThrow()
        assertEquals(pkg.packageName, fromQr.packageName)
        assertEquals(pkg.appFontStyle, fromQr.appFontStyle)
        assertEquals(pkg.gaugeSmoothness, fromQr.gaugeSmoothness)
        assertEquals(0.55f, fromQr.page!!.widgets[0].style.borderOpacity, 0.001f)

        // Confirm ZXing encodes payload into a valid QR matrix offline
        val matrix = QRCodeWriter().encode(qrPayload, BarcodeFormat.QR_CODE, 256, 256)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)

        // Invalid input returns failure cleanly
        assertTrue(ThemeStyleShareCodec.fromJsonOrQrString("not json").isFailure)
        assertTrue(ThemeStyleShareCodec.fromJsonOrQrString("").isFailure)
    }

    @Test
    fun `dashboard serializer round trips v15 settings, custom presets, and handles legacy json`() {
        val config = DashboardConfig(
            activePageId = "p1",
            pages = listOf(
                DashboardPage(
                    id = "p1",
                    title = "الرئيسية",
                    widgets = listOf(
                        WidgetConfig(
                            id = "w1",
                            sensorId = SensorCatalog.ID_COOLANT,
                            style = WidgetStyle(dynamicColorMorphing = true, borderOpacity = 0.42f)
                        )
                    )
                )
            ),
            globalSettings = DashboardGlobalSettings(
                gridSpacingDp = 14,
                gaugeSmoothness = GaugeSmoothnessPreset.ULTRA_SMOOTH,
                globalDynamicColorMorphing = true,
                safeMarginHorizontalDp = 16,
                safeMarginVerticalDp = 8
            )
        )

        val raw = DashboardConfigJsonSerializer.toJson(config)
        val restored = DashboardConfigJsonSerializer.fromJson(raw)
        assertNotNull(restored)
        assertEquals(14, restored!!.globalSettings.gridSpacingDp)
        assertEquals(GaugeSmoothnessPreset.ULTRA_SMOOTH, restored.globalSettings.gaugeSmoothness)
        assertTrue(restored.globalSettings.globalDynamicColorMorphing)
        assertEquals(16, restored.globalSettings.safeMarginHorizontalDp)
        assertEquals(8, restored.globalSettings.safeMarginVerticalDp)
        assertTrue(restored.pages[0].widgets[0].style.dynamicColorMorphing)
        assertEquals(0.42f, restored.pages[0].widgets[0].style.borderOpacity, 0.001f)

        // Custom dashboard presets round-trip
        val presets = listOf(
            CustomDashboardPreset(id = "cp1", name = "قالبي الرياضي", savedAtMs = 123456L, page = config.pages[0])
        )
        val presetsJson = DashboardConfigJsonSerializer.customPresetsToJson(presets)
        val restoredPresets = DashboardConfigJsonSerializer.customPresetsFromJson(presetsJson)
        assertEquals(1, restoredPresets.size)
        assertEquals("قالبي الرياضي", restoredPresets[0].name)
        assertEquals("cp1", restoredPresets[0].id)

        // Legacy v1.4 JSON missing v1.5 fields parses with safe defaults
        val legacyJson = """{"activePageId":"p1","globalSettings":{"gridSpacingDp":8},"pages":[{"id":"p1","title":"Old","widgets":[{"id":"w1","sensorId":"rpm","style":{}}]}]}"""
        val parsedLegacy = DashboardConfigJsonSerializer.fromJson(legacyJson)
        assertNotNull(parsedLegacy)
        assertEquals(GaugeSmoothnessPreset.BALANCED, parsedLegacy!!.globalSettings.gaugeSmoothness)
        assertEquals(8, parsedLegacy.globalSettings.safeMarginHorizontalDp)
        assertEquals(6, parsedLegacy.globalSettings.safeMarginVerticalDp)
        assertFalse(parsedLegacy.globalSettings.globalDynamicColorMorphing)
    }
}
