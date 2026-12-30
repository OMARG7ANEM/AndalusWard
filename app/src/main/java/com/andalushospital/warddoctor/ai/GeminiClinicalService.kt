package com.andalushospital.warddoctor.ai

import android.util.Base64
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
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
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Fast client for listing models & connection tests: must answer within seconds, never hang. */
    private val quickClient = baseClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    /** Multimodal OCR/voice client: hard 65s cap so slow models trigger automatic fast Flash fallback. */
    private val ocrClient = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(55, TimeUnit.SECONDS)
        .callTimeout(65, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun sanitizeApiKey(raw: String): String =
        raw.trim().trim('"', '\'').replace("\n", "").replace("\r", "")

    companion object {
        val PREFERRED_FAST_MODELS = listOf(
            "gemini-3.8-flash",
            "gemini-helium",
            "gemini-3.6-flash",
            "gemini-2.5-flash",
            "gemini-3.5-flash-lite",
            "gemini-2.5-flash-lite"
        )

        fun pickFastFallbackModel(discoveredModels: List<String>, excludeModel: String): String? {
            val cleanExclude = excludeModel.trim().removePrefix("models/")
            val pool = (discoveredModels + PREFERRED_FAST_MODELS).distinct()
                .filter { it != cleanExclude }
            return PREFERRED_FAST_MODELS.firstOrNull { it in pool }
                ?: pool.firstOrNull { "flash" in it.lowercase() && "lite" !in it.lowercase() }
                ?: pool.firstOrNull { "helium" in it.lowercase() }
                ?: pool.firstOrNull { "flash" in it.lowercase() }
                ?: pool.firstOrNull()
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
            }.sortedDescending()
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Tests real structured JSON generation (not just model listing) with a strict 18s timeout
     * and reports response time so a green checkmark actually guarantees fast clinical extraction.
     */
    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        try {
            val startMs = System.currentTimeMillis()
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", "Return strict JSON: {\"ok\":true}") })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.0)
                    put("maxOutputTokens", 32)
                    put("responseMimeType", "application/json")
                })
            }
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-3.8-flash" }
            executeGeminiRequest(cleanKey, cleanModel, payload, quickClient)
            val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
            Result.success("Connected to $cleanModel (${String.format(Locale.US, "%.1f", sec)}s) ✓")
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

    private suspend fun callStructuredJsonWithFastFallback(
        apiKey: String,
        primaryModel: String,
        parts: JsonArray,
        availableModels: List<String>,
        onFallbackModel: ((String) -> Unit)?
    ): String {
        val cleanPrimary = primaryModel.trim().removePrefix("models/").ifBlank { "gemini-3.8-flash" }
        val isSlowHeavy = "hydrogen" in cleanPrimary.lowercase() || "pro" in cleanPrimary.lowercase()
        val primaryClient = if (isSlowHeavy) {
            ocrClient.newBuilder().readTimeout(35, TimeUnit.SECONDS).callTimeout(40, TimeUnit.SECONDS).build()
        } else {
            ocrClient
        }
        return try {
            callStructuredJson(apiKey, cleanPrimary, parts, primaryClient)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val msg = e.message.orEmpty()
            val retryable = e is IOException ||
                msg.contains("(400)") ||
                msg.contains("(404)") ||
                msg.contains("(429)") ||
                msg.contains("(500)") ||
                msg.contains("(503)") ||
                msg.contains("(504)") ||
                msg.contains("timeout", ignoreCase = true)
            if (!retryable) throw e
            // Live-discover models enabled on THIS user's actual key if not already cached
            val discovered = availableModels.ifEmpty {
                listAvailableModels(apiKey).getOrNull().orEmpty()
            }
            val fallback = pickFastFallbackModel(discovered, cleanPrimary) ?: throw e
            onFallbackModel?.invoke(fallback)
            callStructuredJson(apiKey, fallback, parts, ocrClient)
        }
    }

    private suspend fun callStructuredJson(
        apiKey: String,
        model: String,
        parts: JsonArray,
        httpClient: OkHttpClient = ocrClient
    ): String {
        val payloadWithMime = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", parts)
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.05)
                put("responseMimeType", "application/json")
            })
        }
        return try {
            executeGeminiRequest(apiKey, model, payloadWithMime, httpClient)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            // Some preview/experimental Gemini models reject responseMimeType with HTTP 400 -> retry plain JSON prompt
            if (e.message.orEmpty().contains("(400)") && e.message.orEmpty().contains("response", ignoreCase = true)) {
                val plainPayload = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", parts)
                        })
                    })
                    put("generationConfig", buildJsonObject {
                        put("temperature", 0.05)
                    })
                }
                executeGeminiRequest(apiKey, model, plainPayload, httpClient)
            } else {
                throw e
            }
        }
    }

    private suspend fun executeGeminiRequest(
        apiKey: String,
        model: String,
        payload: JsonObject,
        httpClient: OkHttpClient = ocrClient
    ): String {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-3.8-flash" }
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
                    "Model '$cleanModel' timed out (too slow). Switch to Gemini Flash in Settings → AI Setup for fast OCR."
                )
            }
            throw e
        }

        if (code !in 200..299) {
            val errMsg = runCatching {
                json.parseToJsonElement(bodyStr).jsonObject["error"]
                    ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            val hint = when (code) {
                404 -> " (Tip: Open Settings -> Clinical AI Setup and tap 'Test & Auto-Match' or 'Fetch My Models'.)"
                401 -> " (Tip: Newly created AQ. keys in AI Studio can take ~1 minute to activate — wait briefly and retry.)"
                429 -> " (Rate limit reached on $cleanModel — switching to Flash or retrying in a few seconds usually resolves this.)"
                else -> ""
            }
            throw IllegalStateException("Gemini API Error ($code): ${errMsg ?: bodyStr.take(250)}$hint")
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
            "spo2", "respiratoryRate", "rbs", "gcs", "painScore", "dueInMinutes"
        )
        val floatKeys = setOf("oxygenLiters", "temperature")
        val boolKeys = setOf("isPostIcu", "isNpo", "overwriteExistingFields", "isUrgent", "isCritical")
        val listKeys = setOf(
            "globalWarnings", "roomUpdates", "medications", "orders", "events", "tasks",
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

    private fun extractJsonObject(text: String): String {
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

    private fun buildClinicalExtractionPrompt(
        mode: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
        focusRoomNumber: Int?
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
                    append(" | Dr: ${p.attendingDoctorName} | Dx: ${p.primaryDiagnosis}")
                    if (meds.isNotBlank()) append(" | Active Meds: [$meds]")
                    if (pending.isNotBlank()) append(" | Pending Orders: [$pending]")
                    if (openT.isNotBlank()) append(" | Open Tasks: [$openT]")
                }
            }
        }

        val floorLayout = allFloors.joinToString("; ") { "${it.title}: rooms ${it.roomRangeLabel}" }
        val focusNote = if (focusRoomNumber != null) {
            "IMPORTANT: The doctor initiated this specifically for Room $focusRoomNumber. Unless the input explicitly switches to another room, assign entries to Room $focusRoomNumber."
        } else {
            "The input may reference ONE or MULTIPLE rooms on ${activeFloor.title} (rooms ${activeFloor.roomRangeLabel}). Match each item carefully by spoken/written room number (e.g., 504, 'خمسة زيرو أربعة', 'أوضة 4' -> ${activeFloor.roomBase + 4}) OR by patient name from the active roster."
        }

        val modeDirective = when (mode) {
            "PAPER_SCAN" -> """
                TASK: Carefully examine the attached handwritten/printed Egyptian hospital paper form photo(s) from Al-Andalus Hospital (مستشفى الأندلس) or any similar ward. Photos may be rotated/sideways, stamped, or shadowed — read every orientation carefully.

                AL-ANDALUS HOSPITAL FORM RECOGNITION & MAPPING (detect the form type automatically):
                1. **تسليم وتسلم الأطباء (Doctors SBAR Handover Sheet)** — often landscape:
                   - Header has `اسم المريض`, `رقم الملف الطبي` (MRN), `القسم المعالج`, circled Age (e.g. `38Y`), circled Room (e.g. `615`), Attending (`أ.د/...`), and margin status tags (`NPO`, `U.C` = Urinary Catheter/Foley, `Ryle` = NG tube, `Colostomy`, `S.D`/`ND` -> put catheters/drains in `linesDrainsNote`, set `isNpo: true` if `NPO`).
                   - Sections: `I-Identification` -> `diagnosis`; `S-Situation` -> timeline `events` + blood/nebulizers/status changes; `B-Background` (`M:` Medical e.g. `BA +ve`, `S:` Surgical) -> `comorbidities`/`historyNote`; `A-Assessment` -> `examNote`; `R-Recommendation` (`م.ع` = مطلوب عمل, `ع.م` = عمل) -> `orders` & `tasks`!
                2. **تعليمات الطبيب / Doctor's Order Sheet** — 3 columns (`التاريخ/Date` | `تعليمات الطبيب / Doctor's Order` | `الفحوصات`):
                   - Center column drugs -> `medications`: convert Egyptian Arabic dosing (`٢ بخة صباحاً و٢ بخة مساءً` -> BD, `مرة يومياً مساءً` -> OD, `كل ١٢ ساعة بعد الأكل` -> q12h, `×2` -> BD, `مرة واحدة` -> `ONCE_SHEET`).
                   - Left `الفحوصات` column (e.g. `م.ع رسم قلب، إنزيمات قلب كل ٦ ساعات`, `سونار بطن وحوض`) -> `orders` (`LAB` or `RADIOLOGY`).
                3. **Radiology Order** — printed multi-column checklist (`Ultra Sound`, `Doppler`, `Breast Images`, `CT Scan`, `CT Angio`, `Bone Mineral Density`, `Fluoroscopy`, `MRI`, `Digital X-ray`, `ISOTOP SCane`) + bottom `Other:` handwritten box (`EchoCardiography`, `X-Ray`, `CT Brain/Chest`, `PAUS` = Pelvi-Abdominal US, `Echo`) -> extract ALL ticked checkboxes AND handwritten `Other:` studies as `RADIOLOGY` orders, plus top header patient/MRN/attending doctor.
                4. **ADMISSION SHEET** — top grid (`DATE`, `TIME`, `NAME OF PATIENT`, `AGE`, `SEX`, `MEDICAL RECORD NO.`, `CONSULTANT`, `RESIDENT ON ADM.`, `VITAL SIGNS: TEMP, PULSE, B/P, RESP, SpO2`) + `CHIEF COMPLAINT/S`, `PRESENT HISTORY`, `Past History (Diseases/Operations/Drug)`, `PHYSICAL FINDINGS`, `MEDICATIONS: R/` (note doctors write `BA: +ve/-ve` = Bronchial Asthma, `DA:` = Drug Allergy, `BL.T:` = Blood Transfusion), `DIAGNOSIS / PROBLEMS`, `INVEST. ORDERED`.
                5. **MEDICAL SHEET (Only once / Pre-Medication / As needed — علاج مرة واحدة فقط / عند اللزوم)**:
                   - ALL drugs on this sheet MUST use `sheetType: "ONCE_SHEET"` (recognize Arabic drug spellings: `إبيفيناك`=Epifenac, `كليكسان`=Clexane, `سيفوتاكس`=Cefotaxime, `برفالجان`=Perfalgan, `نالوفين`=Nalbuphine, `لازيكس`=Lasix, `كونترولوك`=Controloc, `كولشيسين`=Colchicine).
                6. **طلب نقل دم / REQUEST FOR BLOOD TRANSFUSION**:
                   - Header (`Unit Floor`, `Patient Name`, `Age`, `Sex`, `Patient Number`, `Physician Surgeon`) + handwritten units (e.g. `واحد كيس دم مكدس + واحد كيس بلازما بشرية بعد عمل التوافق للفصيلة` = `1 Unit Packed RBCs + 1 Unit FFP (Cross-Match)`), `Degree of URGENCY` (`Desperate`->`STAT`, `Urgent`->`URGENT`, `Non Urgent`/`Reserve For Operation`->`ROUTINE`) -> `OrderCategory: "BLOOD"`.
                7. **LAB.REQUEST** — printed numbered test code table (CBC 338, Hb 568, ABO.Rh 653, LFT 448, KFT 595, PT/INR 473, PTT 455, Troponin I 335, ABG 303, CRP 488, Procalcitonin 562, D-Dimer 786) + ticked tests + handwritten `OTHERS` box (e.g. `CBC, PT-PTT-INR, CRP, Lipid, LFT-RFT, Pro BNP`, `تحاليل ما قبل العملية`) -> `OrderCategory: "LAB"`.
                8. **تذكرة صرف أدوية مخدرة (Narcotic / Controlled Drug Ticket)**:
                   - Extract Serial No., Patient Name, Age, Room Number, Attending Doctor, Diagnosis, and prescribed narcotic with quantity (e.g. `أمبول نالوفين واحد فقط لا غير` -> `Nalbuphine 1 ampoule`, Morphine, Pethidine) into `ONCE_SHEET` with `indication: "Controlled / Narcotic Ticket"`.
                9. **تقرير طبي (Medical / Discharge Report)**:
                   - Extract Patient Name, Age, MRN, Department, Final Diagnosis, treatment course into `diagnosis`/`historyNote`; if it states discharge (`خروج تحسن بأمر الاستشاري`), set `careStatus: "DISCHARGE_PLANNED"`.

                HANDWRITING & EGYPTIAN SHORTHAND RULES:
                - Convert ALL Eastern Arabic numerals (`٠١٢٣٤٥٦٧٨٩`) into standard Western digits (`0-9`) for room numbers, ages, vitals, and doses (e.g. `٧١٥` -> `715`, `٧٤ عام` -> `74`, `١٢/١٨` -> `12/18`).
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
            """.trimIndent()
            else -> """
                TASK: Parse the clinical handover / shift note text (Arabic, English, or mixed) into exact structured room updates.
                Put a brief summary of parsed input in `transcriptOrOcrSummary`.
            """.trimIndent()
        }

        return """
            You are a clinical medical documentation AI assisting a Ward Doctor (طبيب دور) at an Egyptian hospital.
            $modeDirective

            PATIENT SAFETY IS LIFE-OR-DEATH ("حياة بني آدمين"):
            1. NEVER guess, hallucinate, or invent a medication name, dose, unit, route, frequency, vital sign, or room number.
            2. If ANY handwriting, spoken word, drug dose, frequency, or room number is smudged, ambiguous, cut off, or even slightly uncertain:
               - Set `confidence` to "LOW_VERIFY"
               - Write a clear clinical alert in `warningNote` (e.g., "Handwriting unclear: dose could be 40mg or 400mg — VERIFY ON ORIGINAL SHEET")
               - Include exact raw reading in `verbatimText`.
            3. Correctly separate medications into:
               - "DRUG_SHEET" = standing / regular / recurring orders (OD, BD, TDS, q6h, q8h, q12h, infusions, sliding scale)
               - "ONCE_SHEET" = single-dose / STAT / one-time orders ("once", "مرة واحدة", "وانس", "STAT", bolus)
            4. Correctly categorize clinical requests into:
               - "LAB" (CBC, RFT, LFT, Electrolytes, ABG, Troponin, CRP, INR, RBS, Cultures, etc.)
               - "RADIOLOGY" (X-Ray, CXR, US, CT, MRI, ECG, Echo, Doppler)
               - "BLOOD" (Packed RBCs, FFP, Platelets, Grouping & Cross-Match)
               - "CONSULT" (Cardiology, Nephrology, ICU, Anesthesia, etc.)
            5. EDITING / UPDATING EXISTING PATIENT DATA:
               - If the doctor explicitly asks to EDIT, CORRECT, or CHANGE an already-recorded value ("عدّل التشخيص", "صحح وقت نزول العمليات", "الحالة مش NPO خلاص", "غيّر الدكتور"), set `overwriteExistingFields: true` and provide ONLY the fields to change!
               - If the doctor asks to STOP an existing medication ("وقّف الـ Clexane"), add the drug name to `medicationsToStop`.
               - If the doctor asks to CHANGE the dose/route/frequency of an existing medication ("عدّل جرعة الـ Lasix لـ 20mg"), add an entry in `medicationEdits`.
               - If the doctor reports a RESULT or STATUS UPDATE for an EXISTING pending Lab/Rad/Blood/Consult ("نتيجة التروبونين طلعت سلبية", "دكتور القلب رد وقال هيمر الساعة 6", "كيس الدم خلص الساعة 6 ونص"), put it in `orderUpdates` instead of creating a duplicate order!
               - If the doctor says an open task/reminder is finished, put keywords in `completeTasksMatching`.
            6. CRITICAL — EXACT CLINICAL TIMESTAMPS & DURATIONS:
               - Current local clock time right now is: ${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime24(System.currentTimeMillis())} (${com.andalushospital.warddoctor.domain.ClinicalTimeUtils.formatTime12(System.currentTimeMillis())}).
               - Convert any spoken/written time ("الساعة 10 الصبح", "اتنين ونص الضهر", "من 4 لـ 6 ونص", "من نص ساعة") into 24-hour "HH:mm" in the corresponding time fields.
            7. Preserve Arabic patient names in Arabic and write clinical terms clearly in English.

            HOSPITAL CONTEXT:
            - Active Floor: ${activeFloor.title} (Rooms ${activeFloor.roomRangeLabel}, prefix ${activeFloor.roomBase})
            - All Hospital Floors: $floorLayout
            - $focusNote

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
                  "specialty": "INTERNAL_MEDICINE | GENERAL_SURGERY | POST_ICU | UROLOGY | OB_GYN | ORTHOPEDICS | CARDIOLOGY | NEUROLOGY | PULMONOLOGY | NEPHROLOGY | ENT | VASCULAR | ONCOLOGY | PEDIATRICS | custom label | null",
                  "isPostIcu": true,
                  "attendingDoctor": "string or null",
                  "residentDoctor": "string or null",
                  "diagnosis": "string or null",
                  "careStatus": "ADMITTED | PRE_OP | IN_OR | POST_OP | DISCHARGE_PLANNED | null",
                  "acuity": "STABLE | WATCH | CRITICAL | null",
                  "allergies": "string or null",
                  "comorbidities": "string or null",
                  "isNpo": false,
                  "admittedTime": "HH:mm or null",
                  "sentToOrTime": "HH:mm or null",
                  "returnedFromOrTime": "HH:mm or null",
                  "historyNote": "string or null",
                  "examNote": "string or null",
                  "linesDrainsNote": "string or null",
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
