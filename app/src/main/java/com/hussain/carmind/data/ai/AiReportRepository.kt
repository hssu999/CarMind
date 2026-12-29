package com.hussain.carmind.data.ai

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.AiReportStatus
import com.hussain.carmind.domain.ai.AiReportType
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * Offline SQLite repository for `ai_reports` and `emergency_captures`.
 */
interface AiReportRepository {
    val reports: StateFlow<List<AiReportRecord>>
    val emergencyCaptures: StateFlow<List<EmergencyCaptureRecord>>

    suspend fun refreshAll()
    suspend fun insertReport(report: AiReportRecord): Long
    suspend fun deleteReport(reportId: Long)
    suspend fun deleteAllReports(vehicleId: Long? = null)
    suspend fun insertEmergencyCapture(capture: EmergencyCaptureRecord): Long
    suspend fun markEmergencyCaptureSent(captureId: Long, reportId: Long)
    suspend fun deleteEmergencyCapture(captureId: Long)
    suspend fun getPendingEmergencyCaptures(): List<EmergencyCaptureRecord>
    fun release() {}
}

class SqliteAiReportRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : AiReportRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val writeMutex = Mutex()

    private val _reports = MutableStateFlow<List<AiReportRecord>>(emptyList())
    override val reports: StateFlow<List<AiReportRecord>> = _reports.asStateFlow()

    private val _emergencyCaptures = MutableStateFlow<List<EmergencyCaptureRecord>>(emptyList())
    override val emergencyCaptures: StateFlow<List<EmergencyCaptureRecord>> = _emergencyCaptures.asStateFlow()

    init {
        repoScope.launch {
            refreshAll()
        }
    }

    override suspend fun refreshAll() {
        val (loadedReports, loadedCaptures) = withContext(dispatcherProvider.io) {
            queryAllReportsInternal() to queryAllCapturesInternal()
        }
        _reports.value = loadedReports
        _emergencyCaptures.value = loadedCaptures
    }

    override suspend fun insertReport(report: AiReportRecord): Long =
        withContext(dispatcherProvider.io) {
            val insertedId = writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.insertOrThrow(
                    CarMindDatabaseHelper.TABLE_AI_REPORTS,
                    null,
                    report.toContentValues()
                )
            }
            _reports.value = queryAllReportsInternal()
            insertedId
        }

    override suspend fun deleteReport(reportId: Long) {
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.delete(
                    CarMindDatabaseHelper.TABLE_AI_REPORTS,
                    "id = ?",
                    arrayOf(reportId.toString())
                )
            }
            _reports.value = queryAllReportsInternal()
        }
    }

    override suspend fun deleteAllReports(vehicleId: Long?) {
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                if (vehicleId != null) {
                    db.delete(
                        CarMindDatabaseHelper.TABLE_AI_REPORTS,
                        "vehicle_id = ?",
                        arrayOf(vehicleId.toString())
                    )
                } else {
                    db.delete(CarMindDatabaseHelper.TABLE_AI_REPORTS, null, null)
                }
            }
            _reports.value = queryAllReportsInternal()
        }
    }

    override suspend fun insertEmergencyCapture(capture: EmergencyCaptureRecord): Long =
        withContext(dispatcherProvider.io) {
            val insertedId = writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.insertOrThrow(
                    CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES,
                    null,
                    capture.toContentValues()
                )
            }
            _emergencyCaptures.value = queryAllCapturesInternal()
            insertedId
        }

    override suspend fun markEmergencyCaptureSent(captureId: Long, reportId: Long) {
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put("status", EmergencyCaptureStatus.SENT.name)
                    put("report_id", reportId)
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES,
                    values,
                    "id = ?",
                    arrayOf(captureId.toString())
                )
            }
            _emergencyCaptures.value = queryAllCapturesInternal()
        }
    }

    override suspend fun deleteEmergencyCapture(captureId: Long) {
        withContext(dispatcherProvider.io) {
            var audioPathToDelete: String? = null
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.rawQuery(
                    "SELECT audio_file_path FROM ${CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES} WHERE id = ?",
                    arrayOf(captureId.toString())
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        audioPathToDelete = cursor.getString(0)
                    }
                }
                db.delete(
                    CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES,
                    "id = ?",
                    arrayOf(captureId.toString())
                )
            }
            audioPathToDelete?.takeIf { it.isNotBlank() }?.let { path ->
                runCatching { File(path).delete() }
            }
            _emergencyCaptures.value = queryAllCapturesInternal()
        }
    }

    override suspend fun getPendingEmergencyCaptures(): List<EmergencyCaptureRecord> =
        withContext(dispatcherProvider.io) {
            val db = dbHelper.readableDatabase
            val out = ArrayList<EmergencyCaptureRecord>()
            db.rawQuery(
                """
                SELECT * FROM ${CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES}
                WHERE status = ?
                ORDER BY captured_at_ms ASC
                """.trimIndent(),
                arrayOf(EmergencyCaptureStatus.PENDING.name)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    out.add(cursor.toEmergencyCaptureRecord())
                }
            }
            out
        }

    private fun queryAllReportsInternal(): List<AiReportRecord> {
        val db = dbHelper.readableDatabase
        val out = ArrayList<AiReportRecord>(32)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_AI_REPORTS}
            ORDER BY created_at_ms DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursor.toAiReportRecord())
            }
        }
        return out
    }

    private fun queryAllCapturesInternal(): List<EmergencyCaptureRecord> {
        val db = dbHelper.readableDatabase
        val out = ArrayList<EmergencyCaptureRecord>(16)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_EMERGENCY_CAPTURES}
            ORDER BY captured_at_ms DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursor.toEmergencyCaptureRecord())
            }
        }
        return out
    }

    private fun AiReportRecord.toContentValues(): ContentValues = ContentValues().apply {
        put("vehicle_id", vehicleId)
        put("type", type.name)
        if (tripId != null) put("trip_id", tripId) else putNull("trip_id")
        put("title", title)
        put("severity", severity.name)
        put("report_text", reportText)
        put("model_used", modelUsed)
        put("created_at_ms", createdAtMs)
        put("status", status.name)
    }

    private fun EmergencyCaptureRecord.toContentValues(): ContentValues = ContentValues().apply {
        put("vehicle_id", vehicleId)
        put("captured_at_ms", capturedAtMs)
        if (!audioFilePath.isNullOrBlank()) put("audio_file_path", audioFilePath) else putNull("audio_file_path")
        put("user_note", userNote)
        put("telemetry_snapshot_json", telemetrySnapshotJson)
        put("dtc_codes_json", JSONArray().apply { dtcCodes.forEach { put(it) } }.toString())
        put("status", status.name)
        if (reportId != null) put("report_id", reportId) else putNull("report_id")
    }

    private fun Cursor.toAiReportRecord(): AiReportRecord {
        val tripIdIdx = getColumnIndexOrThrow("trip_id")
        val vehicleIdIdx = getColumnIndex("vehicle_id")
        return AiReportRecord(
            id = getLong(getColumnIndexOrThrow("id")),
            vehicleId = if (vehicleIdIdx >= 0 && !isNull(vehicleIdIdx)) getLong(vehicleIdIdx).coerceAtLeast(1L) else 1L,
            type = AiReportType.fromStored(getString(getColumnIndexOrThrow("type"))),
            tripId = if (isNull(tripIdIdx)) null else getLong(tripIdIdx),
            title = getString(getColumnIndexOrThrow("title")).orEmpty(),
            severity = AiSeverityLevel.fromStored(getString(getColumnIndexOrThrow("severity"))),
            reportText = getString(getColumnIndexOrThrow("report_text")).orEmpty(),
            modelUsed = getString(getColumnIndexOrThrow("model_used")).orEmpty(),
            createdAtMs = getLong(getColumnIndexOrThrow("created_at_ms")),
            status = AiReportStatus.fromStored(getString(getColumnIndexOrThrow("status")))
        )
    }

    override fun release() {
        repoScope.cancel()
    }

    private fun Cursor.toEmergencyCaptureRecord(): EmergencyCaptureRecord {
        val audioIdx = getColumnIndexOrThrow("audio_file_path")
        val reportIdx = getColumnIndexOrThrow("report_id")
        val vehicleIdIdx = getColumnIndex("vehicle_id")
        val rawDtcs = getString(getColumnIndexOrThrow("dtc_codes_json")).orEmpty()
        val dtcs = runCatching {
            val arr = JSONArray(rawDtcs)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "")
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())

        return EmergencyCaptureRecord(
            id = getLong(getColumnIndexOrThrow("id")),
            vehicleId = if (vehicleIdIdx >= 0 && !isNull(vehicleIdIdx)) getLong(vehicleIdIdx).coerceAtLeast(1L) else 1L,
            capturedAtMs = getLong(getColumnIndexOrThrow("captured_at_ms")),
            audioFilePath = if (isNull(audioIdx)) null else getString(audioIdx),
            userNote = getString(getColumnIndexOrThrow("user_note")).orEmpty(),
            telemetrySnapshotJson = getString(getColumnIndexOrThrow("telemetry_snapshot_json")).orEmpty(),
            dtcCodes = dtcs,
            status = EmergencyCaptureStatus.fromStored(getString(getColumnIndexOrThrow("status"))),
            reportId = if (isNull(reportIdx)) null else getLong(reportIdx)
        )
    }
}
