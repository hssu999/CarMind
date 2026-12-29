package com.hussain.carmind.data.ai

import android.util.Base64
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.domain.ai.AiChatMessage
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.ai.GeminiModelOption
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.trip.TripTimelineAnalyzer
import com.hussain.carmind.domain.vehicle.VehicleProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class GeminiDiagnosticOutput(
    val severity: AiSeverityLevel,
    val reportText: String,
    val modelUsed: String,
    val usedFallback: Boolean = false
)

data class DualConnectionTestResult(
    val fastModelId: String,
    val fastSuccess: Boolean,
    val fastMessage: String,
    val deepModelId: String,
    val deepSuccess: Boolean,
    val deepMessage: String,
    val fastLatencyMs: Long = 0L,
    val deepLatencyMs: Long = 0L
) {
    val anySuccess: Boolean get() = fastSuccess || deepSuccess
    val allSuccess: Boolean get() = fastSuccess && deepSuccess
}

class GeminiApiException(
    val userMessageArabic: String,
    val httpCode: Int? = null,
    val isRetryableNetworkOrQuota: Boolean = false
) : Exception(userMessageArabic)

/**
 * Pure zero-dependency Gemini REST client built on [HttpURLConnection] and `org.json`.
 * All network I/O runs strictly on [DispatcherProvider.io].
 */
class GeminiApiClient(
    private val dispatcherProvider: DispatcherProvider
) {

    suspend fun fetchAvailableModels(apiKey: String): Result<List<GeminiModelOption>> =
        withContext(dispatcherProvider.io) {
            runCatching {
                val cleanKey = apiKey.trim()
                if (cleanKey.isEmpty()) {
                    throw GeminiApiException("يرجى إدخال مفتاح Gemini API وحفظه أولاً.")
                }

                val collected = ArrayList<GeminiModelOption>()
                var pageToken: String? = null
                var pageGuard = 0

                do {
                    pageGuard++
                    val tokenParam = pageToken?.takeIf { it.isNotBlank() }?.let {
                        "&pageToken=${URLEncoder.encode(it, "UTF-8")}"
                    }.orEmpty()
                    val endpoint = "$BASE_URL/models?pageSize=200$tokenParam"
                    val rawBody = executeGet(endpoint, apiKey = cleanKey)
                    val json = JSONObject(rawBody)
                    val arr = json.optJSONArray("models") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenerate = false
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (!supportsGenerate) continue

                        val fullName = obj.optString("name", "")
                        val id = fullName.removePrefix("models/").trim()
                        if (id.isEmpty()) continue
                        if (!id.contains("gemini", ignoreCase = true) &&
                            !id.contains("gemma", ignoreCase = true)
                        ) {
                            continue
                        }
                        if (EXCLUDED_MODEL_SUBSTRINGS.any { id.contains(it, ignoreCase = true) }) {
                            continue
                        }
                        val displayName = obj.optString("displayName", id).ifBlank { id }
                        val desc = obj.optString("description", "").trim()
                        collected.add(
                            GeminiModelOption(
                                id = id,
                                displayName = displayName,
                                description = desc
                            )
                        )
                    }
                    pageToken = json.optString("nextPageToken", "").takeIf { it.isNotBlank() }
                } while (pageToken != null && pageGuard < 4)

                if (collected.isEmpty()) {
                    throw GeminiApiException("لم يتم العثور على موديلات تدعم generateContent لهذا المفتاح.")
                }

                collected.distinctBy { it.id }
                    .sortedWith(
                        compareByDescending<GeminiModelOption> { it.id.contains("gemini", ignoreCase = true) }
                            .thenBy { it.id }
                    )
            }
        }

    suspend fun testConnection(apiKey: String, modelId: String): Result<String> =
        withContext(dispatcherProvider.io) {
            runCatching {
                val cleanKey = apiKey.trim()
                if (cleanKey.isEmpty()) {
                    throw GeminiApiException("أدخل مفتاح Gemini API أولاً لاختبار الاتصال.")
                }
                val cleanModel = normalizeModelId(modelId, CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL)
                val reply = callGenerateContent(
                    apiKey = cleanKey,
                    modelId = cleanModel,
                    systemInstruction = "أجب باختصار شديد باللغة العربية بدون مقدمات.",
                    promptText = "أجب بعبارة قصيرة فقط: الاتصال ناجح وجاهز.",
                    audioBytes = null,
                    maxOutputTokens = TEST_MAX_OUTPUT_TOKENS,
                    readTimeoutMs = 25_000,
                    isConnectionTest = true
                )
                if (reply.isBlank()) "الاتصال ناجح ($cleanModel)" else reply.trim()
            }
        }

    suspend fun testBothModels(
        apiKey: String,
        fastModelId: String,
        deepModelId: String
    ): Result<DualConnectionTestResult> = withContext(dispatcherProvider.io) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw GeminiApiException("أدخل مفتاح Gemini API أولاً لاختبار الاتصال.")
            }
            val cleanFast = normalizeModelId(fastModelId, CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL)
            val cleanDeep = normalizeModelId(deepModelId, CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL)

            val fastStartNs = System.nanoTime()
            val fastResult = testConnection(cleanKey, cleanFast)
            val fastLatencyMs = ((System.nanoTime() - fastStartNs) / 1_000_000L).coerceAtLeast(1L)

            val deepLatencyMs: Long
            val deepResult = if (cleanDeep == cleanFast) {
                deepLatencyMs = fastLatencyMs
                fastResult
            } else {
                delay(450L)
                val deepStartNs = System.nanoTime()
                val res = testConnection(cleanKey, cleanDeep)
                deepLatencyMs = ((System.nanoTime() - deepStartNs) / 1_000_000L).coerceAtLeast(1L)
                res
            }

            DualConnectionTestResult(
                fastModelId = cleanFast,
                fastSuccess = fastResult.isSuccess,
                fastMessage = fastResult.fold(
                    onSuccess = { "متصل بنجاح (${fastLatencyMs} ms): ${it.take(80)}" },
                    onFailure = { err -> err.message ?: "فشل اختبار الموديل السريع." }
                ),
                deepModelId = cleanDeep,
                deepSuccess = deepResult.isSuccess,
                deepMessage = deepResult.fold(
                    onSuccess = { "متصل بنجاح (${deepLatencyMs} ms): ${it.take(80)}" },
                    onFailure = { err -> err.message ?: "فشل اختبار الموديل العميق." }
                ),
                fastLatencyMs = fastLatencyMs,
                deepLatencyMs = deepLatencyMs
            )
        }
    }

    suspend fun analyzeTrip(
        apiKey: String,
        modelId: String,
        trip: TripRecord,
        preferences: CarMindPreferences,
        samples: List<TripSample> = emptyList()
    ): Result<GeminiDiagnosticOutput> = withContext(dispatcherProvider.io) {
        runCatching {
            val cleanModel = normalizeModelId(modelId, CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL)
            val dateStr = formatDate(trip.startTimeMs)
            val timeline = if (samples.isNotEmpty()) TripTimelineAnalyzer.analyze(samples) else null
            val payload = JSONObject().apply {
                put("trip_date", dateStr)
                put("vehicle", trip.vehicleName.ifBlank { preferences.vehicleName })
                put("displacement_l", preferences.engineDisplacementLiters.toDouble())
                put("coolant_critical_c", preferences.coolantAlertThresholdC)
                put("battery_low_v", preferences.batteryLowAlertThresholdV.toDouble())
                put("safe_score", trip.safeScore)
                put("eco_score", trip.ecoScore)
                put("summary", runCatching { JSONObject(trip.aiSummaryJson) }.getOrElse { trip.aiSummaryJson })
                timeline?.let {
                    put(
                        "timeline_context",
                        TripTimelineAnalyzer.buildAiTimelineJson(
                            analysis = it,
                            batteryLowThresholdV = preferences.batteryLowAlertThresholdV
                        )
                    )
                }
            }.toString()

            val prompt = """
                حلّل هذه الرحلة المحددة من بيانات كمبيوتر السيارة (OBD2) التالية.
                افحص بدقة قسم `timeline_context` (إن وجد) بما يشمل `critical_events` و `sampled_curve`:
                اربط أقصى حرارة تبريد وأسوأ STFT/LTFT وتذبذب دوران الخمول بالسرعة و RPM الفعليين، وميّز بصرامة بين هبوط جهد البطارية أثناء التوقف/سلف التشغيل (`RPM <= 500` أو `RPM == 0`) وبين هبوطه أثناء عمل المحرك والقيادة (`RPM > 500`).
                $payload
            """.trimIndent()

            val rawText = callGenerateContent(
                apiKey = apiKey.trim(),
                modelId = cleanModel,
                systemInstruction = buildSystemInstruction(preferences),
                promptText = prompt,
                audioBytes = null,
                maxOutputTokens = REPORT_MAX_OUTPUT_TOKENS,
                readTimeoutMs = 55_000,
                isConnectionTest = false
            )
            parseDiagnosticOutput(rawText = rawText, modelUsed = cleanModel)
        }
    }

    suspend fun analyzeComprehensive(
        apiKey: String,
        modelId: String,
        trips: List<TripRecord>,
        requestedCount: Int,
        preferences: CarMindPreferences
    ): Result<GeminiDiagnosticOutput> = withContext(dispatcherProvider.io) {
        runCatching {
            if (trips.isEmpty()) {
                throw GeminiApiException("لا توجد رحلات محفوظة لإنشاء التقرير الشامل.")
            }
            val cleanModel = normalizeModelId(modelId, CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL)
            val slice = trips.sortedByDescending { it.startTimeMs }.take(requestedCount)

            val allDtcs = slice.flatMap { it.dtcCodes }.distinct()
            val avgCoolant = slice.map { it.avgCoolantC }.average()
            val maxCoolant = slice.maxOf { it.maxCoolantC }
            val avgStft = slice.map { it.avgStft }.average()
            val avgLtft = slice.map { it.avgLtft }.average()
            val maxAbsLtft = slice.maxOf { abs(it.avgLtft) }
            val avgMaf = slice.map { it.avgMafGs }.average()
            val maxIat = slice.maxOf { it.maxIatC }
            val avgEcon = slice.filter { it.avgFuelEconomyKmPerL > 0.5f }.map { it.avgFuelEconomyKmPerL }.let {
                if (it.isEmpty()) 0.0 else it.average()
            }
            val warningCount = slice.count { it.healthStatus == TripHealthStatus.WARNING }
            val watchCount = slice.count { it.healthStatus == TripHealthStatus.WATCH }

            val tripCompactArray = JSONArray()
            slice.reversed().forEach { t ->
                tripCompactArray.put(
                    JSONObject().apply {
                        put("date", formatDate(t.startTimeMs))
                        put("dist_km", round1(t.distanceKm.toDouble()))
                        put("dur_min", (t.durationSeconds / 60))
                        put("idle_pct", if (t.durationSeconds > 0) ((t.idleSeconds * 100f) / t.durationSeconds).roundToInt() else 0)
                        put("eff_kml", round1(t.avgFuelEconomyKmPerL.toDouble()))
                        put("ect_avg", round1(t.avgCoolantC.toDouble()))
                        put("ect_max", t.maxCoolantC)
                        put("iat_max", t.maxIatC)
                        put("stft", round1(t.avgStft.toDouble()))
                        put("ltft", round1(t.avgLtft.toDouble()))
                        put("maf_avg", round1(t.avgMafGs.toDouble()))
                        put("load_avg", round1(t.avgEngineLoad.toDouble()))
                        put("status", t.healthStatus.name)
                        if (t.dtcCodes.isNotEmpty()) {
                            put("dtcs", JSONArray().apply { t.dtcCodes.forEach { put(it) } })
                        }
                    }
                )
            }

            val payload = JSONObject().apply {
                put("trips_analyzed", slice.size)
                put("vehicle", preferences.vehicleName)
                put("displacement_l", preferences.engineDisplacementLiters.toDouble())
                put("coolant_critical_c", preferences.coolantAlertThresholdC)
                put("aggregates", JSONObject().apply {
                    put("avg_coolant_c", round1(avgCoolant))
                    put("max_coolant_c", maxCoolant)
                    put("avg_stft_pct", round1(avgStft))
                    put("avg_ltft_pct", round1(avgLtft))
                    put("max_abs_ltft_pct", round1(maxAbsLtft.toDouble()))
                    put("avg_maf_gs", round1(avgMaf))
                    put("max_iat_c", maxIat)
                    put("avg_economy_kml", round1(avgEcon))
                    put("warning_trips", warningCount)
                    put("watch_trips", watchCount)
                    put("all_dtcs", JSONArray().apply { allDtcs.forEach { put(it) } })
                })
                put("chronological_trips", tripCompactArray)
            }.toString()

            val prompt = """
                أنشئ تقريراً ميكانيكياً شاملاً لصحة السيارة بناءً على آخر ${slice.size} رحلة:
                راقب اتجاه حرارة التبريد، ثبات أو انحراف STFT و LTFT عبر الزمن، كفاءة MAF، وحرارة السحب IAT وأي أكواد أعطال.
                البيانات المضغوطة:
                $payload
            """.trimIndent()

            val rawPair = generateWithFastFallback(
                apiKey = apiKey.trim(),
                primaryModel = cleanModel,
                fallbackFastModel = normalizeModelId(
                    preferences.geminiFastModel,
                    CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL
                ),
                systemInstruction = buildSystemInstruction(preferences),
                promptText = prompt,
                audioBytes = null,
                audioMimeType = "audio/mp4",
                maxOutputTokens = REPORT_MAX_OUTPUT_TOKENS,
                readTimeoutMs = 65_000
            )
            parseDiagnosticOutput(
                rawText = rawPair.first,
                modelUsed = rawPair.second,
                usedFallback = rawPair.second != cleanModel
            )
        }
    }

    suspend fun analyzeEmergency(
        apiKey: String,
        modelId: String,
        capture: EmergencyCaptureRecord,
        audioBytes: ByteArray?,
        preferences: CarMindPreferences
    ): Result<GeminiDiagnosticOutput> = withContext(dispatcherProvider.io) {
        runCatching {
            val cleanModel = normalizeModelId(modelId, CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL)
            val noteText = capture.userNote.trim().ifBlank { "لا توجد ملاحظة مكتوبة — اعتمد على التسجيل الصوتي وقراءات الحساسات." }
            val dtcsStr = if (capture.dtcCodes.isEmpty()) "لا توجد" else capture.dtcCodes.joinToString("، ")

            val prompt = """
                حالة طوارئ فورية أثناء القيادة — المستخدم ضغط «في شي مو طبيعي الحين!»:
                - وقت الالتقاط: ${formatDate(capture.capturedAtMs)}
                - ملاحظة السائق: $noteText
                - أكواد الأعطال المرصودة حالياً: $dtcsStr
                - لقطة آخر 30 ثانية من الحساسات (JSON):
                ${capture.telemetrySnapshotJson}

                ${if (audioBytes != null) "مرفق تسجيل صوتي مباشر من السائق (قد يصف فيه المشكلة باللهجة السعودية أو يسجل صوت المحرك/المشكلة). استمع له جيداً واربطه بقراءات الحساسات." else "لم يُرفق تسجيل صوتي."}
            """.trimIndent()

            val hasAudio = audioBytes != null && audioBytes.isNotEmpty()
            val rawPair = generateWithFastFallback(
                apiKey = apiKey.trim(),
                primaryModel = cleanModel,
                fallbackFastModel = normalizeModelId(
                    preferences.geminiFastModel,
                    CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL
                ),
                systemInstruction = buildSystemInstruction(preferences),
                promptText = prompt,
                audioBytes = audioBytes,
                audioMimeType = "audio/mp4",
                maxOutputTokens = REPORT_MAX_OUTPUT_TOKENS,
                connectTimeoutMs = if (hasAudio) 45_000 else 20_000,
                readTimeoutMs = if (hasAudio) 75_000 else 65_000
            )
            parseDiagnosticOutput(
                rawText = rawPair.first,
                modelUsed = rawPair.second,
                usedFallback = rawPair.second != cleanModel
            )
        }
    }

    private suspend fun generateWithFastFallback(
        apiKey: String,
        primaryModel: String,
        fallbackFastModel: String,
        systemInstruction: String,
        promptText: String,
        audioBytes: ByteArray?,
        audioMimeType: String,
        maxOutputTokens: Int,
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int
    ): Pair<String, String> {
        return try {
            val text = callGenerateContent(
                apiKey = apiKey,
                modelId = primaryModel,
                systemInstruction = systemInstruction,
                promptText = promptText,
                audioBytes = audioBytes,
                audioMimeType = audioMimeType,
                maxOutputTokens = maxOutputTokens,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs,
                isConnectionTest = false
            )
            text to primaryModel
        } catch (err: GeminiApiException) {
            val shouldFallback = (err.httpCode == 429 || err.httpCode == 503) &&
                fallbackFastModel != primaryModel
            if (!shouldFallback) throw err
            delay(800L)
            val fallbackText = callGenerateContent(
                apiKey = apiKey,
                modelId = fallbackFastModel,
                systemInstruction = systemInstruction,
                promptText = promptText,
                audioBytes = audioBytes,
                audioMimeType = audioMimeType,
                maxOutputTokens = maxOutputTokens,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs,
                isConnectionTest = false
            )
            fallbackText to fallbackFastModel
        }
    }

    private fun buildSystemInstruction(preferences: CarMindPreferences): String = """
        أنت مهندس تشخيص سيارات ومحركات محترف (OBD2 / ميكانيكا وكهرباء سيارات).
        بيانات سيارة المستخدم الحالية:
        - السيارة: ${preferences.vehicleName}
        - سعة المحرك: ${String.format(Locale.US, "%.1f", preferences.engineDisplacementLiters)} لتر
        - حد خطر حرارة التبريد المضبوط لهذه السيارة: ${preferences.coolantAlertThresholdC}°C
        - حد خطر انخفاض البطارية: ${String.format(Locale.US, "%.1f", preferences.batteryLowAlertThresholdV)}V

        قواعد الرد الإلزامية:
        1. ابدأ الرد في السطر الأول تماماً بأحد هذه الوسوم فقط لتقييم الخطورة:
           [SEVERITY:LOW] أو [SEVERITY:MEDIUM] أو [SEVERITY:HIGH]
        2. اكتب بالعربية الفصحى الواضحة والمختصرة والعملية (سهلة القراءة للسائق داخل السيارة)، بدون مقدمات أو مجاملات.
        3. نظّم الإجابة في 4 أقسام واضحة بعناوين مختصرة:
           • الملخص السريع: (سطران كحد أقصى)
           • الأسباب المرجحة: (مرتبة من الأرجح للأقل مع الإشارة للقيم الفعلية)
           • خطورة الوضع والتصرف: (هل تستدعي التوقف فوراً وإطفاء المحرك أم متابعة القيادة بحذر؟)
           • خطوات فحص عملية غير مكلفة: (2 إلى 4 فحوصات بسيطة قبل استبدال قطع غالية)
        4. قاعدة صارمة للبطارية والدينمو: ميّز دائماً بين هبوط جهد البطارية أثناء إطفاء المحرك أو سلف التشغيل (`RPM == 0` أو `RPM <= 500`، حيث يُعد الهبوط المؤقت إلى `9.8V–11.8V` طبيعياً بسبب سحب السلف) وبين الهبوط أثناء عمل المحرك والقيادة (`RPM > 500`). لا تُطلق إنذاراً كاذباً بضعف البطارية أو الدينمو إذا حدث الهبوط فقط أثناء التشغيل/السلف وكان جهد التشغيل أثناء القيادة (`RPM > 500`) سليماً (`>= 13.0V`).
    """.trimIndent()

    private fun parseDiagnosticOutput(
        rawText: String,
        modelUsed: String,
        usedFallback: Boolean = false
    ): GeminiDiagnosticOutput {
        val trimmed = rawText.trim()
        val severityRegex = Regex("""\[SEVERITY:(LOW|MEDIUM|HIGH)\]""", RegexOption.IGNORE_CASE)
        val match = severityRegex.find(trimmed)
        val severity = when (match?.groupValues?.getOrNull(1)?.uppercase(Locale.US)) {
            "HIGH" -> AiSeverityLevel.HIGH
            "MEDIUM" -> AiSeverityLevel.MEDIUM
            "LOW" -> AiSeverityLevel.LOW
            else -> inferSeverityFromText(trimmed)
        }
        val cleanText = trimmed.replace(severityRegex, "").trim().ifBlank { trimmed }
        val finalReportText = if (usedFallback) {
            "ملاحظة: تم استخدام الموديل السريع تلقائياً كخطة بديلة بسبب ضغط الخادم المؤقت على الموديل العميق.\n\n$cleanText"
        } else {
            cleanText
        }
        return GeminiDiagnosticOutput(
            severity = severity,
            reportText = finalReportText,
            modelUsed = modelUsed,
            usedFallback = usedFallback
        )
    }

    private fun inferSeverityFromText(text: String): AiSeverityLevel = when {
        text.contains("توقف فوراً") || text.contains("خطر حرج") || text.contains("عالية") ->
            AiSeverityLevel.HIGH
        text.contains("متابعة") || text.contains("متوسطة") || text.contains("فحص قريب") ->
            AiSeverityLevel.MEDIUM
        else -> AiSeverityLevel.LOW
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        promptText: String,
        audioBytes: ByteArray?,
        audioMimeType: String = "audio/mp4",
        maxOutputTokens: Int = REPORT_MAX_OUTPUT_TOKENS,
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int = 55_000,
        isConnectionTest: Boolean = false
    ): String {
        if (apiKey.isBlank()) {
            throw GeminiApiException("لم يتم ضبط مفتاح Gemini API في الإعدادات.")
        }

        val encodedModel = URLEncoder.encode(modelId, "UTF-8")
        val endpoint = "$BASE_URL/models/$encodedModel:generateContent"

        val partsArr = JSONArray().apply {
            put(JSONObject().put("text", promptText))
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject().apply {
                            put("mimeType", audioMimeType)
                            put("data", base64Audio)
                        }
                    )
                )
            }
        }

        return callGenerateContentsArray(
            apiKey = apiKey,
            modelId = modelId,
            systemInstruction = systemInstruction,
            contentsArray = JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", partsArr)
                }
            ),
            maxOutputTokens = maxOutputTokens,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
            isConnectionTest = isConnectionTest
        )
    }

    /**
     * Sends a persistent multi-turn conversation to Gemini while silently injecting the active
     * vehicle profile, latest live telemetry, DTC codes, and optional report context snapshot.
     */
    suspend fun chatMultiTurn(
        apiKey: String,
        preferences: CarMindPreferences,
        activeVehicle: VehicleProfile,
        liveTelemetry: VehicleTelemetry,
        isObdConnected: Boolean,
        activeDtcs: List<DtcRecord>,
        historyMessages: List<AiChatMessage>,
        sessionContextSnapshot: String
    ): Result<Pair<String, String>> = withContext(dispatcherProvider.io) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw GeminiApiException("يرجى إدخال مفتاح Gemini API في الإعدادات لاستخدام مستشار CarMind AI.")
            }
            if (historyMessages.isEmpty()) {
                throw GeminiApiException("أرسل رسالتك للبدء.")
            }

            val fastModel = normalizeModelId(preferences.geminiFastModel, CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL)
            val deepModel = normalizeModelId(preferences.geminiDeepModel, CarMindPreferences.DEFAULT_GEMINI_DEEP_MODEL)
            val systemContext = buildChatSystemInstruction(
                preferences = preferences,
                vehicle = activeVehicle,
                telemetry = liveTelemetry,
                isObdConnected = isObdConnected,
                dtcs = activeDtcs,
                sessionContextSnapshot = sessionContextSnapshot
            )

            val contentsArray = JSONArray().apply {
                historyMessages.takeLast(24).forEach { msg ->
                    put(
                        JSONObject().apply {
                            put("role", msg.role.apiRole)
                            put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                        }
                    )
                }
            }

            try {
                val reply = callGenerateContentsArray(
                    apiKey = cleanKey,
                    modelId = fastModel,
                    systemInstruction = systemContext,
                    contentsArray = contentsArray,
                    maxOutputTokens = 2500,
                    connectTimeoutMs = 20_000,
                    readTimeoutMs = 45_000,
                    isConnectionTest = false
                )
                reply to fastModel
            } catch (err: GeminiApiException) {
                if ((err.httpCode == 429 || err.httpCode == 503) && deepModel != fastModel) {
                    delay(700L)
                    val reply = callGenerateContentsArray(
                        apiKey = cleanKey,
                        modelId = deepModel,
                        systemInstruction = systemContext,
                        contentsArray = contentsArray,
                        maxOutputTokens = 2500,
                        connectTimeoutMs = 20_000,
                        readTimeoutMs = 45_000,
                        isConnectionTest = false
                    )
                    reply to deepModel
                } else {
                    throw err
                }
            }
        }
    }

    /**
     * Helps the user formulate a Custom PID formula using bytes A, B, C, D and basic math operators.
     */
    suspend fun suggestCustomPidFormula(
        apiKey: String,
        preferences: CarMindPreferences,
        vehicle: VehicleProfile,
        pidName: String,
        commandHex: String,
        sampleResponseRaw: String?
    ): Result<String> = withContext(dispatcherProvider.io) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw GeminiApiException("أدخل مفتاح Gemini API في الإعدادات أولاً.")
            }
            val fastModel = normalizeModelId(preferences.geminiFastModel, CarMindPreferences.DEFAULT_GEMINI_FAST_MODEL)
            val prompt = """
                السيارة: ${vehicle.name} ${vehicle.modelYear} (${vehicle.engineDisplacementLiters}L)
                اسم الحساس المطلوب: $pidName
                الأمر/PID: $commandHex
                ${if (!sampleResponseRaw.isNullOrBlank()) "رد خام تجريبي: $sampleResponseRaw" else ""}

                اقترح بأسلوب عربي مختصر وعلمي:
                1) الهيدر المحتمل (مثل 7E0 أو 7E1 أو افتراضي).
                2) المعادلة الرياضية باستخدام المتغيرات A و B والعمليات (+ - * /) فقط.
                3) الوحدة والنطاق المتوقع (Min / Max).
                تنبيه مهم: اكتب المعادلة في سطر مستقل واضح لتسهيل نسخها (مثال: `((A*256)+B)/16-40`).
            """.trimIndent()
            val (text, _) = generateWithFastFallback(
                apiKey = cleanKey,
                primaryModel = fastModel,
                fallbackFastModel = fastModel,
                systemInstruction = buildSystemInstruction(preferences),
                promptText = prompt,
                audioBytes = null,
                audioMimeType = "audio/mp4",
                maxOutputTokens = 1024,
                readTimeoutMs = 30_000
            )
            text
        }
    }

    private fun buildChatSystemInstruction(
        preferences: CarMindPreferences,
        vehicle: VehicleProfile,
        telemetry: VehicleTelemetry,
        isObdConnected: Boolean,
        dtcs: List<DtcRecord>,
        sessionContextSnapshot: String
    ): String {
        val dtcSummary = if (dtcs.isEmpty()) {
            "لا توجد أكواد أعطال حالية"
        } else {
            dtcs.take(10).joinToString("، ") { "${it.code} (${it.info.titleArabic})" }
        }
        val liveSummary = if (isObdConnected) {
            "متصل حياً — RPM:${telemetry.rpm}, Speed:${telemetry.speed} km/h, " +
                "Coolant:${telemetry.coolantTemp}°C, IAT:${telemetry.intakeAirTemp}°C, " +
                "STFT:${round1(telemetry.stft.toDouble())}%, LTFT:${round1(telemetry.ltft.toDouble())}%, " +
                "MAF:${round1(telemetry.maf.toDouble())} g/s, Volt:${round1(telemetry.batteryVoltage.toDouble())}V"
        } else {
            "غير متصل حالياً بقطعة OBD"
        }
        val extraSnapshot = if (sessionContextSnapshot.isNotBlank()) {
            "\n--- سياق التقرير/المحادثة المرتبط ---\n${sessionContextSnapshot.take(3500)}"
        } else ""

        return """
            أنت مستشار CarMind AI الميكانيكي والكهربائي المتخصص بالسيارات.
            أجب دائماً باللغة العربية الفصحى الواضحة والمختصرة والعملية، دون حشو، وبترتيب نقاط واضحة:
            - السبب الأرجح بناءً على القراءات الفعلية المرفقة
            - مدى الأمان للقيادة الآن
            - الخطوات العملية الأرخص والأكثر منطقية للفحص أو المعالجة.
            إذا سأل المستخدم سؤالاً عاماً خارج الأعطال فأجبه بوضوح استناداً لبيانات سيارته الفعلية.

            --- بيانات السيارة النشطة (مرفقة بصمت من التطبيق) ---
            السيارة: ${vehicle.name} ${vehicle.modelYear} | المحرك: ${vehicle.engineDisplacementLiters}L | العداد: ${vehicle.odometerKm.toInt()} كم | VIN: ${vehicle.vin ?: "غير متاح"}
            وضع التزود بالسياق التلقائي: ${preferences.engineMode.name}
            القراءات الحية الآن: $liveSummary
            أكواد الأعطال الحالية: $dtcSummary$extraSnapshot
        """.trimIndent()
    }

    private fun callGenerateContentsArray(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        contentsArray: JSONArray,
        maxOutputTokens: Int,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        isConnectionTest: Boolean
    ): String {
        val encodedModel = URLEncoder.encode(modelId, "UTF-8")
        val endpoint = "$BASE_URL/models/$encodedModel:generateContent"

        fun buildRequestJson(includeThinkingConfig: Boolean): String {
            val genConfig = JSONObject().apply {
                put("maxOutputTokens", maxOutputTokens)
                if (includeThinkingConfig) {
                    buildThinkingConfig(modelId = modelId, isConnectionTest = isConnectionTest)?.let {
                        put("thinkingConfig", it)
                    }
                }
            }
            return JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
                put("contents", contentsArray)
                put("generationConfig", genConfig)
            }.toString()
        }

        val hasThinkingConfig = buildThinkingConfig(modelId, isConnectionTest) != null
        val responseRaw = try {
            executePostJson(
                urlString = endpoint,
                jsonBody = buildRequestJson(includeThinkingConfig = hasThinkingConfig),
                apiKey = apiKey,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs
            )
        } catch (err: GeminiApiException) {
            val thinkingRejected = hasThinkingConfig &&
                err.httpCode == 400 &&
                err.userMessageArabic.contains("thinking", ignoreCase = true)
            if (!thinkingRejected) throw err
            executePostJson(
                urlString = endpoint,
                jsonBody = buildRequestJson(includeThinkingConfig = false),
                apiKey = apiKey,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs
            )
        }
        return extractCandidateText(responseRaw)
    }

    private fun buildThinkingConfig(modelId: String, isConnectionTest: Boolean): JSONObject? {
        val lower = modelId.lowercase(Locale.US)
        return when {
            lower.contains("2.5") -> {
                val budget = when {
                    isConnectionTest -> if (lower.contains("pro")) 128 else 0
                    lower.contains("pro") -> 1024
                    else -> 512
                }
                JSONObject().put("thinkingBudget", budget)
            }
            lower.contains("gemini-3") || lower.contains("gemini-4") -> {
                JSONObject().put("thinkingLevel", if (isConnectionTest) "LOW" else "MEDIUM")
            }
            else -> null
        }
    }

    private fun extractCandidateText(responseRaw: String): String {
        val root = JSONObject(responseRaw)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason", "").orEmpty()
            if (blockReason.isNotBlank()) {
                throw GeminiApiException("تم حجب الاستجابة من سياسة الأمان ($blockReason).")
            }
            throw GeminiApiException("لم يُرجع Gemini أي نتيجة تشخيصية.")
        }

        val first = candidates.optJSONObject(0)
        val content = first?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val builder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotBlank()) {
                    if (builder.isNotEmpty()) builder.append("\n")
                    builder.append(text)
                }
            }
        }

        val result = builder.toString().trim()
        if (result.isEmpty()) {
            val finishReason = first?.optString("finishReason", "").orEmpty()
            throw GeminiApiException(
                if (finishReason.isNotBlank()) {
                    "توقف توليد التقرير بسبب ($finishReason)."
                } else {
                    "وصل رد فارغ من Gemini. حاول مرة أخرى."
                }
            )
        }
        return result
    }

    private fun executeGet(urlString: String, apiKey: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 25_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            handleHttpResponse(conn)
        } catch (e: GeminiApiException) {
            throw e
        } catch (e: UnknownHostException) {
            throw GeminiApiException(
                userMessageArabic = "لا يوجد اتصال بالإنترنت حالياً.",
                isRetryableNetworkOrQuota = true
            )
        } catch (e: SocketTimeoutException) {
            throw GeminiApiException(
                userMessageArabic = "انتهت مهلة الاتصال بخادم Gemini. تأكد من جودة الشبكة.",
                isRetryableNetworkOrQuota = true
            )
        } catch (e: Exception) {
            throw GeminiApiException(
                userMessageArabic = "تعذّر الاتصال بخادم Gemini: ${e.localizedMessage ?: "خطأ غير معروف"}",
                isRetryableNetworkOrQuota = true
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun executePostJson(
        urlString: String,
        jsonBody: String,
        apiKey: String,
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int
    ): String {
        var conn: HttpURLConnection? = null
        return try {
            val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setFixedLengthStreamingMode(bodyBytes.size)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            conn.outputStream.use { out ->
                out.write(bodyBytes)
                out.flush()
            }
            handleHttpResponse(conn)
        } catch (e: GeminiApiException) {
            throw e
        } catch (e: UnknownHostException) {
            throw GeminiApiException(
                userMessageArabic = "لا يوجد اتصال بالإنترنت حالياً.",
                isRetryableNetworkOrQuota = true
            )
        } catch (e: SocketTimeoutException) {
            throw GeminiApiException(
                userMessageArabic = "انتهت مهلة انتظار رد Gemini. حاول مرة أخرى أو استخدم الموديل السريع.",
                isRetryableNetworkOrQuota = true
            )
        } catch (e: Exception) {
            throw GeminiApiException(
                userMessageArabic = "فشل إرسال الطلب إلى Gemini: ${e.localizedMessage ?: "خطأ شبكة"}",
                isRetryableNetworkOrQuota = true
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun handleHttpResponse(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let(::readStreamUtf8).orEmpty()

        if (code in 200..299) {
            return body
        }

        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")

        val userMsg = when (code) {
            400 -> when {
                apiMsg.contains("API key", ignoreCase = true) ||
                    apiMsg.contains("API_KEY_INVALID", ignoreCase = true) ->
                    "مفتاح Gemini API غير صالح. تأكد من نسخه بشكل صحيح من Google AI Studio."
                else -> "طلب غير صالح (400): ${apiMsg.ifBlank { "تحقق من اسم الموديل والمفتاح." }}"
            }
            401, 403 -> "مفتاح Gemini API مرفوض أو لا يملك صلاحية الوصول ($code)."
            404 -> "الموديل المختار غير موجود أو غير متاح لمفتاحك (404). اضغط «جلب الموديلات المتاحة» واختر موديلاً مدعوماً."
            429 -> "تم تجاوز حد الاستخدام المجاني أو المسموح به (429). انتظر دقيقة ثم أعد المحاولة."
            in 500..599 -> "خادم Gemini غير متاح مؤقتاً ($code). أعد المحاولة بعد قليل."
            else -> "خطأ من Gemini ($code): ${apiMsg.ifBlank { "تعذّر إتمام الطلب" }}"
        }
        throw GeminiApiException(
            userMessageArabic = userMsg,
            httpCode = code,
            isRetryableNetworkOrQuota = (code == 429 || code in 500..599)
        )
    }

    private fun readStreamUtf8(input: InputStream): String =
        BufferedInputStream(input).use { bis ->
            val baos = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = bis.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_RESPONSE_BYTES) {
                    throw GeminiApiException("استجابة الخادم تجاوزت الحد الأقصى المسموح.")
                }
                baos.write(buffer, 0, read)
            }
            baos.toString(Charsets.UTF_8.name())
        }

    private fun normalizeModelId(raw: String, fallback: String): String =
        raw.trim().removePrefix("models/").ifBlank { fallback }

    private fun formatDate(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val TEST_MAX_OUTPUT_TOKENS = 1024
        private const val REPORT_MAX_OUTPUT_TOKENS = 4096
        private const val MAX_RESPONSE_BYTES = 5 * 1024 * 1024

        private val EXCLUDED_MODEL_SUBSTRINGS = listOf(
            "imagen",
            "veo",
            "tts",
            "embedding",
            "robotics",
            "aqa",
            "computer-use",
            "lyria",
            "-image",
            "image-generation",
            "banana",
            "native-audio"
        )
    }
}
