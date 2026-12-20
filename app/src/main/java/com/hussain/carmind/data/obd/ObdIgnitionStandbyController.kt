package com.hussain.carmind.data.obd

import com.hussain.carmind.domain.obd.ObdConnectionPhase
import com.hussain.carmind.domain.obd.ObdConnectionState

/**
 * Outcome of a gentle standby probe executed while in [ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF].
 */
enum class StandbyProbeDecision {
    WAKE_TO_LIVE,
    STAY_IN_STANDBY,
    TRANSPORT_LOST
}

/**
 * Pure state-tracking helper preventing endless Bluetooth reconnect loops and false
 * "غير مدعوم" gauge states when vehicle ignition is OFF while the OBD2 adapter remains powered.
 */
class EcuStandbyTracker(
    private val sleepCyclesThreshold: Int = ECU_SLEEP_CYCLES_THRESHOLD
) {
    private var consecutiveNoEcuCycles: Int = 0

    val currentNoEcuCycles: Int
        get() = consecutiveNoEcuCycles

    fun reset() {
        consecutiveNoEcuCycles = 0
    }

    /**
     * Records the result of one telemetry polling cycle (excluding adapter-only `ATRV`).
     * Returns `true` when enough consecutive silent ECU cycles have elapsed to transition into
     * [ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF] without dropping Bluetooth.
     */
    fun recordPollingCycle(ecuAttempted: Int, ecuSucceeded: Int): Boolean {
        if (ecuAttempted <= 0) return false
        if (ecuSucceeded > 0) {
            consecutiveNoEcuCycles = 0
            return false
        }
        consecutiveNoEcuCycles++
        return consecutiveNoEcuCycles >= sleepCyclesThreshold
    }

    /**
     * Never mark a sensor unsupported while in standby, when the entire ECU cycle returned 0
     * valid responses, or when the sensor is already persisted as supported for this vehicle.
     */
    fun shouldMarkUnsupported(
        ecuSucceededInCycle: Int,
        sensorId: String,
        knownSupported: Set<String>,
        isStandby: Boolean
    ): Boolean {
        if (isStandby) return false
        if (ecuSucceededInCycle <= 0) return false
        if (sensorId in knownSupported) return false
        return true
    }

    /**
     * Evaluates a gentle standby probe (`ATRV` + optional `0100`/`010C` ping).
     */
    fun evaluateStandbyProbe(
        transportAlive: Boolean,
        adapterVoltage: Float?,
        ecuPingSucceeded: Boolean
    ): StandbyProbeDecision {
        if (!transportAlive) return StandbyProbeDecision.TRANSPORT_LOST
        if (ecuPingSucceeded) {
            consecutiveNoEcuCycles = 0
            return StandbyProbeDecision.WAKE_TO_LIVE
        }
        // Adapter answered (or transport remained open) while ECU is still asleep.
        return if (adapterVoltage != null || transportAlive) {
            StandbyProbeDecision.STAY_IN_STANDBY
        } else {
            StandbyProbeDecision.TRANSPORT_LOST
        }
    }

    companion object {
        const val ECU_SLEEP_CYCLES_THRESHOLD = 3
        const val STANDBY_VOLTAGE_WAKE_THRESHOLD_V = 13.0f
        const val STANDBY_PROBE_INTERVAL_MS = 12_000L

        fun isVoltageSuggestingIgnitionOn(voltage: Float?): Boolean =
            voltage != null && voltage > STANDBY_VOLTAGE_WAKE_THRESHOLD_V
    }
}

/**
 * Pure gate preventing screen focus stealing on background reconnect events.
 * Auto-launch is OFF by default and, even when enabled, fires at most ONCE per genuine
 * transition into [ObdConnectionPhase.CONNECTED_ECU_LIVE] from DISCONNECTED or STANDBY.
 */
class AutoLaunchGate {
    private var lastStablePhase: ObdConnectionPhase = ObdConnectionPhase.DISCONNECTED
    private var launchedForCurrentLiveSession: Boolean = false

    fun onConnectionStateChanged(
        state: ObdConnectionState,
        autoLaunchEnabled: Boolean,
        isUiVisible: Boolean
    ): Boolean {
        if (!autoLaunchEnabled) {
            when (state) {
                is ObdConnectionState.Disconnected -> {
                    lastStablePhase = ObdConnectionPhase.DISCONNECTED
                    launchedForCurrentLiveSession = false
                }
                is ObdConnectionState.AdapterStandbyIgnitionOff -> {
                    lastStablePhase = ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF
                    launchedForCurrentLiveSession = false
                }
                is ObdConnectionState.Connected -> {
                    lastStablePhase = ObdConnectionPhase.CONNECTED_ECU_LIVE
                    // Do not retroactively launch when toggling setting mid-session.
                    launchedForCurrentLiveSession = true
                }
                is ObdConnectionState.Connecting,
                is ObdConnectionState.Initializing,
                is ObdConnectionState.Error -> Unit
            }
            return false
        }

        return when (state) {
            is ObdConnectionState.Disconnected -> {
                lastStablePhase = ObdConnectionPhase.DISCONNECTED
                launchedForCurrentLiveSession = false
                false
            }
            is ObdConnectionState.AdapterStandbyIgnitionOff -> {
                lastStablePhase = ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF
                launchedForCurrentLiveSession = false
                false
            }
            is ObdConnectionState.Connecting,
            is ObdConnectionState.Initializing,
            is ObdConnectionState.Error -> {
                // Keep launchedForCurrentLiveSession intact across retry loops.
                false
            }
            is ObdConnectionState.Connected -> {
                val eligibleTransition = lastStablePhase == ObdConnectionPhase.DISCONNECTED ||
                    lastStablePhase == ObdConnectionPhase.ADAPTER_STANDBY_IGNITION_OFF
                val shouldLaunch = !launchedForCurrentLiveSession && !isUiVisible && eligibleTransition
                lastStablePhase = ObdConnectionPhase.CONNECTED_ECU_LIVE
                launchedForCurrentLiveSession = true
                shouldLaunch
            }
        }
    }
}
