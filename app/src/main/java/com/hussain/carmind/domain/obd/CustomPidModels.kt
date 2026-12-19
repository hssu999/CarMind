package com.hussain.carmind.domain.obd

/**
 * Polling frequency tier override for user-defined Custom PIDs.
 * [AUTO] automatically classifies thermal/fluid/TCM PIDs (like TFT `7E0 / 2101`) as Slow/Balanced.
 */
enum class CustomPidPollingTier(
    val titleArabic: String,
    val shortArabic: String
) {
    AUTO("تلقائي ذكي", "تلقائي"),
    FAST("سريع (حساس ديناميكي)", "سريع"),
    BALANCED("متوازن (كل ~0.5–1ث)", "متوازن"),
    SLOW("هادئ / حراري (كل ~2ث)", "هادئ")
}

/**
 * User-defined or preset OBD-II Mode 22 / Mode 01 custom PID specification.
 */
data class CustomPidDefinition(
    val id: Long = 0L,
    val vehicleId: Long? = null,
    val name: String,
    val unit: String = "",
    val header: String? = null,
    val commandHex: String,
    val formula: String,
    val minVal: Float = 0f,
    val maxVal: Float = 100f,
    val enabled: Boolean = true,
    val pollingTier: CustomPidPollingTier = CustomPidPollingTier.AUTO
) {
    val sensorId: String
        get() = "custom_$id"

    val normalizedCommandHex: String
        get() = commandHex.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }

    val normalizedHeader: String?
        get() = header?.trim()?.uppercase()?.filter { it in '0'..'9' || it in 'A'..'F' }?.ifBlank { null }
}

/**
 * Result of testing a Custom PID command directly against the active OBD engine.
 */
data class CustomPidTestResult(
    val commandHex: String,
    val headerUsed: String?,
    val rawResponse: String,
    val extractedBytes: List<Int>,
    val computedValue: Float?,
    val errorArabic: String? = null
)

/**
 * Single command-response line inside the built-in ELM327 AT terminal log.
 */
data class ElmTerminalEntry(
    val id: Long,
    val command: String,
    val response: String,
    val isError: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Curated Arabic quick presets for common manufacturer-specific and extended Mode 01/22 PIDs.
 */
object CustomPidPresets {
    val items: List<CustomPidDefinition> = listOf(
        CustomPidDefinition(
            name = "حرارة زيت القير (مازدا / فورد ATF)",
            unit = "°C",
            header = "7E1",
            commandHex = "221E1C",
            formula = "((A*256)+B)/16-40",
            minVal = 0f,
            maxVal = 140f,
            enabled = true
        ),
        CustomPidDefinition(
            name = "حرارة زيت المحرك (قياسي)",
            unit = "°C",
            header = null,
            commandHex = "015C",
            formula = "A-40",
            minVal = 20f,
            maxVal = 140f,
            enabled = true
        ),
        CustomPidDefinition(
            name = "نسبة الاشتعال / توقيت متقدم",
            unit = "°",
            header = null,
            commandHex = "010E",
            formula = "(A/2)-64",
            minVal = -20f,
            maxVal = 50f,
            enabled = true
        ),
        CustomPidDefinition(
            name = "جهد البطارية الهجين / وحدة التحكم (مثال Mode 22)",
            unit = "V",
            header = "7E0",
            commandHex = "22F442",
            formula = "((A*256)+B)/1000",
            minVal = 10f,
            maxVal = 16f,
            enabled = true
        )
    )
}
