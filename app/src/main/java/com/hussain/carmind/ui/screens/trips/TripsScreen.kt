package com.hussain.carmind.ui.screens.trips

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.domain.trip.LiveTripState
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarDateRangePickerDialog
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.TripTimeFilter
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Offline Trips Log Screen:
 * - Active trip live banner with manual "إنهاء وحفظ الرحلة الآن" quick button
 * - Mock-only "توليد 10 رحلات تجريبية" button for instant home verification
 * - Time filters (اليوم / الأسبوع / الشهر / الكل) + aggregate summary
 * - Trip cards with Offline Health Guard badge, metrics, and full detail modal
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripsScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val tripsState = uiState.tripsState
    var selectedFilter by rememberSaveable { mutableStateOf(TripTimeFilter.ALL) }
    var customStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmTrip by remember { mutableStateOf<TripRecord?>(null) }
    var showClearSimulatedConfirm by rememberSaveable { mutableStateOf(false) }

    val customRange = remember(customStartMs, customEndMs) {
        val start = customStartMs
        val end = customEndMs
        if (start != null && end != null) start to end else null
    }

    val filteredTrips = remember(tripsState.trips, selectedFilter, customRange) {
        if (selectedFilter == TripTimeFilter.CUSTOM) {
            TripUiHelpers.filterTripsByCustomRange(tripsState.trips, customRange)
        } else {
            val days = when (selectedFilter) {
                TripTimeFilter.TODAY -> 0
                TripTimeFilter.WEEK -> 7
                TripTimeFilter.MONTH -> 30
                TripTimeFilter.ALL -> null
                TripTimeFilter.CUSTOM -> null
            }
            TripUiHelpers.filterTripsByDays(tripsState.trips, days)
        }
    }

    val simulatedTripsCount = remember(tripsState.trips) {
        tripsState.trips.count { it.isSimulated }
    }

    val totalDistanceKm = remember(filteredTrips) {
        filteredTrips.sumOf { it.distanceKm.toDouble() }.toFloat()
    }
    val totalCostSar = remember(filteredTrips) {
        filteredTrips.sumOf { it.fuelCostSar.toDouble() }.toFloat()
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
        val activeVehicleName = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName }
        if (!embeddedInHub) {
            SubScreenTopBar(
                titleArabic = "الرحلات",
                subtitleArabic = "$activeVehicleName • تسجيل أوفلاين",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "سجل الرحلات وتقييم صحة الرحلة",
                helpExplanationArabic = "يبدأ التطبيق تسجيل الرحلة تلقائياً فور عمل المحرك (RPM > 300). إذا توقفت عند محطة أو بقالة وانقطع الاتصال، ينتظر مهلة الاستئناف (10 دقائق افتراضياً) لدمج التوقف القصير في نفس الرحلة، ثم يحفظها مع تقييم صحة الرحلة وملخص مضغوط لتحليل Gemini.",
                helpTipArabic = "يمكنك استخدام «إنهاء وحفظ الرحلة الآن» لحفظ رحلتك الحالية فوراً أو تصفيتها بالتاريخ ومشاركتها.",
                overflowMenuContent = { dismiss ->
                    val filterLabel = if (selectedFilter == TripTimeFilter.CUSTOM && customRange != null) {
                        TripUiHelpers.formatDateRangeLabel(customRange)
                    } else {
                        selectedFilter.titleArabic
                    }
                    CarOverflowMenuItem(
                        title = "مشاركة تقرير الرحلات كنص (Share)",
                        icon = CarMindIcons.Share,
                        tint = CarColors.Cyan,
                        enabled = filteredTrips.isNotEmpty(),
                        onClick = {
                            dismiss()
                            val text = AndroidShareHelper.formatTripsSummaryReport(
                                trips = filteredTrips,
                                vehicleName = activeVehicleName,
                                filterLabel = filterLabel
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
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        if (tripsState.liveTripState.phase != TripRecorderPhase.IDLE) {
            item(key = "trips_live_banner") {
                LiveTripRecordingBanner(
                    liveTrip = tripsState.liveTripState,
                    onFinishNow = { onAction(CarMindAction.FinishAndSaveCurrentTripNow) }
                )
            }
        }

        if (uiState.isMockMode) {
            item(key = "trips_mock_seed") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CarColors.CyanContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "وضع المحاكاة نشط — بيانات تجربة سريعة",
                                style = Typography.titleSmall,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = "يزرع رحلات واقعية على آخر شهرين (سليمة، زحمة، خط سريع، وLTFT مرتفع).",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                        }
                        Button(
                            onClick = { onAction(CarMindAction.GenerateMockTrips) },
                            enabled = !tripsState.isSeedingMockTrips,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            )
                        ) {
                            if (tripsState.isSeedingMockTrips) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = CarColors.Background,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = CarMindIcons.SparkAi,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "توليد 10 رحلات تجريبية",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        item(key = "trips_filters") {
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
                            Text(
                                text = labelText,
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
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

        item(key = "trips_summary_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TripsSummaryPill(
                    label = "إجمالي المسافة",
                    value = CarBidi.formatDecimal(totalDistanceKm, 1),
                    unit = "km",
                    accentColor = CarColors.Cyan,
                    modifier = Modifier.weight(1f)
                )
                TripsSummaryPill(
                    label = "عدد الرحلات",
                    value = CarBidi.formatInt(filteredTrips.size),
                    unit = "رحلة",
                    accentColor = CarColors.Emerald,
                    modifier = Modifier.weight(1f)
                )
                TripsSummaryPill(
                    label = "إجمالي التكلفة",
                    value = CarBidi.formatDecimal(totalCostSar, 1),
                    unit = "ر.س",
                    accentColor = CarColors.Amber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filteredTrips.isEmpty()) {
            item(key = "trips_empty") {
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
                            imageVector = CarMindIcons.RouteTrip,
                            contentDescription = null,
                            tint = CarColors.TextMuted,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "لا توجد رحلات محفوظة في هذه الفترة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = if (uiState.isMockMode) {
                                "اضغط «توليد 10 رحلات تجريبية» أعلاه أو «إنهاء وحفظ الرحلة الآن» لإنشاء رحلة فورية."
                            } else {
                                "بمجرد تشغيل المحرك والاتصال بـ OBD2 سيتم تسجيل كل رحلة تلقائياً وحفظها هنا."
                            },
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }
        } else {
                items(
                    items = filteredTrips,
                    key = { it.id }
                ) { trip ->
                    TripListCard(
                        trip = trip,
                        onClick = { onAction(CarMindAction.SelectTripForDetail(trip.id)) }
                    )
                }
            }
        }
    }

    tripsState.selectedTripDetail?.let { detailTrip ->
        val tripAiReport = remember(uiState.aiState.reports, detailTrip.id) {
            uiState.aiState.reports.firstOrNull { it.tripId == detailTrip.id }
        }
        val isAnalyzingThisTrip = uiState.aiState.analyzingTripId == detailTrip.id

        TripDetailDialog(
            trip = detailTrip,
            samples = tripsState.selectedTripSamples,
            isLoadingSamples = tripsState.isLoadingTripSamples,
            routePointsCount = tripsState.selectedTripRoutePoints.size,
            isLoadingRoutePoints = tripsState.isLoadingRoutePoints,
            aiReport = tripAiReport,
            isAnalyzingAi = isAnalyzingThisTrip,
            onDismiss = { onAction(CarMindAction.SelectTripForDetail(null)) },
            onOpenMap = { onAction(CarMindAction.OpenTripMap(detailTrip.id)) },
            onAiClick = { onAction(CarMindAction.AnalyzeTripWithAi(detailTrip.id)) },
            onDiscussInChat = {
                onAction(CarMindAction.SelectTripForDetail(null))
                onAction(CarMindAction.DiscussTripInAiChat(detailTrip))
            },
            onCopyReport = {
                val reportText = AndroidShareHelper.formatSingleTripReport(
                    trip = detailTrip,
                    samples = tripsState.selectedTripSamples,
                    aiReport = tripAiReport,
                    batteryLowThresholdV = uiState.preferences.batteryLowAlertThresholdV
                )
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("CarMind Trip Report", reportText))
                onAction(CarMindAction.ShowNotice("تم نسخ تقرير الرحلة مع المنحنى الزمني إلى الحافظة."))
            },
            onExportCsv = {
                if (tripsState.selectedTripSamples.isEmpty()) {
                    onAction(CarMindAction.ShowNotice("لا توجد عينات خام محفوظة لتصدير ملف CSV."))
                } else {
                    coroutineScope.launch {
                        AndroidShareHelper.exportTripCsvToShare(
                            context = context,
                            trip = detailTrip,
                            samples = tripsState.selectedTripSamples
                        ).onFailure { err ->
                            onAction(CarMindAction.ShowNotice(err.message ?: "تعذّر تصدير ملف CSV للرحلة."))
                        }
                    }
                }
            },
            onShareTrip = {
                val reportText = AndroidShareHelper.formatSingleTripReport(
                    trip = detailTrip,
                    samples = tripsState.selectedTripSamples,
                    aiReport = tripAiReport,
                    batteryLowThresholdV = uiState.preferences.batteryLowAlertThresholdV
                )
                AndroidShareHelper.shareText(
                    context = context,
                    subject = "تقرير رحلة CarMind",
                    text = reportText
                )
            },
            onRequestDelete = { deleteConfirmTrip = detailTrip }
        )
    }

    deleteConfirmTrip?.let { target ->
        ConfirmDeleteTripDialog(
            onDismiss = { deleteConfirmTrip = null },
            onConfirm = {
                deleteConfirmTrip = null
                onAction(CarMindAction.DeleteTrip(target.id))
            }
        )
    }

    if (showClearSimulatedConfirm) {
        ConfirmClearSimulatedTripsDialog(
            simulatedCount = simulatedTripsCount,
            onDismiss = { showClearSimulatedConfirm = false },
            onConfirm = {
                showClearSimulatedConfirm = false
                onAction(CarMindAction.DeleteSimulatedTrips)
            }
        )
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTripRecordingBanner(
    liveTrip: LiveTripState,
    onFinishNow: () -> Unit
) {
    val isPaused = liveTrip.phase == TripRecorderPhase.PAUSED_WAITING_RESUME
    val accent = if (isPaused) CarColors.Amber else CarColors.Emerald
    val container = if (isPaused) CarColors.AmberContainer else CarColors.EmeraldContainer

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = container.copy(alpha = 0.6f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.8f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Column {
                        Text(
                            text = if (isPaused) {
                                "توقف مؤقت — مهلة الاستئناف (${TripUiHelpers.formatCountdownMmSs(liveTrip.resumeCountdownSeconds)})"
                            } else {
                                "رحلة قيد التسجيل الآن"
                            },
                            style = Typography.titleSmall,
                            color = accent
                        )
                        Text(
                            text = if (isPaused) {
                                "سيتم دمج نفس الرحلة إذا عاد التشغيل خلال المهلة، أو حفظها تلقائياً."
                            } else {
                                "المدة: ${TripUiHelpers.formatFullDurationArabic(liveTrip.durationSeconds)} • المسافة: ${CarBidi.formatDecimal(liveTrip.distanceKm, 2)} ${CarBidi.isolateLtr("km")}"
                            },
                            style = Typography.labelSmall,
                            color = CarColors.TextPrimary
                        )
                    }
                }

                Button(
                    onClick = onFinishNow,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = CarColors.contrastForegroundFor(accent)
                    )
                ) {
                    Icon(
                        imageVector = CarMindIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إنهاء وحفظ الرحلة الآن",
                        style = Typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniLiveStat("الوقود", "${CarBidi.formatDecimal(liveTrip.totalFuelLiters, 2)} L", Modifier.weight(1f))
                MiniLiveStat("التكلفة", "${CarBidi.formatDecimal(liveTrip.fuelCostSar, 2)} ر.س", Modifier.weight(1f))
                MiniLiveStat("الخمول", TripUiHelpers.formatDurationArabic(liveTrip.idleSeconds), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniLiveStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CarColors.Background.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(text = label, style = Typography.labelSmall, color = CarColors.TextSecondary, maxLines = 1)
            Text(text = value, style = CarTypography.NumericSmall, color = CarColors.TextPrimary, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun TripsSummaryPill(
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    style = CarTypography.NumericLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = unit,
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripListCard(
    trip: TripRecord,
    onClick: () -> Unit
) {
    val (statusLabel, statusAccent, statusContainer) = TripUiHelpers.healthVisuals(trip.healthStatus)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (trip.healthStatus == TripHealthStatus.WARNING) {
                CarColors.Crimson.copy(alpha = 0.65f)
            } else {
                CarColors.Border
            }
        )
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = statusContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusAccent)
                            )
                            Text(
                                text = statusLabel,
                                style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = statusAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (trip.isSimulated) {
                        Surface(
                            color = CarColors.CyanContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "محاكاة",
                                style = Typography.labelSmall,
                                color = CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Text(
                    text = TripUiHelpers.formatTimestamp(trip.startTimeMs),
                    style = CarTypography.NumericSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TripCardMetricCell(
                    label = "المسافة",
                    value = "${CarBidi.formatDecimal(trip.distanceKm, 1)} ${CarBidi.isolateLtr("km")}",
                    color = CarColors.Cyan,
                    modifier = Modifier.weight(1f)
                )
                TripCardMetricCell(
                    label = "المدة",
                    value = TripUiHelpers.formatDurationArabic(trip.durationSeconds),
                    color = CarColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TripCardMetricCell(
                    label = "التكلفة",
                    value = "${CarBidi.formatDecimal(trip.fuelCostSar, 1)} ر.س",
                    color = CarColors.Amber,
                    modifier = Modifier.weight(1f)
                )
                TripCardMetricCell(
                    label = "الكفاءة",
                    value = if (trip.avgFuelEconomyKmPerL > 0.1f) {
                        "${CarBidi.formatDecimal(trip.avgFuelEconomyKmPerL, 1)} ${CarBidi.isolateLtr("km/L")}"
                    } else {
                        CarBidi.isolateLtr("--")
                    },
                    color = CarColors.Emerald,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CarBidi.isolateTechnicalTokensInArabicText(trip.healthReasons.firstOrNull().orEmpty()),
                    style = Typography.labelSmall,
                    color = if (trip.healthStatus == TripHealthStatus.HEALTHY) CarColors.TextSecondary else statusAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "أمان ${CarBidi.formatInt(trip.safeScore)} • توفير ${CarBidi.formatInt(trip.ecoScore)}",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TripCardMetricCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Background,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripDetailDialog(
    trip: TripRecord,
    samples: List<TripSample>,
    isLoadingSamples: Boolean,
    routePointsCount: Int,
    isLoadingRoutePoints: Boolean,
    aiReport: AiReportRecord?,
    isAnalyzingAi: Boolean,
    onDismiss: () -> Unit,
    onOpenMap: () -> Unit,
    onAiClick: () -> Unit,
    onDiscussInChat: () -> Unit,
    onCopyReport: () -> Unit,
    onExportCsv: () -> Unit,
    onShareTrip: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val (statusLabel, statusAccent, statusContainer) = TripUiHelpers.healthVisuals(trip.healthStatus)
    val aiBytes = remember(trip.aiSummaryJson) { trip.aiSummaryJson.toByteArray(Charsets.UTF_8).size }
    val idleCostSar = if (trip.totalFuelLiters > 0.01f) {
        (trip.idleFuelLiters / trip.totalFuelLiters) * trip.fuelCostSar
    } else 0f
    val co2PerKmG = if (trip.distanceKm > 0.05f) {
        (trip.co2Kg * 1000f) / trip.distanceKm
    } else 0f

    RtlDialogShell(
        titleArabic = "تفاصيل الرحلة الكاملة",
        subtitleArabic = "${TripUiHelpers.formatTimestamp(trip.startTimeMs)} → ${TripUiHelpers.formatTimestamp(trip.endTimeMs)}",
        onDismiss = onDismiss,
        maxWidthDp = 640,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                    ) {
                        Icon(imageVector = CarMindIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = onShareTrip,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                    ) {
                        Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مشاركة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("إغلاق", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Offline Health Guard card
            Surface(
                color = statusContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (trip.healthStatus == TripHealthStatus.HEALTHY) CarMindIcons.CheckCircle else CarMindIcons.Warning,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "تقييم صحة الرحلة: $statusLabel",
                            style = Typography.titleSmall,
                            color = statusAccent
                        )
                    }
                    trip.healthReasons.forEach { reason ->
                        Text(
                            text = "• ${CarBidi.isolateTechnicalTokensInArabicText(reason)}",
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            }

            // Mini Trip Curve (Compose Canvas)
            var curveExpanded by rememberSaveable(trip.id) { mutableStateOf(false) }
            Surface(
                onClick = { curveExpanded = !curveExpanded },
                color = CarColors.Background,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "منحنى السرعة ودورات المحرك للرحلة",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (samples.isNotEmpty()) {
                                Text(
                                    text = "${CarBidi.formatInt(samples.size)} عينة",
                                    style = Typography.labelSmall,
                                    color = CarColors.Cyan
                                )
                            }
                            Text(
                                text = if (curveExpanded) "▲" else "▼",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                        }
                    }

                    if (curveExpanded) {
                        if (isLoadingSamples) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CarColors.Cyan, modifier = Modifier.size(26.dp))
                            }
                        } else if (samples.size < 2) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "تم أرشفة العينات التفصيلية (أقدم من 30 يوماً) مع بقاء ملخص الرحلة كاملاً.",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted
                                )
                            }
                        } else {
                            TripMiniCurveCanvas(
                                samples = samples,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                        }
                    }
                }
            }

            // Export & Share Report + Full CSV Card
            Surface(
                color = CarColors.SurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تصدير ومشاركة التقرير والمنحنى",
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = when {
                                isLoadingSamples -> "جاري التحميل..."
                                samples.isNotEmpty() -> "${CarBidi.formatInt(samples.size)} عينة خام مسجلة"
                                else -> "العينات الخام غير متوفرة"
                            },
                            style = Typography.labelSmall,
                            color = if (samples.isNotEmpty()) CarColors.Emerald else CarColors.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyReport,
                            enabled = !isLoadingSamples,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                        ) {
                            Icon(imageVector = CarMindIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نسخ التقرير", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = onExportCsv,
                            enabled = !isLoadingSamples && samples.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (!isLoadingSamples && samples.isNotEmpty()) CarColors.Emerald.copy(alpha = 0.75f)
                                else CarColors.BorderSubtle
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = CarColors.Emerald,
                                disabledContentColor = CarColors.TextMuted
                            )
                        ) {
                            Icon(imageVector = CarMindIcons.PdfDocument, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصدير المنحنى الكامل (CSV)", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = onShareTrip,
                            enabled = !isLoadingSamples,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextPrimary)
                        ) {
                            Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة التقرير", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // GPS Replay Map Entry Card
            Surface(
                color = CarColors.SurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.RouteTrip,
                                contentDescription = null,
                                tint = CarColors.Emerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "خريطة مسار الرحلة (${CarBidi.isolateLtr("GPS Replay")}) 🗺️",
                                style = Typography.titleSmall,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (routePointsCount > 0) CarColors.EmeraldContainer else CarColors.Background,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, CarColors.BorderSubtle)
                        ) {
                            Text(
                                text = when {
                                    isLoadingRoutePoints -> "جاري الفحص..."
                                    routePointsCount > 1 -> "مسار GPS محفوظ"
                                    else -> "لا يوجد مسار محفوظ"
                                },
                                style = Typography.labelSmall,
                                color = if (routePointsCount > 1) CarColors.Emerald else CarColors.TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            isLoadingRoutePoints -> "جاري قراءة إحداثيات المسار المحفوظة..."
                            routePointsCount > 1 -> "شاهد تدرّج السرعة بالألوان ونقاط الكبح والتسارع مع مشغّل إعادة العرض التفاعلي."
                            else -> "لا توجد نقاط مسار محفوظة لهذه الرحلة؛ افتح الخريطة للتحقق من صلاحية الموقع أو مراجعة حالة المسار."
                        },
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )

                    Button(
                        onClick = onOpenMap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Emerald,
                            contentColor = CarColors.OnEmerald
                        )
                    ) {
                        Icon(
                            imageVector = CarMindIcons.RouteTrip,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فتح خريطة المسار",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Full metrics sections
            DetailMetricsGrid(
                title = "الوقود والمسافة والخمول",
                items = listOf(
                    "المسافة" to "${CarBidi.formatDecimal(trip.distanceKm, 2)} ${CarBidi.isolateLtr("km")}",
                    "المدة الكلية" to TripUiHelpers.formatFullDurationArabic(trip.durationSeconds),
                    "مدة الخمول" to TripUiHelpers.formatFullDurationArabic(trip.idleSeconds),
                    "الوقود المستهلك" to "${CarBidi.formatDecimal(trip.totalFuelLiters, 2)} ${CarBidi.isolateLtr("L")}",
                    "وقود الخمول" to "${CarBidi.formatDecimal(trip.idleFuelLiters, 2)} ${CarBidi.isolateLtr("L")} (${CarBidi.formatDecimal(idleCostSar, 2)} ر.س)",
                    "التكلفة" to "${CarBidi.formatDecimal(trip.fuelCostSar, 2)} ر.س",
                    "متوسط الكفاءة" to "${CarBidi.formatDecimal(trip.avgFuelEconomyKmPerL, 1)} ${CarBidi.isolateLtr("km/L")}",
                    "أقصى كفاءة" to "${CarBidi.formatDecimal(trip.maxFuelEconomyKmPerL, 1)} ${CarBidi.isolateLtr("km/L")}",
                    "انبعاثات CO2" to CarBidi.isolateLtr(
                        "${CarBidi.formatDecimal(trip.co2Kg, 2)} kg (${CarBidi.formatInt(co2PerKmG.toInt())} g/km)"
                    )
                )
            )

            DetailMetricsGrid(
                title = "المحرك والحرارة وتصحيح الوقود",
                items = listOf(
                    "السرعة (متوسط/أقصى)" to "${CarBidi.formatInt(trip.avgSpeedKmh.toInt())} / ${CarBidi.formatInt(trip.maxSpeedKmh)} ${CarBidi.isolateLtr("km/h")}",
                    "RPM (متوسط/أقصى)" to "${CarBidi.formatInt(trip.avgRpm)} / ${CarBidi.formatInt(trip.maxRpm)}",
                    "التبريد (متوسط/أقصى)" to "${CarBidi.formatInt(trip.avgCoolantC.toInt())} / ${CarBidi.formatInt(trip.maxCoolantC)} ${CarBidi.isolateLtr("°C")}",
                    "هواء السحب IAT" to "${CarBidi.formatInt(trip.avgIatC.toInt())} / ${CarBidi.formatInt(trip.maxIatC)} ${CarBidi.isolateLtr("°C")}",
                    "تدفق الهواء MAF" to "${CarBidi.formatDecimal(trip.avgMafGs, 1)} / ${CarBidi.formatDecimal(trip.maxMafGs, 1)} ${CarBidi.isolateLtr("g/s")}",
                    "حمل المحرك" to "${CarBidi.formatDecimal(trip.avgEngineLoad, 1)}% / ${CarBidi.formatDecimal(trip.maxEngineLoad, 1)}%",
                    "متوسط STFT" to CarBidi.formatSignedDecimal(trip.avgStft, 1, "%"),
                    "متوسط LTFT" to CarBidi.formatSignedDecimal(trip.avgLtft, 1, "%")
                )
            )

            DetailMetricsGrid(
                title = "أسلوب القيادة",
                items = listOf(
                    "القيادة الآمنة" to "${CarBidi.formatInt(trip.safeScore)} / 100",
                    "القيادة الاقتصادية" to "${CarBidi.formatInt(trip.ecoScore)} / 100",
                    "تسارع حاد" to "${CarBidi.formatInt(trip.harshAccelCount)} مرة",
                    "كبح مفاجئ" to "${CarBidi.formatInt(trip.harshBrakeCount)} مرة",
                    "تجاوز السرعة" to "${CarBidi.formatInt(trip.overspeedCount)} مرة (${TripUiHelpers.formatDurationArabic(trip.overspeedSeconds)})",
                    "دورات عالية" to TripUiHelpers.formatDurationArabic(trip.highRpmSeconds)
                )
            )

            // AI Diagnostic Card (Gemini API)
            Surface(
                color = CarColors.SurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                imageVector = CarMindIcons.SparkAi,
                                contentDescription = null,
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "تشخيص CarMind AI",
                                style = Typography.titleSmall,
                                color = CarColors.TextPrimary
                            )
                        }
                        Surface(
                            color = CarColors.EmeraldContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "حزمة ${CarBidi.formatInt(aiBytes)} بايت",
                                style = Typography.labelSmall,
                                color = CarColors.Emerald,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (aiReport != null) {
                        val sevColor = when (aiReport.severity) {
                            AiSeverityLevel.HIGH -> CarColors.Crimson
                            AiSeverityLevel.MEDIUM -> CarColors.Amber
                            AiSeverityLevel.LOW -> CarColors.Emerald
                        }
                        Surface(
                            color = CarColors.Background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, sevColor.copy(alpha = 0.65f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = sevColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "الخطورة: ${aiReport.severity.titleArabic}",
                                            style = Typography.labelSmall,
                                            color = sevColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = CarBidi.isolateLtr(aiReport.modelUsed),
                                        style = Typography.labelSmall,
                                        color = CarColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = CarBidi.isolateTechnicalTokensInArabicText(aiReport.reportText),
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextPrimary
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onAiClick,
                        enabled = !isAnalyzingAi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        if (isAnalyzingAi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CarColors.Background
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "جاري تحليل الرحلة عبر Gemini...",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Icon(
                                imageVector = CarMindIcons.SparkAi,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (aiReport == null) {
                                    "تحليل الرحلة بالذكاء الاصطناعي 🤖"
                                } else {
                                    "إعادة التحليل بالذكاء الاصطناعي"
                                },
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onDiscussInChat,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.ChatBubble,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ناقش هذا التقرير 💬",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TripMiniCurveCanvas(
    samples: List<TripSample>,
    modifier: Modifier = Modifier
) {
    val maxSpeed = remember(samples) {
        (samples.maxOfOrNull { it.speedKmh } ?: 100).coerceAtLeast(40).toFloat()
    }
    val maxRpm = remember(samples) {
        (samples.maxOfOrNull { it.rpm } ?: 3500).coerceAtLeast(1500).toFloat()
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(CarColors.Surface)
        ) {
            val w = size.width
            val h = size.height
            val padY = 8.dp.toPx()
            val plotH = (h - padY * 2f).coerceAtLeast(4f)

            drawLine(
                color = CarColors.BorderSubtle,
                start = Offset(0f, padY + plotH * 0.5f),
                end = Offset(w, padY + plotH * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            val speedPath = Path()
            val speedFill = Path()
            val rpmPath = Path()

            samples.forEachIndexed { i, s ->
                val x = (i.toFloat() / (samples.size - 1).coerceAtLeast(1)) * w
                val sy = padY + plotH * (1f - (s.speedKmh / maxSpeed).coerceIn(0f, 1f))
                val ry = padY + plotH * (1f - (s.rpm / maxRpm).coerceIn(0f, 1f))
                if (i == 0) {
                    speedPath.moveTo(x, sy)
                    speedFill.moveTo(x, padY + plotH)
                    speedFill.lineTo(x, sy)
                    rpmPath.moveTo(x, ry)
                } else {
                    speedPath.lineTo(x, sy)
                    speedFill.lineTo(x, sy)
                    rpmPath.lineTo(x, ry)
                }
            }
            speedFill.lineTo(w, padY + plotH)
            speedFill.close()

            drawPath(
                path = speedFill,
                brush = Brush.verticalGradient(
                    colors = listOf(CarColors.Cyan.copy(alpha = 0.25f), Color.Transparent),
                    startY = padY,
                    endY = padY + plotH
                )
            )
            drawPath(
                path = rpmPath,
                color = CarColors.Amber.copy(alpha = 0.75f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = speedPath,
                color = CarColors.Cyan,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CarColors.Cyan))
                Text("السرعة (أقصى ${CarBidi.formatInt(maxSpeed.toInt())} km/h)", style = Typography.labelSmall, color = CarColors.TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CarColors.Amber))
                Text("RPM (أقصى ${CarBidi.formatInt(maxRpm.toInt())})", style = Typography.labelSmall, color = CarColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun DetailMetricsGrid(
    title: String,
    items: List<Pair<String, String>>
) {
    Surface(
        color = CarColors.Background,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = Typography.titleSmall, color = CarColors.Cyan)
            HorizontalDivider(color = CarColors.BorderSubtle)
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (k, v) ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = k, style = Typography.labelSmall, color = CarColors.TextMuted)
                            Text(
                                text = v,
                                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDeleteTripDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CarColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CarColors.Crimson)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("حذف الرحلة", style = Typography.titleLarge, color = CarColors.TextPrimary)
                Text(
                    text = "هل تريد حذف هذه الرحلة وعيناتها من السجل نهائياً؟",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        Text("نعم، احذف", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmClearSimulatedTripsDialog(
    simulatedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CarColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CarColors.Crimson)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("مسح رحلات المحاكاة فقط", style = Typography.titleLarge, color = CarColors.TextPrimary)
                Text(
                    text = "سيتم حذف ${CarBidi.formatInt(simulatedCount)} رحلة تجريبية (محاكاة) فقط، مع الإبقاء على جميع رحلاتك الحقيقية كما هي.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        Text("مسح المحاكاة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
