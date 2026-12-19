package com.hussain.carmind.data.obd

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidPollingTier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Contract for persistent storage of user-defined OBD-II Custom PIDs (Mode 22 / Mode 01).
 */
interface CustomPidRepository {
    fun observePidsForVehicle(vehicleId: Long): Flow<List<CustomPidDefinition>>
    suspend fun getEnabledPidsOnce(vehicleId: Long): List<CustomPidDefinition>
    suspend fun saveCustomPid(pid: CustomPidDefinition): Long
    suspend fun toggleCustomPidEnabled(id: Long, enabled: Boolean)
    suspend fun deleteCustomPid(id: Long)
}

/**
 * Pure SQLite implementation executing all I/O on [DispatcherProvider.io].
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SqliteCustomPidRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : CustomPidRepository {

    private val changeTick = MutableStateFlow(0L)
    private val writeMutex = Mutex()

    override fun observePidsForVehicle(vehicleId: Long): Flow<List<CustomPidDefinition>> =
        changeTick.flatMapLatest {
            flow { emit(queryPidsForVehicle(vehicleId, enabledOnly = false)) }
        }.flowOn(dispatcherProvider.io)

    override suspend fun getEnabledPidsOnce(vehicleId: Long): List<CustomPidDefinition> =
        withContext(dispatcherProvider.io) {
            queryPidsForVehicle(vehicleId, enabledOnly = true)
        }

    override suspend fun saveCustomPid(pid: CustomPidDefinition): Long =
        withContext(dispatcherProvider.io) {
            val cleanName = pid.name.trim().ifBlank { "حساس مخصص" }
            val cleanCmd = pid.normalizedCommandHex
            val cleanHeader = pid.normalizedHeader
            val minV = minOf(pid.minVal, pid.maxVal)
            val maxV = maxOf(pid.minVal, pid.maxVal).let { if (it <= minV) minV + 100f else it }

            val savedId = writeMutex.withLock {
                val cv = ContentValues().apply {
                    if (pid.vehicleId != null && pid.vehicleId > 0L) {
                        put("vehicle_id", pid.vehicleId)
                    } else {
                        putNull("vehicle_id")
                    }
                    put("name", cleanName)
                    put("unit", pid.unit.trim())
                    if (cleanHeader != null) put("header", cleanHeader) else putNull("header")
                    put("command_hex", cleanCmd)
                    put("formula", pid.formula.trim())
                    put("min_val", minV)
                    put("max_val", maxV)
                    put("enabled", if (pid.enabled) 1 else 0)
                    put("polling_tier", pid.pollingTier.name)
                }
                val db = dbHelper.writableDatabase
                if (pid.id <= 0L) {
                    db.insertOrThrow(CarMindDatabaseHelper.TABLE_CUSTOM_PIDS, null, cv)
                } else {
                    db.update(
                        CarMindDatabaseHelper.TABLE_CUSTOM_PIDS,
                        cv,
                        "id = ?",
                        arrayOf(pid.id.toString())
                    )
                    pid.id
                }
            }
            changeTick.value++
            savedId
        }

    override suspend fun toggleCustomPidEnabled(id: Long, enabled: Boolean) {
        if (id <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
                dbHelper.writableDatabase.update(
                    CarMindDatabaseHelper.TABLE_CUSTOM_PIDS,
                    cv,
                    "id = ?",
                    arrayOf(id.toString())
                )
            }
        }
        changeTick.value++
    }

    override suspend fun deleteCustomPid(id: Long) {
        if (id <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                dbHelper.writableDatabase.delete(
                    CarMindDatabaseHelper.TABLE_CUSTOM_PIDS,
                    "id = ?",
                    arrayOf(id.toString())
                )
            }
        }
        changeTick.value++
    }

    private fun queryPidsForVehicle(vehicleId: Long, enabledOnly: Boolean): List<CustomPidDefinition> {
        val result = ArrayList<CustomPidDefinition>()
        val db = dbHelper.readableDatabase
        val enabledClause = if (enabledOnly) "AND enabled = 1" else ""
        db.rawQuery(
            """
            SELECT id, vehicle_id, name, unit, header, command_hex, formula, min_val, max_val, enabled, polling_tier
            FROM ${CarMindDatabaseHelper.TABLE_CUSTOM_PIDS}
            WHERE (vehicle_id IS NULL OR vehicle_id = ?) $enabledClause
            ORDER BY id DESC
            """.trimIndent(),
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toCustomPid())
            }
        }
        return result
    }

    private fun Cursor.toCustomPid(): CustomPidDefinition {
        val tierRaw = if (columnCount > 10 && !isNull(10)) getString(10) else null
        val tier = tierRaw?.let { raw ->
            runCatching { CustomPidPollingTier.valueOf(raw) }.getOrNull()
        } ?: CustomPidPollingTier.AUTO
        return CustomPidDefinition(
            id = getLong(0),
            vehicleId = if (isNull(1)) null else getLong(1),
            name = getString(2).orEmpty(),
            unit = getString(3).orEmpty(),
            header = if (isNull(4)) null else getString(4)?.ifBlank { null },
            commandHex = getString(5).orEmpty(),
            formula = getString(6).orEmpty(),
            minVal = getFloat(7),
            maxVal = getFloat(8),
            enabled = getInt(9) != 0,
            pollingTier = tier
        )
    }
}
