package com.andalushospital.warddoctor.ai

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * User-configurable policy when the active Gemini model hits 429 (Quota Exhausted):
 * - NEXT_ACCOUNT_FIRST: Rotate to the next configured Google account API key on the SAME high-accuracy model (Helium/Hydrogen) before dropping to Flash.
 * - FREE_FLASH_SAME_KEY_FIRST: Immediately shift to high-quota free Flash models (`gemini-2.5-flash` / `gemini-flash-latest` / `gemini-2.5-flash-lite`) on the same key first.
 * - SMART_HYBRID: Rotate to other accounts on the same high-accuracy model first, then seamlessly shift to free Flash models across all keys (never gets stuck!).
 */
enum class GeminiQuotaFallbackPolicy(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val hintAr: String,
    val hintEn: String
) {
    SMART_HYBRID(
        id = "smart_hybrid",
        labelAr = "ذكي تلقائي (الأفضل)",
        labelEn = "Smart Auto (Best)",
        hintAr = "يبدّل لحساب API آخر بنفس الموديل القوي أولاً، ولو كل الحسابات خلصت ينتقل تلقائياً لموديلات Flash المجانية",
        hintEn = "Rotates to backup accounts on the same Pro model first, then shifts to free Flash models automatically"
    ),
    NEXT_ACCOUNT_FIRST(
        id = "next_account_first",
        labelAr = "حساب API آخر أولاً",
        labelEn = "Next API Account First",
        hintAr = "يحافظ على نفس الموديل القوي (Helium/Hydrogen) بالتبديل لحساب Google آخر فور انتهاء الـ Quota",
        hintEn = "Preserves top Pro model (Helium/Hydrogen) by switching to another Google account key immediately"
    ),
    FREE_FLASH_SAME_KEY_FIRST(
        id = "free_flash_first",
        labelAr = "موديلات Flash المجانية أولاً",
        labelEn = "Free Flash Models First",
        hintAr = "ينتقل فوراً لموديلات Flash المجانية (حصة يومية ضخمة) على نفس مفتاح الـ API قبل استخدام حساب آخر",
        hintEn = "Immediately shifts to high-quota free Flash models on the same API key before using another account"
    );

    companion object {
        fun fromId(raw: String?): GeminiQuotaFallbackPolicy =
            entries.firstOrNull {
                it.id.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: SMART_HYBRID
    }
}

/**
 * Labeled Gemini API Key entry allowing doctors to pool free quotas across multiple Google accounts.
 * NEVER logged or exported in diagnostics!
 */
@Serializable
data class GeminiKeyProfile(
    val id: String,
    val label: String,
    val apiKey: String
) {
    val cleanKey: String
        get() = apiKey.trim().trim('"', '\'').replace("\n", "").replace("\r", "")

    val isValid: Boolean
        get() = cleanKey.length >= 8

    val maskedPreview: String
        get() = if (cleanKey.length <= 10) "••••" else "${cleanKey.take(6)}••••${cleanKey.takeLast(4)}"

    val fingerprint: String
        get() = AiModelHealthTracker.keyFingerprint(cleanKey)
}

object GeminiKeyProfileCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun decode(rawJson: String): List<GeminiKeyProfile> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(GeminiKeyProfile.serializer()), rawJson)
                .filter { it.isValid }
                .distinctBy { it.cleanKey }
        }.getOrDefault(emptyList())
    }

    fun encode(profiles: List<GeminiKeyProfile>): String {
        val cleaned = profiles
            .map { it.copy(label = it.label.trim().ifBlank { "Account" }, apiKey = it.cleanKey) }
            .filter { it.isValid }
            .distinctBy { it.cleanKey }
        return runCatching {
            json.encodeToString(ListSerializer(GeminiKeyProfile.serializer()), cleaned)
        }.getOrDefault("[]")
    }
}

@Serializable
data class QuotaSlotRecord(
    val dateIso: String,
    val usedCount: Int = 0,
    val exhaustedUntilMs: Long = 0L,
    val isDailyExhausted: Boolean = false,
    val lastSuccessAtMs: Long = 0L
)

data class AccountQuotaSnapshot(
    val label: String,
    val fingerprint: String,
    val maskedKey: String,
    val proUsedToday: Int,
    val proEstimatedLimit: Int,
    val proExhaustedRemainingSec: Int,
    val flashUsedToday: Int,
    val flashEstimatedLimit: Int,
    val flashExhaustedRemainingSec: Int
) {
    val proRemainingEstimate: Int get() = if (proExhaustedRemainingSec > 0) 0 else (proEstimatedLimit - proUsedToday).coerceAtLeast(0)
    val flashRemainingEstimate: Int get() = if (flashExhaustedRemainingSec > 0) 0 else (flashEstimatedLimit - flashUsedToday).coerceAtLeast(0)
}

data class FallbackModelStatus(
    val accountLabel: String,
    val model: String,
    val tierLabelAr: String,
    val tierLabelEn: String,
    val isReadyNow: Boolean,
    val cooldownRemainingSec: Int
)

/**
 * Local Daily Quota & Live 429 Status Tracker for Gemini Multi-Account Pools.
 *
 * Note: Google AI Studio REST API does not expose a "remaining quota" query endpoint.
 * This tracker combines:
 * 1) Exact local daily call counters per (Account Key, Model Tier) persisted across app restarts & reset daily
 * 2) Real-time server HTTP 429 / Retry-After exhaustion tracking (so exhausted slots are skipped in 0ms!)
 * 3) Live list of ready-to-use fallback accounts & free Flash models available right now.
 */
object AiQuotaTracker {
    private const val STORE_FILE = "andalus_ai_quota_v1.json"
    private const val ESTIMATED_FREE_PRO_RPD = 25
    private const val ESTIMATED_FREE_FLASH_RPD = 250

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Serializable
    private data class PersistedStore(
        val dateIso: String = "",
        val slots: Map<String, QuotaSlotRecord> = emptyMap()
    )

    private val records = ConcurrentHashMap<String, QuotaSlotRecord>()
    @Volatile
    private var appFilesDir: File? = null
    @Volatile
    private var loaded = false

    fun init(context: Context) {
        appFilesDir = context.filesDir
        if (!loaded) {
            loadFromDisk()
            loaded = true
        }
    }

    private fun todayIso(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    private fun tierOf(model: String): String =
        if (GeminiClinicalService.isHeavyReasoningModel(model)) "PRO" else "FLASH"

    private fun recordKey(keyFingerprint: String, model: String): String =
        "${keyFingerprint}|${model.trim().removePrefix("models/").lowercase()}"

    private fun tierKey(keyFingerprint: String, tier: String): String =
        "${keyFingerprint}|TIER_${tier.uppercase()}"

    private fun ensureFreshDay(nowMs: Long) {
        val today = todayIso(nowMs)
        val stale = records.values.any { it.dateIso.isNotBlank() && it.dateIso != today }
        if (stale) {
            records.entries.removeIf { it.value.dateIso != today }
            persistToDisk(today)
        }
    }

    fun recordSuccess(rawKey: String, model: String, nowMs: Long = System.currentTimeMillis()) {
        ensureFreshDay(nowMs)
        val today = todayIso(nowMs)
        val fp = AiModelHealthTracker.keyFingerprint(rawKey)
        val mk = recordKey(fp, model)
        val tk = tierKey(fp, tierOf(model))

        val curM = records[mk] ?: QuotaSlotRecord(dateIso = today)
        records[mk] = curM.copy(
            dateIso = today,
            usedCount = curM.usedCount + 1,
            exhaustedUntilMs = 0L,
            isDailyExhausted = false,
            lastSuccessAtMs = nowMs
        )
        val curT = records[tk] ?: QuotaSlotRecord(dateIso = today)
        records[tk] = curT.copy(
            dateIso = today,
            usedCount = curT.usedCount + 1,
            exhaustedUntilMs = 0L,
            isDailyExhausted = false,
            lastSuccessAtMs = nowMs
        )
        persistToDisk(today)
    }

    enum class Quota429Kind { LIMIT_ZERO, PER_MINUTE, PER_DAY, UNKNOWN }

    data class Quota429Diagnosis(
        val kind: Quota429Kind,
        val retryAfterSec: Int?,
        val limitValue: Int?,
        val arabicSummary: String
    )

    fun diagnoseQuota429(errorBody: String, retryAfterHeaderSec: Int? = null): Quota429Diagnosis {
        val retrySec = retryAfterHeaderSec
            ?: Regex("""retry\s+(?:in|after)\s+(\d+(?:\.\d+)?)s""", RegexOption.IGNORE_CASE)
                .find(errorBody)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toInt()
        val limitVal = Regex("""limit\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(errorBody)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val hasLimitZero = limitVal == 0 ||
            errorBody.contains("limit: 0", ignoreCase = true)
        val hasPerMinute = errorBody.contains("PerMinute", ignoreCase = true) ||
            errorBody.contains("per minute", ignoreCase = true) ||
            errorBody.contains("RPM", ignoreCase = false) ||
            errorBody.contains("TPM", ignoreCase = false)
        val hasPerDay = errorBody.contains("PerDay", ignoreCase = true) ||
            errorBody.contains("per day", ignoreCase = true) ||
            errorBody.contains("RPD", ignoreCase = false) ||
            errorBody.contains("daily", ignoreCase = true)

        return when {
            hasLimitZero -> Quota429Diagnosis(
                kind = Quota429Kind.LIMIT_ZERO,
                retryAfterSec = null,
                limitValue = 0,
                arabicSummary = "الموديل غير متاح على الباقة المجانية لهذا المفتاح (limit=0) — سيتم تخطيه تلقائياً"
            )
            hasPerMinute || (retrySec != null && retrySec in 1..120 && !hasPerDay) -> {
                val wait = (retrySec ?: 45).coerceIn(10, 120)
                val limTxt = limitVal?.let { " (حد $it/دقيقة)" }.orEmpty()
                Quota429Diagnosis(
                    kind = Quota429Kind.PER_MINUTE,
                    retryAfterSec = wait,
                    limitValue = limitVal,
                    arabicSummary = "حد الدقيقة مؤقت$limTxt — يتجدد خلال ${wait} ث"
                )
            }
            hasPerDay -> {
                val limTxt = limitVal?.let { " ($it/يوم)" }.orEmpty()
                Quota429Diagnosis(
                    kind = Quota429Kind.PER_DAY,
                    retryAfterSec = null,
                    limitValue = limitVal,
                    arabicSummary = "انتهت الحصة اليومية$limTxt لهذا الموديل على هذا الحساب"
                )
            }
            else -> Quota429Diagnosis(
                kind = Quota429Kind.UNKNOWN,
                retryAfterSec = retrySec ?: 65,
                limitValue = limitVal,
                arabicSummary = "ضغط/حد استخدام مؤقت (429) — يتجدد خلال ${retrySec ?: 65} ث"
            )
        }
    }

    fun recordQuota429(
        rawKey: String,
        model: String,
        errorBody: String = "",
        retryAfterSec: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Quota429Diagnosis {
        ensureFreshDay(nowMs)
        val today = todayIso(nowMs)
        val fp = AiModelHealthTracker.keyFingerprint(rawKey)
        val diag = diagnoseQuota429(errorBody, retryAfterSec)
        val cooldownMs = when (diag.kind) {
            Quota429Kind.LIMIT_ZERO -> 12L * 60L * 60L * 1000L // Skip unavailable free-tier model for 12h
            Quota429Kind.PER_DAY -> 4L * 60L * 60L * 1000L // Skip daily-exhausted model on this account for 4h
            Quota429Kind.PER_MINUTE -> ((diag.retryAfterSec ?: 50).coerceIn(15, 120) * 1000L)
            Quota429Kind.UNKNOWN -> ((diag.retryAfterSec ?: 65).coerceIn(25, 180) * 1000L)
        }
        val until = nowMs + cooldownMs
        val mk = recordKey(fp, model)
        val curM = records[mk] ?: QuotaSlotRecord(dateIso = today)
        records[mk] = curM.copy(
            dateIso = today,
            exhaustedUntilMs = maxOf(curM.exhaustedUntilMs, until),
            isDailyExhausted = curM.isDailyExhausted || diag.kind == Quota429Kind.PER_DAY || diag.kind == Quota429Kind.LIMIT_ZERO
        )
        persistToDisk(today)
        return diag
    }

    fun remainingQuotaCooldownSec(rawKey: String, model: String, nowMs: Long = System.currentTimeMillis()): Int {
        ensureFreshDay(nowMs)
        val fp = AiModelHealthTracker.keyFingerprint(rawKey)
        val rec = records[recordKey(fp, model)] ?: return 0
        val rem = ((rec.exhaustedUntilMs - nowMs) / 1000L).toInt()
        return rem.coerceAtLeast(0)
    }

    fun isModelQuotaExhausted(rawKey: String, model: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        remainingQuotaCooldownSec(rawKey, model, nowMs) > 0

    fun snapshotForAccounts(
        profiles: List<GeminiKeyProfile>,
        nowMs: Long = System.currentTimeMillis()
    ): List<AccountQuotaSnapshot> {
        ensureFreshDay(nowMs)
        val today = todayIso(nowMs)
        return profiles.filter { it.isValid }.map { prof ->
            val fp = prof.fingerprint
            val proTier = records[tierKey(fp, "PRO")]?.takeIf { it.dateIso == today }
            val flashTier = records[tierKey(fp, "FLASH")]?.takeIf { it.dateIso == today }

            val proExhaustedRem = records.entries
                .filter { (k, v) ->
                    k.startsWith("$fp|") && !k.contains("|TIER_") &&
                        GeminiClinicalService.isHeavyReasoningModel(k.substringAfter('|')) &&
                        v.exhaustedUntilMs > nowMs
                }
                .maxOfOrNull { ((it.value.exhaustedUntilMs - nowMs) / 1000L).toInt() }
                ?: 0

            val flashExhaustedRem = records.entries
                .filter { (k, v) ->
                    k.startsWith("$fp|") && !k.contains("|TIER_") &&
                        !GeminiClinicalService.isHeavyReasoningModel(k.substringAfter('|')) &&
                        v.exhaustedUntilMs > nowMs
                }
                .maxOfOrNull { ((it.value.exhaustedUntilMs - nowMs) / 1000L).toInt() }
                ?: 0

            AccountQuotaSnapshot(
                label = prof.label,
                fingerprint = fp,
                maskedKey = prof.maskedPreview,
                proUsedToday = proTier?.usedCount ?: 0,
                proEstimatedLimit = ESTIMATED_FREE_PRO_RPD,
                proExhaustedRemainingSec = proExhaustedRem,
                flashUsedToday = flashTier?.usedCount ?: 0,
                flashEstimatedLimit = ESTIMATED_FREE_FLASH_RPD,
                flashExhaustedRemainingSec = flashExhaustedRem
            )
        }
    }

    /**
     * Lists exact available fallback (Account, Model) targets ready right now, ordered by the user's policy.
     */
    fun buildAvailableFallbackPreview(
        profiles: List<GeminiKeyProfile>,
        primaryModel: String,
        policy: GeminiQuotaFallbackPolicy,
        discoveredModels: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): List<FallbackModelStatus> {
        ensureFreshDay(nowMs)
        val validProfiles = profiles.filter { it.isValid }
        if (validProfiles.isEmpty()) return emptyList()

        val proModels = listOf(primaryModel.ifBlank { "gemini-4-helium" }, "gemini-4-helium", "gemini-4-hydrogen")
            .distinct()
            .filter { GeminiClinicalService.isHeavyReasoningModel(it) }
            .ifEmpty { listOf("gemini-4-helium") }
        val flashModels = (listOf("gemini-2.5-flash", "gemini-flash-latest", "gemini-2.5-flash-lite") +
            discoveredModels.filter { "flash" in it.lowercase() })
            .distinct()
            .take(3)

        val rawList = mutableListOf<FallbackModelStatus>()
        fun addSlot(prof: GeminiKeyProfile, model: String) {
            val isPro = GeminiClinicalService.isHeavyReasoningModel(model)
            val qRem = remainingQuotaCooldownSec(prof.cleanKey, model, nowMs)
            val hRem = AiModelHealthTracker.remainingCooldownSec(
                AiModelHealthTracker.slotKey("gemini", prof.fingerprint, model), nowMs
            )
            val maxRem = maxOf(qRem, hRem)
            rawList.add(
                FallbackModelStatus(
                    accountLabel = prof.label,
                    model = model,
                    tierLabelAr = if (isPro) "دقة فائقة (Pro)" else "مجاني سريع (Flash)",
                    tierLabelEn = if (isPro) "High-IQ (Pro)" else "Free High-Quota (Flash)",
                    isReadyNow = maxRem <= 0,
                    cooldownRemainingSec = maxRem
                )
            )
        }

        when (policy) {
            GeminiQuotaFallbackPolicy.FREE_FLASH_SAME_KEY_FIRST -> {
                val first = validProfiles.first()
                flashModels.forEach { addSlot(first, it) }
                validProfiles.drop(1).forEach { p ->
                    addSlot(p, proModels.first())
                    addSlot(p, flashModels.first())
                }
            }
            GeminiQuotaFallbackPolicy.NEXT_ACCOUNT_FIRST -> {
                validProfiles.forEach { p -> addSlot(p, proModels.first()) }
                validProfiles.firstOrNull()?.let { p ->
                    flashModels.take(2).forEach { addSlot(p, it) }
                }
            }
            GeminiQuotaFallbackPolicy.SMART_HYBRID -> {
                validProfiles.forEach { p -> addSlot(p, proModels.first()) }
                validProfiles.forEach { p ->
                    flashModels.take(2).forEach { addSlot(p, it) }
                }
            }
        }
        return rawList.distinctBy { "${it.accountLabel}|${it.model}" }.take(8)
    }

    fun clearAll() {
        records.clear()
        runCatching { appFilesDir?.let { File(it, STORE_FILE).delete() } }
    }

    private fun loadFromDisk() {
        val dir = appFilesDir ?: return
        val file = File(dir, STORE_FILE)
        if (!file.exists()) return
        runCatching {
            val parsed = json.decodeFromString(PersistedStore.serializer(), file.readText())
            val today = todayIso()
            if (parsed.dateIso == today) {
                records.clear()
                records.putAll(parsed.slots)
            }
        }
    }

    private fun persistToDisk(today: String) {
        val dir = appFilesDir ?: return
        runCatching {
            val file = File(dir, STORE_FILE)
            file.writeText(json.encodeToString(PersistedStore.serializer(), PersistedStore(today, records.toMap())))
        }
    }
}
