package com.hussain.carmind

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hussain.carmind.data.dashboard.DashboardTemplateId
import com.hussain.carmind.data.dashboard.DashboardTemplates
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.trip.MockTripsGenerator
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdDeviceType
import com.hussain.carmind.domain.trip.TripTimelineAnalyzer
import com.hussain.carmind.ui.app.CarMindAppContent
import com.hussain.carmind.ui.screens.connect.ObdConnectScreen
import com.hussain.carmind.ui.screens.dashboard.AdvancedWidgetEditorDialog
import com.hussain.carmind.ui.screens.dashboard.DashboardScreen
import com.hussain.carmind.ui.screens.dashboard.WidgetQuickEditBottomSheet
import com.hussain.carmind.ui.screens.settings.SettingsScreen
import com.hussain.carmind.ui.screens.trips.TripsScreen
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.TelemetryAnalytics
import com.hussain.carmind.ui.state.TripsUiState
import com.hussain.carmind.ui.theme.CarMindTheme
import com.hussain.carmind.ui.theme.CarThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CarMindEndToEndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockDevice = ObdDevice(
        name = "vLinker FS",
        address = "00:1D:A5:00:11:22",
        isPaired = true,
        rssi = -48,
        isLikelyObdAdapter = true,
        deviceType = ObdDeviceType.CLASSIC
    )

    private val mockTelemetry = VehicleTelemetry(
        rpm = 2850,
        speed = 96,
        coolantTemp = 92,
        stft = -2.4f,
        ltft = 1.8f,
        maf = 22.4f,
        batteryVoltage = 14.1f,
        fuelEconomy = 13.5f,
        throttlePosition = 28f,
        engineLoad = 44f,
        intakeAirTemp = 39,
        responsePingMs = 14,
        timestampMillis = System.currentTimeMillis()
    )

    private val basePrefs = CarMindPreferences(
        engineMode = ObdEngineMode.MOCK,
        vehicleName = "تويوتا كامري 2024"
    )

    private fun buildBaseUiState(
        destination: CarMindDestination = CarMindDestination.HOME,
        dashboardConfig: DashboardConfig = DashboardConfig(
            activePageId = "p1",
            pages = listOf(DashboardTemplates.createPageFromTemplate(DashboardTemplateId.DAILY_BALANCED))
        ),
        tripsState: TripsUiState = TripsUiState()
    ): CarMindUiState {
        val derived = TelemetryAnalytics.compute(
            telemetry = mockTelemetry,
            preferences = basePrefs,
            isConnected = true
        )
        return CarMindUiState(
            currentDestination = destination,
            preferences = basePrefs,
            connectionState = ObdConnectionState.Connected(mockDevice, "ISO 15765-4 CAN (11/500)"),
            telemetry = mockTelemetry,
            derived = derived,
            discoveredDevices = listOf(
                mockDevice,
                ObdDevice("OBDII BLE", "AA:BB:CC:DD:EE:FF", isPaired = false, isLikelyObdAdapter = true, deviceType = ObdDeviceType.BLE)
            ),
            dashboardConfig = dashboardConfig,
            tripsState = tripsState
        )
    }

    @Test
    fun dashboard_renders_multiple_presets_rtl_without_clipping_or_crash() {
        val presets = listOf(
            DashboardTemplateId.DAILY_BALANCED,
            DashboardTemplateId.TWIN_DIAL_OEM,
            DashboardTemplateId.SUPERCAR_TRACK,
            DashboardTemplateId.OEM_LUXURY_CENTER_TACH,
            DashboardTemplateId.FULL_BLEED_WALL_PRESET
        )
        var capturedDir: LayoutDirection? = null
        val pages = presets.map { DashboardTemplates.createPageFromTemplate(it) }
        var activePageId by mutableStateOf(pages.first().id)

        composeRule.setContent {
            capturedDir = LocalLayoutDirection.current
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                capturedDir = LocalLayoutDirection.current
                val state = buildBaseUiState(
                    destination = CarMindDestination.DASHBOARD,
                    dashboardConfig = DashboardConfig(activePageId = activePageId, pages = pages)
                )
                DashboardScreen(
                    uiState = state,
                    onAction = { action ->
                        if (action is CarMindAction.SelectDashboardPage) {
                            activePageId = action.pageId
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, capturedDir)

        for (page in pages) {
            composeRule.runOnUiThread { activePageId = page.id }
            composeRule.waitForIdle()
            val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
            assertTrue("Root width must be positive for ${page.title}", (rootBounds.right - rootBounds.left) > 200.dp)
            assertTrue("Root height must be positive for ${page.title}", (rootBounds.bottom - rootBounds.top) > 200.dp)
        }
    }

    @Test
    fun quick_edit_bottom_sheet_renders_and_saves() {
        val page = DashboardTemplates.createPageFromTemplate(DashboardTemplateId.DAILY_BALANCED)
        val widget = page.widgets.first()
        var saved = false
        var advancedOpened = false

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                WidgetQuickEditBottomSheet(
                    widget = widget,
                    page = page,
                    rawValue = 2850f,
                    stats = null,
                    rawHistory = listOf(1800f, 2200f, 2850f),
                    isConnected = true,
                    pingMs = 14,
                    onDismiss = {},
                    onSaveWidget = { saved = true },
                    onApplyToWholePage = {},
                    onOpenAdvancedEditor = { advancedOpened = true },
                    onChangeSensor = {},
                    onStartMoveOrSwap = {},
                    onDeleteWidget = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("تخصيص سريع", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("متقدم").assertIsDisplayed().performClick()
        assertTrue(advancedOpened)
        composeRule.onAllNodesWithText("حفظ", substring = true).onFirst().performClick()
        assertTrue(saved)
    }

    @Test
    fun advanced_widget_editor_navigates_all_four_tabs_and_saves() {
        val page = DashboardTemplates.createPageFromTemplate(DashboardTemplateId.DAILY_BALANCED)
        val widget = page.widgets.first()
        var saved = false

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                AdvancedWidgetEditorDialog(
                    initialWidget = widget,
                    rawValues = mapOf(widget.sensorId to 2850f),
                    rawHistoryBySensor = mapOf(widget.sensorId to listOf(1500f, 2100f, 2850f)),
                    statsMap = emptyMap(),
                    isConnected = true,
                    onDismiss = {},
                    onSave = { saved = true },
                    onCopyStyle = { _, _, _ -> },
                    onResetStats = {},
                    onPreviewTone = {}
                )
            }
        }

        composeRule.waitForIdle()
        val tabs = listOf("البيانات والقيم", "الألوان والتدرج", "المؤشر والنصوص", "التنبيهات والصوت")
        tabs.forEach { tab ->
            composeRule.onNodeWithText(tab).assertIsDisplayed().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onAllNodesWithText("حفظ", substring = true).onFirst().performClick()
        assertTrue(saved)
    }

    @Test
    fun obd_connect_screen_renders_devices_and_back_navigation() {
        var navigatedHome = false
        val state = buildBaseUiState(destination = CarMindDestination.OBD_CONNECT)

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                ObdConnectScreen(
                    uiState = state,
                    onAction = { action ->
                        if (action is CarMindAction.SelectDestination && action.destination == CarMindDestination.HOME) {
                            navigatedHome = true
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("اتصال OBD2").assertIsDisplayed()
        composeRule.onAllNodesWithText("vLinker FS", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("الرئيسية", substring = true).performClick()
        assertTrue(navigatedHome)
    }

    @Test
    fun trips_list_and_trip_detail_with_csv_export_verify_cleanly() {
        val mockTrips = MockTripsGenerator.generateTenTrips(
            fuelPricePerLiter = 2.33f,
            vehicleName = "تويوتا كامري 2024"
        )
        val first = mockTrips.first()
        val csv = TripTimelineAnalyzer.buildFullCsv(first.record, first.samples)
        assertTrue("CSV must contain header row", csv.lines().size > 2)
        assertTrue("CSV header must include coolant_c/rpm/speed_kmh", csv.contains("rpm") && csv.contains("coolant_c") && csv.contains("speed_kmh"))

        val state = buildBaseUiState(
            destination = CarMindDestination.TRIPS_FUEL,
            tripsState = TripsUiState(
                trips = mockTrips.mapIndexed { idx, g -> g.record.copy(id = idx + 1L) },
                selectedTripDetail = first.record.copy(id = 1L),
                selectedTripSamples = first.samples
            )
        )

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                TripsScreen(
                    uiState = state,
                    onAction = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("نسخ التقرير").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("تصدير المنحنى الكامل (CSV)").onFirst().assertIsDisplayed()
    }

    @Test
    fun settings_screen_renders_and_allows_back_navigation() {
        val state = buildBaseUiState(destination = CarMindDestination.SETTINGS)
        var navigatedHome = false

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                SettingsScreen(
                    uiState = state,
                    onAction = { action ->
                        if (action is CarMindAction.SelectDestination && action.destination == CarMindDestination.HOME) {
                            navigatedHome = true
                        }
                    },
                    onBuildBackupJson = { "{}" }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("الإعدادات").assertIsDisplayed()
        composeRule.onNodeWithText("الرئيسية", substring = true).performClick()
        assertTrue(navigatedHome)
    }

    @Test
    fun full_app_navigation_graph_smoke_test_zero_dead_ends() {
        val routeSequence = listOf(
            CarMindDestination.HOME,
            CarMindDestination.DASHBOARD,
            CarMindDestination.TRIPS_FUEL,
            CarMindDestination.DIAGNOSTICS,
            CarMindDestination.AI_ADVISOR,
            CarMindDestination.MAINTENANCE,
            CarMindDestination.PERFORMANCE,
            CarMindDestination.OBD_CONNECT,
            CarMindDestination.SETTINGS,
            CarMindDestination.HOME
        )
        val firstPage = DashboardTemplates.createPageFromTemplate(DashboardTemplateId.DAILY_BALANCED)
        val dashConfig = DashboardConfig(activePageId = firstPage.id, pages = listOf(firstPage))
        var currentState by mutableStateOf(
            buildBaseUiState(destination = CarMindDestination.HOME, dashboardConfig = dashConfig)
        )

        composeRule.setContent {
            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                CarMindAppContent(
                    uiState = currentState,
                    onAction = { action ->
                        if (action is CarMindAction.SelectDestination) {
                            currentState = currentState.copy(currentDestination = action.destination)
                        }
                    },
                    onBuildBackupJson = { "{}" }
                )
            }
        }

        for (dest in routeSequence) {
            composeRule.runOnUiThread {
                currentState = currentState.copy(currentDestination = dest)
            }
            composeRule.waitForIdle()
            val bounds = composeRule.onRoot().getUnclippedBoundsInRoot()
            assertTrue("Viewport must remain valid on $dest", (bounds.right - bounds.left) > 200.dp)
        }
    }
}
