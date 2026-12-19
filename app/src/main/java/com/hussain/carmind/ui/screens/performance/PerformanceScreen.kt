package com.hussain.carmind.ui.screens.performance

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hussain.carmind.domain.performance.ActivePerformanceSpec
import com.hussain.carmind.domain.performance.ComprehensiveMilestoneDef
import com.hussain.carmind.domain.performance.PerformanceCurvePoint
import com.hussain.carmind.domain.performance.PerformanceModeTab
import com.hussain.carmind.domain.performance.PerformancePhase
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.domain.performance.PerformanceSplitEntry
import com.hussain.carmind.domain.performance.PerformanceTestMode
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.PerformanceHubTab
import com.hussain.carmind.ui.state.PerformanceUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * High-Precision Acceleration, Comprehensive 0–200 Table, Quarter-Mile & Braking Performance Testing Screen:
 * - Default mode: Comprehensive Launch (0 -> 200 km/h + 0–402m) capturing all 11 splits in 1 run
 * - Clean 4-tab mode grouping: تسارع شامل | تسارع متدحرج (40–100, 80–120) | الكبح (100–0, 60–0) | مخصص
 * - Collapsible speed-time curve so the comprehensive table & personal bests take center stage
 * - Zero vertical text wrapping across all badges and buttons
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerformanceScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val perf = uiState.performanceState
    var inspectedRecord by remember { mutableStateOf<PerformanceRunRecord?>(null) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showCurveChart by rememberSaveable { mutableStateOf(false) }

    val activeTab = PerformanceModeTab.fromMode(perf.selectedMode)

    val displayedSplits: Map<String, PerformanceSplitEntry> = when {
        perf.phase == PerformancePhase.RUNNING || perf.phase == PerformancePhase.COMPLETED ->
            perf.liveComprehensiveSplits
        inspectedRecord != null && inspectedRecord!!.splits.isNotEmpty() ->
            inspectedRecord!!.splits.associateBy { it.splitKey }
        perf.latestResult != null && perf.latestResult.splits.isNotEmpty() ->
            perf.latestResult.splits.associateBy { it.splitKey }
        else -> emptyMap()
    }

    val displayedCurvePoints = when {
        perf.phase == PerformancePhase.RUNNING || perf.phase == PerformancePhase.COMPLETED ->
            perf.liveCurvePoints
        inspectedRecord != null -> inspectedRecord!!.curvePoints
        perf.latestResult != null -> perf.latestResult.curvePoints
        else -> emptyList()
    }
    val displayedCurveTitle = when {
        perf.phase == PerformancePhase.RUNNING -> "منحنى التسارع / الكبح المباشر"
        perf.phase == PerformancePhase.COMPLETED && perf.latestResult != null ->
            "منحنى آخر محاولة (${perf.latestResult.testTitleArabic})"
        inspectedRecord != null -> "منحنى المحاولة المحددة (${inspectedRecord!!.testTitleArabic})"
        perf.latestResult != null -> "منحنى آخر محاولة (${perf.latestResult.testTitleArabic})"
        else -> "منحنى الأداء (السرعة مقابل الزمن)"
    }
    val curveIsBraking = when {
        perf.phase == PerformancePhase.RUNNING || perf.phase == PerformancePhase.COMPLETED ->
            perf.activeSpec.isBraking
        inspectedRecord != null -> inspectedRecord!!.isBraking
        perf.latestResult != null -> perf.latestResult.isBraking
        else -> perf.activeSpec.isBraking
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "التسارع",
            subtitleArabic = "تسارع شامل 0–200 والربع ميل • قياسات عالية الدقة",
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "اختبارات التسارع والكبح",
            helpExplanationArabic = "وضع «تسارع شامل» يلتقط تلقائياً من انطلاقة واحدة من الصفر جميع المراحل من 0–20 حتى 0–200 كم/س مع الربع ميل (0–402m) ويحفظ أفضل أرقامك.\n\nالفرق في التسارع المتدحرج:\n• مرونة 40–100 كم/س: تقيس عزم المدينة واستجابة القير عند دخول الطريق.\n• تجاوز 80–120 كم/س: تقيس قوة السحب والتجاوز على الخط السريع.",
            helpTipArabic = "توقف عند الصفر ثم اضغط «بدء الاستعداد» وانطلق لالتقاط الجدول الشامل، ويمكنك اختبار وضع المحاكاة من الإعدادات."
        )

        val selectedPerfHubTab = uiState.batch3.virtualDyno.selectedTab
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PerformanceHubTab.entries.forEach { tab ->
                val selected = tab == selectedPerfHubTab
                FilterChip(
                    selected = selected,
                    onClick = { onAction(CarMindAction.SelectPerformanceHubTab(tab)) },
                    label = { Text(tab.titleArabic, style = Typography.labelMedium, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CarColors.Surface,
                        labelColor = CarColors.TextSecondary,
                        selectedContainerColor = CarColors.CyanContainer,
                        selectedLabelColor = CarColors.Cyan
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                )
            }
        }

        if (selectedPerfHubTab == PerformanceHubTab.VIRTUAL_DYNO) {
            VirtualDynoScreen(
                uiState = uiState,
                onAction = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "perf_mode_selector") {
            PerformanceModeSelectorCard(
                perf = perf,
                activeTab = activeTab,
                onAction = onAction
            )
        }

        item(key = "perf_stage") {
            PerformanceStageCard(
                uiState = uiState,
                perf = perf,
                onAction = onAction
            )
        }

        if (activeTab == PerformanceModeTab.COMPREHENSIVE || (inspectedRecord?.splits?.isNotEmpty() == true)) {
            item(key = "perf_comprehensive_table") {
                ComprehensiveSplitsTableCard(
                    currentSplits = displayedSplits,
                    bestSplits = perf.bestSplitsByKey,
                    isInspectingSaved = inspectedRecord != null &&
                        perf.phase != PerformancePhase.RUNNING &&
                        perf.phase != PerformancePhase.COMPLETED,
                    inspectedTitle = inspectedRecord?.testTitleArabic,
                    onClearInspect = { inspectedRecord = null }
                )
            }
        }

        item(key = "perf_curve_collapsible") {
            CollapsiblePerformanceCurveCard(
                expanded = showCurveChart,
                onToggle = { showCurveChart = !showCurveChart },
                title = displayedCurveTitle,
                points = displayedCurvePoints,
                isBraking = curveIsBraking
            )
        }

        if (perf.bestByTestKey.isNotEmpty() && activeTab != PerformanceModeTab.COMPREHENSIVE) {
            item(key = "perf_bests") {
                PersonalBestStripCard(bestByTestKey = perf.bestByTestKey)
            }
        }

        item(key = "perf_history_header") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "سجل المحاولات المحفوظ (${CarBidi.formatInt(perf.records.size)})",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "اضغط على أي محاولة لعرض تفاصيلها أو منحناها",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (perf.records.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showClearHistoryConfirm = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تصفير السجل",
                            style = Typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (perf.records.isEmpty()) {
            item(key = "perf_history_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Text(
                        text = if (uiState.isMockMode) {
                            "لا توجد محاولات محفوظة بعد. ابدأ اختباراً أو استخدم «انطلاق تجريبي» في وضع المحاكاة."
                        } else {
                            "لا توجد محاولات محفوظة بعد. اختر التحدي واضغط «بدء الاستعداد» ثم انطلق بسيارتك."
                        },
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = perf.records,
                key = { it.id }
            ) { record ->
                val isBest = perf.bestByTestKey[record.testKey]?.id == record.id ||
                    (record.splits.isNotEmpty() && record.splits.any { sp ->
                        perf.bestSplitsByKey[sp.splitKey]?.let { best ->
                            abs(best.elapsedSeconds - sp.elapsedSeconds) < 0.005
                        } == true
                    })
                val isInspected = inspectedRecord?.id == record.id
                PerformanceHistoryRowCard(
                    record = record,
                    isBestRecord = isBest,
                    isSelected = isInspected,
                    onClick = { inspectedRecord = record },
                    onDelete = {
                        if (inspectedRecord?.id == record.id) inspectedRecord = null
                        onAction(CarMindAction.DeletePerformanceRecord(record.id))
                    }
                )
            }
        }
    }
        }
    }

    if (showClearHistoryConfirm) {
        ConfirmClearPerformanceDialog(
            onDismiss = { showClearHistoryConfirm = false },
            onConfirm = {
                showClearHistoryConfirm = false
                inspectedRecord = null
                onAction(CarMindAction.ClearPerformanceRecords)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceModeSelectorCard(
    perf: PerformanceUiState,
    activeTab: PerformanceModeTab,
    onAction: (CarMindAction) -> Unit
) {
    val isLocked = perf.phase == PerformancePhase.ARMED ||
        perf.phase == PerformancePhase.RUNNING ||
        perf.phase == PerformancePhase.WAITING_PRECONDITION

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    Icon(
                        imageVector = CarMindIcons.Acceleration,
                        contentDescription = null,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "أوضاع القياس",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (perf.isTurboPollingActive) {
                    Surface(
                        color = CarColors.AmberContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CarColors.Amber)
                    ) {
                        Text(
                            text = "استطلاع فائق ${CarBidi.isolateLtr("Turbo")}",
                            style = Typography.labelSmall,
                            color = CarColors.Amber,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 4 Clean Top-Level Mode Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerformanceModeTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val chipColor = if (tab == PerformanceModeTab.BRAKING) CarColors.Crimson else CarColors.Cyan
                    FilterChip(
                        selected = selected,
                        enabled = !isLocked,
                        onClick = {
                            val targetMode = when (tab) {
                                PerformanceModeTab.COMPREHENSIVE -> PerformanceTestMode.COMPREHENSIVE_0_200
                                PerformanceModeTab.ROLLING ->
                                    if (perf.selectedMode == PerformanceTestMode.ROLL_80_120) {
                                        PerformanceTestMode.ROLL_80_120
                                    } else {
                                        PerformanceTestMode.ROLL_40_100
                                    }
                                PerformanceModeTab.BRAKING ->
                                    if (perf.selectedMode == PerformanceTestMode.BRAKE_60_0) {
                                        PerformanceTestMode.BRAKE_60_0
                                    } else {
                                        PerformanceTestMode.BRAKE_100_0
                                    }
                                PerformanceModeTab.CUSTOM -> PerformanceTestMode.CUSTOM
                            }
                            onAction(CarMindAction.SelectPerformanceMode(targetMode))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                text = tab.titleArabic,
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.SurfaceElevated,
                            labelColor = CarColors.TextSecondary,
                            selectedContainerColor = chipColor.copy(alpha = 0.18f),
                            selectedLabelColor = chipColor
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !isLocked,
                            selected = selected,
                            borderColor = CarColors.Border,
                            selectedBorderColor = chipColor
                        )
                    )
                }
            }

            // Sub-options when Rolling or Braking tab is selected
            if (activeTab == PerformanceModeTab.ROLLING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        PerformanceTestMode.ROLL_40_100 to "مرونة ${CarBidi.isolateLtr("40–100")} كم/س",
                        PerformanceTestMode.ROLL_80_120 to "تجاوز ${CarBidi.isolateLtr("80–120")} كم/س"
                    ).forEach { (mode, label) ->
                        val selected = perf.selectedMode == mode
                        FilterChip(
                            selected = selected,
                            enabled = !isLocked,
                            onClick = { onAction(CarMindAction.SelectPerformanceMode(mode)) },
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(10.dp),
                            label = {
                                Text(
                                    text = label,
                                    style = Typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.Background,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.CyanContainer,
                                selectedLabelColor = CarColors.Cyan
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isLocked,
                                selected = selected,
                                borderColor = CarColors.BorderSubtle,
                                selectedBorderColor = CarColors.Cyan
                            )
                        )
                    }
                }
            } else if (activeTab == PerformanceModeTab.BRAKING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        PerformanceTestMode.BRAKE_100_0 to "كبح ${CarBidi.isolateLtr("100–0")} كم/س",
                        PerformanceTestMode.BRAKE_60_0 to "كبح ${CarBidi.isolateLtr("60–0")} كم/س"
                    ).forEach { (mode, label) ->
                        val selected = perf.selectedMode == mode
                        FilterChip(
                            selected = selected,
                            enabled = !isLocked,
                            onClick = { onAction(CarMindAction.SelectPerformanceMode(mode)) },
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(10.dp),
                            label = {
                                Text(
                                    text = label,
                                    style = Typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.Background,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.CrimsonContainer,
                                selectedLabelColor = CarColors.Crimson
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isLocked,
                                selected = selected,
                                borderColor = CarColors.BorderSubtle,
                                selectedBorderColor = CarColors.Crimson
                            )
                        )
                    }
                }
            } else if (activeTab == PerformanceModeTab.CUSTOM) {
                CustomSpeedRangeEditor(
                    startSpeed = perf.customStartSpeedKmh,
                    endSpeed = perf.customEndSpeedKmh,
                    enabled = !isLocked,
                    onUpdate = { s, e ->
                        onAction(CarMindAction.UpdateCustomPerformanceRange(s, e))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomSpeedRangeEditor(
    startSpeed: Int,
    endSpeed: Int,
    enabled: Boolean,
    onUpdate: (Int, Int) -> Unit
) {
    val isBraking = endSpeed < startSpeed
    Surface(
        color = CarColors.Background,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            SpeedStepControl(
                label = "سرعة البداية",
                valueKmh = startSpeed,
                enabled = enabled,
                onStep = { delta ->
                    onUpdate((startSpeed + delta).coerceIn(0, 240), endSpeed)
                }
            )
            Surface(
                color = if (isBraking) CarColors.CrimsonContainer else CarColors.CyanContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (isBraking) "وضع كبح" else "وضع تسارع",
                    style = Typography.labelLarge,
                    color = if (isBraking) CarColors.Crimson else CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            SpeedStepControl(
                label = "سرعة النهاية",
                valueKmh = endSpeed,
                enabled = enabled,
                onStep = { delta ->
                    val nextEnd = (endSpeed + delta).coerceIn(0, 260)
                    onUpdate(startSpeed, if (nextEnd == startSpeed) (nextEnd + delta).coerceIn(0, 260) else nextEnd)
                }
            )
        }
    }
}

@Composable
private fun SpeedStepControl(
    label: String,
    valueKmh: Int,
    enabled: Boolean,
    onStep: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label:",
            style = Typography.labelMedium,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        OutlinedButton(
            onClick = { onStep(-10) },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(CarBidi.isolateLtr("-10"), style = CarTypography.NumericSmall, maxLines = 1, softWrap = false)
        }
        Text(
            text = "${CarBidi.formatInt(valueKmh)} ${CarBidi.isolateLtr("km/h")}",
            style = CarTypography.NumericMedium,
            color = CarColors.TextPrimary,
            maxLines = 1,
            softWrap = false
        )
        OutlinedButton(
            onClick = { onStep(10) },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(CarBidi.isolateLtr("+10"), style = CarTypography.NumericSmall, maxLines = 1, softWrap = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceStageCard(
    uiState: CarMindUiState,
    perf: PerformanceUiState,
    onAction: (CarMindAction) -> Unit
) {
    val spec = perf.activeSpec
    val phaseColor = when (perf.phase) {
        PerformancePhase.IDLE -> CarColors.Border
        PerformancePhase.WAITING_PRECONDITION -> CarColors.Amber
        PerformancePhase.ARMED -> CarColors.Emerald
        PerformancePhase.RUNNING -> if (spec.isBraking) CarColors.Crimson else CarColors.Cyan
        PerformancePhase.COMPLETED -> CarColors.Emerald
    }

    val isRunningOrArmed = perf.phase == PerformancePhase.WAITING_PRECONDITION ||
        perf.phase == PerformancePhase.ARMED ||
        perf.phase == PerformancePhase.RUNNING

    val progress = computeStageProgress(
        spec = spec,
        currentSpeed = uiState.telemetry.speed,
        currentDist = perf.distanceMeters,
        phase = perf.phase
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, phaseColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = when (perf.phase) {
                    PerformancePhase.IDLE -> CarColors.SurfaceElevated
                    PerformancePhase.WAITING_PRECONDITION -> CarColors.AmberContainer
                    PerformancePhase.ARMED -> CarColors.EmeraldContainer
                    PerformancePhase.RUNNING -> if (spec.isBraking) CarColors.CrimsonContainer else CarColors.CyanContainer
                    PerformancePhase.COMPLETED -> CarColors.EmeraldContainer
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (perf.phase == PerformancePhase.IDLE) CarColors.TextMuted else phaseColor)
                        )
                        Text(
                            text = perf.statusHintArabic,
                            style = Typography.titleSmall,
                            color = if (perf.phase == PerformancePhase.IDLE) CarColors.TextPrimary else phaseColor
                        )
                    }
                    Text(
                        text = spec.titleArabic,
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 660.dp
                    val heroLabel = when {
                        spec.isComprehensive && perf.phase == PerformancePhase.COMPLETED -> {
                            val has0To100 = perf.liveComprehensiveSplits.containsKey("0_100") ||
                                perf.latestResult?.splits?.any { it.splitKey == "0_100" } == true
                            if (has0To100) {
                                "زمن ${CarBidi.isolateLtr("0–100")} كم/س"
                            } else {
                                "الزمن الكلي للانطلاقة"
                            }
                        }
                        spec.isComprehensive && perf.phase == PerformancePhase.RUNNING ->
                            "الزمن الجاري للانطلاقة"
                        perf.phase == PerformancePhase.COMPLETED ->
                            "الزمن المسجّل (${spec.titleArabic})"
                        else ->
                            "الزمن المسجّل"
                    }
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StopwatchHeroBlock(
                                labelArabic = heroLabel,
                                elapsedSeconds = perf.elapsedSeconds,
                                accentColor = if (perf.phase == PerformancePhase.IDLE) CarColors.TextPrimary else phaseColor
                            )
                            LiveMetricsGridRow(
                                speedKmh = uiState.telemetry.speed,
                                rpm = uiState.telemetry.rpm,
                                distanceMeters = perf.distanceMeters,
                                peakRpm = perf.peakRpm,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            StopwatchHeroBlock(
                                labelArabic = heroLabel,
                                elapsedSeconds = perf.elapsedSeconds,
                                accentColor = if (perf.phase == PerformancePhase.IDLE) CarColors.TextPrimary else phaseColor
                            )
                            LiveMetricsGridRow(
                                speedKmh = uiState.telemetry.speed,
                                rpm = uiState.telemetry.rpm,
                                distanceMeters = perf.distanceMeters,
                                peakRpm = perf.peakRpm,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (perf.phase == PerformancePhase.IDLE) CarColors.Cyan else phaseColor,
                trackColor = CarColors.GaugeTrack
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRunningOrArmed) {
                    OutlinedButton(
                        onClick = { onAction(CarMindAction.CancelPerformanceTest) },
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, CarColors.Crimson),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                    ) {
                        Icon(imageVector = CarMindIcons.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إلغاء وإعادة ضبط",
                            style = Typography.titleSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (perf.phase == PerformancePhase.RUNNING &&
                        spec.isComprehensive &&
                        perf.liveComprehensiveSplits.isNotEmpty()
                    ) {
                        Button(
                            onClick = { onAction(CarMindAction.FinishComprehensiveRun) },
                            modifier = Modifier.heightIn(min = 52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Emerald,
                                contentColor = CarColors.OnEmerald
                            )
                        ) {
                            Icon(imageVector = CarMindIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "إنهاء وحفظ المحاولة",
                                style = Typography.titleSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = { onAction(CarMindAction.StartPerformanceTest) },
                        enabled = uiState.isConnected,
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (spec.isBraking) CarColors.Crimson else CarColors.Emerald,
                            contentColor = if (spec.isBraking) CarColors.OnDanger else CarColors.OnEmerald
                        )
                    ) {
                        Icon(imageVector = CarMindIcons.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (perf.phase == PerformancePhase.COMPLETED) "إعادة الاختبار" else "بدء الاستعداد",
                            style = Typography.titleSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (uiState.isMockMode) {
                    OutlinedButton(
                        onClick = { onAction(CarMindAction.SimulatePerformanceRun) },
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, CarColors.Cyan),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CarColors.CyanContainer,
                            contentColor = CarColors.Cyan
                        )
                    ) {
                        Icon(imageVector = CarMindIcons.PlaySimulator, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "انطلاق تجريبي (${CarBidi.isolateLtr("Simulate Run")})",
                            style = Typography.titleSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComprehensiveSplitsTableCard(
    currentSplits: Map<String, PerformanceSplitEntry>,
    bestSplits: Map<String, PerformanceSplitEntry>,
    isInspectingSaved: Boolean,
    inspectedTitle: String?,
    onClearInspect: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "جدول التسارع الشامل (انطلاقة واحدة)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isInspectingSaved && !inspectedTitle.isNullOrBlank()) {
                            "معاينة محاولة: $inspectedTitle"
                        } else {
                            "يلتقط كل مرحلة تلقائياً عند تجاوزها ويحفظ أفضل رقم"
                        },
                        style = Typography.labelSmall,
                        color = if (isInspectingSaved) CarColors.Amber else CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isInspectingSaved) {
                    TextButton(onClick = onClearInspect) {
                        Text(
                            text = "العودة للحالي",
                            style = Typography.labelMedium,
                            color = CarColors.Cyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Table Header
            Surface(
                color = CarColors.SurfaceElevated,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المرحلة (كم/س)",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1.32f)
                    )
                    Text(
                        text = "الزمن الحالي",
                        style = Typography.labelSmall,
                        color = CarColors.Cyan,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(0.94f)
                    )
                    Text(
                        text = "المسافة/السرعة",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(0.98f)
                    )
                    Text(
                        text = "أفضل رقم",
                        style = Typography.labelSmall,
                        color = CarColors.Amber,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(0.92f)
                    )
                }
            }

            // 11 Comprehensive Table Rows
            Surface(
                color = CarColors.Background,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ComprehensiveMilestoneDef.ALL_MILESTONES.forEachIndexed { idx, milestone ->
                        val current = currentSplits[milestone.splitKey]
                        val best = bestSplits[milestone.splitKey]
                        val isNewBest = current != null && best != null &&
                            abs(current.elapsedSeconds - best.elapsedSeconds) < 0.005

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (milestone.isDistanceSplit) {
                                        CarColors.SurfaceElevated.copy(alpha = 0.55f)
                                    } else if (idx % 2 == 1) {
                                        CarColors.Surface.copy(alpha = 0.35f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (milestone.isDistanceSplit) {
                                    "ربع ميل ${CarBidi.isolateLtr("402m")}"
                                } else {
                                    CarBidi.isolateLtr(milestone.shortLabel)
                                },
                                style = Typography.labelLarge.copy(
                                    fontWeight = if (milestone.splitKey == "0_100" || milestone.isDistanceSplit) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.SemiBold
                                    }
                                ),
                                color = if (current != null) CarColors.TextPrimary else CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.weight(1.32f)
                            )

                            Text(
                                text = current?.let {
                                    CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", it.elapsedSeconds))
                                } ?: CarBidi.isolateLtr("--"),
                                style = CarTypography.NumericMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                color = when {
                                    isNewBest -> CarColors.Emerald
                                    current != null -> CarColors.Cyan
                                    else -> CarColors.TextMuted
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(0.94f)
                            )

                            val detailStr = when {
                                current == null -> CarBidi.isolateLtr("--")
                                current.isDistanceSplit ->
                                    "${CarBidi.formatInt(current.speedAtCaptureKmh)} ${CarBidi.isolateLtr("km/h")}"
                                else ->
                                    "${CarBidi.formatDecimal(current.distanceMeters, 1)} ${CarBidi.isolateLtr("m")}"
                            }
                            Text(
                                text = detailStr,
                                style = CarTypography.NumericSmall,
                                color = if (current != null) CarColors.TextSecondary else CarColors.TextMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(0.98f)
                            )

                            Row(
                                modifier = Modifier.weight(0.92f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isNewBest) {
                                    Icon(
                                        imageVector = CarMindIcons.Trophy,
                                        contentDescription = "رقم قياسي جديد",
                                        tint = CarColors.Amber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                }
                                Text(
                                    text = best?.let {
                                        CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", it.elapsedSeconds))
                                    } ?: CarBidi.isolateLtr("--"),
                                    style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (best != null) CarColors.Amber else CarColors.TextMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (idx < ComprehensiveMilestoneDef.ALL_MILESTONES.lastIndex) {
                            HorizontalDivider(color = CarColors.BorderSubtle, thickness = 0.7.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchHeroBlock(
    labelArabic: String,
    elapsedSeconds: Double,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = labelArabic,
            style = Typography.labelMedium,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", elapsedSeconds)),
            style = CarTypography.NumericHero.copy(fontSize = 44.sp, lineHeight = 48.sp),
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LiveMetricsGridRow(
    speedKmh: Int,
    rpm: Int,
    distanceMeters: Float,
    peakRpm: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricMiniBox(
            label = "السرعة",
            value = CarBidi.formatInt(speedKmh),
            unit = "km/h",
            color = CarColors.Cyan,
            modifier = Modifier.weight(1f)
        )
        MetricMiniBox(
            label = "RPM",
            value = CarBidi.formatInt(rpm),
            unit = if (peakRpm > 0) "أعلى ${CarBidi.formatInt(peakRpm)}" else "دورة",
            color = CarColors.Amber,
            modifier = Modifier.weight(1f)
        )
        MetricMiniBox(
            label = "المسافة",
            value = CarBidi.formatDecimal(distanceMeters, 1),
            unit = "m",
            color = CarColors.Emerald,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricMiniBox(
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Background,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = CarTypography.NumericLarge,
                color = color,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = CarBidi.isolateLtr(unit),
                style = Typography.labelSmall,
                color = CarColors.TextMuted,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CollapsiblePerformanceCurveCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    title: String,
    points: List<PerformanceCurvePoint>,
    isBraking: Boolean
) {
    val accent = if (isBraking) CarColors.Crimson else CarColors.Cyan
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val maxSpeed = remember(points) {
        (points.maxOfOrNull { it.speedKmh } ?: 120f).coerceAtLeast(60f)
    }
    val maxTime = remember(points) {
        (points.maxOfOrNull { it.timeSec } ?: 1f).coerceAtLeast(0.5f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Charts,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (expanded) "إخفاء منحنى التسارع" else "إظهار منحنى التسارع",
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (points.isNotEmpty()) {
                            Text(
                                text = CarBidi.isolateLtr("0 → ${String.format(Locale.US, "%.2fs", maxTime)}"),
                                style = CarTypography.NumericSmall,
                                color = accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Icon(
                            imageVector = if (expanded) CarMindIcons.ChevronUp else CarMindIcons.ChevronDown,
                            contentDescription = null,
                            tint = CarColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (points.size < 2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CarColors.Background),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "سيظهر هنا منحنى السرعة مقابل الزمن فور انطلاق المحاولة",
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
                                modifier = Modifier.height(140.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(CarBidi.formatInt(maxSpeed.toInt()), style = Typography.labelSmall, color = CarColors.TextMuted)
                                Text(CarBidi.formatInt((maxSpeed * 0.5f).toInt()), style = Typography.labelSmall, color = CarColors.TextMuted)
                                Text(CarBidi.formatInt(0), style = Typography.labelSmall, color = CarColors.TextMuted)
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
                                val plotH = (h - padY * 2f).coerceAtLeast(4f)

                                for (f in floatArrayOf(0f, 0.5f, 1f)) {
                                    val y = padY + plotH * f
                                    drawLine(
                                        color = CarColors.BorderSubtle,
                                        start = Offset(0f, y),
                                        end = Offset(w, y),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = if (f == 0.5f) dashEffect else null
                                    )
                                }

                                val linePath = Path()
                                val fillPath = Path()
                                points.forEachIndexed { idx, pt ->
                                    val x = ((pt.timeSec / maxTime).coerceIn(0f, 1f)) * w
                                    val y = padY + plotH * (1f - (pt.speedKmh / maxSpeed).coerceIn(0f, 1f))
                                    if (idx == 0) {
                                        linePath.moveTo(x, y)
                                        fillPath.moveTo(x, padY + plotH)
                                        fillPath.lineTo(x, y)
                                    } else {
                                        linePath.lineTo(x, y)
                                        fillPath.lineTo(x, y)
                                    }
                                }
                                val lastX = ((points.last().timeSec / maxTime).coerceIn(0f, 1f)) * w
                                fillPath.lineTo(lastX, padY + plotH)
                                fillPath.close()

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                                        startY = padY,
                                        endY = padY + plotH
                                    )
                                )
                                drawPath(
                                    path = linePath,
                                    color = accent,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalBestStripCard(
    bestByTestKey: Map<String, PerformanceRunRecord>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.SurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "أفضل الأرقام القياسية الشخصية",
                style = Typography.titleSmall,
                color = CarColors.Amber,
                maxLines = 1,
                softWrap = false
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bestByTestKey.values.forEach { best ->
                    Surface(
                        color = CarColors.Background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = best.testTitleArabic,
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", best.elapsedSeconds)),
                                style = CarTypography.NumericMedium.copy(fontWeight = FontWeight.Bold),
                                color = CarColors.Amber,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${CarBidi.formatDecimal(best.distanceMeters, 1)} ${CarBidi.isolateLtr("m")}",
                                style = Typography.labelSmall,
                                color = CarColors.TextMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceHistoryRowCard(
    record: PerformanceRunRecord,
    isBestRecord: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US) }
    val dateStr = remember(record.timestampMillis) {
        if (record.timestampMillis > 0L) dateFormat.format(Date(record.timestampMillis)) else "--"
    }
    val accent = if (record.isBraking) CarColors.Crimson else CarColors.Cyan

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = if (isSelected) CarColors.SurfaceElevated else CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = when {
                isSelected -> accent
                isBestRecord -> CarColors.Amber.copy(alpha = 0.65f)
                else -> CarColors.Border
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = record.testTitleArabic,
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isBestRecord) {
                        Surface(
                            color = CarColors.AmberContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "أفضل رقم",
                                style = Typography.labelSmall,
                                color = CarColors.Amber,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (record.isSimulated) {
                        Surface(
                            color = CarColors.CyanContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "محاكاة",
                                style = Typography.labelSmall,
                                color = CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val subInfo = if (record.splits.isNotEmpty()) {
                    "${CarBidi.formatInt(record.splits.size)} مراحل • أقصى ${CarBidi.formatInt(record.maxSpeedKmh)} ${CarBidi.isolateLtr("km/h")} • ${CarBidi.isolateLtr(dateStr)}"
                } else {
                    "المسافة: ${CarBidi.formatDecimal(record.distanceMeters, 1)} ${CarBidi.isolateLtr("m")} • أعلى ${CarBidi.isolateLtr("RPM")}: ${CarBidi.formatInt(record.peakRpm)} • ${CarBidi.isolateLtr(dateStr)}"
                }
                Text(
                    text = subInfo,
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", record.elapsedSeconds)),
                style = CarTypography.NumericLarge,
                color = accent,
                maxLines = 1,
                softWrap = false
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Delete,
                    contentDescription = "حذف المحاولة",
                    tint = CarColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ConfirmClearPerformanceDialog(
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
                Text(
                    text = "تصفير سجل التسارع والكبح",
                    style = Typography.titleLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "هل تريد حذف جميع المحاولات والأرقام القياسية المحفوظة؟ لا يمكن التراجع عن هذا الإجراء.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        Text("نعم، صفّر السجل", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

private fun computeStageProgress(
    spec: ActivePerformanceSpec,
    currentSpeed: Int,
    currentDist: Float,
    phase: PerformancePhase
): Float = when (phase) {
    PerformancePhase.COMPLETED -> 1f
    PerformancePhase.IDLE, PerformancePhase.WAITING_PRECONDITION, PerformancePhase.ARMED -> 0f
    PerformancePhase.RUNNING -> {
        val targetDist = spec.targetDistanceMeters
        if (spec.isComprehensive) {
            (currentSpeed.toFloat() / 200f).coerceIn(0f, 1f)
        } else if (targetDist != null && targetDist > 0f) {
            (currentDist / targetDist).coerceIn(0f, 1f)
        } else {
            val span = abs(spec.targetSpeedKmh - spec.startSpeedKmh).toFloat().coerceAtLeast(1f)
            val delta = if (spec.isBraking) {
                (spec.startSpeedKmh - currentSpeed).toFloat()
            } else {
                (currentSpeed - spec.startSpeedKmh).toFloat()
            }
            (delta / span).coerceIn(0f, 1f)
        }
    }
}
