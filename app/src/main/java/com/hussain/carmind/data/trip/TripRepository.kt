package com.hussain.carmind.data.trip

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRouteEventType
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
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

/**
 * Repository contract for offline SQLite trip persistence, sample querying,
 * 30-day sample pruning, and Mock test data seeding.
 */
interface TripRepository {
    val trips: StateFlow<List<TripRecord>>

    suspend fun refreshTrips()
    suspend fun insertTripWithSamples(
        trip: TripRecord,
        samples: List<TripSample>,
        routePoints: List<TripRoutePoint> = emptyList()
    ): Long
    suspend fun getTripSamples(tripId: Long): List<TripSample>
    suspend fun getTripRoutePoints(tripId: Long): List<TripRoutePoint>
    suspend fun saveRoutePoints(tripId: Long, points: List<TripRoutePoint>)
    suspend fun deleteTrip(tripId: Long)
    suspend fun deleteSimulatedTrips(vehicleId: Long? = null): Int
    suspend fun markTripAiAnalyzed(tripId: Long, analyzed: Boolean = true)
    suspend fun pruneOldSamples(maxAgeDays: Int = 30): Int
    fun pruneOldSamplesAsync(maxAgeDays: Int = 30)
    suspend fun seedMockTrips(fuelPricePerLiter: Float, vehicleName: String, vehicleId: Long = 1L): Int
    fun release() {}
}

/**
 * Pure SQLiteOpenHelper implementation executing ALL database I/O strictly on [DispatcherProvider.io].
 */
class SqliteTripRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : TripRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val writeMutex = Mutex()

    private val _trips = MutableStateFlow<List<TripRecord>>(emptyList())
    override val trips: StateFlow<List<TripRecord>> = _trips.asStateFlow()

    init {
        repoScope.launch {
            refreshTrips()
        }
    }

    override suspend fun refreshTrips() {
        val loaded = withContext(dispatcherProvider.io) {
            queryAllTripsInternal()
        }
        _trips.value = loaded
    }

    override suspend fun insertTripWithSamples(
        trip: TripRecord,
        samples: List<TripSample>,
        routePoints: List<TripRoutePoint>
    ): Long = withContext(dispatcherProvider.io) {
        val insertedId = writeMutex.withLock {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                val tripId = db.insertOrThrow(CarMindDatabaseHelper.TABLE_TRIPS, null, trip.toContentValues())
                for (sample in samples) {
                    db.insertOrThrow(
                        CarMindDatabaseHelper.TABLE_TRIP_SAMPLES,
                        null,
                        sample.toContentValues(tripId)
                    )
                }
                for (point in routePoints) {
                    db.insertOrThrow(
                        CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS,
                        null,
                        point.toContentValues(tripId)
                    )
                }
                db.setTransactionSuccessful()
                tripId
            } finally {
                db.endTransaction()
            }
        }
        _trips.value = queryAllTripsInternal()
        insertedId
    }

    override suspend fun getTripSamples(tripId: Long): List<TripSample> =
        withContext(dispatcherProvider.io) {
            val db = dbHelper.readableDatabase
            val out = ArrayList<TripSample>(128)
            db.rawQuery(
                """
                SELECT id, trip_id, timestamp_ms, speed_kmh, rpm, coolant_c, stft, ltft, maf_gs, engine_load, fuel_economy_km_l,
                       battery_voltage, intake_air_temp_c, throttle_pos, transmission_temp_c
                FROM ${CarMindDatabaseHelper.TABLE_TRIP_SAMPLES}
                WHERE trip_id = ?
                ORDER BY timestamp_ms ASC
                """.trimIndent(),
                arrayOf(tripId.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    out.add(cursor.toTripSample())
                }
            }
            out
        }

    override suspend fun getTripRoutePoints(tripId: Long): List<TripRoutePoint> =
        withContext(dispatcherProvider.io) {
            val db = dbHelper.readableDatabase
            val out = ArrayList<TripRoutePoint>(128)
            db.rawQuery(
                """
                SELECT id, trip_id, timestamp_ms, lat, lng, speed_kmh, rpm, coolant_temp, fuel_economy, event_type
                FROM ${CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS}
                WHERE trip_id = ?
                ORDER BY timestamp_ms ASC
                """.trimIndent(),
                arrayOf(tripId.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    out.add(cursor.toTripRoutePoint())
                }
            }
            out
        }

    override suspend fun saveRoutePoints(tripId: Long, points: List<TripRoutePoint>) {
        if (points.isEmpty()) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    for (point in points) {
                        db.insertOrThrow(
                            CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS,
                            null,
                            point.toContentValues(tripId)
                        )
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        }
    }

    override suspend fun deleteTrip(tripId: Long) {
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    db.delete(
                        CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS,
                        "trip_id = ?",
                        arrayOf(tripId.toString())
                    )
                    db.delete(
                        CarMindDatabaseHelper.TABLE_TRIP_SAMPLES,
                        "trip_id = ?",
                        arrayOf(tripId.toString())
                    )
                    db.delete(
                        CarMindDatabaseHelper.TABLE_TRIPS,
                        "id = ?",
                        arrayOf(tripId.toString())
                    )
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            _trips.value = queryAllTripsInternal()
        }
    }

    override suspend fun deleteSimulatedTrips(vehicleId: Long?): Int = withContext(dispatcherProvider.io) {
        val deletedCount = writeMutex.withLock {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                if (vehicleId != null) {
                    db.execSQL(
                        """
                        DELETE FROM ${CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS}
                        WHERE trip_id IN (SELECT id FROM ${CarMindDatabaseHelper.TABLE_TRIPS} WHERE is_simulated = 1 AND vehicle_id = ?)
                        """.trimIndent(),
                        arrayOf(vehicleId.toString())
                    )
                    db.execSQL(
                        """
                        DELETE FROM ${CarMindDatabaseHelper.TABLE_TRIP_SAMPLES}
                        WHERE trip_id IN (SELECT id FROM ${CarMindDatabaseHelper.TABLE_TRIPS} WHERE is_simulated = 1 AND vehicle_id = ?)
                        """.trimIndent(),
                        arrayOf(vehicleId.toString())
                    )
                    val count = db.delete(
                        CarMindDatabaseHelper.TABLE_TRIPS,
                        "is_simulated = 1 AND vehicle_id = ?",
                        arrayOf(vehicleId.toString())
                    )
                    db.setTransactionSuccessful()
                    count
                } else {
                    db.execSQL(
                        """
                        DELETE FROM ${CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS}
                        WHERE trip_id IN (SELECT id FROM ${CarMindDatabaseHelper.TABLE_TRIPS} WHERE is_simulated = 1)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        DELETE FROM ${CarMindDatabaseHelper.TABLE_TRIP_SAMPLES}
                        WHERE trip_id IN (SELECT id FROM ${CarMindDatabaseHelper.TABLE_TRIPS} WHERE is_simulated = 1)
                        """.trimIndent()
                    )
                    val count = db.delete(
                        CarMindDatabaseHelper.TABLE_TRIPS,
                        "is_simulated = 1",
                        null
                    )
                    db.setTransactionSuccessful()
                    count
                }
            } finally {
                db.endTransaction()
            }
        }
        _trips.value = queryAllTripsInternal()
        deletedCount
    }

    override suspend fun markTripAiAnalyzed(tripId: Long, analyzed: Boolean) {
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put("ai_analyzed", if (analyzed) 1 else 0)
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_TRIPS,
                    values,
                    "id = ?",
                    arrayOf(tripId.toString())
                )
            }
            _trips.value = queryAllTripsInternal()
        }
    }

    override suspend fun pruneOldSamples(maxAgeDays: Int): Int =
        withContext(dispatcherProvider.io) {
            val cutoffMs = System.currentTimeMillis() - (maxAgeDays.coerceAtLeast(1) * 24L * 60L * 60L * 1000L)
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    val removedSamples = db.delete(
                        CarMindDatabaseHelper.TABLE_TRIP_SAMPLES,
                        "timestamp_ms < ?",
                        arrayOf(cutoffMs.toString())
                    )
                    val removedRoutePts = db.delete(
                        CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS,
                        "timestamp_ms < ?",
                        arrayOf(cutoffMs.toString())
                    )
                    db.setTransactionSuccessful()
                    removedSamples + removedRoutePts
                } finally {
                    db.endTransaction()
                }
            }
        }

    override fun pruneOldSamplesAsync(maxAgeDays: Int) {
        repoScope.launch {
            runCatching {
                pruneOldSamples(maxAgeDays)
                refreshTrips()
            }
        }
    }

    override suspend fun seedMockTrips(
        fuelPricePerLiter: Float,
        vehicleName: String,
        vehicleId: Long
    ): Int = withContext(dispatcherProvider.io) {
        val generated = MockTripsGenerator.generateTenTrips(
            fuelPricePerLiter = fuelPricePerLiter,
            vehicleName = vehicleName,
            vehicleId = vehicleId
        )
        writeMutex.withLock {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                for (mockTrip in generated) {
                    val tripId = db.insertOrThrow(
                        CarMindDatabaseHelper.TABLE_TRIPS,
                        null,
                        mockTrip.record.toContentValues()
                    )
                    for (sample in mockTrip.samples) {
                        db.insertOrThrow(
                            CarMindDatabaseHelper.TABLE_TRIP_SAMPLES,
                            null,
                            sample.toContentValues(tripId)
                        )
                    }
                    for (point in mockTrip.routePoints) {
                        db.insertOrThrow(
                            CarMindDatabaseHelper.TABLE_TRIP_ROUTE_POINTS,
                            null,
                            point.toContentValues(tripId)
                        )
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        _trips.value = queryAllTripsInternal()
        generated.size
    }

    private fun queryAllTripsInternal(): List<TripRecord> {
        val db = dbHelper.readableDatabase
        val result = ArrayList<TripRecord>(64)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_TRIPS}
            ORDER BY start_time_ms DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toTripRecord())
            }
        }
        return result
    }

    private fun TripRecord.toContentValues(): ContentValues = ContentValues().apply {
        put("start_time_ms", startTimeMs)
        put("end_time_ms", endTimeMs)
        put("distance_km", distanceKm)
        put("duration_seconds", durationSeconds)
        put("idle_seconds", idleSeconds)
        put("total_fuel_liters", totalFuelLiters)
        put("idle_fuel_liters", idleFuelLiters)
        put("fuel_cost_sar", fuelCostSar)
        put("avg_fuel_economy_km_l", avgFuelEconomyKmPerL)
        put("max_fuel_economy_km_l", maxFuelEconomyKmPerL)
        put("avg_speed_kmh", avgSpeedKmh)
        put("max_speed_kmh", maxSpeedKmh)
        put("avg_rpm", avgRpm)
        put("max_rpm", maxRpm)
        put("avg_coolant_c", avgCoolantC)
        put("max_coolant_c", maxCoolantC)
        put("avg_iat_c", avgIatC)
        put("max_iat_c", maxIatC)
        put("avg_maf_gs", avgMafGs)
        put("max_maf_gs", maxMafGs)
        put("avg_engine_load", avgEngineLoad)
        put("max_engine_load", maxEngineLoad)
        put("avg_stft", avgStft)
        put("avg_ltft", avgLtft)
        put("harsh_accel_count", harshAccelCount)
        put("harsh_brake_count", harshBrakeCount)
        put("overspeed_count", overspeedCount)
        put("overspeed_seconds", overspeedSeconds)
        put("high_rpm_seconds", highRpmSeconds)
        put("co2_kg", co2Kg)
        put("safe_score", safeScore)
        put("eco_score", ecoScore)
        put("health_status", healthStatus.name)
        put("health_reasons_json", encodeStringListJson(healthReasons))
        put("ai_summary_json", aiSummaryJson)
        put("ai_analyzed", if (aiAnalyzed) 1 else 0)
        put("is_simulated", if (isSimulated) 1 else 0)
        put("vehicle_id", vehicleId)
        put("vehicle_name", vehicleName)
        put("dtc_codes_json", encodeStringListJson(dtcCodes))
    }

    private fun TripSample.toContentValues(tripId: Long): ContentValues = ContentValues().apply {
        put("trip_id", tripId)
        put("timestamp_ms", timestampMs)
        put("speed_kmh", speedKmh)
        put("rpm", rpm)
        put("coolant_c", coolantC)
        put("stft", stft)
        put("ltft", ltft)
        put("maf_gs", mafGs)
        put("engine_load", engineLoad)
        put("fuel_economy_km_l", fuelEconomyKmPerL)
        put("battery_voltage", batteryVoltage)
        put("intake_air_temp_c", intakeAirTempC)
        put("throttle_pos", throttlePos)
        if (transmissionTempC != null) {
            put("transmission_temp_c", transmissionTempC)
        } else {
            putNull("transmission_temp_c")
        }
    }

    private fun TripRoutePoint.toContentValues(tripId: Long): ContentValues = ContentValues().apply {
        put("trip_id", tripId)
        put("timestamp_ms", timestampMs)
        put("lat", lat)
        put("lng", lng)
        put("speed_kmh", speedKmh)
        put("rpm", rpm)
        put("coolant_temp", coolantTemp)
        put("fuel_economy", fuelEconomy)
        put("event_type", eventType.name)
    }

    private fun Cursor.toTripRecord(): TripRecord = TripRecord(
        id = getLong(getColumnIndexOrThrow("id")),
        startTimeMs = getLong(getColumnIndexOrThrow("start_time_ms")),
        endTimeMs = getLong(getColumnIndexOrThrow("end_time_ms")),
        distanceKm = getFloat(getColumnIndexOrThrow("distance_km")),
        durationSeconds = getInt(getColumnIndexOrThrow("duration_seconds")),
        idleSeconds = getInt(getColumnIndexOrThrow("idle_seconds")),
        totalFuelLiters = getFloat(getColumnIndexOrThrow("total_fuel_liters")),
        idleFuelLiters = getFloat(getColumnIndexOrThrow("idle_fuel_liters")),
        fuelCostSar = getFloat(getColumnIndexOrThrow("fuel_cost_sar")),
        avgFuelEconomyKmPerL = getFloat(getColumnIndexOrThrow("avg_fuel_economy_km_l")),
        maxFuelEconomyKmPerL = getFloat(getColumnIndexOrThrow("max_fuel_economy_km_l")),
        avgSpeedKmh = getFloat(getColumnIndexOrThrow("avg_speed_kmh")),
        maxSpeedKmh = getInt(getColumnIndexOrThrow("max_speed_kmh")),
        avgRpm = getInt(getColumnIndexOrThrow("avg_rpm")),
        maxRpm = getInt(getColumnIndexOrThrow("max_rpm")),
        avgCoolantC = getFloat(getColumnIndexOrThrow("avg_coolant_c")),
        maxCoolantC = getInt(getColumnIndexOrThrow("max_coolant_c")),
        avgIatC = getFloat(getColumnIndexOrThrow("avg_iat_c")),
        maxIatC = getInt(getColumnIndexOrThrow("max_iat_c")),
        avgMafGs = getFloat(getColumnIndexOrThrow("avg_maf_gs")),
        maxMafGs = getFloat(getColumnIndexOrThrow("max_maf_gs")),
        avgEngineLoad = getFloat(getColumnIndexOrThrow("avg_engine_load")),
        maxEngineLoad = getFloat(getColumnIndexOrThrow("max_engine_load")),
        avgStft = getFloat(getColumnIndexOrThrow("avg_stft")),
        avgLtft = getFloat(getColumnIndexOrThrow("avg_ltft")),
        harshAccelCount = getInt(getColumnIndexOrThrow("harsh_accel_count")),
        harshBrakeCount = getInt(getColumnIndexOrThrow("harsh_brake_count")),
        overspeedCount = getInt(getColumnIndexOrThrow("overspeed_count")),
        overspeedSeconds = getInt(getColumnIndexOrThrow("overspeed_seconds")),
        highRpmSeconds = getInt(getColumnIndexOrThrow("high_rpm_seconds")),
        co2Kg = getFloat(getColumnIndexOrThrow("co2_kg")),
        safeScore = getInt(getColumnIndexOrThrow("safe_score")),
        ecoScore = getInt(getColumnIndexOrThrow("eco_score")),
        healthStatus = TripHealthStatus.fromStored(getString(getColumnIndexOrThrow("health_status"))),
        healthReasons = decodeStringListJson(getString(getColumnIndexOrThrow("health_reasons_json"))),
        aiSummaryJson = getString(getColumnIndexOrThrow("ai_summary_json")).orEmpty(),
        aiAnalyzed = getInt(getColumnIndexOrThrow("ai_analyzed")) != 0,
        isSimulated = getInt(getColumnIndexOrThrow("is_simulated")) != 0,
        vehicleId = getColumnIndex("vehicle_id").let { idx ->
            if (idx >= 0 && !isNull(idx)) getLong(idx).coerceAtLeast(1L) else 1L
        },
        vehicleName = getString(getColumnIndexOrThrow("vehicle_name")).orEmpty(),
        dtcCodes = decodeStringListJson(getString(getColumnIndexOrThrow("dtc_codes_json")))
    )

    private fun Cursor.toTripSample(): TripSample = TripSample(
        id = getLong(getColumnIndexOrThrow("id")),
        tripId = getLong(getColumnIndexOrThrow("trip_id")),
        timestampMs = getLong(getColumnIndexOrThrow("timestamp_ms")),
        speedKmh = getInt(getColumnIndexOrThrow("speed_kmh")),
        rpm = getInt(getColumnIndexOrThrow("rpm")),
        coolantC = getInt(getColumnIndexOrThrow("coolant_c")),
        stft = getFloat(getColumnIndexOrThrow("stft")),
        ltft = getFloat(getColumnIndexOrThrow("ltft")),
        mafGs = getFloat(getColumnIndexOrThrow("maf_gs")),
        engineLoad = getFloat(getColumnIndexOrThrow("engine_load")),
        fuelEconomyKmPerL = getFloat(getColumnIndexOrThrow("fuel_economy_km_l")),
        batteryVoltage = getColumnIndex("battery_voltage").let { idx ->
            if (idx >= 0 && !isNull(idx)) getFloat(idx) else 0f
        },
        intakeAirTempC = getColumnIndex("intake_air_temp_c").let { idx ->
            if (idx >= 0 && !isNull(idx)) getInt(idx) else 0
        },
        throttlePos = getColumnIndex("throttle_pos").let { idx ->
            if (idx >= 0 && !isNull(idx)) getFloat(idx) else 0f
        },
        transmissionTempC = getColumnIndex("transmission_temp_c").let { idx ->
            if (idx >= 0 && !isNull(idx)) getFloat(idx) else null
        }
    )

    private fun Cursor.toTripRoutePoint(): TripRoutePoint = TripRoutePoint(
        id = getLong(getColumnIndexOrThrow("id")),
        tripId = getLong(getColumnIndexOrThrow("trip_id")),
        timestampMs = getLong(getColumnIndexOrThrow("timestamp_ms")),
        lat = getDouble(getColumnIndexOrThrow("lat")),
        lng = getDouble(getColumnIndexOrThrow("lng")),
        speedKmh = getInt(getColumnIndexOrThrow("speed_kmh")),
        rpm = getInt(getColumnIndexOrThrow("rpm")),
        coolantTemp = getInt(getColumnIndexOrThrow("coolant_temp")),
        fuelEconomy = getFloat(getColumnIndexOrThrow("fuel_economy")),
        eventType = TripRouteEventType.fromStored(getString(getColumnIndexOrThrow("event_type")))
    )

    override fun release() {
        repoScope.cancel()
    }

    private fun encodeStringListJson(list: List<String>): String =
        JSONArray().apply { list.forEach { put(it) } }.toString()

    private fun decodeStringListJson(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "")
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }
}
