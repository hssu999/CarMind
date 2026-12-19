package com.hussain.carmind.domain.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * Classification of an AI diagnostic report saved in SQLite (`ai_reports`).
 */
enum class AiReportType(val titleArabic: String) {
    TRIP("تقرير رحلة"),
    COMPREHENSIVE("فحص شامل"),
    EMERGENCY("طوارئ صوتية");

    companion object {
        fun fromStored(raw: String?): AiReportType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TRIP
    }
}

/**
 * Severity classification parsed from Gemini response or stored in SQLite.
 */
enum class AiSeverityLevel(val titleArabic: String) {
    LOW("منخفضة"),
    MEDIUM("متوسطة"),
    HIGH("عالية — توقف وفحص فوراً");

    companion object {
        fun fromStored(raw: String?): AiSeverityLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOW
    }
}

/**
 * Processing lifecycle status for AI reports.
 */
enum class AiReportStatus(val titleArabic: String) {
    PENDING("بانتظار التحليل"),
    COMPLETED("مكتمل"),
    FAILED("تعذّر التحليل");

    companion object {
        fun fromStored(raw: String?): AiReportStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COMPLETED
    }
}

/**
 * Persistent Gemini diagnostic report stored offline in SQLite (`ai_reports` table).
 */
data class AiReportRecord(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val type: AiReportType,
    val tripId: Long? = null,
    val title: String,
    val severity: AiSeverityLevel,
    val reportText: String,
    val modelUsed: String,
    val createdAtMs: Long,
    val status: AiReportStatus
)

/**
 * Sync status for a quick emergency capture stored in SQLite (`emergency_captures` table).
 */
enum class EmergencyCaptureStatus(val titleArabic: String) {
    PENDING("بانتظار الإنترنت"),
    SENT("تم التحليل");

    companion object {
        fun fromStored(raw: String?): EmergencyCaptureStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

/**
 * Emergency capture storing local `.m4a` voice path, optional note, 30-second telemetry snapshot JSON,
 * active DTC codes, and sync/report link.
 */
data class EmergencyCaptureRecord(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val capturedAtMs: Long,
    val audioFilePath: String?,
    val userNote: String,
    val telemetrySnapshotJson: String,
    val dtcCodes: List<String>,
    val status: EmergencyCaptureStatus,
    val reportId: Long? = null
)

/**
 * Gemini model descriptor retrieved dynamically from `/v1beta/models`.
 */
data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val description: String = ""
)

/**
 * Lightweight 1-second telemetry point kept in a rolling 30-second ring buffer in ViewModel.
 */
data class EmergencyTelemetryPoint(
    val timestampMs: Long,
    val rpm: Int,
    val speedKmh: Int,
    val coolantC: Int,
    val intakeAirTempC: Int,
    val stftPercent: Float,
    val ltftPercent: Float,
    val mafGs: Float,
    val engineLoadPercent: Float,
    val throttlePercent: Float,
    val batteryVoltage: Float,
    val commandedAfr: Float
)

/**
 * Helper to serialize the rolling 30-second telemetry window + current DTCs into compact JSON.
 */
object EmergencySnapshotSerializer {
    fun toCompactJson(
        points: List<EmergencyTelemetryPoint>,
        dtcCodes: List<String>,
        capturedAtMs: Long
    ): String {
        val root = JSONObject()
        root.put("captured_at_ms", capturedAtMs)
        root.put("window_sec", 30)
        root.put("sample_count", points.size)
        root.put("dtcs", JSONArray().apply { dtcCodes.take(10).forEach { put(it) } })

        val samplesArr = JSONArray()
        for (p in points.takeLast(32)) {
            samplesArr.put(
                JSONObject().apply {
                    put("dt_s", ((capturedAtMs - p.timestampMs).coerceAtLeast(0L) / 1000L))
                    put("rpm", p.rpm)
                    put("spd", p.speedKmh)
                    put("ect", p.coolantC)
                    put("iat", p.intakeAirTempC)
                    put("stft", ((p.stftPercent * 10f).toInt()) / 10.0)
                    put("ltft", ((p.ltftPercent * 10f).toInt()) / 10.0)
                    put("maf", ((p.mafGs * 10f).toInt()) / 10.0)
                    put("load", ((p.engineLoadPercent * 10f).toInt()) / 10.0)
                    put("tps", ((p.throttlePercent * 10f).toInt()) / 10.0)
                    put("batt", ((p.batteryVoltage * 10f).toInt()) / 10.0)
                    put("afr", ((p.commandedAfr * 10f).toInt()) / 10.0)
                }
            )
        }
        root.put("samples", samplesArr)
        return root.toString()
    }
}
