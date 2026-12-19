package com.hussain.carmind.ui.common

import android.content.Context
import android.content.Intent
import com.hussain.carmind.domain.ai.AiChatMessage
import com.hussain.carmind.domain.ai.AiChatRole
import com.hussain.carmind.domain.ai.AiChatSession
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.maintenance.MaintenanceCalculator
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import com.hussain.carmind.domain.obd.DtcScanResult
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.vehicle.VehicleProfile
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Android Share Sheet helpers (`Intent.ACTION_SEND`) for sending reports cleanly
 * to WhatsApp, mechanics, or any text app.
 */
object AndroidShareHelper {

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "مشاركة التقرير عبر")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun formatTripsSummaryReport(
        trips: List<TripRecord>,
        vehicleName: String,
        filterLabel: String
    ): String {
        val totalDist = trips.sumOf { it.distanceKm.toDouble() }.toFloat()
        val totalFuel = trips.sumOf { it.totalFuelLiters.toDouble() }.toFloat()
        val totalCost = trips.sumOf { it.fuelCostSar.toDouble() }.toFloat()
        val avgEff = if (totalFuel > 0.05f) totalDist / totalFuel else 0f

        return buildString {
            appendLine("📊 تقرير رحلات CarMind — $vehicleName")
            appendLine("الفترة: $filterLabel • عدد الرحلات: ${trips.size}")
            appendLine("إجمالي المسافة: ${String.format(Locale.US, "%.1f", totalDist)} km")
            appendLine("الوقود المستهلك: ${String.format(Locale.US, "%.1f", totalFuel)} L (التكلفة: ${String.format(Locale.US, "%.1f", totalCost)} ر.س)")
            if (avgEff > 0.1f) {
                appendLine("متوسط الكفاءة: ${String.format(Locale.US, "%.1f", avgEff)} km/L")
            }
            appendLine("─────────────────")
            trips.take(10).forEachIndexed { i, t ->
                val dateStr = formatDate(t.startTimeMs)
                appendLine("${i + 1}. [$dateStr] ${t.healthStatus.titleArabic} | ${String.format(Locale.US, "%.1f", t.distanceKm)} km | حرارة ${t.maxCoolantC}°C | LTFT ${formatSigned(t.avgLtft)}%")
                if (t.dtcCodes.isNotEmpty()) {
                    appendLine("   أعطال: ${t.dtcCodes.joinToString(", ")}")
                }
            }
            if (trips.size > 10) {
                appendLine("... و ${trips.size - 10} رحلة أخرى.")
            }
        }.trim()
    }

    fun formatSingleTripReport(
        trip: TripRecord,
        aiReport: AiReportRecord? = null
    ): String = buildString {
        appendLine("🚗 تقرير رحلة CarMind — ${trip.vehicleName.ifBlank { "سيارتي" }}")
        appendLine("التاريخ: ${formatDate(trip.startTimeMs)}")
        appendLine("الحالة: ${trip.healthStatus.titleArabic}")
        appendLine("المسافة: ${String.format(Locale.US, "%.2f", trip.distanceKm)} km • المدة: ${TripUiHelpers.formatFullDurationArabic(trip.durationSeconds)}")
        appendLine("الوقود: ${String.format(Locale.US, "%.2f", trip.totalFuelLiters)} L (${String.format(Locale.US, "%.2f", trip.fuelCostSar)} ر.س) • الكفاءة: ${String.format(Locale.US, "%.1f", trip.avgFuelEconomyKmPerL)} km/L")
        appendLine("حرارة التبريد (متوسط/أقصى): ${trip.avgCoolantC.toInt()}/${trip.maxCoolantC}°C | هواء السحب: ${trip.maxIatC}°C")
        appendLine("تصحيح الوقود: STFT ${formatSigned(trip.avgStft)}% | LTFT ${formatSigned(trip.avgLtft)}%")
        if (trip.dtcCodes.isNotEmpty()) {
            appendLine("أكواد الأعطال: ${trip.dtcCodes.joinToString(", ")}")
        }
        appendLine("ملاحظات الفحص: ${trip.healthReasons.joinToString(" • ")}")
        if (aiReport != null) {
            appendLine()
            appendLine("🤖 تشخيص CarMind AI (${aiReport.severity.titleArabic}):")
            appendLine(aiReport.reportText)
        }
    }.trim()

    fun formatDtcReport(
        scanResult: DtcScanResult?,
        vehicleName: String
    ): String = buildString {
        appendLine("🔧 تقرير فحص أعطال OBD2 — $vehicleName")
        if (scanResult == null) {
            appendLine("لم يتم إجراء فحص أعطال بعد.")
            return@buildString
        }
        appendLine("وقت الفحص: ${formatDate(scanResult.scannedAtMillis)}")
        if (scanResult.totalFaultCount == 0) {
            appendLine("النتيجة: السيارة سليمة — 0 أعطال مسجلة ✓")
            return@buildString
        }
        appendLine("ملخص: ${scanResult.confirmed.size} مؤكدة | ${scanResult.pending.size} مؤقتة | ${scanResult.permanent.size} دائمة")
        appendLine("─────────────────")
        val all = scanResult.confirmed + scanResult.pending + scanResult.permanent
        all.forEach { r ->
            appendLine("• ${r.code} (${r.status.shortArabic} - ${r.info.severity.titleArabic}): ${r.info.titleArabic} [${r.info.titleEnglish}]")
            if (r.info.possibleCausesArabic.isNotEmpty()) {
                appendLine("  الأسباب المحتملة: ${r.info.possibleCausesArabic.take(3).joinToString("، ")}")
            }
        }
        scanResult.freezeFrame?.takeIf { it.hasAnyData }?.let { ff ->
            appendLine("─────────────────")
            appendLine("البيانات المجمدة (Freeze Frame):")
            ff.causingDtcCode?.let { appendLine("الكود المسبب: $it") }
            ff.rpm?.let { append("RPM: $it  ") }
            ff.speedKmh?.let { append("السرعة: $it km/h  ") }
            ff.coolantTempC?.let { append("الحرارة: $it°C") }
            appendLine()
        }
    }.trim()

    fun formatAiReportForShare(
        report: AiReportRecord,
        vehicleName: String
    ): String = buildString {
        appendLine("🤖 تقرير تشخيص CarMind AI — $vehicleName")
        appendLine("النوع: ${report.type.titleArabic} | الخطورة: ${report.severity.titleArabic}")
        appendLine("العنوان: ${report.title}")
        appendLine("التاريخ: ${formatDate(report.createdAtMs)} • الموديل: ${report.modelUsed}")
        appendLine("─────────────────")
        appendLine(report.reportText)
    }.trim()

    fun formatMaintenanceReport(
        vehicle: VehicleProfile,
        reminders: List<MaintenanceReminder>,
        logs: List<MaintenanceLog>,
        monthCostSar: Float,
        yearCostSar: Float,
        allTimeCostSar: Float
    ): String = buildString {
        val nowMs = System.currentTimeMillis()
        appendLine("🔧 سجل الصيانة والمصاريف — ${vehicle.name}")
        if (vehicle.modelYear.isNotBlank()) {
            appendLine("الموديل: ${vehicle.modelYear}")
        }
        appendLine("العدّاد الحالي: ${String.format(Locale.US, "%.0f", vehicle.odometerKm)} كم")
        appendLine(
            "إجمالي المصاريف: هذا الشهر ${String.format(Locale.US, "%.0f", monthCostSar)} ر.س | " +
                "هذه السنة ${String.format(Locale.US, "%.0f", yearCostSar)} ر.س | " +
                "الكل ${String.format(Locale.US, "%.0f", allTimeCostSar)} ر.س"
        )
        if (reminders.isNotEmpty()) {
            appendLine("─────────────────")
            appendLine("حالة القطع الاستهلاكية (${reminders.size}):")
            reminders.forEach { rem ->
                val eval = MaintenanceCalculator.evaluateProgress(rem, vehicle.odometerKm, nowMs)
                val remKm = eval.remainingKm?.let { "${it.toInt()} كم" } ?: ""
                val remDays = eval.remainingDays?.let { "$it يوم" } ?: ""
                val remText = listOf(remKm, remDays).filter { it.isNotBlank() }.joinToString(" / ")
                appendLine("• ${rem.title}: ${eval.urgency.titleArabic}${if (remText.isNotBlank()) " ($remText)" else ""}")
            }
        }
        if (logs.isNotEmpty()) {
            appendLine("─────────────────")
            appendLine("أحدث الفواتير والخدمات (${logs.size}):")
            logs.take(15).forEachIndexed { idx, log ->
                val d = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(log.serviceDateMs))
                append("${idx + 1}. [$d] ${log.title} — ${String.format(Locale.US, "%.0f", log.costSar)} ر.س")
                if (log.odometerKm > 0f) {
                    append(" @ ${log.odometerKm.toInt()} كم")
                }
                if (log.shopName.isNotBlank()) {
                    append(" (${log.shopName})")
                }
                appendLine()
            }
        }
    }.trim()

    fun formatAiChatTranscriptForShare(
        session: AiChatSession,
        messages: List<AiChatMessage>,
        vehicleName: String
    ): String = buildString {
        appendLine("CarMind AI — نص محادثة التشخيص")
        appendLine("السيارة: $vehicleName")
        appendLine("الموضوع: ${session.title}")
        appendLine("التاريخ: ${formatDate(session.updatedAtMs)}")
        appendLine("────────────────────────")
        messages.forEach { msg ->
            val who = if (msg.role == AiChatRole.USER) "السائق" else "CarMind AI"
            appendLine("[$who]:")
            appendLine(msg.text.trim())
            appendLine()
        }
    }.trim()

    private fun formatDate(ms: Long): String =
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(ms))

    private fun formatSigned(v: Float): String {
        val sign = if (v > 0.04f) "+" else if (v < -0.04f) "-" else ""
        return String.format(Locale.US, "%s%.1f", sign, kotlin.math.abs(v))
    }
}
