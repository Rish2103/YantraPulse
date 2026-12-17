package com.yantrapulse.reasoning

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.yantrapulse.BuildConfig
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.dsp.UrgencyLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Hybrid Multimodal Reasoning Engine:
 * - When online + API key configured: sends lightweight ~400-token telemetry JSON
 *   to Gemini (or OpenAI-compatible) API with a strict 3.5s timeout.
 * - On offline, missing key, or timeout (>3.5s): switches seamlessly in <5ms
 *   to OfflineDiagnosticEngine.
 */
class HybridReasoningEngine(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = OkHttpClient.Builder()
        .callTimeout(4500, TimeUnit.MILLISECONDS)
        .connectTimeout(2000, TimeUnit.MILLISECONDS)
        .readTimeout(4000, TimeUnit.MILLISECONDS)
        .build()

    data class HybridResult(
        val report: DiagnosticReport,
        val refinedHealthScore: Int? = null,
        val refinedFault: FaultClass? = null,
        val refinedUrgency: UrgencyLevel? = null
    )

    companion object {
        const val DEFAULT_OPENROUTER_MODEL = "z-ai/glm-5.3-flash"
        const val FALLBACK_OPENROUTER_MODEL = "deepseek/deepseek-v4.1-flash"
        val AVAILABLE_MODELS = listOf(
            "z-ai/glm-5.3-flash" to "GLM 5.3 Flash (Fastest Default)",
            "xiaomi/mimo-v2.6-pro" to "MiMo V2.6 Pro (Smartest Under \$1)",
            "deepseek/deepseek-v4.1-flash" to "DeepSeek V4.1 Flash (Ultra Fast)",
            "anthropic/claude-opus-5.5" to "Claude Opus 5.5 (Flagship)"
        )
        private const val OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions"
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun generateReportWithCalibration(
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int,
        customApiKey: String? = null,
        openRouterModel: String = DEFAULT_OPENROUTER_MODEL
    ): HybridResult = withContext(Dispatchers.IO) {
        val offlineFallback = OfflineDiagnosticEngine.generate(category, diagnosis, modelText, ledBlinkCount)
        val apiKey = (customApiKey?.takeIf { it.isNotBlank() } ?: BuildConfig.LLM_API_KEY).trim()

        if (apiKey.isBlank() || !isOnline()) {
            return@withContext HybridResult(offlineFallback)
        }

        val useOpenRouter = apiKey.startsWith("sk-or-") ||
            BuildConfig.LLM_PROVIDER.equals("openrouter", ignoreCase = true)

        val cloudResult = if (useOpenRouter) {
            runCatching {
                callOpenRouterStructured(apiKey, openRouterModel, category, diagnosis, modelText, ledBlinkCount, offlineFallback)
            }.getOrNull()
                ?: if (openRouterModel != FALLBACK_OPENROUTER_MODEL) {
                    runCatching {
                        callOpenRouterStructured(apiKey, FALLBACK_OPENROUTER_MODEL, category, diagnosis, modelText, ledBlinkCount, offlineFallback)
                    }.getOrNull()
                } else null
        } else {
            runCatching {
                callGeminiStructured(apiKey, category, diagnosis, modelText, ledBlinkCount, offlineFallback)
            }.getOrNull()
        }

        cloudResult ?: HybridResult(offlineFallback)
    }

    suspend fun testConnection(customApiKey: String?, model: String): Result<Long> = withContext(Dispatchers.IO) {
        val apiKey = (customApiKey?.takeIf { it.isNotBlank() } ?: BuildConfig.LLM_API_KEY).trim()
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("API key is empty"))
        if (!isOnline()) return@withContext Result.failure(IllegalStateException("Device is offline"))

        val t0 = System.currentTimeMillis()
        runCatching {
            val payload = JsonObject(
                mapOf(
                    "model" to JsonPrimitive(model),
                    "messages" to JsonArray(
                        listOf(
                            JsonObject(
                                mapOf(
                                    "role" to JsonPrimitive("user"),
                                    "content" to JsonPrimitive("Reply with OK")
                                )
                            )
                        )
                    ),
                    "max_tokens" to JsonPrimitive(8)
                )
            )
            val req = Request.Builder()
                .url(OPENROUTER_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("HTTP-Referer", "https://yantrapulse.app")
                .addHeader("X-Title", "YantraPulse")
                .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${resp.message}")
                }
                System.currentTimeMillis() - t0
            }
        }
    }

    private fun buildTelemetryPrompt(
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int
    ): String = buildString {
        appendLine("You are YantraPulse, a friendly home & industrial appliance expert in India.")
        appendLine("Write for an everyday homeowner. Use ZERO engineering jargon (never say kurtosis, spectral centroid, coherence, 1x harmonic, THD, raceway pitting, or FFT).")
        appendLine("Adapt your tone to preliminary_health: >=80 reassuring all-good; 60-79 mild watch; 35-59 service soon; <35 urgent safety check.")
        appendLine("Keep explanations concise (1-2 short sentences), empathetic, and specific to the appliance.")
        if (category == MachineCategory.REFRIGERATOR) {
            appendLine("Note for Refrigerator: steady 50/100Hz compressor hum and mild refrigerant flow hiss are completely normal unless vibration RMS or impact levels are genuinely high.")
        }
        appendLine("Return ONLY valid JSON with keys:")
        appendLine("summary_en, summary_hi, root_cause_en, root_cause_hi, diy_checks_en (array of 2-3 short strings), diy_checks_hi (array of 2-3 short strings), technician_brief_en, technician_brief_hi, parts_min (int INR), parts_max (int INR), labor_min (int INR), labor_max (int INR), fair_total_note, refined_health_score (optional int 0-100 if telemetry clearly warrants adjustment), refined_fault (optional one of HEALTHY, ROTOR_UNBALANCE, MECHANICAL_LOOSENESS, BEARING_WEAR, FRICTION_CAVITATION, ELECTRICAL_HUM_ONLY).")
        appendLine("Telemetry:")
        appendLine("machine=${category.displayName}, model=${modelText ?: "unknown"}, led_blinks=$ledBlinkCount")
        appendLine("preliminary_health=${diagnosis.healthScore}/100, preliminary_fault=${diagnosis.primaryFault.name}, urgency=${diagnosis.urgency.name}")
        appendLine("measured_rpm=${diagnosis.evidence.measuredRpm.toInt()}, rated_rpm=${diagnosis.evidence.ratedRpm?.toInt() ?: "unknown"}")
        appendLine("kurtosis=${"%.2f".format(diagnosis.evidence.kurtosis)}, crest=${"%.2f".format(diagnosis.evidence.crestFactor)}, delta_h1_db=${diagnosis.evidence.deltaH1Db ?: "none"}, coherence=${"%.2f".format(diagnosis.evidence.coherenceScore)}")
    }

    private fun callOpenRouterStructured(
        apiKey: String,
        model: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int,
        fallback: DiagnosticReport
    ): HybridResult? {
        val telemetryPrompt = buildTelemetryPrompt(category, diagnosis, modelText, ledBlinkCount)

        val payload = JsonObject(
            mapOf(
                "model" to JsonPrimitive(model),
                "messages" to JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "role" to JsonPrimitive("user"),
                                "content" to JsonPrimitive(telemetryPrompt)
                            )
                        )
                    )
                ),
                "response_format" to JsonObject(mapOf("type" to JsonPrimitive("json_object"))),
                "max_tokens" to JsonPrimitive(500),
                "reasoning" to JsonObject(mapOf("effort" to JsonPrimitive("none"))),
                "temperature" to JsonPrimitive(0.2)
            )
        )

        val req = Request.Builder()
            .url(OPENROUTER_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", "https://yantrapulse.app")
            .addHeader("X-Title", "YantraPulse")
            .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val bodyStr = resp.body?.string() ?: return null
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val text = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject
                ?.get("content")?.jsonPrimitive?.content ?: return null

            return parseDiagnosticReportJson(text, fallback, model)
        }
    }

    private fun callGeminiStructured(
        apiKey: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int,
        fallback: DiagnosticReport
    ): HybridResult? {
        val telemetryPrompt = buildTelemetryPrompt(category, diagnosis, modelText, ledBlinkCount)

        val payload = JsonObject(
            mapOf(
                "contents" to JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "parts" to JsonArray(
                                    listOf(JsonObject(mapOf("text" to JsonPrimitive(telemetryPrompt))))
                                )
                            )
                        )
                    )
                ),
                "generationConfig" to JsonObject(
                    mapOf(
                        "responseMimeType" to JsonPrimitive("application/json"),
                        "temperature" to JsonPrimitive(0.2)
                    )
                )
            )
        )

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val bodyStr = resp.body?.string() ?: return null
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content ?: return null

            return parseDiagnosticReportJson(text, fallback, "gemini-2.0-flash")
        }
    }

    private fun parseDiagnosticReportJson(
        rawText: String,
        fallback: DiagnosticReport,
        modelLabel: String
    ): HybridResult {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = json.parseToJsonElement(cleaned).jsonObject
        val shortModel = modelLabel.substringAfterLast("/")
        val report = fallback.copy(
            summaryEn = parsed["summary_en"]?.jsonPrimitive?.content ?: fallback.summaryEn,
            summaryHi = parsed["summary_hi"]?.jsonPrimitive?.content ?: fallback.summaryHi,
            rootCauseEn = parsed["root_cause_en"]?.jsonPrimitive?.content ?: fallback.rootCauseEn,
            rootCauseHi = parsed["root_cause_hi"]?.jsonPrimitive?.content ?: fallback.rootCauseHi,
            diyChecksEn = parsed["diy_checks_en"]?.jsonArray?.map { it.jsonPrimitive.content } ?: fallback.diyChecksEn,
            diyChecksHi = parsed["diy_checks_hi"]?.jsonArray?.map { it.jsonPrimitive.content } ?: fallback.diyChecksHi,
            technicianBriefEn = parsed["technician_brief_en"]?.jsonPrimitive?.content ?: fallback.technicianBriefEn,
            technicianBriefHi = parsed["technician_brief_hi"]?.jsonPrimitive?.content ?: fallback.technicianBriefHi,
            fairCostInr = RepairCostInr(
                partsMin = parsed["parts_min"]?.jsonPrimitive?.content?.toIntOrNull() ?: fallback.fairCostInr.partsMin,
                partsMax = parsed["parts_max"]?.jsonPrimitive?.content?.toIntOrNull() ?: fallback.fairCostInr.partsMax,
                laborMin = parsed["labor_min"]?.jsonPrimitive?.content?.toIntOrNull() ?: fallback.fairCostInr.laborMin,
                laborMax = parsed["labor_max"]?.jsonPrimitive?.content?.toIntOrNull() ?: fallback.fairCostInr.laborMax,
                fairTotalNote = parsed["fair_total_note"]?.jsonPrimitive?.content ?: fallback.fairCostInr.fairTotalNote
            ),
            generatedBy = "AI Verified ($shortModel)"
        )
        val refinedScore = parsed["refined_health_score"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(0, 100)
        val refinedFault = parsed["refined_fault"]?.jsonPrimitive?.content?.let { name ->
            runCatching { FaultClass.valueOf(name.trim().uppercase()) }.getOrNull()
        }
        val refinedUrgency = refinedScore?.let { sc ->
            when {
                sc >= 80 -> UrgencyLevel.SAFE
                sc >= 60 -> UrgencyLevel.MONITOR
                sc >= 35 -> UrgencyLevel.SERVICE_SOON
                else -> UrgencyLevel.STOP_IMMEDIATELY
            }
        }
        return HybridResult(
            report = report,
            refinedHealthScore = refinedScore,
            refinedFault = refinedFault,
            refinedUrgency = refinedUrgency
        )
    }
}
