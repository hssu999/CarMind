package com.hussain.carmind.domain.dashboard

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Single graduation tick mark along a gauge dial, arc, linear bar, vertical pill, or chart axis.
 */
data class ScaleTick(
    val value: Float,
    val fraction: Float,
    val label: String
)

/**
 * Computed clean scale graduation for a `[minValue, maxValue]` gauge range.
 */
data class ScaleLayout(
    val stepUsed: Float,
    val majorTicks: List<ScaleTick>,
    val minorFractions: List<Float>
)

/**
 * Pure Kotlin scale graduation and formatting engine shared across all gauge visualizers
 * (Classic Dial, Graduated Bar, Bold Ring, Wide Semi-Arc, Vertical Pill, Live Sparkline).
 *
 * Guarantees clean step-aligned intervals without awkward auto-divisions (such as 44, 88, 132)
 * and avoids abbreviated `k` suffixes unless explicitly enabled by the user.
 */
object GaugeScaleCalculator {

    private const val EPS = 1e-4f
    private const val MAX_MAJOR_TICKS = 36

    fun computeScale(
        minValue: Float,
        maxValue: Float,
        manualStep: Float? = null,
        defaultStep: Float? = null,
        decimalPlaces: Int = 0,
        useKAbbreviation: Boolean = false,
        minorSubdivisionsPerStep: Int = 2,
        useX1000Scale: Boolean = false
    ): ScaleLayout {
        val safeMin = if (minValue.isFinite()) minValue else 0f
        val rawMax = if (maxValue.isFinite()) maxValue else safeMin + 100f
        val safeMax = if (rawMax > safeMin + EPS) rawMax else safeMin + 1f
        val range = safeMax - safeMin

        val rawStep = resolveEffectiveStep(
            range = range,
            manualStep = manualStep,
            defaultStep = defaultStep
        )
        // Guard against tiny user steps creating hundreds of Canvas draw calls on huge ranges
        var effectiveStep = rawStep
        while (range / effectiveStep > MAX_MAJOR_TICKS.toFloat()) {
            effectiveStep *= 2f
        }

        val majorValues = buildMajorValues(
            minValue = safeMin,
            maxValue = safeMax,
            step = effectiveStep
        )

        val majorTicks = majorValues.map { v ->
            val cleanVal = if (abs(v) < effectiveStep * EPS) 0f else v
            val frac = ((cleanVal - safeMin) / range).coerceIn(0f, 1f)
            ScaleTick(
                value = cleanVal,
                fraction = frac,
                label = formatScaleLabel(
                    value = cleanVal,
                    step = effectiveStep,
                    range = range,
                    decimalPlaces = decimalPlaces,
                    useKAbbreviation = useKAbbreviation,
                    useX1000Scale = useX1000Scale
                )
            )
        }

        val subDivs = minorSubdivisionsPerStep.coerceIn(1, 5)
        val minorFractions = buildMinorFractions(
            minValue = safeMin,
            maxValue = safeMax,
            range = range,
            step = effectiveStep,
            majorValues = majorValues,
            subDivisions = subDivs
        )

        return ScaleLayout(
            stepUsed = effectiveStep,
            majorTicks = majorTicks,
            minorFractions = minorFractions
        )
    }

    fun formatScaleLabel(
        value: Float,
        step: Float,
        range: Float,
        decimalPlaces: Int,
        useKAbbreviation: Boolean,
        useX1000Scale: Boolean = false
    ): String {
        if (!value.isFinite()) return "0"
        val clean = if (abs(value) < 1e-5f) 0f else value

        if (useX1000Scale) {
            val scaled = clean / 1000f
            return if (abs(scaled - scaled.roundToInt()) < 0.04f) {
                scaled.roundToInt().toString()
            } else {
                String.format(Locale.US, "%.1f", scaled)
                    .trimEnd('0')
                    .trimEnd('.')
            }
        }

        if (useKAbbreviation && (abs(clean) >= 1000f || range >= 3000f)) {
            val k = clean / 1000f
            return if (abs(k - k.roundToInt()) < 0.04f) {
                val whole = k.roundToInt()
                if (whole == 0) "0" else "${whole}k"
            } else {
                String.format(Locale.US, "%.1fk", k)
            }
        }

        val roundedInt = clean.roundToInt()
        if (abs(clean - roundedInt.toFloat()) < 0.005f) {
            return roundedInt.toString()
        }

        val neededDecimals = when {
            step > 0f && abs(step - step.roundToInt()) > 0.005f -> {
                val dec = if (abs((step * 10f) - (step * 10f).roundToInt()) < 0.02f) 1 else 2
                maxOf(dec, decimalPlaces.coerceIn(0, 2))
            }
            else -> decimalPlaces.coerceIn(1, 2)
        }
        return String.format(Locale.US, "%.${neededDecimals}f", clean)
            .trimEnd('0')
            .trimEnd('.')
    }

    /**
     * Suggests clean manual scale step presets suitable for `[minValue, maxValue]` in the editor UI.
     */
    fun suggestedSteps(minValue: Float, maxValue: Float, defaultStep: Float? = null): List<Float> {
        val range = abs(maxValue - minValue).coerceAtLeast(1f)
        val candidates = linkedSetOf<Float>()
        defaultStep?.takeIf { it.isFinite() && it > 0f && (range / it) in 2f..24f }?.let {
            candidates.add(it)
        }
        val baseAuto = chooseNiceStep(range)
        candidates.add(baseAuto)
        listOf(0.5f, 1f, 2f, 2.5f).forEach { factor ->
            val v = normalizeStepCandidate(baseAuto * factor)
            if (v > 0f && (range / v) in 2f..22f) {
                candidates.add(v)
            }
        }
        listOf(1f, 2f, 5f, 10f, 20f, 25f, 50f, 100f, 250f, 500f, 1000f, 2000f).forEach { fixed ->
            if ((range / fixed) in 2.2f..12f) {
                candidates.add(fixed)
            }
        }
        return candidates.sorted().take(6)
    }

    private fun resolveEffectiveStep(
        range: Float,
        manualStep: Float?,
        defaultStep: Float?
    ): Float {
        if (manualStep != null && manualStep.isFinite() && manualStep > 0.0001f) {
            return manualStep
        }
        if (defaultStep != null && defaultStep.isFinite() && defaultStep > 0.0001f) {
            val count = range / defaultStep
            if (count in 2f..15f) {
                return defaultStep
            }
        }
        return chooseNiceStep(range)
    }

    /**
     * Chooses a human-friendly graduation step (1, 2, 2.5, 5 * 10^n) avoiding odd divisions.
     * Prefers clean exact divisors within 4..11 intervals so ranges like 0..220 resolve to 20
     * instead of awkward fractions like 44.
     */
    fun chooseNiceStep(range: Float): Float {
        val safeRange = range.coerceAtLeast(0.01f)
        val rawIdeal = safeRange / 5f
        val exp = floor(log10(rawIdeal.toDouble())).toInt()
        val bases = doubleArrayOf(1.0, 2.0, 2.5, 5.0, 10.0)

        val candidates = ArrayList<Float>(10)
        for (e in (exp - 1)..(exp + 1)) {
            val pow10 = 10.0.pow(e.toDouble())
            for (b in bases) {
                val step = (b * pow10).toFloat()
                if (step > 0f) {
                    val count = safeRange / step
                    if (count in 3.0f..12.0f) {
                        candidates.add(step)
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return (10.0.pow(exp.toDouble())).toFloat().coerceAtLeast(0.1f)
        }

        // First look for an exact clean divisor of the range in 4..11 intervals (e.g. 220 / 20 = 11)
        val exactDivisors = candidates.filter { step ->
            val ratio = safeRange / step
            ratio in 4f..11.05f && abs(ratio - ratio.roundToInt()) < 0.015f
        }
        if (exactDivisors.isNotEmpty()) {
            return exactDivisors.minBy { abs((safeRange / it) - 6f) }
        }

        // Otherwise pick the candidate closest to ~5.5 intervals
        return candidates.minBy { abs((safeRange / it) - 5.5f) }
    }

    private fun buildMajorValues(
        minValue: Float,
        maxValue: Float,
        step: Float
    ): List<Float> {
        val result = ArrayList<Float>(16)
        val isSignedSpan = minValue < -EPS && maxValue > EPS
        if (isSignedSpan) {
            // Anchor major ticks at exact multiples of step around 0 (e.g. -20, -10, 0, 10, 20)
            val startIdx = ceil((minValue - EPS) / step.toDouble()).toInt()
            val endIdx = floor((maxValue + EPS) / step.toDouble()).toInt()
            for (k in startIdx..endIdx) {
                val v = k * step
                if (v >= minValue - EPS * step && v <= maxValue + EPS * step) {
                    result.add(v.coerceIn(minValue, maxValue))
                }
            }
        } else {
            var k = 0
            while (k <= MAX_MAJOR_TICKS) {
                val v = minValue + k * step
                if (v > maxValue + step * 0.01f) break
                result.add(v.coerceAtMost(maxValue))
                k++
            }
        }

        if (result.isEmpty()) {
            result.add(minValue)
            result.add(maxValue)
        }
        return result
    }

    private fun buildMinorFractions(
        minValue: Float,
        maxValue: Float,
        range: Float,
        step: Float,
        majorValues: List<Float>,
        subDivisions: Int
    ): List<Float> {
        if (subDivisions <= 1) return emptyList()
        val minorStep = step / subDivisions.toFloat()
        if (minorStep <= EPS) return emptyList()
        val out = ArrayList<Float>(majorValues.size * subDivisions)
        val firstMajor = majorValues.firstOrNull() ?: minValue

        val startK = floor((minValue - firstMajor) / minorStep.toDouble()).toInt() - 1
        val endK = ceil((maxValue - firstMajor) / minorStep.toDouble()).toInt() + 1
        for (k in startK..endK) {
            val v = firstMajor + k * minorStep
            if (v < minValue - EPS || v > maxValue + EPS) continue
            val nearMajor = majorValues.any { abs(it - v) < minorStep * 0.25f }
            if (!nearMajor) {
                out.add(((v - minValue) / range).coerceIn(0f, 1f))
            }
        }
        return out
    }

    private fun normalizeStepCandidate(v: Float): Float {
        if (v >= 10f) return v.roundToInt().toFloat()
        if (v >= 1f) return (v * 2f).roundToInt() / 2f
        return (v * 10f).roundToInt() / 10f
    }
}
