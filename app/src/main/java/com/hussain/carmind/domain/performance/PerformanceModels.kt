package com.hussain.carmind.domain.performance

/**
 * Supported Acceleration, Comprehensive 0–200 Table, Quarter-Mile, Braking, and Custom performance test modes.
 */
enum class PerformanceTestMode(
    val id: String,
    val titleArabic: String,
    val shortBadge: String,
    val startSpeedKmh: Int,
    val targetSpeedKmh: Int,
    val targetDistanceMeters: Float? = null,
    val isBraking: Boolean = false,
    val isCustom: Boolean = false,
    val isComprehensive: Boolean = false
) {
    COMPREHENSIVE_0_200(
        id = "comprehensive_0_200",
        titleArabic = "تسارع شامل (0 → 200)",
        shortBadge = "0–200",
        startSpeedKmh = 0,
        targetSpeedKmh = 200,
        targetDistanceMeters = 402f,
        isComprehensive = true
    ),
    ACCEL_0_60(
        id = "accel_0_60",
        titleArabic = "تسارع 0–60 كم/س",
        shortBadge = "0–60",
        startSpeedKmh = 0,
        targetSpeedKmh = 60
    ),
    ACCEL_0_100(
        id = "accel_0_100",
        titleArabic = "تسارع 0–100 كم/س",
        shortBadge = "0–100",
        startSpeedKmh = 0,
        targetSpeedKmh = 100
    ),
    ROLL_40_100(
        id = "roll_40_100",
        titleArabic = "مرونة 40–100 كم/س",
        shortBadge = "40–100",
        startSpeedKmh = 40,
        targetSpeedKmh = 100
    ),
    ROLL_80_120(
        id = "roll_80_120",
        titleArabic = "تجاوز 80–120 كم/س",
        shortBadge = "80–120",
        startSpeedKmh = 80,
        targetSpeedKmh = 120
    ),
    QUARTER_MILE(
        id = "quarter_mile",
        titleArabic = "الربع ميل (0–402m)",
        shortBadge = "402m",
        startSpeedKmh = 0,
        targetSpeedKmh = 0,
        targetDistanceMeters = 402f
    ),
    BRAKE_100_0(
        id = "brake_100_0",
        titleArabic = "اختبار كبح 100–0 كم/س",
        shortBadge = "100–0",
        startSpeedKmh = 100,
        targetSpeedKmh = 0,
        isBraking = true
    ),
    BRAKE_60_0(
        id = "brake_60_0",
        titleArabic = "اختبار كبح 60–0 كم/س",
        shortBadge = "60–0",
        startSpeedKmh = 60,
        targetSpeedKmh = 0,
        isBraking = true
    ),
    CUSTOM(
        id = "custom",
        titleArabic = "قياس مخصص",
        shortBadge = "مخصص",
        startSpeedKmh = 0,
        targetSpeedKmh = 100,
        isCustom = true
    )
}

/**
 * High-level 4-tab grouping for clean UI mode switching.
 */
enum class PerformanceModeTab(val titleArabic: String) {
    COMPREHENSIVE("تسارع شامل"),
    ROLLING("تسارع متدحرج"),
    BRAKING("الكبح"),
    CUSTOM("مخصص");

    companion object {
        fun fromMode(mode: PerformanceTestMode): PerformanceModeTab = when (mode) {
            PerformanceTestMode.COMPREHENSIVE_0_200,
            PerformanceTestMode.ACCEL_0_60,
            PerformanceTestMode.ACCEL_0_100,
            PerformanceTestMode.QUARTER_MILE -> COMPREHENSIVE
            PerformanceTestMode.ROLL_40_100,
            PerformanceTestMode.ROLL_80_120 -> ROLLING
            PerformanceTestMode.BRAKE_100_0,
            PerformanceTestMode.BRAKE_60_0 -> BRAKING
            PerformanceTestMode.CUSTOM -> CUSTOM
        }
    }
}

/**
 * Definition of one row/milestone in the Car Scanner-style Comprehensive Acceleration Table.
 */
data class ComprehensiveMilestoneDef(
    val splitKey: String,
    val labelArabic: String,
    val shortLabel: String,
    val targetSpeedKmh: Int = 0,
    val targetDistanceMeters: Float? = null
) {
    val isDistanceSplit: Boolean get() = targetDistanceMeters != null

    companion object {
        val ALL_MILESTONES: List<ComprehensiveMilestoneDef> = listOf(
            ComprehensiveMilestoneDef("0_20", "0–20 كم/س", "0–20", targetSpeedKmh = 20),
            ComprehensiveMilestoneDef("0_30", "0–30 كم/س", "0–30", targetSpeedKmh = 30),
            ComprehensiveMilestoneDef("0_40", "0–40 كم/س", "0–40", targetSpeedKmh = 40),
            ComprehensiveMilestoneDef("0_50", "0–50 كم/س", "0–50", targetSpeedKmh = 50),
            ComprehensiveMilestoneDef("0_60", "0–60 كم/س", "0–60", targetSpeedKmh = 60),
            ComprehensiveMilestoneDef("0_80", "0–80 كم/س", "0–80", targetSpeedKmh = 80),
            ComprehensiveMilestoneDef("0_100", "0–100 كم/س", "0–100", targetSpeedKmh = 100),
            ComprehensiveMilestoneDef("0_120", "0–120 كم/س", "0–120", targetSpeedKmh = 120),
            ComprehensiveMilestoneDef("0_160", "0–160 كم/س", "0–160", targetSpeedKmh = 160),
            ComprehensiveMilestoneDef("0_200", "0–200 كم/س", "0–200", targetSpeedKmh = 200),
            ComprehensiveMilestoneDef("quarter_mile", "الربع ميل (0–402m)", "0–402m", targetDistanceMeters = 402f)
        )
    }
}

data class PerformanceSplitEntry(
    val splitKey: String,
    val labelArabic: String,
    val shortLabel: String,
    val elapsedSeconds: Double,
    val distanceMeters: Float,
    val speedAtCaptureKmh: Int,
    val isDistanceSplit: Boolean = false
)

/**
 * Resolved test parameters (combining presets or custom start/end speeds).
 */
data class ActivePerformanceSpec(
    val testKey: String,
    val titleArabic: String,
    val startSpeedKmh: Int,
    val targetSpeedKmh: Int,
    val targetDistanceMeters: Float? = null,
    val isBraking: Boolean = false,
    val isComprehensive: Boolean = false
) {
    val isQuarterMile: Boolean
        get() = !isComprehensive && targetDistanceMeters != null

    companion object {
        fun fromMode(
            mode: PerformanceTestMode,
            customStartKmh: Int,
            customEndKmh: Int
        ): ActivePerformanceSpec = if (mode == PerformanceTestMode.CUSTOM) {
            val safeStart = customStartKmh.coerceIn(0, 240)
            val safeEnd = customEndKmh.coerceIn(0, 260).let {
                if (it == safeStart) (safeStart + 40).coerceAtMost(260) else it
            }
            val braking = safeEnd < safeStart
            ActivePerformanceSpec(
                testKey = "custom_${safeStart}_$safeEnd",
                titleArabic = "مخصص $safeStart–$safeEnd كم/س",
                startSpeedKmh = safeStart,
                targetSpeedKmh = safeEnd,
                targetDistanceMeters = null,
                isBraking = braking,
                isComprehensive = false
            )
        } else {
            ActivePerformanceSpec(
                testKey = mode.id,
                titleArabic = mode.titleArabic,
                startSpeedKmh = mode.startSpeedKmh,
                targetSpeedKmh = mode.targetSpeedKmh,
                targetDistanceMeters = mode.targetDistanceMeters,
                isBraking = mode.isBraking,
                isComprehensive = mode.isComprehensive
            )
        }
    }
}

enum class PerformancePhase {
    IDLE,
    WAITING_PRECONDITION,
    ARMED,
    RUNNING,
    COMPLETED
}

data class PerformanceCurvePoint(
    val timeSec: Float,
    val speedKmh: Float
)

data class PerformanceRunRecord(
    val id: String,
    val vehicleId: Long = 1L,
    val testKey: String,
    val testTitleArabic: String,
    val elapsedSeconds: Double,
    val distanceMeters: Float,
    val peakRpm: Int,
    val maxSpeedKmh: Int,
    val startSpeedKmh: Int,
    val targetSpeedKmh: Int,
    val isBraking: Boolean,
    val isQuarterMile: Boolean,
    val isSimulated: Boolean,
    val timestampMillis: Long,
    val curvePoints: List<PerformanceCurvePoint> = emptyList(),
    val splits: List<PerformanceSplitEntry> = emptyList()
)
