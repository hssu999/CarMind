package com.hussain.carmind.domain.trip

import java.util.Locale
import kotlin.math.roundToInt

data class DrivingScores(
    val safeScore: Int,
    val ecoScore: Int
)

data class DrivingAdviceItem(
    val titleArabic: String,
    val descriptionArabic: String,
    val isPositive: Boolean
)

/**
 * Pure driving style scorer (Safe 0–100 & Eco 0–100) and personalized Arabic tips generator.
 */
object DrivingScoreCalculator {

    fun computeTripScores(
        durationSeconds: Int,
        idleSeconds: Int,
        distanceKm: Float,
        harshAccelCount: Int,
        harshBrakeCount: Int,
        overspeedCount: Int,
        overspeedSeconds: Int,
        highRpmSeconds: Int,
        maxSpeedKmh: Int,
        overspeedThresholdKmh: Int
    ): DrivingScores {
        val normDist = distanceKm.coerceAtLeast(1.0f)
        val safeDur = durationSeconds.coerceAtLeast(1)

        // Safe driving score (0-100)
        val harshBrakePenalty = (harshBrakeCount * 6.5f) / normDist.coerceAtMost(25f) * 3.5f +
            (harshBrakeCount * 3.0f).coerceAtMost(35f)
        val harshAccelSafePenalty = (harshAccelCount * 2.2f).coerceAtMost(22f)
        val overspeedRatio = (overspeedSeconds.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val overspeedPenalty = (overspeedRatio * 40f) + (overspeedCount * 2.5f).coerceAtMost(18f)
        val extremeSpeedPenalty = if (maxSpeedKmh > overspeedThresholdKmh + 25) 10f else 0f

        val safeScore = (100f - harshBrakePenalty - harshAccelSafePenalty - overspeedPenalty - extremeSpeedPenalty)
            .roundToInt()
            .coerceIn(15, 100)

        // Eco driving score (0-100)
        val idleRatio = (idleSeconds.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val excessIdlePenalty = ((idleRatio - 0.14f).coerceAtLeast(0f) * 65f).coerceAtMost(36f)
        val highRpmRatio = (highRpmSeconds.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val highRpmPenalty = (highRpmRatio * 55f).coerceAtMost(28f)
        val accelEcoPenalty = (harshAccelCount * 4.0f).coerceAtMost(28f)
        val brakeEcoPenalty = (harshBrakeCount * 2.5f).coerceAtMost(16f)
        val cruiseOverspeedPenalty = (overspeedRatio * 20f).coerceAtMost(16f)

        val ecoScore = (100f - excessIdlePenalty - highRpmPenalty - accelEcoPenalty - brakeEcoPenalty - cruiseOverspeedPenalty)
            .roundToInt()
            .coerceIn(15, 100)

        return DrivingScores(safeScore = safeScore, ecoScore = ecoScore)
    }

    fun generateAdvice(
        trips: List<TripRecord>,
        overspeedThresholdKmh: Int
    ): List<DrivingAdviceItem> {
        if (trips.isEmpty()) {
            return listOf(
                DrivingAdviceItem(
                    titleArabic = "ابدأ أول رحلة لتحليل أسلوبك",
                    descriptionArabic = "سيحلل التطبيق التسارع والفرملة والخمول فور تسجيل أول رحلة أو توليد الرحلات التجريبية.",
                    isPositive = true
                )
            )
        }

        val totalDuration = trips.sumOf { it.durationSeconds }.coerceAtLeast(1)
        val totalIdle = trips.sumOf { it.idleSeconds }
        val totalIdleFuel = trips.sumOf { it.idleFuelLiters.toDouble() }.toFloat()
        val totalIdleCost = if (trips.sumOf { it.totalFuelLiters.toDouble() } > 0.0) {
            val avgPrice = trips.sumOf { it.fuelCostSar.toDouble() } /
                trips.sumOf { it.totalFuelLiters.toDouble() }.coerceAtLeast(0.01)
            (totalIdleFuel * avgPrice).toFloat()
        } else 0f

        val totalHarshAccel = trips.sumOf { it.harshAccelCount }
        val totalHarshBrake = trips.sumOf { it.harshBrakeCount }
        val totalOverspeedSec = trips.sumOf { it.overspeedSeconds }
        val totalHighRpmSec = trips.sumOf { it.highRpmSeconds }
        val avgSafe = trips.map { it.safeScore }.average().roundToInt()
        val avgEco = trips.map { it.ecoScore }.average().roundToInt()
        val idlePercent = ((totalIdle.toFloat() / totalDuration.toFloat()) * 100f).roundToInt()

        val advice = ArrayList<DrivingAdviceItem>(5)

        if (idlePercent >= 25) {
            val fuelStr = String.format(Locale.US, "%.1f", totalIdleFuel)
            val costStr = String.format(Locale.US, "%.1f", totalIdleCost)
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "تقليل وقت الخمول والوقوف ($idlePercent%)",
                    descriptionArabic = "استهلك الوقوف والمحرك يعمل $fuelStr لتر بنزين ($costStr ر.س). إطفاء المحرك في الانتظار الطويل يرفع التوفير فوراً.",
                    isPositive = false
                )
            )
        }

        if (totalHarshBrake >= trips.size * 2) {
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "تخفيف الفرملة المفاجئة ($totalHarshBrake مرة)",
                    descriptionArabic = "ترك مسافة أمان أطول وتخفيف الدعسة مبكراً قبل الإشارات يطيل عمر الفرامل ويقلل استهلاك البنزين.",
                    isPositive = false
                )
            )
        }

        if (totalHarshAccel >= trips.size * 2) {
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "التسارع المتدرج والهادئ ($totalHarshAccel مرة)",
                    descriptionArabic = "الدعس المفاجئ يزيد ضخ الوقود بشكل حاد. التسارع السلس يوفر حتى 15% من الاستهلاك داخل المدينة.",
                    isPositive = false
                )
            )
        }

        if (totalOverspeedSec >= 60) {
            val mins = (totalOverspeedSec / 60).coerceAtLeast(1)
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "الالتزام بسرعة اقتصادية (أقل من $overspeedThresholdKmh كم/س)",
                    descriptionArabic = "تجاوزت حد السرعة لمدة $mins دقيقة إجمالاً. مقاومة الهواء تتضاعف فوق 110 كم/س وترفع الصرفية.",
                    isPositive = false
                )
            )
        }

        if (totalHighRpmSec >= 45) {
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "تجنب بقاء المحرك على RPM عالٍ",
                    descriptionArabic = "تم قضاء ${(totalHighRpmSec / 60).coerceAtLeast(1)} دقيقة على دورات مرتفعة (فوق 4500 RPM)، حافظ على دورات هادئة لراحة المحرك.",
                    isPositive = false
                )
            )
        }

        if (advice.isEmpty() || (avgSafe >= 85 && avgEco >= 85)) {
            advice.add(
                DrivingAdviceItem(
                    titleArabic = "قيادة متزنة وآمنة واقتصادية",
                    descriptionArabic = "تقييمك العام (أمان $avgSafe/100 • توفير $avgEco/100) ممتاز؛ استمر في سلاسة التسارع والفرملة المبكرة.",
                    isPositive = true
                )
            )
        }

        return advice
    }
}
