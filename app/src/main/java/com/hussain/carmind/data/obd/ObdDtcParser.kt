package com.hussain.carmind.data.obd

import com.hussain.carmind.domain.obd.DtcDictionary
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.obd.DtcStatus

/**
 * Pure Kotlin parser for OBD-II Diagnostic Trouble Codes (Modes 03, 07, 0A), Mode 04 clear
 * acknowledgements, and Mode 02 Freeze Frame snapshots.
 *
 * Handles:
 * - ISO 15765-4 CAN single-frame responses with DTC count byte (`43 02 01 71 03 00`)
 * - ISO 15765-4 CAN multi-frame ISO-TP responses (`00A\n0:430401710300\n1:042001330000`)
 * - Legacy non-CAN (ISO 9141-2, KWP2000, J1850) 3-DTC-per-frame format (`43 01 71 03 00 00 00`)
 * - Multi-ECU responses on separate lines
 * - Mode 02 responses both with (`42 0C 00 1A F8`) and without (`42 0C 1A F8`) frame index byte
 */
object ObdDtcParser {

    private const val MODE_02_RESPONSE = 0x42
    private const val MODE_03_RESPONSE = 0x43
    private const val MODE_04_RESPONSE = 0x44
    private const val MODE_07_RESPONSE = 0x47
    private const val MODE_0A_RESPONSE = 0x4A

    private val nonHexRegex = Regex("""[^0-9A-Fa-f]""")
    private val isoTpFrameLineRegex = Regex("""^([0-9A-Fa-f]{1,2}):(.*)$""")
    private val isoTpLengthHeaderRegex = Regex("""^[0-9A-Fa-f]{3}$""")
    private val negativeResponseRegex = Regex("""7F\s*0[2347A]\s*[0-9A-Fa-f]{2}""", RegexOption.IGNORE_CASE)

    /**
     * Parses raw Mode 03, 07, or 0A ELM327 response into distinct [DtcRecord]s enriched with
     * [DtcDictionary] descriptions and SAE decoding.
     */
    fun parseDtcResponse(
        rawResponse: String,
        status: DtcStatus,
        isCanProtocol: Boolean = true
    ): List<DtcRecord> {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (cleaned.isBlank() || Elm327Protocol.isErrorResponse(cleaned)) {
            return emptyList()
        }
        val compactUpper = cleaned.replace(" ", "").uppercase()
        if (negativeResponseRegex.containsMatchIn(cleaned) || compactUpper.startsWith("7F")) {
            return emptyList()
        }

        val expectedServiceByte = when (status) {
            DtcStatus.CONFIRMED -> MODE_03_RESPONSE
            DtcStatus.PENDING -> MODE_07_RESPONSE
            DtcStatus.PERMANENT -> MODE_0A_RESPONSE
        }

        val ecuBlocks = extractReassembledHexBlocks(cleaned)
        val codes = LinkedHashSet<String>()

        for (blockHex in ecuBlocks) {
            val bytes = parseHexBytes(blockHex) ?: continue
            val headerIdx = bytes.indexOf(expectedServiceByte)
            if (headerIdx < 0) continue

            val payload = bytes.drop(headerIdx + 1)
            if (payload.isEmpty()) continue

            // CAN protocol responses include a 1-byte DTC count immediately after 43/47/4A.
            // Odd payload length after 43/47/4A is also unambiguously CAN (1 + 2*N bytes).
            val useCanCountFormat = isCanProtocol || (payload.size % 2 == 1)

            if (useCanCountFormat) {
                val reportedCount = payload[0]
                if (reportedCount == 0) continue
                val dtcBytes = payload.drop(1)
                val maxPairs = minOf(reportedCount, dtcBytes.size / 2)
                for (i in 0 until maxPairs) {
                    val hi = dtcBytes[i * 2]
                    val lo = dtcBytes[i * 2 + 1]
                    decodeDtcPair(hi, lo)?.let(codes::add)
                }
            } else {
                val pairs = payload.size / 2
                for (i in 0 until pairs) {
                    val hi = payload[i * 2]
                    val lo = payload[i * 2 + 1]
                    decodeDtcPair(hi, lo)?.let(codes::add)
                }
            }
        }

        return codes.map { code ->
            DtcRecord(
                code = code,
                status = status,
                info = DtcDictionary.lookup(code)
            )
        }
    }

    /**
     * Checks if a Mode 04 clear command response indicates success (`44` or `OK`).
     */
    fun isClearDtcSuccess(rawResponse: String): Boolean {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (cleaned.isBlank() || Elm327Protocol.isErrorResponse(cleaned)) return false
        val upperHex = cleaned.replace(nonHexRegex, "").uppercase()
        if (upperHex.startsWith("44") || upperHex.contains("44")) {
            val bytes = parseHexBytes(upperHex)
            if (bytes != null && bytes.contains(MODE_04_RESPONSE)) return true
        }
        return cleaned.uppercase().contains("OK")
    }

    /**
     * Decodes a 2-byte SAE J2012 DTC pair into standard 5-char code (e.g. `01 71` -> `P0171`).
     * Returns null for `00 00` empty/padding slots.
     */
    fun decodeDtcPair(highByte: Int, lowByte: Int): String? {
        if (highByte == 0 && lowByte == 0) return null
        val prefix = when ((highByte ushr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            3 -> 'U'
            else -> 'P'
        }
        val secondDigit = (highByte ushr 4) and 0x03
        val thirdHex = highByte and 0x0F
        val fourthHex = (lowByte ushr 4) and 0x0F
        val fifthHex = lowByte and 0x0F
        return buildString(5) {
            append(prefix)
            append(secondDigit)
            append(Integer.toHexString(thirdHex).uppercase())
            append(Integer.toHexString(fourthHex).uppercase())
            append(Integer.toHexString(fifthHex).uppercase())
        }
    }

    /**
     * Encodes a 5-char DTC string (e.g. `P0171`) into 4 uppercase hex characters (`0171`).
     */
    fun encodeDtcToHex(code: String): String? {
        val clean = code.trim().uppercase()
        if (clean.length != 5) return null
        val prefixBits = when (clean[0]) {
            'P' -> 0
            'C' -> 1
            'B' -> 2
            'U' -> 3
            else -> return null
        }
        val secondDigit = clean[1].digitToIntOrNull()?.takeIf { it in 0..3 } ?: return null
        val thirdHex = clean[2].digitToIntOrNull(16) ?: return null
        val byte1 = (prefixBits shl 6) or (secondDigit shl 4) or thirdHex
        val byte2 = clean.substring(3, 5).toIntOrNull(16) ?: return null
        return String.format("%02X%02X", byte1, byte2)
    }

    // =========================================================================
    // Mode 02 Freeze Frame Parsers
    // =========================================================================

    fun parseFreezeFrameDtc(rawResponse: String): String? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x02, minDataBytes = 2)
            ?: return null
        return decodeDtcPair(bytes[0], bytes[1])
    }

    fun parseFreezeEngineLoad(rawResponse: String): Float? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x04, minDataBytes = 1)
            ?: return null
        return FuelEconomyCalculator.roundToSingleDecimal((bytes[0] * 100f) / 255f)
    }

    fun parseFreezeCoolantTemp(rawResponse: String): Int? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x05, minDataBytes = 1)
            ?: return null
        return bytes[0] - 40
    }

    fun parseFreezeStft(rawResponse: String): Float? =
        parseFreezeFuelTrim(rawResponse, expectedPid = 0x06)

    fun parseFreezeLtft(rawResponse: String): Float? =
        parseFreezeFuelTrim(rawResponse, expectedPid = 0x07)

    fun parseFreezeRpm(rawResponse: String): Int? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x0C, minDataBytes = 2)
            ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 4
    }

    fun parseFreezeSpeed(rawResponse: String): Int? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x0D, minDataBytes = 1)
            ?: return null
        return bytes[0]
    }

    fun parseFreezeMaf(rawResponse: String): Float? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x10, minDataBytes = 2)
            ?: return null
        return FuelEconomyCalculator.roundToTwoDecimals(((bytes[0] * 256) + bytes[1]) / 100f)
    }

    fun parseFreezeThrottlePosition(rawResponse: String): Float? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = 0x11, minDataBytes = 1)
            ?: return null
        return FuelEconomyCalculator.roundToSingleDecimal((bytes[0] * 100f) / 255f)
    }

    private fun parseFreezeFuelTrim(rawResponse: String, expectedPid: Int): Float? {
        val bytes = extractMode02DataBytes(rawResponse, expectedPid = expectedPid, minDataBytes = 1)
            ?: return null
        return FuelEconomyCalculator.roundToSingleDecimal(((bytes[0] - 128) * 100f) / 128f)
    }

    /**
     * Extracts Mode 02 payload bytes after `42 <PID> [<Frame=00>]`.
     * Standard ISO 15031-5 returns `42 <PID> 00 <Data...>`, while some legacy adapters omit the
     * frame byte when queried without frame `00`.
     */
    internal fun extractMode02DataBytes(
        rawResponse: String,
        expectedPid: Int,
        minDataBytes: Int
    ): List<Int>? {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (cleaned.isBlank() || Elm327Protocol.isErrorResponse(cleaned)) return null
        if (negativeResponseRegex.containsMatchIn(cleaned)) return null

        val lines = cleaned.split('\n')
        for (line in lines) {
            val rawHex = line.replace(nonHexRegex, "")
            if (rawHex.length < 6 || rawHex.length % 2 != 0) continue
            val frameBytes = parseHexBytes(rawHex) ?: continue
            val headerIndex = findMode02HeaderIndex(frameBytes, expectedPid) ?: continue
            val afterPid = frameBytes.drop(headerIndex + 2)
            // If frame byte 0x00 is present and remaining bytes >= minDataBytes, strip frame byte.
            val dataBytes = if (afterPid.size >= minDataBytes + 1 && afterPid[0] == 0x00) {
                afterPid.drop(1)
            } else {
                afterPid
            }
            if (dataBytes.size >= minDataBytes) {
                return dataBytes
            }
        }
        return null
    }

    private fun findMode02HeaderIndex(bytes: List<Int>, expectedPid: Int): Int? {
        for (i in 0 until bytes.size - 1) {
            if (bytes[i] == MODE_02_RESPONSE && bytes[i + 1] == expectedPid) {
                return i
            }
        }
        return null
    }

    /**
     * Reassembles ISO-TP multi-line blocks (`00A\n0:43...\n1:...`) and preserves individual
     * single-line ECU responses as separate hex blocks.
     */
    private fun extractReassembledHexBlocks(cleaned: String): List<String> {
        val blocks = mutableListOf<String>()
        val currentIsoTp = StringBuilder()

        fun flushIsoTp() {
            if (currentIsoTp.isNotEmpty()) {
                blocks.add(currentIsoTp.toString())
                currentIsoTp.setLength(0)
            }
        }

        for (rawLine in cleaned.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val isoMatch = isoTpFrameLineRegex.matchEntire(line)
            if (isoMatch != null) {
                val frameNum = isoMatch.groupValues[1].toIntOrNull(16) ?: 0
                if (frameNum == 0) {
                    flushIsoTp()
                }
                currentIsoTp.append(isoMatch.groupValues[2].replace(nonHexRegex, ""))
                continue
            }

            val stripped = line.replace(nonHexRegex, "")
            // Skip 3-char ISO-TP total-byte-length headers such as "008" or "00E"
            if (isoTpLengthHeaderRegex.matches(line) || (stripped.length == 3 && currentIsoTp.isEmpty())) {
                flushIsoTp()
                continue
            }

            flushIsoTp()
            if (stripped.length >= 4) {
                blocks.add(stripped)
            }
        }
        flushIsoTp()
        return blocks
    }

    private fun parseHexBytes(hex: String): List<Int>? {
        if (hex.length < 2 || hex.length % 2 != 0) return null
        val result = ArrayList<Int>(hex.length / 2)
        for (i in hex.indices step 2) {
            val byteVal = hex.substring(i, i + 2).toIntOrNull(16) ?: return null
            result.add(byteVal)
        }
        return result
    }

    fun isCanProtocolDescription(protocolDescription: String): Boolean {
        if (protocolDescription.isBlank()) return true
        val upper = protocolDescription.uppercase()
        return upper.contains("CAN") ||
            upper.contains("15765") ||
            upper.contains("AUTO")
    }
}
