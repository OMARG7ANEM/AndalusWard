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
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val hasSeededDemo: Boolean = false,
    val shiftConfirmedOnce: Boolean = false,
    val vitalThresholds: VitalAlertThresholds = VitalAlertThresholds(),
    val vitalsIntervalHours: Int = 4
) {
    val activeShiftDisplayLabel: String
        get() = customShiftLabel.ifBlank { shiftType.label }

    val hasAiConfigured: Boolean
        get() = geminiApiKey.trim().length > 10

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
        const val HELIUM_GEMINI_MODEL = "gemini-helium"
        const val PRO_GEMINI_MODEL = "gemini-4-hydrogen"
        const val LITE_GEMINI_MODEL = "gemini-3.5-flash-lite"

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
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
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
        val storedModel = p[Keys.GEMINI_MODEL]?.trim().orEmpty()
        val resolvedModel = storedModel.ifBlank { WardSessionPrefs.DEFAULT_GEMINI_MODEL }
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
            geminiApiKey = p[Keys.GEMINI_API_KEY] ?: "",
            geminiModel = resolvedModel,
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

    suspend fun setGeminiConfig(apiKey: String, model: String) {
        context.wardDataStore.edit { p ->
            p[Keys.GEMINI_API_KEY] = apiKey.trim()
            p[Keys.GEMINI_MODEL] = model.trim().ifBlank { WardSessionPrefs.DEFAULT_GEMINI_MODEL }
        }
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
