package com.hussain.carmind.ui.screens.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.dashboard.carOutlinedFieldColors
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Quick one-handed Voice Emergency Modal ("في شي مو طبيعي الحين!").
 * Captures the last 30s live telemetry buffer + active DTCs, allows recording up to 30s AAC audio,
 * and either sends immediately to Gemini or saves locally for automatic background sync.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencyCaptureDialog(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit
) {
    val draft = uiState.aiState.emergencyDraft ?: return
    val aiState = uiState.aiState
    val voice = aiState.voiceRecording
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onAction(CarMindAction.StartEmergencyVoiceRecording)
        } else {
            onAction(
                CarMindAction.ShowNotice(
                    "يرجى السماح بصلاحية المايكروفون لتسجيل وصف المشكلة صوتياً، أو اكتب ملاحظة نصية."
                )
            )
        }
    }

    fun startVoiceWithPermissionCheck() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onAction(CarMindAction.StartEmergencyVoiceRecording)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val completedReport = draft.completedReport
    val isOfflinePendingOnly = draft.savedOfflinePending && draft.isNetworkMissing && draft.errorMessage == null

    RtlDialogShell(
        titleArabic = "في شي مو طبيعي الحين! 🎙️",
        subtitleArabic = when {
            completedReport != null -> "تم التشخيص الفوري عبر Gemini"
            draft.errorMessage != null -> "تعذّر الإرسال الفوري — يمكنك إعادة المحاولة"
            isOfflinePendingOnly -> "محفوظ محلياً للمزامنة التلقائية"
            else -> "تشخيص فوري للصوت + آخر 30 ثانية من الحساسات"
        },
        onDismiss = {
            if (!aiState.isSubmittingEmergency) {
                onAction(CarMindAction.CloseEmergencyCaptureModal)
            }
        },
        maxWidthDp = 520,
        footer = {
            if (completedReport != null) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val shareText = AndroidShareHelper.formatAiReportForShare(
                                report = completedReport,
                                vehicleName = uiState.preferences.vehicleName
                            )
                            AndroidShareHelper.shareText(
                                context = context,
                                subject = completedReport.title,
                                text = shareText
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                    ) {
                        Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة التشخيص", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            onAction(CarMindAction.CloseEmergencyCaptureModal)
                            onAction(CarMindAction.DiscussReportInAiChat(completedReport))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.CyanContainer,
                            contentColor = CarColors.Cyan
                        ),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.7f))
                    ) {
                        Icon(imageVector = CarMindIcons.ChatBubble, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ناقش هذا التقرير 💬", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { onAction(CarMindAction.CloseEmergencyCaptureModal) },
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
            } else if (isOfflinePendingOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onAction(CarMindAction.CloseEmergencyCaptureModal) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Amber,
                            contentColor = CarColors.OnAmber
                        )
                    ) {
                        Text("تم الحفظ • إغلاق", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAction(CarMindAction.CloseEmergencyCaptureModal) },
                        enabled = !aiState.isSubmittingEmergency,
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("إلغاء", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }

                    val canSendOnlineNow = aiState.isOnline && uiState.preferences.geminiApiKey.isNotBlank()
                    Button(
                        onClick = { onAction(CarMindAction.SubmitEmergencyCapture) },
                        enabled = !aiState.isSubmittingEmergency,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canSendOnlineNow) CarColors.Crimson else CarColors.Amber,
                            contentColor = if (canSendOnlineNow) CarColors.TextPrimary else CarColors.Background
                        )
                    ) {
                        if (aiState.isSubmittingEmergency) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CarColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري التحليل...", style = Typography.titleSmall, maxLines = 1, softWrap = false)
                        } else {
                            Icon(imageVector = CarMindIcons.SparkAi, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (draft.errorMessage != null) {
                                    "إعادة المحاولة"
                                } else if (canSendOnlineNow) {
                                    "تحليل الآن"
                                } else {
                                    "حفظ بانتظار الإنترنت"
                                },
                                style = Typography.titleSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Snapshot captured summary
            Surface(
                color = CarColors.Background,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "تم التقاط لقطة الحساسات الفورية ✓",
                        style = Typography.titleSmall,
                        color = CarColors.Cyan
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "• القراءات (آخر 30ث): ${CarBidi.formatInt(draft.sampleCount)} نقطة",
                            style = Typography.labelMedium,
                            color = CarColors.TextSecondary
                        )
                        Text(
                            text = "• أكواد الأعطال: ${
                                if (draft.dtcCodes.isEmpty()) "0" else CarBidi.isolateLtr(draft.dtcCodes.joinToString(", "))
                            }",
                            style = Typography.labelMedium,
                            color = if (draft.dtcCodes.isNotEmpty()) CarColors.Crimson else CarColors.TextSecondary
                        )
                    }
                }
            }

            if (completedReport != null) {
                val sevColor = when (completedReport.severity) {
                    AiSeverityLevel.HIGH -> CarColors.Crimson
                    AiSeverityLevel.MEDIUM -> CarColors.Amber
                    AiSeverityLevel.LOW -> CarColors.Emerald
                }
                Surface(
                    color = sevColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, sevColor)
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
                            Text(
                                text = "الخطورة: ${completedReport.severity.titleArabic}",
                                style = Typography.titleSmall,
                                color = sevColor
                            )
                            Text(
                                text = CarBidi.isolateLtr(completedReport.modelUsed),
                                style = Typography.labelSmall,
                                color = CarColors.TextMuted
                            )
                        }
                        Text(
                            text = CarBidi.isolateTechnicalTokensInArabicText(completedReport.reportText),
                            style = Typography.bodyLarge,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            } else if (draft.errorMessage != null) {
                Surface(
                    color = CarColors.CrimsonContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, CarColors.Crimson)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Warning,
                                contentDescription = null,
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "تعذّر إتمام التحليل الفوري",
                                style = Typography.titleSmall,
                                color = CarColors.Crimson
                            )
                        }
                        Text(
                            text = CarBidi.isolateTechnicalTokensInArabicText(draft.errorMessage),
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            } else if (isOfflinePendingOnly) {
                Surface(
                    color = CarColors.AmberContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Amber)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Sync,
                            contentDescription = null,
                            tint = CarColors.Amber,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "بانتظار الإنترنت — سيُحلل تلقائياً",
                                style = Typography.titleSmall,
                                color = CarColors.Amber
                            )
                            Text(
                                text = "تم حفظ المقطع الصوتي وقراءات الـ 30 ثانية بأمان. فور توفر الإنترنت سيتواصل التطبيق مع Gemini ويحفظ التشخيص في أرشيف الذكاء الاصطناعي.",
                                style = Typography.bodyMedium,
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                }
            } else {
                // Big Voice Recorder Card
                val hasRecorded = !voice.recordedFilePath.isNullOrBlank()
                Surface(
                    onClick = {
                        when {
                            voice.isRecording -> onAction(CarMindAction.StopEmergencyVoiceRecording)
                            else -> startVoiceWithPermissionCheck()
                        }
                    },
                    enabled = !aiState.isSubmittingEmergency,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = when {
                        voice.isRecording -> CarColors.CrimsonContainer
                        hasRecorded -> CarColors.EmeraldContainer.copy(alpha = 0.6f)
                        else -> CarColors.SurfaceElevated
                    },
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = when {
                            voice.isRecording -> CarColors.Crimson
                            hasRecorded -> CarColors.Emerald
                            else -> CarColors.Cyan.copy(alpha = 0.65f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            voice.isRecording -> CarColors.Crimson
                                            hasRecorded -> CarColors.Emerald
                                            else -> CarColors.Cyan
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (voice.isRecording) CarMindIcons.Stop else CarMindIcons.Mic,
                                    contentDescription = null,
                                    tint = if (voice.isRecording) CarColors.TextPrimary else CarColors.Background,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        voice.isRecording -> "جاري التسجيل... اضغط للإيقاف"
                                        hasRecorded -> "تم تسجيل المقطع الصوتي بنجاح ✓"
                                        else -> "اضغط هنا للتسجيل الصوتي (حتى 30 ثانية)"
                                    },
                                    style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = when {
                                        voice.isRecording ->
                                            "${TripUiHelpers.formatCountdownMmSs(voice.elapsedSeconds)} / ${TripUiHelpers.formatCountdownMmSs(voice.maxSeconds)}"
                                        hasRecorded ->
                                            "المدة المسجلة: ${TripUiHelpers.formatCountdownMmSs(voice.elapsedSeconds)} • اضغط لإعادة التسجيل"
                                        else ->
                                            "صف المشكلة بصوتك أو قرّب الجوال من صوت المحرك"
                                    },
                                    style = CarTypography.NumericSmall,
                                    color = if (voice.isRecording) CarColors.Crimson else CarColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (voice.isRecording) {
                            LinearProgressIndicator(
                                progress = { (voice.elapsedSeconds.toFloat() / voice.maxSeconds.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = CarColors.Crimson,
                                trackColor = CarColors.Background
                            )
                        }
                    }
                }

                if (hasRecorded && !voice.isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { startVoiceWithPermissionCheck() },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = CarMindIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إعادة التسجيل", style = Typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onAction(CarMindAction.DiscardEmergencyVoiceRecording) },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                        ) {
                            Icon(imageVector = CarMindIcons.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حذف الصوت", style = Typography.labelMedium)
                        }
                    }
                }

                voice.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = Typography.labelMedium,
                        color = CarColors.Crimson
                    )
                }

                OutlinedTextField(
                    value = draft.userNote,
                    onValueChange = { onAction(CarMindAction.UpdateEmergencyDraftNote(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !aiState.isSubmittingEmergency,
                    label = { Text("ملاحظة مكتوبة (اختياري)") },
                    placeholder = { Text("مثال: رجة عند سرعة 80 أو صوت طقطقة من الكبوت") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = carOutlinedFieldColors()
                )
            }
        }
    }
}
