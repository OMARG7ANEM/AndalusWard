package com.andalushospital.warddoctor.ai

import android.util.Base64
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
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
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Direct REST client for Google Gemini Multimodal API (free tier available at aistudio.google.com).
 * Supports both new AQ. Authorization keys and standard AIza keys via x-goog-api-key header.
 * Features:
 * 1) High-precision Handwritten Clinical Paper / Handover Sheet OCR (Al-Andalus Hospital forms)
 * 2) Bilingual Egyptian Arabic + English Medical Voice Dictation (native audio understanding)
 * 3) Pasted / Typed Clinical Handover Text Parsing
 * 4) On-Call Residents & Consultants Schedule OCR
 * 5) SBAR Handover Polish
 */
class GeminiClinicalService {

    private val baseClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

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
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(105, TimeUnit.SECONDS)
        .build()

    /** Dedicated streaming SSE client for Pro / Helium / Hydrogen / Carbon models (deep reasoning + high-res OCR). */
    private val proStreamClient = baseClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(210, TimeUnit.SECONDS)
        .build()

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
        /** High-precision Pro / Helium / Hydrogen / Carbon models (preferred when user selects a high-tier model). */
        val PREFERRED_PRO_MODELS = listOf(
            "gemini-4-helium",
            "gemini-4-hydrogen",
            "gemini-pro-latest",
            "gemini-4-carbon",
            "gemini-2.5-pro",
            "gemini-3.1-pro",
            "gemini-3-pro"
        )

        /** Fast, high-availability models FIRST — avoids overloaded previews on free keys. */
        val PREFERRED_FAST_MODELS = listOf(
            "gemini-flash-lite-latest",
            "gemini-flash-latest",
            "gemini-2.5-flash-lite",
            "gemini-2.5-flash",
            "gemini-4-neon",
            "gemini-4-helium",
            "gemini-3.8-flash"
        )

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
     * Tests real generation accurately for BOTH Fast Flash models and High-Tier Pro / Helium / Hydrogen / Carbon models:
     * - Flash models use `thinkingBudget: 0` + 14s timeout for 0.7-2.5s verification.
     * - Pro / Helium / Hydrogen models CANNOT disable thinking (thinkingBudget=0 returns HTTP 400!), so they use
     *   `proTestClient` (45s cap) with `maxOutputTokens: 2048` and minimal `thinkingBudget: 128` (and fallback without thinkingConfig on 400).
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

            fun makePayload(thinkingBudget: Int?): JsonObject = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", "Reply with only the single word: OK") })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.0)
                    if (!heavy) {
                        put("maxOutputTokens", 32)
                    } else if (thinkingBudget != null) {
                        put("maxOutputTokens", 4096)
                    }
                    if (thinkingBudget != null) {
                        put("thinkingConfig", buildJsonObject { put("thinkingBudget", thinkingBudget) })
                    }
                })
            }

            try {
                executeGeminiRequest(cleanKey, cleanModel, makePayload(if (heavy) 128 else 0), testClient)
            } catch (e: IllegalStateException) {
                if (e.message.orEmpty().contains("(400)")) {
                    executeGeminiRequest(cleanKey, cleanModel, makePayload(null), testClient)
                } else {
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
        val cleaned = extractJsonObject(rawResponse)
        val rawElem = json.parseToJsonElement(cleaned)
        val sanitized = sanitizeClinicalJson(rawElem)
        return json.decodeFromJsonElement(AiResidentScheduleResult.serializer(), sanitized)
    }

    /**
     * Streams a Gemini request (text, images, or native audio) over SSE with live `includeThoughts: true`
     * and cascades across up to 4 fast models automatically on 503/429/404/timeout!
     * Returns `(outputText, thinkingText, usedModel)`.
     */
    internal suspend fun streamMultimodalWithCascade(
        apiKey: String,
        primaryModel: String,
        prompt: String,
        jpegPages: List<ByteArray> = emptyList(),
        audioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4",
        expectJson: Boolean = true,
        availableModels: List<String> = emptyList(),
        onStepLog: ((String) -> Unit)? = null,
        onThinkingDelta: ((String) -> Unit)? = null,
        onOutputChars: ((Int) -> Unit)? = null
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

        val cleanPrimary = primaryModel.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        var discovered = availableModels
        val tried = mutableSetOf<String>()
        val initialChain = buildFastCandidateChain(cleanPrimary, discovered, maxCandidates = 5)
        var queue = initialChain.toMutableList()
        val attemptErrors = mutableListOf<String>()
        var lastError: Throwable? = null
        var attempts = 0

        while (queue.isNotEmpty() && attempts < 5) {
            val candidate = queue.removeAt(0)
            if (candidate in tried) continue
            tried.add(candidate)
            attempts++

            if (attempts > 1) {
                onStepLog?.invoke("⚡ تجربة موديل Gemini بديل وأسرع: $candidate")
            }

            try {
                val (out, thoughts) = executeGeminiStreamSmart(
                    apiKey = apiKey,
                    model = candidate,
                    parts = parts,
                    expectJson = expectJson,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
                return@withContext Triple(out, thoughts, candidate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                val msg = e.message.orEmpty()
                attemptErrors.add("$candidate → ${msg.take(160)}")
                onStepLog?.invoke("⚠ فشل $candidate: ${msg.take(120)}")
                val isAuth = msg.contains("(401)") || msg.contains("(403)")
                if (isAuth) throw e

                // On first failure, live-discover the models enabled on this key once
                if (attempts == 1 && discovered.isEmpty() && e !is java.net.UnknownHostException) {
                    discovered = listAvailableModels(apiKey).getOrNull().orEmpty()
                    if (discovered.isNotEmpty()) {
                        onStepLog?.invoke("🔍 الموديلات المتاحة على مفتاحك: ${discovered.take(5).joinToString(", ")}")
                        val better = buildFastCandidateChain(cleanPrimary, discovered, maxCandidates = 6)
                            .filter { it !in tried }
                        queue = better.toMutableList()
                    }
                }
            }
        }
        val combinedDetail = attemptErrors.joinToString(" | ")
        throw IllegalStateException("Gemini failed across $attempts model(s): $combinedDetail", lastError)
    }

    private suspend fun executeGeminiStreamSmart(
        apiKey: String,
        model: String,
        parts: JsonArray,
        expectJson: Boolean,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> {
        val heavy = isHeavyReasoningModel(model)
        // thinkingMode: 2 = includeThoughts + budget, 1 = includeThoughts only (for Gemini 3/4 models using thinkingLevel), 0 = none
        var thinkingMode = 2
        var includeJsonMime = expectJson
        var dnsRetried = false

        for (attempt in 0..4) {
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", parts)
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", if (expectJson) 0.0 else 0.1)
                    if (includeJsonMime) {
                        put("responseMimeType", "application/json")
                    }
                    when (thinkingMode) {
                        2 -> put("thinkingConfig", buildJsonObject {
                            put("includeThoughts", true)
                            put("thinkingBudget", if (heavy) 4096 else 2048)
                        })
                        1 -> put("thinkingConfig", buildJsonObject {
                            put("includeThoughts", true)
                        })
                    }
                })
            }
            try {
                return executeGeminiStreamRequest(
                    apiKey = apiKey,
                    model = model,
                    payload = payload,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.UnknownHostException) {
                if (!dnsRetried) {
                    dnsRetried = true
                    kotlinx.coroutines.delay(650)
                    continue
                }
                throw e
            } catch (e: IllegalStateException) {
                val msg = e.message.orEmpty()
                if (msg.contains("(400)")) {
                    // Stage 1 -> drop explicit thinkingBudget while keeping includeThoughts (Gemini 3/4 Pro models)
                    // Stage 2 -> drop thinkingConfig altogether if model does not support thinking
                    if (thinkingMode > 0) {
                        thinkingMode--
                        continue
                    }
                    // Stage 3 -> drop responseMimeType if still 400
                    if (includeJsonMime) {
                        includeJsonMime = false
                        continue
                    }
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
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-flash-latest" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:streamGenerateContent?alt=sse"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", cleanKey)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val httpClient = if (isHeavyReasoningModel(cleanModel)) proStreamClient else streamClient
        val call = httpClient.newCall(request)
        val thoughtBuf = StringBuilder()
        val outputBuf = StringBuilder()

        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val mapped = if (e is java.net.SocketTimeoutException ||
                        e is java.io.InterruptedIOException ||
                        e.message.orEmpty().contains("timeout", ignoreCase = true)
                    ) {
                        java.net.SocketTimeoutException("Gemini ($cleanModel) timed out (${e.javaClass.simpleName}: ${e.message}).")
                    } else e
                    if (cont.isActive) cont.resumeWithException(mapped)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        if (resp.code !in 200..299) {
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
                            if (cont.isActive) cont.resumeWithException(IllegalStateException("Gemini ($cleanModel) returned empty body."))
                            return
                        }
                        try {
                            var lastFinishReason: String? = null
                            val contentType = resp.header("Content-Type").orEmpty()
                            if (contentType.contains("application/json", ignoreCase = true) &&
                                !contentType.contains("event-stream", ignoreCase = true)
                            ) {
                                // Fallback: handle non-SSE JSON object or JSON array cleanly
                                val raw = body.string()
                                val el = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                                if (el is JsonObject) {
                                    lastFinishReason = extractGeminiJsonObjectParts(el, thoughtBuf, outputBuf, onThinkingDelta, onOutputChars)
                                } else if (el is JsonArray) {
                                    el.forEach { item ->
                                        if (item is JsonObject) {
                                            lastFinishReason = extractGeminiJsonObjectParts(item, thoughtBuf, outputBuf, onThinkingDelta, onOutputChars) ?: lastFinishReason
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
                                    val fr = parseGeminiSseLine(line, thoughtBuf, outputBuf, onThinkingDelta, onOutputChars)
                                    if (fr != null) lastFinishReason = fr
                                }
                            }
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
                            if (cont.isActive) cont.resumeWithException(t)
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
                return executeGeminiStreamSmart(apiKey, modelName, parts, expectJson = true, null, null).first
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
            val isTimeout = e is java.net.SocketTimeoutException ||
                e is java.io.InterruptedIOException ||
                e.message.orEmpty().contains("timeout", ignoreCase = true)
            if (isTimeout) {
                throw java.net.SocketTimeoutException(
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
        val cleaned = extractJsonObject(rawResponse)
        val rawElem = json.parseToJsonElement(cleaned)
        val sanitized = sanitizeClinicalJson(rawElem)
        val parsed = json.decodeFromJsonElement(AiExtractionResult.serializer(), sanitized)
        return parsed.copy(sourceMode = sourceMode)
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
     * - Drops null values on non-null List/String fields so kotlinx.serialization uses clean defaults
     */
    private fun sanitizeClinicalJson(elem: kotlinx.serialization.json.JsonElement): kotlinx.serialization.json.JsonElement {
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

        return when (elem) {
            is JsonObject -> kotlinx.serialization.json.JsonObject(
                buildMap {
                    for ((k, v) in elem) {
                        when {
                            v is kotlinx.serialization.json.JsonNull -> {
                                // Drop null on non-null list/string/bool-with-default keys so defaults apply cleanly
                                if (k !in listKeys && k !in nonNullStringKeys && k != "overwriteExistingFields" && k != "isUrgent") {
                                    put(k, v)
                                }
                            }
                            k in intKeys && v is kotlinx.serialization.json.JsonPrimitive -> {
                                val normalized = normalizeArabicDigits(v.content)
                                val parsedInt = normalized.toIntOrNull()
                                    ?: Regex("-?\\d+").find(normalized)?.value?.toIntOrNull()
                                if (parsedInt != null) {
                                    put(k, kotlinx.serialization.json.JsonPrimitive(parsedInt))
                                } else {
                                    put(k, kotlinx.serialization.json.JsonNull)
                                }
                            }
                            k in floatKeys && v is kotlinx.serialization.json.JsonPrimitive -> {
                                val normalized = normalizeArabicDigits(v.content)
                                val parsedFloat = normalized.toFloatOrNull()
                                    ?: Regex("-?\\d+(?:\\.\\d+)?").find(normalized)?.value?.toFloatOrNull()
                                if (parsedFloat != null) {
                                    put(k, kotlinx.serialization.json.JsonPrimitive(parsedFloat))
                                } else {
                                    put(k, kotlinx.serialization.json.JsonNull)
                                }
                            }
                            k in boolKeys && v is kotlinx.serialization.json.JsonPrimitive && v.isString -> {
                                when (v.content.trim().lowercase()) {
                                    "true", "yes", "1", "نعم" -> put(k, kotlinx.serialization.json.JsonPrimitive(true))
                                    "false", "no", "0", "لا" -> put(k, kotlinx.serialization.json.JsonPrimitive(false))
                                    else -> if (k != "overwriteExistingFields" && k != "isUrgent") {
                                        put(k, kotlinx.serialization.json.JsonNull)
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
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    internal fun buildClinicalExtractionPrompt(
        mode: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int?,
        knownDoctors: List<DoctorEntity> = emptyList()
    ): String {
        val rosterText = if (activeCharts.isEmpty()) {
            "No patients currently recorded on ${activeFloor.title}."
        } else {
            activeCharts.joinToString("\n") { c ->
                val p = c.patient
                val meds = c.activeDrugSheet.joinToString(", ") { "${it.drugName} ${it.dose} ${it.frequency}".trim() }
                val pending = c.pendingOrders.joinToString(", ") { "${it.category.shortLabel}:${it.title}" }
                val openT = c.openTasks.joinToString(", ") { it.title }
                buildString {
                    append("- Room ${p.roomNumber}: ${p.fullName} | ${p.age}${p.gender.shortLabel} | ${c.displaySpecialty}")
                    if (p.isPostIcu) append(" [POST-ICU]")
                    append(" | Attending: ${p.attendingDoctorName}")
                    if (p.residentName.isNotBlank()) append(" | Resident: ${p.residentName}")
                    append(" | Dx: ${p.primaryDiagnosis}")
                    if (meds.isNotBlank()) append(" | Active Meds: [$meds]")
                    if (pending.isNotBlank()) append(" | Pending Orders: [$pending]")
                    if (openT.isNotBlank()) append(" | Open Tasks: [$openT]")
                }
            }
        }

        val knownConsultants = knownDoctors
            .filter { it.role == DoctorRole.CONSULTANT }
            .distinctBy { it.name.trim().lowercase() }
            .take(40)
        val knownResidents = knownDoctors
            .filter { it.role == DoctorRole.RESIDENT }
            .distinctBy { it.name.trim().lowercase() }
            .take(40)
        val doctorsDirectorySection = buildString {
            if (knownConsultants.isNotEmpty() || knownResidents.isNotEmpty()) {
                appendLine()
                appendLine("HOSPITAL DOCTORS DIRECTORY (USE THIS TO AVOID SWAPPING CONSULTANT vs RESIDENT & SPELL NAMES EXACTLY):")
                if (knownConsultants.isNotEmpty()) {
                    appendLine("- KNOWN CONSULTANTS / ATTENDING DOCTORS (الاستشاريين — go ONLY in `attendingDoctor`):")
                    appendLine("  " + knownConsultants.joinToString(" | ") { "${it.name} (${it.specialty.label})" })
                }
                if (knownResidents.isNotEmpty()) {
                    appendLine("- KNOWN RESIDENTS (النواب — go ONLY in `residentDoctor`, NEVER in `attendingDoctor`!):")
                    appendLine("  " + knownResidents.joinToString(" | ") { "${it.name} (${it.specialty.label})" })
                }
            }
        }

        val floorLayout = allFloors.joinToString("; ") { "${it.title}: rooms ${it.roomRangeLabel}" }
        val focusNote = if (focusRoomNumber != null) {
            "IMPORTANT: The doctor initiated this specifically for Room $focusRoomNumber. Unless the input explicitly switches to another room, assign entries to Room $focusRoomNumber."
        } else {
            "The input may reference ONE or MULTIPLE rooms on ${activeFloor.title} (rooms ${activeFloor.roomRangeLabel}, or another floor if clearly written on the sheet such as 1001-1016). Match each item carefully by spoken/written room number (e.g., 504, 'خمسة زيرو أربعة', 'أوضة 4' -> ${activeFloor.roomBase + 4}) OR by patient name from the active roster."
        }

        val modeDirective = when (mode) {
            "PAPER_SCAN" -> """
                TASK: Carefully examine the attached handwritten/printed Egyptian hospital paper form photo from Al-Andalus Hospital (مستشفى الأندلس) or any similar ward. Photos may be rotated/sideways, stamped, or shadowed — read every orientation carefully.

                AL-ANDALUS HOSPITAL FORM RECOGNITION & MAPPING (detect the form type automatically):
                1. **تسليم وتسلم الأطباء (Doctors SBAR Handover Sheet)** — often landscape:
                   - Header has `اسم المريض`, `رقم الملف الطبي` (MRN), `القسم المعالج`, circled Age (e.g. `38Y`), circled Room (e.g. `615`), Attending (`أ.د/...` / `الطبيب المعالج` / `الاستشاري`), and margin status tags (`NPO`, `U.C` = Urinary Catheter/Foley, `Ryle` = NG tube, `Colostomy`, `S.D`/`ND` -> put catheters/drains in `linesDrainsNote`, set `isNpo: true` if `NPO`).
                   - CRITICAL ON HANDOVER SHEETS: The signatures/names labeled `الطبيب المسلم` (handing-over doctor), `الطبيب المستلم` (receiving doctor), or `النائب` / `الطبيب المقيم` are NOT the patient's Consultant (`attendingDoctor`)! Put the case's Consultant (`أ.د/...` / `الطبيب المعالج`) in `attendingDoctor` and the specialty Resident (`النائب`) in `residentDoctor`!
                   - Sections: `I-Identification` -> `diagnosis`; `S-Situation` -> timeline `events` + blood/nebulizers/status changes; `B-Background` (`M:` Medical e.g. `BA +ve`, `S:` Surgical) -> `comorbidities`/`historyNote`; `A-Assessment` -> `examNote`; `R-Recommendation` (`م.ع` = مطلوب عمل, `ع.م` = عمل) -> `orders` & `tasks`!
                2. **تعليمات الطبيب / Doctor's Order Sheet** — 3 columns (`التاريخ/Date` | `تعليمات الطبيب / Doctor's Order` | `الفحوصات`):
                   - Center column drugs -> `medications`: convert Egyptian Arabic dosing (`٢ بخة صباحاً و٢ بخة مساءً` -> BD, `مرة يومياً مساءً` -> OD, `كل ١٢ ساعة بعد الأكل` -> q12h, `×2` -> BD, `مرة واحدة` -> `ONCE_SHEET`).
                   - Left `الفحوصات` column (e.g. `م.ع رسم قلب، إنزيمات قلب كل ٦ ساعات`, `سونار بطن وحوض`) -> `orders` (`LAB` or `RADIOLOGY`).
                3. **Radiology Order** — printed multi-column checklist (`Ultra Sound`, `Doppler`, `Breast Images`, `CT Scan`, `CT Angio`, `Bone Mineral Density`, `Fluoroscopy`, `MRI`, `Digital X-ray`, `ISOTOP SCane`) + bottom `Other:` handwritten box (`EchoCardiography`, `X-Ray`, `CT Brain/Chest`, `PAUS` = Pelvi-Abdominal US, `Echo`) -> extract ALL ticked checkboxes AND handwritten `Other:` studies as `RADIOLOGY` orders, plus top header patient/MRN/attending doctor.
                4. **ADMISSION SHEET** — top grid (`DATE`, `TIME`, `NAME OF PATIENT`, `AGE`, `SEX`, `MEDICAL RECORD NO.`, `CONSULTANT` -> `attendingDoctor`, `RESIDENT ON ADM.` -> `residentDoctor`, `VITAL SIGNS: TEMP, PULSE, B/P, RESP, SpO2`) + `CHIEF COMPLAINT/S`, `PRESENT HISTORY`, `Past History (Diseases/Operations/Drug)`, `PHYSICAL FINDINGS`, `MEDICATIONS: R/` (note doctors write `BA: +ve/-ve` = Bronchial Asthma, `DA:` = Drug Allergy, `BL.T:` = Blood Transfusion), `DIAGNOSIS / PROBLEMS`, `INVEST. ORDERED`.
                5. **MEDICAL SHEET (Only once / Pre-Medication / As needed — علاج مرة واحدة فقط / عند اللزوم)**:
                   - ALL drugs on this sheet MUST use `sheetType: "ONCE_SHEET"` (recognize Arabic drug spellings: `إبيفيناك`=Epifenac, `كليكسان`=Clexane, `سيفوتاكس`=Cefotaxime, `برفالجان`=Perfalgan, `نالوفين`=Nalbuphine, `لازيكس`=Lasix, `كونترولوك`=Controloc, `كولشيسين`=Colchicine).
                6. **طلب نقل دم / REQUEST FOR BLOOD TRANSFUSION**:
                   - Header (`Unit Floor`, `Patient Name`, `Age`, `Sex`, `Patient Number`, `Physician Surgeon`) + handwritten units (e.g. `واحد كيس دم مكدس + واحد كيس بلازما بشرية بعد عمل التوافق للفصيلة` = `1 Unit Packed RBCs + 1 Unit FFP (Cross-Match)`), `Degree of URGENCY` (`Desperate`->`STAT`, `Urgent`->`URGENT`, `Non Urgent`/`Reserve For Operation`->`ROUTINE`) -> `OrderCategory: "BLOOD"`.
                7. **LAB.REQUEST** — printed numbered test code table (CBC 338, Hb 568, ABO.Rh 653, LFT 448, KFT 595, PT/INR 473, PTT 455, Troponin I 335, ABG 303, CRP 488, Procalcitonin 562, D-Dimer 786) + ticked tests + handwritten `OTHERS` box (e.g. `CBC, PT-PTT-INR, CRP, Lipid, LFT-RFT, Pro BNP`, `تحاليل ما قبل العملية`) -> `OrderCategory: "LAB"`.
                8. **تذكرة صرف أدوية مخدرة (Narcotic / Controlled Drug Ticket)**:
                   - Extract Serial No., Patient Name, Age, Room Number, Attending Doctor, Diagnosis, and prescribed narcotic with quantity (e.g. `أمبول نالوفين واحد فقط لا غير` -> `Nalbuphine 1 ampoule`, Morphine, Pethidine) into `ONCE_SHEET` with `indication: "Controlled / Narcotic Ticket"`.
                9. **تقرير طبي (Medical / Discharge Report)**:
                   - Extract Patient Name, Age, MRN, Department, Final Diagnosis, treatment course into `diagnosis`/`historyNote`; if it states discharge (`خروج تحسن بأمر الاستشاري`), set `careStatus: "DISCHARGE_PLANNED"`.
                10. **Personal Ward Doctor Paper Sheet (ورقة الدور الشخصية)**:
                   - Often divided into boxes by circled room numbers (`1009`, `1005`, `1004`, `1006`, `1011`...), circled department (`باطنة`, `جراحة`, `عمليات`), Patient Name, Consultant (`أ.د/...`), checkbox bullets (`☐` -> `tasks`), starred diagnosis/vitals (`★ الأكسجين 93%`, `ضغطها عالي`), and lines (`مركبة: Jugular, U.C, CVC, Ryle, Venturi 24%, Nasal 2L`, `NPO`).

                HANDWRITING, ARABIC NAMES & DIGIT PRECISION RULES (CRITICAL):
                - **NEVER GUESS OR ALTER ARABIC NAMES**: Read every Arabic patient name and doctor name LETTER-BY-LETTER exactly in Arabic script as written (e.g., `سناء محمد عباس`, `شاهد شاكر إبراهيم`, `أنهار محمود موسى`, `أ.د/ هاني الصادق`, `أ.د/ وحيد شومان`). Do NOT anglicize Arabic names, and do NOT substitute a different common name! If any letter is smudged/ambiguous, set `confidence: "LOW_VERIFY"` and add a warning note.
                - **DOUBLE-CHECK EVERY SINGLE DIGIT**: Carefully distinguish Eastern Arabic numerals (`٠=0, ١=1, ٢=2, ٣=3, ٤=4, ٥=5, ٦=6, ٧=7, ٨=8, ٩=9`) — especially `٠` vs `٥`, `٢` vs `٣`, `٦` vs `٩`, `٧` vs `٨`. Convert all digits to standard Western `0-9` for room numbers, ages, MRN, vitals, and doses. Always put the exact raw room string read from the sheet in `roomNumberRaw`.
                - **STRICT ROLE SEPARATION — CONSULTANT vs RESIDENT vs CONSULT DOCTOR**:
                  * `attendingDoctor` = ONLY the **Consultant / Attending Physician** (`أ.د/...`, `استشاري`, `الطبيب المعالج`, `CONSULTANT`, `حالة د/...`, `تبع د/...`).
                  * `residentDoctor` = ONLY the **Resident / Registrar** (`النائب`, `نائب...`, `الطبيب المقيم`, `التوقيع باسم النائب`, `RESIDENT ON ADM.`). NEVER put a Resident in `attendingDoctor`, and NEVER put an `أ.د/` Consultant in `residentDoctor`!
                  * **Consult Doctors** (`عرض دكتور...`, `دكتور الألم هيمر عليها أ.د/...`, `مرور دكتور العلاج الطبيعي`) go into `orders` (`category: "CONSULT"`) or `tasks` — NEVER overwrite `attendingDoctor` with a consult doctor!
                  * **Handover Ward Doctors** (`الطبيب المسلم` / `الطبيب المستلم`) are shift doctors — NEVER put them in `attendingDoctor`!
                - Understand Egyptian hospital shorthand: `م.ع` = مطلوب عمل (required order/task), `ع.م` = عمل (perform order), `أ.د/` = Prof/Consultant, `د/ النائب` = Resident, `PAUS` = Pelvi-Abdominal US, `U.C` = Foley catheter, `Ryle` = NG tube, `BA` = Bronchial Asthma, `DA` = Drug Allergy, `BL.T` = Blood Transfusion, `C/O`, `O/E`, `GCS`, `DCL`, `NPO`, `UOP`, `PRBCs`, `FFP`, `DJ stent`, and common Egyptian brand/generic drugs (Perfalgan, Controloc, Clexane, Lasix, Unasyn, Ketolac, Zofran, Augmentin, Ceftriaxone, Cefotaxime, Farcolin, Atrovent, Pulmicort/Pilocort, Breztri, Telfast, Solu-Medrol, Dexamethasone, Actrapid, Lantus, Plavix, Meropenem, Nalbuphine, Colchicine, Erastapex).
                - Identify the detected form name at the top of `transcriptOrOcrSummary` followed by a complete line-by-line transcription.
            """.trimIndent()
            "VOICE_DICTATION" -> """
                TASK: Listen carefully to the attached voice recording by an Egyptian hospital ward doctor.
                BILINGUAL CODE-SWITCHING RULES:
                - The doctor speaks natural Egyptian Arabic freely mixed with English medical terminology (e.g. "غرفة خمسمية وواحد عم أحمد ضغطه مية وستين على مية واديناله Lasix 40mg IV في شيت الـ Once وكلمت دكتور خالد قال نعمل Troponin و ECG ونتابع الضغط بعد ساعة").
                - Put an accurate verbatim bilingual transcript in `transcriptOrOcrSummary`.
                - Convert spoken Arabic numbers into exact numeric values (e.g. "مية وعشرين على تمانين" -> bpSystolic: 120, bpDiastolic: 80; "غرفة خمسة زيرو أربعة" -> roomNumber: 504; "أوضة أربعة" on Floor 5 -> 504).
                - Resolve patient names spoken in Arabic (even partial names like "عم أحمد" or "مدام فاطمة") against the Active Floor Roster below.
                - Strictly separate Consultant/Attending (`أ.د/...`, `استشاري`, `الحالة تبع د/...`) -> `attendingDoctor` vs Resident (`النائب د/...`) -> `residentDoctor`.
            """.trimIndent()
            else -> """
                TASK: Parse the clinical handover / shift note text (Arabic, English, or mixed) into exact structured room updates.
                Put a brief summary of parsed input in `transcriptOrOcrSummary`.
                Strictly separate Consultant/Attending (`أ.د/...`, `استشاري`, `الطبيب المعالج`) -> `attendingDoctor` vs Resident (`النائب`, `الطبيب المقيم`) -> `residentDoctor`, and keep Arabic names verbatim in Arabic script.
            """.trimIndent()
        }

        return """
            You are a clinical medical documentation AI assisting a Ward Doctor (طبيب دور) at an Egyptian hospital.
            $modeDirective

            PATIENT SAFETY IS LIFE-OR-DEATH ("حياة بني آدمين"):
            1. NEVER guess, hallucinate, or invent a patient name, doctor name, medication name, dose, unit, route, frequency, vital sign, or room number.
            2. If ANY handwriting, spoken word, name, drug dose, frequency, or room number is smudged, ambiguous, cut off, or even slightly uncertain:
               - Set `confidence` to "LOW_VERIFY"
               - Write a clear clinical alert in `warningNote` (e.g., "Handwriting unclear: room could be 1004 or 1009 — VERIFY ON ORIGINAL SHEET")
               - Include exact raw reading in `verbatimText`.
            3. Correctly separate medications into:
               - "DRUG_SHEET" = standing / regular / recurring orders (OD, BD, TDS, q6h, q8h, q12h, infusions, sliding scale)
               - "ONCE_SHEET" = single-dose / STAT / one-time orders ("once", "مرة واحدة", "وانس", "STAT", bolus)
            4. Correctly categorize clinical requests into:
               - "LAB" (CBC, RFT, LFT, Electrolytes, ABG, Troponin, CRP, INR, RBS, Cultures, etc.)
               - "RADIOLOGY" (X-Ray, CXR, US, CT, MRI, ECG, Echo, Doppler)
               - "BLOOD" (Packed RBCs, FFP, Platelets, Grouping & Cross-Match)
               - "CONSULT" (Cardiology, Nephrology, ICU, Pain, Physiotherapy, Anesthesia, etc.)
            5. EDITING / UPDATING EXISTING PATIENT DATA:
               - If the doctor explicitly asks to EDIT, CORRECT, or CHANGE an already-recorded value ("عدّل التشخيص", "صحح وقت نزول العمليات", "الحالة مش NPO خلاص", "غيّر الدكتور"), set `overwriteExistingFields: true` and provide ONLY the fields to change!
               - If the doctor asks to STOP an existing medication ("وقّف الـ Clexane"), add the drug name to `medicationsToStop`.
               - If the doctor asks to CHANGE the dose/route/frequency of an existing medication ("عدّل جرعة الـ Lasix لـ 20mg"), add an entry in `medicationEdits`.
               - If the doctor reports a RESULT or STATUS UPDATE for an EXISTING pending Lab/Rad/Blood/Consult ("نتيجة التروبونين طلعت سلبية", "دكتور القلب رد وقال هيمر الساعة 6", "كيس الدم خلص الساعة 6 ونص"), put it in `orderUpdates` instead of creating a duplicate order!
               - If the doctor says an open task/reminder is finished, put keywords in `completeTasksMatching`.
            6. CRITICAL — EXACT CLINICAL TIMESTAMPS & DURATIONS:
               - Current local clock time right now is: ${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime24(System.currentTimeMillis())} (${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime12(System.currentTimeMillis())}).
               - Convert any spoken/written time ("الساعة 10 الصبح", "اتنين ونص الضهر", "من 4 لـ 6 ونص", "من نص ساعة") into 24-hour "HH:mm" in the corresponding time fields.
            7. Preserve Arabic patient & doctor names verbatim in Arabic script and write clinical terms clearly in English. NEVER swap `attendingDoctor` (Consultant) with `residentDoctor` (Resident).
            8. COMPLETE DETAIL EXTRACTION: Capture EVERY clinical detail present — attending doctor/consultant name & phone (`أ.د/...`, `حالة دكتور...`), resident doctor (`النائب`), MRN, full vitals (BP, HR, SpO2, O2, Temp, RR, RBS, GCS, Pain, UOP — use `vitalsList` if multiple timed vital sets exist), Blood Group & Rh (`O+`, `O-`, `A-`, etc.), OB/GYN details (LMP, Gravida, NVD, C/S, Abortion, liquor leak, bleeding, pain, fetal movement), Chief Complaint, HPI, Past Medical/Surgical history, Home Meds, Physical Exam, Plan, IV Access, Foley catheter, Drains, Fluid Balance, Surgical procedure/surgeon/anesthesia/OR times/Post-Op summary, allergies, comorbidities, NPO/Isolation/Fall Risk/Anticoagulant flags, paper chart flags, meds (Drug Sheet vs Once Sheet), orders, events, and To-Do tasks. NEVER fabricate any field not present in the input — leave absent fields null.

            HOSPITAL CONTEXT:
            - Active Floor: ${activeFloor.title} (Rooms ${activeFloor.roomRangeLabel}, prefix ${activeFloor.roomBase})
            - All Hospital Floors: $floorLayout
            - $focusNote
            $doctorsDirectorySection
            ACTIVE FLOOR ROSTER (WITH EXISTING ACTIVE MEDS, PENDING ORDERS & TASKS):
            $rosterText

            RETURN STRICT JSON ONLY matching this exact schema (no markdown fences, no extra prose):
            {
              "sourceMode": "$mode",
              "transcriptOrOcrSummary": "string",
              "globalWarnings": ["string"],
              "roomUpdates": [
                {
                  "roomNumber": 501,
                  "roomNumberRaw": "501",
                  "overwriteExistingFields": false,
                  "patientName": "string or null",
                  "age": 60,
                  "gender": "MALE | FEMALE | null",
                  "mrn": "string or null",
                  "specialty": "INTERNAL_MEDICINE | GENERAL_SURGERY | POST_ICU | UROLOGY | OB_GYN | ORTHOPEDICS | CARDIOLOGY | NEUROLOGY | PULMONOLOGY | NEPHROLOGY | ENT | VASCULAR | ONCOLOGY | PEDIATRICS | custom label | null",
                  "isPostIcu": true,
                  "attendingDoctor": "string or null (Consultant / Attending Physician name)",
                  "attendingDoctorPhone": "string or null",
                  "residentDoctor": "string or null (Resident / Sign-Under Doctor name)",
                  "residentPhone": "string or null",
                  "diagnosis": "string or null",
                  "careStatus": "ADMITTED | PRE_OP | IN_OR | POST_OP | DISCHARGE_PLANNED | null",
                  "acuity": "STABLE | WATCH | CRITICAL | null",
                  "allergies": "string or null",
                  "comorbidities": "string or null",
                  "customTags": "string or null",
                  "isNpo": false,
                  "isIsolation": false,
                  "isFallRisk": false,
                  "isOnAnticoagulant": false,
                  "bloodGroupRh": "O+ | O- | A+ | A- | B+ | B- | AB+ | AB- | null",
                  "lmpDateIso": "YYYY-MM-DD or DD/MM/YYYY or null",
                  "obstetricSummary": "e.g. G3 P2+0 (2 C/S) or null",
                  "obGravida": null,
                  "obNvdCount": null,
                  "obCsCount": null,
                  "obAbortionCount": null,
                  "obLiquorLeak": null,
                  "obVaginalBleeding": null,
                  "obAbdominalPain": null,
                  "obFetalMovement": "Good | Reduced | Absent | null",
                  "obNotes": "string or null",
                  "chiefComplaint": "string or null",
                  "historyNote": "string or null (HPI)",
                  "pastMedicalHistory": "string or null",
                  "pastSurgicalHistory": "string or null",
                  "homeMedications": "string or null",
                  "examNote": "string or null (Physical Exam)",
                  "initialPlan": "string or null",
                  "ivAccess": "string or null (e.g. 18G R forearm / CVP)",
                  "foleyCatheter": "string or null (e.g. Foley 16Fr clear urine)",
                  "linesDrainsNote": "string or null (Ryle, drains, colostomy, chest tube)",
                  "fluidBalanceNotes": "string or null",
                  "isSurgicalCase": null,
                  "procedureName": "string or null",
                  "surgeonName": "string or null",
                  "scheduledOrTime": "HH:mm or null",
                  "anesthesiaType": "General | Spinal | Epidural | Regional | Local | null",
                  "postOpSummary": "string or null",
                  "admittedTime": "HH:mm or null",
                  "sentToOrTime": "HH:mm or null",
                  "returnedFromOrTime": "HH:mm or null",
                  "admissionSheetWritten": null,
                  "consentSigned": null,
                  "initialDrugSheetWritten": null,
                  "vitalsChartUpdated": null,
                  "postOpDrugSheetDone": null,
                  "dischargeSummaryReady": null,
                  "vitals": {
                    "bpSystolic": 140,
                    "bpDiastolic": 90,
                    "heartRate": 96,
                    "spo2": 95,
                    "oxygenSupport": "ROOM_AIR | NASAL_CANNULA | FACE_MASK | NON_REBREATHER | HIGH_FLOW",
                    "oxygenLiters": 2.0,
                    "temperature": 37.5,
                    "respiratoryRate": 20,
                    "rbs": 180,
                    "gcs": 15,
                    "avpu": "ALERT | CONFUSION | VOICE | PAIN | UNRESPONSIVE",
                    "painScore": 3,
                    "urineOutputNote": "string or null",
                    "recordedTime": "HH:mm or null",
                    "notes": "string or null",
                    "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                    "warningNote": "string or null"
                  },
                  "vitalsList": [],
                  "medications": [
                    {
                      "sheetType": "DRUG_SHEET | ONCE_SHEET",
                      "drugName": "string",
                      "dose": "string",
                      "route": "IV | IM | SC | PO | Neb | Infusion | Topical",
                      "frequency": "OD | BD | TDS | QID | q6h | q8h | q12h | ONCE | PRN",
                      "indication": "string",
                      "orderedBy": "string",
                      "givenTime": "HH:mm or null",
                      "verbatimText": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "medicationsToStop": ["string"],
                  "medicationEdits": [
                    {
                      "drugNameMatch": "string",
                      "newDose": "string or null",
                      "newRoute": "string or null",
                      "newFrequency": "string or null",
                      "note": "string or null"
                    }
                  ],
                  "orders": [
                    {
                      "category": "LAB | RADIOLOGY | BLOOD | CONSULT",
                      "title": "string",
                      "details": "string",
                      "urgency": "ROUTINE | URGENT | STAT",
                      "resultSummary": "string",
                      "orderedBy": "string",
                      "orderedTime": "HH:mm or null",
                      "startedTime": "HH:mm or null",
                      "endedTime": "HH:mm or null",
                      "verbatimText": "string",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "orderUpdates": [
                    {
                      "orderTitleMatch": "string",
                      "newStatus": "IN_PROGRESS | RESULT_READY | COMPLETED | null",
                      "resultSummary": "string or null",
                      "isCritical": false,
                      "endedTime": "HH:mm or null",
                      "consultDoctorName": "string or null",
                      "consultCallOutcome": "No Answer | Answered — Will Visit | Seen | null",
                      "consultExpectedVisit": "string or null"
                    }
                  ],
                  "events": [
                    {
                      "eventType": "COMPLAINT | COMPLICATION | DOCTOR_CALL | DOCTOR_VISIT | NURSING_ALERT | POST_OP_RETURN | HANDOVER_NOTE | PROCEDURE",
                      "severity": "INFO | WARNING | CRITICAL",
                      "title": "string",
                      "details": "string",
                      "contactedPerson": "string",
                      "contactMode": "Phone Call | WhatsApp | In-Person Round | Emergency Bedside | empty",
                      "doctorResponse": "string",
                      "eventTime": "HH:mm or null",
                      "endTime": "HH:mm or null",
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "tasks": [
                    {
                      "title": "string",
                      "details": "string",
                      "category": "VITALS_FOLLOWUP | POST_OP_CHECK | LAB_FOLLOWUP | RAD_FOLLOWUP | BLOOD_FOLLOWUP | PAPERWORK | DOCTOR_CALLBACK | GENERAL",
                      "dueInMinutes": 60,
                      "isUrgent": false,
                      "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                      "warningNote": "string or null"
                    }
                  ],
                  "completeTasksMatching": ["string"],
                  "confidence": "HIGH | MEDIUM | LOW_VERIFY",
                  "warningNote": "string or null"
                }
              ]
            }
            Omit null vitals objects when no vitals are mentioned for a room. Include every extracted room in `roomUpdates`.
        """.trimIndent()
    }
}
