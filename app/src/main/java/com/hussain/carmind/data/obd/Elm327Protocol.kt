package com.hussain.carmind.data.obd

import java.util.UUID

/**
 * ELM327 / Vgate vLinker FS Bluetooth Classic SPP & BLE constants, initialization commands,
 * and response sanitization helpers.
 */
object Elm327Protocol {
    /** Standard Serial Port Profile (SPP) UUID for Bluetooth Classic OBD-II adapters. */
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    const val PROMPT_CHAR = '>'
    const val COMMAND_TERMINATOR = '\r'

    const val DEFAULT_TIMEOUT_MS = 1_500L
    const val RESET_TIMEOUT_MS = 2_200L
    const val SEARCHING_TIMEOUT_MS = 5_000L

    const val STOP_SCAN_COOLDOWN_MS = 450L
    const val RFCOMM_RETRY_DELAY_MS = 250L
    const val POST_CONNECT_SETTLE_MS = 300L
    const val DISCOVERY_DURATION_MS = 10_000L

    const val CMD_RESET = "ATZ"
    const val CMD_WARM_START = "ATWS"
    const val CMD_IDENTIFY = "ATI"
    const val CMD_ALLOW_LONG = "ATAL"

    data class InitCommand(
        val command: String,
        val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        val isReset: Boolean = false,
        val fallbackCommand: String? = null,
        val isOptional: Boolean = false
    )

    /**
     * Full initialization sequence for Vgate vLinker FS / ELM327 (including clones):
     * ATZ -> ATE0 -> ATL0 -> ATS0 -> ATH0 -> ATAT2 (fallback ATAT1) -> ATAL -> ATSP0.
     */
    val INITIALIZATION_SEQUENCE: List<InitCommand> = listOf(
        InitCommand(command = CMD_RESET, timeoutMs = RESET_TIMEOUT_MS, isReset = true),
        InitCommand(command = "ATE0", isOptional = true),
        InitCommand(command = "ATL0", isOptional = true),
        InitCommand(command = "ATS0", isOptional = true),
        InitCommand(command = "ATH0", isOptional = true),
        InitCommand(command = "ATAT2", fallbackCommand = "ATAT1", isOptional = true),
        InitCommand(command = CMD_ALLOW_LONG, isOptional = true),
        InitCommand(command = "ATSP0", isOptional = true)
    )

    val CONFIG_COMMANDS_AFTER_RESET: List<InitCommand> = INITIALIZATION_SEQUENCE.drop(1)

    // Standard OBD-II Mode 01 PIDs & Voltage commands
    const val CMD_SUPPORTED_PIDS_01_20 = "0100"
    const val CMD_ENGINE_LOAD = "0104"
    const val CMD_COOLANT_TEMP = "0105"
    const val CMD_STFT_BANK1 = "0106"
    const val CMD_LTFT_BANK1 = "0107"
    const val CMD_STFT_BANK2 = "0108"
    const val CMD_LTFT_BANK2 = "0109"
    const val CMD_FUEL_PRESSURE = "010A"
    const val CMD_MAP_PRESSURE = "010B"
    const val CMD_RPM = "010C"
    const val CMD_SPEED = "010D"
    const val CMD_TIMING_ADVANCE = "010E"
    const val CMD_INTAKE_AIR_TEMP = "010F"
    const val CMD_MAF = "0110"
    const val CMD_THROTTLE_POS = "0111"
    const val CMD_O2_B1S1 = "0114"
    const val CMD_O2_B1S2 = "0115"
    const val CMD_ENGINE_RUNTIME = "011F"
    const val CMD_MIL_DISTANCE = "0121"
    const val CMD_FUEL_RAIL_PRESSURE = "0122"
    const val CMD_FUEL_RAIL_GAUGE_PRESSURE = "0123"
    const val CMD_FUEL_LEVEL = "012F"
    const val CMD_DIST_SINCE_CLEAR = "0131"
    const val CMD_BARO_PRESSURE = "0133"
    const val CMD_CATALYST_TEMP = "013C"
    const val CMD_CONTROL_MODULE_VOLTAGE = "0142"
    const val CMD_ABSOLUTE_LOAD = "0143"
    const val CMD_COMMANDED_EQUIV_RATIO = "0144"
    const val CMD_AMBIENT_AIR_TEMP = "0146"
    const val CMD_ACCELERATOR_PEDAL = "0149"
    const val CMD_BATTERY_VOLTAGE = "ATRV"
    const val CMD_DESCRIBE_PROTOCOL = "ATDP"
    const val CMD_DESCRIBE_PROTOCOL_NUMBER = "ATDPN"

    // Mode 09 Vehicle Identification Number (VIN)
    const val CMD_READ_VIN = "0902"

    // Standard OBD-II Diagnostic Trouble Codes (Modes 03, 04, 07, 0A)
    const val CMD_READ_DTC_CONFIRMED = "03"
    const val CMD_CLEAR_DTCS = "04"
    const val CMD_READ_DTC_PENDING = "07"
    const val CMD_READ_DTC_PERMANENT = "0A"

    // Standard OBD-II Freeze Frame (Mode 02, Frame 00)
    const val CMD_FREEZE_DTC = "020200"
    const val CMD_FREEZE_ENGINE_LOAD = "020400"
    const val CMD_FREEZE_COOLANT_TEMP = "020500"
    const val CMD_FREEZE_STFT_BANK1 = "020600"
    const val CMD_FREEZE_LTFT_BANK1 = "020700"
    const val CMD_FREEZE_RPM = "020C00"
    const val CMD_FREEZE_SPEED = "020D00"
    const val CMD_FREEZE_MAF = "021000"
    const val CMD_FREEZE_THROTTLE_POS = "021100"

    private val errorTokens = listOf(
        "NO DATA",
        "UNABLE TO CONNECT",
        "BUS INIT",
        "CAN ERROR",
        "DATA ERROR",
        "BUFFER FULL",
        "STOPPED",
        "FB ERROR",
        "ACT ALERT",
        "LP ALERT",
        "LV RESET"
    )

    /**
     * Strips prompt markers, control characters, echoed command lines, and transient
     * `SEARCHING...` status notices from raw ELM327 serial responses.
     */
    fun cleanRawResponse(raw: String, sentCommand: String = ""): String {
        val normalizedCommand = sentCommand.trim().uppercase()
        return raw
            .replace("\u0000", "")
            .replace(PROMPT_CHAR.toString(), "")
            .split('\r', '\n')
            .asSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.equals(normalizedCommand, ignoreCase = true) &&
                    !line.startsWith("SEARCHING", ignoreCase = true)
            }
            .joinToString("\n")
            .trim()
    }

    /**
     * Checks whether a cleaned response represents an ELM327 / ECU error rather than valid data.
     */
    fun isErrorResponse(cleanedResponse: String): Boolean {
        if (cleanedResponse.isBlank()) return true
        val upper = cleanedResponse.uppercase()
        if (upper == "?" || upper.endsWith("\n?")) return true
        return errorTokens.any { token -> upper.contains(token) }
    }

    /**
     * Checks whether a cleaned response indicates that the vehicle ECU is unreachable/asleep
     * (ignition OFF) while the ELM327/vLinker adapter itself may still be alive.
     */
    fun isEcuUnreachableResponse(cleanedResponse: String): Boolean {
        if (cleanedResponse.isBlank()) return true
        val upper = cleanedResponse.uppercase()
        return upper.contains("NO DATA") ||
            upper.contains("UNABLE TO CONNECT") ||
            upper.contains("BUS INIT") ||
            upper.contains("CAN ERROR") ||
            upper.contains("STOPPED") ||
            upper.contains("FB ERROR")
    }

    /**
     * Evaluates whether an initialization [command] succeeded given its [cleanedResponse].
     */
    fun isInitResponseValid(command: InitCommand, cleanedResponse: String): Boolean {
        if (cleanedResponse.isBlank()) return false
        val upper = cleanedResponse.uppercase()
        if (upper == "?" || upper.contains("ERROR")) return false
        return if (command.isReset) {
            upper.contains("ELM") ||
                upper.contains("VLINKER") ||
                upper.contains("OBD") ||
                upper.contains("STN") ||
                upper.contains("OK") ||
                upper.contains("V1.") ||
                upper.contains("V2.")
        } else {
            upper.contains("OK")
        }
    }

    /**
     * Checks whether a response to `ATZ` / `ATWS` / `ATI` confirms an active ELM327 interpreter.
     */
    fun isResetOrIdentifyValid(command: String, cleanedResponse: String): Boolean {
        if (cleanedResponse.isBlank()) return false
        val upper = cleanedResponse.uppercase()
        if (upper == "?" || upper.contains("ERROR") || isErrorResponse(cleanedResponse)) return false
        return if (command.equals(CMD_IDENTIFY, ignoreCase = true)) {
            true
        } else {
            upper.contains("ELM") ||
                upper.contains("VLINKER") ||
                upper.contains("OBD") ||
                upper.contains("STN") ||
                upper.contains("OK") ||
                upper.contains("V1.") ||
                upper.contains("V2.")
        }
    }
}
