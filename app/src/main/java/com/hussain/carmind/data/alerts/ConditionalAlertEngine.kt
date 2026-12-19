package com.hussain.carmind.data.alerts

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.audio.AlertTonePlayer
import com.hussain.carmind.data.audio.CriticalVoiceAlertManager
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.domain.alerts.ActiveConditionalAlert
import com.hussain.carmind.domain.alerts.AlertComparisonOp
import com.hussain.carmind.domain.alerts.ConditionalAlertCondition
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.state.DerivedTelemetryMetrics
import com.hussain.carmind.ui.state.SensorCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Dual-condition live telemetry alert evaluator supporting sustained duration timers,
 * per-rule cooldowns, Sport Mode eco-alert suppression, visual banners, alarm tones,
 * and Arabic TTS spoken alerts.
 */
class ConditionalAlertEngine(
    private val alertTonePlayer: AlertTonePlayer,
    private val criticalVoiceAlertManager: CriticalVoiceAlertManager,
    dispatcherProvider: DispatcherProvider,
    private val clockMillis: () -> Long = System::currentTimeMillis
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.default)
    private val lock = Any()

    private data class RuleRuntimeTracker(
        var trueSinceMs: Long = 0L,
        var lastTriggeredMs: Long = 0L
    )

    private val trackers = HashMap<String, RuleRuntimeTracker>()
    private var bannerAutoClearJob: Job? = null

    private val _activeAlertBanner = MutableStateFlow<ActiveConditionalAlert?>(null)
    val activeAlertBanner: StateFlow<ActiveConditionalAlert?> = _activeAlertBanner.asStateFlow()

    @Volatile
    private var sportModeActive: Boolean = false

    @Volatile
    private var alertsMuted: Boolean = false

    fun setSportModeActive(active: Boolean) {
        sportModeActive = active
    }

    fun setAlertsMuted(muted: Boolean) {
        alertsMuted = muted
    }

    fun dismissBanner() {
        bannerAutoClearJob?.cancel()
        bannerAutoClearJob = null
        _activeAlertBanner.value = null
    }

    fun evaluate(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences,
        isConnected: Boolean,
        unsupportedSensorIds: Set<String>
    ) {
        if (!isConnected) {
            synchronized(lock) {
                trackers.values.forEach { it.trueSinceMs = 0L }
            }
            return
        }

        val nowMs = clockMillis()
        val rawValues = SensorCatalog.extractRawValues(telemetry, derived)
        var triggeredRule: ConditionalAlertRule? = null
        var triggeredDetail = ""

        synchronized(lock) {
            val rules = preferences.conditionalAlertRules
            val activeIds = rules.map { it.id }.toSet()
            trackers.keys.retainAll(activeIds)

            for (rule in rules) {
                val tracker = trackers.getOrPut(rule.id) { RuleRuntimeTracker() }
                if (!rule.enabled) {
                    tracker.trueSinceMs = 0L
                    continue
                }
                if (sportModeActive && isSuppressedInSportMode(rule)) {
                    tracker.trueSinceMs = 0L
                    continue
                }

                val c1Ok = evaluateCondition(rule.condition1, rawValues, unsupportedSensorIds)
                val c2Ok = evaluateCondition(rule.condition2, rawValues, unsupportedSensorIds)

                if (c1Ok && c2Ok) {
                    if (tracker.trueSinceMs == 0L) {
                        tracker.trueSinceMs = nowMs
                    }
                    val sustainedMs = rule.durationSeconds.coerceAtLeast(0) * 1000L
                    val cooldownMs = rule.cooldownSeconds.coerceAtLeast(5) * 1000L
                    val durationMet = (nowMs - tracker.trueSinceMs) >= sustainedMs
                    val cooldownMet = tracker.lastTriggeredMs == 0L || (nowMs - tracker.lastTriggeredMs) >= cooldownMs

                    if (durationMet && cooldownMet && triggeredRule == null) {
                        tracker.lastTriggeredMs = nowMs
                        triggeredRule = rule
                        triggeredDetail = formatAlertDetail(rule, rawValues)
                    }
                } else {
                    tracker.trueSinceMs = 0L
                }
            }
        }

        val hit = triggeredRule ?: return
        val banner = ActiveConditionalAlert(
            ruleId = hit.id,
            titleArabic = hit.nameArabic,
            detailArabic = triggeredDetail,
            triggeredAtMs = nowMs
        )
        _activeAlertBanner.value = banner
        bannerAutoClearJob?.cancel()
        bannerAutoClearJob = scope.launch {
            delay(BANNER_AUTO_DISMISS_MS)
            val current = _activeAlertBanner.value
            if (current != null && current.triggeredAtMs == nowMs) {
                _activeAlertBanner.value = null
            }
        }

        if (!alertsMuted) {
            if (hit.deliveryMode.hasTone) {
                alertTonePlayer.playTone(AlertToneType.DOUBLE_ALERT)
            }
            if (hit.deliveryMode.hasVoice && preferences.voiceAlertsEnabled) {
                criticalVoiceAlertManager.speakAlertMessage("تنبيه ذكي: ${hit.nameArabic}")
            }
        }
    }

    private fun isSuppressedInSportMode(rule: ConditionalAlertRule): Boolean {
        if (rule.suppressInSportMode) return true
        val ecoSensors = setOf(
            SensorCatalog.ID_FUEL_ECONOMY,
            SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY,
            SensorCatalog.ID_FUEL_CONSUMPTION,
            SensorCatalog.ID_FUEL_FLOW,
            SensorCatalog.ID_FUEL_COST_HOUR
        )
        return rule.condition1.sensorId in ecoSensors || rule.condition2.sensorId in ecoSensors
    }

    private fun evaluateCondition(
        condition: ConditionalAlertCondition,
        rawValues: Map<String, Float>,
        unsupportedSensorIds: Set<String>
    ): Boolean {
        if (condition.sensorId in unsupportedSensorIds) return false
        val actual = rawValues[condition.sensorId] ?: return false
        if (!actual.isFinite()) return false

        // Guard uninitialized zero readings on critical sensors before ECU responds
        if (condition.sensorId == SensorCatalog.ID_COOLANT && actual <= 0f) return false
        if ((condition.sensorId == SensorCatalog.ID_BATTERY ||
                condition.sensorId == SensorCatalog.ID_CONTROL_MODULE_VOLTAGE) &&
            actual < 4.0f
        ) {
            return false
        }

        return condition.operator.evaluate(actual, condition.threshold)
    }

    private fun formatAlertDetail(
        rule: ConditionalAlertRule,
        rawValues: Map<String, Float>
    ): String {
        val m1 = SensorCatalog.findMetadata(rule.condition1.sensorId)
        val m2 = SensorCatalog.findMetadata(rule.condition2.sensorId)
        val v1 = rawValues[rule.condition1.sensorId] ?: 0f
        val v2 = rawValues[rule.condition2.sensorId] ?: 0f
        val t1 = m1?.dashboardTitleArabic ?: rule.condition1.sensorId
        val t2 = m2?.dashboardTitleArabic ?: rule.condition2.sensorId
        val s1 = SensorCatalog.formatCalibratedValue(
            value = v1,
            decimalPlaces = m1?.defaultDecimals ?: 1,
            signed = m1?.supportsSignedDisplay == true
        )
        val s2 = SensorCatalog.formatCalibratedValue(
            value = v2,
            decimalPlaces = m2?.defaultDecimals ?: 1,
            signed = m2?.supportsSignedDisplay == true
        )
        val u1 = m1?.defaultUnit.orEmpty()
        val u2 = m2?.defaultUnit.orEmpty()
        return "$t1: ${CarBidi.isolateLtr("$s1 $u1".trim())} • $t2: ${CarBidi.isolateLtr("$s2 $u2".trim())}"
    }

    fun release() {
        bannerAutoClearJob?.cancel()
        scope.cancel()
    }

    companion object {
        private const val BANNER_AUTO_DISMISS_MS = 8_000L
    }
}
