package com.hussain.carmind.domain.maintenance

import kotlin.math.roundToInt

enum class MaintenanceCategory(val titleArabic: String) {
    OIL_FLUIDS("الزيوت والسوائل"),
    FILTERS("الفلاتر"),
    IGNITION("البواجي والإشعال"),
    BRAKES_TIRES("الفحمات والكفرات"),
    BATTERY_ELEC("البطارية والكهرباء"),
    CARE("الغسيل والعناية"),
    CUSTOM("بند مخصص");

    companion object {
        fun fromStored(raw: String?): MaintenanceCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

data class MaintenanceTemplate(
    val id: String,
    val titleArabic: String,
    val category: MaintenanceCategory,
    val intervalKm: Int?,
    val intervalMonths: Int?,
    val subtitleArabic: String
)

object MaintenanceTemplates {
    val ALL: List<MaintenanceTemplate> = listOf(
        MaintenanceTemplate(
            id = "engine_oil_5k",
            titleArabic = "زيت المحرك (5,000 كم)",
            category = MaintenanceCategory.OIL_FLUIDS,
            intervalKm = 5_000,
            intervalMonths = 6,
            subtitleArabic = "كل 5,000 كم أو 6 شهور"
        ),
        MaintenanceTemplate(
            id = "engine_oil_10k",
            titleArabic = "زيت المحرك (10,000 كم)",
            category = MaintenanceCategory.OIL_FLUIDS,
            intervalKm = 10_000,
            intervalMonths = 12,
            subtitleArabic = "كل 10,000 كم أو 12 شهراً"
        ),
        MaintenanceTemplate(
            id = "oil_filter",
            titleArabic = "فلتر الزيت",
            category = MaintenanceCategory.FILTERS,
            intervalKm = 10_000,
            intervalMonths = 12,
            subtitleArabic = "كل 10,000 كم أو 12 شهراً"
        ),
        MaintenanceTemplate(
            id = "air_filter",
            titleArabic = "فلتر الهواء",
            category = MaintenanceCategory.FILTERS,
            intervalKm = 20_000,
            intervalMonths = 12,
            subtitleArabic = "كل 20,000 كم أو سنة"
        ),
        MaintenanceTemplate(
            id = "cabin_filter",
            titleArabic = "فلتر المكيف",
            category = MaintenanceCategory.FILTERS,
            intervalKm = 15_000,
            intervalMonths = 12,
            subtitleArabic = "كل 15,000 كم أو سنة"
        ),
        MaintenanceTemplate(
            id = "spark_plugs",
            titleArabic = "البواجي",
            category = MaintenanceCategory.IGNITION,
            intervalKm = 60_000,
            intervalMonths = 36,
            subtitleArabic = "كل 60,000 كم أو 3 سنوات"
        ),
        MaintenanceTemplate(
            id = "transmission_oil",
            titleArabic = "زيت القير",
            category = MaintenanceCategory.OIL_FLUIDS,
            intervalKm = 60_000,
            intervalMonths = 36,
            subtitleArabic = "كل 60,000 كم أو 3 سنوات"
        ),
        MaintenanceTemplate(
            id = "brake_pads",
            titleArabic = "الفحمات",
            category = MaintenanceCategory.BRAKES_TIRES,
            intervalKm = 40_000,
            intervalMonths = 24,
            subtitleArabic = "كل 40,000 كم أو سنتين"
        ),
        MaintenanceTemplate(
            id = "tires",
            titleArabic = "الكفرات",
            category = MaintenanceCategory.BRAKES_TIRES,
            intervalKm = 50_000,
            intervalMonths = 36,
            subtitleArabic = "كل 50,000 كم أو 3 سنوات"
        ),
        MaintenanceTemplate(
            id = "battery",
            titleArabic = "البطارية",
            category = MaintenanceCategory.BATTERY_ELEC,
            intervalKm = null,
            intervalMonths = 24,
            subtitleArabic = "كل 24 شهراً"
        ),
        MaintenanceTemplate(
            id = "wash_polish",
            titleArabic = "غسيل وتلميع",
            category = MaintenanceCategory.CARE,
            intervalKm = null,
            intervalMonths = 1,
            subtitleArabic = "شهرياً"
        ),
        MaintenanceTemplate(
            id = "custom",
            titleArabic = "بند مخصص",
            category = MaintenanceCategory.CUSTOM,
            intervalKm = 10_000,
            intervalMonths = 12,
            subtitleArabic = "حدد الاسم والفترة بنفسك"
        )
    )
}

data class MaintenanceReminder(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val title: String,
    val category: MaintenanceCategory,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val lastServiceDateMs: Long,
    val lastServiceOdometerKm: Double,
    val defaultCostSar: Float = 0f,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class MaintenanceLog(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val reminderId: Long? = null,
    val category: MaintenanceCategory,
    val title: String,
    val costSar: Float = 0f,
    val serviceDateMs: Long,
    val odometerKm: Double = 0.0,
    val shopName: String = "",
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class ReminderUrgency(val titleArabic: String) {
    HEALTHY("سليم"),
    DUE_SOON("قريب جداً"),
    OVERDUE("متأخر!")
}

data class ReminderProgressStatus(
    val progressFraction: Float,
    val remainingFraction: Float,
    val remainingKm: Double?,
    val remainingDays: Int?,
    val urgency: ReminderUrgency
)

data class MaintenanceSummaryStats(
    val overdueCount: Int = 0,
    val dueSoonCount: Int = 0,
    val totalMonthSar: Float = 0f,
    val totalYearSar: Float = 0f,
    val totalAllSar: Float = 0f
) {
    val alertBadgeCount: Int get() = overdueCount + dueSoonCount
}

object MaintenanceCalculator {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val DAYS_PER_MONTH = 30.4375

    fun evaluateProgress(
        reminder: MaintenanceReminder,
        currentOdometerKm: Double,
        nowMs: Long = System.currentTimeMillis()
    ): ReminderProgressStatus {
        var kmUsedFraction: Float? = null
        var remKm: Double? = null
        if (reminder.intervalKm != null && reminder.intervalKm > 0) {
            val used = (currentOdometerKm - reminder.lastServiceOdometerKm).coerceAtLeast(0.0)
            remKm = reminder.intervalKm.toDouble() - used
            kmUsedFraction = (used / reminder.intervalKm.toDouble()).toFloat()
        }

        var timeUsedFraction: Float? = null
        var remDays: Int? = null
        if (reminder.intervalMonths != null && reminder.intervalMonths > 0) {
            val totalDays = reminder.intervalMonths.toDouble() * DAYS_PER_MONTH
            val usedDays = ((nowMs - reminder.lastServiceDateMs).coerceAtLeast(0L)).toDouble() / MILLIS_PER_DAY
            remDays = (totalDays - usedDays).roundToInt()
            timeUsedFraction = (usedDays / totalDays).toFloat()
        }

        val usedFrac = maxOf(kmUsedFraction ?: 0f, timeUsedFraction ?: 0f).coerceAtLeast(0f)
        val clampedBar = usedFrac.coerceIn(0f, 1f)
        val remFrac = (1f - usedFrac).coerceIn(0f, 1f)

        val urgency = when {
            usedFrac >= 1.0f -> ReminderUrgency.OVERDUE
            usedFrac >= 0.85f -> ReminderUrgency.DUE_SOON
            else -> ReminderUrgency.HEALTHY
        }

        return ReminderProgressStatus(
            progressFraction = clampedBar,
            remainingFraction = remFrac,
            remainingKm = remKm,
            remainingDays = remDays,
            urgency = urgency
        )
    }
}
