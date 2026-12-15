package com.yantrapulse.reasoning

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.yantrapulse.BuildConfig
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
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
        .callTimeout(3500, TimeUnit.MILLISECONDS)
        .connectTimeout(2000, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
        .build()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun generateReport(
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int,
        customApiKey: String? = null
    ): DiagnosticReport = withContext(Dispatchers.IO) {
        val offlineFallback = OfflineDiagnosticEngine.generate(category, diagnosis, modelText, ledBlinkCount)
        val apiKey = (customApiKey?.takeIf { it.isNotBlank() } ?: BuildConfig.LLM_API_KEY).trim()

        if (apiKey.isBlank() || !isOnline()) {
            return@withContext offlineFallback
        }

        val cloudReport = runCatching {
            callGeminiStructured(apiKey, category, diagnosis, modelText, ledBlinkCount, offlineFallback)
        }.getOrNull()

        cloudReport ?: offlineFallback
    }

    private fun callGeminiStructured(
        apiKey: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        modelText: String?,
        ledBlinkCount: Int,
        fallback: DiagnosticReport
    ): DiagnosticReport? {
        val telemetryPrompt = buildString {
            appendLine("You are YantraPulse, an Indian mechanical reliability engineer.")
            appendLine("Given this smartphone physics+LiteRT telemetry JSON, return ONLY valid JSON matching keys:")
            appendLine("summary_en, summary_hi, root_cause_en, root_cause_hi, diy_checks_en (array), diy_checks_hi (array), technician_brief_en, technician_brief_hi, parts_min (int INR), parts_max (int INR), labor_min (int INR), labor_max (int INR), fair_total_note.")
            appendLine("Telemetry:")
            appendLine("machine=${category.displayName}, model=${modelText ?: "unknown"}, led_blinks=$ledBlinkCount")
            appendLine("health=${diagnosis.healthScore}/100, fault=${diagnosis.primaryFault.name}, urgency=${diagnosis.urgency.name}")
            appendLine("measured_rpm=${diagnosis.evidence.measuredRpm.toInt()}, rated_rpm=${diagnosis.evidence.ratedRpm?.toInt() ?: "unknown"}")
            appendLine("kurtosis=${"%.2f".format(diagnosis.evidence.kurtosis)}, crest=${"%.2f".format(diagnosis.evidence.crestFactor)}, delta_h1_db=${diagnosis.evidence.deltaH1Db ?: "none"}, coherence=${"%.2f".format(diagnosis.evidence.coherenceScore)}")
        }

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

            val parsed = json.parseToJsonElement(text).jsonObject
            return fallback.copy(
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
                generatedBy = "Hybrid AI (Cloud + Edge Physics)"
            )
        }
    }
}
