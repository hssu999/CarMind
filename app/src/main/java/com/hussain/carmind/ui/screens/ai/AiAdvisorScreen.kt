package com.hussain.carmind.ui.screens.ai

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.AiReportType
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureStatus
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.AiAdvisorTab
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

private enum class AiArchiveFilter(val titleArabic: String, val type: AiReportType?) {
    ALL("الكل", null),
    TRIP("الرحلات", AiReportType.TRIP),
    COMPREHENSIVE("شامل", AiReportType.COMPREHENSIVE),
    EMERGENCY("طوارئ", AiReportType.EMERGENCY)
}

/**
 * Phase 4 — CarMind AI Brain Screen (`AiAdvisorScreen`):
 * 1) Quick Emergency Capture card ("في شي مو طبيعي الحين! 🎙️") + pending sync counter & manual sync button
 * 2) Comprehensive Vehicle Health Report builder (last 15 or 30 trips -> Gemini Deep Model)
 * 3) Offline Archive of all Gemini AI reports (filterable, readable, shareable, deletable)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAdvisorScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val aiState = uiState.aiState
    var selectedArchiveFilter by rememberSaveable { mutableStateOf(AiArchiveFilter.ALL) }
    var comprehensiveTripCount by rememberSaveable { mutableIntStateOf(15) }
    var showClearArchiveConfirm by rememberSaveable { mutableStateOf(false) }
    var showAiConnectionTestDialog by rememberSaveable { mutableStateOf(false) }

    val pendingCaptures = remember(aiState.emergencyCaptures) {
        aiState.emergencyCaptures.filter { it.status == EmergencyCaptureStatus.PENDING }
    }
    val pendingWatchWarningTripsCount = remember(uiState.tripsState.trips) {
        uiState.tripsState.trips.count {
            !it.aiAnalyzed &&
                (it.healthStatus == TripHealthStatus.WATCH || it.healthStatus == TripHealthStatus.WARNING)
        }
    }
    val totalPendingSync = pendingCaptures.size + pendingWatchWarningTripsCount

    val filteredReports = remember(aiState.reports, selectedArchiveFilter) {
        val targetType = selectedArchiveFilter.type
        if (targetType == null) aiState.reports
        else aiState.reports.filter { it.type == targetType }
    }

    val shareTargetReport = aiState.selectedReportForDetail ?: filteredReports.firstOrNull() ?: aiState.reports.firstOrNull()

    val activeVehicleName = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "مستشار AI",
            subtitleArabic = "$activeVehicleName • أرشيف التقارير",
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "عقل CarMind والذكاء الاصطناعي",
            helpExplanationArabic = "• زر الطوارئ الصوتي: يلتقط آخر 30 ثانية من قراءات الحساسات + أكواد الأعطال مع تسجيلك الصوتي، وإذا لم يتوفر إنترنت يحفظها ويرسلها تلقائياً عند عودة الشبكة.\n• التقرير الشامل: يدمج آخر 15 أو 30 رحلة لاكتشاف الأعطال التدريجية عبر الموديل العميق.\n• المزامنة التلقائية: تحلل تلقائياً أي لقطة طوارئ معلّقة أو رحلة بحالة «متابعة/تنبيه» فور توفر الإنترنت دون استهلاك المفتاح على الرحلات السليمة.",
            helpTipArabic = "اضبط مفتاح Gemini API واختر موديلك المفضل (سريع/عميق) من شاشة الإعدادات.",
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = "اختبار اتصال الذكاء الاصطناعي (AI)",
                    icon = CarMindIcons.SparkAi,
                    tint = CarColors.Emerald,
                    onClick = {
                        dismiss()
                        showAiConnectionTestDialog = true
                        onAction(CarMindAction.TestGeminiConnection)
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "مشاركة المحادثة الحالية (Share)",
                    icon = CarMindIcons.ChatBubble,
                    tint = CarColors.Cyan,
                    enabled = uiState.batch3.aiChat.activeSession != null &&
                        uiState.batch3.aiChat.activeMessages.isNotEmpty(),
                    onClick = {
                        dismiss()
                        val s = uiState.batch3.aiChat.activeSession
                        val msgs = uiState.batch3.aiChat.activeMessages
                        if (s != null && msgs.isNotEmpty()) {
                            AndroidShareHelper.shareText(
                                context = context,
                                subject = s.title,
                                text = AndroidShareHelper.formatAiChatTranscriptForShare(
                                    session = s,
                                    messages = msgs,
                                    vehicleName = activeVehicleName
                                )
                            )
                        }
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "مشاركة آخر تقرير كنص (Share)",
                    icon = CarMindIcons.Share,
                    tint = CarColors.Cyan,
                    enabled = shareTargetReport != null,
                    onClick = {
                        dismiss()
                        shareTargetReport?.let { report ->
                            AndroidShareHelper.shareText(
                                context = context,
                                subject = report.title,
                                text = AndroidShareHelper.formatAiReportForShare(
                                    report = report,
                                    vehicleName = activeVehicleName
                                )
                            )
                        }
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "مسح كل الأرشيف (${CarBidi.formatInt(aiState.reports.size)})",
                    icon = CarMindIcons.Delete,
                    tint = CarColors.Crimson,
                    enabled = aiState.reports.isNotEmpty(),
                    onClick = {
                        dismiss()
                        showClearArchiveConfirm = true
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "إعدادات مفتاح وموديلات Gemini",
                    icon = CarMindIcons.Settings,
                    onClick = {
                        dismiss()
                        onAction(CarMindAction.SelectDestination(CarMindDestination.SETTINGS))
                    }
                )
            }
        )

        val selectedAiTab = uiState.batch3.aiChat.selectedTab
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiAdvisorTab.entries.forEach { tab ->
                val selected = tab == selectedAiTab
                FilterChip(
                    selected = selected,
                    onClick = { onAction(CarMindAction.SelectAiAdvisorTab(tab)) },
                    label = {
                        Text(
                            text = tab.titleArabic,
                            style = Typography.labelMedium,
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
                    border = BorderStroke(
                        1.dp,
                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                )
            }
        }

        when (selectedAiTab) {
            AiAdvisorTab.CHAT -> {
                AiChatTabSection(
                    uiState = uiState,
                    onAction = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            AiAdvisorTab.EMERGENCY_INSPECT -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.preferences.geminiApiKey.isBlank()) {
                        item(key = "ai_missing_key_banner") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = CarColors.AmberContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, CarColors.Amber)
                            ) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "مفتاح Gemini API غير مضبوط بعد",
                                            style = Typography.titleSmall,
                                            color = CarColors.Amber
                                        )
                                        Text(
                                            text = "أضف مفتاحك في الإعدادات لتفعيل التحليل الفوري والمزامنة التلقائية.",
                                            style = Typography.labelSmall,
                                            color = CarColors.TextPrimary
                                        )
                                    }
                                    Button(
                                        onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.SETTINGS)) },
                                        modifier = Modifier.heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CarColors.Amber,
                                            contentColor = CarColors.OnAmber
                                        )
                                    ) {
                                        Text("ضبط المفتاح", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "ai_emergency_card") {
                        EmergencySectionCard(
                            isOnline = aiState.isOnline,
                            isSyncing = aiState.isSyncing,
                            pendingEmergencyCount = pendingCaptures.size,
                            pendingTripsCount = pendingWatchWarningTripsCount,
                            totalPendingSync = totalPendingSync,
                            pendingCaptures = pendingCaptures,
                            onTriggerEmergency = { onAction(CarMindAction.OpenEmergencyCaptureModal) },
                            onTriggerInstantNoVoice = { onAction(CarMindAction.TriggerInstantEmergencyCheckNoVoice) },
                            onSyncNow = { onAction(CarMindAction.SyncPendingAiNow) },
                            onDeletePending = { id -> onAction(CarMindAction.DeleteEmergencyCapture(id)) }
                        )
                    }

                    item(key = "ai_comprehensive_card") {
                        ComprehensiveReportBuilderCard(
                            totalAvailableTrips = uiState.tripsState.trips.size,
                            selectedCount = comprehensiveTripCount,
                            deepModelId = uiState.preferences.geminiDeepModel,
                            isGenerating = aiState.isGeneratingComprehensive,
                            onSelectCount = { comprehensiveTripCount = it },
                            onGenerate = { onAction(CarMindAction.GenerateComprehensiveAiReport(comprehensiveTripCount)) }
                        )
                    }
                }
            }

            AiAdvisorTab.REPORTS_ARCHIVE -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

        // Section 3: Offline AI Reports Archive Header & Filter Chips
        item(key = "ai_archive_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أرشيف تقارير CarMind AI (أوفلاين)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "${CarBidi.formatInt(aiState.reports.size)} تقرير",
                        style = Typography.labelMedium,
                        color = CarColors.Cyan
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiArchiveFilter.entries.forEach { filter ->
                        val selected = filter == selectedArchiveFilter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedArchiveFilter = filter },
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            label = {
                                Text(filter.titleArabic, style = Typography.labelLarge, maxLines = 1, softWrap = false)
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
        }

        if (filteredReports.isEmpty()) {
            item(key = "ai_archive_empty") {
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
                            imageVector = CarMindIcons.SparkAi,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "لا توجد تقارير محفوظة في هذا التصنيف بعد",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "حلّل رحلة من سجل الرحلات، أو أنشئ تقريراً شاملاً، أو استخدم زر الطوارئ الصوتي.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredReports,
                key = { it.id }
            ) { report ->
                AiArchiveReportCard(
                    report = report,
                    onOpen = { onAction(CarMindAction.SelectAiReportForDetail(report)) },
                    onShare = {
                        AndroidShareHelper.shareText(
                            context = context,
                            subject = report.title,
                            text = AndroidShareHelper.formatAiReportForShare(
                                report = report,
                                vehicleName = activeVehicleName
                            )
                        )
                    },
                    onDelete = { onAction(CarMindAction.DeleteAiReport(report.id)) }
                )
            }
        }
            }
        }
        }
    }

    aiState.selectedReportForDetail?.let { detailReport ->
        AiReportDetailDialog(
            report = detailReport,
            onDismiss = { onAction(CarMindAction.SelectAiReportForDetail(null)) },
            onDiscussInChat = {
                onAction(CarMindAction.SelectAiReportForDetail(null))
                onAction(CarMindAction.DiscussReportInAiChat(detailReport))
            },
            onShare = {
                AndroidShareHelper.shareText(
                    context = context,
                    subject = detailReport.title,
                    text = AndroidShareHelper.formatAiReportForShare(
                        report = detailReport,
                        vehicleName = activeVehicleName
                    )
                )
            },
            onDelete = { onAction(CarMindAction.DeleteAiReport(detailReport.id)) }
        )
    }

    if (showClearArchiveConfirm) {
        RtlDialogShell(
            titleArabic = "مسح أرشيف تقارير AI",
            subtitleArabic = "سيتم حذف كافة تقارير الذكاء الاصطناعي المحفوظة لهذه السيارة نهائياً",
            onDismiss = { showClearArchiveConfirm = false },
            maxWidthDp = 420,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = { showClearArchiveConfirm = false }, shape = RoundedCornerShape(12.dp)) {
                        Text("إلغاء", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            showClearArchiveConfirm = false
                            onAction(CarMindAction.DeleteAllAiReports)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.OnDanger
                        )
                    ) {
                        Text("تأكيد مسح الأرشيف", maxLines = 1, softWrap = false)
                    }
                }
            }
        ) {
            Text(
                text = "هل تريد بالتأكيد حذف جميع التقارير (${CarBidi.formatInt(aiState.reports.size)} تقرير) من الأرشيف؟",
                style = Typography.bodyLarge,
                color = CarColors.TextPrimary
            )
        }
    }

    if (showAiConnectionTestDialog) {
        AiQuickConnectionTestDialog(
            hasApiKey = uiState.preferences.geminiApiKey.isNotBlank(),
            fastModelId = uiState.preferences.geminiFastModel,
            deepModelId = uiState.preferences.geminiDeepModel,
            isTesting = aiState.isTestingConnection,
            dualResult = aiState.dualConnectionTestResult,
            fallbackMessage = aiState.connectionTestMessage,
            fallbackSuccess = aiState.connectionTestSuccess,
            onRetest = { onAction(CarMindAction.TestGeminiConnection) },
            onOpenSettings = {
                showAiConnectionTestDialog = false
                onAction(CarMindAction.SelectDestination(CarMindDestination.SETTINGS))
            },
            onDismiss = { showAiConnectionTestDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiQuickConnectionTestDialog(
    hasApiKey: Boolean,
    fastModelId: String,
    deepModelId: String,
    isTesting: Boolean,
    dualResult: com.hussain.carmind.data.ai.DualConnectionTestResult?,
    fallbackMessage: String?,
    fallbackSuccess: Boolean?,
    onRetest: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    RtlDialogShell(
        titleArabic = "اختبار اتصال الذكاء الاصطناعي (Gemini)",
        subtitleArabic = "فحص مباشر من هذه الشاشة لحالة المفتاح واستجابة الموديل السريع والعميق",
        onDismiss = onDismiss,
        maxWidthDp = 460,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hasApiKey || (dualResult != null && !dualResult.allSuccess) || fallbackSuccess == false) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Amber),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
                    ) {
                        Text("إعدادات المفتاح", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = onRetest,
                    enabled = !isTesting && hasApiKey,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                ) {
                    Text(
                        text = if (isTesting) "جاري الفحص..." else "إعادة الاختبار",
                        style = Typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!hasApiKey) {
                Surface(
                    color = CarColors.AmberContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Amber)
                ) {
                    Text(
                        text = "لم يتم إدخال مفتاح Gemini API حتى الآن. افتح الإعدادات لإضافة المفتاح ثم أعد الاختبار.",
                        style = Typography.bodyMedium,
                        color = CarColors.Amber,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (isTesting) {
                Surface(
                    color = CarColors.SurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = CarColors.Cyan
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "جاري فحص الاتصال بخادم Gemini...",
                                style = Typography.titleSmall,
                                color = CarColors.TextPrimary
                            )
                            Text(
                                text = "${CarBidi.isolateLtr(fastModelId)} • ${CarBidi.isolateLtr(deepModelId)}",
                                style = Typography.labelSmall,
                                color = CarColors.Cyan
                            )
                        }
                    }
                }
            } else if (dualResult != null) {
                AiModelHealthRow(
                    title = "الموديل السريع (محادثة / رحلات)",
                    modelId = dualResult.fastModelId,
                    success = dualResult.fastSuccess,
                    latencyMs = dualResult.fastLatencyMs,
                    message = dualResult.fastMessage
                )
                AiModelHealthRow(
                    title = "الموديل العميق (تقارير شاملة / طوارئ)",
                    modelId = dualResult.deepModelId,
                    success = dualResult.deepSuccess,
                    latencyMs = dualResult.deepLatencyMs,
                    message = dualResult.deepMessage
                )
            } else if (!fallbackMessage.isNullOrBlank()) {
                val ok = fallbackSuccess == true
                Surface(
                    color = if (ok) CarColors.EmeraldContainer else CarColors.CrimsonContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (ok) CarColors.Emerald else CarColors.Crimson)
                ) {
                    Text(
                        text = CarBidi.isolateTechnicalTokensInArabicText(fallbackMessage),
                        style = Typography.bodyMedium,
                        color = if (ok) CarColors.Emerald else CarColors.Crimson,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiModelHealthRow(
    title: String,
    modelId: String,
    success: Boolean,
    latencyMs: Long,
    message: String
) {
    val accent = if (success) CarColors.Emerald else CarColors.Crimson
    val bg = if (success) CarColors.EmeraldContainer else CarColors.CrimsonContainer
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (success) "✅ $title" else "❌ $title",
                    style = Typography.titleSmall,
                    color = accent
                )
                if (latencyMs > 0L) {
                    Text(
                        text = CarBidi.isolateLtr("${latencyMs} ms"),
                        style = CarTypography.NumericSmall,
                        color = accent
                    )
                }
            }
            Text(
                text = CarBidi.isolateLtr(modelId),
                style = Typography.labelSmall,
                color = CarColors.TextPrimary
            )
            Text(
                text = CarBidi.isolateTechnicalTokensInArabicText(message),
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmergencySectionCard(
    isOnline: Boolean,
    isSyncing: Boolean,
    pendingEmergencyCount: Int,
    pendingTripsCount: Int,
    totalPendingSync: Int,
    pendingCaptures: List<EmergencyCaptureRecord>,
    onTriggerEmergency: () -> Unit,
    onTriggerInstantNoVoice: () -> Unit,
    onSyncNow: () -> Unit,
    onDeletePending: (Long) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الطوارئ السريعة والمزامنة",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                Surface(
                    color = if (isOnline) CarColors.EmeraldContainer else CarColors.AmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isOnline) "متصل بالإنترنت" else "وضع أوفلاين",
                        style = Typography.labelSmall,
                        color = if (isOnline) CarColors.Emerald else CarColors.Amber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onTriggerEmergency,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarColors.Crimson,
                    contentColor = CarColors.TextPrimary
                )
            ) {
                Icon(
                    imageVector = CarMindIcons.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "في شي مو طبيعي الحين! 🎙️",
                    style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = onTriggerInstantNoVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
            ) {
                Icon(
                    imageVector = CarMindIcons.SparkAi,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "فحص فوري (بدون صوت)",
                    style = Typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "المعلّق للمزامنة: ${CarBidi.formatInt(pendingEmergencyCount)} طوارئ • ${CarBidi.formatInt(pendingTripsCount)} رحلات متابعة/تنبيه",
                        style = Typography.labelMedium,
                        color = if (totalPendingSync > 0) CarColors.Amber else CarColors.TextSecondary
                    )
                    Text(
                        text = "تتم المزامنة تلقائياً فور توفر الإنترنت.",
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }

                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing && totalPendingSync > 0,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (totalPendingSync > 0) CarColors.Cyan else CarColors.BorderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = CarColors.Cyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("جاري المزامنة...", style = Typography.labelMedium)
                    } else {
                        Icon(imageVector = CarMindIcons.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مزامنة المعلّق الآن", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (pendingCaptures.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pendingCaptures.forEach { capture ->
                        Surface(
                            color = CarColors.Background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (capture.userNote.isNotBlank()) {
                                            capture.userNote
                                        } else {
                                            "لقطة طوارئ ${if (!capture.audioFilePath.isNullOrBlank()) "(صوت + 30ث)" else "(30ث)"}"
                                        },
                                        style = Typography.labelLarge,
                                        color = CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${TripUiHelpers.formatTimestamp(capture.capturedAtMs)} • بانتظار الإنترنت",
                                        style = Typography.labelSmall,
                                        color = CarColors.Amber
                                    )
                                }
                                IconButton(
                                    onClick = { onDeletePending(capture.id) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = CarMindIcons.Delete,
                                        contentDescription = "حذف اللقطة المعلّقة",
                                        tint = CarColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComprehensiveReportBuilderCard(
    totalAvailableTrips: Int,
    selectedCount: Int,
    deepModelId: String,
    isGenerating: Boolean,
    onSelectCount: (Int) -> Unit,
    onGenerate: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.SparkAi,
                        contentDescription = null,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "تقرير صحة السيارة الشامل",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                }
                Text(
                    text = CarBidi.isolateLtr(deepModelId),
                    style = Typography.labelSmall,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "يدمج ملخصات رحلاتك واتجاهات الحرارة و STFT / LTFT و MAF والأعطال لتقييم ميكانيكي عميق للمحرك.",
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                listOf(15, 30).forEach { count ->
                    val selected = selectedCount == count
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCount(count) },
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                text = "آخر ${CarBidi.formatInt(count)} رحلة",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.Background,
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
                Text(
                    text = "(المتوفر: ${CarBidi.formatInt(totalAvailableTrips)} رحلة)",
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted
                )
            }

            Button(
                onClick = onGenerate,
                enabled = !isGenerating && totalAvailableTrips > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarColors.Cyan,
                    contentColor = CarColors.OnAccent
                )
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = CarColors.Background
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جاري إعداد التقرير الشامل...", style = Typography.titleSmall, maxLines = 1, softWrap = false)
                } else {
                    Icon(imageVector = CarMindIcons.SparkAi, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إنشاء تقرير شامل", style = Typography.titleSmall, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiArchiveReportCard(
    report: AiReportRecord,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val (sevColor, sevBg) = severityColors(report.severity)
    val typeAccent = when (report.type) {
        AiReportType.EMERGENCY -> CarColors.Crimson
        AiReportType.COMPREHENSIVE -> CarColors.Cyan
        AiReportType.TRIP -> CarColors.Emerald
    }

    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (report.severity == AiSeverityLevel.HIGH) CarColors.Crimson.copy(alpha = 0.7f) else CarColors.Border
        )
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
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = typeAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = report.type.titleArabic,
                            style = Typography.labelSmall,
                            color = typeAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = sevBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(sevColor))
                            Text(
                                text = report.severity.titleArabic,
                                style = Typography.labelSmall,
                                color = sevColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = CarMindIcons.Share,
                            contentDescription = "مشاركة التقرير",
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = CarMindIcons.Delete,
                            contentDescription = "حذف التقرير",
                            tint = CarColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = report.title,
                style = Typography.titleSmall,
                color = CarColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = CarBidi.isolateTechnicalTokensInArabicText(report.reportText),
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = TripUiHelpers.formatTimestamp(report.createdAtMs),
                    style = CarTypography.NumericSmall,
                    color = CarColors.TextMuted
                )
                Text(
                    text = CarBidi.isolateLtr(report.modelUsed),
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiReportDetailDialog(
    report: AiReportRecord,
    onDismiss: () -> Unit,
    onDiscussInChat: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val (sevColor, sevBg) = severityColors(report.severity)
    RtlDialogShell(
        titleArabic = report.title,
        subtitleArabic = "${report.type.titleArabic} • ${TripUiHelpers.formatTimestamp(report.createdAtMs)}",
        onDismiss = onDismiss,
        maxWidthDp = 620,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = CarMindIcons.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حذف", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("مشاركة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onDiscussInChat,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.CyanContainer,
                        contentColor = CarColors.Cyan
                    ),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = CarMindIcons.ChatBubble, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ناقش هذا التقرير 💬", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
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
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = sevBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, sevColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مستوى الخطورة: ${report.severity.titleArabic}",
                        style = Typography.titleSmall,
                        color = sevColor
                    )
                    Text(
                        text = CarBidi.isolateLtr(report.modelUsed),
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }
            }

            Text(
                text = CarBidi.isolateTechnicalTokensInArabicText(report.reportText),
                style = Typography.bodyLarge,
                color = CarColors.TextPrimary
            )
        }
    }
}

private fun severityColors(level: AiSeverityLevel): Pair<Color, Color> = when (level) {
    AiSeverityLevel.HIGH -> CarColors.Crimson to CarColors.CrimsonContainer
    AiSeverityLevel.MEDIUM -> CarColors.Amber to CarColors.AmberContainer
    AiSeverityLevel.LOW -> CarColors.Emerald to CarColors.EmeraldContainer
}
