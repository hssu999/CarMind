package com.hussain.carmind.ui.screens.dtc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hussain.carmind.domain.obd.DtcDictionary
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.obd.DtcSeverity
import com.hussain.carmind.domain.obd.DtcStatus
import com.hussain.carmind.domain.obd.FreezeFrameSnapshot
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DtcFilterTab
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Diagnostic Trouble Codes (DTC Modes 03, 07, 0A) & Freeze Frame (Mode 02) screen,
 * featuring offline Arabic+English dictionary, SAE J2012 fallback decoder, mandatory engine-on
 * clear safety warning, and Mock fault simulation button.
 */
@Composable
fun DtcScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    val context = LocalContext.current
    val dtcState = uiState.dtcState
    val scanResult = dtcState.lastScanResult
    var guideExpanded by rememberSaveable { mutableStateOf(false) }

    val allRecords = remember(scanResult) {
        if (scanResult == null) emptyList()
        else scanResult.confirmed + scanResult.pending + scanResult.permanent
    }

    val filteredRecords = remember(scanResult, dtcState.selectedFilter) {
        if (scanResult == null) {
            emptyList()
        } else {
            when (dtcState.selectedFilter) {
                DtcFilterTab.ALL -> scanResult.confirmed + scanResult.pending + scanResult.permanent
                DtcFilterTab.CONFIRMED -> scanResult.confirmed
                DtcFilterTab.PENDING -> scanResult.pending
                DtcFilterTab.PERMANENT -> scanResult.permanent
            }
        }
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
                titleArabic = "الأعطال",
                subtitleArabic = "قاموس أوفلاين (${CarBidi.formatInt(DtcDictionary.dictionarySize)}+ كود) + ${CarBidi.isolateLtr("SAE J2012")}",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "فحص الأعطال (DTC) والبيانات المجمدة",
                helpExplanationArabic = "يقرأ أكواد الأعطال المؤكدة (Mode 03) والمؤقتة (Mode 07) والدائمة (Mode 0A) مع لقطة البيانات المجمدة (Freeze Frame) لحظة تسجيل العطل.",
                helpTipArabic = "قبل مسح الأعطال (Mode 04)، تأكد أن مفتاح التشغيل على وضع ON والمحرك مطفأ، واحفظ الأكواد أو عالج سببها أولاً.",
                overflowMenuContent = { dismiss ->
                    CarOverflowMenuItem(
                        title = "مشاركة تقرير الأعطال كنص (Share)",
                        icon = CarMindIcons.Share,
                        tint = CarColors.Cyan,
                        onClick = {
                            dismiss()
                            val reportText = AndroidShareHelper.formatDtcReport(
                                scanResult = scanResult,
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
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "dtc_guide_card") {
                DtcTypesGuideCard(
                    expanded = guideExpanded,
                    onToggle = { guideExpanded = !guideExpanded }
                )
            }

            item(key = "dtc_header_card") {
                DtcHeaderCard(
                    uiState = uiState,
                    confirmedCount = scanResult?.confirmed?.size ?: 0,
                    pendingCount = scanResult?.pending?.size ?: 0,
                    permanentCount = scanResult?.permanent?.size ?: 0,
                    onAction = onAction
                )
            }

            dtcState.errorMessage?.let { err ->
                item(key = "dtc_error_banner") {
                    Surface(
                        color = CarColors.CrimsonContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Warning,
                                contentDescription = null,
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = err,
                                style = Typography.bodyMedium,
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                }
            }

            if (!dtcState.hasScannedOnce && !dtcState.isScanning) {
                item(key = "dtc_prompt_scan") {
                    DtcPromptScanCard(
                        isConnected = uiState.isConnected,
                        onScan = { onAction(CarMindAction.ScanDtcs) }
                    )
                }
            } else if (dtcState.isScanning && scanResult == null) {
                item(key = "dtc_scanning_progress") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CarColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CarColors.Border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = CarColors.Cyan)
                            Text(
                                text = "جاري فحص كمبيوتر السيارة (${CarBidi.isolateLtr("Mode 03 / 07 / 0A / 02")})...",
                                style = Typography.titleMedium,
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                }
            } else {
                val freezeFrame = scanResult?.freezeFrame
                if (freezeFrame != null && freezeFrame.hasAnyData) {
                    item(key = "freeze_frame_card") {
                        FreezeFrameCard(freezeFrame = freezeFrame)
                    }
                }

                if (allRecords.isEmpty()) {
                    item(key = "healthy_card") {
                        DtcHealthyEmptyCard(isMockMode = uiState.isMockMode)
                    }
                } else if (filteredRecords.isEmpty()) {
                    item(key = "empty_filter_card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CarColors.Border)
                        ) {
                            Text(
                                text = "لا توجد أعطال ضمن التصنيف المحدد (${dtcState.selectedFilter.titleArabic}).",
                                style = Typography.bodyLarge,
                                color = CarColors.TextSecondary,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredRecords,
                        key = { "${it.status.name}_${it.code}" }
                    ) { record ->
                        DtcFaultDetailCard(record = record)
                    }
                }
            }
        }
    }

    if (dtcState.showClearConfirmDialog) {
        ClearDtcSafetyDialog(
            currentRpm = uiState.telemetry.rpm,
            isClearing = dtcState.isClearing,
            onDismiss = { onAction(CarMindAction.DismissClearDtcsDialog) },
            onConfirm = { onAction(CarMindAction.ConfirmClearDtcs) }
        )
    }
}

@Composable
private fun DtcTypesGuideCard(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.HelpQuestion,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ما الفرق بين الأكواد المؤكدة والمؤقتة والدائمة؟",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) CarMindIcons.ChevronUp else CarMindIcons.ChevronDown,
                        contentDescription = if (expanded) "طي" else "توسيع",
                        tint = CarColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DtcTypeGuideLine(
                        badge = "مؤكدة",
                        accent = CarColors.Crimson,
                        description = "عطل ثابت شغّل لمبة المكينة."
                    )
                    DtcTypeGuideLine(
                        badge = "مؤقتة",
                        accent = CarColors.Amber,
                        description = "ظهرت مرة واحدة وتحت المراقبة."
                    )
                    DtcTypeGuideLine(
                        badge = "دائمة",
                        accent = CarColors.Cyan,
                        description = "أرشيف لا يُمسح إلا بعد الإصلاح ودورات قيادة سليمة."
                    )
                }
            }
        }
    }
}

@Composable
private fun DtcTypeGuideLine(
    badge: String,
    accent: Color,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = accent.copy(alpha = 0.16f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
        ) {
            Text(
                text = badge,
                style = Typography.labelSmall,
                color = accent,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Text(
            text = description,
            style = Typography.bodyMedium,
            color = CarColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DtcHeaderCard(
    uiState: CarMindUiState,
    confirmedCount: Int,
    pendingCount: Int,
    permanentCount: Int,
    onAction: (CarMindAction) -> Unit
) {
    val dtcState = uiState.dtcState
    val totalCount = confirmedCount + pendingCount + permanentCount

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                        onClick = { onAction(CarMindAction.ScanDtcs) },
                        enabled = uiState.isConnected && !dtcState.isScanning && !dtcState.isClearing,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        if (dtcState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CarColors.OnAccent
                            )
                        } else {
                            Icon(
                                imageVector = CarMindIcons.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (dtcState.isScanning) "جاري الفحص..." else "فحص الأعطال الآن",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = { onAction(CarMindAction.RequestClearDtcsDialog) },
                        enabled = uiState.isConnected && !dtcState.isScanning && !dtcState.isClearing,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مسح الأعطال (${CarBidi.isolateLtr("Mode 04")})",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (uiState.isMockMode) {
                        OutlinedButton(
                            onClick = { onAction(CarMindAction.SimulateSampleDtcs) },
                            enabled = !dtcState.isScanning && !dtcState.isClearing,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.8f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.DtcFaults,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "محاكاة عطل تجريبي",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
            }

            // Filter Chips + Counts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabsWithCounts = listOf(
                    DtcFilterTab.ALL to totalCount,
                    DtcFilterTab.CONFIRMED to confirmedCount,
                    DtcFilterTab.PENDING to pendingCount,
                    DtcFilterTab.PERMANENT to permanentCount
                )
                tabsWithCounts.forEach { (tab, count) ->
                    val selected = dtcState.selectedFilter == tab
                    val activeAccent = when (tab) {
                        DtcFilterTab.CONFIRMED -> CarColors.Crimson
                        DtcFilterTab.PENDING -> CarColors.Amber
                        else -> CarColors.Cyan
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onAction(CarMindAction.SelectDtcFilter(tab)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                text = "${tab.titleArabic} (${CarBidi.formatInt(count)})",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.SurfaceElevated,
                            labelColor = CarColors.TextSecondary,
                            selectedContainerColor = activeAccent.copy(alpha = 0.18f),
                            selectedLabelColor = activeAccent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CarColors.Border,
                            selectedBorderColor = activeAccent
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DtcPromptScanCard(
    isConnected: Boolean,
    onScan: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = CarMindIcons.DtcFaults,
                contentDescription = null,
                tint = CarColors.Cyan,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = if (isConnected) "جاهز لقراءة أكواد الأعطال" else "بانتظار الاتصال بمحول OBD2",
                style = Typography.titleLarge,
                color = CarColors.TextPrimary
            )
            Text(
                text = "يدعم قراءة الأعطال المؤكدة (Mode 03)، المؤقتة (Mode 07)، الدائمة (Mode 0A)، والبيانات المجمدة (Mode 02).",
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )
            if (isConnected) {
                Button(
                    onClick = onScan,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("بدء الفحص الشامل", style = Typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun DtcHealthyEmptyCard(isMockMode: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.EmeraldContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = CarMindIcons.CheckCircle,
                contentDescription = null,
                tint = CarColors.Emerald,
                modifier = Modifier.size(38.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "السيارة سليمة — لا توجد أي أعطال مسجلة",
                    style = Typography.titleMedium,
                    color = CarColors.Emerald
                )
                Text(
                    text = if (isMockMode) {
                        "لم يتم رصد أكواد مؤكدة أو مؤقتة. يمكنك الضغط على «محاكاة عطل تجريبي» لاختبار قراءة الأعطال ومسحها."
                    } else {
                        "تم فحص الأوضاع ${CarBidi.isolateLtr("03 / 07 / 0A")} والنتيجة نظيفة بالكامل."
                    },
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun DtcFaultDetailCard(record: DtcRecord) {
    val info = record.info
    var expanded by remember(record.code, record.status) { mutableStateOf(true) }

    val statusColor = when (record.status) {
        DtcStatus.CONFIRMED -> CarColors.Crimson
        DtcStatus.PENDING -> CarColors.Amber
        DtcStatus.PERMANENT -> CarColors.Cyan
    }
    val statusBg = when (record.status) {
        DtcStatus.CONFIRMED -> CarColors.CrimsonContainer
        DtcStatus.PENDING -> CarColors.AmberContainer
        DtcStatus.PERMANENT -> CarColors.CyanContainer
    }
    val severityColor = when (info.severity) {
        DtcSeverity.CRITICAL -> CarColors.Crimson
        DtcSeverity.HIGH -> if (CarColors.IsLight) Color(0xFFEA580C) else Color(0xFFFF6D00)
        DtcSeverity.MEDIUM -> CarColors.Amber
        DtcSeverity.LOW -> CarColors.Emerald
    }

    Surface(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, statusColor)
                    ) {
                        Text(
                            text = CarBidi.isolateLtr(record.code),
                            style = CarTypography.NumericMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = statusColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        color = statusBg.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${record.status.shortArabic} • ${CarBidi.isolateLtr(record.status.modeLabel)}",
                            style = Typography.labelMedium,
                            color = statusColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = severityColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "الخطورة: ${info.severity.titleArabic}",
                            style = Typography.labelSmall,
                            color = severityColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) CarMindIcons.ChevronUp else CarMindIcons.ChevronDown,
                    contentDescription = if (expanded) "طي التفاصيل" else "عرض التفاصيل",
                    tint = CarColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = info.titleArabic,
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )

            Text(
                text = CarBidi.isolateLtr(info.titleEnglish),
                style = Typography.labelMedium,
                color = CarColors.Cyan
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = CarColors.SurfaceElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = info.subsystemArabic,
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (!info.isKnownInDictionary) {
                    Surface(
                        color = CarColors.CyanContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "تحليل ${CarBidi.isolateLtr("SAE")} تلقائي",
                            style = Typography.labelSmall,
                            color = CarColors.Cyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (expanded) {
                Text(
                    text = info.descriptionArabic,
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary
                )

                if (info.possibleCausesArabic.isNotEmpty()) {
                    Surface(
                        color = CarColors.Background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "الأسباب المحتملة والفحوصات المقترحة:",
                                style = Typography.labelLarge,
                                color = CarColors.Amber
                            )
                            info.possibleCausesArabic.forEach { cause ->
                                Text(
                                    text = "• $cause",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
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
private fun FreezeFrameCard(freezeFrame: FreezeFrameSnapshot) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.SurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "البيانات المجمدة لحظة وقوع العطل (${CarBidi.isolateLtr("Freeze Frame - Mode 02")})",
                        style = Typography.titleMedium,
                        color = CarColors.Cyan
                    )
                    Text(
                        text = "ظروف تشغيل المحرك المسجلة وقت التقاط العطل",
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary
                    )
                }

                freezeFrame.causingDtcCode?.let { dtc ->
                    Surface(
                        color = CarColors.CrimsonContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson)
                    ) {
                        Text(
                            text = "المسبب: ${CarBidi.isolateLtr(dtc)}",
                            style = Typography.labelLarge,
                            color = CarColors.Crimson,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            val cells = listOf(
                Triple("حمل المحرك", "0204", freezeFrame.engineLoadPercent?.let { "${CarBidi.formatDecimal(it, 1)} %" }),
                Triple("حرارة التبريد", "0205", freezeFrame.coolantTempC?.let { "${CarBidi.formatInt(it)} °C" }),
                Triple("تصحيح قصير STFT", "0206", freezeFrame.stftPercent?.let { CarBidi.formatSignedDecimal(it, 1, "%") }),
                Triple("تصحيح طويل LTFT", "0207", freezeFrame.ltftPercent?.let { CarBidi.formatSignedDecimal(it, 1, "%") }),
                Triple("دورات المحرك", "020C", freezeFrame.rpm?.let { "${CarBidi.formatInt(it)} RPM" }),
                Triple("سرعة السيارة", "020D", freezeFrame.speedKmh?.let { "${CarBidi.formatInt(it)} km/h" }),
                Triple("تدفق الهواء MAF", "0210", freezeFrame.mafGramsPerSec?.let { "${CarBidi.formatDecimal(it, 2)} g/s" }),
                Triple("فتحة الثروتل", "0211", freezeFrame.throttlePositionPercent?.let { "${CarBidi.formatDecimal(it, 1)} %" })
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = when {
                    maxWidth < 340.dp -> 1
                    maxWidth >= 680.dp -> 4
                    else -> 2
                }
                val rows = cells.chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowCells ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCells.forEach { (title, pid, valText) ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    color = CarColors.Background,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = title,
                                                style = Typography.labelSmall,
                                                color = CarColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = CarBidi.isolateLtr(pid),
                                                style = Typography.labelSmall,
                                                color = CarColors.TextMuted
                                            )
                                        }
                                        Text(
                                            text = valText?.let(CarBidi::isolateLtr) ?: CarBidi.isolateLtr("--"),
                                            style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (valText != null) CarColors.TextPrimary else CarColors.TextMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            repeat(cols - rowCells.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearDtcSafetyDialog(
    currentRpm: Int,
    isClearing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isEngineRunning = currentRpm > 0
    Dialog(onDismissRequest = { if (!isClearing) onDismiss() }) {
        Surface(
            color = CarColors.Surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, if (isEngineRunning) CarColors.Crimson else CarColors.Amber)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Warning,
                        contentDescription = null,
                        tint = if (isEngineRunning) CarColors.Crimson else CarColors.Amber,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "تأكيد مسح الأعطال (${CarBidi.isolateLtr("Mode 04")})",
                        style = Typography.titleLarge,
                        color = CarColors.TextPrimary
                    )
                }

                if (isEngineRunning) {
                    Surface(
                        color = CarColors.CrimsonContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Crimson)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "تحذير أمان: المحرك يعمل حالياً (${CarBidi.formatInt(currentRpm)} ${CarBidi.isolateLtr("RPM")})!",
                                style = Typography.titleSmall,
                                color = CarColors.Crimson
                            )
                            Text(
                                text = "يُوصى بإطفاء المحرك وإبقاء مفتاح التشغيل (السويتش) على وضع التشغيل (ON) فقط قبل مسح الأعطال، لتجنب فشل المسح أو أخطاء وحدة التحكم.",
                                style = Typography.bodyMedium,
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                } else {
                    Surface(
                        color = CarColors.EmeraldContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "حالة المحرك مثالية للمسح (RPM = 0). تأكد أن السويتش في وضع التشغيل (ON).",
                            style = Typography.bodyMedium,
                            color = CarColors.Emerald,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Text(
                    text = "سيؤدي هذا الإجراء إلى مسح الأكواد المؤكدة والمؤقتة وإطفاء لمبة Check Engine وحذف البيانات المجمدة وتصفير جاهزية الفحص البيئي (Readiness Monitors).",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isClearing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", style = Typography.labelLarge)
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !isClearing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        if (isClearing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CarColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (isClearing) "جاري المسح..." else "نعم، امسح الأعطال",
                            style = Typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
