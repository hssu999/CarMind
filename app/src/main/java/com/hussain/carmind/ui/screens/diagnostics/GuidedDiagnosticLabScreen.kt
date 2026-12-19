package com.hussain.carmind.ui.screens.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.diagnostics.GuidedTestLiveProgress
import com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestStatus
import com.hussain.carmind.domain.diagnostics.GuidedTestType
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Interactive 5-test Guided Diagnostic Lab screen rendered inside `DiagnosticsHubScreen`.
 * Uses a single unified [LazyColumn] and never wraps button labels vertically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuidedDiagnosticLabScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val lab = uiState.batch3.guidedLab
    val live = lab.liveProgress
    val isRunning = live?.isRunning == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "lab_intro_card") {
            Surface(
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "مختبر الفحوصات الموجهة الـ 5",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "اختر أي فحص عملي واضغط «بدء الفحص» لتظهر لك خطوات موقتة خطوة بخطوة مع قراءة الحساسات الحية وحفظ التقييم في سجل السيارة.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                    if (!uiState.isConnected) {
                        Text(
                            text = "تنبيه: يرجى الاتصال بمحول OBD أو تفعيل وضع المحاكي للبدء.",
                            style = Typography.labelMedium,
                            color = CarColors.Amber
                        )
                    }
                }
            }
        }

        if (live != null && isRunning) {
            item(key = "lab_live_runner") {
                GuidedLiveStepCard(
                    progress = live,
                    onCancel = { onAction(CarMindAction.CancelGuidedTest) }
                )
            }
        }

        lab.latestResult?.let { latest ->
            item(key = "lab_latest_result") {
                GuidedResultCard(
                    record = latest,
                    isHighlight = true,
                    onDelete = null
                )
            }
        }

        item(key = "lab_tests_hdr") {
            Text(
                text = "اختر الفحص المطلوب",
                style = Typography.titleSmall,
                color = CarColors.TextPrimary
            )
        }

        items(
            items = GuidedTestType.entries,
            key = { "test_option_${it.dbKey}" }
        ) { type ->
            val selected = type == lab.selectedTestType
            val lastForType = lab.resultsHistory.firstOrNull { it.testType == type }
            Surface(
                onClick = { if (!isRunning) onAction(CarMindAction.SelectGuidedTestType(type)) },
                color = if (selected) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = type.titleArabic,
                            style = Typography.titleSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = CarColors.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = CarBidi.isolateLtr("~${type.estimatedSeconds}s"),
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = type.subtitleArabic,
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        if (lastForType != null) {
                            val badgeCol = statusColor(lastForType.status)
                            Text(
                                text = "آخر نتيجة: ${lastForType.status.badgeEmoji} ${lastForType.status.labelArabic}",
                                style = Typography.labelMedium,
                                color = badgeCol,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Text(
                                text = "لم يُجرَ بعد",
                                style = Typography.labelSmall,
                                color = CarColors.TextMuted
                            )
                        }

                        Button(
                            onClick = { onAction(CarMindAction.StartGuidedTest(type)) },
                            enabled = !isRunning && uiState.isConnected,
                            modifier = Modifier.heightIn(min = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = CarMindIcons.PlaySimulator, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بدء الفحص", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        if (lab.resultsHistory.isNotEmpty()) {
            item(key = "lab_history_hdr") {
                Text(
                    text = "سجل نتائج الفحوصات الموجهة (${CarBidi.formatInt(lab.resultsHistory.size)})",
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary
                )
            }
            items(
                items = lab.resultsHistory.take(15),
                key = { "guided_hist_${it.id}" }
            ) { rec ->
                GuidedResultCard(
                    record = rec,
                    isHighlight = false,
                    onDelete = { onAction(CarMindAction.DeleteGuidedTestResult(rec.id)) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidedLiveStepCard(
    progress: GuidedTestLiveProgress,
    onCancel: () -> Unit
) {
    Surface(
        color = CarColors.CyanContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, CarColors.Cyan),
        modifier = Modifier.fillMaxWidth()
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
                Text(
                    text = progress.testType.titleArabic,
                    style = Typography.titleSmall,
                    color = CarColors.Cyan,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = CarColors.Background,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = CarBidi.isolateLtr("${progress.secondsRemainingInStep}s"),
                        style = CarTypography.NumericMedium.copy(fontWeight = FontWeight.Bold),
                        color = CarColors.Amber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress.overallProgress },
                color = CarColors.Cyan,
                trackColor = CarColors.GaugeTrack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Text(
                text = "(${progress.currentStepIndex + 1}/${progress.totalSteps}) ${progress.stepInstructionArabic}",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )
            Text(
                text = progress.stepTipArabic,
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )

            if (progress.liveReadings.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    progress.liveReadings.forEach { (label, value) ->
                        Surface(
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CarColors.BorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(text = label, style = Typography.labelSmall, color = CarColors.TextSecondary)
                                Text(text = value, style = CarTypography.NumericSmall, color = CarColors.TextPrimary)
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                ) {
                    Text("إلغاء الفحص", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidedResultCard(
    record: GuidedTestResultRecord,
    isHighlight: Boolean,
    onDelete: (() -> Unit)?
) {
    val accent = statusColor(record.status)
    val bg = when (record.status) {
        GuidedTestStatus.PASS -> CarColors.EmeraldContainer.copy(alpha = 0.45f)
        GuidedTestStatus.WATCH -> CarColors.AmberContainer.copy(alpha = 0.45f)
        GuidedTestStatus.FAIL -> CarColors.CrimsonContainer.copy(alpha = 0.55f)
    }

    Surface(
        color = if (isHighlight) bg else CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isHighlight) accent else CarColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = record.testType.titleArabic,
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = TripUiHelpers.formatTimestamp(record.timestampMs),
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "${record.status.badgeEmoji} ${record.status.labelArabic}",
                            style = Typography.labelMedium,
                            color = accent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(imageVector = CarMindIcons.Delete, contentDescription = "حذف", tint = CarColors.Crimson)
                        }
                    }
                }
            }

            Text(
                text = CarBidi.isolateTechnicalTokensInArabicText(record.summaryArabic),
                style = Typography.bodyMedium,
                color = CarColors.TextPrimary
            )

            if (record.metricsMap.isNotEmpty()) {
                HorizontalDivider(color = CarColors.BorderSubtle.copy(alpha = 0.5f))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    record.metricsMap.forEach { (k, v) ->
                        Surface(
                            color = CarColors.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Text(text = k, style = Typography.labelSmall, color = CarColors.TextSecondary)
                                Text(text = v, style = CarTypography.NumericSmall, color = CarColors.Cyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun statusColor(status: GuidedTestStatus) = when (status) {
    GuidedTestStatus.PASS -> CarColors.Emerald
    GuidedTestStatus.WATCH -> CarColors.Amber
    GuidedTestStatus.FAIL -> CarColors.Crimson
}
