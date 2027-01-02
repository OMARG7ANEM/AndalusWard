package com.andalushospital.warddoctor.ai

/**
 * Supported Clinical AI Providers — prioritizing fast, reliable FREE tiers alongside Google Gemini
 * so ward doctors never get stuck on a single provider's 503 overload or slow thinking timeout.
 */
enum class AiProvider(
    val id: String,
    val shortName: String,
    val labelAr: String,
    val labelEn: String,
    val defaultBaseUrl: String,
    val defaultVisionModel: String,
    val defaultTextModel: String,
    val keySignupUrl: String,
    val keyPlaceholder: String,
    val supportsVision: Boolean,
    val supportsAudio: Boolean,
    val benefitAr: String,
    val benefitEn: String,
    val presetModels: List<AiModelPreset>
) {
    GROQ(
        id = "groq",
        shortName = "Groq",
        labelAr = "Groq ⚡ الأسرع مجاناً",
        labelEn = "Groq ⚡ Fastest Free",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultVisionModel = "meta-llama/llama-4-scout-17b-16e-instruct",
        defaultTextModel = "llama-3.3-70b-versatile",
        keySignupUrl = "https://console.groq.com/keys",
        keyPlaceholder = "gsk_...",
        supportsVision = true,
        supportsAudio = true, // Free Whisper Large v3 Turbo + Llama 4 Vision!
        benefitAr = "أسرع ذكاء اصطناعي مجاني (1–2 ثانية بدون بطء!) — يقرأ الورق الطبي بـ Llama 4 Vision ويحوّل صوتك المصري بـ Whisper Turbo مجاناً.",
        benefitEn = "Ultra-fast free AI (1–2s!) — reads handwritten sheets via Llama 4 Vision & transcribes Egyptian Arabic voice via Whisper Turbo.",
        presetModels = listOf(
            AiModelPreset(
                id = "meta-llama/llama-4-scout-17b-16e-instruct",
                labelAr = "Llama 4 Scout (صور + نص • 1 ثانية)",
                labelEn = "Llama 4 Scout (Vision + Text • 1s)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "meta-llama/llama-4-maverick-17b-128e-instruct",
                labelAr = "Llama 4 Maverick (أعلى دقة للورق)",
                labelEn = "Llama 4 Maverick (Highest OCR Accuracy)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "qwen/qwen3-32b",
                labelAr = "Qwen3 32B (تفكير ظاهر • نص)",
                labelEn = "Qwen3 32B (Visible Thinking • Text)",
                supportsVision = false
            ),
            AiModelPreset(
                id = "llama-3.3-70b-versatile",
                labelAr = "Llama 3.3 70B (نص وصوت دقيق)",
                labelEn = "Llama 3.3 70B (Text & Voice)",
                supportsVision = false
            )
        )
    ),
    GEMINI(
        id = "gemini",
        shortName = "Gemini",
        labelAr = "Gemini مجاني",
        labelEn = "Gemini Free",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultVisionModel = "gemini-flash-latest",
        defaultTextModel = "gemini-flash-latest",
        keySignupUrl = "https://aistudio.google.com/apikey",
        keyPlaceholder = "AIzaSy... or AQ....",
        supportsVision = true,
        supportsAudio = true,
        benefitAr = "مجاني أو Pro من Google AI Studio — يدعم Gemini Helium GA و Hydrogen بتحكم ذكي في عمق التفكير (thinkingLevel) مع إعادة محاولة تلقائية عند ضغط 503.",
        benefitEn = "Free or Pro via Google AI Studio — native Gemini Helium GA & Hydrogen with thinkingLevel control, 95% skill caching & automatic 503 retry.",
        presetModels = listOf(
            AiModelPreset(
                id = "gemini-helium",
                labelAr = "Gemini Helium GA (أسرع + ذكاء Hydrogen)",
                labelEn = "Gemini Helium GA (Fast + Hydrogen IQ)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "gemini-4-hydrogen",
                labelAr = "Gemini 4 Hydrogen (أقوى موديل للورق)",
                labelEn = "Gemini 4 Hydrogen (Top Reasoning & OCR)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "gemini-4-helium",
                labelAr = "Gemini 4 Helium (معاينة عالية الدقة)",
                labelEn = "Gemini 4 Helium (High-Accuracy Preview)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "gemini-flash-latest",
                labelAr = "Gemini Flash Latest (سريع ومتوازن)",
                labelEn = "Gemini Flash Latest (Fast & Balanced)",
                supportsVision = true
            )
        )
    ),
    OPENROUTER(
        id = "openrouter",
        shortName = "OpenRouter",
        labelAr = "OpenRouter مجاني",
        labelEn = "OpenRouter Free",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultVisionModel = "openrouter/free",
        defaultTextModel = "openrouter/free",
        keySignupUrl = "https://openrouter.ai/keys",
        keyPlaceholder = "sk-or-v1-...",
        supportsVision = true,
        supportsAudio = false,
        benefitAr = "مفتاح مجاني واحد يفتح عشرات الموديلات المجانية (Qwen VL، Gemma 3، Nemotron) — بديل احتياطي قوي جداً.",
        benefitEn = "One free key unlocks dozens of free vision & reasoning models (Qwen VL, Gemma 3, Nemotron) — great backup.",
        presetModels = listOf(
            AiModelPreset(
                id = "openrouter/free",
                labelAr = "Auto Free (يختار أسرع موديل مجاني)",
                labelEn = "Auto Free (Picks Best Available Free)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "nvidia/nemotron-nano-12b-v2-vl:free",
                labelAr = "Nemotron 12B VL (صور + تفكير مجاني)",
                labelEn = "Nemotron 12B VL (Free Vision + Thinking)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "qwen/qwen2.5-vl-72b-instruct:free",
                labelAr = "Qwen 2.5 VL 72B (دقة عالية للورق)",
                labelEn = "Qwen 2.5 VL 72B (High-Accuracy OCR)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "google/gemma-3-27b-it:free",
                labelAr = "Gemma 3 27B (صور ونص مجاني)",
                labelEn = "Gemma 3 27B (Free Vision & Text)",
                supportsVision = true
            )
        )
    ),
    MISTRAL(
        id = "mistral",
        shortName = "Mistral",
        labelAr = "Mistral (OCR مجاني)",
        labelEn = "Mistral (Free OCR)",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultVisionModel = "pixtral-12b-2409",
        defaultTextModel = "mistral-small-latest",
        keySignupUrl = "https://console.mistral.ai/api-keys",
        keyPlaceholder = "...",
        supportsVision = true,
        supportsAudio = false,
        benefitAr = "خطة مجانية (Experiment) مع موديل Pixtral المتخصص في قراءة الورق الطبي والجداول بدقة عالية.",
        benefitEn = "Free Experiment tier featuring Pixtral vision models built for accurate handwritten & printed medical sheet OCR.",
        presetModels = listOf(
            AiModelPreset(
                id = "pixtral-12b-2409",
                labelAr = "Pixtral 12B (سريع لقراءة الورق)",
                labelEn = "Pixtral 12B (Fast Paper OCR)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "pixtral-large-latest",
                labelAr = "Pixtral Large (أدق OCR للورق)",
                labelEn = "Pixtral Large (Highest OCR Accuracy)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "mistral-small-latest",
                labelAr = "Mistral Small (سريع للنص)",
                labelEn = "Mistral Small (Fast Text)",
                supportsVision = false
            )
        )
    ),
    CUSTOM(
        id = "custom",
        shortName = "Custom",
        labelAr = "مخصص OpenAI",
        labelEn = "Custom OpenAI",
        defaultBaseUrl = "https://api.cerebras.ai/v1",
        defaultVisionModel = "llama-3.3-70b",
        defaultTextModel = "llama-3.3-70b",
        keySignupUrl = "",
        keyPlaceholder = "sk-...",
        supportsVision = true,
        supportsAudio = false,
        benefitAr = "أي مزوّد متوافق مع OpenAI API (مثل Cerebras أو SambaNova أو DeepSeek أو Together أو Ollama محلي).",
        benefitEn = "Any OpenAI-compatible API endpoint (Cerebras, SambaNova, DeepSeek, Together, or local Ollama).",
        presetModels = emptyList()
    );

    companion object {
        val FAST_FAILOVER_ORDER: List<AiProvider> = listOf(GROQ, GEMINI, OPENROUTER, MISTRAL, CUSTOM)

        fun fromId(raw: String?): AiProvider =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: GEMINI
    }
}

data class AiModelPreset(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val supportsVision: Boolean = true
)

data class ProviderSlotConfig(
    val provider: AiProvider,
    val apiKey: String,
    val model: String,
    val baseUrl: String = provider.defaultBaseUrl
) {
    val cleanKey: String
        get() = apiKey.trim().trim('"', '\'').replace("\n", "").replace("\r", "")

    val cleanBaseUrl: String
        get() = baseUrl.trim().ifBlank { provider.defaultBaseUrl }.trimEnd('/')

    val effectiveModel: String
        get() = model.trim().removePrefix("models/").ifBlank { provider.defaultVisionModel }

    val isConfigured: Boolean
        get() = cleanKey.length >= 8 && (provider != AiProvider.CUSTOM || cleanBaseUrl.startsWith("http"))

    fun modelForVision(): String {
        val m = effectiveModel
        if (provider == AiProvider.GROQ) {
            val isVisionCapable = m.contains("llama-4", ignoreCase = true) ||
                m.contains("vision", ignoreCase = true) ||
                m.contains("vl", ignoreCase = true)
            if (!isVisionCapable) return provider.defaultVisionModel
        }
        if (provider == AiProvider.MISTRAL) {
            val isVisionCapable = m.contains("pixtral", ignoreCase = true) ||
                m.contains("mistral-small-3.1", ignoreCase = true) ||
                m.contains("vision", ignoreCase = true)
            if (!isVisionCapable) return provider.defaultVisionModel
        }
        return m
    }
}

data class AiStreamProgress(
    val provider: AiProvider,
    val model: String,
    val statusLabel: String,
    val thinkingDelta: String? = null,
    val outputChars: Int = 0,
    val stepLogEntry: String? = null
)

data class AiRoutedOutcome<T>(
    val data: T,
    val usedProvider: AiProvider,
    val usedModel: String,
    val durationSec: Double,
    val thinkingSummary: String
)
