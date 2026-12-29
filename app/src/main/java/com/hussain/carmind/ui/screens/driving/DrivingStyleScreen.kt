package com.hussain.carmind.ui.screens.driving

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.trip.DrivingScoreCalculator
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarDateRangePickerDialog
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DrivingStyleFilter
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

/**
 * Driving Style Analytics Screen:
 * - Two Canvas circular gauges for Safe Driving (0-100) & Eco Driving (0-100)
 * - Filter chips: آخر رحلة / أسبوع / شهر / الكل
 * - Detailed behavioral counters (harsh accel, harsh brake, overspeed, high RPM, idle ratio)
 * - Personalized Arabic advice derived directly from user's recorded trips
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrivingStyleScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    var selectedFilter by rememberSaveable { mutableStateOf(DrivingStyleFilter.MONTH) }
    var customStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }

    val customRange = remember(customStartMs, customEndMs) {
        val start = customStartMs
        val end = customEndMs
        if (start != null && end != null) start to end else null
    }

    val filteredTrips = remember(uiState.tripsState.trips, selectedFilter, customRange) {
        if (selectedFilter == DrivingStyleFilter.CUSTOM) {
            TripUiHelpers.filterTripsByCustomRange(uiState.tripsState.trips, customRange)
        } else {
            TripUiHelpers.filterTripsByDays(uiState.tripsState.trips, selectedFilter.daysBack)
        }
    }

    val safeScore = remember(filteredTrips) {
        if (filteredTrips.isEmpty()) 0 else filteredTrips.map { it.safeScore }.average().roundToInt()
    }
    val ecoScore = remember(filteredTrips) {
        if (filteredTrips.isEmpty()) 0 else filteredTrips.map { it.ecoScore }.average().roundToInt()
    }
    val harshAccel = remember(filteredTrips) { filteredTrips.sumOf { it.harshAccelCount } }
    val harshBrake = remember(filteredTrips) { filteredTrips.sumOf { it.harshBrakeCount } }
    val overspeedCount = remember(filteredTrips) { filteredTrips.sumOf { it.overspeedCount } }
    val overspeedSec = remember(filteredTrips) { filteredTrips.sumOf { it.overspeedSeconds } }
    val highRpmSec = remember(filteredTrips) { filteredTrips.sumOf { it.highRpmSeconds } }
    val totalDurSec = remember(filteredTrips) { filteredTrips.sumOf { it.durationSeconds }.coerceAtLeast(1) }
    val totalIdleSec = remember(filteredTrips) { filteredTrips.sumOf { it.idleSeconds } }
    val idlePercent = remember(totalIdleSec, totalDurSec, filteredTrips) {
        if (filteredTrips.isEmpty()) 0 else ((totalIdleSec.toFloat() / totalDurSec.toFloat()) * 100f).roundToInt()
    }
    val adviceList = remember(filteredTrips, uiState.preferences.overspeedThresholdKmh) {
        DrivingScoreCalculator.generateAdvice(filteredTrips, uiState.preferences.overspeedThresholdKmh)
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
                titleArabic = "أسلوب القيادة",
                subtitleArabic = "تقييم الأمان والاقتصاد من ${CarBidi.isolateLtr("0")} إلى ${CarBidi.isolateLtr("100")} • نصائح ذكية",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "تقييم أسلوب القيادة",
                helpExplanationArabic = "يحسب التطبيق درجتين من 100 لكل رحلة:\n• القيادة الآمنة: تتأثر بالفرملة المفاجئة، التسارع العنيف، وتجاوز حد السرعة.\n• القيادة الاقتصادية: تتأثر بنسبة الخمول (الوقوف والمحرك شغال)، الدورات العالية (RPM > 4500)، والتسارع الحاد.",
                helpTipArabic = "لتحسين التقييم ورفع كفاءة البنزين، استخدم التسارع المتدرج واترك مسافة أمان تقلل الكبح المفاجئ."
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "driving_filters") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                DrivingStyleFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    val labelText = if (filter == DrivingStyleFilter.CUSTOM && selected && customRange != null) {
                        TripUiHelpers.formatDateRangeLabel(customRange)
                    } else {
                        filter.titleArabic
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (filter == DrivingStyleFilter.CUSTOM) {
                                showDateRangePicker = true
                            } else {
                                selectedFilter = filter
                            }
                        },
                        modifier = Modifier.heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = if (filter == DrivingStyleFilter.CUSTOM) {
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
                            selectedContainerColor = CarColors.AmberContainer,
                            selectedLabelColor = CarColors.Amber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CarColors.Border,
                            selectedBorderColor = CarColors.Amber
                        )
                    )
                }
            }
        }

        item(key = "driving_gauges") {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackVertical = maxWidth < 360.dp
                if (stackVertical) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScoreCircularGaugeCard(
                            title = "القيادة الآمنة",
                            subtitle = "الأمان والالتزام",
                            score = safeScore,
                            hasData = filteredTrips.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ScoreCircularGaugeCard(
                            title = "القيادة الاقتصادية",
                            subtitle = "توفير الوقود والسلاسة",
                            score = ecoScore,
                            hasData = filteredTrips.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ScoreCircularGaugeCard(
                            title = "القيادة الآمنة",
                            subtitle = "الأمان والالتزام",
                            score = safeScore,
                            hasData = filteredTrips.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                        ScoreCircularGaugeCard(
                            title = "القيادة الاقتصادية",
                            subtitle = "توفير الوقود والسلاسة",
                            score = ecoScore,
                            hasData = filteredTrips.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "driving_counters") {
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
                        text = "تفصيل المؤشرات السلوكية (${CarBidi.formatInt(filteredTrips.size)} رحلة)",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BehaviorCounterTile(
                            label = "تسارع مفاجئ",
                            value = "${CarBidi.formatInt(harshAccel)} مرة",
                            accent = if (harshAccel > filteredTrips.size * 2) CarColors.Amber else CarColors.Cyan,
                            modifier = Modifier.weight(1f)
                        )
                        BehaviorCounterTile(
                            label = "فرملة حادة",
                            value = "${CarBidi.formatInt(harshBrake)} مرة",
                            accent = if (harshBrake > filteredTrips.size * 2) CarColors.Crimson else CarColors.Emerald,
                            modifier = Modifier.weight(1f)
                        )
                        BehaviorCounterTile(
                            label = "السرعة الزائدة",
                            value = "${CarBidi.formatInt(overspeedCount)} (${TripUiHelpers.formatDurationArabic(overspeedSec)})",
                            accent = if (overspeedSec > 60) CarColors.Crimson else CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BehaviorCounterTile(
                            label = "دورات عالية (>4500 RPM)",
                            value = TripUiHelpers.formatDurationArabic(highRpmSec),
                            accent = if (highRpmSec > 45) CarColors.Amber else CarColors.Emerald,
                            modifier = Modifier.weight(1f)
                        )
                        BehaviorCounterTile(
                            label = "نسبة الخمول والوقوف",
                            value = "${CarBidi.formatInt(idlePercent)}% (${TripUiHelpers.formatDurationArabic(totalIdleSec)})",
                            accent = if (idlePercent >= 28) CarColors.Amber else CarColors.Cyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "driving_advice") {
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
                        text = "نصائح عملية مبنية على قيادتك",
                        style = Typography.titleSmall,
                        color = CarColors.Cyan
                    )

                    adviceList.forEach { tip ->
                        val accent = if (tip.isPositive) CarColors.Emerald else CarColors.Amber
                        val container = if (tip.isPositive) CarColors.EmeraldContainer else CarColors.AmberContainer
                        Surface(
                            color = container.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (tip.isPositive) CarMindIcons.CheckCircle else CarMindIcons.Warning,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = tip.titleArabic,
                                        style = Typography.titleSmall,
                                        color = accent
                                    )
                                    Text(
                                        text = tip.descriptionArabic,
                                        style = Typography.bodyMedium,
                                        color = CarColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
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
                selectedFilter = DrivingStyleFilter.CUSTOM
                showDateRangePicker = false
            }
        )
    }
}

@Composable
private fun ScoreCircularGaugeCard(
    title: String,
    subtitle: String,
    score: Int,
    hasData: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (hasData) TripUiHelpers.scoreColor(score) else CarColors.TextMuted
    val ratingText = when {
        !hasData -> "لا توجد بيانات"
        score >= 85 -> "ممتاز"
        score >= 70 -> "جيد جداً"
        score >= 55 -> "متوسط"
        else -> "يحتاج انتباه"
    }

    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = Typography.titleMedium,
                color = CarColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(
                modifier = Modifier.size(132.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 12.dp.toPx()
                    val inset = strokePx * 0.5f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)
                    val startAngle = 135f
                    val fullSweep = 270f
                    val progressSweep = if (hasData) fullSweep * (score / 100f).coerceIn(0f, 1f) else 0f

                    drawArc(
                        color = CarColors.GaugeTrack,
                        startAngle = startAngle,
                        sweepAngle = fullSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (progressSweep > 0f) {
                        drawArc(
                            color = accent,
                            startAngle = startAngle,
                            sweepAngle = progressSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (hasData) CarBidi.formatInt(score) else CarBidi.isolateLtr("--"),
                        style = CarTypography.NumericHero.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = ratingText,
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = subtitle,
                style = Typography.labelSmall,
                color = CarColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BehaviorCounterTile(
    label: String,
    value: String,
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
                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
