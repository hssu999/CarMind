package com.hussain.carmind.data.diagnostics

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestStatus
import com.hussain.carmind.domain.diagnostics.GuidedTestType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

interface GuidedDiagnosticRepository {
    fun observeResultsForVehicle(vehicleId: Long): Flow<List<GuidedTestResultRecord>>
    suspend fun getResultsOnce(vehicleId: Long): List<GuidedTestResultRecord>
    suspend fun saveResult(record: GuidedTestResultRecord): Long
    suspend fun deleteResult(id: Long)
}

/**
 * SQLite persistence for 5-step Guided Diagnostic Lab history (`guided_test_results`).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SqliteGuidedDiagnosticRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : GuidedDiagnosticRepository {

    private val changeTick = MutableStateFlow(0L)
    private val writeMutex = Mutex()

    override fun observeResultsForVehicle(vehicleId: Long): Flow<List<GuidedTestResultRecord>> =
        changeTick.flatMapLatest {
            flow { emit(queryResultsForVehicle(vehicleId)) }
        }.flowOn(dispatcherProvider.io)

    override suspend fun getResultsOnce(vehicleId: Long): List<GuidedTestResultRecord> =
        withContext(dispatcherProvider.io) { queryResultsForVehicle(vehicleId) }

    override suspend fun saveResult(record: GuidedTestResultRecord): Long =
        withContext(dispatcherProvider.io) {
            val metricsJson = JSONObject().apply {
                record.metricsMap.forEach { (k, v) -> put(k, v) }
            }.toString()
            val id = writeMutex.withLock {
                val cv = ContentValues().apply {
                    put("vehicle_id", record.vehicleId)
                    put("test_type", record.testType.dbKey)
                    put("timestamp_ms", record.timestampMs)
                    put("status", record.status.dbKey)
                    put("summary_ar", record.summaryArabic)
                    put("metrics_json", metricsJson)
                }
                dbHelper.writableDatabase.insertOrThrow(
                    CarMindDatabaseHelper.TABLE_GUIDED_TEST_RESULTS,
                    null,
                    cv
                )
            }
            changeTick.value++
            id
        }

    override suspend fun deleteResult(id: Long) {
        if (id <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                dbHelper.writableDatabase.delete(
                    CarMindDatabaseHelper.TABLE_GUIDED_TEST_RESULTS,
                    "id = ?",
                    arrayOf(id.toString())
                )
            }
        }
        changeTick.value++
    }

    private fun queryResultsForVehicle(vehicleId: Long): List<GuidedTestResultRecord> {
        val list = ArrayList<GuidedTestResultRecord>()
        val db = dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT id, vehicle_id, test_type, timestamp_ms, status, summary_ar, metrics_json
            FROM ${CarMindDatabaseHelper.TABLE_GUIDED_TEST_RESULTS}
            WHERE vehicle_id = ?
            ORDER BY timestamp_ms DESC
            LIMIT 60
            """.trimIndent(),
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toRecord())
            }
        }
        return list
    }

    private fun Cursor.toRecord(): GuidedTestResultRecord {
        val metrics = linkedMapOf<String, String>()
        val rawJson = getString(6).orEmpty()
        if (rawJson.isNotBlank()) {
            runCatching {
                val obj = JSONObject(rawJson)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    metrics[key] = obj.optString(key, "")
                }
            }
        }
        return GuidedTestResultRecord(
            id = getLong(0),
            vehicleId = getLong(1),
            testType = GuidedTestType.fromDbKey(getString(2)),
            timestampMs = getLong(3),
            status = GuidedTestStatus.fromDb(getString(4)),
            summaryArabic = getString(5).orEmpty(),
            metricsMap = metrics
        )
    }
}
