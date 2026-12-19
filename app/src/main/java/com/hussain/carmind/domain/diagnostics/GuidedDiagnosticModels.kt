package com.hussain.carmind.domain.diagnostics

/**
 * The 5 hands-on guided diagnostic procedures supported by CarMind Diagnostic Lab.
 */
enum class GuidedTestType(
    val dbKey: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val estimatedSeconds: Int
) {
    ALTERNATOR_CHARGING(
        dbKey = "ALTERNATOR_CHARGING",
        titleArabic = "فحص الدينمو ونظام الشحن",
        subtitleArabic = "قياس كفاءة المولد والبطارية بدون حمل، ثم مع المكيف والأنوار، ثم عند 2000 RPM.",
        estimatedSeconds = 30
    ),
    O2_CATALYST_EVAP(
        dbKey = "O2_CATALYST_EVAP",
        titleArabic = "فحص دبة التلوث وحساسات الأكسجين و EVAP",
        subtitleArabic = "قياس تذبذب حساس الأكسجين الأمامي مقارنة بثبات الخلفي وفحص جاهزية أنظمة الدبة والتبخير.",
        estimatedSeconds = 24
    ),
    VACUUM_LEAK_MAF(
        dbKey = "VACUUM_LEAK_MAF",
        titleArabic = "فحص تسريب الهواء والوقود (Vacuum & MAF)",
        subtitleArabic = "مقارنة تصحيح الوقود STFT/LTFT وتدفق MAF أثناء الوقوف مقابل 2500 RPM لكشف التنسيم أو الغنى.",
        estimatedSeconds = 24
    ),
    COOLING_THERMOSTAT_FAN(
        dbKey = "COOLING_THERMOSTAT_FAN",
        titleArabic = "فحص نظام التبريد وبلف الحرارة والمراوح",
        subtitleArabic = "مراقبة تدرج حرارة سائل التبريد، واستقرارها أو هبوطها عند تشغيل المروحة أو الحركة.",
        estimatedSeconds = 26
    ),
    IDLE_TPS_STABILITY(
        dbKey = "IDLE_TPS_STABILITY",
        titleArabic = "فحص ثبات الوقوف وبوابة الثروتل (Idle & TPS)",
        subtitleArabic = "قياس استقرار الـ RPM بالوقوف مع وبدون المكيف + سلاسة استجابة فتحة الثروتل.",
        estimatedSeconds = 24
    );

    companion object {
        fun fromDbKey(raw: String?): GuidedTestType =
            entries.firstOrNull { it.dbKey.equals(raw, ignoreCase = true) } ?: ALTERNATOR_CHARGING
    }
}

enum class GuidedTestStatus(val dbKey: String, val labelArabic: String, val badgeEmoji: String) {
    PASS("PASS", "ممتاز", "🟢"),
    WATCH("WATCH", "يحتاج مراجعة", "🟡"),
    FAIL("FAIL", "ضعف واضح", "🔴");

    companion object {
        fun fromDb(raw: String?): GuidedTestStatus =
            entries.firstOrNull { it.dbKey.equals(raw, ignoreCase = true) } ?: WATCH
    }
}

/**
 * Live timer/instruction state emitted while a guided test is executing.
 */
data class GuidedTestLiveProgress(
    val testType: GuidedTestType,
    val isRunning: Boolean,
    val currentStepIndex: Int,
    val totalSteps: Int,
    val stepInstructionArabic: String,
    val stepTipArabic: String,
    val secondsRemainingInStep: Int,
    val overallProgress: Float,
    val liveReadings: List<Pair<String, String>>
)

/**
 * Persisted result record from `guided_test_results`.
 */
data class GuidedTestResultRecord(
    val id: Long = 0L,
    val vehicleId: Long,
    val testType: GuidedTestType,
    val timestampMs: Long,
    val status: GuidedTestStatus,
    val summaryArabic: String,
    val metricsMap: Map<String, String> = emptyMap()
)

/**
 * Mode 01 PID 01 decoded readiness flags for Catalyst, O2 Sensor, O2 Heater, and EVAP.
 */
data class ObdReadinessMonitors(
    val milOn: Boolean,
    val dtcCount: Int,
    val catalystSupported: Boolean,
    val catalystReady: Boolean,
    val o2SensorSupported: Boolean,
    val o2SensorReady: Boolean,
    val o2HeaterSupported: Boolean,
    val o2HeaterReady: Boolean,
    val evapSupported: Boolean,
    val evapReady: Boolean,
    val rawSuccess: Boolean
)
