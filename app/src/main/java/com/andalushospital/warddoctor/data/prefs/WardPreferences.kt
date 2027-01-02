package com.andalushospital.warddoctor.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.andalushospital.warddoctor.ai.AiProvider
import com.andalushospital.warddoctor.ai.AiThinkingDepth
import com.andalushospital.warddoctor.ai.ProviderSlotConfig
import com.andalushospital.warddoctor.data.model.ColorPalettePref
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.ThemeModePref
import com.andalushospital.warddoctor.domain.VitalAlertThresholds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.wardDataStore: DataStore<Preferences> by preferencesDataStore(name = "andalus_ward_prefs")

data class WardSessionPrefs(
    val hospitalName: String = HospitalTopology.DEFAULT_HOSPITAL_NAME,
    val activeFloorNumber: Int = 5,
    val shiftType: ShiftType = ShiftType.DAY_12H,
    val customShiftLabel: String = "",
    val shiftDateLabel: String = todayDateLabel(),
    val doctorName: String = "Dr. Ward Doctor",
    val themeMode: ThemeModePref = ThemeModePref.SYSTEM,
    val appLanguage: String = "ar",
    val colorPalette: ColorPalettePref = ColorPalettePref.DYNAMIC,
    val activeAiProvider: AiProvider = AiProvider.GROQ,
    val autoFailoverEnabled: Boolean = true,
    val aiThinkingDepth: AiThinkingDepth = AiThinkingDepth.MEDIUM,
    val geminiQuotaFallbackPolicy: com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy =
        com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy.SMART_HYBRID,
    val geminiApiKey: String = "",
    val geminiBackupApiKeys: String = "",
    val geminiKeyProfiles: List<com.andalushospital.warddoctor.ai.GeminiKeyProfile> = emptyList(),
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val groqApiKey: String = "",
    val groqModel: String = AiProvider.GROQ.defaultVisionModel,
    val openRouterApiKey: String = "",
    val openRouterModel: String = AiProvider.OPENROUTER.defaultVisionModel,
    val mistralApiKey: String = "",
    val mistralModel: String = AiProvider.MISTRAL.defaultVisionModel,
    val customAiBaseUrl: String = AiProvider.CUSTOM.defaultBaseUrl,
    val customAiApiKey: String = "",
    val customAiModel: String = AiProvider.CUSTOM.defaultVisionModel,
    val hasSeededDemo: Boolean = false,
    val shiftConfirmedOnce: Boolean = false,
    val vitalThresholds: VitalAlertThresholds = VitalAlertThresholds(),
    val vitalsIntervalHours: Int = 4,
    val notifications: com.andalushospital.warddoctor.notifications.WardNotificationPrefs =
        com.andalushospital.warddoctor.notifications.WardNotificationPrefs()
) {
    val activeShiftDisplayLabel: String
        get() = customShiftLabel.ifBlank { shiftType.label }

    /**
     * Unified ordered list of ALL configured Gemini accounts (labeled multi-account profiles + legacy primary/backup keys),
     * deduplicated by exact key so zero keys from earlier versions are ever lost!
     */
    fun allGeminiKeyProfiles(): List<com.andalushospital.warddoctor.ai.GeminiKeyProfile> {
        val result = mutableListOf<com.andalushospital.warddoctor.ai.GeminiKeyProfile>()
        val seen = HashSet<String>()

        fun append(id: String, label: String, rawKey: String) {
            val clean = rawKey.trim().trim('"', '\'').replace("\n", "").replace("\r", "")
            if (clean.length >= 8 && seen.add(clean)) {
                result.add(com.andalushospital.warddoctor.ai.GeminiKeyProfile(id = id, label = label, apiKey = clean))
            }
        }

        // Primary key first (matched to its labeled profile if present)
        val primaryClean = geminiApiKey.trim().trim('"', '\'')
        val primaryProfile = geminiKeyProfiles.firstOrNull { it.cleanKey == primaryClean }
        if (primaryClean.length >= 8) {
            append(
                id = primaryProfile?.id ?: "primary",
                label = primaryProfile?.label ?: "الحساب الأساسي (Account #1)",
                rawKey = primaryClean
            )
        }
        // All remaining labeled multi-account profiles
        geminiKeyProfiles.forEachIndexed { idx, prof ->
            append(prof.id, prof.label.ifBlank { "حساب #${idx + 2}" }, prof.cleanKey)
        }
        // Legacy multiline backup keys
        geminiBackupApiKeys
            .split('\n', ',', ';', ' ')
            .map { it.trim().trim('"', '\'') }
            .filter { it.length >= 8 }
            .forEachIndexed { idx, key ->
                append("backup_${idx + 1}", "حساب احتياطي #${result.size + 1}", key)
            }
        return result
    }

    /** Parses backup Gemini API keys (all configured accounts AFTER the primary key) for automatic 429/503 rotation. */
    fun backupGeminiApiKeysList(): List<String> = allGeminiKeyProfiles()
        .drop(1)
        .map { it.cleanKey }
        .take(8)

    fun allGeminiApiKeys(): List<String> = allGeminiKeyProfiles().map { it.cleanKey }

    fun slotFor(provider: AiProvider): ProviderSlotConfig = when (provider) {
        AiProvider.GROQ -> ProviderSlotConfig(AiProvider.GROQ, groqApiKey, groqModel)
        AiProvider.GEMINI -> ProviderSlotConfig(
            AiProvider.GEMINI,
            allGeminiApiKeys().firstOrNull().orEmpty(),
            geminiModel
        )
        AiProvider.OPENROUTER -> ProviderSlotConfig(AiProvider.OPENROUTER, openRouterApiKey, openRouterModel)
        AiProvider.MISTRAL -> ProviderSlotConfig(AiProvider.MISTRAL, mistralApiKey, mistralModel)
        AiProvider.CUSTOM -> ProviderSlotConfig(AiProvider.CUSTOM, customAiApiKey, customAiModel, customAiBaseUrl)
    }

    val effectiveActiveProvider: AiProvider
        get() {
            if (slotFor(activeAiProvider).isConfigured) return activeAiProvider
            return AiProvider.FAST_FAILOVER_ORDER.firstOrNull { slotFor(it).isConfigured } ?: activeAiProvider
        }

    val activeSlot: ProviderSlotConfig
        get() = slotFor(effectiveActiveProvider)

    fun configuredProviderSlots(): List<ProviderSlotConfig> {
        val primary = slotFor(effectiveActiveProvider)
        val others = AiProvider.FAST_FAILOVER_ORDER
            .filter { it != effectiveActiveProvider }
            .map { slotFor(it) }
            .filter { it.isConfigured }
        return buildList {
            if (primary.isConfigured) add(primary)
            addAll(others)
        }
    }

    val configuredProvidersCount: Int
        get() = configuredProviderSlots().size

    val hasAiConfigured: Boolean
        get() = configuredProviderSlots().isNotEmpty()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-flash-latest"
        const val HELIUM_GEMINI_MODEL = "gemini-4-helium"
        const val PRO_GEMINI_MODEL = "gemini-pro-latest"
        const val LITE_GEMINI_MODEL = "gemini-flash-lite-latest"

        fun todayDateLabel(): String =
            SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date())
    }
}

class WardPreferences(private val context: Context) {
    private object Keys {
        val HOSPITAL_NAME = stringPreferencesKey("hospital_name")
        val ACTIVE_FLOOR = intPreferencesKey("active_floor")
        val SHIFT_TYPE = stringPreferencesKey("shift_type")
        val CUSTOM_SHIFT_LABEL = stringPreferencesKey("custom_shift_label")
        val SHIFT_DATE = stringPreferencesKey("shift_date")
        val DOCTOR_NAME = stringPreferencesKey("doctor_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val ACTIVE_AI_PROVIDER = stringPreferencesKey("active_ai_provider")
        val AUTO_FAILOVER_ENABLED = booleanPreferencesKey("ai_auto_failover")
        val AI_THINKING_DEPTH = stringPreferencesKey("ai_thinking_depth")
        val GEMINI_QUOTA_POLICY = stringPreferencesKey("gemini_quota_fallback_policy")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_BACKUP_API_KEYS = stringPreferencesKey("gemini_backup_api_keys")
        val GEMINI_KEY_PROFILES_JSON = stringPreferencesKey("gemini_key_profiles_json")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
        val MISTRAL_API_KEY = stringPreferencesKey("mistral_api_key")
        val MISTRAL_MODEL = stringPreferencesKey("mistral_model")
        val CUSTOM_AI_URL = stringPreferencesKey("custom_ai_url")
        val CUSTOM_AI_KEY = stringPreferencesKey("custom_ai_key")
        val CUSTOM_AI_MODEL = stringPreferencesKey("custom_ai_model")
        val HAS_SEEDED_DEMO = booleanPreferencesKey("has_seeded_demo")
        val SHIFT_CONFIRMED = booleanPreferencesKey("shift_confirmed_once")
        val VITALS_INTERVAL_HOURS = intPreferencesKey("vitals_interval_hours")

        // Customizable Vitals Red-Flag Thresholds
        val T_HIGH_SBP = intPreferencesKey("thresh_high_sbp")
        val T_HIGH_DBP = intPreferencesKey("thresh_high_dbp")
        val T_LOW_SBP = intPreferencesKey("thresh_low_sbp")
        val T_LOW_SPO2 = intPreferencesKey("thresh_low_spo2")
        val T_HIGH_HR = intPreferencesKey("thresh_high_hr")
        val T_LOW_HR = intPreferencesKey("thresh_low_hr")
        val T_LOW_GCS = intPreferencesKey("thresh_low_gcs")
        val T_HIGH_TEMP = floatPreferencesKey("thresh_high_temp")
        val T_HIGH_RBS = intPreferencesKey("thresh_high_rbs")
        val T_LOW_RBS = intPreferencesKey("thresh_low_rbs")

        // 4-Category Distinct Notification & Sound Preferences
        val NOTIF_MASTER = booleanPreferencesKey("notif_master_enabled")
        val NOTIF_VIBRATE = booleanPreferencesKey("notif_vibration_enabled")
        val NOTIF_VITALS_EN = booleanPreferencesKey("notif_vitals_enabled")
        val NOTIF_PAPER_EN = booleanPreferencesKey("notif_paper_enabled")
        val NOTIF_CRIT_EN = booleanPreferencesKey("notif_crit_enabled")
        val NOTIF_TASK_EN = booleanPreferencesKey("notif_task_enabled")
        val NOTIF_VITALS_SOUND = stringPreferencesKey("notif_vitals_sound")
        val NOTIF_PAPER_SOUND = stringPreferencesKey("notif_paper_sound")
        val NOTIF_CRIT_SOUND = stringPreferencesKey("notif_crit_sound")
        val NOTIF_TASK_SOUND = stringPreferencesKey("notif_task_sound")
        val NOTIF_CHANNEL_REV = intPreferencesKey("notif_channel_rev")
    }

    val sessionFlow: Flow<WardSessionPrefs> = context.wardDataStore.data.map { p ->
        val def = VitalAlertThresholds()
        val defNotif = com.andalushospital.warddoctor.notifications.WardNotificationPrefs()
        val storedGeminiModel = p[Keys.GEMINI_MODEL]?.trim().orEmpty()
        val legacyBrokenDefaults = setOf(
            "gemini-3.8-flash", "gemini-3.5-flash-lite"
        )
        val resolvedGeminiModel = when {
            storedGeminiModel.isBlank() -> WardSessionPrefs.DEFAULT_GEMINI_MODEL
            storedGeminiModel in legacyBrokenDefaults -> WardSessionPrefs.DEFAULT_GEMINI_MODEL
            else -> storedGeminiModel
        }
        val geminiKey = p[Keys.GEMINI_API_KEY] ?: ""
        val geminiProfiles = com.andalushospital.warddoctor.ai.GeminiKeyProfileCodec.decode(
            p[Keys.GEMINI_KEY_PROFILES_JSON].orEmpty()
        )
        val groqKey = p[Keys.GROQ_API_KEY] ?: ""
        val storedProvider = p[Keys.ACTIVE_AI_PROVIDER]
        val resolvedProvider = when {
            !storedProvider.isNullOrBlank() -> AiProvider.fromId(storedProvider)
            groqKey.trim().length >= 8 -> AiProvider.GROQ
            geminiKey.trim().length >= 8 || geminiProfiles.isNotEmpty() -> AiProvider.GEMINI
            else -> AiProvider.GROQ
        }
        WardSessionPrefs(
            hospitalName = p[Keys.HOSPITAL_NAME]?.takeIf { it.isNotBlank() } ?: HospitalTopology.DEFAULT_HOSPITAL_NAME,
            activeFloorNumber = p[Keys.ACTIVE_FLOOR] ?: 5,
            shiftType = ShiftType.fromName(p[Keys.SHIFT_TYPE]),
            customShiftLabel = p[Keys.CUSTOM_SHIFT_LABEL] ?: "",
            shiftDateLabel = p[Keys.SHIFT_DATE] ?: WardSessionPrefs.todayDateLabel(),
            doctorName = p[Keys.DOCTOR_NAME] ?: "Dr. Ward Doctor",
            appLanguage = p[Keys.APP_LANGUAGE] ?: "ar",
            themeMode = runCatching {
                ThemeModePref.valueOf(p[Keys.THEME_MODE] ?: ThemeModePref.SYSTEM.name)
            }.getOrDefault(ThemeModePref.SYSTEM),
            colorPalette = runCatching {
                ColorPalettePref.valueOf(p[Keys.COLOR_PALETTE] ?: ColorPalettePref.DYNAMIC.name)
            }.getOrDefault(ColorPalettePref.DYNAMIC),
            activeAiProvider = resolvedProvider,
            autoFailoverEnabled = p[Keys.AUTO_FAILOVER_ENABLED] ?: true,
            aiThinkingDepth = AiThinkingDepth.fromId(p[Keys.AI_THINKING_DEPTH]),
            geminiQuotaFallbackPolicy = com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy.fromId(
                p[Keys.GEMINI_QUOTA_POLICY]
            ),
            geminiApiKey = geminiKey,
            geminiBackupApiKeys = p[Keys.GEMINI_BACKUP_API_KEYS] ?: "",
            geminiKeyProfiles = geminiProfiles,
            geminiModel = resolvedGeminiModel,
            groqApiKey = groqKey,
            groqModel = p[Keys.GROQ_MODEL]?.takeIf { it.isNotBlank() } ?: AiProvider.GROQ.defaultVisionModel,
            openRouterApiKey = p[Keys.OPENROUTER_API_KEY] ?: "",
            openRouterModel = p[Keys.OPENROUTER_MODEL]?.takeIf { it.isNotBlank() } ?: AiProvider.OPENROUTER.defaultVisionModel,
            mistralApiKey = p[Keys.MISTRAL_API_KEY] ?: "",
            mistralModel = p[Keys.MISTRAL_MODEL]?.takeIf { it.isNotBlank() } ?: AiProvider.MISTRAL.defaultVisionModel,
            customAiBaseUrl = p[Keys.CUSTOM_AI_URL]?.takeIf { it.isNotBlank() } ?: AiProvider.CUSTOM.defaultBaseUrl,
            customAiApiKey = p[Keys.CUSTOM_AI_KEY] ?: "",
            customAiModel = p[Keys.CUSTOM_AI_MODEL]?.takeIf { it.isNotBlank() } ?: AiProvider.CUSTOM.defaultVisionModel,
            hasSeededDemo = p[Keys.HAS_SEEDED_DEMO] ?: false,
            shiftConfirmedOnce = p[Keys.SHIFT_CONFIRMED] ?: false,
            vitalsIntervalHours = (p[Keys.VITALS_INTERVAL_HOURS] ?: 4).coerceIn(1, 24),
            vitalThresholds = VitalAlertThresholds(
                highSbp = p[Keys.T_HIGH_SBP] ?: def.highSbp,
                highDbp = p[Keys.T_HIGH_DBP] ?: def.highDbp,
                lowSbp = p[Keys.T_LOW_SBP] ?: def.lowSbp,
                lowSpo2 = p[Keys.T_LOW_SPO2] ?: def.lowSpo2,
                highHr = p[Keys.T_HIGH_HR] ?: def.highHr,
                lowHr = p[Keys.T_LOW_HR] ?: def.lowHr,
                lowGcs = p[Keys.T_LOW_GCS] ?: def.lowGcs,
                highTemp = p[Keys.T_HIGH_TEMP] ?: def.highTemp,
                highRbs = p[Keys.T_HIGH_RBS] ?: def.highRbs,
                lowRbs = p[Keys.T_LOW_RBS] ?: def.lowRbs
            ),
            notifications = com.andalushospital.warddoctor.notifications.WardNotificationPrefs(
                masterEnabled = p[Keys.NOTIF_MASTER] ?: defNotif.masterEnabled,
                vibrationEnabled = p[Keys.NOTIF_VIBRATE] ?: defNotif.vibrationEnabled,
                vitalsEnabled = p[Keys.NOTIF_VITALS_EN] ?: defNotif.vitalsEnabled,
                paperworkEnabled = p[Keys.NOTIF_PAPER_EN] ?: defNotif.paperworkEnabled,
                criticalEnabled = p[Keys.NOTIF_CRIT_EN] ?: defNotif.criticalEnabled,
                taskEnabled = p[Keys.NOTIF_TASK_EN] ?: defNotif.taskEnabled,
                vitalsSoundSpec = p[Keys.NOTIF_VITALS_SOUND]?.takeIf { it.isNotBlank() } ?: defNotif.vitalsSoundSpec,
                paperworkSoundSpec = p[Keys.NOTIF_PAPER_SOUND]?.takeIf { it.isNotBlank() } ?: defNotif.paperworkSoundSpec,
                criticalSoundSpec = p[Keys.NOTIF_CRIT_SOUND]?.takeIf { it.isNotBlank() } ?: defNotif.criticalSoundSpec,
                taskSoundSpec = p[Keys.NOTIF_TASK_SOUND]?.takeIf { it.isNotBlank() } ?: defNotif.taskSoundSpec,
                channelRevision = (p[Keys.NOTIF_CHANNEL_REV] ?: 1).coerceAtLeast(1)
            )
        )
    }

    suspend fun setActiveShift(
        floorNumber: Int,
        shiftType: ShiftType,
        customShiftLabel: String = "",
        dateLabel: String,
        doctorName: String
    ) {
        context.wardDataStore.edit { p ->
            p[Keys.ACTIVE_FLOOR] = floorNumber
            p[Keys.SHIFT_TYPE] = shiftType.name
            p[Keys.CUSTOM_SHIFT_LABEL] = customShiftLabel.trim()
            p[Keys.SHIFT_DATE] = dateLabel
            p[Keys.DOCTOR_NAME] = doctorName.trim().ifBlank { "Dr. Ward Doctor" }
            p[Keys.SHIFT_CONFIRMED] = true
        }
    }

    suspend fun setActiveFloorNumber(floorNumber: Int) {
        context.wardDataStore.edit { p -> p[Keys.ACTIVE_FLOOR] = floorNumber }
    }

    suspend fun setHospitalName(name: String) {
        context.wardDataStore.edit { p ->
            p[Keys.HOSPITAL_NAME] = name.trim().ifBlank { HospitalTopology.DEFAULT_HOSPITAL_NAME }
        }
    }

    suspend fun setAppLanguage(lang: String) {
        context.wardDataStore.edit { p -> p[Keys.APP_LANGUAGE] = lang }
    }

    suspend fun setVitalsIntervalHours(hours: Int) {
        context.wardDataStore.edit { p -> p[Keys.VITALS_INTERVAL_HOURS] = hours.coerceIn(1, 24) }
    }

    suspend fun setThemeMode(mode: ThemeModePref) {
        context.wardDataStore.edit { p -> p[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorPalette(palette: ColorPalettePref) {
        context.wardDataStore.edit { p -> p[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setDoctorName(name: String) {
        context.wardDataStore.edit { p -> p[Keys.DOCTOR_NAME] = name.trim().ifBlank { "Dr. Ward Doctor" } }
    }

    suspend fun setActiveAiProvider(provider: AiProvider) {
        context.wardDataStore.edit { p -> p[Keys.ACTIVE_AI_PROVIDER] = provider.id }
    }

    suspend fun setAutoFailoverEnabled(enabled: Boolean) {
        context.wardDataStore.edit { p -> p[Keys.AUTO_FAILOVER_ENABLED] = enabled }
    }

    suspend fun setAiThinkingDepth(depth: AiThinkingDepth) {
        context.wardDataStore.edit { p -> p[Keys.AI_THINKING_DEPTH] = depth.id }
    }

    suspend fun setGeminiQuotaFallbackPolicy(policy: com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy) {
        context.wardDataStore.edit { p -> p[Keys.GEMINI_QUOTA_POLICY] = policy.id }
    }

    suspend fun setGeminiBackupApiKeys(rawKeys: String) {
        val cleaned = rawKeys
            .split('\n', ',', ';')
            .map { it.trim().trim('"', '\'') }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
        context.wardDataStore.edit { p -> p[Keys.GEMINI_BACKUP_API_KEYS] = cleaned }
    }

    suspend fun saveGeminiKeyProfiles(profiles: List<com.andalushospital.warddoctor.ai.GeminiKeyProfile>) {
        val valid = profiles
            .map { it.copy(label = it.label.trim().ifBlank { "حساب Gemini" }, apiKey = it.cleanKey) }
            .filter { it.isValid }
            .distinctBy { it.cleanKey }
        context.wardDataStore.edit { p ->
            p[Keys.GEMINI_KEY_PROFILES_JSON] = com.andalushospital.warddoctor.ai.GeminiKeyProfileCodec.encode(valid)
            // Keep legacy primary key in sync with the first profile so all slots work seamlessly
            if (valid.isNotEmpty()) {
                p[Keys.GEMINI_API_KEY] = valid.first().cleanKey
                p[Keys.GEMINI_BACKUP_API_KEYS] = valid.drop(1).joinToString("\n") { it.cleanKey }
            } else {
                p[Keys.GEMINI_API_KEY] = ""
                p[Keys.GEMINI_BACKUP_API_KEYS] = ""
            }
        }
    }

    suspend fun setProviderConfig(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = "",
        makeActive: Boolean = true
    ) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultVisionModel }
        context.wardDataStore.edit { p ->
            when (provider) {
                AiProvider.GROQ -> {
                    p[Keys.GROQ_API_KEY] = cleanKey
                    p[Keys.GROQ_MODEL] = cleanModel
                }
                AiProvider.GEMINI -> {
                    p[Keys.GEMINI_API_KEY] = cleanKey
                    p[Keys.GEMINI_MODEL] = cleanModel
                    if (cleanKey.length >= 8) {
                        val existing = com.andalushospital.warddoctor.ai.GeminiKeyProfileCodec
                            .decode(p[Keys.GEMINI_KEY_PROFILES_JSON].orEmpty())
                            .toMutableList()
                        val idx = existing.indexOfFirst { it.cleanKey == cleanKey }
                        if (idx >= 0) {
                            val match = existing.removeAt(idx)
                            existing.add(0, match)
                        } else {
                            existing.add(
                                0,
                                com.andalushospital.warddoctor.ai.GeminiKeyProfile(
                                    id = "acct_${System.currentTimeMillis()}",
                                    label = "الحساب الأساسي (Account #1)",
                                    apiKey = cleanKey
                                )
                            )
                        }
                        p[Keys.GEMINI_KEY_PROFILES_JSON] =
                            com.andalushospital.warddoctor.ai.GeminiKeyProfileCodec.encode(existing)
                    }
                }
                AiProvider.OPENROUTER -> {
                    p[Keys.OPENROUTER_API_KEY] = cleanKey
                    p[Keys.OPENROUTER_MODEL] = cleanModel
                }
                AiProvider.MISTRAL -> {
                    p[Keys.MISTRAL_API_KEY] = cleanKey
                    p[Keys.MISTRAL_MODEL] = cleanModel
                }
                AiProvider.CUSTOM -> {
                    p[Keys.CUSTOM_AI_KEY] = cleanKey
                    p[Keys.CUSTOM_AI_MODEL] = cleanModel
                    if (baseUrl.isNotBlank()) p[Keys.CUSTOM_AI_URL] = baseUrl.trim()
                }
            }
            if (makeActive && cleanKey.length >= 8) {
                p[Keys.ACTIVE_AI_PROVIDER] = provider.id
            }
        }
    }

    suspend fun setGeminiConfig(apiKey: String, model: String) {
        setProviderConfig(AiProvider.GEMINI, apiKey, model, makeActive = true)
    }

    suspend fun setVitalThresholds(t: VitalAlertThresholds) {
        context.wardDataStore.edit { p ->
            p[Keys.T_HIGH_SBP] = t.highSbp
            p[Keys.T_HIGH_DBP] = t.highDbp
            p[Keys.T_LOW_SBP] = t.lowSbp
            p[Keys.T_LOW_SPO2] = t.lowSpo2
            p[Keys.T_HIGH_HR] = t.highHr
            p[Keys.T_LOW_HR] = t.lowHr
            p[Keys.T_LOW_GCS] = t.lowGcs
            p[Keys.T_HIGH_TEMP] = t.highTemp
            p[Keys.T_HIGH_RBS] = t.highRbs
            p[Keys.T_LOW_RBS] = t.lowRbs
        }
    }

    suspend fun setNotificationMasterEnabled(enabled: Boolean) {
        context.wardDataStore.edit { p -> p[Keys.NOTIF_MASTER] = enabled }
    }

    suspend fun setNotificationVibrationEnabled(enabled: Boolean) {
        context.wardDataStore.edit { p ->
            p[Keys.NOTIF_VIBRATE] = enabled
            p[Keys.NOTIF_CHANNEL_REV] = (p[Keys.NOTIF_CHANNEL_REV] ?: 1) + 1
        }
    }

    suspend fun setCategoryNotificationEnabled(
        category: com.andalushospital.warddoctor.notifications.WardNotificationCategory,
        enabled: Boolean
    ) {
        context.wardDataStore.edit { p ->
            when (category) {
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.VITALS -> p[Keys.NOTIF_VITALS_EN] = enabled
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.PAPERWORK -> p[Keys.NOTIF_PAPER_EN] = enabled
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.CRITICAL -> p[Keys.NOTIF_CRIT_EN] = enabled
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.TASK -> p[Keys.NOTIF_TASK_EN] = enabled
            }
        }
    }

    suspend fun setCategorySoundSpec(
        category: com.andalushospital.warddoctor.notifications.WardNotificationCategory,
        soundSpec: String
    ) {
        context.wardDataStore.edit { p ->
            when (category) {
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.VITALS -> p[Keys.NOTIF_VITALS_SOUND] = soundSpec
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.PAPERWORK -> p[Keys.NOTIF_PAPER_SOUND] = soundSpec
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.CRITICAL -> p[Keys.NOTIF_CRIT_SOUND] = soundSpec
                com.andalushospital.warddoctor.notifications.WardNotificationCategory.TASK -> p[Keys.NOTIF_TASK_SOUND] = soundSpec
            }
            p[Keys.NOTIF_CHANNEL_REV] = (p[Keys.NOTIF_CHANNEL_REV] ?: 1) + 1
        }
    }

    suspend fun resetNotificationSoundsToDefaults() {
        val def = com.andalushospital.warddoctor.notifications.WardNotificationPrefs()
        context.wardDataStore.edit { p ->
            p[Keys.NOTIF_MASTER] = def.masterEnabled
            p[Keys.NOTIF_VIBRATE] = def.vibrationEnabled
            p[Keys.NOTIF_VITALS_EN] = def.vitalsEnabled
            p[Keys.NOTIF_PAPER_EN] = def.paperworkEnabled
            p[Keys.NOTIF_CRIT_EN] = def.criticalEnabled
            p[Keys.NOTIF_TASK_EN] = def.taskEnabled
            p[Keys.NOTIF_VITALS_SOUND] = def.vitalsSoundSpec
            p[Keys.NOTIF_PAPER_SOUND] = def.paperworkSoundSpec
            p[Keys.NOTIF_CRIT_SOUND] = def.criticalSoundSpec
            p[Keys.NOTIF_TASK_SOUND] = def.taskSoundSpec
            p[Keys.NOTIF_CHANNEL_REV] = (p[Keys.NOTIF_CHANNEL_REV] ?: 1) + 1
        }
    }

    suspend fun markDemoSeeded() {
        context.wardDataStore.edit { p -> p[Keys.HAS_SEEDED_DEMO] = true }
    }
}
