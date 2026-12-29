package com.hussain.carmind.ui.screens.fuel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.preferences.SpeedDistanceSource
import com.hussain.carmind.domain.fuel.FuelTankCalculator
import com.hussain.carmind.domain.fuel.TankStatusSummary
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarDateRangePickerDialog
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.dashboard.carOutlinedFieldColors
import kotlin.math.roundToInt
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.TripTimeFilter
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

private enum class FuelBarMetric(val titleArabic: String) {
    ECONOMY("كفاءة الوقود (km/L)"),
    COST("التكلفة (ر.س)")
}

/**
 * Fuel Economy & Consumption Statistics Screen:
 * 1. Live Current Trip telemetry section (instant km/L, avg km/L, L/h, DFCO badge, liters, SAR, idle waste)
 * 2. Historical statistics with Day/Week/Month/All filters + Compose Canvas Bar Chart
 * 3. DFCO fuel cut-off & Speed/Distance source (ECU default) configuration
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelStatsScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    var selectedFilter by rememberSaveable { mutableStateOf(TripTimeFilter.MONTH) }
    var barMetric by rememberSaveable { mutableStateOf(FuelBarMetric.ECONOMY) }
    var customStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }
    var showFillupDialog by rememberSaveable { mutableStateOf(false) }
    var showTankCapacityDialog by rememberSaveable { mutableStateOf(false) }

    val customRange = remember(customStartMs, customEndMs) {
        val start = customStartMs
        val end = customEndMs
        if (start != null && end != null) start to end else null
    }

    val filteredTrips = remember(uiState.tripsState.trips, selectedFilter, customRange) {
        if (selectedFilter == TripTimeFilter.CUSTOM) {
            TripUiHelpers.filterTripsByCustomRange(uiState.tripsState.trips, customRange)
        } else {
            val days = when (selectedFilter) {
                TripTimeFilter.TODAY -> 0
                TripTimeFilter.WEEK -> 7
                TripTimeFilter.MONTH -> 30
                TripTimeFilter.ALL -> null
                TripTimeFilter.CUSTOM -> null
            }
            TripUiHelpers.filterTripsByDays(uiState.tripsState.trips, days)
        }
    }

    val totalLiters = remember(filteredTrips) {
        filteredTrips.sumOf { it.totalFuelLiters.toDouble() }.toFloat()
    }
    val totalCostSar = remember(filteredTrips) {
        filteredTrips.sumOf { it.fuelCostSar.toDouble() }.toFloat()
    }
    val totalIdleLiters = remember(filteredTrips) {
        filteredTrips.sumOf { it.idleFuelLiters.toDouble() }.toFloat()
    }
    val totalDistKm = remember(filteredTrips) {
        filteredTrips.sumOf { it.distanceKm.toDouble() }.toFloat()
    }
    val avgEconomy = remember(totalDistKm, totalLiters) {
        if (totalLiters > 0.05f && totalDistKm > 0.1f) (totalDistKm / totalLiters).coerceIn(0f, 45f) else 0f
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (embeddedInHub) Modifier
                else Modifier
                    .background(CarColors.Background)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!embeddedInHub) {
            SubScreenTopBar(
                titleArabic = "الوقود",
                subtitleArabic = "الصرفية اللحظية • وقود الخمول • السجل التاريخي بالريال",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "كفاءة وإحصائيات الوقود",
                helpExplanationArabic = "يحسب التطبيق استهلاك الوقود بدقة من تدفق الهواء (MAF) ونسبة الاحتراق القياسية (14.7:1)، كما يرصد كمية البنزين الضائعة أثناء الوقوف والمحرك يعمل (الخمول).\n\nميزة قطع الوقود (DFCO): عندما ترفع قدمك عن البنزين على سرعة عالية (> 20 كم/س)، يقطع كمبيوتر السيارة ضخ البنزين مؤقتاً ليصبح الصرف 0.0 L/h.",
                helpTipArabic = "لأدق تكلفة بالريال، تأكد من ضبط سعر اللتر وسعة المحرك وطريقة حساب MAF من شاشة الإعدادات."
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fuel_live_section") {
            LiveFuelSectionCard(uiState = uiState)
        }

        item(key = "fuel_tank_calculator") {
            SmartFuelTankCard(
                uiState = uiState,
                onAction = onAction,
                onOpenFillupDialog = { showFillupDialog = true },
                onOpenCapacityDialog = { showTankCapacityDialog = true }
            )
        }

        item(key = "fuel_history_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "الإحصائيات التاريخية للوقود",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TripTimeFilter.entries.forEach { filter ->
                        val selected = filter == selectedFilter
                        val labelText = if (filter == TripTimeFilter.CUSTOM && selected && customRange != null) {
                            TripUiHelpers.formatDateRangeLabel(customRange)
                        } else {
                            filter.titleArabic
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (filter == TripTimeFilter.CUSTOM) {
                                    showDateRangePicker = true
                                } else {
                                    selectedFilter = filter
                                }
                            },
                            modifier = Modifier.heightIn(min = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = if (filter == TripTimeFilter.CUSTOM) {
                                {
                                    Icon(
                                        imageVector = CarMindIcons.Calendar,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(labelText, style = Typography.labelLarge, maxLines = 1, softWrap = false)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.Surface,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.EmeraldContainer,
                                selectedLabelColor = CarColors.Emerald
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CarColors.Border,
                                selectedBorderColor = CarColors.Emerald
                            )
                        )
                    }
                }
            }
        }

        item(key = "fuel_history_summary") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FuelStatBox(
                        label = "متوسط الكفاءة",
                        value = if (avgEconomy > 0.1f) CarBidi.formatDecimal(avgEconomy, 1) else CarBidi.isolateLtr("--"),
                        unit = "km/L",
                        accent = CarColors.Emerald,
                        modifier = Modifier.weight(1f)
                    )
                    FuelStatBox(
                        label = "إجمالي اللترات",
                        value = CarBidi.formatDecimal(totalLiters, 1),
                        unit = "L",
                        accent = CarColors.Cyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FuelStatBox(
                        label = "التكلفة الإجمالية",
                        value = CarBidi.formatDecimal(totalCostSar, 1),
                        unit = "ر.س",
                        accent = CarColors.Amber,
                        modifier = Modifier.weight(1f)
                    )
                    FuelStatBox(
                        label = "ضائع بالخمول",
                        value = CarBidi.formatDecimal(totalIdleLiters, 1),
                        unit = "L",
                        accent = CarColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "fuel_bar_chart") {
            FuelEvolutionBarChartCard(
                trips = filteredTrips,
                metric = barMetric,
                onSelectMetric = { barMetric = it }
            )
        }

        item(key = "fuel_settings_card") {
            FuelCalculationSettingsCard(
                uiState = uiState,
                onAction = onAction
            )
        }
    }
    }

    if (showDateRangePicker) {
        CarDateRangePickerDialog(
            initialStartMs = customStartMs,
            initialEndMs = customEndMs,
            onDismiss = { showDateRangePicker = false },
            onConfirmRange = { startMs, endMs ->
                customStartMs = startMs
                customEndMs = endMs
                selectedFilter = TripTimeFilter.CUSTOM
                showDateRangePicker = false
            }
        )
    }

    if (showFillupDialog) {
        FuelFillupLogDialog(
            tankStatus = uiState.batch3.fuelTank.tankStatus,
            fuelPricePerLiter = uiState.activeVehicle.fuelPricePerLiter,
            onDismiss = { showFillupDialog = false },
            onSubmit = { liters, costSar, fullTank ->
                onAction(CarMindAction.LogFuelFillup(liters, costSar, fullTank))
                showFillupDialog = false
            }
        )
    }

    if (showTankCapacityDialog) {
        TankCapacityEditDialog(
            currentCapacity = uiState.activeVehicle.tankCapacityLiters,
            onDismiss = { showTankCapacityDialog = false },
            onSave = { cap ->
                onAction(CarMindAction.UpdateActiveVehicleTankCapacity(cap))
                showTankCapacityDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartFuelTankCard(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onOpenFillupDialog: () -> Unit,
    onOpenCapacityDialog: () -> Unit
) {
    val tankUi = uiState.batch3.fuelTank
    val tank = tankUi.tankStatus
    val fillups = tankUi.fillups
    val barColor = when {
        tank.remainingPercent >= 35f -> CarColors.Emerald
        tank.remainingPercent >= 18f -> CarColors.Amber
        else -> CarColors.Crimson
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "حاسبة التانكي ومعايرة الاستهلاك",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "سعة التانكي: ${CarBidi.isolateLtr("${tank.tankCapacityLiters.roundToInt()} L")}",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }
                OutlinedButton(
                    onClick = onOpenCapacityDialog,
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("تعديل السعة", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }

            LinearProgressIndicator(
                progress = { (tank.remainingPercent / 100f).coerceIn(0f, 1f) },
                color = barColor,
                trackColor = CarColors.GaugeTrack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "المتبقي التقديري: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(tank.estimatedRemainingLiters, 1)} L (${tank.remainingPercent.roundToInt()}%)")}",
                    style = CarTypography.NumericSmall,
                    color = barColor
                )
                Text(
                    text = "المدى المتوقع: ${CarBidi.isolateLtr("~${tank.estimatedRangeKm.roundToInt()} km")}",
                    style = CarTypography.NumericSmall,
                    color = CarColors.Cyan
                )
            }

            tank.pendingCalibrationFillup?.let { calFill ->
                Surface(
                    onClick = { onAction(CarMindAction.ApplySuggestedFuelCalibration(calFill.suggestedFactor)) },
                    color = CarColors.AmberContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Amber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "تم رصد فرق ${CarBidi.isolateLtr("${CarBidi.formatDecimal(tank.calibrationDiffPercent, 1)}%")} بين المضخة وحساب التطبيق",
                            style = Typography.titleSmall,
                            color = CarColors.Amber
                        )
                        Text(
                            text = "اضغط هنا لمعايرة معامل الوقود تلقائياً إلى ${CarBidi.isolateLtr(CarBidi.formatDecimal(calFill.suggestedFactor, 3))} لزيادة الدقة.",
                            style = Typography.labelSmall,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            }

            Button(
                onClick = onOpenFillupDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarColors.Emerald,
                    contentColor = CarColors.OnEmerald
                )
            ) {
                Icon(imageVector = CarMindIcons.Fuel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("فلّلت بنزين ⛽", style = Typography.labelLarge, maxLines = 1, softWrap = false)
            }

            if (fillups.isNotEmpty()) {
                fillups.take(4).forEach { fill ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${TripUiHelpers.formatTimestamp(fill.timestampMs)} • ${CarBidi.isolateLtr("${CarBidi.formatDecimal(fill.pumpLiters, 1)} L")} (${if (fill.fullTankFlag) "فل" else "جزئي"})",
                                style = Typography.labelMedium,
                                color = CarColors.TextPrimary
                            )
                            Text(
                                text = "حساب التطبيق: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(fill.appEstimatedLiters, 1)} L")} • ${CarBidi.formatDecimal(fill.costSar, 0)} ر.س",
                                style = Typography.labelSmall,
                                color = CarColors.TextMuted
                            )
                        }
                        IconButton(onClick = { onAction(CarMindAction.DeleteFuelFillup(fill.id)) }) {
                            Icon(imageVector = CarMindIcons.Delete, contentDescription = "حذف", tint = CarColors.Crimson, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelFillupLogDialog(
    tankStatus: TankStatusSummary,
    fuelPricePerLiter: Float,
    onDismiss: () -> Unit,
    onSubmit: (Float, Float, Boolean) -> Unit
) {
    var litersText by rememberSaveable { mutableStateOf("") }
    var costText by rememberSaveable { mutableStateOf("") }
    var isFullTank by rememberSaveable { mutableStateOf(true) }

    val parsedLiters = litersText.toFloatOrNull() ?: 0f
    val estCost = (parsedLiters * fuelPricePerLiter).let { if (it > 0f) it.roundToInt().toString() else "" }

    RtlDialogShell(
        titleArabic = "تسجيل تعبئة بنزين ⛽",
        subtitleArabic = "تقدير الاستهلاك منذ آخر تعبئة: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(tankStatus.litersUsedSinceLastFillup, 1)} L")}",
        onDismiss = onDismiss,
        maxWidthDp = 440,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val finalCost = costText.toFloatOrNull() ?: (parsedLiters * fuelPricePerLiter)
                        onSubmit(parsedLiters, finalCost, isFullTank)
                    },
                    enabled = parsedLiters > 0.5f,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Emerald,
                        contentColor = CarColors.OnEmerald
                    )
                ) {
                    Text("حفظ التعبئة", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = litersText,
                onValueChange = {
                    litersText = it
                    val l = it.toFloatOrNull()
                    if (l != null && costText.isBlank()) {
                        costText = (l * fuelPricePerLiter).roundToInt().toString()
                    }
                },
                label = { Text("كمية المضخة (لتر)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = carOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = costText,
                onValueChange = { costText = it },
                label = { Text("المبلغ المدفوع (ر.س)") },
                placeholder = { if (estCost.isNotEmpty()) Text(estCost) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = carOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تعبئة فل كامل (يعاير الدقة ويصفر العداد)", style = Typography.bodyMedium, color = CarColors.TextPrimary)
                Switch(
                    checked = isFullTank,
                    onCheckedChange = { isFullTank = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = CarColors.OnEmerald, checkedTrackColor = CarColors.Emerald)
                )
            }
        }
    }
}

@Composable
private fun TankCapacityEditDialog(
    currentCapacity: Float,
    onDismiss: () -> Unit,
    onSave: (Float) -> Unit
) {
    var capText by rememberSaveable { mutableStateOf(currentCapacity.roundToInt().toString()) }
    val parsed = capText.toFloatOrNull()

    RtlDialogShell(
        titleArabic = "سعة خزان الوقود",
        subtitleArabic = "تُحفظ لكل سيارة لاحتساب المتبقي والمدى",
        onDismiss = onDismiss,
        maxWidthDp = 380,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { parsed?.let(onSave) },
                    enabled = parsed != null && parsed in 20f..160f,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CarColors.Cyan, contentColor = CarColors.OnAccent)
                ) {
                    Text("حفظ", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        OutlinedTextField(
            value = capText,
            onValueChange = { capText = it },
            label = { Text("السعة باللتر (20–160)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = carOutlinedFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveFuelSectionCard(uiState: CarMindUiState) {
    val liveTrip = uiState.tripsState.liveTripState
    val derived = uiState.derived
    val isConnected = uiState.isConnected
    val isDfco = isConnected && liveTrip.isDfcoActive

    val instantEconStr = when {
        !isConnected -> CarBidi.isolateLtr("--")
        isDfco -> CarBidi.isolateLtr("50.0+")
        derived.fuelEconomyKmPerL > 0.1f -> CarBidi.formatDecimal(derived.fuelEconomyKmPerL, 1)
        else -> CarBidi.isolateLtr("0.0")
    }
    val instantFlow = if (!isConnected) 0f else if (isDfco) 0f else derived.fuelFlowLitersPerHour
    val idleWasteCost = liveTrip.idleFuelLiters * uiState.preferences.fuelPricePerLiter

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Fuel,
                        contentDescription = null,
                        tint = CarColors.Emerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "الرحلة الحالية لحظياً",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                }

                Surface(
                    color = when {
                        isDfco -> CarColors.CyanContainer
                        liveTrip.phase == TripRecorderPhase.RECORDING -> CarColors.EmeraldContainer
                        else -> CarColors.SurfaceElevated
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isDfco -> CarColors.Cyan
                            liveTrip.phase == TripRecorderPhase.RECORDING -> CarColors.Emerald
                            else -> CarColors.BorderSubtle
                        }
                    )
                ) {
                    Text(
                        text = when {
                            isDfco -> "قطع وقود نشط DFCO ✓"
                            liveTrip.phase == TripRecorderPhase.RECORDING -> "تسجيل الرحلة نشط"
                            else -> "في انتظار الانطلاق"
                        },
                        style = Typography.labelSmall,
                        color = when {
                            isDfco -> CarColors.Cyan
                            liveTrip.phase == TripRecorderPhase.RECORDING -> CarColors.Emerald
                            else -> CarColors.TextMuted
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FuelStatBox(
                    label = "الكفاءة اللحظية",
                    value = instantEconStr,
                    unit = "km/L",
                    accent = CarColors.Emerald,
                    modifier = Modifier.weight(1f)
                )
                FuelStatBox(
                    label = "متوسط الرحلة",
                    value = if (liveTrip.avgFuelEconomyKmPerL > 0.1f) {
                        CarBidi.formatDecimal(liveTrip.avgFuelEconomyKmPerL, 1)
                    } else {
                        CarBidi.isolateLtr("--")
                    },
                    unit = "km/L",
                    accent = CarColors.Cyan,
                    modifier = Modifier.weight(1f)
                )
                FuelStatBox(
                    label = "معدل الضخ",
                    value = if (isConnected) CarBidi.formatDecimal(instantFlow, 2) else CarBidi.isolateLtr("--"),
                    unit = "L/h",
                    accent = if (isDfco) CarColors.Cyan else CarColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FuelStatBox(
                    label = "المستهلك بالرحلة",
                    value = CarBidi.formatDecimal(liveTrip.totalFuelLiters, 2),
                    unit = "L",
                    accent = CarColors.Cyan,
                    modifier = Modifier.weight(1f)
                )
                FuelStatBox(
                    label = "التكلفة الحالية",
                    value = CarBidi.formatDecimal(liveTrip.fuelCostSar, 2),
                    unit = "ر.س",
                    accent = CarColors.Amber,
                    modifier = Modifier.weight(1f)
                )
                FuelStatBox(
                    label = "وقود الخمول",
                    value = CarBidi.formatDecimal(liveTrip.idleFuelLiters, 2),
                    unit = "L (${CarBidi.formatDecimal(idleWasteCost, 1)} ر.س)",
                    accent = CarColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FuelStatBox(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Background,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = CarTypography.NumericLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = unit,
                style = Typography.labelSmall,
                color = CarColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelEvolutionBarChartCard(
    trips: List<TripRecord>,
    metric: FuelBarMetric,
    onSelectMetric: (FuelBarMetric) -> Unit
) {
    val chronological = remember(trips) {
        trips.sortedBy { it.startTimeMs }.takeLast(14)
    }
    val values = remember(chronological, metric) {
        chronological.map { trip ->
            when (metric) {
                FuelBarMetric.ECONOMY -> trip.avgFuelEconomyKmPerL
                FuelBarMetric.COST -> trip.fuelCostSar
            }
        }
    }
    val maxVal = remember(values, metric) {
        val rawMax = values.maxOrNull() ?: 0f
        if (metric == FuelBarMetric.ECONOMY) rawMax.coerceAtLeast(16f) * 1.15f else rawMax.coerceAtLeast(10f) * 1.15f
    }
    val avgVal = remember(values) {
        if (values.isEmpty()) 0f else values.average().toFloat()
    }
    val barColor = if (metric == FuelBarMetric.ECONOMY) CarColors.Emerald else CarColors.Amber
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تطور كفاءة الوقود والتكلفة عبر الرحلات",
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FuelBarMetric.entries.forEach { m ->
                        val selected = m == metric
                        Surface(
                            onClick = { onSelectMetric(m) },
                            modifier = Modifier.heightIn(min = 40.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) barColor.copy(alpha = 0.2f) else CarColors.SurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) barColor else CarColors.BorderSubtle)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = m.titleArabic,
                                    style = Typography.labelSmall,
                                    color = if (selected) barColor else CarColors.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            if (chronological.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarColors.Background),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد رحلات لعرض الرسم البياني في هذه الفترة",
                        style = Typography.bodyMedium,
                        color = CarColors.TextMuted
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.height(155.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(CarBidi.formatDecimal(maxVal, 1), style = Typography.labelSmall, color = CarColors.TextMuted)
                        Text(CarBidi.formatDecimal(maxVal * 0.5f, 1), style = Typography.labelSmall, color = CarColors.TextMuted)
                        Text(CarBidi.formatInt(0), style = Typography.labelSmall, color = CarColors.TextMuted)
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(155.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CarColors.Background)
                    ) {
                        val w = size.width
                        val h = size.height
                        val padY = 12.dp.toPx()
                        val padX = 10.dp.toPx()
                        val plotH = (h - padY * 2f).coerceAtLeast(4f)
                        val plotW = (w - padX * 2f).coerceAtLeast(4f)

                        for (f in floatArrayOf(0f, 0.5f, 1f)) {
                            val y = padY + plotH * f
                            drawLine(
                                color = CarColors.BorderSubtle,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Average reference dashed line
                        if (avgVal > 0f && maxVal > 0f) {
                            val avgY = padY + plotH * (1f - (avgVal / maxVal).coerceIn(0f, 1f))
                            drawLine(
                                color = CarColors.Cyan.copy(alpha = 0.7f),
                                start = Offset(0f, avgY),
                                end = Offset(w, avgY),
                                strokeWidth = 1.4.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        val slotW = plotW / chronological.size.coerceAtLeast(1)
                        val barW = (slotW * 0.58f).coerceIn(8.dp.toPx(), 28.dp.toPx())
                        values.forEachIndexed { idx, v ->
                            val frac = (v / maxVal).coerceIn(0f, 1f)
                            val barH = (plotH * frac).coerceAtLeast(3.dp.toPx())
                            val x = padX + slotW * idx + (slotW - barW) * 0.5f
                            val y = padY + plotH - barH
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = TripUiHelpers.formatShortDate(chronological.first().startTimeMs),
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                    Text(
                        text = "خط المتوسط: ${CarBidi.formatDecimal(avgVal, 1)} ${if (metric == FuelBarMetric.ECONOMY) CarBidi.isolateLtr("km/L") else "ر.س"}",
                        style = Typography.labelSmall,
                        color = CarColors.Cyan
                    )
                    Text(
                        text = TripUiHelpers.formatShortDate(chronological.last().startTimeMs),
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun FuelCalculationSettingsCard(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit
) {
    val prefs = uiState.preferences

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "إعدادات حساب الوقود والمسافة",
                style = Typography.titleSmall,
                color = CarColors.TextPrimary
            )

            Surface(
                onClick = { onAction(CarMindAction.UpdateDfcoDetection(!prefs.dfcoDetectionEnabled)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(14.dp),
                color = CarColors.Background,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اكتشاف قطع الوقود التلقائي (${CarBidi.isolateLtr("DFCO")})",
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "يحتسب الصرفية 0.0 L/h عند رفع القدم أثناء النزول أو التباطؤ.",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = prefs.dfcoDetectionEnabled,
                        onCheckedChange = { onAction(CarMindAction.UpdateDfcoDetection(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnEmerald,
                            checkedTrackColor = CarColors.Emerald
                        )
                    )
                }
            }

            Text(
                text = "مصدر السرعة والمسافة (ECU افتراضياً)",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary
            )

            SpeedDistanceSource.entries.forEach { source ->
                val selected = prefs.speedDistanceSource == source
                Surface(
                    onClick = { onAction(CarMindAction.UpdateSpeedDistanceSource(source)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.Background,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.titleArabic,
                                style = Typography.titleSmall,
                                color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                            )
                            Text(
                                text = source.subtitleArabic,
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = CarMindIcons.CheckCircle,
                                contentDescription = null,
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
