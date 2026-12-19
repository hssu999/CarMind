package com.hussain.carmind.domain.alerts

/**
 * Comparison operators for dual-condition smart vehicle alert rules.
 */
enum class AlertComparisonOp(val symbol: String, val titleArabic: String) {
    GREATER_THAN(">", "أكبر من"),
    LESS_THAN("<", "أقل من"),
    EQUAL_TO("==", "يساوي");

    fun evaluate(actual: Float, target: Float): Boolean = when (this) {
        GREATER_THAN -> actual > target
        LESS_THAN -> actual < target
        EQUAL_TO -> kotlin.math.abs(actual - target) <= 0.5f
    }

    companion object {
        fun fromStored(raw: String?): AlertComparisonOp =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GREATER_THAN
    }
}

/**
 * Alert notification channel(s) when a dual-condition rule triggers.
 */
enum class ConditionalAlertDeliveryMode(val titleArabic: String) {
    VISUAL("مرئي فقط"),
    VISUAL_AND_TONE("مرئي + نغمة"),
    VISUAL_AND_VOICE("مرئي + نطق عربي"),
    ALL("مرئي + نغمة + نطق عربي");

    val hasTone: Boolean
        get() = this == VISUAL_AND_TONE || this == ALL

    val hasVoice: Boolean
        get() = this == VISUAL_AND_VOICE || this == ALL

    companion object {
        fun fromStored(raw: String?): ConditionalAlertDeliveryMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VISUAL_AND_TONE
    }
}

data class ConditionalAlertCondition(
    val sensorId: String,
    val operator: AlertComparisonOp,
    val threshold: Float
)

data class ConditionalAlertRule(
    val id: String,
    val nameArabic: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val condition1: ConditionalAlertCondition,
    val condition2: ConditionalAlertCondition,
    val durationSeconds: Int = 0,
    val cooldownSeconds: Int = 30,
    val deliveryMode: ConditionalAlertDeliveryMode = ConditionalAlertDeliveryMode.VISUAL_AND_TONE,
    val suppressInSportMode: Boolean = false
)

data class ActiveConditionalAlert(
    val ruleId: String,
    val titleArabic: String,
    val detailArabic: String,
    val triggeredAtMs: Long
)

object ConditionalAlertDefaults {
    const val BUILTIN_COLD_REV_ID = "builtin_cold_rev"
    const val BUILTIN_ALTERNATOR_WEAK_ID = "builtin_alternator_weak"
    const val BUILTIN_TRAFFIC_OVERHEAT_ID = "builtin_traffic_overheat"

    fun builtInRules(): List<ConditionalAlertRule> = listOf(
        ConditionalAlertRule(
            id = BUILTIN_COLD_REV_ID,
            nameArabic = "حماية المحرك البارد",
            enabled = true,
            isBuiltIn = true,
            condition1 = ConditionalAlertCondition(
                sensorId = "rpm",
                operator = AlertComparisonOp.GREATER_THAN,
                threshold = 3500f
            ),
            condition2 = ConditionalAlertCondition(
                sensorId = "coolant_temp",
                operator = AlertComparisonOp.LESS_THAN,
                threshold = 70f
            ),
            durationSeconds = 0,
            cooldownSeconds = 20,
            deliveryMode = ConditionalAlertDeliveryMode.VISUAL_AND_TONE,
            suppressInSportMode = false
        ),
        ConditionalAlertRule(
            id = BUILTIN_ALTERNATOR_WEAK_ID,
            nameArabic = "ضعف شحن الدينمو",
            enabled = true,
            isBuiltIn = true,
            condition1 = ConditionalAlertCondition(
                sensorId = "battery_voltage",
                operator = AlertComparisonOp.LESS_THAN,
                threshold = 13.0f
            ),
            condition2 = ConditionalAlertCondition(
                sensorId = "rpm",
                operator = AlertComparisonOp.GREATER_THAN,
                threshold = 600f
            ),
            durationSeconds = 5,
            cooldownSeconds = 30,
            deliveryMode = ConditionalAlertDeliveryMode.VISUAL_AND_TONE,
            suppressInSportMode = false
        ),
        ConditionalAlertRule(
            id = BUILTIN_TRAFFIC_OVERHEAT_ID,
            nameArabic = "حرارة الزحمة",
            enabled = true,
            isBuiltIn = true,
            condition1 = ConditionalAlertCondition(
                sensorId = "coolant_temp",
                operator = AlertComparisonOp.GREATER_THAN,
                threshold = 100f
            ),
            condition2 = ConditionalAlertCondition(
                sensorId = "speed",
                operator = AlertComparisonOp.EQUAL_TO,
                threshold = 0f
            ),
            durationSeconds = 120,
            cooldownSeconds = 45,
            deliveryMode = ConditionalAlertDeliveryMode.VISUAL_AND_TONE,
            suppressInSportMode = false
        )
    )
}
