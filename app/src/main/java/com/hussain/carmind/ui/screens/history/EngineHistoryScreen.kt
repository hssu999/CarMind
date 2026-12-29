package com.hussain.carmind.ui.screens.history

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.diagnostics.DriftSeverity
import com.hussain.carmind.domain.diagnostics.SmartDriftReport
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarDateRangePickerDialog
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.EngineHistoryFilter
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.abs

private data class EngineTrendAssessment(
    val status: TripHealthStatus,
    val headline: String,
    val notes: List<String>
)

/**
 * Historical Engine Inspection Screen:
 * - Time filters: أسبوع / شهر / 3 شهور / 6 شهور / الكل
 * - Auto trend diagnostic summary detecting gradual coolant or fuel-trim drift
 * - Compose Canvas historical trend charts across trips for:
 *   1) Coolant Temp
 *   2) Intake Air Temp (IAT)
 *   3) MAF Airflow
 *   4) Engine Load
 *   5) Fuel Trims (STFT & LTFT dual-series with Zero Line and ±10% safe zone highlighted)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineHistoryScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    var selectedFilter by rememberSaveable { mutableStateOf(EngineHistoryFilter.THREE_MONTHS) }
    var customStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }

    val customRange = remember(customStartMs, customEndMs) {
        val start = customStartMs
        val end = customEndMs
        if (start != null && end != null) start to end else null
    }

    val chronologicalTrips = remember(uiState.tripsState.trips, selectedFilter, customRange) {
        val base = if (selectedFilter == EngineHistoryFilter.CUSTOM) {
            TripUiHelpers.filterTripsByCustomRange(uiState.tripsState.trips, customRange)
        } else {
            TripUiHelpers.filterTripsByDays(uiState.tripsState.trips, selectedFilter.daysBack)
        }
        base.sortedBy { it.startTimeMs }
    }

    val coolantThreshold = uiState.preferences.coolantAlertThresholdC
    val trendAssessment = remember(chronologicalTrips, coolantThreshold) {
        analyzeEngineTrend(chronologicalTrips, coolantThreshold)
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
                titleArabic = "فحص المحرك",
                subtitleArabic = "تتبّع تطور الحرارة والهواء وتصحيح الوقود عبر الرحلات",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "فحص المحرك",
                helpExplanationArabic = "تظهر بعض مشاكل المحرك تدريجياً مثل ضعف دورة التبريد أو اتساخ حساس MAF أو بداية تسريب هواء يرفع LTFT قبل أن يضيء مصباح الأعطال.\n\nتجمع هذه الشاشة متوسطات وقمم كل رحلة عبر الزمن مع تنبيه تلقائي لأي انحراف غير طبيعي، وإبراز خط الصفر ونطاق الأمان (±10%) لتصحيح الوقود.",
                helpTipArabic = "كلما سجّلت رحلات أكثر زادت دقة المراقبة التاريخية لحرارة المحرك وكفاءة الاحتراق."
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "history_filters") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                EngineHistoryFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    val labelText = if (filter == EngineHistoryFilter.CUSTOM && selected && customRange != null) {
                        TripUiHelpers.formatDateRangeLabel(customRange)
                    } else {
                        filter.titleArabic
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (filter == EngineHistoryFilter.CUSTOM) {
                                showDateRangePicker = true
                            } else {
                                selectedFilter = filter
                            }
                        },
                        modifier = Modifier.heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = if (filter == EngineHistoryFilter.CUSTOM) {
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
                            selectedContainerColor = CarColors.CyanContainer,
                            selectedLabelColor = CarColors.Cyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CarColors.Border,
                            selectedBorderColor = CarColors.Cyan
                        )
                    )
                }
            }
        }

        item(key = "history_smart_drift") {
            SmartDriftAlertBanner(drift = uiState.batch3.smartDriftReport)
        }

        item(key = "history_assessment") {
            EngineTrendSummaryCard(assessment = trendAssessment, tripCount = chronologicalTrips.size)
        }

        if (chronologicalTrips.isEmpty()) {
            item(key = "history_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.ShieldCheck,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "لا توجد رحلات في هذه الفترة الزمنية",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "سجّل رحلات أو ولّد رحلات تجريبية من «سجل الرحلات» لعرض المنحنيات التاريخية.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            item(key = "history_coolant") {
                SingleMetricHistoryChartCard(
                    titleArabic = "حرارة سائل التبريد (${CarBidi.isolateLtr("Coolant")})",
                    unit = "°C",
                    trips = chronologicalTrips,
                    primaryValues = chronologicalTrips.map { it.avgCoolantC },
                    secondaryPeakValues = chronologicalTrips.map { it.maxCoolantC.toFloat() },
                    secondaryLabel = "أقصى قمة",
                    primaryLabel = "المتوسط",
                    primaryColor = CarColors.Amber,
                    secondaryColor = CarColors.Crimson,
                    minFloor = 65f,
                    maxCeil = 115f,
                    warningThreshold = coolantThreshold.toFloat(),
                    warningLabel = "حد الخطر ${coolantThreshold}°C"
                )
            }

            item(key = "history_fuel_trim") {
                FuelTrimHistoryChartCard(trips = chronologicalTrips)
            }

            item(key = "history_iat") {
                SingleMetricHistoryChartCard(
                    titleArabic = "حرارة هواء السحب (${CarBidi.isolateLtr("IAT")})",
                    unit = "°C",
                    trips = chronologicalTrips,
                    primaryValues = chronologicalTrips.map { it.avgIatC },
                    secondaryPeakValues = chronologicalTrips.map { it.maxIatC.toFloat() },
                    secondaryLabel = "أقصى قمة",
                    primaryLabel = "المتوسط",
                    primaryColor = if (CarColors.IsLight) Color(0xFFEA580C) else Color(0xFFFF6D00),
                    secondaryColor = CarColors.Crimson,
                    minFloor = 15f,
                    maxCeil = 75f,
                    warningThreshold = 60f,
                    warningLabel = "حرارة سحب مرتفعة 60°C"
                )
            }

            item(key = "history_maf") {
                SingleMetricHistoryChartCard(
                    titleArabic = "تدفق كتلة الهواء (${CarBidi.isolateLtr("MAF")})",
                    unit = "g/s",
                    trips = chronologicalTrips,
                    primaryValues = chronologicalTrips.map { it.avgMafGs },
                    secondaryPeakValues = chronologicalTrips.map { it.maxMafGs },
                    secondaryLabel = "أقصى تدفق",
                    primaryLabel = "المتوسط",
                    primaryColor = CarColors.Cyan,
                    secondaryColor = CarColors.Emerald,
                    minFloor = 0f,
                    maxCeil = 60f,
                    warningThreshold = null,
                    warningLabel = null
                )
            }

            item(key = "history_load") {
                SingleMetricHistoryChartCard(
                    titleArabic = "حمل المحرك (${CarBidi.isolateLtr("Engine Load")})",
                    unit = "%",
                    trips = chronologicalTrips,
                    primaryValues = chronologicalTrips.map { it.avgEngineLoad },
                    secondaryPeakValues = chronologicalTrips.map { it.maxEngineLoad },
                    secondaryLabel = "أقصى حمل",
                    primaryLabel = "المتوسط",
                    primaryColor = if (CarColors.IsLight) Color(0xFF7C3AED) else Color(0xFFC084FC),
                    secondaryColor = CarColors.Amber,
                    minFloor = 0f,
                    maxCeil = 100f,
                    warningThreshold = null,
                    warningLabel = null
                )
            }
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
                selectedFilter = EngineHistoryFilter.CUSTOM
                showDateRangePicker = false
            }
        )
    }
}

@Composable
private fun SmartDriftAlertBanner(drift: SmartDriftReport) {
    when {
        !drift.hasEnoughData -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.ShieldCheck,
                        contentDescription = null,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "البصمة الذكية المتأقلمة (قيد المعايرة)",
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "تُجمع الآن بصمة سيارتك التاريخية (${CarBidi.formatInt(drift.recentCount)}/10 رحلات مكتملة لتفعيل المقارنة المتأقلمة بحرارة الجو IAT).",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }
        }

        drift.alerts.isEmpty() -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CarColors.EmeraldContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.CheckCircle,
                        contentDescription = null,
                        tint = CarColors.Emerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "بصمة السيارة مستقرة ومطابقة للمعتاد",
                            style = Typography.titleSmall,
                            color = CarColors.Emerald
                        )
                        Text(
                            text = "تمت مقارنة آخر ${CarBidi.formatInt(drift.recentCount)} رحلات مع متوسط ${CarBidi.formatInt(drift.baselineCount)} رحلة سابقة بعد احتساب فارق حرارة السحب (${CarBidi.isolateLtr("${drift.recentAvgIatC.toInt()}°C")} مقابل ${CarBidi.isolateLtr("${drift.baselineAvgIatC.toInt()}°C")}).",
                            style = Typography.labelSmall,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            }
        }

        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                drift.alerts.forEach { alert ->
                    val isSevere = alert.severity == DriftSeverity.ALERT
                    val accent = if (isSevere) CarColors.Crimson else CarColors.Amber
                    val bg = if (isSevere) CarColors.CrimsonContainer.copy(alpha = 0.65f) else CarColors.AmberContainer.copy(alpha = 0.65f)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = bg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, accent)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = CarMindIcons.Warning,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "انحراف عن طبيعة سيارتك • ${alert.metricTitleArabic}",
                                        style = Typography.titleSmall,
                                        color = accent
                                    )
                                }
                            }
                            Text(
                                text = alert.messageArabic,
                                style = Typography.bodyMedium,
                                color = CarColors.TextPrimary
                            )
                            Text(
                                text = "المعتاد التاريخي (${CarBidi.formatInt(drift.baselineCount)} رحلة): ${alert.baselineText}  ⬅️  آخر ${CarBidi.formatInt(drift.recentCount)} رحلات: ${alert.recentText}",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineTrendSummaryCard(
    assessment: EngineTrendAssessment,
    tripCount: Int
) {
    val (statusLabel, accent, container) = TripUiHelpers.healthVisuals(assessment.status)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = container.copy(alpha = 0.6f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (assessment.status == TripHealthStatus.HEALTHY) {
                            CarMindIcons.ShieldCheck
                        } else {
                            CarMindIcons.Warning
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = assessment.headline,
                        style = Typography.titleSmall,
                        color = accent
                    )
                }
                Surface(
                    color = CarColors.Background.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$statusLabel • ${CarBidi.formatInt(tripCount)} رحلة",
                        style = Typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            assessment.notes.forEach { note ->
                Text(
                    text = "• $note",
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleMetricHistoryChartCard(
    titleArabic: String,
    unit: String,
    trips: List<TripRecord>,
    primaryValues: List<Float>,
    secondaryPeakValues: List<Float>,
    primaryLabel: String,
    secondaryLabel: String,
    primaryColor: Color,
    secondaryColor: Color,
    minFloor: Float,
    maxCeil: Float,
    warningThreshold: Float?,
    warningLabel: String?
) {
    val obsMin = minOf(
        primaryValues.minOrNull() ?: minFloor,
        secondaryPeakValues.minOrNull() ?: minFloor,
        minFloor
    )
    val obsMax = maxOf(
        primaryValues.maxOrNull() ?: maxCeil,
        secondaryPeakValues.maxOrNull() ?: maxCeil,
        warningThreshold ?: maxCeil
    )
    val rangeMax = (obsMax * 1.08f).coerceAtLeast(obsMin + 10f)
    val rangeMin = obsMin
    val span = (rangeMax - rangeMin).coerceAtLeast(1f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val latestAvg = primaryValues.lastOrNull() ?: 0f
    val latestPeak = secondaryPeakValues.lastOrNull() ?: 0f
    val overallAvg = if (primaryValues.isNotEmpty()) primaryValues.average().toFloat() else 0f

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = titleArabic, style = Typography.titleSmall, color = CarColors.TextPrimary)
                Text(
                    text = "آخر رحلة: ${CarBidi.formatDecimal(latestAvg, 1)} (قمة ${CarBidi.formatDecimal(latestPeak, 1)}) ${CarBidi.isolateLtr(unit)}",
                    style = CarTypography.NumericSmall,
                    color = primaryColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.height(140.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(CarBidi.formatDecimal(rangeMax, 0), style = Typography.labelSmall, color = CarColors.TextMuted)
                    Text(CarBidi.formatDecimal((rangeMax + rangeMin) * 0.5f, 0), style = Typography.labelSmall, color = CarColors.TextMuted)
                    Text(CarBidi.formatDecimal(rangeMin, 0), style = Typography.labelSmall, color = CarColors.TextMuted)
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarColors.Background)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 10.dp.toPx()
                    val padX = 8.dp.toPx()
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

                    if (warningThreshold != null) {
                        val wy = padY + plotH * (1f - ((warningThreshold - rangeMin) / span).coerceIn(0f, 1f))
                        drawLine(
                            color = CarColors.Crimson.copy(alpha = 0.75f),
                            start = Offset(0f, wy),
                            end = Offset(w, wy),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    drawSeriesLineAndDots(
                        values = secondaryPeakValues,
                        minVal = rangeMin,
                        span = span,
                        padX = padX,
                        padY = padY,
                        plotW = plotW,
                        plotH = plotH,
                        color = secondaryColor.copy(alpha = 0.75f),
                        strokeWidthPx = 1.8.dp.toPx(),
                        fillGradient = false
                    )
                    drawSeriesLineAndDots(
                        values = primaryValues,
                        minVal = rangeMin,
                        span = span,
                        padX = padX,
                        padY = padY,
                        plotW = plotW,
                        plotH = plotH,
                        color = primaryColor,
                        strokeWidthPx = 2.6.dp.toPx(),
                        fillGradient = true
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color = primaryColor, text = "$primaryLabel (${CarBidi.formatDecimal(overallAvg, 1)})")
                    LegendDot(color = secondaryColor, text = secondaryLabel)
                    if (warningLabel != null) {
                        LegendDot(color = CarColors.Crimson, text = warningLabel)
                    }
                }
                Text(
                    text = "${TripUiHelpers.formatShortDate(trips.first().startTimeMs)} → ${TripUiHelpers.formatShortDate(trips.last().startTimeMs)}",
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelTrimHistoryChartCard(trips: List<TripRecord>) {
    val stftValues = remember(trips) { trips.map { it.avgStft } }
    val ltftValues = remember(trips) { trips.map { it.avgLtft } }

    val maxAbs = remember(stftValues, ltftValues) {
        val peak = maxOf(
            stftValues.maxOfOrNull { abs(it) } ?: 0f,
            ltftValues.maxOfOrNull { abs(it) } ?: 0f,
            12f
        )
        (peak + 3f).coerceIn(15f, 25f)
    }
    val minVal = -maxAbs
    val span = maxAbs * 2f
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val latestStft = stftValues.lastOrNull() ?: 0f
    val latestLtft = ltftValues.lastOrNull() ?: 0f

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تصحيح الوقود (${CarBidi.isolateLtr("STFT")} & ${CarBidi.isolateLtr("LTFT")})",
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "${CarBidi.isolateLtr("LTFT")}: ${CarBidi.formatSignedDecimal(latestLtft, 1, "%")} • ${CarBidi.isolateLtr("STFT")}: ${CarBidi.formatSignedDecimal(latestStft, 1, "%")}",
                    style = CarTypography.NumericSmall,
                    color = if (abs(latestLtft) > 10f) CarColors.Crimson else if (abs(latestLtft) > 6.5f) CarColors.Amber else CarColors.Cyan
                )
            }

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
                    Text(CarBidi.formatSignedDecimal(maxAbs, 0, "%"), style = Typography.labelSmall, color = CarColors.TextMuted)
                    Text(CarBidi.isolateLtr("0%"), style = Typography.labelSmall, color = CarColors.Emerald)
                    Text(CarBidi.formatSignedDecimal(-maxAbs, 0, "%"), style = Typography.labelSmall, color = CarColors.TextMuted)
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
                    val padY = 10.dp.toPx()
                    val padX = 8.dp.toPx()
                    val plotH = (h - padY * 2f).coerceAtLeast(4f)
                    val plotW = (w - padX * 2f).coerceAtLeast(4f)

                    // Highlighted ±10% Safe Band
                    val topSafeY = padY + plotH * (1f - ((10f - minVal) / span).coerceIn(0f, 1f))
                    val botSafeY = padY + plotH * (1f - ((-10f - minVal) / span).coerceIn(0f, 1f))
                    drawRect(
                        color = CarColors.Emerald.copy(alpha = 0.12f),
                        topLeft = Offset(0f, topSafeY),
                        size = Size(w, (botSafeY - topSafeY).coerceAtLeast(1f))
                    )
                    // ±10% safe boundary dashed lines
                    drawLine(
                        color = CarColors.Emerald.copy(alpha = 0.5f),
                        start = Offset(0f, topSafeY),
                        end = Offset(w, topSafeY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = CarColors.Emerald.copy(alpha = 0.5f),
                        start = Offset(0f, botSafeY),
                        end = Offset(w, botSafeY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )

                    // Zero Line (0%) highlighted
                    val zeroY = padY + plotH * 0.5f
                    drawLine(
                        color = CarColors.TextSecondary.copy(alpha = 0.75f),
                        start = Offset(0f, zeroY),
                        end = Offset(w, zeroY),
                        strokeWidth = 1.6.dp.toPx()
                    )

                    drawSeriesLineAndDots(
                        values = stftValues,
                        minVal = minVal,
                        span = span,
                        padX = padX,
                        padY = padY,
                        plotW = plotW,
                        plotH = plotH,
                        color = CarColors.Cyan,
                        strokeWidthPx = 2.0.dp.toPx(),
                        fillGradient = false
                    )
                    drawSeriesLineAndDots(
                        values = ltftValues,
                        minVal = minVal,
                        span = span,
                        padX = padX,
                        padY = padY,
                        plotW = plotW,
                        plotH = plotH,
                        color = CarColors.Amber,
                        strokeWidthPx = 2.8.dp.toPx(),
                        fillGradient = false
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LegendDot(color = CarColors.Amber, text = "LTFT طويل المدى")
                LegendDot(color = CarColors.Cyan, text = "STFT قصير المدى")
                LegendDot(color = CarColors.Emerald, text = "نطاق الأمان (${CarBidi.isolateLtr("±10%")})")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = text, style = Typography.labelSmall, color = CarColors.TextSecondary)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSeriesLineAndDots(
    values: List<Float>,
    minVal: Float,
    span: Float,
    padX: Float,
    padY: Float,
    plotW: Float,
    plotH: Float,
    color: Color,
    strokeWidthPx: Float,
    fillGradient: Boolean
) {
    if (values.isEmpty()) return
    val path = Path()
    val fillPath = Path()
    val coords = ArrayList<Offset>(values.size)

    values.forEachIndexed { idx, v ->
        val x = if (values.size == 1) {
            padX + plotW * 0.5f
        } else {
            padX + (idx.toFloat() / (values.size - 1).toFloat()) * plotW
        }
        val y = padY + plotH * (1f - ((v - minVal) / span).coerceIn(0f, 1f))
        coords.add(Offset(x, y))
        if (idx == 0) {
            path.moveTo(x, y)
            fillPath.moveTo(x, padY + plotH)
            fillPath.lineTo(x, y)
        } else {
            path.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
    }

    if (fillGradient && coords.size >= 2) {
        fillPath.lineTo(coords.last().x, padY + plotH)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.25f), Color.Transparent),
                startY = padY,
                endY = padY + plotH
            )
        )
    }

    if (coords.size >= 2) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    coords.forEach { pt ->
        drawCircle(color = color, radius = 3.5.dp.toPx(), center = pt)
    }
}

private fun analyzeEngineTrend(
    chronological: List<TripRecord>,
    coolantCriticalThresholdC: Int = 103
): EngineTrendAssessment {
    if (chronological.isEmpty()) {
        return EngineTrendAssessment(
            status = TripHealthStatus.HEALTHY,
            headline = "بانتظار رحلات للفحص",
            notes = listOf("سيتم تحليل اتجاه الحرارة والهواء وتصحيح الوقود بمجرد حفظ أول رحلة.")
        )
    }

    val notes = ArrayList<String>(4)
    var hasWarning = false
    var hasWatch = false

    val maxCoolantObserved = chronological.maxOf { it.maxCoolantC }
    val recentSlice = chronological.takeLast(minOf(3, chronological.size))
    val earlierSlice = chronological.dropLast(recentSlice.size)

    if (maxCoolantObserved >= coolantCriticalThresholdC) {
        hasWarning = true
        notes.add("تم رصد قمة حرارة تبريد حرجة (${CarBidi.isolateLtr("${maxCoolantObserved}°C")} ≥ ${CarBidi.isolateLtr("${coolantCriticalThresholdC}°C")}) — يُنصح بفحص مستوى سائل التبريد والمراوح.")
    } else if (earlierSlice.isNotEmpty()) {
        val recentAvgCoolant = recentSlice.map { it.avgCoolantC }.average()
        val earlierAvgCoolant = earlierSlice.map { it.avgCoolantC }.average()
        if (recentAvgCoolant - earlierAvgCoolant >= 4.0) {
            hasWatch = true
            val delta = CarBidi.isolateLtr("+${CarBidi.formatDecimal((recentAvgCoolant - earlierAvgCoolant).toFloat(), 1)}°C")
            notes.add("ارتفاع تدريجي في متوسط حرارة التبريد بمقدار $delta في الرحلات الأخيرة.")
        }
    }

    val maxLtftAbs = chronological.maxOf { abs(it.avgLtft) }
    val recentLtftAvg = recentSlice.map { abs(it.avgLtft) }.average().toFloat()
    if (maxLtftAbs >= 12f || recentLtftAvg >= 11f) {
        hasWarning = true
        notes.add("انحراف حاد في تصحيح الوقود LTFT (وصل إلى ${CarBidi.isolateLtr("${CarBidi.formatDecimal(maxLtftAbs, 1)}%")}) — قد يشير لتسريب هواء أو ضعف ضخ وقود.")
    } else if (maxLtftAbs >= 6.5f || recentLtftAvg >= 6.0f) {
        hasWatch = true
        notes.add("ارتفاع ملحوظ في تصحيح الوقود LTFT (${CarBidi.isolateLtr("${CarBidi.formatDecimal(maxLtftAbs, 1)}%")}) يستدعي المتابعة الدورية.")
    }

    val maxIatObserved = chronological.maxOf { it.maxIatC }
    if (maxIatObserved >= 60) {
        hasWatch = true
        notes.add("سُجلت حرارة هواء سحب عالية (${CarBidi.isolateLtr("${maxIatObserved}°C")}) مما يقلل كثافة الأكسجين وقت الحر.")
    }

    val status = when {
        hasWarning -> TripHealthStatus.WARNING
        hasWatch -> TripHealthStatus.WATCH
        else -> TripHealthStatus.HEALTHY
    }

    if (notes.isEmpty()) {
        notes.add("حرارة التبريد وهواء السحب وتصحيح الوقود (STFT/LTFT) مستقرة ضمن النطاق الطبيعي عبر جميع الرحلات.")
    }

    val headline = when (status) {
        TripHealthStatus.WARNING -> "تنبيه تاريخي: مؤشر غير طبيعي في المحرك"
        TripHealthStatus.WATCH -> "ملاحظة متابعة: تغيّر تدريجي يستحق الانتباه"
        TripHealthStatus.HEALTHY -> "صحة المحرك التاريخية ممتازة ومستقرة"
    }

    return EngineTrendAssessment(status = status, headline = headline, notes = notes)
}
