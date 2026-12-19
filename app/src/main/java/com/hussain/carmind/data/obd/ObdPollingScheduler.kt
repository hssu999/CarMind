package com.hussain.carmind.data.obd

import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidPollingTier
import java.util.Locale

/**
 * Polling frequency tiers used by [ObdPollingScheduler] to balance bus bandwidth
 * between rapidly changing telemetry (RPM, Speed, Throttle) and steady/thermal parameters
 * (Coolant ECT, Transmission Fluid Temp TFT, Voltage, Fuel Trims, etc.).
 */
enum class PollingTier(
    val intervalMultiplier: Long,
    val minIntervalMs: Long,
    val titleArabic: String
) {
    FAST(intervalMultiplier = 1L, minIntervalMs = 50L, titleArabic = "سريع"),
    BALANCED(intervalMultiplier = 4L, minIntervalMs = 450L, titleArabic = "متوازن"),
    SLOW(intervalMultiplier = 12L, minIntervalMs = 1_800L, titleArabic = "هادئ / حراري")
}

/**
 * Pure Kotlin automatic OBD-II Polling Rate Balancer / Scheduler.
 *
 * Assigns dynamic per-PID minimum polling intervals based on physical rate of change
 * and keeps slow/custom-header PIDs (e.g. Transmission Fluid Temp on Header `7E0` / PID `2101`)
 * in balanced/slow tiers unless explicitly overridden, preventing CAN/ELM327 bus congestion.
 */
class ObdPollingScheduler {

    private val lastPolledAtMs = HashMap<String, Long>(48)

    fun shouldPoll(
        key: String,
        tier: PollingTier,
        nowMs: Long,
        baseIntervalMs: Long,
        isFirstTime: Boolean,
        forceAllFast: Boolean = false,
        highSpeedTurbo: Boolean = false
    ): Boolean {
        if (isFirstTime) return true
        if (highSpeedTurbo) return tier == PollingTier.FAST
        if (forceAllFast) return true

        val lastMs = lastPolledAtMs[key] ?: return true
        val targetGapMs = requiredIntervalMs(tier = tier, baseIntervalMs = baseIntervalMs)
        return (nowMs - lastMs) >= targetGapMs
    }

    fun recordPolled(key: String, nowMs: Long) {
        lastPolledAtMs[key] = nowMs
    }

    fun reset() {
        lastPolledAtMs.clear()
    }

    companion object {

        fun requiredIntervalMs(tier: PollingTier, baseIntervalMs: Long): Long {
            val safeBase = baseIntervalMs.coerceAtLeast(PollingTier.FAST.minIntervalMs)
            return if (tier == PollingTier.FAST) {
                0L // FAST tier runs on every polling loop tick
            } else {
                maxOf(safeBase * tier.intervalMultiplier, tier.minIntervalMs)
            }
        }

        /**
         * Classifies standard Mode 01 / AT OBD-II commands into [PollingTier].
         */
        fun classifyStandardCommand(command: String): PollingTier {
            val cmd = command.trim().uppercase(Locale.US)
            return when {
                cmd in FAST_STANDARD_COMMANDS -> PollingTier.FAST
                cmd in SLOW_STANDARD_COMMANDS -> PollingTier.SLOW
                else -> PollingTier.BALANCED
            }
        }

        /**
         * Classifies a user-defined [CustomPidDefinition] into [PollingTier], honoring
         * any explicit override (`FAST`/`BALANCED`/`SLOW`) or auto-detecting slow/thermal
         * and custom-header PIDs (such as TFT `7E0 / 2101 / C-43`).
         */
        fun classifyCustomPid(pid: CustomPidDefinition): PollingTier {
            when (pid.pollingTier) {
                CustomPidPollingTier.FAST -> return PollingTier.FAST
                CustomPidPollingTier.BALANCED -> return PollingTier.BALANCED
                CustomPidPollingTier.SLOW -> return PollingTier.SLOW
                CustomPidPollingTier.AUTO -> Unit
            }

            val normCmd = pid.normalizedCommandHex
            val normHeader = pid.normalizedHeader.orEmpty()
            val combinedText = buildString {
                append(pid.name.lowercase(Locale.US))
                append(' ')
                append(pid.unit.lowercase(Locale.US))
                append(' ')
                append(pid.formula.lowercase(Locale.US))
            }

            val isThermalOrFluid = SLOW_CUSTOM_KEYWORDS.any { combinedText.contains(it) } ||
                normCmd in SLOW_CUSTOM_COMMANDS ||
                normHeader in TRANSMISSION_OR_BODY_HEADERS ||
                (normCmd.startsWith("21") && normHeader.isNotEmpty())

            return if (isThermalOrFluid) PollingTier.SLOW else PollingTier.BALANCED
        }

        private val FAST_STANDARD_COMMANDS = setOf(
            Elm327Protocol.CMD_RPM,
            Elm327Protocol.CMD_SPEED,
            Elm327Protocol.CMD_THROTTLE_POS,
            Elm327Protocol.CMD_ACCELERATOR_PEDAL
        )

        private val SLOW_STANDARD_COMMANDS = setOf(
            Elm327Protocol.CMD_COOLANT_TEMP,
            Elm327Protocol.CMD_BATTERY_VOLTAGE,
            Elm327Protocol.CMD_CONTROL_MODULE_VOLTAGE,
            Elm327Protocol.CMD_LTFT_BANK1,
            Elm327Protocol.CMD_STFT_BANK2,
            Elm327Protocol.CMD_LTFT_BANK2,
            Elm327Protocol.CMD_O2_B1S2,
            Elm327Protocol.CMD_INTAKE_AIR_TEMP,
            Elm327Protocol.CMD_AMBIENT_AIR_TEMP,
            Elm327Protocol.CMD_CATALYST_TEMP,
            Elm327Protocol.CMD_FUEL_LEVEL,
            Elm327Protocol.CMD_BARO_PRESSURE,
            Elm327Protocol.CMD_ENGINE_RUNTIME,
            Elm327Protocol.CMD_MIL_DISTANCE,
            Elm327Protocol.CMD_DIST_SINCE_CLEAR
        )

        private val SLOW_CUSTOM_COMMANDS = setOf(
            "015C", // Engine oil temperature
            "2101", // Toyota / Kia / Hyundai / Mitsubishi TCM/ECU data frame (often TFT)
            "221E1C", // Mazda / Ford ATF temperature
            "22F442" // Battery / module voltage
        )

        private val TRANSMISSION_OR_BODY_HEADERS = setOf("7E0", "7E1", "7E2", "726", "7DF")

        private val SLOW_CUSTOM_KEYWORDS = listOf(
            "قير",
            "جير",
            "ناقل",
            "حرارة",
            "تبريد",
            "زيت",
            "بطارية",
            "فولت",
            "جهد",
            "tft",
            "atf",
            "cvt",
            "trans",
            "oil",
            "temp",
            "ect",
            "eot",
            "iat",
            "volt",
            "°c",
            "°f"
        )
    }
}
