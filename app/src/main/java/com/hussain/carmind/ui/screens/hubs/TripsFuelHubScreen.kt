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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.driving.DrivingStyleScreen
import com.hussain.carmind.ui.screens.fuel.FuelStatsScreen
import com.hussain.carmind.ui.screens.trips.TripsScreen
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.TripsFuelTab
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography

/**
 * Unified "الرحلات والوقود" hub consolidating:
 * - سجل الرحلات (Trips log & GPS replay map entry)
 * - كفاءة الوقود (Instant & historical consumption)
 * - أسلوب القيادة (Safe & Eco scoring + advice)
 */
@Composable
fun TripsFuelHubScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeVehicleName = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName }
    val simulatedTripsCount = remember(uiState.tripsState.trips) {
        uiState.tripsState.trips.count { it.isSimulated }
    }
    var showClearSimulatedConfirm by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "الرحلات والوقود",
            subtitleArabic = "$activeVehicleName • السجل • الكفاءة • الأسلوب",
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "مركز الرحلات والوقود",
            helpExplanationArabic = "يجمع سجل الرحلات المحفوظة مع خرائط GPS، وإحصائيات استهلاك الوقود وتكلفته، وتقييم أسلوب القيادة للأمان والاقتصاد في شاشة واحدة منظمة.",
            helpTipArabic = "بدّل بين التبويبات العلوية لاستعراض الرحلات التفصيلية أو تحليل الكفاءة وأسلوب القيادة.",
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = "مشاركة تقرير الرحلات كنص (Share)",
                    icon = CarMindIcons.Share,
                    tint = CarColors.Cyan,
                    enabled = uiState.tripsState.trips.isNotEmpty(),
                    onClick = {
                        dismiss()
                        val text = AndroidShareHelper.formatTripsSummaryReport(
                            trips = uiState.tripsState.trips,
                            vehicleName = activeVehicleName,
                            filterLabel = "الكل"
                        )
                        AndroidShareHelper.shareText(
                            context = context,
                            subject = "تقرير رحلات $activeVehicleName",
                            text = text
                        )
                    }
                )
                if (uiState.isMockMode || simulatedTripsCount > 0) {
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    CarOverflowMenuItem(
                        title = "مسح رحلات المحاكاة فقط (${CarBidi.formatInt(simulatedTripsCount)})",
                        icon = CarMindIcons.Delete,
                        tint = CarColors.Crimson,
                        enabled = simulatedTripsCount > 0,
                        onClick = {
                            dismiss()
                            showClearSimulatedConfirm = true
                        }
                    )
                }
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
                TripsFuelTab.entries.forEach { tab ->
                    val selected = tab == uiState.selectedTripsFuelTab
                    val icon = when (tab) {
                        TripsFuelTab.TRIPS -> CarMindIcons.RouteTrip
                        TripsFuelTab.FUEL_STATS -> CarMindIcons.Fuel
                        TripsFuelTab.DRIVING_STYLE -> CarMindIcons.Car
                    }
                    val accent = when (tab) {
                        TripsFuelTab.TRIPS -> CarColors.Emerald
                        TripsFuelTab.FUEL_STATS -> CarColors.Amber
                        TripsFuelTab.DRIVING_STYLE -> CarColors.Cyan
                    }
                    Surface(
                        onClick = {
                            onAction(CarMindAction.SelectTripsFuelTab(tab, navigateToHub = false))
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
                                text = tab.titleArabic,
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

        when (uiState.selectedTripsFuelTab) {
            TripsFuelTab.TRIPS -> TripsScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            TripsFuelTab.FUEL_STATS -> FuelStatsScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            TripsFuelTab.DRIVING_STYLE -> DrivingStyleScreen(
                uiState = uiState,
                onAction = onAction,
                embeddedInHub = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }

    if (showClearSimulatedConfirm) {
        RtlDialogShell(
            titleArabic = "مسح رحلات المحاكاة",
            subtitleArabic = "سيتم حذف الرحلات التجريبية فقط والإبقاء على رحلاتك الحقيقية",
            onDismiss = { showClearSimulatedConfirm = false },
            maxWidthDp = 420,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = { showClearSimulatedConfirm = false },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            showClearSimulatedConfirm = false
                            onAction(CarMindAction.DeleteSimulatedTrips)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.OnDanger
                        )
                    ) {
                        Text("مسح التجريبية", maxLines = 1, softWrap = false)
                    }
                }
            }
        ) {
            Text(
                text = "عدد رحلات المحاكاة الحالية: ${CarBidi.formatInt(simulatedTripsCount)}. هل تريد متابعة الحذف؟",
                style = Typography.bodyLarge,
                color = CarColors.TextPrimary
            )
        }
    }
}
