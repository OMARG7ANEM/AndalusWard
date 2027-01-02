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
    val geminiApiKey: String = "",
    val geminiBackupApiKeys: String = "",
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
    val vitalsIntervalHours: Int = 4
) {
    val activeShiftDisplayLabel: String
        get() = customShiftLabel.ifBlank { shiftType.label }

    /** Parses optional backup Gemini API keys (from separate free Google AI Studio projects) for automatic 429/503 rotation. */
    fun backupGeminiApiKeysList(): List<String> = geminiBackupApiKeys
        .split('\n', ',', ';', ' ')
        .map { it.trim().trim('"', '\'') }
        .filter { it.length >= 8 && it != geminiApiKey.trim() }
        .distinct()
        .take(4)

    fun allGeminiApiKeys(): List<String> = buildList {
        val primary = geminiApiKey.trim().trim('"', '\'')
        if (primary.length >= 8) add(primary)
        addAll(backupGeminiApiKeysList())
    }.distinct()

    fun slotFor(provider: AiProvider): ProviderSlotConfig = when (provider) {
        AiProvider.GROQ -> ProviderSlotConfig(AiProvider.GROQ, groqApiKey, groqModel)
        AiProvider.GEMINI -> ProviderSlotConfig(AiProvider.GEMINI, geminiApiKey, geminiModel)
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
        const val HELIUM_GEMINI_MODEL = "gemini-helium"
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
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_BACKUP_API_KEYS = stringPreferencesKey("gemini_backup_api_keys")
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
    }

    val sessionFlow: Flow<WardSessionPrefs> = context.wardDataStore.data.map { p ->
        val def = VitalAlertThresholds()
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
        val groqKey = p[Keys.GROQ_API_KEY] ?: ""
        val storedProvider = p[Keys.ACTIVE_AI_PROVIDER]
        val resolvedProvider = when {
            !storedProvider.isNullOrBlank() -> AiProvider.fromId(storedProvider)
            groqKey.trim().length >= 8 -> AiProvider.GROQ
            geminiKey.trim().length >= 8 -> AiProvider.GEMINI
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
            geminiApiKey = geminiKey,
            geminiBackupApiKeys = p[Keys.GEMINI_BACKUP_API_KEYS] ?: "",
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

    suspend fun setGeminiBackupApiKeys(rawKeys: String) {
        val cleaned = rawKeys
            .split('\n', ',', ';')
            .map { it.trim().trim('"', '\'') }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
        context.wardDataStore.edit { p -> p[Keys.GEMINI_BACKUP_API_KEYS] = cleaned }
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

    suspend fun markDemoSeeded() {
        context.wardDataStore.edit { p -> p[Keys.HAS_SEEDED_DEMO] = true }
    }
}
