package com.andalushospital.warddoctor.ai

import android.util.Base64
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Direct REST client for Google Gemini Multimodal API (free tier available at aistudio.google.com).
 * Supports both new AQ. Authorization keys and standard AIza keys via x-goog-api-key header.
 * Hardened for Egyptian mobile networks / Wi-Fi hotspots:
 * - IPv4-first DNS + 15s HTTP/2 keep-alive pings + pool eviction on any failure
 * - First-byte (TTFT) watchdog + automatic HTTP/1.1 fresh-socket recovery
 * - Multi-key (separate free projects) rotation + circuit-breaker health tracker
 * - Indestructible clinical JSON auto-repair & mid-stream salvage
 */
class GeminiClinicalService {

    private class TtftStallException(message: String) : IOException(message)

    private val baseClient = AiNetworkStack.createBaseClient(
        connectSec = 12L,
        writeSec = 35L,
        readSec = 60L,
        http1Only = false
    )

    private val http1BaseClient = AiNetworkStack.createBaseClient(
        connectSec = 12L,
        writeSec = 35L,
        readSec = 60L,
        http1Only = true
    )

    /** Fast client for listing models & Flash connection tests. */
    private val quickClient = baseClient.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build()

    /** Dedicated test client for Pro / Helium / Hydrogen reasoning models (they think before responding and reject thinkingBudget=0). */
    private val proTestClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    /** Streaming multimodal SSE client for Flash models. */
    private val streamClient = baseClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Dedicated streaming SSE client for Pro / Helium / Hydrogen / Carbon models (deep reasoning + high-res OCR). */
    private val proStreamClient = baseClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(210, TimeUnit.SECONDS)
        .build()

    /** Depth-tuned HTTP/2 streaming SSE clients sharing baseClient's hardened connection pool. */
    private val streamClientsByDepth: Map<AiThinkingDepth, OkHttpClient> = AiThinkingDepth.entries.associateWith { depth ->
        baseClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .readTimeout(depth.readTimeoutSec, TimeUnit.SECONDS)
            .callTimeout(depth.callTimeoutSec, TimeUnit.SECONDS)
            .build()
    }

    /** Depth-tuned HTTP/1.1 fallback clients for automatic recovery from HTTP/2 stalls or hotspot resets. */
    private val http1StreamClientsByDepth: Map<AiThinkingDepth, OkHttpClient> = AiThinkingDepth.entries.associateWith { depth ->
        http1BaseClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .readTimeout(depth.readTimeoutSec, TimeUnit.SECONDS)
            .callTimeout(depth.callTimeoutSec, TimeUnit.SECONDS)
            .build()
    }

    private fun streamClientFor(model: String, depth: AiThinkingDepth, useHttp1: Boolean = false): OkHttpClient {
        val effectiveDepth = if (!isHeavyReasoningModel(model) && depth == AiThinkingDepth.HIGH) {
            AiThinkingDepth.MEDIUM
        } else depth
        return if (useHttp1) {
            http1StreamClientsByDepth[effectiveDepth] ?: http1BaseClient
        } else {
            streamClientsByDepth[effectiveDepth] ?: proStreamClient
        }
    }

    private val ocrClient = streamClient

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun sanitizeApiKey(raw: String): String =
        raw.trim().trim('"', '\'').replace("\n", "").replace("\r", "")

    companion object {
        /** High-precision Gemini 4 & Pro models (GA `gemini-helium` first — matches Hydrogen IQ with 40% fewer tokens!). */
        val PREFERRED_PRO_MODELS = listOf(
            "gemini-helium",
            "gemini-4-helium",
            "gemini-4-hydrogen",
            "gemini-4-neon",
            "gemini-pro-latest",
            "gemini-4-carbon",
            "gemini-2.5-pro",
            "gemini-3.1-pro-preview",
            "gemini-3.1-pro",
            "gemini-3-pro-preview",
            "gemini-3-pro"
        )

        /** Fast, high-availability models FIRST — avoids overloaded previews on free keys. */
        val PREFERRED_FAST_MODELS = listOf(
            "gemini-flash-lite-latest",
            "gemini-flash-latest",
            "gemini-2.5-flash-lite",
            "gemini-2.5-flash",
            "gemini-4-neon",
            "gemini-helium",
            "gemini-4-helium",
            "gemini-3.8-flash"
        )

        /** True for Gemini 4 family models (`gemini-helium`, `gemini-4-helium`, `gemini-4-hydrogen`, `gemini-4-neon`, `gemini-4-carbon`). */
        fun isGemini4Model(model: String): Boolean {
            val l = model.trim().removePrefix("models/").lowercase()
            return l.startsWith("gemini-4") ||
                "helium" in l ||
                "hydrogen" in l ||
                "neon" in l ||
                "carbon" in l
        }

        /** True for Gemini 3 family models (`gemini-3*`). */
        fun isGemini3Model(model: String): Boolean {
            val l = model.trim().removePrefix("models/").lowercase()
            return l.startsWith("gemini-3")
        }

        /**
         * Official Google Dec 2026 spec: Gemini 4 AND Gemini 3 use `thinkingLevel` ("LOW"/"MEDIUM"/"HIGH"),
         * NEVER deprecated `thinkingBudget` (which returns HTTP 400 INVALID_ARGUMENT).
         */
        fun usesThinkingLevel(model: String): Boolean = isGemini4Model(model) || isGemini3Model(model)

        /**
         * Models that officially accept `thinkingLevel: "MINIMAL"` (fast connection test).
         * Note: `gemini-4-hydrogen`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.8-flash`, and `gemini-3-pro`
         * REJECT `MINIMAL` with HTTP 400 and require at least `"LOW"`!
         */
        fun supportsMinimalThinking(model: String): Boolean {
            val l = model.trim().removePrefix("models/").lowercase()
            return l == "gemini-helium" ||
                (isGemini3Model(l) && "flash" in l && !l.startsWith("gemini-3.8"))
        }

        /** True for Pro / Helium / Hydrogen / Carbon reasoning models that require thinking enabled & generous timeouts. */
        fun isHeavyReasoningModel(model: String): Boolean {
            val l = model.trim().removePrefix("models/").lowercase()
            return ("pro" in l && "flash" !in l) ||
                "helium" in l ||
                "hydrogen" in l ||
                "carbon" in l ||
                "ultra" in l ||
                "thinking" in l
        }

        /**
         * Builds the exact official REST payload for `:generateContent` connection tests.
         * - Gemini 4 & 3: uses `thinkingLevel` ("MINIMAL" on GA `gemini-helium`, "LOW" on Hydrogen/Neon/Carbon/3-Pro),
         *   OMITS `temperature` and `maxOutputTokens` (preventing HTTP 400 & empty-thought truncation).
         * - Gemini 2.5 & `-latest` aliases: uses `thinkingBudget` (0 for Flash, 128 for Pro) with 400 fallback to `thinkingLevel: "LOW"`.
         */
        internal fun buildTestConnectionPayload(model: String, stage: Int = 0): JsonObject {
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
            val heavy = isHeavyReasoningModel(cleanModel)
            val levelFamily = usesThinkingLevel(cleanModel)
            return buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", "Reply with only the single word: OK") })
                        })
                    })
                })
                if (levelFamily) {
                    if (stage < 2) {
                        val level = when {
                            stage == 0 && supportsMinimalThinking(cleanModel) -> "MINIMAL"
                            else -> "LOW"
                        }
                        put("generationConfig", buildJsonObject {
                            put("thinkingConfig", buildJsonObject {
                                put("thinkingLevel", level)
                            })
                        })
                    }
                } else {
                    when (stage) {
                        0 -> put("generationConfig", buildJsonObject {
                            put("temperature", 0.0)
                            put("maxOutputTokens", if (heavy) 4096 else 32)
                            put("thinkingConfig", buildJsonObject {
                                put("thinkingBudget", if (heavy) 128 else 0)
                            })
                        })
                        1 -> put("generationConfig", buildJsonObject {
                            // If a `-latest` alias now points to Gemini 3/4, retry cleanly with thinkingLevel=LOW!
                            put("thinkingConfig", buildJsonObject {
                                put("thinkingLevel", "LOW")
                            })
                        })
                        else -> Unit
                    }
                }
            }
        }

        /**
         * Builds the official REST payload for `:streamGenerateContent?alt=sse`.
         * - Places static Hospital Paper Skills in top-level `systemInstruction` for Gemini 4 95% Implicit Context Caching!
         * - Gemini 4 & 3: sends `thinkingLevel` (`LOW` / `MEDIUM` / `HIGH`) + `includeThoughts: true`,
         *   OMITS `temperature` & `thinkingBudget` completely (per official Gemini 4 API rules!).
         * - Gemini 2.5 & `-latest` aliases: sends `thinkingBudget` on Stage 0, automatically upgrading to `thinkingLevel` on Stage 1 if HTTP 400.
         */
        internal fun buildStreamPayload(
            model: String,
            systemInstruction: String?,
            parts: JsonArray,
            expectJson: Boolean,
            thinkingDepth: AiThinkingDepth = AiThinkingDepth.MEDIUM,
            stage: Int = 0
        ): JsonObject {
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
            val levelFamily = usesThinkingLevel(cleanModel)
            val hasInlineMedia = parts.any { it is JsonObject && it.containsKey("inline_data") }
            return buildJsonObject {
                if (!systemInstruction.isNullOrBlank()) {
                    put("systemInstruction", buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", systemInstruction) })
                        })
                    })
                }
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", parts)
                    })
                })
                put("generationConfig", buildJsonObject {
                    val includeJsonMime = expectJson && stage < 4
                    if (includeJsonMime) {
                        put("responseMimeType", "application/json")
                    }
                    if (levelFamily) {
                        // Gemini 4 & 3: NEVER send `temperature` or `thinkingBudget`!
                        // On LOW depth, request MEDIA_RESOLUTION_MEDIUM (560 image tokens vs 1120) for faster mobile OCR!
                        if (stage == 0 && thinkingDepth == AiThinkingDepth.LOW && hasInlineMedia) {
                            put("mediaResolution", "MEDIA_RESOLUTION_MEDIUM")
                        }
                        when (stage) {
                            0 -> put("thinkingConfig", buildJsonObject {
                                put("thinkingLevel", thinkingDepth.apiLevel)
                                put("includeThoughts", true)
                            })
                            1 -> put("thinkingConfig", buildJsonObject {
                                // Handles models like gemini-3-pro-preview that only allow LOW/HIGH
                                put("thinkingLevel", "LOW")
                                put("includeThoughts", true)
                            })
                            2 -> put("thinkingConfig", buildJsonObject {
                                put("includeThoughts", true)
                            })
                            else -> Unit // Stage 3 keeps JSON mime without thinkingConfig; Stage 4 drops both
                        }
                    } else {
                        when (stage) {
                            0 -> {
                                put("temperature", if (expectJson) 0.0 else 0.1)
                                put("thinkingConfig", buildJsonObject {
                                    put("includeThoughts", true)
                                    put("thinkingBudget", thinkingDepth.gemini25Budget)
                                })
                            }
                            1 -> {
                                // Handles `-latest` aliases pointing to Gemini 3/4!
                                put("thinkingConfig", buildJsonObject {
                                    put("thinkingLevel", thinkingDepth.apiLevel)
                                    put("includeThoughts", true)
                                })
                            }
                            2 -> put("thinkingConfig", buildJsonObject {
                                put("includeThoughts", true)
                            })
                            else -> Unit
                        }
                    }
                })
            }
        }

        fun pickFastFallbackModel(discoveredModels: List<String>, excludeModel: String): String? {
            val cleanExclude = excludeModel.trim().removePrefix("models/")
            val pool = (discoveredModels + PREFERRED_FAST_MODELS).distinct()
                .filter { it != cleanExclude }
            return PREFERRED_FAST_MODELS.firstOrNull { it in pool }
                ?: pool.firstOrNull { "flash-lite" in it.lowercase() }
                ?: pool.firstOrNull { "flash" in it.lowercase() }
                ?: pool.firstOrNull { "neon" in it.lowercase() || "helium" in it.lowercase() }
                ?: pool.firstOrNull()
        }

        fun buildFastCandidateChain(
            primaryModel: String,
            discoveredModels: List<String>,
            maxCandidates: Int = 5
        ): List<String> {
            val cleanPrimary = primaryModel.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
            val result = mutableListOf(cleanPrimary)
            val discoveredSet = discoveredModels.map { it.trim().removePrefix("models/") }.filter { it.isNotBlank() }

            // If user explicitly picked a Pro / Helium / Hydrogen model, try other high-tier models BEFORE falling back to Flash!
            if (isHeavyReasoningModel(cleanPrimary)) {
                for (pro in PREFERRED_PRO_MODELS) {
                    if (result.size >= maxCandidates) break
                    if (pro != cleanPrimary && pro !in result && (discoveredSet.isEmpty() || pro in discoveredSet)) {
                        result.add(pro)
                    }
                }
                for (m in discoveredSet) {
                    if (result.size >= maxCandidates) break
                    if (m !in result && isHeavyReasoningModel(m)) {
                        result.add(m)
                    }
                }
            }

            // Prefer reliable Flash models (preferring full Flash over Flash-Lite when falling back from Pro/Helium/Hydrogen!)
            val flashOrder = if (isHeavyReasoningModel(cleanPrimary)) {
                listOf("gemini-flash-latest", "gemini-2.5-flash", "gemini-4-neon", "gemini-flash-lite-latest", "gemini-2.5-flash-lite")
            } else {
                PREFERRED_FAST_MODELS
            }

            // 1) Prefer models confirmed on the user's key first
            for (pref in flashOrder) {
                if (result.size >= maxCandidates) break
                if (pref != cleanPrimary && pref !in result && (discoveredSet.isEmpty() || pref in discoveredSet)) {
                    result.add(pref)
                }
            }
            // 2) Add any other fast discovered models (flash / neon / helium)
            for (m in discoveredSet) {
                if (result.size >= maxCandidates) break
                val l = m.lowercase()
                if (m !in result && ("flash" in l || "neon" in l || "helium" in l)) {
                    result.add(m)
                }
            }
            // 3) Pad with top preferred aliases if discovered list was empty
            for (pref in flashOrder) {
                if (result.size >= maxCandidates) break
                if (pref !in result) result.add(pref)
            }
            return result
        }
    }

    private suspend fun executeHttpCancellable(httpClient: OkHttpClient, request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        val bodyStr = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        if (cont.isActive) cont.resume(resp.code to bodyStr)
                    }
                }
            })
        }

    suspend fun listAvailableModels(apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        try {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()

            val (code, bodyStr) = executeHttpCancellable(quickClient, request)
            if (code !in 200..299) {
                val errMsg = runCatching {
                    json.parseToJsonElement(bodyStr).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                val hint = if (code == 401) {
                    " (Note: newly created AQ. keys in AI Studio can take ~1 minute to activate — retry shortly.)"
                } else ""
                throw IllegalStateException("Gemini API Error ($code): ${errMsg ?: bodyStr.take(250)}$hint")
            }
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val modelsArr = root["models"]?.jsonArray ?: return@withContext Result.success(emptyList())
            val excludedTokens = listOf(
                "tts", "embedding", "imagen", "veo", "aqa", "live",
                "transcribe", "decision", "robotics", "image", "nano-banana",
                "omni", "lyria", "genie", "computer-use"
            )
            val list = modelsArr.mapNotNull { elem ->
                val obj = elem.jsonObject
                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                if ("generateContent" !in methods) return@mapNotNull null
                val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val id = rawName.removePrefix("models/")
                if (!id.startsWith("gemini-")) return@mapNotNull null
                if (excludedTokens.any { it in id.lowercase() }) return@mapNotNull null
                id
            }.sortedByDescending { id ->
                val proIdx = PREFERRED_PRO_MODELS.indexOf(id)
                val fastIdx = PREFERRED_FAST_MODELS.indexOf(id)
                when {
                    proIdx >= 0 -> 1200 - proIdx
                    fastIdx >= 0 -> 1000 - fastIdx
                    isHeavyReasoningModel(id) -> 800
                    "flash" in id.lowercase() -> 500
                    else -> 10
                }
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Tests real generation accurately for Gemini 4 (Helium / Hydrogen / Neon / Carbon), Gemini 3, and Gemini 2.5:
     * - Gemini 4 & 3 use `thinkingLevel` (`MINIMAL` on GA `gemini-helium`, `LOW` on Hydrogen/Neon/Carbon/3-Pro) with NO `temperature` or `thinkingBudget`.
     * - Gemini 2.5 & `-latest` aliases use `thinkingBudget` (0 for Flash, 128 for Pro) and automatically upgrade to `thinkingLevel: LOW` on HTTP 400.
     * - Retries once on transient HTTP 503 ("high demand") after 1.5s backoff so momentary spikes don't falsely fail Helium/Hydrogen!
     */
    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        try {
            val startMs = System.currentTimeMillis()
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
            val heavy = isHeavyReasoningModel(cleanModel)
            val testClient = if (heavy) proTestClient else quickClient

            var stage = 0
            var transientRetries = 0
            while (true) {
                try {
                    executeGeminiRequest(
                        apiKey = cleanKey,
                        model = cleanModel,
                        payload = buildTestConnectionPayload(cleanModel, stage),
                        httpClient = testClient
                    )
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    val msg = e.message.orEmpty()
                    if (msg.contains("(400)") && stage < 2) {
                        stage++
                        continue
                    }
                    val isTransient503 = msg.contains("(503)") ||
                        msg.contains("(500)") ||
                        msg.contains("(502)") ||
                        msg.contains("(504)") ||
                        msg.contains("high demand", ignoreCase = true) ||
                        msg.contains("overloaded", ignoreCase = true)
                    if (isTransient503 && transientRetries < 1) {
                        transientRetries++
                        kotlinx.coroutines.delay(1500)
                        continue
                    }
                    throw e
                }
            }
            val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
            Result.success("Connected to Gemini • $cleanModel (${String.format(Locale.US, "%.1f", sec)}s) ✓")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun analyzeHandwrittenSheets(
        apiKey: String,
        model: String,
        jpegPages: List<ByteArray>,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null,
        doctorContextNote: String = "",
        availableModels: List<String> = emptyList(),
        onFallbackModel: ((String) -> Unit)? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (jpegPages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Capture or select at least one photo of the handover or order sheet."))
        }
        try {
            val basePrompt = buildClinicalExtractionPrompt(
                mode = "PAPER_SCAN",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            )
            val prompt = if (doctorContextNote.isNotBlank()) {
                "$basePrompt\n\nDOCTOR'S OPTIONAL NOTE ABOUT THIS PAPER (HIGH-PRIORITY CONTEXT): ${doctorContextNote.trim()}"
            } else {
                basePrompt
            }
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                jpegPages.forEach { bytes ->
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        })
                    })
                }
            }
            val rawJson = callStructuredJsonWithFastFallback(
                apiKey = apiKey,
                primaryModel = model,
                parts = parts,
                availableModels = availableModels,
                onFallbackModel = onFallbackModel
            )
            Result.success(parseExtractionJson(rawJson, "PAPER_SCAN"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun analyzeVoiceDictation(
        apiKey: String,
        model: String,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null,
        availableModels: List<String> = emptyList(),
        onFallbackModel: ((String) -> Unit)? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (audioBytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No audio was recorded."))
        }
        try {
            val prompt = buildClinicalExtractionPrompt(
                mode = "VOICE_DICTATION",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            )
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", mimeType)
                        put("data", Base64.encodeToString(audioBytes, Base64.NO_WRAP))
                    })
                })
            }
            val rawJson = callStructuredJsonWithFastFallback(
                apiKey = apiKey,
                primaryModel = model,
                parts = parts,
                availableModels = availableModels,
                onFallbackModel = onFallbackModel
            )
            Result.success(parseExtractionJson(rawJson, "VOICE_DICTATION"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun analyzeClinicalText(
        apiKey: String,
        model: String,
        rawText: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int? = null,
        availableModels: List<String> = emptyList(),
        onFallbackModel: ((String) -> Unit)? = null
    ): Result<AiExtractionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup to add your free key."))
        }
        if (rawText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter or paste clinical notes first."))
        }
        try {
            val prompt = buildClinicalExtractionPrompt(
                mode = "TEXT_NOTE",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber
            ) + "\n\nCLINICAL INPUT TEXT:\n$rawText"
            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            }
            val rawJson = callStructuredJsonWithFastFallback(
                apiKey = apiKey,
                primaryModel = model,
                parts = parts,
                availableModels = availableModels,
                onFallbackModel = onFallbackModel
            )
            Result.success(parseExtractionJson(rawJson, "TEXT_NOTE"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun polishSbarHandover(
        apiKey: String,
        model: String,
        rawSbar: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }
        try {
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject {
                                put(
                                    "text",
                                    """
                                    You are an expert hospital ward physician preparing a crystal-clear, safe shift handover for the incoming doctor.
                                    Refine the SBAR handover below into a tight, ultra-scannable WhatsApp-friendly format.
                                    STRICT RULES:
                                    - Preserve EVERY room number, patient name (keep Arabic names intact), exact vital sign, drug dose, pending lab/rad/blood, allergy, and monitoring task.
                                    - NEVER invent or omit any clinical detail or number.
                                    - Keep Critical, Post-ICU, and OR/Post-Op patients highlighted at the top.

                                    RAW SBAR:
                                    $rawSbar
                                    """.trimIndent()
                                )
                            })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.1)
                })
            }
            Result.success(executeGeminiRequest(apiKey, model, payload, ocrClient))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun scanDoctorsSchedule(
        apiKey: String,
        model: String,
        jpegPages: List<ByteArray>,
        defaultRole: String = "RESIDENT",
        availableModels: List<String> = emptyList(),
        onFallbackModel: ((String) -> Unit)? = null
    ): Result<AiResidentScheduleResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured. Open Settings → AI Setup first."))
        }
        if (jpegPages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please capture or choose a photo of the hospital schedule."))
        }
        try {
            val roleLabel = if (defaultRole == "CONSULTANT") {
                "On-Call Consultants / Specialists (الاستشاريين — لطلبات العرض)"
            } else {
                "On-Call Residents / Registrars (جدول النواب النبطشيين)"
            }
            val prompt = """
                You are extracting an Egyptian hospital's daily $roleLabel schedule from the attached photo(s) (printed table, WhatsApp screenshot, or handwritten list).
                Extract EVERY doctor row accurately — note that a single specialty often has MULTIPLE consultants listed (1st call, 2nd call, backup), so preserve ALL of them in order!
                - Preserve full names accurately (prefix with "Dr. " or keep Arabic name clearly as written).
                - Convert Eastern Arabic digits (٠١٢٣٤٥٦٧٨٩) to standard digits 0-9.
                - Map each specialty clearly (Internal Medicine, General Surgery, Post-ICU, ICU, Urology, OB/GYN, Orthopedics, Cardiology, Neurology, Pulmonology, Nephrology, ENT, Pediatrics, Anesthesia, Vascular, etc. — or custom label if unique).
                - Extract exact Egyptian phone numbers (010..., 011..., 012..., 015...) or internal extensions WITHOUT guessing digits! If any digit is blurry, set confidence = "LOW_VERIFY".
                - Set role to "$defaultRole" unless a row clearly specifies otherwise.

                RETURN STRICT JSON ONLY:
                {
                  "shiftDateDetected": "string",
                  "notes": "string",
                  "residents": [
                    {
                      "name": "string",
                      "specialty": "string",
                      "phone": "string",
                      "role": "$defaultRole",
                      "notes": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY"
                    }
                  ]
                }
            """.trimIndent()

            val parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
                jpegPages.forEach { bytes ->
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        })
                    })
                }
            }
            val raw = callStructuredJsonWithFastFallback(
                apiKey = apiKey,
                primaryModel = model,
                parts = parts,
                availableModels = availableModels,
                onFallbackModel = onFallbackModel
            )
            val cleaned = extractJsonObject(raw)
            Result.success(json.decodeFromString(AiResidentScheduleResult.serializer(), cleaned))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    internal fun buildSbarPolishPrompt(rawSbar: String): String = """
        You are an expert hospital ward physician preparing a crystal-clear, safe shift handover for the incoming doctor.
        Refine the SBAR handover below into a tight, ultra-scannable WhatsApp-friendly format.
        STRICT RULES:
        - Preserve EVERY room number, patient name (keep Arabic names intact), exact vital sign, drug dose, pending lab/rad/blood, allergy, and monitoring task.
        - NEVER invent or omit any clinical detail or number.
        - Keep Critical, Post-ICU, and OR/Post-Op patients highlighted at the top.

        RAW SBAR:
        $rawSbar
    """.trimIndent()

    internal fun buildResidentsSchedulePrompt(defaultRole: String): String {
        val roleLabel = if (defaultRole == "CONSULTANT") {
            "On-Call Consultants / Specialists (الاستشاريين — لطلبات العرض)"
        } else {
            "On-Call Residents / Registrars (جدول النواب النبطشيين)"
        }
        return """
            You are extracting an Egyptian hospital's daily $roleLabel schedule from the attached photo(s) (printed table, WhatsApp screenshot, or handwritten list).
            Extract EVERY doctor row accurately — note that a single specialty often has MULTIPLE consultants listed (1st call, 2nd call, backup), so preserve ALL of them in order!
            - Preserve full names accurately (prefix with "Dr. " or keep Arabic name clearly as written).
            - Convert Eastern Arabic digits (٠١٢٣٤٥٦٧٨٩) to standard digits 0-9.
            - Map each specialty clearly (Internal Medicine, General Surgery, Post-ICU, ICU, Urology, OB/GYN, Orthopedics, Cardiology, Neurology, Pulmonology, Nephrology, ENT, Pediatrics, Anesthesia, Vascular, etc. — or custom label if unique).
            - Extract exact Egyptian phone numbers (010..., 011..., 012..., 015...) or internal extensions WITHOUT guessing digits! If any digit is blurry, set confidence = "LOW_VERIFY".
            - Set role to "$defaultRole" unless a row clearly specifies otherwise.

            RETURN STRICT JSON ONLY:
            {
              "shiftDateDetected": "string",
              "notes": "string",
              "residents": [
                {
                  "name": "string",
                  "specialty": "string",
                  "phone": "string",
                  "role": "$defaultRole",
                  "notes": "string",
                  "confidence": "HIGH | MEDIUM | LOW_VERIFY"
                }
              ]
            }
        """.trimIndent()
    }

    internal fun parseScheduleJson(rawResponse: String): AiResidentScheduleResult {
        val cleaned = repairMalformedOrTruncatedJson(extractJsonObject(rawResponse))
        val rawElem = json.parseToJsonElement(cleaned)
        val sanitized = sanitizeClinicalJson(rawElem)
        return json.decodeFromJsonElement(AiResidentScheduleResult.serializer(), sanitized)
    }

    /**
     * Streams a Gemini request (text, images, or native audio) over SSE with live `includeThoughts: true`,
     * official Gemini 4/3 `thinkingLevel` control, static `systemInstruction` (for 95% implicit caching),
     * backup API key rotation (separate free projects), health-tracker circuit breaker, TTFT watchdog +
     * HTTP/1.1 recovery, 503 exponential-backoff retry, and automatic multi-model cascade.
     * Returns `(outputText, thinkingText, usedModel)`.
     */
    internal suspend fun streamMultimodalWithCascade(
        apiKey: String,
        primaryModel: String,
        prompt: String,
        systemInstruction: String? = null,
        jpegPages: List<ByteArray> = emptyList(),
        audioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4",
        expectJson: Boolean = true,
        thinkingDepth: AiThinkingDepth = AiThinkingDepth.MEDIUM,
        availableModels: List<String> = emptyList(),
        backupApiKeys: List<String> = emptyList(),
        onStepLog: ((String) -> Unit)? = null,
        onThinkingDelta: ((String) -> Unit)? = null,
        onOutputChars: ((Int) -> Unit)? = null,
        onActiveModel: ((String) -> Unit)? = null
    ): Triple<String, String, String> = withContext(Dispatchers.IO) {
        val parts = buildJsonArray {
            add(buildJsonObject { put("text", prompt) })
            jpegPages.forEach { bytes ->
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", "image/jpeg")
                        put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                    })
                })
            }
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", audioMimeType)
                        put("data", Base64.encodeToString(audioBytes, Base64.NO_WRAP))
                    })
                })
            }
        }

        val allKeys = (listOf(sanitizeApiKey(apiKey)) + backupApiKeys.map(::sanitizeApiKey))
            .filter { it.length >= 8 }
            .distinct()
            .ifEmpty { listOf(sanitizeApiKey(apiKey)) }

        val cleanPrimary = primaryModel.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        var discovered = availableModels

        data class KeyModelCandidate(val model: String, val keyIndex: Int, val key: String) {
            val id: String get() = "$keyIndex|$model"
            val healthSlot: String
                get() = AiModelHealthTracker.slotKey("gemini", AiModelHealthTracker.keyFingerprint(key), model)
        }

        fun buildOrderedQueue(models: List<String>, badKeyIndices: Set<Int>, triedIds: Set<String>): MutableList<KeyModelCandidate> {
            val raw = mutableListOf<KeyModelCandidate>()
            // Try the user's chosen model across ALL keys (separate free projects!) BEFORE downgrading models!
            for (m in models) {
                for ((idx, k) in allKeys.withIndex()) {
                    if (idx in badKeyIndices) continue
                    val cand = KeyModelCandidate(m, idx, k)
                    if (cand.id !in triedIds) raw.add(cand)
                }
            }
            // Move healthy (non-cooling-down) slots ahead of recently overloaded/rate-limited slots
            return AiModelHealthTracker.prioritizeHealthy(raw, slotIdFor = { it.healthSlot }).toMutableList()
        }

        val triedIds = mutableSetOf<String>()
        val badKeyIndices = mutableSetOf<Int>()
        val initialModels = buildFastCandidateChain(cleanPrimary, discovered, maxCandidates = 5)
        var queue = buildOrderedQueue(initialModels, badKeyIndices, triedIds)
        val maxAttempts = (allKeys.size * 3).coerceIn(5, 10)
        val attemptErrors = mutableListOf<String>()
        var lastError: Throwable? = null
        var attempts = 0

        while (queue.isNotEmpty() && attempts < maxAttempts) {
            val cand = queue.removeAt(0)
            if (cand.id in triedIds || cand.keyIndex in badKeyIndices) continue
            triedIds.add(cand.id)
            attempts++

            onActiveModel?.invoke(cand.model)
            if (attempts > 1) {
                if (cand.keyIndex > 0) {
                    onStepLog?.invoke("تبديل تلقائي لمفتاح Gemini الاحتياطي #${cand.keyIndex + 1} (${cand.model})")
                } else {
                    onStepLog?.invoke("تجربة موديل Gemini بديل: ${cand.model} (عمق ${thinkingDepth.apiLevel})")
                }
            } else if (AiModelHealthTracker.isCoolingDown(cand.healthSlot)) {
                onStepLog?.invoke("تجربة ${cand.model} (كل المسارات تحت ضغط مؤقت)")
            }

            try {
                val (out, thoughts) = executeGeminiStreamSmart(
                    apiKey = cand.key,
                    model = cand.model,
                    systemInstruction = systemInstruction,
                    parts = parts,
                    expectJson = expectJson,
                    thinkingDepth = thinkingDepth,
                    onStepLog = onStepLog,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
                AiModelHealthTracker.recordSuccess(cand.healthSlot)
                return@withContext Triple(out, thoughts, cand.model)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                val msg = e.message.orEmpty()
                val keyTag = if (allKeys.size > 1) " [key#${cand.keyIndex + 1}]" else ""
                attemptErrors.add("${cand.model}$keyTag → ${msg.take(160)}")
                onStepLog?.invoke("تعذر ${cand.model}$keyTag: ${msg.take(120)}")

                val isAuth = msg.contains("(401)") || msg.contains("(403)")
                if (isAuth) {
                    badKeyIndices.add(cand.keyIndex)
                    queue.removeAll { it.keyIndex == cand.keyIndex }
                    if (queue.isEmpty()) throw e
                    continue
                }

                val isRateLimit = msg.contains("(429)") ||
                    msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                    msg.contains("quota", ignoreCase = true)
                val isOverloadOrStall = e is TtftStallException ||
                    e is SocketTimeoutException ||
                    e is EOFException ||
                    msg.contains("(503)") ||
                    msg.contains("(500)") ||
                    msg.contains("(502)") ||
                    msg.contains("(504)") ||
                    msg.contains("high demand", ignoreCase = true) ||
                    msg.contains("overloaded", ignoreCase = true) ||
                    msg.contains("UNAVAILABLE", ignoreCase = true)

                if (isRateLimit) {
                    val isDaily = msg.contains("per day", ignoreCase = true) ||
                        msg.contains("RPD", ignoreCase = true) ||
                        msg.contains("daily", ignoreCase = true)
                    AiModelHealthTracker.recordRateLimit(cand.healthSlot, isDailyQuota = isDaily)
                } else if (isOverloadOrStall) {
                    AiModelHealthTracker.recordTransientOverload(cand.healthSlot)
                }

                // On first failure, live-discover the models enabled on this key once
                if (attempts == 1 && discovered.isEmpty() && e !is java.net.UnknownHostException) {
                    discovered = listAvailableModels(cand.key).getOrNull().orEmpty()
                    if (discovered.isNotEmpty()) {
                        onStepLog?.invoke("الموديلات المتاحة على مفتاحك: ${discovered.take(5).joinToString(", ")}")
                        val betterModels = buildFastCandidateChain(cleanPrimary, discovered, maxCandidates = 6)
                        queue = buildOrderedQueue(betterModels, badKeyIndices, triedIds)
                    }
                }
            }
        }
        val combinedDetail = attemptErrors.joinToString(" | ")
        throw IllegalStateException("Gemini failed across $attempts attempt(s): $combinedDetail", lastError)
    }

    private suspend fun executeGeminiStreamSmart(
        apiKey: String,
        model: String,
        systemInstruction: String?,
        parts: JsonArray,
        expectJson: Boolean,
        thinkingDepth: AiThinkingDepth,
        onStepLog: ((String) -> Unit)?,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> {
        var stage = 0
        var dnsRetried = false
        var http1Retried = false
        var useHttp1 = false
        var transient503Retries = 0

        for (guard in 0..11) {
            val payload = buildStreamPayload(
                model = model,
                systemInstruction = systemInstruction,
                parts = parts,
                expectJson = expectJson,
                thinkingDepth = thinkingDepth,
                stage = stage
            )
            try {
                return executeGeminiStreamRequest(
                    apiKey = apiKey,
                    model = model,
                    payload = payload,
                    thinkingDepth = thinkingDepth,
                    expectJson = expectJson,
                    useHttp1 = useHttp1,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.UnknownHostException) {
                if (!dnsRetried) {
                    dnsRetried = true
                    delay(650)
                    continue
                }
                throw e
            } catch (e: IOException) {
                val msg = e.message.orEmpty()
                val shouldRetryHttp1 = !http1Retried && !useHttp1 && (
                    e is TtftStallException ||
                        e is EOFException ||
                        e is ProtocolException ||
                        e is SocketTimeoutException ||
                        e is InterruptedIOException ||
                        msg.contains("stream was reset", ignoreCase = true) ||
                        msg.contains("CANCEL", ignoreCase = true) ||
                        msg.contains("unexpected end of stream", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true)
                    )
                if (shouldRetryHttp1) {
                    http1Retried = true
                    useHttp1 = true
                    AiNetworkStack.evictPool(baseClient)
                    onStepLog?.invoke("فتح اتصال جديد مستقر (HTTP/1.1) لـ $model...")
                    delay(350)
                    continue
                }
                throw e
            } catch (e: IllegalStateException) {
                val msg = e.message.orEmpty()
                if (msg.contains("(400)") && stage < 4) {
                    stage++
                    continue
                }
                val isTransientOverload = msg.contains("(503)") ||
                    msg.contains("(500)") ||
                    msg.contains("(502)") ||
                    msg.contains("(504)") ||
                    msg.contains("high demand", ignoreCase = true) ||
                    msg.contains("overloaded", ignoreCase = true) ||
                    msg.contains("UNAVAILABLE", ignoreCase = true)
                // Official Google guidance: retry transient 503 high-demand spikes 2x with backoff BEFORE abandoning Helium/Hydrogen!
                if (isTransientOverload && transient503Retries < 2) {
                    transient503Retries++
                    val waitMs = if (transient503Retries == 1) 1500L else 3200L
                    val waitSecStr = if (transient503Retries == 1) "1.5" else "3.2"
                    onStepLog?.invoke("ضغط لحظي (503) على $model — إعادة المحاولة ($transient503Retries/2) خلال $waitSecStr ث...")
                    delay(waitMs)
                    continue
                }
                throw e
            }
        }
        throw IllegalStateException("Gemini stream failed for $model")
    }

    internal fun parseGeminiSseLine(
        line: String,
        thoughtBuf: StringBuilder,
        outputBuf: StringBuilder,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val data = trimmed.removePrefix("data:").trim()
        if (data.isEmpty() || data == "[DONE]") return null
        val root = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return null
        return extractGeminiJsonObjectParts(root, thoughtBuf, outputBuf, onThinkingDelta, onOutputChars)
    }

    private fun extractGeminiJsonObjectParts(
        root: JsonObject,
        thoughtBuf: StringBuilder,
        outputBuf: StringBuilder,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): String? {
        val blockReason = root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
        val candidates = root["candidates"]?.jsonArray ?: return blockReason?.let { "BLOCKED:$it" }
        val first = candidates.firstOrNull()?.jsonObject ?: return blockReason?.let { "BLOCKED:$it" }
        val finishReason = first["finishReason"]?.jsonPrimitive?.contentOrNull
        val respParts = first["content"]?.jsonObject?.get("parts")?.jsonArray
        if (respParts != null) {
            for (partEl in respParts) {
                val part = partEl.jsonObject
                val text = part["text"]?.jsonPrimitive?.contentOrNull ?: continue
                val isThought = part["thought"]?.jsonPrimitive?.booleanOrNull == true
                if (isThought) {
                    thoughtBuf.append(text)
                    onThinkingDelta?.invoke(text)
                } else {
                    outputBuf.append(text)
                    onOutputChars?.invoke(outputBuf.length)
                }
            }
        }
        return finishReason ?: blockReason
    }

    private suspend fun executeGeminiStreamRequest(
        apiKey: String,
        model: String,
        payload: JsonObject,
        thinkingDepth: AiThinkingDepth = AiThinkingDepth.MEDIUM,
        expectJson: Boolean = true,
        useHttp1: Boolean = false,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> = coroutineScope {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:streamGenerateContent?alt=sse"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", cleanKey)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val httpClient = streamClientFor(cleanModel, thinkingDepth, useHttp1 = useHttp1)
        val call = httpClient.newCall(request)
        val thoughtBuf = StringBuilder()
        val outputBuf = StringBuilder()
        val receivedFirstData = AtomicBoolean(false)
        val ttftTimedOut = AtomicBoolean(false)
        val ttftWatchdogSec = thinkingDepth.ttftWatchdogSec

        suspendCancellableCoroutine { cont ->
            // First-Byte (TTFT) Watchdog: disarms ONLY once the first SSE data/thought chunk or HTTP error arrives.
            // Prevents mobile hotspots from hanging silently for 50–185s with 0 bytes received!
            val watchdogJob = launch {
                delay(ttftWatchdogSec * 1000L)
                if (!receivedFirstData.get() && cont.isActive) {
                    ttftTimedOut.set(true)
                    call.cancel()
                    AiNetworkStack.evictPool(httpClient)
                    cont.resumeWithException(
                        TtftStallException("Gemini ($cleanModel) stalled with 0 bytes for ${ttftWatchdogSec}s.")
                    )
                }
            }

            fun disarmWatchdog() {
                if (receivedFirstData.compareAndSet(false, true)) {
                    watchdogJob.cancel()
                }
            }

            cont.invokeOnCancellation {
                watchdogJob.cancel()
                call.cancel()
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    watchdogJob.cancel()
                    AiNetworkStack.evictPool(httpClient)
                    if (!cont.isActive) return
                    if (ttftTimedOut.get()) {
                        cont.resumeWithException(
                            TtftStallException("Gemini ($cleanModel) stalled with 0 bytes for ${ttftWatchdogSec}s.")
                        )
                        return
                    }
                    val mapped = if (e is SocketTimeoutException ||
                        e is InterruptedIOException ||
                        e.message.orEmpty().contains("timeout", ignoreCase = true)
                    ) {
                        SocketTimeoutException("Gemini ($cleanModel) timed out (${e.javaClass.simpleName}: ${e.message}).")
                    } else e
                    cont.resumeWithException(mapped)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        if (resp.code !in 200..299) {
                            disarmWatchdog()
                            val bodyStr = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                            val errMsg = runCatching {
                                json.parseToJsonElement(bodyStr).jsonObject["error"]
                                    ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                            }.getOrNull()
                            val err = IllegalStateException("Gemini API Error (${resp.code}) on $cleanModel: ${errMsg ?: bodyStr.take(280)}")
                            if (cont.isActive) cont.resumeWithException(err)
                            return
                        }
                        val body = resp.body
                        if (body == null) {
                            disarmWatchdog()
                            if (cont.isActive) cont.resumeWithException(IllegalStateException("Gemini ($cleanModel) returned empty body."))
                            return
                        }
                        val trackedThinking: (String) -> Unit = { delta ->
                            disarmWatchdog()
                            onThinkingDelta?.invoke(delta)
                        }
                        val trackedChars: (Int) -> Unit = { count ->
                            disarmWatchdog()
                            onOutputChars?.invoke(count)
                        }
                        try {
                            var lastFinishReason: String? = null
                            val contentType = resp.header("Content-Type").orEmpty()
                            if (contentType.contains("application/json", ignoreCase = true) &&
                                !contentType.contains("event-stream", ignoreCase = true)
                            ) {
                                disarmWatchdog()
                                val raw = body.string()
                                val el = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                                if (el is JsonObject) {
                                    lastFinishReason = extractGeminiJsonObjectParts(el, thoughtBuf, outputBuf, trackedThinking, trackedChars)
                                } else if (el is JsonArray) {
                                    el.forEach { item ->
                                        if (item is JsonObject) {
                                            lastFinishReason = extractGeminiJsonObjectParts(item, thoughtBuf, outputBuf, trackedThinking, trackedChars) ?: lastFinishReason
                                        }
                                    }
                                }
                            } else {
                                val source = body.source()
                                while (!source.exhausted()) {
                                    if (!cont.isActive) {
                                        call.cancel()
                                        return
                                    }
                                    val line = source.readUtf8Line() ?: break
                                    if (line.trimStart().startsWith("data:")) {
                                        disarmWatchdog()
                                    }
                                    val fr = parseGeminiSseLine(line, thoughtBuf, outputBuf, trackedThinking, trackedChars)
                                    if (fr != null) lastFinishReason = fr
                                }
                            }
                            disarmWatchdog()
                            val finalOut = outputBuf.toString().trim()
                            if (finalOut.isBlank()) {
                                if (cont.isActive) {
                                    val reasonNote = lastFinishReason?.let { " [finishReason=$it]" } ?: ""
                                    cont.resumeWithException(
                                        IllegalStateException("Gemini ($cleanModel) returned empty output$reasonNote.")
                                    )
                                }
                            } else {
                                if (cont.isActive) cont.resume(finalOut to thoughtBuf.toString().trim())
                            }
                        } catch (t: Throwable) {
                            watchdogJob.cancel()
                            AiNetworkStack.evictPool(httpClient)
                            // Mid-stream salvage: if mobile network dropped after receiving substantial clinical JSON,
                            // auto-repair and salvage completed rooms rather than discarding 8 KB of OCR!
                            val partial = outputBuf.toString().trim()
                            val salvaged = if (partial.length >= 60 && expectJson) {
                                runCatching {
                                    val repaired = repairMalformedOrTruncatedJson(extractJsonObject(partial))
                                    val parsedObj = json.parseToJsonElement(repaired)
                                    parsedObj is JsonObject && parsedObj.isNotEmpty()
                                }.getOrDefault(false)
                            } else {
                                !expectJson && partial.length >= 40
                            }
                            if (salvaged && cont.isActive) {
                                cont.resume(partial to thoughtBuf.toString().trim())
                            } else if (cont.isActive) {
                                if (ttftTimedOut.get()) {
                                    cont.resumeWithException(
                                        TtftStallException("Gemini ($cleanModel) stalled with 0 bytes for ${ttftWatchdogSec}s.")
                                    )
                                } else {
                                    cont.resumeWithException(t)
                                }
                            }
                        }
                    }
                }
            })
        }
    }

    private suspend fun callStructuredJsonWithFastFallback(
        apiKey: String,
        primaryModel: String,
        parts: JsonArray,
        availableModels: List<String>,
        onFallbackModel: ((String) -> Unit)?
    ): String {
        val cleanPrimary = primaryModel.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        val candidates = buildFastCandidateChain(cleanPrimary, availableModels, maxCandidates = 4)
        var lastError: Throwable? = null
        for ((idx, modelName) in candidates.withIndex()) {
            if (idx > 0) onFallbackModel?.invoke(modelName)
            try {
                return executeGeminiStreamSmart(
                    apiKey = apiKey,
                    model = modelName,
                    systemInstruction = null,
                    parts = parts,
                    expectJson = true,
                    thinkingDepth = AiThinkingDepth.MEDIUM,
                    onStepLog = null,
                    onThinkingDelta = null,
                    onOutputChars = null
                ).first
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                val msg = e.message.orEmpty()
                if (msg.contains("(401)") || msg.contains("(403)")) throw e
            }
        }
        throw lastError ?: IllegalStateException("Gemini call failed.")
    }

    private suspend fun executeGeminiRequest(
        apiKey: String,
        model: String,
        payload: JsonObject,
        httpClient: OkHttpClient = ocrClient
    ): String {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", cleanKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val (code, bodyStr) = try {
            executeHttpCancellable(httpClient, request)
        } catch (e: IOException) {
            AiNetworkStack.evictPool(httpClient)
            val isTimeout = e is SocketTimeoutException ||
                e is InterruptedIOException ||
                e.message.orEmpty().contains("timeout", ignoreCase = true)
            if (isTimeout) {
                throw SocketTimeoutException(
                    "Model '$cleanModel' timed out (too slow)."
                )
            }
            throw e
        }

        if (code !in 200..299) {
            val errMsg = runCatching {
                json.parseToJsonElement(bodyStr).jsonObject["error"]
                    ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            throw IllegalStateException("Gemini API Error ($code): ${errMsg ?: bodyStr.take(220)}")
        }
        val root = json.parseToJsonElement(bodyStr).jsonObject
        val candidates = root["candidates"]?.jsonArray
            ?: throw IllegalStateException("Gemini returned no candidates.")
        val first = candidates.firstOrNull()?.jsonObject
            ?: throw IllegalStateException("Gemini returned empty response.")
        val respParts = first["content"]?.jsonObject?.get("parts")?.jsonArray
            ?: throw IllegalStateException("Gemini response had no content parts.")
        val nonThoughtParts = respParts.filter {
            it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true
        }
        val effectiveParts = nonThoughtParts.ifEmpty { respParts }
        return effectiveParts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("\n")
            .trim()
    }

    internal fun parseExtractionJson(rawResponse: String, sourceMode: String): AiExtractionResult {
        val extracted = extractJsonObject(rawResponse)
        val rawElem = runCatching { json.parseToJsonElement(extracted) }.getOrElse {
            val repaired = repairMalformedOrTruncatedJson(extracted)
            json.parseToJsonElement(repaired)
        }
        val sanitized = sanitizeClinicalJson(rawElem)
        val parsed = json.decodeFromJsonElement(AiExtractionResult.serializer(), sanitized)
        return parsed.copy(sourceMode = sourceMode)
    }

    /**
     * Character-level clinical JSON auto-repair engine:
     * Fixes every real-world LLM JSON glitch observed on long Arabic/English ward sheets without
     * altering valid string contents:
     * 1) Missing comma between objects (`}\n        {`), arrays (`]\n[`), or adjacent fields (`"a": 1\n"b": 2`)
     * 2) Trailing commas before `}` or `]`
     * 3) Raw unescaped newlines inside string literals
     * 4) Missing closing `]` before closing root `}` (or vice versa)
     * 5) Truncated EOF (mid-string, mid-key, after `:`, mid-keyword, or unclosed arrays/objects)
     * 6) Extra trailing commentary or duplicate root `{...}` appended after root `}` closes
     */
    internal fun repairMalformedOrTruncatedJson(raw: String): String {
        val src = raw.trim()
        val startIdx = src.indexOfFirst { it == '{' || it == '[' }
        if (startIdx < 0) return src

        val out = StringBuilder(src.length + 32)
        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        var inPrimitive = false
        var primitiveStartOutIdx = -1
        var endedValue = false
        var lastSig = '\u0000'
        var openedRoot = false

        fun deleteTrailingComma() {
            var idx = out.length - 1
            while (idx >= 0 && out[idx].isWhitespace()) idx--
            if (idx >= 0 && out[idx] == ',') {
                out.deleteCharAt(idx)
            }
        }

        fun insertMissingCommaIfNeeded() {
            if (endedValue && stack.isNotEmpty() &&
                lastSig != ',' && lastSig != ':' && lastSig != '{' && lastSig != '['
            ) {
                out.append(',')
                lastSig = ','
                endedValue = false
            }
        }

        var i = startIdx
        while (i < src.length) {
            val ch = src[i]
            if (inString) {
                when {
                    escaped -> {
                        out.append(ch)
                        escaped = false
                    }
                    ch == '\\' -> {
                        out.append(ch)
                        escaped = true
                    }
                    ch == '"' -> {
                        out.append(ch)
                        inString = false
                        endedValue = true
                        lastSig = '"'
                    }
                    ch == '\n' -> out.append("\\n")
                    ch == '\r' -> Unit
                    ch == '\t' -> out.append("\\t")
                    else -> out.append(ch)
                }
                i++
                continue
            }

            // Outside string
            if (ch.isWhitespace()) {
                if (inPrimitive) {
                    inPrimitive = false
                    endedValue = true
                }
                out.append(ch)
                i++
                continue
            }

            when (ch) {
                '{' -> {
                    if (openedRoot && stack.isEmpty()) break
                    if (inPrimitive) {
                        inPrimitive = false
                        endedValue = true
                    }
                    insertMissingCommaIfNeeded()
                    out.append('{')
                    stack.addLast('{')
                    openedRoot = true
                    endedValue = false
                    lastSig = '{'
                }
                '[' -> {
                    if (openedRoot && stack.isEmpty()) break
                    if (inPrimitive) {
                        inPrimitive = false
                        endedValue = true
                    }
                    insertMissingCommaIfNeeded()
                    out.append('[')
                    stack.addLast('[')
                    openedRoot = true
                    endedValue = false
                    lastSig = '['
                }
                '}' -> {
                    inPrimitive = false
                    deleteTrailingComma()
                    while (stack.isNotEmpty() && stack.last() == '[') {
                        out.append(']')
                        stack.removeLast()
                    }
                    if (stack.isNotEmpty() && stack.last() == '{') {
                        out.append('}')
                        stack.removeLast()
                        endedValue = true
                        lastSig = '}'
                        if (openedRoot && stack.isEmpty()) break
                    }
                }
                ']' -> {
                    inPrimitive = false
                    deleteTrailingComma()
                    while (stack.isNotEmpty() && stack.last() == '{') {
                        out.append('}')
                        stack.removeLast()
                    }
                    if (stack.isNotEmpty() && stack.last() == '[') {
                        out.append(']')
                        stack.removeLast()
                        endedValue = true
                        lastSig = ']'
                        if (openedRoot && stack.isEmpty()) break
                    }
                }
                '"' -> {
                    if (openedRoot && stack.isEmpty()) break
                    if (inPrimitive) {
                        inPrimitive = false
                        endedValue = true
                    }
                    insertMissingCommaIfNeeded()
                    out.append('"')
                    inString = true
                    escaped = false
                    endedValue = false
                }
                ':' -> {
                    inPrimitive = false
                    out.append(':')
                    endedValue = false
                    lastSig = ':'
                }
                ',' -> {
                    inPrimitive = false
                    // Avoid duplicate consecutive commas
                    if (lastSig != ',' && lastSig != '{' && lastSig != '[') {
                        out.append(',')
                        lastSig = ','
                    }
                    endedValue = false
                }
                else -> {
                    if (openedRoot && stack.isEmpty()) break
                    if (!inPrimitive) {
                        insertMissingCommaIfNeeded()
                        inPrimitive = true
                        primitiveStartOutIdx = out.length
                    }
                    out.append(ch)
                    lastSig = ch
                }
            }
            i++
        }

        // EOF Truncation Recovery
        if (inString) {
            if (escaped && out.isNotEmpty() && out[out.length - 1] == '\\') {
                out.deleteCharAt(out.length - 1)
            }
            out.append('"')
            inString = false
            endedValue = true
            lastSig = '"'
        }

        if (inPrimitive && primitiveStartOutIdx in 0 until out.length) {
            val token = out.substring(primitiveStartOutIdx).trim()
            val validPrimitive = token == "true" || token == "false" || token == "null" ||
                Regex("^-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?$").matches(token)
            if (!validPrimitive) {
                out.replace(primitiveStartOutIdx, out.length, "null")
                lastSig = 'l'
                endedValue = true
            }
            inPrimitive = false
        }

        // Trim trailing whitespace and dangling commas before closing open structures
        while (out.isNotEmpty() && out[out.length - 1].isWhitespace()) {
            out.deleteCharAt(out.length - 1)
        }
        if (out.isNotEmpty() && out[out.length - 1] == ',') {
            out.deleteCharAt(out.length - 1)
            while (out.isNotEmpty() && out[out.length - 1].isWhitespace()) {
                out.deleteCharAt(out.length - 1)
            }
        }

        if (stack.isNotEmpty() && stack.last() == '{' && out.isNotEmpty()) {
            val lastChar = out[out.length - 1]
            if (lastChar == ':') {
                out.append(" null")
            } else if (lastChar == '"') {
                // Check if this string is a dangling object key with no `: value`
                var k = out.length - 2
                while (k >= 0) {
                    if (out[k] == '"') {
                        var backslashes = 0
                        var b = k - 1
                        while (b >= 0 && out[b] == '\\') {
                            backslashes++
                            b--
                        }
                        if (backslashes % 2 == 0) break
                    }
                    k--
                }
                var prev = k - 1
                while (prev >= 0 && out[prev].isWhitespace()) prev--
                if (prev >= 0 && (out[prev] == '{' || out[prev] == ',')) {
                    out.append(": null")
                }
            }
        }

        while (stack.isNotEmpty()) {
            val open = stack.removeLast()
            out.append(if (open == '{') '}' else ']')
        }

        return out.toString()
    }

    private fun normalizeArabicDigits(s: String): String = buildString(s.length) {
        for (ch in s) {
            append(
                when (ch) {
                    in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                    in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                    '٫', '،' -> '.'
                    else -> ch
                }
            )
        }
    }

    /**
     * Makes clinical JSON deserialization indestructible against messy LLM outputs:
     * - Converts Eastern Arabic numerals ("٦١٥") and unit strings ("38Y", "84%", "37.2°C", "2L") to clean numbers
     * - Converts "true"/"false" strings to JSON booleans
     * - Joins String arrays into comma-separated strings when a String field is expected (e.g. `allergies: ["Sulfa", "Penicillin"]`)
     * - Wraps single scalars/objects into 1-item arrays when a List field is expected (e.g. `medicationsToStop: "Clexane"`)
     * - Unwraps `vitals: [{...}]` or drops `vitals: []` safely
     * - Drops null values on non-null List/String/Bool-default fields so kotlinx.serialization uses clean defaults
     */
    private fun sanitizeClinicalJson(elem: JsonElement): JsonElement {
        val intKeys = setOf(
            "roomNumber", "age", "bpSystolic", "bpDiastolic", "heartRate",
            "spo2", "respiratoryRate", "rbs", "gcs", "painScore", "dueInMinutes",
            "obGravida", "obNvdCount", "obCsCount", "obAbortionCount"
        )
        val floatKeys = setOf("oxygenLiters", "temperature")
        val boolKeys = setOf(
            "isPostIcu", "isNpo", "isIsolation", "isFallRisk", "isOnAnticoagulant",
            "obLiquorLeak", "obVaginalBleeding", "obAbdominalPain", "isSurgicalCase",
            "admissionSheetWritten", "consentSigned", "initialDrugSheetWritten",
            "vitalsChartUpdated", "postOpDrugSheetDone", "dischargeSummaryReady",
            "overwriteExistingFields", "isUrgent", "isCritical"
        )
        val listKeys = setOf(
            "globalWarnings", "roomUpdates", "vitalsList", "medications", "orders", "events", "tasks",
            "medicationsToStop", "medicationEdits", "orderUpdates", "completeTasksMatching", "residents"
        )
        val nonNullStringKeys = setOf(
            "sourceMode", "transcriptOrOcrSummary", "roomNumberRaw", "confidence",
            "sheetType", "drugName", "dose", "route", "frequency", "indication", "orderedBy", "verbatimText",
            "category", "title", "details", "urgency", "resultSummary",
            "eventType", "severity", "contactedPerson", "contactMode", "doctorResponse",
            "drugNameMatch", "orderTitleMatch", "name", "specialty", "phone", "role", "notes", "shiftDateDetected"
        )
        val nullableStringKeys = setOf(
            "patientName", "gender", "mrn", "specialty", "attendingDoctor", "attendingDoctorPhone",
            "residentDoctor", "residentPhone", "diagnosis", "careStatus", "acuity", "allergies",
            "comorbidities", "customTags", "bloodGroupRh", "lmpDateIso", "obstetricSummary",
            "obFetalMovement", "obNotes", "chiefComplaint", "historyNote", "pastMedicalHistory",
            "pastSurgicalHistory", "homeMedications", "examNote", "initialPlan", "ivAccess",
            "foleyCatheter", "linesDrainsNote", "fluidBalanceNotes", "procedureName", "surgeonName",
            "scheduledOrTime", "anesthesiaType", "postOpSummary", "admittedTime", "sentToOrTime",
            "returnedFromOrTime", "oxygenSupport", "avpu", "urineOutputNote", "recordedTime",
            "givenTime", "orderedTime", "startedTime", "endedTime", "eventTime", "endTime",
            "warningNote", "newDose", "newRoute", "newFrequency", "note", "newStatus",
            "consultDoctorName", "consultCallOutcome", "consultExpectedVisit"
        )

        return when (elem) {
            is JsonObject -> JsonObject(
                buildMap {
                    for ((k, v) in elem) {
                        when {
                            v is JsonNull -> {
                                // Drop null on non-null list/string/bool-with-default keys so defaults apply cleanly
                                if (k !in listKeys && k !in nonNullStringKeys && k != "overwriteExistingFields" && k != "isUrgent") {
                                    put(k, v)
                                }
                            }
                            k == "vitals" && v is JsonArray -> {
                                val firstObj = v.firstOrNull { it is JsonObject }
                                if (firstObj != null) {
                                    put(k, sanitizeClinicalJson(firstObj))
                                }
                                // Drop empty `vitals: []` cleanly
                            }
                            k in listKeys && v !is JsonArray -> {
                                // Wrap lone string/object in 1-item list (e.g. `"medicationsToStop": "Clexane"`)
                                if (v is JsonPrimitive && v.content.isBlank()) {
                                    put(k, JsonArray(emptyList()))
                                } else {
                                    put(k, JsonArray(listOf(sanitizeClinicalJson(v))))
                                }
                            }
                            (k in nonNullStringKeys || k in nullableStringKeys) && v is JsonArray -> {
                                // Join array of strings into clean comma-separated text (e.g. `allergies: ["Sulfa", "Penicillin"]`)
                                val joined = v.mapNotNull { item ->
                                    when (item) {
                                        is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                                        else -> item.toString()
                                    }
                                }.joinToString(", ")
                                if (joined.isNotBlank() || k in nonNullStringKeys) {
                                    put(k, JsonPrimitive(joined))
                                }
                            }
                            k in intKeys && v is JsonPrimitive -> {
                                val normalized = normalizeArabicDigits(v.content)
                                val parsedInt = normalized.toIntOrNull()
                                    ?: Regex("-?\\d+").find(normalized)?.value?.toIntOrNull()
                                if (parsedInt != null) {
                                    put(k, JsonPrimitive(parsedInt))
                                } else {
                                    put(k, JsonNull)
                                }
                            }
                            k in floatKeys && v is JsonPrimitive -> {
                                val normalized = normalizeArabicDigits(v.content)
                                val parsedFloat = normalized.toFloatOrNull()
                                    ?: Regex("-?\\d+(?:\\.\\d+)?").find(normalized)?.value?.toFloatOrNull()
                                if (parsedFloat != null) {
                                    put(k, JsonPrimitive(parsedFloat))
                                } else {
                                    put(k, JsonNull)
                                }
                            }
                            k in boolKeys && v is JsonPrimitive && v.isString -> {
                                when (v.content.trim().lowercase()) {
                                    "true", "yes", "1", "نعم" -> put(k, JsonPrimitive(true))
                                    "false", "no", "0", "لا" -> put(k, JsonPrimitive(false))
                                    else -> if (k != "overwriteExistingFields" && k != "isUrgent") {
                                        put(k, JsonNull)
                                    }
                                }
                            }
                            else -> put(k, sanitizeClinicalJson(v))
                        }
                    }
                }
            )
            is JsonArray -> JsonArray(elem.map { sanitizeClinicalJson(it) })
            else -> elem
        }
    }

    internal fun extractJsonObject(text: String): String {
        val trimmed = text.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        if (start < 0) return trimmed
        // Preserve full substring from first `{` even when truncated before final `}` so repairMalformedOrTruncatedJson can close it!
        val end = trimmed.lastIndexOf('}')
        return if (end > start && trimmed.substring(end + 1).trim().none { it == '{' || it == '[' || it == '"' || it == ':' }) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed.substring(start)
        }
    }

    internal fun buildClinicalExtractionPrompt(
        mode: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int?,
        knownDoctors: List<DoctorEntity> = emptyList(),
        paperSkill: HospitalPaperSkill = HospitalPaperSkill.AUTO_DETECT
    ): String {
        val sys = HospitalPaperSkillPrompts.buildStaticSystemInstruction(mode = mode, paperSkill = paperSkill)
        val usr = HospitalPaperSkillPrompts.buildDynamicUserContext(
            mode = mode,
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber,
            knownDoctors = knownDoctors
        )
        return "$sys\n\n$usr"
    }
}
