package com.hussain.carmind.ui.common

import androidx.core.text.BidiFormatter
import java.util.Locale

/**
 * Bidirectional (BiDi) formatting and LTR-isolation helpers for Arabic-First RTL automotive UI.
 * Prevents sign reversal on negative trims (e.g. `-3.5%`), MAC addresses, OBD PIDs, and units.
 */
object CarBidi {
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    private val rtlBidiFormatter: BidiFormatter by lazy {
        BidiFormatter.getInstance(true)
    }

    /**
     * Wraps an arbitrary technical token (MAC address, PID, version, API key hint, unit)
     * in Unicode LTR isolates so RTL reordering never flips colons, slashes, or signs.
     */
    fun isolateLtr(value: String): String =
        if (value.isEmpty()) value else "$LRI$value$PDI"

    /**
     * Formats an Arabic sentence containing LTR tokens safely using Android [BidiFormatter].
     */
    fun wrapTechnicalLtr(value: String): String =
        if (value.isEmpty()) value else rtlBidiFormatter.unicodeWrap(value, androidx.core.text.TextDirectionHeuristicsCompat.LTR)

    fun formatInt(value: Int): String =
        isolateLtr(String.format(Locale.US, "%d", value))

    fun formatDecimal(value: Float, decimals: Int = 1): String {
        val pattern = "%.${decimals}f"
        return isolateLtr(String.format(Locale.US, pattern, value))
    }

    fun formatSignedDecimal(value: Float, decimals: Int = 1, suffix: String = ""): String {
        val sign = when {
            value > 0.04f -> "+"
            value < -0.04f -> "-"
            else -> ""
        }
        val absValue = kotlin.math.abs(value)
        val formatted = String.format(Locale.US, "%s%.${decimals}f%s", sign, absValue, suffix)
        return isolateLtr(formatted)
    }

    fun formatValueWithUnit(value: String, unit: String): String =
        isolateLtr("$value $unit")

    private val technicalTokenRegex = Regex(
        """(?<![\u2066\dA-Za-z])[+-]?\d+(?:\.\d+)?(?:\s*[–\-/]\s*[+-]?\d+(?:\.\d+)?)?\s*(?:°[CF]|km/h|km/L|L/100km|L/h|g/s|kPa|RPM|mV|V\b|%|A/F|AFR)(?![\u2069])"""
    )

    /**
     * Wraps temperature readings/ranges (e.g. `89–91°C`, `-40°C`), signed fuel trims (`-3.5%`),
     * voltages, and technical unit tokens inside Arabic prose with LTR isolates (`\u2066...\u2069`)
     * so RTL BiDi reordering never reverses signs, ranges, or `°C`.
     */
    fun isolateTechnicalTokensInArabicText(text: String): String {
        if (text.isEmpty()) return text
        return technicalTokenRegex.replace(text) { match ->
            isolateLtr(match.value)
        }
    }
}
