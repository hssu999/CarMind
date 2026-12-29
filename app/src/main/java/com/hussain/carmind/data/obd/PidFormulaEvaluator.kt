package com.hussain.carmind.data.obd

import java.util.Locale
import kotlin.math.abs

/**
 * Zero-dependency recursive-descent mathematical evaluator for OBD Custom PID formulas.
 * Supports variables `A`, `B`, `C`, `D` (byte positions 0..3), parentheses `()`,
 * binary `+`, `-`, `*`, `/`, and unary `+`, `-`.
 */
object PidFormulaEvaluator {

    const val MAX_FORMULA_LENGTH = 256
    const val MAX_RECURSION_DEPTH = 24
    private val ALLOWED_FORMULA_CHARS = Regex("^[0-9A-Ha-h.+\\-*/()\\s]+$")

    /**
     * Validates a formula string and returns an Arabic error description if invalid, or null if valid.
     */
    fun validate(formula: String): String? {
        val clean = formula.trim()
        if (clean.isBlank()) return "يرجى كتابة معادلة صالحة (مثل A-40 أو ((A*256)+B)/16)"
        if (clean.length > MAX_FORMULA_LENGTH) {
            return "المعادلة طويلة جداً (الحد الأقصى $MAX_FORMULA_LENGTH حرفاً)."
        }
        if (!ALLOWED_FORMULA_CHARS.matches(clean)) {
            return "تحتوي المعادلة على رموز غير مسموحة (المسموح A–H والأرقام و + - * / والأقواس)."
        }
        return try {
            val result = Parser(clean, listOf(10, 20, 30, 40)).parseExpression()
            if (result.isNaN() || result.isInfinite()) {
                null
            } else null
        } catch (e: IllegalArgumentException) {
            e.message ?: "صيغة المعادلة غير صحيحة"
        }
    }

    /**
     * Evaluates [formula] using extracted OBD response bytes [A, B, C, D...].
     * Returns null when parsing fails, safety limits are exceeded, or division/overflow yields non-finite values.
     */
    fun evaluate(formula: String, bytes: List<Int>): Float? {
        val clean = formula.trim()
        if (bytes.isEmpty() || clean.isBlank() || clean.length > MAX_FORMULA_LENGTH) return null
        if (!ALLOWED_FORMULA_CHARS.matches(clean)) return null
        return try {
            val value = Parser(clean, bytes).parseExpression()
            if (!value.isFinite()) return null
            value.toFloat().takeIf { it.isFinite() }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extracts payload bytes [A, B, C, D...] from an ELM327 response for a given OBD [commandHex].
     * Handles standard Mode 01 (`41 PID ...`), Mode 21 (`61 PID ...`), Mode 22 (`62 PID_HI PID_LO ...`),
     * ISO-TP multiline prefixes (`0:`, `1:`), optional 3-char CAN headers (`7E8`), and negative `7F` frames.
     */
    fun extractResponseBytes(commandHex: String, rawResponse: String): ByteExtractionResult {
        val cleaned = Elm327Protocol.cleanRawResponse(rawResponse)
        if (cleaned.isBlank() || Elm327Protocol.isErrorResponse(cleaned)) {
            return ByteExtractionResult(
                bytes = emptyList(),
                errorArabic = if (cleaned.contains("NO DATA", ignoreCase = true)) {
                    "لا توجد استجابة من الكمبيوتر لهذا الأمر (NO DATA)"
                } else {
                    "تعذّرت قراءة الرد: $cleaned"
                }
            )
        }

        val normCmd = commandHex.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
        val cmdBytes = normCmd.chunked(2).mapNotNull { it.toIntOrNull(16) }
        if (cmdBytes.isEmpty()) {
            return ByteExtractionResult(emptyList(), "صيغة الكود السداسي غير صالحة")
        }

        val allTokens = mutableListOf<Int>()
        cleaned.lines().forEach { line ->
            var trimmed = line.trim().uppercase()
            if (trimmed.isEmpty()) return@forEach
            // Strip ISO-TP frame index prefix like "0:" or "1:"
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx in 1..2 && trimmed.substring(0, colonIdx).all { it.isDigit() || it in 'A'..'F' }) {
                trimmed = trimmed.substring(colonIdx + 1).trim()
            }
            val spaceParts = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (spaceParts.size > 1) {
                // Optional 3-nibble CAN header at start when headers are on (e.g. 7E8 ...)
                val startIdx = if (spaceParts[0].length == 3 && spaceParts[0].all { it in '0'..'9' || it in 'A'..'F' }) 1 else 0
                for (i in startIdx until spaceParts.size) {
                    val tok = spaceParts[i]
                    if (tok.length == 2) {
                        tok.toIntOrNull(16)?.let { allTokens.add(it) }
                    } else if (tok.length > 2 && tok.length % 2 == 0) {
                        tok.chunked(2).mapNotNull { it.toIntOrNull(16) }.forEach { allTokens.add(it) }
                    }
                }
            } else if (spaceParts.size == 1) {
                val compact = spaceParts[0]
                // Handle compact line possibly prefixed by 3-char CAN ID + 2n hex bytes -> odd length >= 5
                val hexBody = if (compact.length >= 5 && compact.length % 2 == 1) {
                    compact.substring(3)
                } else compact
                hexBody.chunked(2).forEach { chunk ->
                    if (chunk.length == 2) chunk.toIntOrNull(16)?.let { allTokens.add(it) }
                }
            }
        }

        if (allTokens.isEmpty()) {
            return ByteExtractionResult(emptyList(), "لم يتم العثور على بايتات سداسية صالحة في الرد")
        }

        // Check negative response: 7F <requestedService> <NRC>
        for (i in 0..allTokens.size - 3) {
            if (allTokens[i] == 0x7F && allTokens[i + 1] == cmdBytes[0]) {
                val nrc = allTokens[i + 2].toString(16).uppercase().padStart(2, '0')
                return ByteExtractionResult(
                    bytes = emptyList(),
                    errorArabic = "رفض كمبيوتر السيارة الطلب (كود 7F ${cmdBytes[0].toString(16).uppercase()} $nrc — غير مدعوم أو يتطلب هيدر آخر)"
                )
            }
        }

        val expectedSid = (cmdBytes[0] + 0x40) and 0xFF
        val expectedHeader = listOf(expectedSid) + cmdBytes.drop(1)
        val matchIdx = findSublistIndex(allTokens, expectedHeader)
        if (matchIdx >= 0) {
            val dataBytes = allTokens.drop(matchIdx + expectedHeader.size)
            if (dataBytes.isEmpty()) {
                return ByteExtractionResult(emptyList(), "رد فارغ بدون بايتات بيانات")
            }
            return ByteExtractionResult(bytes = dataBytes, errorArabic = null)
        }

        // Fallback if ATS0 response omitted echo header or ISO-TP length byte precedes 62/41
        return ByteExtractionResult(
            bytes = emptyList(),
            errorArabic = "الرد لا يطابق ترويسة الاستجابة المتوقعة (${expectedHeader.joinToString(" ") { String.format(Locale.US, "%02X", it) }})"
        )
    }

    private fun findSublistIndex(haystack: List<Int>, needle: List<Int>): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        for (i in 0..(haystack.size - needle.size)) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
        }
        return -1
    }

    data class ByteExtractionResult(
        val bytes: List<Int>,
        val errorArabic: String?
    )

    private class Parser(
        private val input: String,
        private val bytes: List<Int>
    ) {
        private var pos = 0
        private var depth = 0

        private fun enterDepth() {
            depth++
            if (depth > MAX_RECURSION_DEPTH) {
                throw IllegalArgumentException("تجاوزت المعادلة عمق التداخل المسموح ($MAX_RECURSION_DEPTH).")
            }
        }

        private fun exitDepth() {
            depth--
        }

        fun parseExpression(): Double {
            val result = parseAddSub()
            skipWhitespace()
            if (pos < input.length) {
                throw IllegalArgumentException("رمز غير متوقع في المعادلة: '${input[pos]}'")
            }
            return result
        }

        private fun parseAddSub(): Double {
            var value = parseMulDiv()
            while (true) {
                skipWhitespace()
                value = when {
                    match('+') -> value + parseMulDiv()
                    match('-') -> value - parseMulDiv()
                    else -> return value
                }
            }
        }

        private fun parseMulDiv(): Double {
            var value = parseUnary()
            while (true) {
                skipWhitespace()
                value = when {
                    match('*') -> value * parseUnary()
                    match('/') -> {
                        val divisor = parseUnary()
                        if (abs(divisor) < 1e-12) Double.NaN else value / divisor
                    }
                    else -> return value
                }
            }
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            return when {
                match('+') -> {
                    enterDepth()
                    try { parseUnary() } finally { exitDepth() }
                }
                match('-') -> {
                    enterDepth()
                    try { -parseUnary() } finally { exitDepth() }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (match('(')) {
                enterDepth()
                val inner = try {
                    parseAddSub()
                } finally {
                    exitDepth()
                }
                skipWhitespace()
                if (!match(')')) {
                    throw IllegalArgumentException("قوس إغلاق ')' مفقود في المعادلة")
                }
                return inner
            }
            if (pos >= input.length) {
                throw IllegalArgumentException("نهاية غير مكتملة في المعادلة")
            }

            val ch = input[pos]
            // Variable A..H (standard A, B, C, D and extended bytes if needed)
            if (ch.isLetter()) {
                val start = pos
                while (pos < input.length && input[pos].isLetterOrDigit()) pos++
                val token = input.substring(start, pos).uppercase(Locale.US)
                if (token.length == 1 && token[0] in 'A'..'H') {
                    val idx = token[0] - 'A'
                    return bytes.getOrElse(idx) { 0 }.toDouble()
                }
                throw IllegalArgumentException("متغير غير معروف '$token' (المسموح A, B, C, D)")
            }

            // Number literal
            if (ch.isDigit() || ch == '.') {
                val start = pos
                var dotSeen = false
                while (pos < input.length && (input[pos].isDigit() || (!dotSeen && input[pos] == '.'))) {
                    if (input[pos] == '.') dotSeen = true
                    pos++
                }
                return input.substring(start, pos).toDoubleOrNull()
                    ?: throw IllegalArgumentException("رقم غير صالح في المعادلة")
            }

            throw IllegalArgumentException("رمز غير مفهوم في المعادلة: '$ch'")
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun match(expected: Char): Boolean {
            skipWhitespace()
            if (pos < input.length && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }
    }
}
