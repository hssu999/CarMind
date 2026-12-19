package com.hussain.carmind.ui.screens.hubs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.charts.LiveChartsScreen
import com.hussain.carmind.ui.screens.diagnostics.CustomPidsTerminalScreen
import com.hussain.carmind.ui.screens.diagnostics.GuidedDiagnosticLabScreen
import com.hussain.carmind.ui.screens.dtc.DtcScreen
import com.hussain.carmind.ui.screens.history.EngineHistoryScreen
import com.hussain.carmind.ui.screens.monitor.LiveMonitorScreen
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DiagnosticsTab
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography

/**
 * Unified "مركز التشخيص" hub consolidating:
 * - الأعطال DTC (Mode 03 / 07 / 0A / 04 & Freeze Frame)
 * - المراقب المباشر (Full catalog search, pins & live telemetry badges)
 * - المؤشرات (Interactive synchronized charts)
 * - فحص المحرك (Historical engine & fuel trim evolution)
 */
@Composable
fun DiagnosticsHubScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeVehicleName = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "مركز التشخيص",
            subtitleArabic = "$activeVehicleName • فحص الأعطال والحساسات والمؤشرات",
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "مركز التشخيص الشامل",
            helpExplanationArabic = "يجمع قراءة ومسح أكواد الأعطال (DTC)، والمراقب المباشر للحساسات مع بيان المدعوم وغير المدعوم، والرسوم البيانية الحية، وسجل صحة المحرك التاريخي.",
            helpTipArabic = "في المراقب المباشر والمؤشرات، تظهر الحساسات غير المدعومة في كمبيوتر سيارتك بوضوح بنص «غير مدعوم» بدلاً من أصفار مضللة.",
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = "مشاركة تقرير الأعطال كنص (Share)",
                    icon = CarMindIcons.Share,
                    tint = CarColors.Cyan,
                    onClick = {
                        dismiss()
                        val reportText = AndroidShareHelper.formatDtcReport(
                            scanResult = uiState.dtcState.lastScanResult,
                            vehicleName = activeVehicleName
                        )
                        AndroidShareHelper.shareText(
                            context = context,
                            subject = "تقرير أعطال OBD2 — $activeVehicleName",
                            text = reportText
                        )
                    }
                )
            }
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CarColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CarColors.Border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiagnosticsTab.entries.forEach { tab ->
                    val selected = tab == uiState.selectedDiagnosticsTab
                    val icon = when (tab) {
                        DiagnosticsTab.DTC -> CarMindIcons.DtcFaults
                        DiagnosticsTab.GUIDED_LAB -> CarMindIcons.PlaySimulator
                        DiagnosticsTab.ENGINE_HISTORY -> CarMindIcons.ShieldCheck
                        DiagnosticsTab.MONITOR -> CarMindIcons.Monitor
                        DiagnosticsTab.CHARTS -> CarMindIcons.Charts
                        DiagnosticsTab.CUSTOM_PIDS -> CarMindIcons.Tune
                    }
                    val accent = when (tab) {
                        DiagnosticsTab.DTC -> CarColors.Crimson
                        DiagnosticsTab.GUIDED_LAB -> CarColors.Cyan
                        DiagnosticsTab.ENGINE_HISTORY -> CarColors.Amber
                        DiagnosticsTab.MONITOR -> CarColors.Cyan
                        DiagnosticsTab.CHARTS -> CarColors.Emerald
                        DiagnosticsTab.CUSTOM_PIDS -> CarColors.Emerald
                    }
                    val badgeCount = if (tab == DiagnosticsTab.DTC) {
                        uiState.dtcState.lastScanResult?.activeFaultCount ?: 0
                    } else 0

                    Surface(
                        onClick = {
                            onAction(CarMindAction.SelectDiagnosticsTab(tab, navigateToHub = false))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.65f) else CarColors.BorderSubtle.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accent else CarColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (badgeCount > 0) {
                                    "${tab.titleArabic} ($badgeCount)"
                                } else {
                                    tab.titleArabic
                                },
                                style = Typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) accent else CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        when (uiState.selectedDiagnosticsTab) {
            DiagnosticsTab.DTC -> DtcScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            DiagnosticsTab.GUIDED_LAB -> GuidedDiagnosticLabScreen(
                uiState = uiState,
                onAction = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            DiagnosticsTab.ENGINE_HISTORY -> EngineHistoryScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            DiagnosticsTab.MONITOR -> LiveMonitorScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            DiagnosticsTab.CHARTS -> LiveChartsScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            DiagnosticsTab.CUSTOM_PIDS -> CustomPidsTerminalScreen(
                uiState = uiState,
                onAction = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}
