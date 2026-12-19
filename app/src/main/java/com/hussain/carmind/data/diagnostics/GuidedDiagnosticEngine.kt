package com.hussain.carmind.data.diagnostics

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.obd.ObdPidParser
import com.hussain.carmind.domain.diagnostics.GuidedTestLiveProgress
import com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestStatus
import com.hussain.carmind.domain.diagnostics.GuidedTestType
import com.hussain.carmind.domain.diagnostics.ObdReadinessMonitors
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.ui.common.CarBidi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Timed interactive step-by-step live OBD-II diagnostic lab runner covering 5 core vehicle systems.
 * Supports real Bluetooth adapters as well as `MockObdEngine` home simulation.
 */
class GuidedDiagnosticEngine(
    private val dispatcherProvider: DispatcherProvider
) {

    private data class PhaseSpec(
        val instructionArabic: String,
        val tipArabic: String,
        val durationSeconds: Int
    )

    /**
     * Executes [testType] using live telemetry from [engine], emitting step countdown progress
     * every 250ms via [onProgress] and returning a persistable [GuidedTestResultRecord].
     */
    suspend fun runTest(
        vehicleId: Long,
        testType: GuidedTestType,
        engine: ObdEngine,
        onProgress: (GuidedTestLiveProgress) -> Unit
    ): GuidedTestResultRecord = withContext(dispatcherProvider.io) {
        val phases = phasesFor(testType)
        val totalDuration = phases.sumOf { it.durationSeconds }.coerceAtLeast(1)
        val phaseSamples = phases.map { ArrayList<VehicleTelemetry>(45) }

        var pid01Readiness: ObdReadinessMonitors? = null
        if (testType == GuidedTestType.O2_CATALYST_EVAP) {
            val raw0101 = runCatching { engine.sendRawCommand("0101").getOrNull().orEmpty() }.getOrDefault("")
            pid01Readiness = decodeMode01Pid01Readiness(raw0101)
        }

        var elapsedTotalMs = 0L
        val totalMs = totalDuration * 1000L

        phases.forEachIndexed { idx, phase ->
            val phaseMs = phase.durationSeconds * 1000L
            val stepStart = System.currentTimeMillis()
            while (true) {
                val now = System.currentTimeMillis()
                val inPhaseMs = now - stepStart
                if (inPhaseMs >= phaseMs) break

                val snap = engine.telemetry.value
                phaseSamples[idx].add(snap)

                val remainingSec = ((phaseMs - inPhaseMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                val overallFrac = ((elapsedTotalMs + inPhaseMs).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

                onProgress(
                    GuidedTestLiveProgress(
                        testType = testType,
                        isRunning = true,
                        currentStepIndex = idx,
                        totalSteps = phases.size,
                        stepInstructionArabic = phase.instructionArabic,
                        stepTipArabic = phase.tipArabic,
                        secondsRemainingInStep = remainingSec,
                        overallProgress = overallFrac,
                        liveReadings = liveReadingsFor(testType, snap)
                    )
                )
                delay(250L)
            }
            elapsedTotalMs += phaseMs
        }

        evaluateTest(
            vehicleId = vehicleId,
            testType = testType,
            phaseSamples = phaseSamples,
            readiness = pid01Readiness
        )
    }

    private fun phasesFor(type: GuidedTestType): List<PhaseSpec> = when (type) {
        GuidedTestType.ALTERNATOR_CHARGING -> listOf(
            PhaseSpec(
                instructionArabic = "الخطوة 1: قياس الجهد بدون حمل",
                tipArabic = "اترك المحرك في وضع الوقوف وأطفئ المكيف والأنوار لمدة 10 ثوانٍ.",
                durationSeconds = 10
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 2: تشغيل المكيف والنور العالي",
                tipArabic = "شغّل المكيف بأعلى مروحة والنور العالي لفحص ثبات جهد الدينمو تحت الحمل.",
                durationSeconds = 10
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 3: رفع دوران المحرك إلى 2000 RPM",
                tipArabic = "ادعس برفق لتثبيت المحرك حول 2000 RPM لمدة 10 ثوانٍ لقياس قدرة الشحن.",
                durationSeconds = 10
            )
        )

        GuidedTestType.O2_CATALYST_EVAP -> listOf(
            PhaseSpec(
                instructionArabic = "الخطوة 1: قراءة جاهزية الأنظمة وحساس الأكسجين بالوقوف",
                tipArabic = "أبقِ السيارة شغالة بالوقوف؛ نرصد جاهزية Mode 01 PID 01 وتذبذب الحساس الأمامي والخلفي.",
                durationSeconds = 12
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 2: تثبيت بسيط على 2000 RPM لفحص دبة التلوث",
                tipArabic = "ثبّت الدعسة برفق على 1800–2200 RPM لمقارنة سرعة الأمامي بثبات الخلفي.",
                durationSeconds = 12
            )
        )

        GuidedTestType.VACUUM_LEAK_MAF -> listOf(
            PhaseSpec(
                instructionArabic = "الخطوة 1: قياس الوقوف الكامل (Idle Trim & MAF)",
                tipArabic = "أبقِ السيارة بالوقوف بدون دعس لمدة 12 ثانية لرصد STFT / LTFT وتدفق MAF.",
                durationSeconds = 12
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 2: رفع الـ RPM إلى 2500 للمقارنة",
                tipArabic = "ادعس بثبات حول 2500 RPM؛ انخفاض STFT يدل غالباً على تنسيم هواء بالوقوف.",
                durationSeconds = 12
            )
        )

        GuidedTestType.COOLING_THERMOSTAT_FAN -> listOf(
            PhaseSpec(
                instructionArabic = "الخطوة 1: مراقبة استقرار أو صعود حرارة التبريد",
                tipArabic = "نرصد تدرج حرارة سائل التبريد (°C) ومعدل التغير اللحظي.",
                durationSeconds = 13
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 2: التحقق من عمل المروحة واستقرار البلف",
                tipArabic = "استمر في المراقبة لرصد ثبات الحرارة أو نزولها المنتظم عند عمل المروحة.",
                durationSeconds = 13
            )
        )

        GuidedTestType.IDLE_TPS_STABILITY -> listOf(
            PhaseSpec(
                instructionArabic = "الخطوة 1: قياس ثبات الـ RPM بالوقوف (بدون مكيف)",
                tipArabic = "اترك السيارة في وضع P/N بدون مكيف لقياس تذبذب دورات الخمول.",
                durationSeconds = 10
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 2: ثبات الـ RPM مع المكيف",
                tipArabic = "شغّل المكيف ولاحظ تعويض المحرك وثبات الـ RPM تحت حمل الضاغط.",
                durationSeconds = 7
            ),
            PhaseSpec(
                instructionArabic = "الخطوة 3: فحص استجابة بوابة الثروتل (TPS)",
                tipArabic = "ادعس على البنزين تدريجياً ببطء ثم ارفع رجلك للتحقق من سلاسة TPS.",
                durationSeconds = 7
            )
        )
    }

    private fun liveReadingsFor(type: GuidedTestType, s: VehicleTelemetry): List<Pair<String, String>> = when (type) {
        GuidedTestType.ALTERNATOR_CHARGING -> listOf(
            "الجهد" to CarBidi.isolateLtr("${formatDec(effectiveVoltage(s), 2)} V"),
            "RPM" to CarBidi.isolateLtr("${s.rpm}")
        )
        GuidedTestType.O2_CATALYST_EVAP -> listOf(
            "O2 أمامي" to CarBidi.isolateLtr("${formatDec(s.o2Bank1Sensor1Voltage, 2)} V"),
            "O2 خلفي" to CarBidi.isolateLtr("${formatDec(s.o2Bank1Sensor2Voltage, 2)} V"),
            "حرارة الدبة" to CarBidi.isolateLtr("${s.catalystTemp.toInt()}°C")
        )
        GuidedTestType.VACUUM_LEAK_MAF -> listOf(
            "STFT" to CarBidi.isolateLtr("${formatSigned(s.stft)}%"),
            "LTFT" to CarBidi.isolateLtr("${formatSigned(s.ltft)}%"),
            "MAF" to CarBidi.isolateLtr("${formatDec(s.maf, 1)} g/s")
        )
        GuidedTestType.COOLING_THERMOSTAT_FAN -> listOf(
            "حرارة المحرك" to CarBidi.isolateLtr("${s.coolantTemp}°C"),
            "هواء السحب IAT" to CarBidi.isolateLtr("${s.intakeAirTemp}°C")
        )
        GuidedTestType.IDLE_TPS_STABILITY -> listOf(
            "RPM" to CarBidi.isolateLtr("${s.rpm}"),
            "فتحة الثروتل TPS" to CarBidi.isolateLtr("${formatDec(s.throttlePosition, 1)}%")
        )
    }

    private fun evaluateTest(
        vehicleId: Long,
        testType: GuidedTestType,
        phaseSamples: List<List<VehicleTelemetry>>,
        readiness: ObdReadinessMonitors?
    ): GuidedTestResultRecord {
        val now = System.currentTimeMillis()
        return when (testType) {
            GuidedTestType.ALTERNATOR_CHARGING -> evalAlternator(vehicleId, now, phaseSamples)
            GuidedTestType.O2_CATALYST_EVAP -> evalO2CatalystEvap(vehicleId, now, phaseSamples, readiness)
            GuidedTestType.VACUUM_LEAK_MAF -> evalVacuumMaf(vehicleId, now, phaseSamples)
            GuidedTestType.COOLING_THERMOSTAT_FAN -> evalCooling(vehicleId, now, phaseSamples)
            GuidedTestType.IDLE_TPS_STABILITY -> evalIdleTps(vehicleId, now, phaseSamples)
        }
    }

    private fun evalAlternator(
        vehicleId: Long,
        now: Long,
        phases: List<List<VehicleTelemetry>>
    ): GuidedTestResultRecord {
        val vIdle = phases.getOrNull(0).orEmpty().map { effectiveVoltage(it) }.filter { it > 5f }
        val vLoad = phases.getOrNull(1).orEmpty().map { effectiveVoltage(it) }.filter { it > 5f }
        val v2000 = phases.getOrNull(2).orEmpty().map { effectiveVoltage(it) }.filter { it > 5f }

        val avgIdle = vIdle.averageOr(0f)
        val avgLoad = vLoad.averageOr(avgIdle)
        val avg2000 = v2000.averageOr(avgLoad)
        val minLoad = vLoad.minOrNull() ?: avgLoad

        val dropUnderLoad = avgIdle - avgLoad

        val (status, summary) = when {
            avgIdle <= 5f -> GuidedTestStatus.WATCH to
                "تعذّرت قراءة جهد البطارية بدقة عبر المحول أثناء الفحص."
            minLoad < 12.4f || avg2000 < 13.0f || avg2000 > 15.2f -> GuidedTestStatus.FAIL to
                if (avg2000 > 15.2f) {
                    "شحن زائد في الدينمو (${CarBidi.isolateLtr("${formatDec(avg2000, 2)}V")}) — افحص منظم الشحن فوراً."
                } else {
                    "ضعف واضح في نظام الشحن تحت الحمل (${CarBidi.isolateLtr("${formatDec(minLoad, 2)}V")} تحت الحمل، ${CarBidi.isolateLtr("${formatDec(avg2000, 2)}V")} عند 2000 RPM)."
                }
            dropUnderLoad > 0.65f || avgLoad < 13.2f || avg2000 < 13.6f -> GuidedTestStatus.WATCH to
                "استقرار مقبول مع هبوط ملحوظ تحت الحمل بمقدار ${CarBidi.isolateLtr("${formatDec(dropUnderLoad, 2)}V")} — يُنصح بمراقبة البطارية وفحمات الدينمو."
            else -> GuidedTestStatus.PASS to
                "أداء ممتاز للدينمو والبطارية: شحن مستقر بدون حمل (${CarBidi.isolateLtr("${formatDec(avgIdle, 2)}V")})، وتحت الحمل (${CarBidi.isolateLtr("${formatDec(avgLoad, 2)}V")})، وعند 2000 RPM (${CarBidi.isolateLtr("${formatDec(avg2000, 2)}V")})."
        }

        val metrics = linkedMapOf(
            "بدون حمل" to CarBidi.isolateLtr("${formatDec(avgIdle, 2)} V"),
            "تحت الحمل (مكيف+نور)" to CarBidi.isolateLtr("${formatDec(avgLoad, 2)} V"),
            "شحن 2000 RPM" to CarBidi.isolateLtr("${formatDec(avg2000, 2)} V"),
            "هبوط الحمل" to CarBidi.isolateLtr("${formatDec(max(0f, dropUnderLoad), 2)} V")
        )
        return GuidedTestResultRecord(
            vehicleId = vehicleId,
            testType = GuidedTestType.ALTERNATOR_CHARGING,
            timestampMs = now,
            status = status,
            summaryArabic = summary,
            metricsMap = metrics
        )
    }

    private fun evalO2CatalystEvap(
        vehicleId: Long,
        now: Long,
        phases: List<List<VehicleTelemetry>>,
        readiness: ObdReadinessMonitors?
    ): GuidedTestResultRecord {
        val all = phases.flatten()
        val frontO2 = all.map { it.o2Bank1Sensor1Voltage }.filter { it > 0.01f }
        val rearO2 = all.map { it.o2Bank1Sensor2Voltage }.filter { it > 0.01f }

        val frontMin = frontO2.minOrNull() ?: 0f
        val frontMax = frontO2.maxOrNull() ?: 0f
        val frontSwing = frontMax - frontMin
        val frontSwitches = countCrossings(frontO2, threshold = 0.45f)

        val rearStd = stdDev(rearO2)
        val rearAvg = rearO2.averageOr(0f)

        val catTxt = readiness?.let {
            if (!it.catalystSupported) "غير مفعّل" else if (it.catalystReady) "مكتمل ✅" else "غير مكتمل ⏳"
        } ?: "غير مقروء"
        val o2Txt = readiness?.let {
            if (!it.o2SensorSupported) "غير مفعّل" else if (it.o2SensorReady) "مكتمل ✅" else "غير مكتمل ⏳"
        } ?: "غير مقروء"
        val evapTxt = readiness?.let {
            if (!it.evapSupported) "غير مفعّل" else if (it.evapReady) "مكتمل ✅" else "غير مكتمل ⏳"
        } ?: "غير مقروء"

        val hasLiveO2 = frontO2.isNotEmpty()
        val (status, summary) = when {
            !hasLiveO2 && readiness?.rawSuccess != true -> GuidedTestStatus.WATCH to
                "الحساسات الضيقة (0114/0115) غير مبلّغة أو أن المحرك غير مستعد بعد (قد تستخدم السيارة حساساً عريض النطاق AFR 0124/0134)."
            frontSwitches < 2 && hasLiveO2 -> GuidedTestStatus.FAIL to
                "تذبذب الحساس الأمامي بطيء أو ثابت جداً (تبديلات: $frontSwitches، مدى ${CarBidi.isolateLtr("${formatDec(frontSwing, 2)}V")}) — احتمال ضعف حساس O2 الأمامي أو خليط عالق."
            rearStd > 0.16f && rearO2.isNotEmpty() -> GuidedTestStatus.WATCH to
                "الحساس الخلفي يظهر تذبذباً أعلى من المعتاد (±${CarBidi.isolateLtr("${formatDec(rearStd, 2)}V")}) مقارنة بالثبات المثالي؛ قد يشير لانخفاض كفاءة تخزين دبة التلوث."
            readiness?.rawSuccess == true && (!readiness.catalystReady || !readiness.evapReady) -> GuidedTestStatus.WATCH to
                "استجابة حساسات الأكسجين الحية جيدة، لكن بعض مراقبات Mode 01 PID 01 لم تكمل دورة الفحص الذاتي بعد (الدبة: $catTxt، نظام التبخير: $evapTxt)."
            else -> GuidedTestStatus.PASS to
                "استجابة ممتازة: الحساس الأمامي يتذبذب بنشاط ($frontSwitches تبديل، مدى ${CarBidi.isolateLtr("${formatDec(frontSwing, 2)}V")}) والخلفي مستقر حول ${CarBidi.isolateLtr("${formatDec(rearAvg, 2)}V")} مما يؤكد كفاءة الدبة."
        }

        val metrics = linkedMapOf(
            "تبديلات O2 الأمامي" to "$frontSwitches تبديل",
            "مدى O2 الأمامي" to CarBidi.isolateLtr("${formatDec(frontMin, 2)}–${formatDec(frontMax, 2)} V"),
            "ثبات O2 الخلفي" to CarBidi.isolateLtr("±${formatDec(rearStd, 2)} V (avg ${formatDec(rearAvg, 2)} V)"),
            "جاهزية الدبة (PID 01)" to catTxt,
            "جاهزية حساسات O2" to o2Txt,
            "جاهزية التبخير EVAP" to evapTxt
        )
        return GuidedTestResultRecord(
            vehicleId = vehicleId,
            testType = GuidedTestType.O2_CATALYST_EVAP,
            timestampMs = now,
            status = status,
            summaryArabic = summary,
            metricsMap = metrics
        )
    }

    private fun evalVacuumMaf(
        vehicleId: Long,
        now: Long,
        phases: List<List<VehicleTelemetry>>
    ): GuidedTestResultRecord {
        val idleSamples = phases.getOrNull(0).orEmpty()
        val revSamples = phases.getOrNull(1).orEmpty()

        val idleStft = idleSamples.map { it.stft }.averageOr(0f)
        val idleLtft = idleSamples.map { it.ltft }.averageOr(0f)
        val idleTotalTrim = idleStft + idleLtft
        val idleMaf = idleSamples.map { it.maf }.averageOr(0f)

        val revStft = revSamples.map { it.stft }.averageOr(idleStft)
        val revLtft = revSamples.map { it.ltft }.averageOr(idleLtft)
        val revTotalTrim = revStft + revLtft
        val revMaf = revSamples.map { it.maf }.averageOr(idleMaf)

        val vacuumLeakSignature = idleTotalTrim >= 8.0f && revTotalTrim < idleTotalTrim - 3.5f
        val richMafFaultSignature = abs(revTotalTrim) >= 12.0f || abs(idleTotalTrim) >= 14.0f

        val (status, summary) = when {
            vacuumLeakSignature -> GuidedTestStatus.FAIL to
                "مؤشر قوي على تسريب هواء غير مقاس (Vacuum Leak): إجمالي التصحيح بالوقوف ${CarBidi.isolateLtr("${formatSigned(idleTotalTrim)}%")} وهبط عند 2500 RPM إلى ${CarBidi.isolateLtr("${formatSigned(revTotalTrim)}%")}."
            richMafFaultSignature -> GuidedTestStatus.FAIL to
                "انحراف حاد مستمر في خليط الوقود بالوقوف (${CarBidi.isolateLtr("${formatSigned(idleTotalTrim)}%")}) وعند 2500 RPM (${CarBidi.isolateLtr("${formatSigned(revTotalTrim)}%")}) — راجع حساس MAF أو البخاخات أو ضغط الوقود."
            abs(idleTotalTrim) >= 6.5f || abs(revTotalTrim) >= 6.5f -> GuidedTestStatus.WATCH to
                "تصحيح الوقود يحتاج مراقبة: وقوف ${CarBidi.isolateLtr("${formatSigned(idleTotalTrim)}%")} مقابل ${CarBidi.isolateLtr("${formatSigned(revTotalTrim)}%")} أثناء الدوران."
            else -> GuidedTestStatus.PASS to
                "إحكام السحب وحساس MAF بحالة ممتازة: تصحيح الوقوف ${CarBidi.isolateLtr("${formatSigned(idleTotalTrim)}%")} ومع الدوران ${CarBidi.isolateLtr("${formatSigned(revTotalTrim)}%")}."
        }

        val metrics = linkedMapOf(
            "إجمالي Trim بالوقوف" to CarBidi.isolateLtr("${formatSigned(idleTotalTrim)}%"),
            "إجمالي Trim عند 2500" to CarBidi.isolateLtr("${formatSigned(revTotalTrim)}%"),
            "MAF بالوقوف" to CarBidi.isolateLtr("${formatDec(idleMaf, 1)} g/s"),
            "MAF عند 2500" to CarBidi.isolateLtr("${formatDec(revMaf, 1)} g/s")
        )
        return GuidedTestResultRecord(
            vehicleId = vehicleId,
            testType = GuidedTestType.VACUUM_LEAK_MAF,
            timestampMs = now,
            status = status,
            summaryArabic = summary,
            metricsMap = metrics
        )
    }

    private fun evalCooling(
        vehicleId: Long,
        now: Long,
        phases: List<List<VehicleTelemetry>>
    ): GuidedTestResultRecord {
        val all = phases.flatten()
        val temps = all.map { it.coolantTemp }
        val minT = temps.minOrNull() ?: 0
        val maxT = temps.maxOrNull() ?: 0
        val startT = temps.firstOrNull() ?: 0
        val endT = temps.lastOrNull() ?: 0
        val movingDropDetected = all.any { it.speed >= 40 && it.coolantTemp < 74 }
        val delta = endT - startT

        val (status, summary) = when {
            maxT >= 105 -> GuidedTestStatus.FAIL to
                "ارتفاع مقلق في حرارة التبريد إلى ${CarBidi.isolateLtr("${maxT}°C")} — افحص المراوح ومستوى ماء الرديتر والبلف فوراً."
            movingDropDetected -> GuidedTestStatus.WATCH to
                "لوحظ انخفاض حرارة المحرك تحت 74°C أثناء الحركة — مؤشر محتمل لبلف حرارة عالق مفتوح."
            delta < -5 && maxT >= 94 -> GuidedTestStatus.PASS to
                "استجابة طبيعية وممتازة: ارتفعت الحرارة حتى ${CarBidi.isolateLtr("${maxT}°C")} ثم هبطت بانتظام إلى ${CarBidi.isolateLtr("${endT}°C")} مع عمل المروحة."
            maxT in 82..100 -> GuidedTestStatus.PASS to
                "نظام التبريد مستقر تماماً ضمن النطاق المثالي (${CarBidi.isolateLtr("${minT}°C")} – ${CarBidi.isolateLtr("${maxT}°C")})."
            maxT < 70 -> GuidedTestStatus.WATCH to
                "حرارة المحرك ما زالت دون درجة التشغيل المثالية (${CarBidi.isolateLtr("${maxT}°C")}) — يُفضل إعادة الفحص بعد إحماء المحرك."
            else -> GuidedTestStatus.WATCH to
                "الحرارة وصلت إلى ${CarBidi.isolateLtr("${maxT}°C")} — يُنصح بمراقبة توقيت عمل المراوح تحت الحمل."
        }

        val metrics = linkedMapOf(
            "أدنى حرارة" to CarBidi.isolateLtr("${minT}°C"),
            "أعلى حرارة" to CarBidi.isolateLtr("${maxT}°C"),
            "بداية ⬅️ نهاية" to CarBidi.isolateLtr("${startT}°C ⬅️ ${endT}°C"),
            "التغير الكلي" to CarBidi.isolateLtr("${if (delta >= 0) "+" else ""}${delta}°C")
        )
        return GuidedTestResultRecord(
            vehicleId = vehicleId,
            testType = GuidedTestType.COOLING_THERMOSTAT_FAN,
            timestampMs = now,
            status = status,
            summaryArabic = summary,
            metricsMap = metrics
        )
    }

    private fun evalIdleTps(
        vehicleId: Long,
        now: Long,
        phases: List<List<VehicleTelemetry>>
    ): GuidedTestResultRecord {
        val noAcRpms = phases.getOrNull(0).orEmpty().map { it.rpm.toFloat() }.filter { it > 350f }
        val acRpms = phases.getOrNull(1).orEmpty().map { it.rpm.toFloat() }.filter { it > 350f }
        val tpsSamples = phases.getOrNull(2).orEmpty().map { it.throttlePosition }

        val stdNoAc = stdDev(noAcRpms)
        val stdAc = stdDev(acRpms)
        val avgNoAc = noAcRpms.averageOr(0f).toInt()
        val avgAc = acRpms.averageOr(0f).toInt()

        val tpsMin = tpsSamples.minOrNull() ?: 0f
        val tpsMax = tpsSamples.maxOrNull() ?: 0f
        val maxTpsStepJump = tpsSamples.zipWithNext { a, b -> abs(b - a) }.maxOrNull() ?: 0f

        val (status, summary) = when {
            stdNoAc > 95f || stdAc > 115f -> GuidedTestStatus.FAIL to
                "تذبذب واضح في دورات الوقوف (±${stdNoAc.toInt()} بدون مكيف / ±${stdAc.toInt()} RPM بالمكيف) — افحص بوابة الثروتل وتنظيفها أو تهريب الهواء."
            stdNoAc > 55f || stdAc > 75f || maxTpsStepJump > 28f -> GuidedTestStatus.WATCH to
                "تفاوت بسيط في ثبات الوقوف (±${max(stdNoAc, stdAc).toInt()} RPM) أو قفزة سريعة في حساس TPS (${CarBidi.isolateLtr("${formatDec(maxTpsStepJump, 1)}%")})."
            else -> GuidedTestStatus.PASS to
                "ثبات ممتاز بالوقوف (بدون مكيف ${avgNoAc} ± ${stdNoAc.toInt()} RPM، بالمكيف ${avgAc} ± ${stdAc.toInt()} RPM) واستجابة سلسة لبوابة الثروتل."
        }

        val metrics = linkedMapOf(
            "الوقوف بدون مكيف" to CarBidi.isolateLtr("$avgNoAc ± ${stdNoAc.toInt()} RPM"),
            "الوقوف بالمكيف" to CarBidi.isolateLtr("$avgAc ± ${stdAc.toInt()} RPM"),
            "مدى TPS المسجل" to CarBidi.isolateLtr("${formatDec(tpsMin, 1)}% – ${formatDec(tpsMax, 1)}%"),
            "أكبر قفزة TPS" to CarBidi.isolateLtr("${formatDec(maxTpsStepJump, 1)}%")
        )
        return GuidedTestResultRecord(
            vehicleId = vehicleId,
            testType = GuidedTestType.IDLE_TPS_STABILITY,
            timestampMs = now,
            status = status,
            summaryArabic = summary,
            metricsMap = metrics
        )
    }

    private fun effectiveVoltage(s: VehicleTelemetry): Float =
        when {
            s.batteryVoltage > 5f -> s.batteryVoltage
            s.controlModuleVoltage > 5f -> s.controlModuleVoltage
            else -> 0f
        }

    private fun List<Float>.averageOr(fallback: Float): Float =
        if (isEmpty()) fallback else (sum() / size.toFloat())

    private fun stdDev(values: List<Float>): Float {
        if (values.size < 2) return 0f
        val mean = values.sum() / values.size.toFloat()
        val variance = values.sumOf { (it - mean).toDouble().pow(2.0) } / values.size.toDouble()
        return sqrt(variance).toFloat()
    }

    private fun countCrossings(values: List<Float>, threshold: Float): Int {
        if (values.size < 2) return 0
        var count = 0
        var prevAbove = values[0] >= threshold
        for (i in 1 until values.size) {
            val above = values[i] >= threshold
            if (above != prevAbove) {
                count++
                prevAbove = above
            }
        }
        return count
    }

    private fun formatDec(v: Float, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", v)

    private fun formatSigned(v: Float): String {
        val sign = if (v >= 0f) "+" else "-"
        return String.format(Locale.US, "%s%.1f", sign, abs(v))
    }

    companion object {
        /**
         * Decodes SAE J1979 Mode 01 PID 01 (`41 01 AA BB CC DD`) monitor readiness flags.
         */
        fun decodeMode01Pid01Readiness(rawResponse: String): ObdReadinessMonitors {
            val bytes = ObdPidParser.extractMode01DataBytes(rawResponse, 0x01, minDataBytes = 4)
            if (bytes == null || bytes.size < 4) {
                return ObdReadinessMonitors(
                    milOn = false,
                    dtcCount = 0,
                    catalystSupported = false,
                    catalystReady = false,
                    o2SensorSupported = false,
                    o2SensorReady = false,
                    o2HeaterSupported = false,
                    o2HeaterReady = false,
                    evapSupported = false,
                    evapReady = false,
                    rawSuccess = false
                )
            }
            val a = bytes[0]
            val c = bytes[2]
            val d = bytes[3]

            val milOn = (a and 0x80) != 0
            val dtcCount = a and 0x7F

            // Spark-ignition monitor bit masks (SAE J1979 PID 01 bytes C & D)
            val catSupported = (c and 0x01) != 0
            val catReady = catSupported && ((d and 0x01) == 0)

            val evapSupported = (c and 0x04) != 0
            val evapReady = evapSupported && ((d and 0x04) == 0)

            val o2Supported = (c and 0x20) != 0
            val o2Ready = o2Supported && ((d and 0x20) == 0)

            val o2HeaterSupported = (c and 0x40) != 0
            val o2HeaterReady = o2HeaterSupported && ((d and 0x40) == 0)

            return ObdReadinessMonitors(
                milOn = milOn,
                dtcCount = dtcCount,
                catalystSupported = catSupported,
                catalystReady = catReady,
                o2SensorSupported = o2Supported,
                o2SensorReady = o2Ready,
                o2HeaterSupported = o2HeaterSupported,
                o2HeaterReady = o2HeaterReady,
                evapSupported = evapSupported,
                evapReady = evapReady,
                rawSuccess = true
            )
        }
    }
}
