package com.hussain.carmind.domain.obd

/**
 * Hardware transport capability detected for a Bluetooth OBD-II adapter.
 */
enum class ObdDeviceType(val badgeLabel: String) {
    CLASSIC("Classic"),
    BLE("BLE"),
    DUAL("Dual"),
    UNKNOWN("Auto")
}

/**
 * Represents a Bluetooth Classic / BLE OBD-II adapter or virtual simulator device.
 */
data class ObdDevice(
    val name: String,
    val address: String,
    val isPaired: Boolean = false,
    val rssi: Int? = null,
    val isLikelyObdAdapter: Boolean = false,
    val deviceType: ObdDeviceType = ObdDeviceType.UNKNOWN
)

/**
 * Single timestamped diagnostic step emitted during Bluetooth connection & ELM327 initialization.
 */
data class ConnectionLogEntry(
    val timestampMillis: Long,
    val step: String,
    val outcome: String,
    val isError: Boolean = false,
    val isSuccess: Boolean = false
)

/**
 * Typed domain errors emitted by [ObdEngine] implementations so the UI layer can map
 * them into localized Arabic RTL messages without relying on raw exception strings.
 */
sealed interface ObdError {
    data object BluetoothUnsupported : ObdError
    data object BluetoothDisabled : ObdError
    data object MissingPermission : ObdError
    data object DeviceNotFound : ObdError
    data object InvalidDeviceAddress : ObdError
    data object NotConnected : ObdError
    data class PairingRequired(val causeMessage: String? = null) : ObdError
    data class ConnectionFailed(val causeMessage: String? = null) : ObdError
    data class InitializationFailed(val failedCommand: String, val response: String) : ObdError
    data class CommandTimeout(val command: String) : ObdError
    data class SocketDisconnected(val causeMessage: String? = null) : ObdError
    data class Unknown(val causeMessage: String? = null) : ObdError
}

/**
 * Typed exception wrapping [ObdError] for [Result.failure] returns.
 */
class ObdException(
    val error: ObdError,
    message: String? = error.toString(),
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Strict 3-state connection phase for OBD-II adapter & vehicle ECU lifecycle.
 */
enum class ObdConnectionPhase {
    DISCONNECTED,
    ADAPTER_STANDBY_IGNITION_OFF,
    CONNECTED_ECU_LIVE
}

/**
 * Lifecycle state of an [ObdEngine] connection session.
 */
sealed interface ObdConnectionState {
    data object Disconnected : ObdConnectionState
    data class Connecting(val deviceName: String, val deviceAddress: String) : ObdConnectionState
    data class Initializing(val deviceName: String, val stepCommand: String) : ObdConnectionState
    /**
     * Bluetooth & ELM327/vLinker are connected and responding (e.g. `ATRV`), but the vehicle ECU
     * is asleep / ignition is OFF. Do NOT disconnect/reconnect in a loop.
     */
    data class AdapterStandbyIgnitionOff(
        val device: ObdDevice,
        val batteryVoltage: Float? = null,
        val protocolDescription: String = ""
    ) : ObdConnectionState
    data class Connected(val device: ObdDevice, val protocolDescription: String = "") : ObdConnectionState
    data class Error(val error: ObdError) : ObdConnectionState
}

/**
 * Maps any fine-grained [ObdConnectionState] to the strict 3-state [ObdConnectionPhase].
 */
val ObdConnectionState.connectionPhase: ObdConnectionPhase
    get() = when (this) {
        is ObdConnectionState.Connected -> ObdConnectionPhase.CONNECTED_ECU_LIVE
        is ObdConnectionState.AdapterStandbyIgnitionOff -> ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF
        ObdConnectionState.Disconnected,
        is ObdConnectionState.Connecting,
        is ObdConnectionState.Initializing,
        is ObdConnectionState.Error -> ObdConnectionPhase.DISCONNECTED
    }
