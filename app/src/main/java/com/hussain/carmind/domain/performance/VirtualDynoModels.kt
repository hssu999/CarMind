package com.hussain.carmind.domain.performance

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single interpolated RPM point on the Virtual Dyno torque/horsepower curve.
 */
data class DynoCurvePoint(
    val rpm: Int,
    val speedKmh: Int,
    val hp: Float,
    val torqueNm: Float
)

/**
 * Saved dyno pull persisted in SQLite `dyno_runs`.
 */
data class DynoRunRecord(
    val id: Long = 0L,
    val vehicleId: Long,
    val timestampMs: Long = System.currentTimeMillis(),
    val peakHp: Float,
    val peakTorqueNm: Float,
    val peakHpRpm: Int,
    val peakTorqueRpm: Int,
    val vehicleWeightKg: Float,
    val points: List<DynoCurvePoint>,
    val note: String = ""
)

data class LiveDynoState(
    val isRecording: Boolean = false,
    val sampleCount: Int = 0,
    val currentRpm: Int = 0,
    val currentHp: Float = 0f,
    val currentTorqueNm: Float = 0f,
    val peakHpSoFar: Float = 0f,
    val peakTorqueSoFar: Float = 0f,
    val livePoints: List<DynoCurvePoint> = emptyList()
)

/**
 * Pure physics/MAF estimator converting consecutive speed, RPM, MAF, and vehicle mass samples
 * into smoothed RPM-indexed Horsepower (`HP`) and Torque (`N·m`) curves.
 */
object VirtualDynoCalculator {

    private const val GRAVITY = 9.80665f
    private const val AIR_DENSITY_HALF_CDA = 0.42f // 0.5 * 1.225 * ~0.68 CdA
    private const val ROLLING_CRR = 0.015f

    /**
     * Computes instantaneous estimated crank HP & N·m from consecutive telemetry samples.
     */
    fun estimateInstantPower(
        rpm: Int,
        speedKmh: Int,
        prevSpeedKmh: Int,
        deltaSeconds: Float,
        mafGs: Float,
        vehicleWeightKg: Float
    ): Pair<Float, Float> {
        if (rpm < 900 || mafGs <= 0.5f && speedKmh <= 2) return 0f to 0f

        val massKg = vehicleWeightKg.coerceIn(600f, 4500f)
        val v1 = prevSpeedKmh / 3.6f
        val v2 = speedKmh / 3.6f
        val vMid = ((v1 + v2) * 0.5f).coerceAtLeast(1f)

        val roadDynoHp = if (deltaSeconds in 0.05f..1.5f && v2 > v1 + 0.12f) {
            val accel = ((v2 - v1) / deltaSeconds).coerceIn(0f, 11.5f)
            val inertialForce = massKg * 1.07f * accel
            val dragForce = AIR_DENSITY_HALF_CDA * vMid * vMid
            val rollForce = massKg * GRAVITY * ROLLING_CRR
            val wheelWatts = (inertialForce + dragForce + rollForce) * vMid
            val wheelHp = wheelWatts / 745.7f
            // Account for typical ~15% drivetrain loss to estimate crank HP
            (wheelHp / 0.85f).coerceIn(0f, 950f)
        } else 0f

        // Thermodynamic airflow benchmark (~1.25–1.35 HP per g/s MAF at stoichiometric full load)
        val mafEstimateHp = if (mafGs > 1.5f) (mafGs * 1.28f).coerceIn(0f, 950f) else 0f

        val hp = when {
            roadDynoHp > 5f && mafEstimateHp > 5f -> (roadDynoHp * 0.65f + mafEstimateHp * 0.35f)
            roadDynoHp > 5f -> roadDynoHp
            else -> mafEstimateHp
        }.coerceIn(0f, 950f)

        val torqueNm = if (rpm > 0) ((hp * 7127f) / rpm.toFloat()).coerceIn(0f, 1200f) else 0f
        return hp to torqueNm
    }

    /**
     * Bins raw samples into ordered 250-RPM buckets for smooth canvas rendering.
     */
    fun buildSmoothedCurve(rawPoints: List<DynoCurvePoint>): List<DynoCurvePoint> {
        if (rawPoints.isEmpty()) return emptyList()
        val grouped = rawPoints
            .filter { it.rpm >= 1000 && it.hp > 0.5f }
            .groupBy { ((it.rpm + 125) / 250) * 250 }
            .toSortedMap()

        if (grouped.isEmpty()) return emptyList()
        val binned = grouped.map { (bucketRpm, list) ->
            val avgHp = list.map { it.hp }.average().toFloat()
            val avgSpeed = list.map { it.speedKmh }.average().roundToInt()
            val tq = ((avgHp * 7127f) / bucketRpm.toFloat()).coerceAtLeast(0f)
            DynoCurvePoint(
                rpm = bucketRpm,
                speedKmh = avgSpeed,
                hp = avgHp,
                torqueNm = tq
            )
        }
        if (binned.size < 3) return binned
        // Light 3-point weighted moving average for cleaner curve smoothness
        return binned.mapIndexed { idx, pt ->
            if (idx == 0 || idx == binned.lastIndex) {
                pt
            } else {
                val prev = binned[idx - 1]
                val next = binned[idx + 1]
                val smoothHp = prev.hp * 0.22f + pt.hp * 0.56f + next.hp * 0.22f
                val smoothTq = ((smoothHp * 7127f) / pt.rpm.toFloat()).coerceAtLeast(0f)
                pt.copy(hp = smoothHp, torqueNm = smoothTq)
            }
        }
    }

    /**
     * Generates a clean simulated full-throttle pull curve for testing Dyno UI cleanly in Mock mode.
     */
    fun generateMockPullPoints(vehicleWeightKg: Float): List<DynoCurvePoint> {
        val baseScale = (vehicleWeightKg / 1350f).coerceIn(0.85f, 1.35f)
        val rpms = (1500..6500 step 250)
        return rpms.map { rpm ->
            val x = (rpm - 1500) / 5000f
            val tqShape = 148f + 56f * kotlin.math.sin(x * Math.PI).toFloat() - 22f * abs(x - 0.52f)
            val torqueNm = (tqShape * baseScale).coerceAtLeast(95f)
            val hp = (torqueNm * rpm) / 7127f
            DynoCurvePoint(
                rpm = rpm,
                speedKmh = (22 + x * 98f).roundToInt(),
                hp = hp,
                torqueNm = torqueNm
            )
        }
    }

    fun pointsToJson(points: List<DynoCurvePoint>): String =
        JSONArray().apply {
            points.forEach { p ->
                put(
                    JSONObject().apply {
                        put("r", p.rpm)
                        put("s", p.speedKmh)
                        put("h", (p.hp * 10.0).roundToInt() / 10.0)
                        put("t", (p.torqueNm * 10.0).roundToInt() / 10.0)
                    }
                )
            }
        }.toString()

    fun pointsFromJson(raw: String): List<DynoCurvePoint> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DynoCurvePoint(
                            rpm = obj.optInt("r", 0),
                            speedKmh = obj.optInt("s", 0),
                            hp = obj.optDouble("h", 0.0).toFloat(),
                            torqueNm = obj.optDouble("t", 0.0).toFloat()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
