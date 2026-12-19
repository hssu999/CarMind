package com.hussain.carmind.data.performance

import com.hussain.carmind.domain.performance.PerformanceCurvePoint
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.domain.performance.PerformanceSplitEntry
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-dependency JSON serializer/deserializer for acceleration & braking run records
 * built on `org.json` for lightweight DataStore persistence.
 */
object PerformanceHistoryJsonSerializer {

    private const val MAX_STORED_RECORDS = 80
    private const val MAX_STORED_CURVE_POINTS = 64

    fun toJson(records: List<PerformanceRunRecord>): String {
        val capped = records.take(MAX_STORED_RECORDS)
        val array = JSONArray()
        capped.forEach { record ->
            array.put(recordToJson(record))
        }
        return array.toString()
    }

    fun fromJson(raw: String?): List<PerformanceRunRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.let { obj ->
                        parseRecord(obj)?.let(::add)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun recordToJson(record: PerformanceRunRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        put("vehicleId", record.vehicleId)
        put("testKey", record.testKey)
        put("testTitleArabic", record.testTitleArabic)
        put("elapsedSeconds", record.elapsedSeconds)
        put("distanceMeters", record.distanceMeters.toDouble())
        put("peakRpm", record.peakRpm)
        put("maxSpeedKmh", record.maxSpeedKmh)
        put("startSpeedKmh", record.startSpeedKmh)
        put("targetSpeedKmh", record.targetSpeedKmh)
        put("isBraking", record.isBraking)
        put("isQuarterMile", record.isQuarterMile)
        put("isSimulated", record.isSimulated)
        put("timestampMillis", record.timestampMillis)

        val sampledCurve = downsampleCurve(record.curvePoints, MAX_STORED_CURVE_POINTS)
        put("curvePoints", JSONArray().apply {
            sampledCurve.forEach { pt ->
                put(JSONObject().apply {
                    put("t", pt.timeSec.toDouble())
                    put("v", pt.speedKmh.toDouble())
                })
            }
        })

        if (record.splits.isNotEmpty()) {
            put("splits", JSONArray().apply {
                record.splits.forEach { sp ->
                    put(JSONObject().apply {
                        put("k", sp.splitKey)
                        put("la", sp.labelArabic)
                        put("sl", sp.shortLabel)
                        put("t", sp.elapsedSeconds)
                        put("d", sp.distanceMeters.toDouble())
                        put("v", sp.speedAtCaptureKmh)
                        put("dist", sp.isDistanceSplit)
                    })
                }
            })
        }
    }

    private fun parseRecord(obj: JSONObject): PerformanceRunRecord? {
        val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: return null
        val vehicleId = obj.optLong("vehicleId", 1L).takeIf { it > 0L } ?: 1L
        val testKey = obj.optString("testKey", "").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("testTitleArabic", "").ifBlank { testKey }
        val elapsed = obj.optDouble("elapsedSeconds", Double.NaN)
        if (!elapsed.isFinite() || elapsed <= 0.0) return null
        val distance = obj.optDouble("distanceMeters", 0.0).toFloat().coerceAtLeast(0f)
        val peakRpm = obj.optInt("peakRpm", 0).coerceAtLeast(0)
        val maxSpeed = obj.optInt("maxSpeedKmh", 0).coerceAtLeast(0)
        val startSpeed = obj.optInt("startSpeedKmh", 0).coerceAtLeast(0)
        val targetSpeed = obj.optInt("targetSpeedKmh", 0).coerceAtLeast(0)
        val isBraking = obj.optBoolean("isBraking", false)
        val isQuarterMile = obj.optBoolean("isQuarterMile", false)
        val isSimulated = obj.optBoolean("isSimulated", false)
        val timestampMillis = obj.optLong("timestampMillis", 0L)

        val curveArray = obj.optJSONArray("curvePoints")
        val curvePoints = buildList {
            if (curveArray != null) {
                for (i in 0 until curveArray.length()) {
                    curveArray.optJSONObject(i)?.let { ptObj ->
                        val t = ptObj.optDouble("t", Double.NaN).toFloat()
                        val v = ptObj.optDouble("v", Double.NaN).toFloat()
                        if (t.isFinite() && v.isFinite()) {
                            add(PerformanceCurvePoint(timeSec = t, speedKmh = v))
                        }
                    }
                }
            }
        }

        val splitsArray = obj.optJSONArray("splits")
        val splits = buildList {
            if (splitsArray != null) {
                for (i in 0 until splitsArray.length()) {
                    splitsArray.optJSONObject(i)?.let { spObj ->
                        val k = spObj.optString("k", "").takeIf { it.isNotBlank() } ?: return@let
                        val t = spObj.optDouble("t", Double.NaN)
                        if (!t.isFinite() || t <= 0.0) return@let
                        val la = spObj.optString("la", k).ifBlank { k }
                        val sl = spObj.optString("sl", k).ifBlank { k }
                        val d = spObj.optDouble("d", 0.0).toFloat().coerceAtLeast(0f)
                        val v = spObj.optInt("v", 0).coerceAtLeast(0)
                        val dist = spObj.optBoolean("dist", false)
                        add(
                            PerformanceSplitEntry(
                                splitKey = k,
                                labelArabic = la,
                                shortLabel = sl,
                                elapsedSeconds = t,
                                distanceMeters = d,
                                speedAtCaptureKmh = v,
                                isDistanceSplit = dist
                            )
                        )
                    }
                }
            }
        }

        return PerformanceRunRecord(
            id = id,
            vehicleId = vehicleId,
            testKey = testKey,
            testTitleArabic = title,
            elapsedSeconds = elapsed,
            distanceMeters = distance,
            peakRpm = peakRpm,
            maxSpeedKmh = maxSpeed,
            startSpeedKmh = startSpeed,
            targetSpeedKmh = targetSpeed,
            isBraking = isBraking,
            isQuarterMile = isQuarterMile,
            isSimulated = isSimulated,
            timestampMillis = timestampMillis,
            curvePoints = curvePoints,
            splits = splits
        )
    }

    private fun downsampleCurve(
        points: List<PerformanceCurvePoint>,
        maxPoints: Int
    ): List<PerformanceCurvePoint> {
        if (points.size <= maxPoints) return points
        val result = ArrayList<PerformanceCurvePoint>(maxPoints)
        val step = (points.size - 1).toFloat() / (maxPoints - 1).toFloat()
        for (i in 0 until maxPoints) {
            val idx = (i * step).toInt().coerceIn(0, points.lastIndex)
            result.add(points[idx])
        }
        return result
    }
}
