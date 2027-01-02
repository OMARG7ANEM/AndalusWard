package com.andalushospital.warddoctor.ai

import com.andalushospital.warddoctor.data.entity.DoctorEntity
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
                        val isUserProChoice = GeminiClinicalService.isHeavyReasoningModel(slot.effectiveModel)
                        val isNotFound = msg.contains("(404)")
                        if (isAuthOrOffline) {
                            Result.failure(err)
                        } else {
                            onStep?.invoke("🔍 جلب الموديلات المفعّلة على مفتاحك")
                            val discovered = geminiService.listAvailableModels(slot.cleanKey).getOrNull().orEmpty()
                            val rawAlts = GeminiClinicalService.buildFastCandidateChain(
                                primaryModel = slot.effectiveModel,
                                discoveredModels = discovered,
                                maxCandidates = 5
                            ).drop(1)
                            // Never silently downgrade a user-selected Helium/Hydrogen/Pro model to Flash-Lite!
                            // Only try sibling high-tier models (e.g. gemini-helium <-> gemini-4-helium <-> gemini-4-hydrogen) unless 404.
                            val alts = if (isUserProChoice && !isNotFound) {
                                rawAlts.filter { GeminiClinicalService.isHeavyReasoningModel(it) }.take(2)
                            } else {
                                rawAlts.take(3)
                            }

                            for (alt in alts) {
                                onStep?.invoke("⚡ تجربة بديل: $alt")
                                val retry = geminiService.testConnection(slot.cleanKey, alt)
                                if (retry.isSuccess) {
                                    return Result.success("Auto-switched → ${retry.getOrThrow()}" to alt)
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
        paperSkill: HospitalPaperSkill = HospitalPaperSkill.AUTO_DETECT,
        knownDoctors: List<DoctorEntity> = emptyList(),
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (jpegPages.isEmpty()) {
            return Result.failure(IllegalArgumentException("التقط أو اختر صورة ورقة واحدة على الأقل."))
        }
        // Static systemInstruction stays byte-identical across scans -> unlocks Gemini 4's 95% Implicit Context Cache!
        val systemInstruction = HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = paperSkill
        )
        val thinkingDepth = prefs.aiThinkingDepth
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, preferredProviderOverride)

        // Single-page fast path
        if (jpegPages.size == 1) {
            val kb = (jpegPages.first().size / 1024).coerceAtLeast(1)
            val userPrompt = HospitalPaperSkillPrompts.buildDynamicUserContext(
                mode = "PAPER_SCAN",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber,
                knownDoctors = knownDoctors,
                doctorNote = doctorNote
            )
            return runFailoverChainTracked(
                chain = chain,
                initialLog = "مهارة: ${paperSkill.labelAr} • عمق التفكير: ${thinkingDepth.apiLevel} (${kb} KB)",
                onProgress = onProgress
            ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
                val (raw, thinking, usedModel) = executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = systemInstruction,
                    userPrompt = userPrompt,
                    jpegPages = jpegPages,
                    expectJson = true,
                    thinkingDepth = thinkingDepth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
                emitStep("✓ استلام الرد — جاري تنظيم البيانات السريرية للتحقق...")
                val parsed = geminiService.parseExtractionJson(raw, "PAPER_SCAN")
                Triple(parsed, thinking, usedModel)
            }
        }

        // Multi-page precision path: analyze ONE page at a time so vision attention stays 100% sharp
        // and room numbers / vitals / names NEVER bleed across pages, while reusing the cached systemInstruction!
        val startMs = System.currentTimeMillis()
        val pageResults = mutableListOf<AiExtractionResult>()
        val combinedThoughts = StringBuilder()
        var lastProvider = chain.firstOrNull()?.provider ?: prefs.effectiveActiveProvider
        var lastModel = chain.firstOrNull()?.effectiveModel.orEmpty()

        for ((idx, pageBytes) in jpegPages.withIndex()) {
            val pageNum = idx + 1
            val kb = (pageBytes.size / 1024).coerceAtLeast(1)
            val pagePrompt = HospitalPaperSkillPrompts.buildDynamicUserContext(
                mode = "PAPER_SCAN",
                activeFloor = activeFloor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber,
                knownDoctors = knownDoctors,
                doctorNote = doctorNote,
                pageIndex = pageNum,
                totalPages = jpegPages.size
            )

            val pageOutcome = runFailoverChainTracked(
                chain = chain,
                initialLog = "صفحة $pageNum/${jpegPages.size} • ${paperSkill.labelAr} • ${thinkingDepth.apiLevel} (${kb} KB)",
                onProgress = onProgress
            ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
                val (raw, thinking, usedModel) = executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = systemInstruction,
                    userPrompt = pagePrompt,
                    jpegPages = listOf(pageBytes),
                    expectJson = true,
                    thinkingDepth = thinkingDepth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
                val parsed = geminiService.parseExtractionJson(raw, "PAPER_SCAN")
                emitStep("✓ صفحة $pageNum/${jpegPages.size}: تم استخراج ${parsed.roomUpdates.size} غرفة")
                Triple(parsed, thinking, usedModel)
            }

            if (pageOutcome.isFailure) {
                val err = pageOutcome.exceptionOrNull()!!
                val prefix = "توقفت القراءة عند الصفحة $pageNum من ${jpegPages.size}:\n"
                val wrapped = if (err is AiDiagnosticException) {
                    AiDiagnosticException(prefix + err.message.orEmpty(), "Page $pageNum/${jpegPages.size} failed\n${err.technicalReport}")
                } else {
                    IllegalStateException(prefix + (err.message ?: err.javaClass.simpleName), err)
                }
                return Result.failure(wrapped)
            }

            val ok = pageOutcome.getOrThrow()
            lastProvider = ok.usedProvider
            lastModel = ok.usedModel
            pageResults.add(ok.data)
            if (ok.thinkingSummary.isNotBlank()) {
                if (combinedThoughts.isNotEmpty()) combinedThoughts.append("\n\n")
                combinedThoughts.append("─── صفحة $pageNum/${jpegPages.size} ───\n").append(ok.thinkingSummary)
            }
        }

        val merged = mergePageExtractions(pageResults)
        val totalSec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
        onProgress(
            AiStreamProgress(
                provider = lastProvider,
                model = lastModel,
                statusLabel = "✓ تم دمج ${jpegPages.size} صفحات بدقة (${merged.roomUpdates.size} غرفة)",
                stepLogEntry = "✓ تم دمج ${jpegPages.size} صفحات بدون خلط أرقام ← ${merged.roomUpdates.size} غرفة جاهزة للمراجعة"
            )
        )
        return Result.success(
            AiRoutedOutcome(
                data = merged,
                usedProvider = lastProvider,
                usedModel = lastModel,
                durationSec = totalSec,
                thinkingSummary = combinedThoughts.toString()
            )
        )
    }

    suspend fun analyzeVoiceDictation(
        prefs: WardSessionPrefs,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        knownDoctors: List<DoctorEntity> = emptyList(),
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        consultFocusMode: Boolean = false,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("التسجيل الصوتي فارغ."))
        }
        val groqSlot = prefs.slotFor(AiProvider.GROQ).takeIf { it.isConfigured }
        val baseChain = buildProviderChain(prefs, preferredProviderOverride)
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

        val effectiveMode = if (consultFocusMode) "VOICE_CONSULT" else "VOICE_DICTATION"
        val systemInstruction = HospitalPaperSkillPrompts.buildStaticSystemInstruction(mode = effectiveMode)
        val voiceContext = HospitalPaperSkillPrompts.buildDynamicUserContext(
            mode = effectiveMode,
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber,
            knownDoctors = knownDoctors
        )
        // Voice dictation is short spoken audio — LOW thinking cuts Helium TTFT from ~33s down to 3–6s with identical accuracy!
        val thinkingDepth = if (prefs.aiThinkingDepth == AiThinkingDepth.HIGH) AiThinkingDepth.MEDIUM else AiThinkingDepth.LOW
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy

        var cachedWhisperTranscript: String? = null

        return runFailoverChainTracked(
            chain = audioChain,
            initialLog = if (consultFocusMode) {
                "تجهيز تسجيل طلب العرض (${(audioBytes.size / 1024).coerceAtLeast(1)} KB • صيغة الواتساب)..."
            } else {
                "تجهيز التسجيل الصوتي (${(audioBytes.size / 1024).coerceAtLeast(1)} KB • عمق ${thinkingDepth.apiLevel})..."
            },
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
            when {
                slot.provider == AiProvider.GEMINI -> {
                    val (raw, thinking, usedModel) = geminiService.streamMultimodalWithCascade(
                        apiKey = slot.cleanKey,
                        primaryModel = slot.effectiveModel,
                        prompt = voiceContext,
                        systemInstruction = systemInstruction,
                        audioBytes = audioBytes,
                        audioMimeType = mimeType,
                        expectJson = true,
                        thinkingDepth = thinkingDepth,
                        availableModels = cachedGeminiModels,
                        backupApiKeys = backupGeminiKeys,
                        accountLabels = accountLabels,
                        quotaFallbackPolicy = quotaPolicy,
                        onStepLog = emitStep,
                        onThinkingDelta = emitThinking,
                        onOutputChars = emitChars,
                        onActiveModel = emitActiveModel
                    )
                    emitStep("✓ استلام الرد — جاري تنظيم الأوامر الطبية...")
                    Triple(geminiService.parseExtractionJson(raw, effectiveMode), thinking, usedModel)
                }
                groqSlot != null -> {
                    val transcript = cachedWhisperTranscript ?: run {
                        emitStep("تحويل الصوت المصري بـ Groq Whisper Large v3 Turbo...")
                        val text = openAiService.transcribeAudioWithGroq(groqSlot.cleanKey, audioBytes, mimeType).getOrThrow()
                        cachedWhisperTranscript = text
                        emitThinking("نص التفريغ الصوتي:\n\"$text\"\n\n")
                        emitStep("✓ تم تفريغ الصوت — جاري استخراج الغرف والأوامر الطبية...")
                        text
                    }
                    val fullPrompt = "$voiceContext\n\nTRANSCRIBED VOICE DICTATION:\n$transcript"
                    val (raw, thinking, usedModel) = openAiService.streamChatCompletion(
                        slot = slot,
                        systemPrompt = systemInstruction,
                        userPrompt = fullPrompt,
                        jpegPages = emptyList(),
                        expectJson = true,
                        onStepLog = emitStep,
                        onThinkingDelta = emitThinking,
                        onOutputChars = emitChars,
                        onActiveModel = emitActiveModel
                    )
                    val parsed = geminiService.parseExtractionJson(raw, effectiveMode)
                    val finalParsed = if (parsed.transcriptOrOcrSummary.isBlank()) {
                        parsed.copy(transcriptOrOcrSummary = transcript)
                    } else parsed
                    val combinedThinking = buildString {
                        append("Whisper Transcript:\n").append(transcript)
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
        knownDoctors: List<DoctorEntity> = emptyList(),
        cachedGeminiModels: List<String> = emptyList(),
        preferredProviderOverride: AiProvider? = null,
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        if (rawText.isBlank()) {
            return Result.failure(IllegalArgumentException("اكتب أو الصق ملاحظات الحالة أولاً."))
        }
        val systemInstruction = HospitalPaperSkillPrompts.buildStaticSystemInstruction(mode = "TEXT_NOTE")
        val userPrompt = HospitalPaperSkillPrompts.buildDynamicUserContext(
            mode = "TEXT_NOTE",
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber,
            knownDoctors = knownDoctors,
            rawText = rawText
        )
        val thinkingDepth = prefs.aiThinkingDepth
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, preferredProviderOverride)

        return runFailoverChainTracked(
            chain = chain,
            initialLog = "تحليل النص السريري واستخراج الغرف والأوامر...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
            val (raw, thinking, usedModel) = executeMultimodalSlot(
                slot = slot,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                jpegPages = emptyList(),
                expectJson = true,
                thinkingDepth = thinkingDepth,
                cachedGeminiModels = cachedGeminiModels,
                backupGeminiKeys = backupGeminiKeys,
                accountLabels = accountLabels,
                quotaFallbackPolicy = quotaPolicy,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars,
                onActiveModel = emitActiveModel
            )
            Triple(geminiService.parseExtractionJson(raw, "TEXT_NOTE"), thinking, usedModel)
        }
    }

    /**
     * 1-Tap 120% Adversarial Clinical Self-Audit ("راجع بدقة 120%"):
     * Re-inspects the original photos / voice / text alongside the current draft JSON to hunt down
     * ANY handwriting misread, swapped Consultant/Resident, wrong digit, or English task!
     */
    suspend fun auditExtraction120(
        prefs: WardSessionPrefs,
        currentDraft: AiExtractionResult,
        originalJpegPages: List<ByteArray> = emptyList(),
        originalAudioBytes: ByteArray? = null,
        originalRawText: String = "",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        knownDoctors: List<DoctorEntity> = emptyList(),
        cachedGeminiModels: List<String> = emptyList(),
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        val draftJson = kotlinx.serialization.json.Json { encodeDefaults = false }
            .encodeToString(AiExtractionResult.serializer(), currentDraft)
        val systemInstruction = HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = currentDraft.sourceMode.ifBlank { "PAPER_SCAN" }
        )
        val shiftContext = HospitalPaperSkillPrompts.buildDynamicUserContext(
            mode = currentDraft.sourceMode.ifBlank { "PAPER_SCAN" },
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber,
            knownDoctors = knownDoctors,
            rawText = originalRawText
        )
        val auditPrompt = HospitalPaperSkillPrompts.buildSelfAuditUserPrompt(
            currentDraftJson = draftJson,
            dynamicShiftContext = shiftContext
        )
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, null)
        // Use MEDIUM (or user's HIGH) for thorough adversarial verification
        val depth = if (prefs.aiThinkingDepth == AiThinkingDepth.HIGH) AiThinkingDepth.HIGH else AiThinkingDepth.MEDIUM

        return runFailoverChainTracked(
            chain = chain,
            initialLog = "🔍 مراجعة وتدقيق سريري كامل بدقة 120% ضد الورقة الأصلية...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
            val (raw, thinking, usedModel) = if (slot.provider == AiProvider.GEMINI && originalAudioBytes != null && originalJpegPages.isEmpty()) {
                geminiService.streamMultimodalWithCascade(
                    apiKey = slot.cleanKey,
                    primaryModel = slot.effectiveModel,
                    prompt = auditPrompt,
                    systemInstruction = systemInstruction,
                    audioBytes = originalAudioBytes,
                    audioMimeType = "audio/mp4",
                    expectJson = true,
                    thinkingDepth = depth,
                    availableModels = cachedGeminiModels,
                    backupApiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStepLog = emitStep,
                    onThinkingDelta = emitThinking,
                    onOutputChars = emitChars,
                    onActiveModel = emitActiveModel
                )
            } else {
                executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = systemInstruction,
                    userPrompt = auditPrompt,
                    jpegPages = originalJpegPages.take(4),
                    expectJson = true,
                    thinkingDepth = depth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
            }
            emitStep("✓ اكتملت المراجعة الذاتية 120% — جاري تحديث بوكس التأكيد...")
            Triple(geminiService.parseExtractionJson(raw, currentDraft.sourceMode), thinking, usedModel)
        }
    }

    /**
     * Interactive Post-Read Refinement Chat ("محادثة تعديل مباشر مع الذكاء الاصطناعي"):
     * Applies the doctor's conversational instruction directly against the original photos/audio + current draft!
     */
    suspend fun refineExtractionWithChat(
        prefs: WardSessionPrefs,
        doctorInstruction: String,
        chatHistory: List<AiChatTurn>,
        currentDraft: AiExtractionResult,
        originalJpegPages: List<ByteArray> = emptyList(),
        originalAudioBytes: ByteArray? = null,
        originalRawText: String = "",
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int? = null,
        knownDoctors: List<DoctorEntity> = emptyList(),
        cachedGeminiModels: List<String> = emptyList(),
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<AiExtractionResult>> {
        val draftJson = kotlinx.serialization.json.Json { encodeDefaults = false }
            .encodeToString(AiExtractionResult.serializer(), currentDraft)
        val historyStr = chatHistory.takeLast(8).joinToString("\n") { t ->
            "${if (t.isUser) "Doctor" else "AI"}: ${t.text}"
        }
        val systemInstruction = HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = currentDraft.sourceMode.ifBlank { "PAPER_SCAN" }
        )
        val shiftContext = HospitalPaperSkillPrompts.buildDynamicUserContext(
            mode = currentDraft.sourceMode.ifBlank { "PAPER_SCAN" },
            activeFloor = activeFloor,
            allFloors = allFloors,
            activeCharts = activeCharts,
            focusRoomNumber = focusRoomNumber,
            knownDoctors = knownDoctors,
            rawText = originalRawText
        )
        val chatPrompt = HospitalPaperSkillPrompts.buildRefinementChatUserPrompt(
            doctorInstruction = doctorInstruction,
            chatHistoryText = historyStr,
            currentDraftJson = draftJson,
            dynamicShiftContext = shiftContext
        )
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, null)
        // Fast conversational turn: LOW unless user selected HIGH
        val depth = if (prefs.aiThinkingDepth == AiThinkingDepth.HIGH) AiThinkingDepth.MEDIUM else AiThinkingDepth.LOW

        return runFailoverChainTracked(
            chain = chain,
            initialLog = "💬 جاري تنفيذ تعديلك ومراجعة الورقة الأصلية...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
            val (raw, thinking, usedModel) = if (slot.provider == AiProvider.GEMINI && originalAudioBytes != null && originalJpegPages.isEmpty()) {
                geminiService.streamMultimodalWithCascade(
                    apiKey = slot.cleanKey,
                    primaryModel = slot.effectiveModel,
                    prompt = chatPrompt,
                    systemInstruction = systemInstruction,
                    audioBytes = originalAudioBytes,
                    audioMimeType = "audio/mp4",
                    expectJson = true,
                    thinkingDepth = depth,
                    availableModels = cachedGeminiModels,
                    backupApiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStepLog = emitStep,
                    onThinkingDelta = emitThinking,
                    onOutputChars = emitChars,
                    onActiveModel = emitActiveModel
                )
            } else {
                executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = systemInstruction,
                    userPrompt = chatPrompt,
                    jpegPages = originalJpegPages.take(4),
                    expectJson = true,
                    thinkingDepth = depth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
            }
            emitStep("✓ تم تطبيق تعديلك وتحديث النتيجة!")
            Triple(geminiService.parseExtractionJson(raw, currentDraft.sourceMode), thinking, usedModel)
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
            return Result.failure(IllegalArgumentException("التقط أو اختر صورة أو ملف PDF لجدول النواب/الاستشاريين أولاً."))
        }
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, null)
        val depth = prefs.aiThinkingDepth

        if (jpegPages.size == 1) {
            val prompt = geminiService.buildResidentsSchedulePrompt(defaultRole, pageIndex = 1, totalPages = 1)
            return runFailoverChainTracked(
                chain = chain,
                initialLog = "قراءة جدول الأطباء (${(jpegPages.first().size / 1024).coerceAtLeast(1)} KB)...",
                onProgress = onProgress
            ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
                val (raw, thinking, usedModel) = executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = null,
                    userPrompt = prompt,
                    jpegPages = jpegPages,
                    expectJson = true,
                    thinkingDepth = depth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
                Triple(geminiService.parseScheduleJson(raw), thinking, usedModel)
            }
        }

        // Multi-page PDF / photo precision path: read 1 page at a time so 6-page monthly consultant schedules NEVER truncate or mix columns!
        val startMs = System.currentTimeMillis()
        val allDoctors = mutableListOf<AiScannedResident>()
        val combinedThoughts = StringBuilder()
        var detectedDate = ""
        var detectedPeriod = ""
        var isRecurring = false
        val notesParts = mutableListOf<String>()
        var lastProvider = chain.firstOrNull()?.provider ?: prefs.effectiveActiveProvider
        var lastModel = chain.firstOrNull()?.effectiveModel.orEmpty()

        for ((idx, pageBytes) in jpegPages.withIndex()) {
            val pageNum = idx + 1
            val prompt = geminiService.buildResidentsSchedulePrompt(defaultRole, pageIndex = pageNum, totalPages = jpegPages.size)
            val outcome = runFailoverChainTracked(
                chain = chain,
                initialLog = "قراءة صفحة $pageNum/${jpegPages.size} من الجدول (${(pageBytes.size / 1024).coerceAtLeast(1)} KB)...",
                onProgress = onProgress
            ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
                val (raw, thinking, usedModel) = executeMultimodalSlot(
                    slot = slot,
                    systemInstruction = null,
                    userPrompt = prompt,
                    jpegPages = listOf(pageBytes),
                    expectJson = true,
                    thinkingDepth = depth,
                    cachedGeminiModels = cachedGeminiModels,
                    backupGeminiKeys = backupGeminiKeys,
                    accountLabels = accountLabels,
                    quotaFallbackPolicy = quotaPolicy,
                    onStep = emitStep,
                    onThinking = emitThinking,
                    onChars = emitChars,
                    onActiveModel = emitActiveModel
                )
                val parsed = geminiService.parseScheduleJson(raw)
                emitStep("✓ صفحة $pageNum/${jpegPages.size}: استخراج ${parsed.residents.size} طبيب")
                Triple(parsed, thinking, usedModel)
            }
            if (outcome.isFailure) {
                if (allDoctors.isEmpty()) return outcome
                notesParts.add("تعذر قراءة صفحة $pageNum: ${outcome.exceptionOrNull()?.message.orEmpty().take(80)}")
                continue
            }
            val ok = outcome.getOrThrow()
            lastProvider = ok.usedProvider
            lastModel = ok.usedModel
            if (detectedDate.isBlank() && ok.data.shiftDateDetected.isNotBlank()) detectedDate = ok.data.shiftDateDetected
            if (detectedPeriod.isBlank() && ok.data.schedulePeriodLabel.isNotBlank()) detectedPeriod = ok.data.schedulePeriodLabel
            if (ok.data.isRecurringMonthlyOrWeekly || ok.data.residents.any { it.hasScheduleRule }) isRecurring = true
            if (ok.data.notes.isNotBlank()) notesParts.add(ok.data.notes.trim())
            allDoctors.addAll(ok.data.residents)
            if (ok.thinkingSummary.isNotBlank()) {
                if (combinedThoughts.isNotEmpty()) combinedThoughts.append("\n\n")
                combinedThoughts.append("─── صفحة $pageNum/${jpegPages.size} ───\n").append(ok.thinkingSummary)
            }
        }

        val merged = AiResidentScheduleResult(
            shiftDateDetected = detectedDate,
            schedulePeriodLabel = detectedPeriod.ifBlank { detectedDate },
            isRecurringMonthlyOrWeekly = isRecurring,
            notes = notesParts.distinct().joinToString(" • "),
            residents = allDoctors
        )
        val totalSec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
        onProgress(
            AiStreamProgress(
                provider = lastProvider,
                model = lastModel,
                statusLabel = "✓ اكتمل دمج ${jpegPages.size} صفحات (${merged.residents.size} طبيب)",
                stepLogEntry = "✓ تم قراءة ${jpegPages.size} صفحات ← ${merged.residents.size} طبيب جاهزين للمراجعة"
            )
        )
        return Result.success(
            AiRoutedOutcome(
                data = merged,
                usedProvider = lastProvider,
                usedModel = lastModel,
                durationSec = totalSec,
                thinkingSummary = combinedThoughts.toString()
            )
        )
    }

    suspend fun polishSbarHandover(
        prefs: WardSessionPrefs,
        rawSbar: String,
        cachedGeminiModels: List<String> = emptyList(),
        onProgress: (AiStreamProgress) -> Unit
    ): Result<AiRoutedOutcome<String>> {
        val prompt = geminiService.buildSbarPolishPrompt(rawSbar)
        val keyProfiles = prefs.allGeminiKeyProfiles()
        val backupGeminiKeys = prefs.backupGeminiApiKeysList()
        val accountLabels = keyProfiles.map { it.label }
        val quotaPolicy = prefs.geminiQuotaFallbackPolicy
        val chain = buildProviderChain(prefs, null)
        return runFailoverChainTracked(
            chain = chain,
            initialLog = "تنسيق وتحسين تقرير التسليم SBAR...",
            onProgress = onProgress
        ) { slot, emitStep, emitThinking, emitChars, emitActiveModel ->
            executeMultimodalSlot(
                slot = slot,
                systemInstruction = null,
                userPrompt = prompt,
                jpegPages = emptyList(),
                expectJson = false,
                thinkingDepth = AiThinkingDepth.LOW,
                cachedGeminiModels = cachedGeminiModels,
                backupGeminiKeys = backupGeminiKeys,
                accountLabels = accountLabels,
                quotaFallbackPolicy = quotaPolicy,
                onStep = emitStep,
                onThinking = emitThinking,
                onChars = emitChars,
                onActiveModel = emitActiveModel
            )
        }
    }

    private suspend fun executeMultimodalSlot(
        slot: ProviderSlotConfig,
        systemInstruction: String?,
        userPrompt: String,
        jpegPages: List<ByteArray>,
        expectJson: Boolean,
        thinkingDepth: AiThinkingDepth,
        cachedGeminiModels: List<String>,
        backupGeminiKeys: List<String> = emptyList(),
        accountLabels: List<String> = emptyList(),
        quotaFallbackPolicy: GeminiQuotaFallbackPolicy = GeminiQuotaFallbackPolicy.SMART_HYBRID,
        onStep: (String) -> Unit,
        onThinking: (String) -> Unit,
        onChars: (Int) -> Unit,
        onActiveModel: (String) -> Unit
    ): Triple<String, String, String> = when (slot.provider) {
        AiProvider.GEMINI -> geminiService.streamMultimodalWithCascade(
            apiKey = slot.cleanKey,
            primaryModel = slot.effectiveModel,
            prompt = userPrompt,
            systemInstruction = systemInstruction,
            jpegPages = jpegPages,
            expectJson = expectJson,
            thinkingDepth = thinkingDepth,
            availableModels = cachedGeminiModels,
            backupApiKeys = backupGeminiKeys,
            accountLabels = accountLabels,
            quotaFallbackPolicy = quotaFallbackPolicy,
            onStepLog = onStep,
            onThinkingDelta = onThinking,
            onOutputChars = onChars,
            onActiveModel = onActiveModel
        )
        else -> openAiService.streamChatCompletion(
            slot = slot,
            systemPrompt = systemInstruction,
            userPrompt = userPrompt,
            jpegPages = jpegPages,
            expectJson = expectJson,
            onStepLog = onStep,
            onThinkingDelta = onThinking,
            onOutputChars = onChars,
            onActiveModel = onActiveModel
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

    /** Backward-compatible 4-arg failover loop (used by unit tests). */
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
    ): Result<AiRoutedOutcome<T>> = runFailoverChainTracked(chain, initialLog, onProgress) { slot, emitStep, emitThinking, emitChars, _ ->
        block(slot, emitStep, emitThinking, emitChars)
    }

    /**
     * Core deterministic failover loop with live active-model updates (so UI immediately reflects
     * Gemini cascades like `gemini-4-helium` -> `gemini-helium` -> `gemini-4-hydrogen`).
     */
    internal suspend fun <T> runFailoverChainTracked(
        chain: List<ProviderSlotConfig>,
        initialLog: String,
        onProgress: (AiStreamProgress) -> Unit,
        block: suspend (
            slot: ProviderSlotConfig,
            emitStep: (String) -> Unit,
            emitThinking: (String) -> Unit,
            emitChars: (Int) -> Unit,
            emitActiveModel: (String) -> Unit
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
            var activeModel = slot.effectiveModel
            val connectMsg = "الاتصال بـ ${slot.provider.shortName} ($activeModel)"
            onProgress(
                AiStreamProgress(
                    provider = slot.provider,
                    model = activeModel,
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
                                model = activeModel,
                                statusLabel = step,
                                stepLogEntry = step
                            )
                        )
                    },
                    { delta ->
                        onProgress(
                            AiStreamProgress(
                                provider = slot.provider,
                                model = activeModel,
                                statusLabel = "${slot.provider.shortName} ($activeModel) يفكّر الآن...",
                                thinkingDelta = delta
                            )
                        )
                    },
                    { chars ->
                        onProgress(
                            AiStreamProgress(
                                provider = slot.provider,
                                model = activeModel,
                                statusLabel = "استلام النتيجة من ${slot.provider.shortName} ($chars حرف)",
                                outputChars = chars
                            )
                        )
                    },
                    { switchedModel ->
                        if (switchedModel.isNotBlank() && switchedModel != activeModel) {
                            activeModel = switchedModel
                            onProgress(
                                AiStreamProgress(
                                    provider = slot.provider,
                                    model = activeModel,
                                    statusLabel = "التبديل إلى ${slot.provider.shortName} ($activeModel)..."
                                )
                            )
                        }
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
                rawDiagnostics.add("[${slot.provider.shortName} | model=$activeModel]\n$rawTech")
                val nextSlot = chain.getOrNull(index + 1)
                if (nextSlot != null) {
                    val switchMsg = "تعذر ${slot.provider.shortName} ($shortReason) ← تحويل تلقائي إلى ${nextSlot.provider.shortName}"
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
                            model = activeModel,
                            statusLabel = failMsg,
                            stepLogEntry = failMsg
                        )
                    )
                }
            }
        }

        val hint = if (chain.size == 1 && chain.first().provider == AiProvider.GEMINI) {
            "\nنصيحة: يمكنك إضافة مفتاح Gemini احتياطي من مشروع مجاني آخر، أو إضافة Groq المجاني كبديل تلقائي فوري."
        } else ""

        val userFriendly = "تعذر إتمام القراءة:\n• ${errors.joinToString("\n• ")}$hint"
        val fullTech = rawDiagnostics.joinToString("\n\n")
        return Result.failure(AiDiagnosticException(userFriendly, fullTech))
    }

    private fun summarizeFailure(e: Throwable): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("Unable to resolve host", ignoreCase = true) -> "انقطاع إنترنت أو DNS مؤقت"
            raw.contains("(503)") || raw.contains("high demand", ignoreCase = true) || raw.contains("overloaded", ignoreCase = true) ->
                "ضغط عالٍ على السيرفر (503)"
            raw.contains("(429)") || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) || raw.contains("quota", ignoreCase = true) ->
                "تم بلوغ حد الاستخدام المجاني مؤقتاً (429)"
            raw.contains("(401)") || raw.contains("(403)") -> "مفتاح API غير صالح أو لم يتفعّل بعد (401)"
            raw.contains("(404)") -> "الموديل غير متاح على هذا المفتاح (404)"
            raw.contains("stalled with 0 bytes", ignoreCase = true) ->
                "تأخر بدء الاستجابة من السيرفر (الشبكة أو السيرفر مزدحم)"
            raw.contains("timeout", ignoreCase = true) -> "انتهت مهلة الاستجابة (جرّب عمق التفكير السريع LOW)"
            raw.contains("Unexpected JSON", ignoreCase = true) ||
                raw.contains("Expected ", ignoreCase = true) && raw.contains("JSON", ignoreCase = true) ||
                e is kotlinx.serialization.SerializationException ->
                "استلمنا ردّاً غير مكتمل التنسيق من الموديل — أعد المحاولة أو جرّب عمق سريع (LOW)"
            raw.contains("unexpected end of stream", ignoreCase = true) ||
                e is java.io.EOFException ||
                raw.contains("stream was reset", ignoreCase = true) ->
                "انقطع الاتصال أثناء وصول الرد — أعد المحاولة"
            else -> raw.take(140).ifBlank { e.javaClass.simpleName }
        }
    }

    companion object {
        /**
         * Deterministically merges multiple single-page OCR extractions into one unified result:
         * - Rooms with the same `roomNumber` (or same normalized `patientName` when roomNumber is absent)
         *   are merged cleanly into a single `AiRoomUpdate`.
         * - Different rooms stay 100% isolated (zero cross-page number or doctor leakage!).
         */
        internal fun mergePageExtractions(pages: List<AiExtractionResult>): AiExtractionResult {
            if (pages.isEmpty()) return AiExtractionResult(sourceMode = "PAPER_SCAN")
            if (pages.size == 1) return pages.first()

            val mergedRooms = mutableListOf<AiRoomUpdate>()
            for (page in pages) {
                for (upd in page.roomUpdates) {
                    val matchIdx = findMatchingRoomIndex(mergedRooms, upd)
                    if (matchIdx >= 0) {
                        mergedRooms[matchIdx] = mergeRoomUpdates(mergedRooms[matchIdx], upd)
                    } else {
                        mergedRooms.add(upd)
                    }
                }
            }

            val combinedSummary = pages.mapIndexedNotNull { idx, p ->
                val text = p.transcriptOrOcrSummary.trim()
                if (text.isBlank()) null else "【صفحة ${idx + 1}】\n$text"
            }.joinToString("\n\n")

            val combinedWarnings = pages.flatMap { it.globalWarnings }
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            return AiExtractionResult(
                sourceMode = pages.first().sourceMode,
                transcriptOrOcrSummary = combinedSummary,
                globalWarnings = combinedWarnings,
                roomUpdates = mergedRooms
            )
        }

        private fun normalizeNameKey(raw: String?): String =
            raw.orEmpty().trim().replace(Regex("\\s+"), " ").lowercase()

        private fun findMatchingRoomIndex(existing: List<AiRoomUpdate>, incoming: AiRoomUpdate): Int {
            val roomNum = incoming.roomNumber
            if (roomNum != null) {
                val byNum = existing.indexOfFirst { it.roomNumber == roomNum }
                if (byNum >= 0) return byNum
            }
            val nameKey = normalizeNameKey(incoming.patientName)
            if (nameKey.length >= 4) {
                val byName = existing.indexOfFirst { existingItem ->
                    val existingKey = normalizeNameKey(existingItem.patientName)
                    val sameRoomCompatible = roomNum == null || existingItem.roomNumber == null || existingItem.roomNumber == roomNum
                    sameRoomCompatible && existingKey.length >= 4 && existingKey == nameKey
                }
                if (byName >= 0) return byName
            }
            return -1
        }

        private fun pickNonBlank(a: String?, b: String?): String? =
            a?.takeIf { it.isNotBlank() } ?: b?.takeIf { it.isNotBlank() }

        private fun joinNotes(a: String?, b: String?): String? {
            val cleanA = a?.trim().orEmpty()
            val cleanB = b?.trim().orEmpty()
            return when {
                cleanA.isBlank() && cleanB.isBlank() -> null
                cleanA.isBlank() -> cleanB
                cleanB.isBlank() -> cleanA
                cleanA.contains(cleanB, ignoreCase = true) -> cleanA
                cleanB.contains(cleanA, ignoreCase = true) -> cleanB
                else -> "$cleanA | $cleanB"
            }
        }

        private fun mergeRoomUpdates(a: AiRoomUpdate, b: AiRoomUpdate): AiRoomUpdate {
            val combinedVitals = (a.allVitals() + b.allVitals()).distinctBy {
                listOf(it.bpSystolic, it.bpDiastolic, it.heartRate, it.spo2, it.temperature, it.rbs, it.recordedTime)
            }
            val combinedMeds = (a.medications + b.medications).distinctBy {
                "${it.sheetType}|${it.drugName.trim().lowercase()}|${it.dose.trim().lowercase()}|${it.frequency.trim().lowercase()}"
            }
            val combinedOrders = (a.orders + b.orders).distinctBy {
                "${it.category}|${it.title.trim().lowercase()}"
            }
            val combinedEvents = (a.events + b.events).distinctBy {
                "${it.eventType}|${it.title.trim().lowercase()}|${it.eventTime.orEmpty()}"
            }
            val combinedTasks = (a.tasks + b.tasks).distinctBy {
                it.title.trim().lowercase()
            }
            val mergedConfidence = when {
                a.confidence.equals("LOW_VERIFY", true) || b.confidence.equals("LOW_VERIFY", true) -> "LOW_VERIFY"
                a.confidence.equals("MEDIUM", true) || b.confidence.equals("MEDIUM", true) -> "MEDIUM"
                else -> "HIGH"
            }
            return a.copy(
                roomNumber = a.roomNumber ?: b.roomNumber,
                roomNumberRaw = a.roomNumberRaw.ifBlank { b.roomNumberRaw },
                patientName = pickNonBlank(a.patientName, b.patientName),
                age = a.age?.takeIf { it > 0 } ?: b.age,
                gender = pickNonBlank(a.gender, b.gender),
                mrn = pickNonBlank(a.mrn, b.mrn),
                specialty = pickNonBlank(a.specialty, b.specialty),
                isPostIcu = a.isPostIcu ?: b.isPostIcu,
                attendingDoctor = pickNonBlank(a.attendingDoctor, b.attendingDoctor),
                attendingDoctorPhone = pickNonBlank(a.attendingDoctorPhone, b.attendingDoctorPhone),
                residentDoctor = pickNonBlank(a.residentDoctor, b.residentDoctor),
                residentPhone = pickNonBlank(a.residentPhone, b.residentPhone),
                diagnosis = joinNotes(a.diagnosis, b.diagnosis),
                careStatus = pickNonBlank(a.careStatus, b.careStatus),
                acuity = pickNonBlank(a.acuity, b.acuity),
                allergies = joinNotes(a.allergies, b.allergies),
                comorbidities = joinNotes(a.comorbidities, b.comorbidities),
                customTags = joinNotes(a.customTags, b.customTags),
                isNpo = a.isNpo ?: b.isNpo,
                isIsolation = a.isIsolation ?: b.isIsolation,
                isFallRisk = a.isFallRisk ?: b.isFallRisk,
                isOnAnticoagulant = a.isOnAnticoagulant ?: b.isOnAnticoagulant,
                bloodGroupRh = pickNonBlank(a.bloodGroupRh, b.bloodGroupRh),
                lmpDateIso = pickNonBlank(a.lmpDateIso, b.lmpDateIso),
                obstetricSummary = joinNotes(a.obstetricSummary, b.obstetricSummary),
                obGravida = a.obGravida ?: b.obGravida,
                obNvdCount = a.obNvdCount ?: b.obNvdCount,
                obCsCount = a.obCsCount ?: b.obCsCount,
                obAbortionCount = a.obAbortionCount ?: b.obAbortionCount,
                obLiquorLeak = a.obLiquorLeak ?: b.obLiquorLeak,
                obVaginalBleeding = a.obVaginalBleeding ?: b.obVaginalBleeding,
                obAbdominalPain = a.obAbdominalPain ?: b.obAbdominalPain,
                obFetalMovement = pickNonBlank(a.obFetalMovement, b.obFetalMovement),
                obNotes = joinNotes(a.obNotes, b.obNotes),
                chiefComplaint = joinNotes(a.chiefComplaint, b.chiefComplaint),
                historyNote = joinNotes(a.historyNote, b.historyNote),
                pastMedicalHistory = joinNotes(a.pastMedicalHistory, b.pastMedicalHistory),
                pastSurgicalHistory = joinNotes(a.pastSurgicalHistory, b.pastSurgicalHistory),
                homeMedications = joinNotes(a.homeMedications, b.homeMedications),
                examNote = joinNotes(a.examNote, b.examNote),
                initialPlan = joinNotes(a.initialPlan, b.initialPlan),
                ivAccess = joinNotes(a.ivAccess, b.ivAccess),
                foleyCatheter = joinNotes(a.foleyCatheter, b.foleyCatheter),
                linesDrainsNote = joinNotes(a.linesDrainsNote, b.linesDrainsNote),
                fluidBalanceNotes = joinNotes(a.fluidBalanceNotes, b.fluidBalanceNotes),
                isSurgicalCase = a.isSurgicalCase ?: b.isSurgicalCase,
                procedureName = pickNonBlank(a.procedureName, b.procedureName),
                surgeonName = pickNonBlank(a.surgeonName, b.surgeonName),
                scheduledOrTime = pickNonBlank(a.scheduledOrTime, b.scheduledOrTime),
                anesthesiaType = pickNonBlank(a.anesthesiaType, b.anesthesiaType),
                postOpSummary = joinNotes(a.postOpSummary, b.postOpSummary),
                admittedTime = pickNonBlank(a.admittedTime, b.admittedTime),
                sentToOrTime = pickNonBlank(a.sentToOrTime, b.sentToOrTime),
                returnedFromOrTime = pickNonBlank(a.returnedFromOrTime, b.returnedFromOrTime),
                admissionSheetWritten = a.admissionSheetWritten ?: b.admissionSheetWritten,
                consentSigned = a.consentSigned ?: b.consentSigned,
                initialDrugSheetWritten = a.initialDrugSheetWritten ?: b.initialDrugSheetWritten,
                vitalsChartUpdated = a.vitalsChartUpdated ?: b.vitalsChartUpdated,
                postOpDrugSheetDone = a.postOpDrugSheetDone ?: b.postOpDrugSheetDone,
                dischargeSummaryReady = a.dischargeSummaryReady ?: b.dischargeSummaryReady,
                vitals = combinedVitals.firstOrNull(),
                vitalsList = combinedVitals.drop(1),
                medications = combinedMeds,
                orders = combinedOrders,
                events = combinedEvents,
                tasks = combinedTasks,
                overwriteExistingFields = a.overwriteExistingFields || b.overwriteExistingFields,
                medicationsToStop = (a.medicationsToStop + b.medicationsToStop).distinct(),
                medicationEdits = (a.medicationEdits + b.medicationEdits).distinct(),
                orderUpdates = (a.orderUpdates + b.orderUpdates).distinct(),
                completeTasksMatching = (a.completeTasksMatching + b.completeTasksMatching).distinct(),
                confidence = mergedConfidence,
                warningNote = joinNotes(a.warningNote, b.warningNote)
            )
        }
    }
}

class AiDiagnosticException(
    message: String,
    val technicalReport: String
) : IllegalStateException(message)

