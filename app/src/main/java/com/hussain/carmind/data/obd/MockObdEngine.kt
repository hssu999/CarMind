package com.hussain.carmind.data.obd

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidTestResult
import com.hussain.carmind.domain.obd.DtcDictionary
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.obd.DtcScanResult
import com.hussain.carmind.domain.obd.DtcStatus
import com.hussain.carmind.domain.obd.FreezeFrameSnapshot
import com.hussain.carmind.domain.obd.MockSimulationControl
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdDeviceType
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.ObdException
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Realistic, smoothly-interpolated virtual OBD-II engine for at-home testing and verification.
 * Simulates a continuous driving cycle (idle -> city acceleration -> cruise -> highway -> coasting -> stop)
 * with physically coupled RPM, speed, coolant temperature, fuel trims, MAF, battery voltage, and fuel economy.
 */
class MockObdEngine(
    private val dispatcherProvider: DispatcherProvider,
    private val pollingIntervalMs: Long = DEFAULT_SIMULATION_INTERVAL_MS,
    private val clockMillis: () -> Long = System::currentTimeMillis
) : ObdEngine, MockSimulationControl {

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val stateMutex = Mutex()
    private var simulationJob: Job? = null

    private val _connectionState = MutableStateFlow<ObdConnectionState>(ObdConnectionState.Disconnected)
    override val connectionState: StateFlow<ObdConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(VehicleTelemetry())
    override val telemetry: StateFlow<VehicleTelemetry> = _telemetry.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<ObdDevice>>(emptyList())
    override val discoveredDevices: StateFlow<List<ObdDevice>> = _discoveredDevices.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    override val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    // Continuous simulation internal state
    private var cycleTimeSec = 0f
    private var smoothedSpeed = 0f
    private var smoothedRpm = 760f
    private var coolantTempC = 72f
    private var ltftPercent = 1.6f
    private var sessionRunTimeSec = 145f
    private var fuelLevelPct = 68.4f
    @Volatile
    private var dynamicPollingIntervalMs: Long = pollingIntervalMs.coerceAtLeast(50L)
    @Volatile
    private var highSpeedPerformanceMode: Boolean = false
    @Volatile
    private var customPids: List<CustomPidDefinition> = emptyList()
    @Volatile
    private var sportPollingMode: Boolean = false

    // Simulated DTC & Freeze Frame storage
    private val dtcLock = Any()
    private val simulatedConfirmedCodes = mutableListOf<String>()
    private val simulatedPendingCodes = mutableListOf<String>()
    private val simulatedPermanentCodes = mutableListOf<String>()
    private var simulatedFreezeFrame: FreezeFrameSnapshot? = null

    // Simulated 0 -> 130 -> 0 performance run profile
    private val perfLock = Any()
    @Volatile
    private var perfRunActive = false
    private var perfRunElapsedSec = 0f
    private var perfRunExtendQuarterMile = false

    override fun updatePollingConfig(
        activeSensorIds: Set<String>,
        pollingIntervalMs: Long,
        pollAllActiveFast: Boolean
    ) {
        dynamicPollingIntervalMs = pollingIntervalMs.coerceAtLeast(50L)
    }

    override fun setHighSpeedPerformanceMode(enabled: Boolean) {
        highSpeedPerformanceMode = enabled
    }

    override fun updateCustomPids(pids: List<CustomPidDefinition>) {
        customPids = pids.filter { it.enabled && it.normalizedCommandHex.isNotBlank() }
    }

    override suspend fun testCustomPid(pid: CustomPidDefinition): Result<CustomPidTestResult> =
        withContext(dispatcherProvider.io) {
            if (_connectionState.value !is ObdConnectionState.Connected) {
                return@withContext Result.failure(ObdException(ObdError.NotConnected))
            }
            val cmdHex = pid.normalizedCommandHex
            if (cmdHex.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("يرجى إدخال كود HEX صحيح"))
            }
            val hdr = pid.normalizedHeader
            if (hdr != null) {
                sendRawCommand("ATSH $hdr")
            }
            val rawResp = sendRawCommand(cmdHex).getOrElse {
                return@withContext Result.failure(it)
            }
            val extraction = PidFormulaEvaluator.extractResponseBytes(cmdHex, rawResp)
            val evaluated = if (extraction.errorArabic == null) {
                PidFormulaEvaluator.evaluate(pid.formula, extraction.bytes)
            } else null
            Result.success(
                CustomPidTestResult(
                    commandHex = cmdHex,
                    headerUsed = hdr,
                    rawResponse = rawResp,
                    extractedBytes = extraction.bytes,
                    computedValue = evaluated,
                    errorArabic = extraction.errorArabic
                        ?: if (evaluated == null) "تعذّر تقييم المعادلة الرياضية على القيم المستخرجة" else null
                )
            )
        }

    override fun setSportPollingMode(enabled: Boolean) {
        sportPollingMode = enabled
    }

    override suspend fun injectSampleDtcs() {
        withContext(dispatcherProvider.io) {
            synchronized(dtcLock) {
                simulatedConfirmedCodes.clear()
                simulatedConfirmedCodes.add("P0171")
                simulatedPendingCodes.clear()
                simulatedPendingCodes.add("P0300")
                simulatedPermanentCodes.clear()
                simulatedPermanentCodes.add("P0420")
                simulatedFreezeFrame = FreezeFrameSnapshot(
                    causingDtcCode = "P0171",
                    engineLoadPercent = 64.5f,
                    coolantTempC = 92,
                    stftPercent = 14.8f,
                    ltftPercent = 16.4f,
                    rpm = 2850,
                    speedKmh = 78,
                    mafGramsPerSec = 18.4f,
                    throttlePositionPercent = 31.2f,
                    capturedAtMillis = clockMillis()
                )
            }
        }
    }

    override suspend fun triggerSimulatedPerformanceRun(extendForQuarterMile: Boolean) {
        withContext(dispatcherProvider.io) {
            synchronized(perfLock) {
                smoothedSpeed = 0f
                smoothedRpm = 760f
                perfRunElapsedSec = 0f
                perfRunExtendQuarterMile = extendForQuarterMile
                perfRunActive = true
            }
            _telemetry.value = sampleTelemetry(deltaSec = 0f)
        }
    }

    override suspend fun scanDtcs(includeFreezeFrame: Boolean): Result<DtcScanResult> =
        withContext(dispatcherProvider.io) {
            if (_connectionState.value !is ObdConnectionState.Connected) {
                return@withContext Result.failure(ObdException(ObdError.NotConnected))
            }
            delay(140L)
            val snapshot = synchronized(dtcLock) {
                val confirmed = simulatedConfirmedCodes.map { code ->
                    DtcRecord(code = code, status = DtcStatus.CONFIRMED, info = DtcDictionary.lookup(code))
                }
                val pending = simulatedPendingCodes.map { code ->
                    DtcRecord(code = code, status = DtcStatus.PENDING, info = DtcDictionary.lookup(code))
                }
                val permanent = if (includeFreezeFrame) {
                    simulatedPermanentCodes.map { code ->
                        DtcRecord(code = code, status = DtcStatus.PERMANENT, info = DtcDictionary.lookup(code))
                    }
                } else {
                    emptyList()
                }
                DtcScanResult(
                    confirmed = confirmed,
                    pending = pending,
                    permanent = permanent,
                    freezeFrame = if (includeFreezeFrame) simulatedFreezeFrame else null,
                    scannedAtMillis = clockMillis()
                )
            }
            Result.success(snapshot)
        }

    override suspend fun clearDtcs(): Result<Unit> =
        withContext(dispatcherProvider.io) {
            if (_connectionState.value !is ObdConnectionState.Connected) {
                return@withContext Result.failure(ObdException(ObdError.NotConnected))
            }
            delay(180L)
            synchronized(dtcLock) {
                simulatedConfirmedCodes.clear()
                simulatedPendingCodes.clear()
                simulatedPermanentCodes.clear()
                simulatedFreezeFrame = null
            }
            Result.success(Unit)
        }

    override suspend fun startDeviceDiscovery(): Result<Unit> = withContext(dispatcherProvider.io) {
        _isDiscovering.value = true
        delay(250L)
        _discoveredDevices.value = MOCK_DEVICES
        _isDiscovering.value = false
        Result.success(Unit)
    }

    override suspend fun stopDeviceDiscovery() {
        withContext(dispatcherProvider.io) {
            _isDiscovering.value = false
        }
    }

    override suspend fun connect(deviceAddress: String): Result<Unit> =
        withContext(dispatcherProvider.io) {
            stateMutex.withLock {
                simulationJob?.cancel()
                simulationJob = null

                val targetDevice = MOCK_DEVICES.firstOrNull {
                    it.address.equals(deviceAddress, ignoreCase = true)
                } ?: MOCK_DEVICES.first()

                _connectionState.value = ObdConnectionState.Connecting(
                    deviceName = targetDevice.name,
                    deviceAddress = targetDevice.address
                )
                delay(180L)

                for (initCmd in Elm327Protocol.INITIALIZATION_SEQUENCE) {
                    _connectionState.value = ObdConnectionState.Initializing(
                        deviceName = targetDevice.name,
                        stepCommand = initCmd.command
                    )
                    delay(45L)
                }

                resetSimulationState()
                _telemetry.value = sampleTelemetry(deltaSec = 0f)
                _connectionState.value = ObdConnectionState.Connected(
                    device = targetDevice,
                    protocolDescription = "ISO 15765-4 CAN (11 bit, 500 kbaud) [Mock]"
                )

                simulationJob = scope.launch {
                    while (isActive) {
                        val interval = when {
                            highSpeedPerformanceMode || perfRunActive -> HIGH_SPEED_SIMULATION_INTERVAL_MS
                            sportPollingMode -> SPORT_SIMULATION_INTERVAL_MS
                            else -> dynamicPollingIntervalMs.coerceAtLeast(50L)
                        }
                        delay(interval)
                        _telemetry.value = sampleTelemetry(interval / 1000f)
                    }
                }
            }
            Result.success(Unit)
        }

    override suspend fun disconnect() {
        withContext(dispatcherProvider.io) {
            stateMutex.withLock {
                simulationJob?.cancel()
                simulationJob = null
                _connectionState.value = ObdConnectionState.Disconnected
                _telemetry.value = VehicleTelemetry(timestampMillis = clockMillis())
            }
        }
    }

    override suspend fun sendRawCommand(command: String): Result<String> =
        withContext(dispatcherProvider.io) {
            if (_connectionState.value !is ObdConnectionState.Connected) {
                return@withContext Result.failure(ObdException(ObdError.NotConnected))
            }
            delay(35L)
            val normalized = command.trim().uppercase(Locale.US).replace(" ", "")
            val current = _telemetry.value

            val response = when (normalized) {
                "ATI" -> "ELM327 v2.2"
                "ATZ", "ATWS" -> "ELM327 v2.2 (CarMind Mock)"
                "ATE0", "ATL0", "ATS0", "ATH0", "ATAT2", "ATAT1", "ATAL", "ATSP0" -> "OK"
                "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)"
                "ATRV" -> String.format(Locale.US, "%.1fV", current.batteryVoltage)
                "0100" -> "4100BE3FA813"
                "0101" -> "41010007E500"
                "015C" -> String.format(
                    Locale.US,
                    "415C%02X",
                    (current.coolantTemp + 48).coerceIn(0, 255)
                )
                "0104" -> encodePercentResponse("0104", current.engineLoad)
                "0105" -> String.format(Locale.US, "4105%02X", (current.coolantTemp + 40).coerceIn(0, 255))
                "0106" -> encodeTrimResponse("0106", current.stft)
                "0107" -> encodeTrimResponse("0107", current.ltft)
                "0108" -> encodeTrimResponse("0108", current.stftBank2)
                "0109" -> encodeTrimResponse("0109", current.ltftBank2)
                "010A" -> String.format(Locale.US, "410A%02X", (current.fuelPressureKpa / 3).coerceIn(0, 255))
                "010B" -> String.format(Locale.US, "410B%02X", current.mapPressureKpa.coerceIn(0, 255))
                "010C" -> {
                    val raw = (current.rpm * 4).coerceIn(0, 0xFFFF)
                    String.format(Locale.US, "410C%04X", raw)
                }
                "010D" -> String.format(Locale.US, "410D%02X", current.speed.coerceIn(0, 255))
                "010E" -> String.format(Locale.US, "410E%02X", ((current.timingAdvance + 64f) * 2f).roundToInt().coerceIn(0, 255))
                "010F" -> String.format(Locale.US, "410F%02X", (current.intakeAirTemp + 40).coerceIn(0, 255))
                "0110" -> {
                    val raw = (current.maf * 100f).roundToInt().coerceIn(0, 0xFFFF)
                    String.format(Locale.US, "4110%04X", raw)
                }
                "0111" -> encodePercentResponse("0111", current.throttlePosition)
                "0114" -> String.format(Locale.US, "4114%02X80", (current.o2Bank1Sensor1Voltage * 200f).roundToInt().coerceIn(0, 255))
                "0115" -> String.format(Locale.US, "4115%02X80", (current.o2Bank1Sensor2Voltage * 200f).roundToInt().coerceIn(0, 255))
                "011F" -> String.format(Locale.US, "411F%04X", current.engineRunTimeSeconds.coerceIn(0, 0xFFFF))
                "0121" -> String.format(Locale.US, "4121%04X", current.distanceWithMilKm.coerceIn(0, 0xFFFF))
                "0122" -> String.format(Locale.US, "4122%04X", (current.fuelRailPressureKpa / 0.079f).roundToInt().coerceIn(0, 0xFFFF))
                "0123" -> String.format(Locale.US, "4123%04X", (current.fuelRailGaugePressureKpa / 10).coerceIn(0, 0xFFFF))
                "012F" -> encodePercentResponse("012F", current.fuelLevelPercent)
                "0131" -> String.format(Locale.US, "4131%04X", current.distanceSinceClearKm.coerceIn(0, 0xFFFF))
                "0133" -> String.format(Locale.US, "4133%02X", current.barometricPressureKpa.coerceIn(0, 255))
                "013C" -> String.format(Locale.US, "413C%04X", ((current.catalystTemp + 40f) * 10f).roundToInt().coerceIn(0, 0xFFFF))
                "0142" -> {
                    val mv = (current.controlModuleVoltage * 1000f).roundToInt().coerceIn(0, 0xFFFF)
                    String.format(Locale.US, "4142%04X", mv)
                }
                "0143" -> String.format(Locale.US, "4143%04X", (current.absoluteLoadPercent * 255f / 100f).roundToInt().coerceIn(0, 0xFFFF))
                "0144" -> {
                    val lambda = (current.commandedAfr / 14.7f).coerceIn(0.5f, 1.8f)
                    val raw = (lambda * 65536f / 2f).roundToInt().coerceIn(0, 0xFFFF)
                    String.format(Locale.US, "4144%04X", raw)
                }
                "0146" -> String.format(Locale.US, "4146%02X", (current.ambientAirTemp + 40).coerceIn(0, 255))
                "0149" -> encodePercentResponse("0149", current.acceleratorPedalPercent)
                "03" -> encodeMockDtcResponse("43", synchronized(dtcLock) { simulatedConfirmedCodes.toList() })
                "07" -> encodeMockDtcResponse("47", synchronized(dtcLock) { simulatedPendingCodes.toList() })
                "0A" -> encodeMockDtcResponse("4A", synchronized(dtcLock) { simulatedPermanentCodes.toList() })
                "04" -> {
                    synchronized(dtcLock) {
                        simulatedConfirmedCodes.clear()
                        simulatedPendingCodes.clear()
                        simulatedPermanentCodes.clear()
                        simulatedFreezeFrame = null
                    }
                    "44"
                }
                "0202", "020200" -> {
                    val code = synchronized(dtcLock) { simulatedFreezeFrame?.causingDtcCode }
                    val hex = code?.let(ObdDtcParser::encodeDtcToHex)
                    if (hex != null) "420200$hex" else "NO DATA"
                }
                "0204", "020400" -> encodeMockFreezeByte("04", synchronized(dtcLock) { simulatedFreezeFrame?.engineLoadPercent?.let { (it * 255f / 100f).roundToInt() } })
                "0205", "020500" -> encodeMockFreezeByte("05", synchronized(dtcLock) { simulatedFreezeFrame?.coolantTempC?.plus(40) })
                "0206", "020600" -> encodeMockFreezeByte("06", synchronized(dtcLock) { simulatedFreezeFrame?.stftPercent?.let { ((it * 128f / 100f) + 128f).roundToInt() } })
                "0207", "020700" -> encodeMockFreezeByte("07", synchronized(dtcLock) { simulatedFreezeFrame?.ltftPercent?.let { ((it * 128f / 100f) + 128f).roundToInt() } })
                "020C", "020C00" -> encodeMockFreezeWord("0C", synchronized(dtcLock) { simulatedFreezeFrame?.rpm?.times(4) })
                "020D", "020D00" -> encodeMockFreezeByte("0D", synchronized(dtcLock) { simulatedFreezeFrame?.speedKmh })
                "0210", "021000" -> encodeMockFreezeWord("10", synchronized(dtcLock) { simulatedFreezeFrame?.mafGramsPerSec?.times(100f)?.roundToInt() })
                "0211", "021100" -> encodeMockFreezeByte("11", synchronized(dtcLock) { simulatedFreezeFrame?.throttlePositionPercent?.let { (it * 255f / 100f).roundToInt() } })
                else -> when {
                    normalized.startsWith("ATSH") -> "OK"
                    normalized.startsWith("22") && normalized.length >= 6 -> {
                        val subPid = normalized.substring(2, 6)
                        val simTempC = (current.coolantTemp - 6 + (sin(cycleTimeSec * 0.4f) * 2f).roundToInt()).coerceIn(30, 125)
                        val rawWord = ((simTempC + 40) * 16).coerceIn(0, 0xFFFF)
                        String.format(Locale.US, "62%s%04X", subPid, rawWord)
                    }
                    normalized.startsWith("21") && normalized.length >= 4 -> {
                        val subPid = normalized.substring(2, 4)
                        val simVal = ((current.coolantTemp + 35) * 256).coerceIn(0, 0xFFFF)
                        String.format(Locale.US, "61%s%04X", subPid, simVal)
                    }
                    else -> "?"
                }
            }
            Result.success(response)
        }

    override fun release() {
        simulationJob?.cancel()
        simulationJob = null
        scope.cancel()
    }

    private fun resetSimulationState() {
        cycleTimeSec = 0f
        smoothedSpeed = 0f
        smoothedRpm = 760f
        coolantTempC = 74f
        ltftPercent = 1.6f
        sessionRunTimeSec = 145f
        fuelLevelPct = 68.4f
        perfRunActive = false
        perfRunElapsedSec = 0f
        highSpeedPerformanceMode = false
    }

    private fun sampleTelemetry(deltaSec: Float): VehicleTelemetry {
        cycleTimeSec = (cycleTimeSec + deltaSec) % CYCLE_DURATION_SEC
        sessionRunTimeSec += deltaSec
        fuelLevelPct = (fuelLevelPct - deltaSec * 0.002f).coerceAtLeast(15f)

        val previousSpeed = smoothedSpeed
        val isPerformanceRun = perfRunActive
        if (isPerformanceRun) {
            smoothedSpeed = samplePerformanceRunSpeed(deltaSec)
        } else {
            val targetSpeed = targetSpeedForTime(cycleTimeSec)
            val speedAlpha = (deltaSec * 1.4f).coerceIn(0.05f, 0.35f)
            smoothedSpeed += (targetSpeed - smoothedSpeed) * speedAlpha
        }
        val speedInt = smoothedSpeed.roundToInt().coerceIn(0, 240)

        val acceleration = if (deltaSec > 0f) (smoothedSpeed - previousSpeed) / deltaSec else 0f
        val isCoasting = acceleration < -1.8f && smoothedSpeed > 18f

        // Couple RPM smoothly with simulated automatic transmission gears
        val targetRpm = if (isPerformanceRun && acceleration > 1.5f) {
            computePerformanceLaunchRpm(smoothedSpeed)
        } else {
            computeTargetRpm(smoothedSpeed, acceleration)
        }
        val rpmAlpha = if (isPerformanceRun) {
            (deltaSec * 9f).coerceIn(0.25f, 0.75f)
        } else {
            (deltaSec * 3.0f).coerceIn(0.10f, 0.45f)
        }
        smoothedRpm += (targetRpm - smoothedRpm) * rpmAlpha
        val idleRipple = (sin(cycleTimeSec * 3.1f) * 14f)
        val rpmInt = (smoothedRpm + idleRipple).roundToInt().coerceIn(680, 6500)

        // Smooth thermal warm-up toward 90 °C thermostat plateau
        val targetCoolant = 90f + (sin(cycleTimeSec * 0.14f) * 1.8f)
        coolantTempC += (targetCoolant - coolantTempC) * (deltaSec * 0.06f).coerceIn(0.005f, 0.05f)
        val coolantInt = coolantTempC.roundToInt().coerceIn(20, 120)

        // MAF correlates with RPM, throttle acceleration demand, and DFCO coasting
        val baseMaf = 2.6f + (rpmInt / 1000f) * 3.8f
        val loadFactor = when {
            isCoasting -> 0.52f
            acceleration > 1.2f -> 1.45f + (acceleration * 0.06f).coerceAtMost(0.45f)
            smoothedSpeed > 80f -> 1.18f
            else -> 1.0f
        }
        val maf = FuelEconomyCalculator.roundToTwoDecimals(
            (baseMaf * loadFactor + sin(cycleTimeSec * 1.7f) * 0.25f).coerceIn(1.8f, 85f)
        )

        // Closed-loop O2 fuel trims oscillate smoothly
        val stft = FuelEconomyCalculator.roundToSingleDecimal(
            when {
                isCoasting -> -1.4f + sin(cycleTimeSec * 0.9f) * 0.6f
                acceleration > 1.5f -> 2.4f + sin(cycleTimeSec * 1.5f) * 1.1f
                else -> sin(cycleTimeSec * 0.75f) * 2.6f + cos(cycleTimeSec * 0.3f) * 0.7f
            }.coerceIn(-12f, 12f)
        )

        ltftPercent = (ltftPercent + sin(cycleTimeSec * 0.08f) * 0.01f).coerceIn(0.8f, 3.2f)
        val ltft = FuelEconomyCalculator.roundToSingleDecimal(ltftPercent)

        // Alternator keeps battery between 13.8V and 14.3V while engine runs
        val voltage = FuelEconomyCalculator.roundToSingleDecimal(
            (13.85f + ((rpmInt - 700f) / 4000f) * 0.38f + sin(cycleTimeSec * 1.1f) * 0.04f)
                .coerceIn(13.6f, 14.4f)
        )
        val ecuVoltage = FuelEconomyCalculator.roundToSingleDecimal((voltage - 0.1f).coerceIn(13.4f, 14.3f))

        // Coupled extended PIDs
        val pedalPct = FuelEconomyCalculator.roundToSingleDecimal(
            when {
                isCoasting -> 0f
                speedInt < 2 -> 0f
                acceleration > 1.2f -> (28f + acceleration * 8f).coerceIn(12f, 76f)
                else -> (14f + smoothedSpeed * 0.22f + sin(cycleTimeSec * 0.8f) * 2f).coerceIn(8f, 65f)
            }
        )
        val tps = FuelEconomyCalculator.roundToSingleDecimal(
            (11.5f + pedalPct * 0.82f + sin(cycleTimeSec * 1.4f) * 0.6f).coerceIn(10f, 88f)
        )
        val engineLoad = FuelEconomyCalculator.roundToSingleDecimal(
            when {
                isCoasting -> 14f
                else -> (18f + (tps * 0.68f) + (acceleration.coerceAtLeast(0f) * 4.5f)).coerceIn(15f, 94f)
            }
        )
        val absLoad = FuelEconomyCalculator.roundToSingleDecimal((engineLoad * 1.12f).coerceIn(14f, 115f))
        val mapKpa = when {
            isCoasting -> 24
            else -> (29f + engineLoad * 0.68f).roundToInt().coerceIn(24, 102)
        }
        val baroKpa = 99
        val timingAdv = FuelEconomyCalculator.roundToSingleDecimal(
            when {
                isCoasting -> 10.5f
                speedInt < 2 -> 12.5f + sin(cycleTimeSec * 1.8f) * 1.5f
                else -> (16f + (rpmInt / 1000f) * 5.2f - (engineLoad * 0.12f)).coerceIn(6f, 38f)
            }
        )
        val ambientTemp = 28
        val intakeAirTemp = (ambientTemp + 8 + ((120 - speedInt) * 0.06f)).roundToInt().coerceIn(30, 56)
        val catalystTemp = FuelEconomyCalculator.roundToSingleDecimal(
            (410f + (rpmInt / 1000f) * 75f + (engineLoad * 1.6f)).coerceIn(380f, 790f)
        )
        val fuelPressureKpa = (375f + (engineLoad * 0.45f) + sin(cycleTimeSec * 2.1f) * 3f).roundToInt()
        val fuelRailPressureKpa = FuelEconomyCalculator.roundToSingleDecimal(365f + engineLoad * 0.55f)
        val fuelRailGaugeKpa = (3800f + engineLoad * 42f).roundToInt()
        val o2B1S1 = FuelEconomyCalculator.roundToTwoDecimals(
            (0.45f + sin(cycleTimeSec * 4.2f) * 0.36f).coerceIn(0.08f, 0.88f)
        )
        val o2B1S2 = FuelEconomyCalculator.roundToTwoDecimals(
            (0.66f + sin(cycleTimeSec * 0.6f) * 0.05f).coerceIn(0.55f, 0.78f)
        )
        val stftBank2 = FuelEconomyCalculator.roundToSingleDecimal((stft * 0.92f + 0.3f).coerceIn(-12f, 12f))
        val ltftBank2 = FuelEconomyCalculator.roundToSingleDecimal((ltft * 0.95f - 0.2f).coerceIn(0.4f, 3.6f))
        val commandedAfr = FuelEconomyCalculator.roundToTwoDecimals(
            when {
                isCoasting -> 17.5f
                engineLoad > 72f -> 12.9f
                else -> 14.68f + sin(cycleTimeSec * 1.2f) * 0.08f
            }
        )

        val fuelEconomy = FuelEconomyCalculator.calculateKmPerLiter(speedInt, maf)

        return VehicleTelemetry(
            rpm = rpmInt,
            speed = speedInt,
            coolantTemp = coolantInt,
            stft = stft,
            ltft = ltft,
            maf = maf,
            batteryVoltage = voltage,
            fuelEconomy = fuelEconomy,
            throttlePosition = tps,
            engineLoad = engineLoad,
            intakeAirTemp = intakeAirTemp,
            timingAdvance = timingAdv,
            mapPressureKpa = mapKpa,
            barometricPressureKpa = baroKpa,
            fuelPressureKpa = fuelPressureKpa,
            fuelRailPressureKpa = fuelRailPressureKpa,
            fuelRailGaugePressureKpa = fuelRailGaugeKpa,
            o2Bank1Sensor1Voltage = o2B1S1,
            o2Bank1Sensor2Voltage = o2B1S2,
            stftBank2 = stftBank2,
            ltftBank2 = ltftBank2,
            catalystTemp = catalystTemp,
            ambientAirTemp = ambientTemp,
            fuelLevelPercent = FuelEconomyCalculator.roundToSingleDecimal(fuelLevelPct),
            commandedAfr = commandedAfr,
            acceleratorPedalPercent = pedalPct,
            controlModuleVoltage = ecuVoltage,
            engineRunTimeSeconds = sessionRunTimeSec.roundToInt(),
            distanceWithMilKm = 0,
            distanceSinceClearKm = 1248,
            absoluteLoadPercent = absLoad,
            customPidValues = computeMockCustomPidValues(coolantTemp = coolantTempC.roundToInt(), tSec = cycleTimeSec),
            timestampMillis = clockMillis(),
            responsePingMs = (14 + ((sin(cycleTimeSec * 2.3f) + 1f) * 4f).roundToInt()).coerceIn(9, 28)
        )
    }

    private fun computeMockCustomPidValues(coolantTemp: Int, tSec: Float): Map<String, Float> {
        val activePids = customPids
        if (activePids.isEmpty()) return emptyMap()
        return buildMap(activePids.size) {
            activePids.forEachIndexed { idx, pid ->
                val cmd = pid.normalizedCommandHex
                val simBytes = when {
                    cmd == "015C" -> listOf((coolantTemp + 48).coerceIn(0, 255))
                    cmd == "010E" -> listOf((((14f + sin(tSec) * 4f) + 64f) * 2f).roundToInt().coerceIn(0, 255))
                    else -> {
                        val baseRaw = ((coolantTemp - 6 + idx * 3 + 40) * 16 + (sin(tSec + idx) * 24).roundToInt())
                            .coerceIn(0, 0xFFFF)
                        listOf((baseRaw shr 8) and 0xFF, baseRaw and 0xFF)
                    }
                }
                PidFormulaEvaluator.evaluate(pid.formula, simBytes)?.let { value ->
                    put(pid.sensorId, FuelEconomyCalculator.roundToSingleDecimal(value))
                }
            }
        }
    }

    private fun targetSpeedForTime(t: Float): Float = when {
        t < 8f -> 0f // Idle
        t < 20f -> cosineInterpolate(0f, 58f, (t - 8f) / 12f) // City acceleration
        t < 34f -> 56f + sin((t - 20f) * 0.45f) * 7f // Urban cruise
        t < 50f -> cosineInterpolate(56f, 114f, (t - 34f) / 16f) // Highway merge
        t < 66f -> 112f + sin((t - 50f) * 0.35f) * 4f // Highway steady cruise
        t < 80f -> cosineInterpolate(112f, 0f, (t - 66f) / 14f) // Deceleration / coasting
        else -> 0f // Traffic stop idle
    }

    private fun computeTargetRpm(speedKmh: Float, acceleration: Float): Float {
        if (speedKmh < 2f) return 750f + (acceleration.coerceAtLeast(0f) * 180f)

        val gearRatioFactor = when {
            speedKmh < 22f -> 78f // 1st gear
            speedKmh < 44f -> 49f // 2nd gear
            speedKmh < 72f -> 34f // 3rd gear
            speedKmh < 98f -> 25f // 4th gear
            else -> 20.5f // 5th overdrive cruise
        }
        val baseDriveRpm = 900f + (speedKmh * gearRatioFactor)
        val throttleLoadBoost = when {
            acceleration > 0.8f -> (acceleration * 190f).coerceAtMost(750f)
            acceleration < -1.5f -> -220f
            else -> 0f
        }
        return if (sportPollingMode && acceleration > 0.45f) {
            (baseDriveRpm * 1.42f + throttleLoadBoost).coerceIn(1100f, 6150f)
        } else {
            (baseDriveRpm + throttleLoadBoost).coerceIn(760f, 4400f)
        }
    }

    private fun cosineInterpolate(start: Float, end: Float, fraction: Float): Float {
        val clamped = fraction.coerceIn(0f, 1f)
        val mu = (1f - cos(clamped * PI.toFloat())) / 2f
        return start + (end - start) * mu
    }

    private fun samplePerformanceRunSpeed(deltaSec: Float): Float = synchronized(perfLock) {
        perfRunElapsedSec += deltaSec
        val t = perfRunElapsedSec
        val holdZeroEnd = 0.30f
        val accelEnd = 13.80f // 0 -> 165 km/h over 13.5s (~422m distance, covers 0-160 and 0-402m)
        val peakHoldEnd = accelEnd + 0.50f
        val brakeEnd = peakHoldEnd + 3.70f
        val tailHoldEnd = brakeEnd + 0.80f

        return when {
            t < holdZeroEnd -> 0f
            t < accelEnd -> {
                val p = ((t - holdZeroEnd) / (accelEnd - holdZeroEnd)).coerceIn(0f, 1f)
                val curved = 1f - (1f - p).pow(2.15f)
                (curved * 165f).coerceIn(0f, 166f)
            }
            t < peakHoldEnd -> 165f
            t < brakeEnd -> {
                val p = ((t - peakHoldEnd) / (brakeEnd - peakHoldEnd)).coerceIn(0f, 1f)
                cosineInterpolate(165f, 0f, p)
            }
            t < tailHoldEnd -> 0f
            else -> {
                perfRunActive = false
                cycleTimeSec = 0f
                0f
            }
        }
    }

    private fun computePerformanceLaunchRpm(speedKmh: Float): Float = when {
        speedKmh < 3f -> 2300f
        speedKmh < 48f -> 3000f + (speedKmh / 48f) * 3200f
        speedKmh < 92f -> 4200f + ((speedKmh - 48f) / 44f) * 2000f
        speedKmh < 134f -> 4600f + ((speedKmh - 92f) / 42f) * 1650f
        else -> 5000f + ((speedKmh - 134f) / 36f) * 1250f
    }.coerceIn(900f, 6450f)

    private fun encodeMockDtcResponse(serviceHex: String, codes: List<String>): String {
        if (codes.isEmpty()) return "${serviceHex}00"
        val encoded = codes.mapNotNull(ObdDtcParser::encodeDtcToHex)
        return buildString {
            append(serviceHex)
            append(String.format(Locale.US, "%02X", encoded.size))
            encoded.forEach(::append)
        }
    }

    private fun encodeMockFreezeByte(pidHex: String, byteVal: Int?): String {
        val v = byteVal ?: return "NO DATA"
        return String.format(Locale.US, "42%s00%02X", pidHex, v.coerceIn(0, 255))
    }

    private fun encodeMockFreezeWord(pidHex: String, wordVal: Int?): String {
        val v = wordVal ?: return "NO DATA"
        return String.format(Locale.US, "42%s00%04X", pidHex, v.coerceIn(0, 0xFFFF))
    }

    private fun encodeTrimResponse(pidCommand: String, percent: Float): String {
        val byteA = ((percent * 128f / 100f) + 128f).roundToInt().coerceIn(0, 255)
        val pidByte = pidCommand.takeLast(2)
        return String.format(Locale.US, "41%s%02X", pidByte, byteA)
    }

    private fun encodePercentResponse(pidCommand: String, percent: Float): String {
        val byteA = (percent * 255f / 100f).roundToInt().coerceIn(0, 255)
        val pidByte = pidCommand.takeLast(2)
        return String.format(Locale.US, "41%s%02X", pidByte, byteA)
    }

    companion object {
        const val DEFAULT_SIMULATION_INTERVAL_MS = 200L
        private const val SPORT_SIMULATION_INTERVAL_MS = 80L
        private const val HIGH_SPEED_SIMULATION_INTERVAL_MS = 40L
        private const val CYCLE_DURATION_SEC = 90f

        val MOCK_DEVICES = listOf(
            ObdDevice(
                name = "Vgate vLinker FS (Mock)",
                address = "00:1D:A5:68:98:8B",
                isPaired = true,
                rssi = -42,
                isLikelyObdAdapter = true,
                deviceType = ObdDeviceType.DUAL
            ),
            ObdDevice(
                name = "ELM327 OBD-II v1.5 (Mock)",
                address = "66:1E:22:09:4A:10",
                isPaired = false,
                rssi = -58,
                isLikelyObdAdapter = true,
                deviceType = ObdDeviceType.CLASSIC
            )
        )
    }
}
