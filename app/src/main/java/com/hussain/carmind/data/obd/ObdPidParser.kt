package com.hussain.carmind.data.obd

/**
 * Pure Kotlin parser for ELM327 / Vgate vLinker FS OBD-II responses.
 * Tolerates both space-stripped (`ATS0`, e.g. `410C1AF8`) and spaced (`41 0C 1A F8`) frames,
 * as well as multi-ECU responses across 30+ standard Mode 01 PIDs.
 */
object ObdPidParser {

    private const val MODE_01_RESPONSE = 0x41
    private const val PID_ENGINE_LOAD = 0x04
    private const val PID_COOLANT_TEMP = 0x05
    private const val PID_STFT_BANK1 = 0x06
    private const val PID_LTFT_BANK1 = 0x07
    private const val PID_STFT_BANK2 = 0x08
    private const val PID_LTFT_BANK2 = 0x09
    private const val PID_FUEL_PRESSURE = 0x0A
    private const val PID_MAP_PRESSURE = 0x0B
    private const val PID_RPM = 0x0C
    private const val PID_SPEED = 0x0D
    private const val PID_TIMING_ADVANCE = 0x0E
    private const val PID_INTAKE_AIR_TEMP = 0x0F
    private const val PID_MAF = 0x10
    private const val PID_THROTTLE_POS = 0x11
    private const val PID_O2_B1S1 = 0x14
    private const val PID_O2_B1S2 = 0x15
    private const val PID_ENGINE_RUNTIME = 0x1F
    private const val PID_MIL_DISTANCE = 0x21
    private const val PID_FUEL_RAIL_PRESSURE = 0x22
    private const val PID_FUEL_RAIL_GAUGE_PRESSURE = 0x23
    private const val PID_FUEL_LEVEL = 0x2F
    private const val PID_DIST_SINCE_CLEAR = 0x31
    private const val PID_BARO_PRESSURE = 0x33
    private const val PID_CATALYST_TEMP = 0x3C
    private const val PID_CONTROL_MODULE_VOLTAGE = 0x42
    private const val PID_ABSOLUTE_LOAD = 0x43
    private const val PID_COMMANDED_EQUIV_RATIO = 0x44
    private const val PID_AMBIENT_AIR_TEMP = 0x46
    private const val PID_ACCELERATOR_PEDAL = 0x49

    private val voltageRegex = Regex("""(\d+(?:\.\d+)?)\s*[Vv]?""")
    private val nonHexRegex = Regex("""[^0-9A-Fa-f]""")

    fun parseRpm(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_RPM, minDataBytes = 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 4
    }

    fun parseSpeed(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_SPEED, minDataBytes = 1) ?: return null
        return bytes[0]
    }

    fun parseCoolantTemp(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_COOLANT_TEMP, minDataBytes = 1) ?: return null
        return bytes[0] - 40
    }

    fun parseStft(rawResponse: String): Float? = parseFuelTrim(rawResponse, PID_STFT_BANK1)

    fun parseLtft(rawResponse: String): Float? = parseFuelTrim(rawResponse, PID_LTFT_BANK1)

    fun parseStftBank2(rawResponse: String): Float? = parseFuelTrim(rawResponse, PID_STFT_BANK2)

    fun parseLtftBank2(rawResponse: String): Float? = parseFuelTrim(rawResponse, PID_LTFT_BANK2)

    fun parseMaf(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_MAF, minDataBytes = 2) ?: return null
        val maf = ((bytes[0] * 256) + bytes[1]) / 100f
        return FuelEconomyCalculator.roundToTwoDecimals(maf)
    }

    fun parseBatteryVoltage(rawResponse: String): Float? {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (Elm327Protocol.isErrorResponse(cleaned)) return null
        val match = voltageRegex.find(cleaned) ?: return null
        val value = match.groupValues[1].toFloatOrNull() ?: return null
        if (value !in 5f..24f) return null
        return FuelEconomyCalculator.roundToSingleDecimal(value)
    }

    fun parseControlModuleVoltage(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_CONTROL_MODULE_VOLTAGE, minDataBytes = 2)
            ?: return null
        val voltage = ((bytes[0] * 256) + bytes[1]) / 1000f
        if (voltage !in 5f..24f) return null
        return FuelEconomyCalculator.roundToSingleDecimal(voltage)
    }

    fun parseEngineLoad(rawResponse: String): Float? = parsePercentByte(rawResponse, PID_ENGINE_LOAD)

    fun parseThrottlePosition(rawResponse: String): Float? = parsePercentByte(rawResponse, PID_THROTTLE_POS)

    fun parseFuelLevel(rawResponse: String): Float? = parsePercentByte(rawResponse, PID_FUEL_LEVEL)

    fun parseAcceleratorPedal(rawResponse: String): Float? = parsePercentByte(rawResponse, PID_ACCELERATOR_PEDAL)

    fun parseIntakeAirTemp(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_INTAKE_AIR_TEMP, minDataBytes = 1) ?: return null
        return bytes[0] - 40
    }

    fun parseAmbientAirTemp(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_AMBIENT_AIR_TEMP, minDataBytes = 1) ?: return null
        return bytes[0] - 40
    }

    fun parseTimingAdvance(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_TIMING_ADVANCE, minDataBytes = 1) ?: return null
        val deg = (bytes[0] / 2f) - 64f
        return FuelEconomyCalculator.roundToSingleDecimal(deg)
    }

    fun parseMapPressure(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_MAP_PRESSURE, minDataBytes = 1) ?: return null
        return bytes[0]
    }

    fun parseBaroPressure(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_BARO_PRESSURE, minDataBytes = 1) ?: return null
        return bytes[0]
    }

    fun parseFuelPressure(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_FUEL_PRESSURE, minDataBytes = 1) ?: return null
        return bytes[0] * 3
    }

    fun parseFuelRailPressure(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_FUEL_RAIL_PRESSURE, minDataBytes = 2) ?: return null
        val kpa = ((bytes[0] * 256) + bytes[1]) * 0.079f
        return FuelEconomyCalculator.roundToSingleDecimal(kpa)
    }

    fun parseFuelRailGaugePressure(rawResponse: String): Int? {
        val bytes = extractMode01DataBytes(rawResponse, PID_FUEL_RAIL_GAUGE_PRESSURE, minDataBytes = 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) * 10
    }

    fun parseO2Bank1Sensor1Voltage(rawResponse: String): Float? = parseO2Voltage(rawResponse, PID_O2_B1S1)

    fun parseO2Bank1Sensor2Voltage(rawResponse: String): Float? = parseO2Voltage(rawResponse, PID_O2_B1S2)

    fun parseEngineRunTime(rawResponse: String): Int? = parseTwoByteInt(rawResponse, PID_ENGINE_RUNTIME)

    fun parseMilDistance(rawResponse: String): Int? = parseTwoByteInt(rawResponse, PID_MIL_DISTANCE)

    fun parseDistanceSinceClear(rawResponse: String): Int? = parseTwoByteInt(rawResponse, PID_DIST_SINCE_CLEAR)

    fun parseCatalystTemp(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_CATALYST_TEMP, minDataBytes = 2) ?: return null
        val temp = (((bytes[0] * 256) + bytes[1]) / 10f) - 40f
        return FuelEconomyCalculator.roundToSingleDecimal(temp)
    }

    fun parseAbsoluteLoad(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_ABSOLUTE_LOAD, minDataBytes = 2) ?: return null
        val pct = ((bytes[0] * 256) + bytes[1]) * 100f / 255f
        return FuelEconomyCalculator.roundToSingleDecimal(pct)
    }

    fun parseCommandedAfr(rawResponse: String): Float? {
        val bytes = extractMode01DataBytes(rawResponse, PID_COMMANDED_EQUIV_RATIO, minDataBytes = 2) ?: return null
        val lambda = ((bytes[0] * 256) + bytes[1]) * 2f / 65536f
        val afr = lambda * 14.7f
        return FuelEconomyCalculator.roundToTwoDecimals(afr)
    }

    private fun parsePercentByte(rawResponse: String, pid: Int): Float? {
        val bytes = extractMode01DataBytes(rawResponse, pid, minDataBytes = 1) ?: return null
        val pct = (bytes[0] * 100f) / 255f
        return FuelEconomyCalculator.roundToSingleDecimal(pct)
    }

    private fun parseO2Voltage(rawResponse: String, pid: Int): Float? {
        val bytes = extractMode01DataBytes(rawResponse, pid, minDataBytes = 2) ?: return null
        if (bytes[0] == 0xFF && bytes[1] == 0xFF) return null
        val voltage = bytes[0] / 200f
        return FuelEconomyCalculator.roundToTwoDecimals(voltage)
    }

    private fun parseTwoByteInt(rawResponse: String, pid: Int): Int? {
        val bytes = extractMode01DataBytes(rawResponse, pid, minDataBytes = 2) ?: return null
        return (bytes[0] * 256) + bytes[1]
    }

    private fun parseFuelTrim(rawResponse: String, pid: Int): Float? {
        val bytes = extractMode01DataBytes(rawResponse, pid, minDataBytes = 1) ?: return null
        val trim = ((bytes[0] - 128) * 100f) / 128f
        return FuelEconomyCalculator.roundToSingleDecimal(trim)
    }

    internal fun extractMode01DataBytes(
        rawResponse: String,
        expectedPid: Int,
        minDataBytes: Int
    ): List<Int>? {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (Elm327Protocol.isErrorResponse(cleaned)) return null

        val lines = cleaned.split('\n')
        for (line in lines) {
            val rawHex = line.replace(nonHexRegex, "")
            val hexOnly = if (rawHex.length >= 9 && rawHex.length % 2 == 1 && rawHex.startsWith("7E", ignoreCase = true)) {
                "0$rawHex"
            } else {
                rawHex
            }
            if (hexOnly.length < 4 || hexOnly.length % 2 != 0) continue

            val frameBytes = parseHexBytes(hexOnly) ?: continue
            val payloadOffset = findMode01HeaderIndex(frameBytes, expectedPid) ?: continue
            val dataBytes = frameBytes.drop(payloadOffset + 2)
            if (dataBytes.size >= minDataBytes) {
                return dataBytes
            }
        }
        return null
    }

    private fun findMode01HeaderIndex(bytes: List<Int>, expectedPid: Int): Int? {
        if (bytes.size >= 2 && bytes[0] == MODE_01_RESPONSE && bytes[1] == expectedPid) {
            return 0
        }
        for (i in 1 until bytes.size - 1) {
            if (bytes[i] == MODE_01_RESPONSE && bytes[i + 1] == expectedPid) {
                return i
            }
        }
        return null
    }

    private fun parseHexBytes(hex: String): List<Int>? {
        val result = ArrayList<Int>(hex.length / 2)
        for (i in hex.indices step 2) {
            val byteVal = hex.substring(i, i + 2).toIntOrNull(16) ?: return null
            result.add(byteVal)
        }
        return result
    }

    /**
     * Parses a 17-character ISO 3779 VIN from a `Mode 09 PID 02` (`0902`) ELM327 response.
     * Supports CAN ISO-TP multi-frame (`0:490201...`, `1:...`, `2:...`) as well as KWP/ISO-9141
     * repeated-header frames (`490201...`, `490202...`). Returns `null` on `NO DATA` or invalid payload.
     */
    fun parseVin(rawResponse: String): String? {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (cleaned.isBlank() || Elm327Protocol.isErrorResponse(cleaned)) return null

        val vinRegex = Regex("[A-HJ-NPR-Z0-9]{17}")
        val payloadBytes = ArrayList<Int>(24)
        val lines = cleaned.split('\n')

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            val afterColon = line.substringAfter(':', line).replace(nonHexRegex, "")
            // Skip CAN ISO-TP total-length header line (e.g. "014" or "013")
            if (afterColon.length <= 4 && line.indexOf(':') < 0) continue
            val normalizedHex = if (afterColon.length >= 9 && afterColon.length % 2 == 1 &&
                afterColon.startsWith("7E", ignoreCase = true)
            ) {
                "0$afterColon"
            } else {
                afterColon
            }
            if (normalizedHex.length < 2 || normalizedHex.length % 2 != 0) continue
            val bytes = parseHexBytes(normalizedHex) ?: continue

            val mode09Idx = (0 until bytes.size - 1).firstOrNull { idx ->
                bytes[idx] == 0x49 && bytes[idx + 1] == 0x02
            }
            val startIdx = if (mode09Idx != null) {
                // Skip 49 02 <frame/message index>
                (mode09Idx + 3).coerceAtMost(bytes.size)
            } else {
                0
            }
            for (i in startIdx until bytes.size) {
                val b = bytes[i]
                if (b in 0x30..0x39 || b in 0x41..0x5A) {
                    val ch = b.toChar().uppercaseChar()
                    if (ch != 'I' && ch != 'O' && ch != 'Q') {
                        payloadBytes.add(b)
                    }
                }
            }
        }

        if (payloadBytes.size < 17) return null
        val ascii = buildString(payloadBytes.size) {
            payloadBytes.forEach { append(it.toChar().uppercaseChar()) }
        }
        return vinRegex.find(ascii)?.value
    }
}
