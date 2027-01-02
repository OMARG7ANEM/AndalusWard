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
                id = "gemini-4-helium",
                labelAr = "Gemini 4 Helium (الأكثر استقراراً وسرعة ✨)",
                labelEn = "Gemini 4 Helium (Most Stable & Fast ✨)",
                supportsVision = true
            ),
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
                id = "gemini-2.5-flash",
                labelAr = "Gemini 2.5 Flash (حصة مجانية ضخمة + سريع)",
                labelEn = "Gemini 2.5 Flash (Huge Free Quota + Fast)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "gemini-flash-latest",
                labelAr = "Gemini Flash Latest (مجاني متوازن)",
                labelEn = "Gemini Flash Latest (Balanced Free)",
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
        benefitAr = "مفتاح مجاني واحد (بدون بطاقة بنكية) يفتح أقوى موديلات الرؤية والـ OCR المجانية 2027 (Nemotron 3.5 Super VL 120B و Gemma 4 31B و Auto Free).",
        benefitEn = "One free key (no card) unlocks 2027's top free frontier vision/OCR models (Nemotron 3.5 Super VL 120B, Gemma 4 31B & Auto Free).",
        presetModels = listOf(
            AiModelPreset(
                id = "nvidia/nemotron-3.5-super-vl:free",
                labelAr = "Nemotron 3.5 Super VL 120B (أقوى OCR مجاني ★)",
                labelEn = "Nemotron 3.5 Super VL 120B (Top Free OCR ★)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "openrouter/free",
                labelAr = "Auto Free (يختار أسرع موديل متاح تلقائياً)",
                labelEn = "Auto Free (Auto-Picks Best Available Free)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "google/gemma-4-31b-it:free",
                labelAr = "Gemma 4 31B (صور وعربي مجاني)",
                labelEn = "Gemma 4 31B (Free Vision & Arabic)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "qwen/qwen2.5-vl-72b-instruct:free",
                labelAr = "Qwen 2.5 VL 72B (دقة عالية للورق)",
                labelEn = "Qwen 2.5 VL 72B (High-Accuracy OCR)",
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
        defaultVisionModel = "pixtral-large-latest",
        defaultTextModel = "mistral-small-latest",
        keySignupUrl = "https://console.mistral.ai/api-keys",
        keyPlaceholder = "...",
        supportsVision = true,
        supportsAudio = false,
        benefitAr = "خطة مجانية (Experiment — طلب/ثانية و500 ألف توكن/دقيقة) مع موديل Pixtral Large و Mistral Small لقراءة الورق الطبي والجداول بدقة عالية.",
        benefitEn = "Free Experiment tier (1 req/sec, 500K TPM) with Pixtral Large & Mistral Small built for accurate medical sheet OCR.",
        presetModels = listOf(
            AiModelPreset(
                id = "pixtral-large-latest",
                labelAr = "Pixtral Large (أدق OCR للورق العربي ★)",
                labelEn = "Pixtral Large (Top Arabic OCR ★)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "pixtral-12b-2409",
                labelAr = "Pixtral 12B (سريع لقراءة الورق)",
                labelEn = "Pixtral 12B (Fast Paper OCR)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "mistral-small-latest",
                labelAr = "Mistral Small (سريع ومتوازن)",
                labelEn = "Mistral Small (Fast & Balanced)",
                supportsVision = true
            )
        )
    ),
    CUSTOM(
        id = "custom",
        shortName = "NVIDIA / Custom",
        labelAr = "NVIDIA NIM / مخصص",
        labelEn = "NVIDIA NIM / Custom",
        defaultBaseUrl = "https://integrate.api.nvidia.com/v1",
        defaultVisionModel = "qwen/qwen4-35b-a3b",
        defaultTextModel = "qwen/qwen4-35b-a3b",
        keySignupUrl = "https://build.nvidia.com",
        keyPlaceholder = "nvapi-... or sk-...",
        supportsVision = true,
        supportsAudio = false,
        benefitAr = "NVIDIA NIM مجاني تماماً بدون بطاقة (~40 طلب/دقيقة على 120+ موديل مثل Qwen 4 و Gemma 4 و Nemotron VL) أو GitHub Models أو سيرفر Ollama محلي بلا حدود!",
        benefitEn = "NVIDIA NIM 100% free (~40 RPM across 120+ open-weight VLMs like Qwen 4, Gemma 4 & Nemotron VL), GitHub Models, or unlimited local Ollama!",
        presetModels = listOf(
            AiModelPreset(
                id = "qwen/qwen4-35b-a3b",
                labelAr = "NVIDIA NIM • Qwen 4 35B VL (عربي ممتاز ★)",
                labelEn = "NVIDIA NIM • Qwen 4 35B VL (Top Arabic ★)",
                supportsVision = true
            ),
            AiModelPreset(
                id = "google/gemma-4-31b-it",
                labelAr = "NVIDIA NIM • Gemma 4 31B VL",
                labelEn = "NVIDIA NIM • Gemma 4 31B VL",
                supportsVision = true
            ),
            AiModelPreset(
                id = "nvidia/nemotron-3.5-super-vl",
                labelAr = "NVIDIA NIM • Nemotron 3.5 Super VL",
                labelEn = "NVIDIA NIM • Nemotron 3.5 Super VL",
                supportsVision = true
            )
        )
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
