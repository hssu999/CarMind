package com.hussain.carmind.data.performance

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.performance.DynoRunRecord
import com.hussain.carmind.domain.performance.VirtualDynoCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface VirtualDynoRepository {
    fun observeRunsForVehicle(vehicleId: Long): Flow<List<DynoRunRecord>>
    suspend fun saveRun(run: DynoRunRecord): Long
    suspend fun deleteRun(id: Long)
}

/**
 * Pure SQLite repository for Virtual Dyno pull curves (`dyno_runs`).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SqliteVirtualDynoRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : VirtualDynoRepository {

    private val changeTick = MutableStateFlow(0L)
    private val writeMutex = Mutex()

    override fun observeRunsForVehicle(vehicleId: Long): Flow<List<DynoRunRecord>> =
        changeTick.flatMapLatest {
            flow { emit(queryRunsForVehicle(vehicleId)) }
        }.flowOn(dispatcherProvider.io)

    override suspend fun saveRun(run: DynoRunRecord): Long =
        withContext(dispatcherProvider.io) {
            val id = writeMutex.withLock {
                val cv = ContentValues().apply {
                    put("vehicle_id", run.vehicleId)
                    put("timestamp_ms", run.timestampMs)
                    put("peak_hp", run.peakHp)
                    put("peak_torque_nm", run.peakTorqueNm)
                    put("peak_hp_rpm", run.peakHpRpm)
                    put("peak_torque_rpm", run.peakTorqueRpm)
                    put("vehicle_weight_kg", run.vehicleWeightKg)
                    put("points_json", VirtualDynoCalculator.pointsToJson(run.points))
                    put("note", run.note.trim())
                }
                dbHelper.writableDatabase.insertOrThrow(CarMindDatabaseHelper.TABLE_DYNO_RUNS, null, cv)
            }
            changeTick.value++
            id
        }

    override suspend fun deleteRun(id: Long) {
        if (id <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                dbHelper.writableDatabase.delete(
                    CarMindDatabaseHelper.TABLE_DYNO_RUNS,
                    "id = ?",
                    arrayOf(id.toString())
                )
            }
        }
        changeTick.value++
    }

    private fun queryRunsForVehicle(vehicleId: Long): List<DynoRunRecord> {
        val list = ArrayList<DynoRunRecord>()
        val db = dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT id, vehicle_id, timestamp_ms, peak_hp, peak_torque_nm, peak_hp_rpm,
                   peak_torque_rpm, vehicle_weight_kg, points_json, note
            FROM ${CarMindDatabaseHelper.TABLE_DYNO_RUNS}
            WHERE vehicle_id = ?
            ORDER BY timestamp_ms DESC
            LIMIT 40
            """.trimIndent(),
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toDynoRun())
            }
        }
        return list
    }

    private fun Cursor.toDynoRun(): DynoRunRecord =
        DynoRunRecord(
            id = getLong(0),
            vehicleId = getLong(1),
            timestampMs = getLong(2),
            peakHp = getFloat(3),
            peakTorqueNm = getFloat(4),
            peakHpRpm = getInt(5),
            peakTorqueRpm = getInt(6),
            vehicleWeightKg = getFloat(7),
            points = VirtualDynoCalculator.pointsFromJson(getString(8).orEmpty()),
            note = getString(9).orEmpty()
        )
}
