package com.hussain.carmind

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.ui.screens.dashboard.AdvancedWidgetEditorDialog
import com.hussain.carmind.ui.screens.dashboard.WidgetQuickEditBottomSheet
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarMindTheme
import com.hussain.carmind.ui.theme.CarThemeCatalog
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LandscapeWidgetEditorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun restoreOrientation() {
        composeRule.runOnUiThread {
            composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    @Test
    fun landscape_quick_edit_to_advanced_editor_opens_all_tabs_and_saves_without_crash() {
        composeRule.runOnUiThread {
            composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }

        val coolantWidget = WidgetConfig(
            id = "w_coolant_semi",
            sensorId = SensorCatalog.ID_COOLANT,
            customTitle = "حرارة التبريد",
            style = WidgetStyle(
                displayStyle = WidgetDisplayStyle.WIDE_SEMI_ARC,
                minValue = 20f,
                maxValue = 130f,
                showScaleNumbers = true
            )
        )
        val page = DashboardPage(
            id = "p_land",
            title = "اختبار أفقي",
            widgets = listOf(coolantWidget)
        )
        val config = DashboardConfig(activePageId = page.id, pages = listOf(page))

        var savedWidget: WidgetConfig? = null

        composeRule.setContent {
            var quickEditTarget by remember { mutableStateOf<WidgetConfig?>(config.pages.first().widgets.first()) }
            var pendingEditorTarget by remember { mutableStateOf<WidgetConfig?>(null) }
            var editorTarget by remember { mutableStateOf<WidgetConfig?>(null) }

            LaunchedEffect(quickEditTarget, pendingEditorTarget) {
                if (quickEditTarget == null && pendingEditorTarget != null) {
                    yield()
                    editorTarget = pendingEditorTarget
                    pendingEditorTarget = null
                }
            }

            CarMindTheme(palette = CarThemeCatalog.DefaultPalette) {
                quickEditTarget?.let { target ->
                    WidgetQuickEditBottomSheet(
                        widget = target,
                        page = page,
                        rawValue = 90f,
                        stats = null,
                        rawHistory = listOf(82f, 86f, 90f),
                        isConnected = true,
                        pingMs = 14,
                        onDismiss = { quickEditTarget = null },
                        onSaveWidget = {},
                        onApplyToWholePage = {},
                        onOpenAdvancedEditor = { updated ->
                            quickEditTarget = null
                            pendingEditorTarget = updated
                        },
                        onChangeSensor = {},
                        onStartMoveOrSwap = {},
                        onDeleteWidget = {}
                    )
                }

                editorTarget?.let { target ->
                    AdvancedWidgetEditorDialog(
                        initialWidget = target,
                        rawValues = mapOf(SensorCatalog.ID_COOLANT to 90f),
                        rawHistoryBySensor = mapOf(SensorCatalog.ID_COOLANT to listOf(82f, 86f, 90f)),
                        statsMap = emptyMap(),
                        isConnected = true,
                        onDismiss = { editorTarget = null },
                        onSave = { updated ->
                            savedWidget = updated
                            editorTarget = null
                        },
                        onCopyStyle = { _, _, _ -> },
                        onResetStats = {},
                        onPreviewTone = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Tap "متقدم" inside Quick Edit BottomSheet while in Landscape
        composeRule.onNodeWithText("متقدم").assertIsDisplayed().performClick()

        // Wait for clean ModalBottomSheet -> AdvancedWidgetEditorDialog transition
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithText("محرر العداد").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("محرر العداد").assertIsDisplayed()

        // Cycle through all 4 tabs
        val tabs = listOf("البيانات والقيم", "الألوان والتدرج", "المؤشر والنصوص", "التنبيهات والصوت")
        tabs.forEach { tab ->
            composeRule.onNodeWithText(tab).performClick()
            composeRule.waitForIdle()
        }

        // Return to "المؤشر والنصوص", open Value accordion, toggle Bold/Italic/Hidden/Center
        composeRule.onNodeWithText("المؤشر والنصوص").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تنسيق القيمة الرقمية (Value)").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("عريض Bold").performScrollTo().performClick()
        composeRule.onNodeWithText("مائل Italic").performScrollTo().performClick()
        composeRule.onNodeWithText("مخفي").performScrollTo().performClick()
        composeRule.onNodeWithText("وسط").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Save
        composeRule.onAllNodesWithText("حفظ").onFirst().performClick()
        composeRule.waitForIdle()
        assertTrue("Expected widget to be saved after Landscape Advanced Editor flow", savedWidget != null)
        assertTrue("Expected isItalic to be toggled on", savedWidget?.style?.valueStyle?.isItalic == true)
    }
}
