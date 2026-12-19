package com.hussain.carmind.data.fuel

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.fuel.FuelFillupRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface FuelFillupRepository {
    fun observeFillupsForVehicle(vehicleId: Long): Flow<List<FuelFillupRecord>>
    suspend fun getFillupsOnce(vehicleId: Long): List<FuelFillupRecord>
    suspend fun saveFillup(record: FuelFillupRecord): Long
    suspend fun deleteFillup(id: Long)
}

/**
 * SQLite persistence for pump fill-ups and tank consumption tracking (`fuel_fillups`).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SqliteFuelFillupRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : FuelFillupRepository {

    private val changeTick = MutableStateFlow(0L)
    private val writeMutex = Mutex()

    override fun observeFillupsForVehicle(vehicleId: Long): Flow<List<FuelFillupRecord>> =
        changeTick.flatMapLatest {
            flow { emit(queryFillups(vehicleId)) }
        }.flowOn(dispatcherProvider.io)

    override suspend fun getFillupsOnce(vehicleId: Long): List<FuelFillupRecord> =
        withContext(dispatcherProvider.io) { queryFillups(vehicleId) }

    override suspend fun saveFillup(record: FuelFillupRecord): Long =
        withContext(dispatcherProvider.io) {
            val id = writeMutex.withLock {
                val cv = ContentValues().apply {
                    put("vehicle_id", record.vehicleId)
                    put("timestamp_ms", record.timestampMs)
                    put("odometer_km", record.odometerKm)
                    put("pump_liters", record.pumpLiters)
                    put("app_estimated_liters", record.appEstimatedLiters)
                    put("cost_sar", record.costSar)
                    put("full_tank_flag", if (record.fullTankFlag) 1 else 0)
                    put("suggested_factor", record.suggestedFactor)
                }
                dbHelper.writableDatabase.insertOrThrow(
                    CarMindDatabaseHelper.TABLE_FUEL_FILLUPS,
                    null,
                    cv
                )
            }
            changeTick.value++
            id
        }

    override suspend fun deleteFillup(id: Long) {
        if (id <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                dbHelper.writableDatabase.delete(
                    CarMindDatabaseHelper.TABLE_FUEL_FILLUPS,
                    "id = ?",
                    arrayOf(id.toString())
                )
            }
        }
        changeTick.value++
    }

    private fun queryFillups(vehicleId: Long): List<FuelFillupRecord> {
        val list = ArrayList<FuelFillupRecord>()
        val db = dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT id, vehicle_id, timestamp_ms, odometer_km, pump_liters,
                   app_estimated_liters, cost_sar, full_tank_flag, suggested_factor
            FROM ${CarMindDatabaseHelper.TABLE_FUEL_FILLUPS}
            WHERE vehicle_id = ?
            ORDER BY timestamp_ms DESC
            LIMIT 80
            """.trimIndent(),
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toRecord())
            }
        }
        return list
    }

    private fun Cursor.toRecord(): FuelFillupRecord =
        FuelFillupRecord(
            id = getLong(0),
            vehicleId = getLong(1),
            timestampMs = getLong(2),
            odometerKm = getDouble(3),
            pumpLiters = getFloat(4),
            appEstimatedLiters = getFloat(5),
            costSar = getFloat(6),
            fullTankFlag = getInt(7) != 0,
            suggestedFactor = getFloat(8)
        )
}
