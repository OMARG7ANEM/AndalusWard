package com.andalushospital.warddoctor.ai

import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Stateful SSE parser that cleanly separates live reasoning/thinking tokens
 * (both API `reasoning`/`reasoning_content` fields AND inline `<think>...</think>` blocks
 * split across arbitrary token chunks) from the final answer/JSON output.
 */
internal class StreamThoughtAccumulator(
    private val onThinkingDelta: ((String) -> Unit)? = null,
    private val onOutputChars: ((Int) -> Unit)? = null
) {
    private val thinkingBuf = StringBuilder()
    private val outputBuf = StringBuilder()
    private val tagBuffer = StringBuilder()
    private var inThinkTag = false

    val thinkingText: String get() = thinkingBuf.toString()
    val outputText: String get() = outputBuf.toString()

    fun appendReasoning(delta: String) {
        if (delta.isEmpty()) return
        thinkingBuf.append(delta)
        onThinkingDelta?.invoke(delta)
    }

    fun appendContent(delta: String) {
        if (delta.isEmpty()) return
        tagBuffer.append(delta)
        drainTagBuffer(flushAll = false)
    }

    fun finish() {
        drainTagBuffer(flushAll = true)
    }

    private fun drainTagBuffer(flushAll: Boolean) {
        val openTag = "<think>"
        val closeTag = "</think>"

        while (tagBuffer.isNotEmpty()) {
            val s = tagBuffer.toString()
            if (!inThinkTag) {
                val idx = s.indexOf(openTag, ignoreCase = true)
                if (idx >= 0) {
                    if (idx > 0) emitOutput(s.substring(0, idx))
                    tagBuffer.delete(0, idx + openTag.length)
                    inThinkTag = true
                } else {
                    val holdBack = if (flushAll) 0 else partialSuffixOverlap(s, openTag)
                    val safeLen = s.length - holdBack
                    if (safeLen > 0) {
                        emitOutput(s.substring(0, safeLen))
                        tagBuffer.delete(0, safeLen)
                    }
                    break
                }
            } else {
                val idx = s.indexOf(closeTag, ignoreCase = true)
                if (idx >= 0) {
                    if (idx > 0) appendReasoning(s.substring(0, idx))
                    tagBuffer.delete(0, idx + closeTag.length)
                    inThinkTag = false
                } else {
                    val holdBack = if (flushAll) 0 else partialSuffixOverlap(s, closeTag)
                    val safeLen = s.length - holdBack
                    if (safeLen > 0) {
                        appendReasoning(s.substring(0, safeLen))
                        tagBuffer.delete(0, safeLen)
                    }
                    break
                }
            }
        }
    }

    private fun emitOutput(chunk: String) {
        if (chunk.isEmpty()) return
        outputBuf.append(chunk)
        onOutputChars?.invoke(outputBuf.length)
    }

    private fun partialSuffixOverlap(text: String, tag: String): Int {
        val maxCheck = minOf(text.length, tag.length - 1)
        for (len in maxCheck downTo 1) {
            if (text.regionMatches(text.length - len, tag, 0, len, ignoreCase = true)) {
                return len
            }
        }
        return 0
    }
}

/**
 * Direct OpenAI-compatible streaming client powering:
 * - Groq (FREE ultra-fast Llama 4 Scout/Maverick Vision + Qwen3 + Llama 3.3 + FREE Whisper Large v3 Turbo!)
 * - OpenRouter (FREE `:free` Vision & Reasoning router)
 * - Mistral AI (FREE Experiment tier + Pixtral OCR)
 * - Any Custom OpenAI-compatible endpoint (Cerebras, SambaNova, DeepSeek, Together, Ollama)
 */
class OpenAiCompatibleAiService {

    private val baseClient = AiNetworkStack.createBaseClient(
        connectSec = 10,
        writeSec = 30,
        readSec = 35
    )

    private val quickClient = baseClient.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    private val streamClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS) // Per SSE chunk — stalls fail fast!
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    private val whisperClient = baseClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        val OPENROUTER_FREE_VISION_FALLBACKS = listOf(
            "openrouter/free",
            "nvidia/nemotron-nano-12b-v2-vl:free",
            "google/gemma-3-27b-it:free",
            "qwen/qwen2.5-vl-72b-instruct:free"
        )

        val GROQ_VISION_FALLBACKS = listOf(
            "meta-llama/llama-4-scout-17b-16e-instruct",
            "meta-llama/llama-4-maverick-17b-128e-instruct"
        )

        val GROQ_TEXT_FALLBACKS = listOf(
            "llama-3.3-70b-versatile",
            "meta-llama/llama-4-scout-17b-16e-instruct",
            "qwen/qwen3-32b"
        )
    }

    private fun Request.Builder.applyProviderHeaders(slot: ProviderSlotConfig): Request.Builder {
        header("Authorization", "Bearer ${slot.cleanKey}")
        if (slot.provider == AiProvider.OPENROUTER) {
            header("HTTP-Referer", "https://github.com/OMARG7ANEM/AndalusWard")
            header("X-Title", "Andalus Ward Clinical AI")
        }
        return this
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

    suspend fun listAvailableModels(slot: ProviderSlotConfig): Result<List<String>> = withContext(Dispatchers.IO) {
        if (!slot.isConfigured) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your ${slot.provider.shortName} API key first."))
        }
        try {
            val req = Request.Builder()
                .url("${slot.cleanBaseUrl}/models")
                .applyProviderHeaders(slot)
                .get()
                .build()
            val (code, body) = executeHttpCancellable(quickClient, req)
            if (code !in 200..299) {
                throw IllegalStateException("${slot.provider.shortName} API Error ($code): ${extractApiError(body)}")
            }
            val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return@withContext Result.success(emptyList())
            val exclude = listOf("whisper", "tts", "embed", "guard", "moderation", "audio-preview", "rerank")
            val models = data.mapNotNull { el ->
                val id = el.jsonObject["id"]?.jsonPrimitive?.contentOrNull?.trim() ?: return@mapNotNull null
                if (exclude.any { it in id.lowercase() }) return@mapNotNull null
                if (slot.provider == AiProvider.OPENROUTER && !id.endsWith(":free") && id != "openrouter/free") return@mapNotNull null
                id
            }.distinct()
            val sorted = models.sortedByDescending { id ->
                val l = id.lowercase()
                when {
                    "llama-4-scout" in l || "pixtral-12b" in l || id == "openrouter/free" -> 100
                    "llama-4-maverick" in l || "pixtral-large" in l -> 90
                    "vl" in l || "vision" in l -> 80
                    "qwen3" in l || "llama-3.3" in l -> 70
                    else -> 10
                }
            }
            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(slot: ProviderSlotConfig): Result<String> = withContext(Dispatchers.IO) {
        if (!slot.isConfigured) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your ${slot.provider.shortName} API key first."))
        }
        try {
            val startMs = System.currentTimeMillis()
            val model = slot.effectiveModel
            val payload = buildJsonObject {
                put("model", model)
                put("temperature", 0.0)
                put("max_tokens", 24)
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", "Reply with OK only.")
                    })
                })
            }
            val req = Request.Builder()
                .url("${slot.cleanBaseUrl}/chat/completions")
                .applyProviderHeaders(slot)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val (code, body) = executeHttpCancellable(quickClient, req)
            if (code !in 200..299) {
                throw IllegalStateException("${slot.provider.shortName} Error ($code): ${extractApiError(body)}")
            }
            val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
            Result.success("Connected to ${slot.provider.shortName} • $model (${String.format(Locale.US, "%.1f", sec)}s) ✓")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Ultra-fast FREE Egyptian Arabic + English medical speech-to-text using Groq Whisper Large v3 Turbo.
     * Usually finishes in 0.5–1.5 seconds!
     */
    suspend fun transcribeAudioWithGroq(
        apiKey: String,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4"
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim().trim('"', '\'').replace("\n", "").replace("\r", "")
        if (cleanKey.length < 8) {
            return@withContext Result.failure(IllegalArgumentException("Groq API key not configured."))
        }
        if (audioBytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No audio recorded."))
        }
        try {
            val medicalPrompt = "مستشفى الأندلس، طبيب دور، غرفة 501 504 615، ضغط BP، نبض HR، SpO2، GCS، " +
                "Lasix, Ceftriaxone, Cefotaxime, Perfalgan, Clexane, Controloc, Ketolac, Unasyn, Zofran, " +
                "CBC, Troponin, ECG, PAUS, ABG, INR, Drug Sheet, Once Sheet, Post-Op, NPO."
            val ext = if (mimeType.contains("wav")) "wav" else "m4a"
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "ward_voice.$ext",
                    audioBytes.toRequestBody(mimeType.toMediaType())
                )
                .addFormDataPart("model", "whisper-large-v3-turbo")
                .addFormDataPart("prompt", medicalPrompt)
                .addFormDataPart("response_format", "json")
                .build()

            val req = Request.Builder()
                .url("${AiProvider.GROQ.defaultBaseUrl}/audio/transcriptions")
                .header("Authorization", "Bearer $cleanKey")
                .post(multipart)
                .build()
            val (code, body) = executeHttpCancellable(whisperClient, req)
            if (code !in 200..299) {
                throw IllegalStateException("Groq Whisper Error ($code): ${extractApiError(body)}")
            }
            val text = json.parseToJsonElement(body).jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (text.isBlank()) {
                throw IllegalStateException("No speech detected in the recording.")
            }
            Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Streams a chat completion (text or multimodal vision) over SSE, invoking [onThinkingDelta]
     * in real time for reasoning/thinking tokens and returning `(finalContent, fullThinking, usedModel)`.
     */
    suspend fun streamChatCompletion(
        slot: ProviderSlotConfig,
        userPrompt: String,
        systemPrompt: String? = null,
        jpegPages: List<ByteArray> = emptyList(),
        expectJson: Boolean = true,
        onStepLog: ((String) -> Unit)? = null,
        onThinkingDelta: ((String) -> Unit)? = null,
        onOutputChars: ((Int) -> Unit)? = null,
        onActiveModel: ((String) -> Unit)? = null
    ): Triple<String, String, String> = withContext(Dispatchers.IO) {
        val isVision = jpegPages.isNotEmpty()
        val initialModel = if (isVision) slot.modelForVision() else slot.effectiveModel
        if (isVision && initialModel != slot.effectiveModel) {
            onStepLog?.invoke("تبديل تلقائي لموديل الصور $initialModel لقراءة الورقة...")
        }

        val candidates = buildModelCandidates(slot.provider, initialModel, isVision)
        var lastErr: Throwable? = null

        for ((idx, candidateModel) in candidates.withIndex()) {
            coroutineContext.ensureActive()
            onActiveModel?.invoke(candidateModel)
            if (idx > 0) {
                onStepLog?.invoke("⚡ تجربة موديل بديل على ${slot.provider.shortName}: $candidateModel...")
            }
            try {
                val (content, thinking) = executeSingleStreamWithRetry(
                    slot = slot,
                    model = candidateModel,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    jpegPages = jpegPages,
                    expectJson = expectJson,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
                return@withContext Triple(content, thinking, candidateModel)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastErr = e
                val msg = e.message.orEmpty()
                val isAuth = msg.contains("(401)") || msg.contains("(403)")
                if (isAuth) throw e
            }
        }
        throw lastErr ?: IllegalStateException("${slot.provider.shortName} request failed.")
    }

    private fun buildModelCandidates(provider: AiProvider, primary: String, isVision: Boolean): List<String> {
        val extras = when (provider) {
            AiProvider.GROQ -> if (isVision) GROQ_VISION_FALLBACKS else GROQ_TEXT_FALLBACKS
            AiProvider.OPENROUTER -> if (isVision) OPENROUTER_FREE_VISION_FALLBACKS else listOf("openrouter/free")
            AiProvider.MISTRAL -> if (isVision) listOf("pixtral-12b-2409", "pixtral-large-latest") else listOf("mistral-small-latest")
            else -> emptyList()
        }
        return (listOf(primary) + extras).filter { it.isNotBlank() }.distinct().take(3)
    }

    private suspend fun executeSingleStreamWithRetry(
        slot: ProviderSlotConfig,
        model: String,
        systemPrompt: String?,
        userPrompt: String,
        jpegPages: List<ByteArray>,
        expectJson: Boolean,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> {
        // Retry once on transient DNS / flaky hospital Wi-Fi hiccup
        for (attempt in 0..1) {
            try {
                return executeSingleStream(
                    slot = slot,
                    model = model,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    jpegPages = jpegPages,
                    useJsonResponseFormat = expectJson && jpegPages.isEmpty() && slot.provider != AiProvider.OPENROUTER,
                    onThinkingDelta = onThinkingDelta,
                    onOutputChars = onOutputChars
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: UnknownHostException) {
                if (attempt == 0) {
                    delay(650)
                    continue
                }
                throw e
            } catch (e: IllegalStateException) {
                // If response_format json_object rejected (400), retry without it
                if (attempt == 0 && e.message.orEmpty().contains("(400)") && e.message.orEmpty().contains("response_format", ignoreCase = true)) {
                    return executeSingleStream(
                        slot = slot,
                        model = model,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        jpegPages = jpegPages,
                        useJsonResponseFormat = false,
                        onThinkingDelta = onThinkingDelta,
                        onOutputChars = onOutputChars
                    )
                }
                throw e
            }
        }
        throw IllegalStateException("Stream failed")
    }

    private suspend fun executeSingleStream(
        slot: ProviderSlotConfig,
        model: String,
        systemPrompt: String?,
        userPrompt: String,
        jpegPages: List<ByteArray>,
        useJsonResponseFormat: Boolean,
        onThinkingDelta: ((String) -> Unit)?,
        onOutputChars: ((Int) -> Unit)?
    ): Pair<String, String> {
        val payload = buildJsonObject {
            put("model", model)
            put("stream", true)
            put("temperature", 0.05)
            if (useJsonResponseFormat) {
                put("response_format", buildJsonObject { put("type", "json_object") })
            }
            if (slot.provider == AiProvider.OPENROUTER) {
                put("include_reasoning", true)
            }
            put("messages", buildJsonArray {
                if (!systemPrompt.isNullOrBlank()) {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    if (jpegPages.isEmpty()) {
                        put("content", userPrompt)
                    } else {
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", userPrompt)
                            })
                            jpegPages.forEach { bytes ->
                                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                                add(buildJsonObject {
                                    put("type", "image_url")
                                    put("image_url", buildJsonObject {
                                        put("url", "data:image/jpeg;base64,$b64")
                                    })
                                })
                            }
                        })
                    }
                })
            })
        }

        val req = Request.Builder()
            .url("${slot.cleanBaseUrl}/chat/completions")
            .applyProviderHeaders(slot)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val call = streamClient.newCall(req)
        val accumulator = StreamThoughtAccumulator(onThinkingDelta, onOutputChars)

        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    AiNetworkStack.evictPool(streamClient)
                    val mapped = if (e is SocketTimeoutException || e.message.orEmpty().contains("timeout", ignoreCase = true)) {
                        SocketTimeoutException("${slot.provider.shortName} ($model) timed out.")
                    } else e
                    if (cont.isActive) cont.resumeWithException(mapped)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        if (resp.code !in 200..299) {
                            val errBody = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                            val err = IllegalStateException("${slot.provider.shortName} API Error (${resp.code}): ${extractApiError(errBody)}")
                            if (cont.isActive) cont.resumeWithException(err)
                            return
                        }
                        val body = resp.body
                        if (body == null) {
                            if (cont.isActive) cont.resumeWithException(IllegalStateException("${slot.provider.shortName} returned empty body."))
                            return
                        }
                        try {
                            val contentType = resp.header("Content-Type").orEmpty()
                            if (contentType.contains("application/json", ignoreCase = true) &&
                                !contentType.contains("event-stream", ignoreCase = true)
                            ) {
                                // Some custom endpoints ignore stream:true and return standard JSON
                                parseNonStreamJson(body.string(), accumulator)
                            } else {
                                val source = body.source()
                                while (!source.exhausted()) {
                                    if (!cont.isActive) {
                                        call.cancel()
                                        return
                                    }
                                    val line = source.readUtf8Line() ?: break
                                    parseSseDataLine(line, accumulator)
                                }
                            }
                            accumulator.finish()
                            val finalOut = accumulator.outputText.trim()
                            if (finalOut.isBlank()) {
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IllegalStateException("${slot.provider.shortName} ($model) finished without generating output.")
                                    )
                                }
                            } else {
                                if (cont.isActive) cont.resume(finalOut to accumulator.thinkingText.trim())
                            }
                        } catch (t: Throwable) {
                            AiNetworkStack.evictPool(streamClient)
                            if (cont.isActive) cont.resumeWithException(t)
                        }
                    }
                }
            })
        }
    }

    internal fun parseSseDataLine(line: String, accumulator: StreamThoughtAccumulator) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return
        val data = trimmed.removePrefix("data:").trim()
        if (data.isEmpty() || data == "[DONE]") return
        val root = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return
        val choices = root["choices"]?.jsonArray ?: return
        val first = choices.firstOrNull()?.jsonObject ?: return
        val delta = first["delta"]?.jsonObject ?: first["message"]?.jsonObject ?: return

        val reasoning = delta["reasoning_content"]?.jsonPrimitive?.contentOrNull
            ?: delta["reasoning"]?.jsonPrimitive?.contentOrNull
        if (!reasoning.isNullOrEmpty()) {
            accumulator.appendReasoning(reasoning)
        }
        val content = delta["content"]?.jsonPrimitive?.contentOrNull
        if (!content.isNullOrEmpty()) {
            accumulator.appendContent(content)
        }
    }

    private fun parseNonStreamJson(rawBody: String, accumulator: StreamThoughtAccumulator) {
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return
        val msg = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject ?: return
        val reasoning = msg["reasoning_content"]?.jsonPrimitive?.contentOrNull
            ?: msg["reasoning"]?.jsonPrimitive?.contentOrNull
        if (!reasoning.isNullOrEmpty()) accumulator.appendReasoning(reasoning)
        val content = msg["content"]?.jsonPrimitive?.contentOrNull
        if (!content.isNullOrEmpty()) accumulator.appendContent(content)
    }

    private fun extractApiError(body: String): String {
        val parsed = runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: obj["detail"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        return parsed?.take(220) ?: body.take(220).ifBlank { "Unknown error" }
    }
}
