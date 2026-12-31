package com.andalushospital.warddoctor.ai

import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.prefs.WardSessionPrefs
import kotlinx.coroutines.CancellationException
import java.util.Locale

/**
 * Unified Multi-Provider Clinical AI Router with Real-Time Thinking Streaming & Automatic Failover.
 *
 * Supports:
 * - Groq (FREE ultra-fast 1-2s Llama 4 Vision + Whisper Large v3 Turbo + Qwen3)
 * - Google Gemini (FREE AI Studio with SSE includeThoughts + 4-model fast cascade)
 * - OpenRouter (FREE `:free` Vision & Reasoning router)
 * - Mistral AI (FREE Experiment tier + Pixtral OCR)
 * - Custom OpenAI-compatible API
 *
 * If the active provider hits 503 overload, 429 rate limit, or timeout, the router automatically
 * switches to the next configured free provider while streaming every step into the live Thinking view.
 */
class ClinicalAiRouter(
    val geminiService: GeminiClinicalService = GeminiClinicalService(),
    val openAiService: OpenAiCompatibleAiService = OpenAiCompatibleAiService()
) {

    suspend fun listModels(slot: ProviderSlotConfig): Result<List<String>> = when (slot.provider) {
        AiProvider.GEMINI -> geminiService.listAvailableModels(slot.cleanKey)
        else -> openAiService.listAvailableModels(slot)
    }

    /**
     * Fast connection test: capped tightly per attempt so Settings test NEVER stalls for a minute!
     * On Gemini, if the selected model is busy (503/404/timeout), live-discovers models enabled on
     * THIS user's key and tests up to 3 fast Flash/Neon aliases to auto-match a guaranteed working model!
     */
    suspend fun testConnection(
        slot: ProviderSlotConfig,
        onStep: ((String) -> Unit)? = null
    ): Result<Pair<String, String?>> {
        if (!slot.isConfigured) {
            return Result.failure(IllegalArgumentException("أدخل مفتاح ${slot.provider.shortName} أولاً / Enter ${slot.provider.shortName} API key first."))
        }
        onStep?.invoke("اختبار الاتصال بـ ${slot.provider.shortName} (${slot.effectiveModel})")
        return when (slot.provider) {
            AiProvider.GEMINI -> {
                val primary = geminiService.testConnection(slot.cleanKey, slot.effectiveModel)
                primary.fold(
                    onSuccess = { ok -> Result.success(ok to null) },
                    onFailure = { err ->
                        val msg = err.message.orEmpty()
                        val isAuthOrOffline = msg.contains("(401)") ||
                            msg.contains("(403)") ||
                            msg.contains("Unable to resolve host", ignoreCase = true) ||
                            msg.contains("Failed to connect", ignoreCase = true)
                        if (isAuthOrOffline) {
                            Result.failure(err)
                        } else {
                            onStep?.invoke("🔍 جلب الموديلات السريعة المفعّلة على مفتاحك")
                            val discovered = geminiService.listAvailableModels(slot.cleanKey).getOrNull().orEmpty()
                            val alts = GeminiClinicalService.buildFastCandidateChain(
                                primaryModel = slot.effectiveModel,
                                discoveredModels = discovered,
                                maxCandidates = 4
                            ).drop(1).take(3)

                            for (fastAlt in alts) {
                                onStep?.invoke("⚡ الموديل الأساسي مشغول ← تجربة سريعة لـ $fastAlt")
                                val retry = geminiService.testConnection(slot.cleanKey, fastAlt)
                                if (retry.isSuccess) {
                                    return Result.success("Auto-switched → ${retry.getOrThrow()}" to fastAlt)
                                }
                            }
                            Result.failure(err)
                        }
                    }
                )
            }
            else -> {
                openAiService.testConnection(slot).map { it to null }
            }
        }
    }

    suspend fun analyzeHandwrittenSheets(
        prefs: WardSessionPrefs,
        jpegPages: List<ByteArray>,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        doctorNote: String = "",
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (jpegPages.isEmpty()) {
            return Result.failure(IllegalArgumentException("التقط أو اختر صورة ورقة واحدة على الأقل."))
        }
        val basePrompt = geminiService.buildClinicalExtractionPrompt(
            mode = "PAPER_SCAN",
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber
        )
        val prompt = if (doctorNote.isNotBlank()) {
            "$basePrompt\n\nDOCTOR'S OPTIONAL NOTE ABOUT THIS PAPER (HIGH-PRIORITY CONTEXT): ${doctorNote.trim()}"
        } else {
            basePrompt
        }
        val totalKb = jpegPages.sumOf { it.size } / 1024
        val chain = buildProviderChain(prefs, preferredProviderOverride)

        return runFailoverChain(
            chain = chain,
            initialLog = "📄 تجهيز ${jpegPages.size} صفحة (${totalKb} KB) للقراءة الطبية الدقيقة...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars ->
            val (raw, thinking, usedModel) = executeMultimodalSlot(
                slot = slot,
                prompt = prompt,
                jpegPages = jpegPages,
                expectJson = true,
                cachedGeminiModels = cachedGeminiModels,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars
            )
            emitStep("✓ استلام الرد — جاري تنظيم البيانات السريرية للتحقق...")
            val parsed = geminiService.parseExtractionJson(raw, "PAPER_SCAN")
            Triple(parsed, thinking, usedModel)
        }
    }

    suspend fun analyzeVoiceDictation(
        prefs: WardSessionPrefs,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("التسجيل الصوتي فارغ."))
        }
        val groqSlot = prefs.slotFor(AiProvider.GROQ).takeIf { it.isConfigured }
        val baseChain = buildProviderChain(prefs, preferredProviderOverride)
        // Only audio-capable providers OR any provider if Groq Whisper is available to transcribe!
        val audioChain = if (groqSlot != null) {
            baseChain
        } else {
            baseChain.filter { it.provider.supportsAudio }
        }
        if (audioChain.isEmpty() && baseChain.isNotEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "التفريغ الصوتي يحتاج مفتاح Groq (مجاني بـ Whisper Turbo) أو Gemini في الإعدادات. المزوّد الحالي يدعم مسح الورق والنص فقط."
                )
            )
        }

        val voicePrompt = geminiService.buildClinicalExtractionPrompt(
            mode = "VOICE_DICTATION",
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber
        )

        var cachedWhisperTranscript: String? = null

        return runFailoverChain(
            chain = audioChain,
            initialLog = "🎙 تجهيز التسجيل الصوتي (${(audioBytes.size / 1024).coerceAtLeast(1)} KB)...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars ->
            when {
                slot.provider == AiProvider.GEMINI -> {
                    val (raw, thinking, usedModel) = geminiService.streamMultimodalWithCascade(
                        apiKey = slot.cleanKey,
                        primaryModel = slot.effectiveModel,
                        prompt = voicePrompt,
                        audioBytes = audioBytes,
                        audioMimeType = mimeType,
                        expectJson = true,
                        availableModels = cachedGeminiModels,
                        onStepLog = emitStep,
                        onThinkingDelta = emitThinking,
                        onOutputChars = emitChars
                    )
                    emitStep("✓ استلام الرد — جاري تنظيم الأوامر الطبية...")
                    Triple(geminiService.parseExtractionJson(raw, "VOICE_DICTATION"), thinking, usedModel)
                }
                groqSlot != null -> {
                    val transcript = cachedWhisperTranscript ?: run {
                        emitStep("🎙 تحويل الصوت المصري بـ Groq Whisper Large v3 Turbo (فائق السرعة)...")
                        val text = openAiService.transcribeAudioWithGroq(groqSlot.cleanKey, audioBytes, mimeType).getOrThrow()
                        cachedWhisperTranscript = text
                        emitThinking("🎙 نص التفريغ الصوتي:\n\"$text\"\n\n")
                        emitStep("✓ تم تفريغ الصوت — جاري استخراج الغرف والأوامر الطبية...")
                        text
                    }
                    val fullPrompt = "$voicePrompt\n\nTRANSCRIBED VOICE DICTATION:\n$transcript"
                    val (raw, thinking, usedModel) = openAiService.streamChatCompletion(
                        slot = slot,
                        userPrompt = fullPrompt,
                        jpegPages = emptyList(),
                        expectJson = true,
                        onStepLog = emitStep,
                        onThinkingDelta = emitThinking,
                        onOutputChars = emitChars
                    )
                    val parsed = geminiService.parseExtractionJson(raw, "VOICE_DICTATION")
                    val finalParsed = if (parsed.transcriptOrOcrSummary.isBlank()) {
                        parsed.copy(transcriptOrOcrSummary = transcript)
                    } else parsed
                    val combinedThinking = buildString {
                        append("🎙 Whisper Transcript:\n").append(transcript)
                        if (thinking.isNotBlank()) append("\n\n").append(thinking)
                    }
                    Triple(finalParsed, combinedThinking, usedModel)
                }
                else -> throw IllegalStateException("${slot.provider.shortName} does not support raw audio input.")
            }
        }
    }

    suspend fun analyzeClinicalText(
        prefs: WardSessionPrefs,
        rawText: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (rawText.isBlank()) {
            return Result.failure(IllegalArgumentException("اكتب أو الصق ملاحظات الحالة أولاً."))
        }
        val prompt = geminiService.buildClinicalExtractionPrompt(
            mode = "TEXT_NOTE",
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber
        ) + "\n\nCLINICAL INPUT TEXT:\n$rawText"
        val chain = buildProviderChain(prefs, preferredProviderOverride)

        return runFailoverChain(
            chain = chain,
            initialLog = "📝 تحليل النص السريري واستخراج الغرف والأوامر...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars ->
            val (raw, thinking, usedModel) = executeMultimodalSlot(
                slot = slot,
                prompt = prompt,
                jpegPages = emptyList(),
                expectJson = true,
                cachedGeminiModels = cachedGeminiModels,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars
            )
            Triple(geminiService.parseExtractionJson(raw, "TEXT_NOTE"), thinking, usedModel)
        }
    }

    suspend fun scanDoctorsSchedule(
        prefs: WardSessionPrefs,
        jpegPages: List<ByteArray>,
        defaultRole: String = "RESIDENT",
        cachedGeminiModels: List<String> = emptyList(),
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiResidentScheduleResult>> {
        if (jpegPages.isEmpty()) {
            return Result.failure(IllegalArgumentException("التقط أو اختر صورة جدول النواب/الاستشاريين أولاً."))
        }
        val prompt = geminiService.buildResidentsSchedulePrompt(defaultRole)
        val chain = buildProviderChain(prefs, null)
        return runFailoverChain(
            chain = chain,
            initialLog = "📋 قراءة جدول الأطباء النبطشيين (${jpegPages.size} صفحة)...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars ->
            val (raw, thinking, usedModel) = executeMultimodalSlot(
                slot = slot,
                prompt = prompt,
                jpegPages = jpegPages,
                expectJson = true,
                cachedGeminiModels = cachedGeminiModels,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars
            )
            Triple(geminiService.parseScheduleJson(raw), thinking, usedModel)
        }
    }

    suspend fun polishSbarHandover(
        prefs: WardSessionPrefs,
        rawSbar: String,
        cachedGeminiModels: List<String> = emptyList(),
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<String>> {
        val prompt = geminiService.buildSbarPolishPrompt(rawSbar)
        val chain = buildProviderChain(prefs, null)
        return runFailoverChain(
            chain = chain,
            initialLog = "✨ تنسيق وتحسين تقرير التسليم SBAR...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars ->
            executeMultimodalSlot(
                slot = slot,
                prompt = prompt,
                jpegPages = emptyList(),
                expectJson = false,
                cachedGeminiModels = cachedGeminiModels,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars
            )
        }
    }

    private suspend fun executeMultimodalSlot(
        slot: ProviderSlotConfig,
        prompt: String,
        jpegPages: List<ByteArray>,
        expectJson: Boolean,
        cachedGeminiModels: List<String>,
        onStep: (String) -> Unit,
        onThinking: (String) -> Unit,
        onChars: (Int) -> Unit
    ): Triple<String, String, String> = when (slot.provider) {
        AiProvider.GEMINI -> geminiService.streamMultimodalWithCascade(
            apiKey = slot.cleanKey,
            primaryModel = slot.effectiveModel,
            prompt = prompt,
            jpegPages = jpegPages,
            expectJson = expectJson,
            availableModels = cachedGeminiModels,
            onStepLog = onStep,
            onThinkingDelta = onThinking,
            onOutputChars = onChars
        )
        else -> openAiService.streamChatCompletion(
            slot = slot,
            userPrompt = prompt,
            jpegPages = jpegPages,
            expectJson = expectJson,
            onStepLog = onStep,
            onThinkingDelta = onThinking,
            onOutputChars = onChars
        )
    }

    internal fun buildProviderChain(
        prefs: WardSessionPrefs,
        preferredOverride: AiProvider?
    ): List<ProviderSlotConfig> {
        val all = prefs.configuredProviderSlots()
        if (all.isEmpty()) return emptyList()
        val ordered = if (preferredOverride != null) {
            val picked = all.firstOrNull { it.provider == preferredOverride }
            if (picked != null) listOf(picked) + all.filter { it.provider != preferredOverride } else all
        } else {
            all
        }
        return if (prefs.autoFailoverEnabled) ordered else listOf(ordered.first())
    }

    /**
     * Core deterministic failover loop (directly unit-testable).
     * Walks configured providers in priority order, emitting real-time step logs & streaming thoughts.
     */
    internal suspend fun <T> runFailoverChain(
        chain: List<ProviderSlotConfig>,
        initialLog: String,
        onProgress: (AiStreamProgress) -> Unit,
        block: suspend (
            slot: ProviderSlotConfig,
            emitStep: (String) -> Unit,
            emitThinking: (String) -> Unit,
            emitChars: (Int) -> Unit
        ) -> Triple<T, String, String>
    ): Result<AiRoutedOutcome<T>> {
        if (chain.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "لم يتم إضافة مفتاح AI بعد — افتح الإعدادات ← إعداد الذكاء الاصطناعي وأضف مفتاح Groq المجاني (الأسرع) أو Gemini خلال 30 ثانية."
                )
            )
        }

        val startAllMs = System.currentTimeMillis()
        val errors = mutableListOf<String>()
        val rawDiagnostics = mutableListOf<String>()

        onProgress(
            AiStreamProgress(
                provider = chain.first().provider,
                model = chain.first().effectiveModel,
                statusLabel = initialLog,
                stepLogEntry = initialLog
            )
        )

        for ((index, slot) in chain.withIndex()) {
            val modelLabel = slot.effectiveModel
            val connectMsg = "🔌 الاتصال بـ ${slot.provider.shortName} ($modelLabel)"
            onProgress(
                AiStreamProgress(
                    provider = slot.provider,
                    model = modelLabel,
                    statusLabel = connectMsg,
                    stepLogEntry = connectMsg
                )
            )
            try {
                val (resultData, thinkingText, usedModel) = block(
                    slot,
                    { step ->
                        onProgress(
                            AiStreamProgress(
                                provider = slot.provider,
                                model = modelLabel,
                                statusLabel = step,
                                stepLogEntry = step
                            )
                        )
                    },
                    { delta ->
                        onProgress(
                            AiStreamProgress(
                                provider = slot.provider,
                                model = modelLabel,
                                statusLabel = "🧠 ${slot.provider.shortName} يفكّر الآن...",
                                thinkingDelta = delta
                            )
                        )
                    },
                    { chars ->
                        onProgress(
                            AiStreamProgress(
                                provider = slot.provider,
                                model = modelLabel,
                                statusLabel = "✍️ استلام النتيجة من ${slot.provider.shortName} ($chars حرف)",
                                outputChars = chars
                            )
                        )
                    }
                )
                val sec = ((System.currentTimeMillis() - startAllMs) / 1000.0).coerceAtLeast(0.1)
                val doneMsg = "✓ اكتمل بنجاح عبر ${slot.provider.shortName} ($usedModel) خلال ${String.format(Locale.US, "%.1f", sec)} ث"
                onProgress(
                    AiStreamProgress(
                        provider = slot.provider,
                        model = usedModel,
                        statusLabel = doneMsg,
                        stepLogEntry = doneMsg
                    )
                )
                return Result.success(
                    AiRoutedOutcome(
                        data = resultData,
                        usedProvider = slot.provider,
                        usedModel = usedModel,
                        durationSec = sec,
                        thinkingSummary = thinkingText
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val shortReason = summarizeFailure(e)
                val rawTech = "${e.javaClass.simpleName}: ${e.message.orEmpty().take(500)}"
                errors.add("${slot.provider.shortName}: $shortReason")
                rawDiagnostics.add("[${slot.provider.shortName} | model=${slot.effectiveModel}]\n$rawTech")
                val nextSlot = chain.getOrNull(index + 1)
                if (nextSlot != null) {
                    val switchMsg = "⚠ تعذر ${slot.provider.shortName} ($shortReason) ← تحويل تلقائي إلى ${nextSlot.provider.shortName}"
                    onProgress(
                        AiStreamProgress(
                            provider = nextSlot.provider,
                            model = nextSlot.effectiveModel,
                            statusLabel = switchMsg,
                            stepLogEntry = switchMsg
                        )
                    )
                } else {
                    val failMsg = "✗ فشل ${slot.provider.shortName}: $shortReason"
                    onProgress(
                        AiStreamProgress(
                            provider = slot.provider,
                            model = modelLabel,
                            statusLabel = failMsg,
                            stepLogEntry = failMsg
                        )
                    )
                }
            }
        }

        val hint = if (chain.size == 1 && chain.first().provider == AiProvider.GEMINI) {
            "\n💡 نصيحة: لو سيرفر Gemini عليه ضغط دلوقتي — تقدر تضيف مفتاح Groq المجاني (30 ثانية) كبديل فوري!"
        } else ""

        val userFriendly = "تعذر إتمام الطلب:\n• ${errors.joinToString("\n• ")}$hint"
        val fullTech = rawDiagnostics.joinToString("\n\n")
        return Result.failure(AiDiagnosticException(userFriendly, fullTech))
    }

    private fun summarizeFailure(e: Throwable): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("Unable to resolve host", ignoreCase = true) -> "انقطاع إنترنت / DNS مؤقت"
            raw.contains("(503)") || raw.contains("high demand", ignoreCase = true) -> "ضغط عالٍ على السيرفر (503)"
            raw.contains("(429)") -> "تم بلوغ حد الاستخدام المجاني مؤقتاً (429)"
            raw.contains("(401)") || raw.contains("(403)") -> "مفتاح API غير صالح أو لم يتفعّل بعد (401)"
            raw.contains("(404)") -> "الموديل غير متاح على هذا المفتاح (404)"
            raw.contains("timeout", ignoreCase = true) -> "انتهت مهلة الاستجابة (السيرفر بطيء)"
            else -> raw.take(140).ifBlank { e.javaClass.simpleName }
        }
    }
}

class AiDiagnosticException(
    message: String,
    val technicalReport: String
) : IllegalStateException(message)

