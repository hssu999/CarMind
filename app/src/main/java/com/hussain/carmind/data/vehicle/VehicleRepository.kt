package com.hussain.carmind.data.vehicle

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.vehicle.VehicleProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Repository contract for multi-vehicle profile management and odometer tracking.
 */
interface VehicleRepository {
    val vehicles: StateFlow<List<VehicleProfile>>
    val activeVehicle: StateFlow<VehicleProfile>

    suspend fun refreshVehicles()
    suspend fun selectActiveVehicle(vehicleId: Long): VehicleProfile?
    suspend fun saveVehicle(profile: VehicleProfile): Long
    suspend fun deleteVehicle(vehicleId: Long): Boolean
    suspend fun updateOdometer(vehicleId: Long, odometerKm: Double)
    suspend fun addOdometerDistance(vehicleId: Long, addedKm: Float)
    suspend fun updateVehicleVin(vehicleId: Long, vin: String)
    suspend fun updateVehicleTankAndWeight(
        vehicleId: Long,
        tankCapacityLiters: Float? = null,
        vehicleWeightKg: Float? = null
    )
    suspend fun updateActiveVehicleSpecs(
        engineDisplacementLiters: Float,
        fuelPricePerLiter: Float,
        coolantDangerTempC: Int,
        batteryDangerVoltage: Float,
        vehicleName: String? = null
    )
    fun release() {}
}

/**
 * Pure SQLiteOpenHelper implementation executing ALL DB I/O strictly on [DispatcherProvider.io].
 * Automatically seeds vehicle `id = 1` from existing [UserPreferencesRepository] values so
 * historical v1/v2 trips, reports, and captures remain seamlessly attached to the primary car.
 */
class SqliteVehicleRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val preferencesRepository: UserPreferencesRepository,
    private val dispatcherProvider: DispatcherProvider
) : VehicleRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val writeMutex = Mutex()

    private val _vehicles = MutableStateFlow<List<VehicleProfile>>(emptyList())
    override val vehicles: StateFlow<List<VehicleProfile>> = _vehicles.asStateFlow()

    private val _activeVehicle = MutableStateFlow(VehicleProfile(id = 1L, name = "سيارتي الرئيسية", isActive = true))
    override val activeVehicle: StateFlow<VehicleProfile> = _activeVehicle.asStateFlow()

    init {
        repoScope.launch {
            refreshVehicles()
        }
    }

    override suspend fun refreshVehicles() {
        val loaded = withContext(dispatcherProvider.io) {
            ensureDefaultVehicleAndQuery()
        }
        publishList(loaded)
    }

    override suspend fun selectActiveVehicle(vehicleId: Long): VehicleProfile? {
        val updated = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val exists = queryVehicleByIdLocked(db, vehicleId) != null
                if (!exists) return@withLock null
                db.beginTransaction()
                try {
                    db.execSQL("UPDATE ${CarMindDatabaseHelper.TABLE_VEHICLES} SET is_active = 0")
                    val cv = ContentValues().apply { put("is_active", 1) }
                    db.update(
                        CarMindDatabaseHelper.TABLE_VEHICLES,
                        cv,
                        "id = ?",
                        arrayOf(vehicleId.toString())
                    )
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                queryAllVehiclesLocked()
            }
        } ?: return null
        publishList(updated)
        return _activeVehicle.value
    }

    override suspend fun saveVehicle(profile: VehicleProfile): Long =
        withContext(dispatcherProvider.io) {
            val cleanName = profile.name.trim().ifBlank { "سيارة جديدة" }
            val normalized = profile.copy(
                name = cleanName,
                modelYear = profile.modelYear.trim(),
                engineDisplacementLiters = profile.engineDisplacementLiters.coerceIn(0.6f, 8.5f),
                fuelPricePerLiter = profile.fuelPricePerLiter.coerceIn(0.5f, 15.0f),
                coolantAlertThresholdC = profile.coolantAlertThresholdC.coerceIn(90, 125),
                batteryLowAlertThresholdV = profile.batteryLowAlertThresholdV.coerceIn(10.5f, 12.6f),
                odometerKm = profile.odometerKm.coerceAtLeast(0.0),
                obdMacAddress = profile.obdMacAddress?.trim()?.ifBlank { null },
                tankCapacityLiters = profile.tankCapacityLiters.coerceIn(20f, 160f),
                vehicleWeightKg = profile.vehicleWeightKg.coerceIn(600f, 4500f)
            )
            var savedId = normalized.id
            val loaded = writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    if (normalized.isActive) {
                        db.execSQL("UPDATE ${CarMindDatabaseHelper.TABLE_VEHICLES} SET is_active = 0")
                    }
                    if (normalized.id <= 0L) {
                        val cv = normalized.toContentValues(includeExplicitId = false)
                        savedId = db.insertOrThrow(CarMindDatabaseHelper.TABLE_VEHICLES, null, cv)
                    } else {
                        val cv = normalized.toContentValues(includeExplicitId = false)
                        val rows = db.update(
                            CarMindDatabaseHelper.TABLE_VEHICLES,
                            cv,
                            "id = ?",
                            arrayOf(normalized.id.toString())
                        )
                        if (rows == 0) {
                            savedId = db.insertOrThrow(
                                CarMindDatabaseHelper.TABLE_VEHICLES,
                                null,
                                normalized.toContentValues(includeExplicitId = true)
                            )
                        }
                    }
                    ensureOneActiveVehicleLocked(db, preferredActiveId = if (normalized.isActive) savedId else null)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                queryAllVehiclesLocked()
            }
            publishList(loaded)
            savedId
        }

    override suspend fun deleteVehicle(vehicleId: Long): Boolean =
        withContext(dispatcherProvider.io) {
            val resultList = writeMutex.withLock {
                val allBefore = queryAllVehiclesLocked()
                if (allBefore.size <= 1) return@withLock null
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    db.delete(
                        CarMindDatabaseHelper.TABLE_VEHICLES,
                        "id = ?",
                        arrayOf(vehicleId.toString())
                    )
                    ensureOneActiveVehicleLocked(db, preferredActiveId = null)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                queryAllVehiclesLocked()
            } ?: return@withContext false
            publishList(resultList)
            true
        }

    override suspend fun updateOdometer(vehicleId: Long, odometerKm: Double) {
        val sanitized = odometerKm.coerceAtLeast(0.0)
        val loaded = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val cv = ContentValues().apply { put("odometer_km", sanitized) }
                db.update(
                    CarMindDatabaseHelper.TABLE_VEHICLES,
                    cv,
                    "id = ?",
                    arrayOf(vehicleId.toString())
                )
                queryAllVehiclesLocked()
            }
        }
        publishList(loaded)
    }

    override suspend fun addOdometerDistance(vehicleId: Long, addedKm: Float) {
        if (!addedKm.isFinite() || addedKm <= 0.01f) return
        val loaded = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val current = queryVehicleByIdLocked(db, vehicleId) ?: return@withLock queryAllVehiclesLocked()
                val updatedKm = (current.odometerKm + addedKm.toDouble()).coerceAtLeast(0.0)
                val cv = ContentValues().apply { put("odometer_km", updatedKm) }
                db.update(
                    CarMindDatabaseHelper.TABLE_VEHICLES,
                    cv,
                    "id = ?",
                    arrayOf(vehicleId.toString())
                )
                queryAllVehiclesLocked()
            }
        }
        publishList(loaded)
    }

    override suspend fun updateActiveVehicleSpecs(
        engineDisplacementLiters: Float,
        fuelPricePerLiter: Float,
        coolantDangerTempC: Int,
        batteryDangerVoltage: Float,
        vehicleName: String?
    ) {
        val loaded = withContext(dispatcherProvider.io) {
            val ensured = ensureDefaultVehicleAndQuery()
            val active = ensured.firstOrNull { it.isActive } ?: ensured.firstOrNull()
                ?: return@withContext ensured
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val cv = ContentValues().apply {
                    put("engine_displacement_l", engineDisplacementLiters.coerceIn(0.6f, 8.5f))
                    put("fuel_price_per_liter", fuelPricePerLiter.coerceIn(0.5f, 15.0f))
                    put("coolant_danger_temp_c", coolantDangerTempC.coerceIn(90, 125))
                    put("battery_danger_voltage", batteryDangerVoltage.coerceIn(10.5f, 12.6f))
                    if (!vehicleName.isNullOrBlank()) {
                        put("name", vehicleName.trim())
                    }
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_VEHICLES,
                    cv,
                    "id = ?",
                    arrayOf(active.id.toString())
                )
                queryAllVehiclesLocked()
            }
        }
        publishList(loaded)
    }

    override suspend fun updateVehicleTankAndWeight(
        vehicleId: Long,
        tankCapacityLiters: Float?,
        vehicleWeightKg: Float?
    ) {
        if (tankCapacityLiters == null && vehicleWeightKg == null) return
        val loaded = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val cv = ContentValues().apply {
                    tankCapacityLiters?.let { put("tank_capacity_l", it.coerceIn(20f, 160f)) }
                    vehicleWeightKg?.let { put("vehicle_weight_kg", it.coerceIn(600f, 4500f)) }
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_VEHICLES,
                    cv,
                    "id = ?",
                    arrayOf(vehicleId.toString())
                )
                queryAllVehiclesLocked()
            }
        }
        publishList(loaded)
    }

    override suspend fun updateVehicleVin(vehicleId: Long, vin: String) {
        val cleanVin = vin.trim().uppercase()
        if (cleanVin.length != 17) return
        val loaded = withContext(dispatcherProvider.io) {
            ensureDefaultVehicleAndQuery()
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val cv = ContentValues().apply {
                    put("vin", cleanVin)
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_VEHICLES,
                    cv,
                    "id = ?",
                    arrayOf(vehicleId.toString())
                )
                queryAllVehiclesLocked()
            }
        }
        publishList(loaded)
    }

    private suspend fun ensureDefaultVehicleAndQuery(): List<VehicleProfile> {
        val initial = writeMutex.withLock { queryAllVehiclesLocked() }
        if (initial.isNotEmpty()) {
            val hasActive = initial.any { it.isActive }
            if (hasActive) return initial
            return writeMutex.withLock {
                val db = dbHelper.writableDatabase
                ensureOneActiveVehicleLocked(db, preferredActiveId = initial.first().id)
                queryAllVehiclesLocked()
            }
        }

        val prefs = preferencesRepository.preferences.first()
        val seeded = VehicleProfile(
            id = 1L,
            name = prefs.vehicleName.trim().ifBlank { "سيارتي الرئيسية" },
            modelYear = "",
            engineDisplacementLiters = prefs.engineDisplacementLiters,
            fuelPricePerLiter = prefs.fuelPricePerLiter,
            coolantAlertThresholdC = prefs.coolantAlertThresholdC,
            batteryLowAlertThresholdV = prefs.batteryLowAlertThresholdV,
            odometerKm = 0.0,
            obdMacAddress = prefs.lastDeviceAddress?.ifBlank { null },
            isActive = true,
            createdAtMs = System.currentTimeMillis()
        )
        return writeMutex.withLock {
            val existingNow = queryAllVehiclesLocked()
            if (existingNow.isNotEmpty()) return@withLock existingNow
            val db = dbHelper.writableDatabase
            db.insertOrThrow(
                CarMindDatabaseHelper.TABLE_VEHICLES,
                null,
                seeded.toContentValues(includeExplicitId = true)
            )
            queryAllVehiclesLocked()
        }
    }

    private fun ensureOneActiveVehicleLocked(
        db: android.database.sqlite.SQLiteDatabase,
        preferredActiveId: Long?
    ) {
        val all = queryAllVehiclesLocked()
        if (all.isEmpty()) return
        if (all.count { it.isActive } == 1) return
        val chosenId = preferredActiveId?.takeIf { id -> all.any { it.id == id } } ?: all.first().id
        db.execSQL("UPDATE ${CarMindDatabaseHelper.TABLE_VEHICLES} SET is_active = 0")
        val cv = ContentValues().apply { put("is_active", 1) }
        db.update(CarMindDatabaseHelper.TABLE_VEHICLES, cv, "id = ?", arrayOf(chosenId.toString()))
    }

    private fun queryAllVehiclesLocked(): List<VehicleProfile> {
        val db = dbHelper.readableDatabase
        val out = ArrayList<VehicleProfile>(8)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_VEHICLES}
            ORDER BY is_active DESC, created_at_ms ASC, id ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursor.toVehicleProfile())
            }
        }
        return out
    }

    private fun queryVehicleByIdLocked(
        db: android.database.sqlite.SQLiteDatabase,
        vehicleId: Long
    ): VehicleProfile? {
        db.rawQuery(
            "SELECT * FROM ${CarMindDatabaseHelper.TABLE_VEHICLES} WHERE id = ? LIMIT 1",
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toVehicleProfile() else null
        }
    }

    private fun publishList(list: List<VehicleProfile>) {
        _vehicles.value = list
        val active = list.firstOrNull { it.isActive } ?: list.firstOrNull()
        if (active != null) {
            _activeVehicle.value = active
        }
    }

    private fun VehicleProfile.toContentValues(includeExplicitId: Boolean): ContentValues =
        ContentValues().apply {
            if (includeExplicitId && id > 0L) {
                put("id", id)
            }
            put("name", name)
            put("model_year", modelYear)
            put("engine_displacement_l", engineDisplacementLiters)
            put("fuel_price_per_liter", fuelPricePerLiter)
            put("coolant_danger_temp_c", coolantAlertThresholdC)
            put("battery_danger_voltage", batteryLowAlertThresholdV)
            put("odometer_km", odometerKm)
            put("obd_mac_address", obdMacAddress ?: "")
            put("vin", vin?.trim()?.uppercase() ?: "")
            put("tank_capacity_l", tankCapacityLiters.coerceIn(20f, 160f))
            put("vehicle_weight_kg", vehicleWeightKg.coerceIn(600f, 4500f))
            put("is_active", if (isActive) 1 else 0)
            put("created_at_ms", createdAtMs)
        }

    override fun release() {
        repoScope.cancel()
    }

    private fun Cursor.toVehicleProfile(): VehicleProfile {
        val vinIdx = getColumnIndex("vin")
        val rawVin = if (vinIdx >= 0) getString(vinIdx)?.trim()?.uppercase()?.ifBlank { null } else null
        val tankIdx = getColumnIndex("tank_capacity_l")
        val tankCap = if (tankIdx >= 0 && !isNull(tankIdx)) getFloat(tankIdx).coerceIn(20f, 160f) else 55f
        val weightIdx = getColumnIndex("vehicle_weight_kg")
        val weightKg = if (weightIdx >= 0 && !isNull(weightIdx)) getFloat(weightIdx).coerceIn(600f, 4500f) else 1300f
        return VehicleProfile(
            id = getLong(getColumnIndexOrThrow("id")),
            name = getString(getColumnIndexOrThrow("name")).orEmpty(),
            modelYear = getString(getColumnIndexOrThrow("model_year")).orEmpty(),
            engineDisplacementLiters = getFloat(getColumnIndexOrThrow("engine_displacement_l")),
            fuelPricePerLiter = getFloat(getColumnIndexOrThrow("fuel_price_per_liter")),
            coolantAlertThresholdC = getInt(getColumnIndexOrThrow("coolant_danger_temp_c")),
            batteryLowAlertThresholdV = getFloat(getColumnIndexOrThrow("battery_danger_voltage")),
            odometerKm = getDouble(getColumnIndexOrThrow("odometer_km")),
            obdMacAddress = getString(getColumnIndexOrThrow("obd_mac_address"))?.ifBlank { null },
            vin = rawVin,
            tankCapacityLiters = tankCap,
            vehicleWeightKg = weightKg,
            isActive = getInt(getColumnIndexOrThrow("is_active")) != 0,
            createdAtMs = getLong(getColumnIndexOrThrow("created_at_ms"))
        )
    }
}
