package com.andalushospital.warddoctor.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andalushospital.warddoctor.ai.AiApplySummary
import com.andalushospital.warddoctor.ai.AiClinicalApplier
import com.andalushospital.warddoctor.ai.AiExtractionResult
import com.andalushospital.warddoctor.ai.AiProvider
import com.andalushospital.warddoctor.ai.AiRoomUpdate
import com.andalushospital.warddoctor.ai.AiStreamProgress
import com.andalushospital.warddoctor.ai.ClinicalAiRouter
import com.andalushospital.warddoctor.ai.GeminiClinicalService
import com.andalushospital.warddoctor.ai.ImagePrepHelper
import com.andalushospital.warddoctor.ai.ProviderSlotConfig
import com.andalushospital.warddoctor.data.db.AndalusDatabase
import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.CustomOptionEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.ShiftLogEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.FloorStats
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.ThemeModePref
import com.andalushospital.warddoctor.data.prefs.WardPreferences
import com.andalushospital.warddoctor.data.prefs.WardSessionPrefs
import com.andalushospital.warddoctor.data.repo.DispatchedOrderDraft
import com.andalushospital.warddoctor.data.repo.WardRepository
import com.andalushospital.warddoctor.domain.SbarHandoverGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AiUiState(
    val isLoading: Boolean = false,
    val isTestingConnection: Boolean = false,
    val isRefiningOrAuditing: Boolean = false,
    val loadingLabel: String = "",
    val activeProvider: AiProvider = AiProvider.GROQ,
    val activeModelLabel: String = "",
    val thinkingText: String = "",
    val stepLog: List<String> = emptyList(),
    val outputChars: Int = 0,
    val lastDurationSec: Double? = null,
    val lastUsedProvider: AiProvider? = null,
    val lastUsedModel: String = "",
    val canRetryLastRequest: Boolean = false,
    val error: String? = null,
    val technicalErrorLog: String? = null,
    val extractionResult: AiExtractionResult? = null,
    val chatTurns: List<com.andalushospital.warddoctor.ai.AiChatTurn> = emptyList(),
    val residentScheduleResult: com.andalushospital.warddoctor.ai.AiResidentScheduleResult? = null,
    val lastApplySummary: AiApplySummary? = null,
    val testResult: String? = null,
    val availableModels: List<String> = emptyList(),
    val availableModelsByProvider: Map<AiProvider, List<String>> = emptyMap(),
    val providerTestStatus: Map<AiProvider, String> = emptyMap(),
    val polishedSbar: String? = null,
    val quotaRefreshTick: Int = 0
)

class WardViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AndalusDatabase.getInstance(application)
    val repository = WardRepository(db)
    val preferences = WardPreferences(application)
    private val aiRouter = ClinicalAiRouter()
    private val geminiService: GeminiClinicalService get() = aiRouter.geminiService
    private val aiApplier = AiClinicalApplier(repository)
    private var activeAiJob: Job? = null
    private var lastAiRetryRunner: ((AiProvider?) -> Unit)? = null

    // Retained solely during active review so 120% Self-Audit & Follow-Up Chat can re-inspect original pages/voice!
    private var lastReviewJpegPages: List<ByteArray> = emptyList()
    private var lastReviewAudioBytes: ByteArray? = null
    private var lastReviewRawText: String = ""
    private var lastReviewFocusRoom: Int? = null

    val sessionPrefs: StateFlow<WardSessionPrefs> = preferences.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, WardSessionPrefs())

    val floors: StateFlow<List<FloorConfigEntity>> = repository.observeFloors()
        .stateIn(viewModelScope, SharingStarted.Eagerly, HospitalTopology.defaultAlAndalusFloors())

    val activeFloor: StateFlow<FloorConfigEntity> = combine(sessionPrefs, floors) { prefs, floorList ->
        HospitalTopology.findFloor(prefs.activeFloorNumber, floorList)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HospitalTopology.defaultAlAndalusFloors().first())

    val customOptions: StateFlow<List<CustomOptionEntity>> = repository.observeCustomOptions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allActiveCharts: StateFlow<List<PatientFullChart>> = repository.observeAllActiveCharts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeFloorCharts: StateFlow<List<PatientFullChart>> =
        combine(activeFloor, allActiveCharts) { floor, charts ->
            charts.filter { it.patient.floorNumber == floor.floorNumber }
                .sortedBy { it.patient.roomNumber }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val floorStatsMap: StateFlow<Map<Int, FloorStats>> = repository.observeFloorStats()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val allTasks: StateFlow<List<WardTaskEntity>> = repository.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeFloorTasks: StateFlow<List<WardTaskEntity>> =
        combine(activeFloor, allTasks) { floor, tasks ->
            tasks.filter { it.floorNumber == floor.floorNumber }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val doctors: StateFlow<List<DoctorEntity>> = repository.observeDoctors()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val shiftLogs: StateFlow<List<ShiftLogEntity>> = repository.observeShiftLogs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dischargedPatients: StateFlow<List<PatientEntity>> = repository.observeDischargedPatients()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _savedConsultantSchedule = MutableStateFlow(
        com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.loadSchedule(application)
    )
    val savedConsultantSchedule: StateFlow<com.andalushospital.warddoctor.domain.SavedConsultantSchedule> =
        _savedConsultantSchedule.asStateFlow()

    private val _aiState = MutableStateFlow(AiUiState())
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        com.andalushospital.warddoctor.ai.AiQuotaTracker.init(application)
        viewModelScope.launch {
            repository.ensureDefaultFloors()
            val prefs = preferences.sessionFlow.first()
            if (!prefs.hasSeededDemo) {
                repository.seedDemoIfEmpty()
                preferences.markDemoSeeded()
            }
            val ar = prefs.appLanguage != "en"
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(),
                prefs.notifications,
                ar = ar
            )
            // Automatically activate today's exact consultants whenever a Monthly Consultant Schedule is stored!
            com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.syncTodaysConsultantsToRepository(
                context = getApplication(),
                repository = repository,
                ar = ar
            )
        }
    }

    fun observePatientChart(patientId: Long): Flow<PatientFullChart?> =
        repository.observePatientChart(patientId)

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    // ==================== Shift, Floor & Customization ====================

    fun startOrSwitchShift(
        floorNumber: Int,
        shiftType: ShiftType,
        customShiftLabel: String,
        dateLabel: String,
        doctorName: String
    ) {
        viewModelScope.launch {
            preferences.setActiveShift(floorNumber, shiftType, customShiftLabel, dateLabel, doctorName)
            val label = customShiftLabel.ifBlank { shiftType.label }
            repository.logShiftStart(floorNumber, shiftType, label, dateLabel, doctorName)
            val floorTitle = floors.value.firstOrNull { it.floorNumber == floorNumber }?.title ?: "Floor $floorNumber"
            showMessage("Shift active: $floorTitle • $label")
        }
    }

    fun quickSelectFloor(floorNumber: Int) {
        viewModelScope.launch {
            preferences.setActiveFloorNumber(floorNumber)
        }
    }

    fun updateHospitalName(name: String) {
        viewModelScope.launch {
            preferences.setHospitalName(name)
            showMessage("Hospital name updated")
        }
    }

    fun saveFloorConfig(floor: FloorConfigEntity) {
        viewModelScope.launch {
            repository.upsertFloor(floor)
            showMessage("${floor.title} saved (${floor.roomRangeLabel})")
        }
    }

    fun deleteFloorConfig(floor: FloorConfigEntity) {
        viewModelScope.launch {
            repository.deleteFloor(floor)
            val remaining = repository.getFloorsSync()
            if (remaining.none { it.floorNumber == sessionPrefs.value.activeFloorNumber }) {
                remaining.firstOrNull()?.let { preferences.setActiveFloorNumber(it.floorNumber) }
            }
            showMessage("Removed ${floor.title}")
        }
    }

    fun resetFloorsToAlAndalus() {
        viewModelScope.launch {
            repository.resetFloorsToAlAndalus()
            preferences.setHospitalName(HospitalTopology.DEFAULT_HOSPITAL_NAME)
            preferences.setActiveFloorNumber(5)
            showMessage("Restored Al-Andalus Hospital default floors (5, 6, 7, 10)")
        }
    }

    fun addCustomOption(type: CustomOptionType, label: String, secondaryValue: String = "") {
        viewModelScope.launch {
            repository.addCustomOption(type, label, secondaryValue)
            showMessage("Added custom option: $label")
        }
    }

    fun deleteCustomOption(option: CustomOptionEntity) {
        viewModelScope.launch {
            repository.deleteCustomOption(option)
        }
    }

    fun setAppLanguage(lang: String) {
        viewModelScope.launch { preferences.setAppLanguage(lang) }
    }

    fun setVitalsIntervalHours(hours: Int) {
        val clamped = hours.coerceIn(1, 24)
        viewModelScope.launch {
            preferences.setVitalsIntervalHours(clamped)
            val prefs = sessionPrefs.value
            val ar = prefs.appLanguage != "en"
            com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleVitalsRoundReminder(
                context = getApplication(),
                intervalHours = clamped,
                floorTitle = activeFloor.value.title,
                prefs = prefs.notifications,
                ar = ar
            )
            showMessage(
                if (ar) "تم تحديث فترة قياس العلامات وجدولة التنبيه: كل $clamped ساعة"
                else "Vitals round interval & alert set to every ${clamped}h"
            )
        }
    }

    // ==================== 4-Sound Customizable Notifications ====================

    fun setNotificationMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationMasterEnabled(enabled)
            val updated = preferences.sessionFlow.first()
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(), updated.notifications, ar = updated.appLanguage != "en"
            )
        }
    }

    fun setNotificationVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationVibrationEnabled(enabled)
            val updated = preferences.sessionFlow.first()
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(), updated.notifications, ar = updated.appLanguage != "en"
            )
        }
    }

    fun setCategoryNotificationEnabled(
        category: com.andalushospital.warddoctor.notifications.WardNotificationCategory,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            preferences.setCategoryNotificationEnabled(category, enabled)
            val updated = preferences.sessionFlow.first()
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(), updated.notifications, ar = updated.appLanguage != "en"
            )
        }
    }

    fun setCategorySoundSpec(
        category: com.andalushospital.warddoctor.notifications.WardNotificationCategory,
        soundSpec: String
    ) {
        viewModelScope.launch {
            preferences.setCategorySoundSpec(category, soundSpec)
            val updated = preferences.sessionFlow.first()
            val ar = updated.appLanguage != "en"
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(), updated.notifications, ar = ar
            )
            val toneName = com.andalushospital.warddoctor.notifications.WardNotificationManager.soundDisplayLabel(soundSpec, ar)
            showMessage(
                if (ar) "تم تحديث صوت ${category.titleAr}: $toneName ✓"
                else "Updated ${category.titleEn} sound: $toneName ✓"
            )
        }
    }

    fun resetNotificationSoundsToDefaults() {
        viewModelScope.launch {
            preferences.resetNotificationSoundsToDefaults()
            val updated = preferences.sessionFlow.first()
            val ar = updated.appLanguage != "en"
            com.andalushospital.warddoctor.notifications.WardNotificationManager.ensureChannels(
                getApplication(), updated.notifications, ar = ar
            )
            showMessage(
                if (ar) "تمت استعادة الـ 4 أصوات المميزة الافتراضية ✓"
                else "Restored 4 default clinical alert sounds ✓"
            )
        }
    }

    fun previewNotificationSound(soundSpec: String) {
        com.andalushospital.warddoctor.notifications.WardNotificationManager.previewSound(getApplication(), soundSpec)
    }

    fun sendTestNotification(category: com.andalushospital.warddoctor.notifications.WardNotificationCategory) {
        viewModelScope.launch {
            val prefs = preferences.sessionFlow.first()
            val ar = prefs.appLanguage != "en"
            val sent = com.andalushospital.warddoctor.notifications.WardNotificationManager.sendTestNotification(
                context = getApplication(),
                category = category,
                prefs = prefs.notifications,
                ar = ar
            )
            if (!sent) {
                showMessage(
                    if (ar) "تأكد من تفعيل إذن الإشعارات وتفعيل هذه الفئة أولاً"
                    else "Please grant Notification permission & enable this alert category first"
                )
            }
        }
    }

    fun scheduleVitalsRoundNow() {
        viewModelScope.launch {
            val prefs = preferences.sessionFlow.first()
            val ar = prefs.appLanguage != "en"
            com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleVitalsRoundReminder(
                context = getApplication(),
                intervalHours = prefs.vitalsIntervalHours,
                floorTitle = activeFloor.value.title,
                prefs = prefs.notifications,
                ar = ar
            )
            showMessage(
                if (ar) "تم ضبط تنبيه لفة الفيتله القادمة بعد ${prefs.vitalsIntervalHours} ساعات بصوت الفيتله ✓"
                else "Scheduled next Vitals Round alert in ${prefs.vitalsIntervalHours}h ✓"
            )
        }
    }

    fun setThemeMode(mode: ThemeModePref) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setColorPalette(palette: com.andalushospital.warddoctor.data.model.ColorPalettePref) {
        viewModelScope.launch { preferences.setColorPalette(palette) }
    }

    fun setDoctorName(name: String) {
        viewModelScope.launch { preferences.setDoctorName(name) }
    }

    fun saveProviderConfig(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = "",
        makeActive: Boolean = true
    ) {
        viewModelScope.launch {
            preferences.setProviderConfig(provider, apiKey, model, baseUrl, makeActive)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "تم حفظ إعدادات ${provider.shortName} بنجاح ✓"
                else "${provider.shortName} AI settings saved ✓"
            )
        }
    }

    fun setActiveAiProvider(provider: AiProvider) {
        viewModelScope.launch {
            preferences.setActiveAiProvider(provider)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "المزوّد النشط الآن: ${provider.shortName}"
                else "Active AI provider: ${provider.shortName}"
            )
        }
    }

    fun setAutoFailoverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoFailoverEnabled(enabled)
        }
    }

    fun setAiThinkingDepth(depth: com.andalushospital.warddoctor.ai.AiThinkingDepth) {
        viewModelScope.launch {
            preferences.setAiThinkingDepth(depth)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "عمق تفكير Gemini الآن: ${depth.labelAr}"
                else "Gemini thinking depth: ${depth.labelEn}"
            )
        }
    }

    fun setGeminiQuotaFallbackPolicy(policy: com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy) {
        viewModelScope.launch {
            preferences.setGeminiQuotaFallbackPolicy(policy)
            _aiState.update { it.copy(quotaRefreshTick = it.quotaRefreshTick + 1) }
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "خطة التبديل عند انتهاء الـ Quota: ${policy.labelAr} ✓"
                else "Quota fallback policy: ${policy.labelEn} ✓"
            )
        }
    }

    fun addGeminiKeyProfile(label: String, rawApiKey: String) {
        val cleanKey = rawApiKey.trim().trim('"', '\'').replace("\n", "").replace("\r", "")
        if (cleanKey.length < 8) {
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "أدخل مفتاح Gemini API صحيح أولاً" else "Please enter a valid Gemini API key")
            return
        }
        viewModelScope.launch {
            val existing = sessionPrefs.value.allGeminiKeyProfiles().toMutableList()
            val cleanLabel = label.trim().ifBlank { "حساب Google #${existing.size + 1}" }
            val idx = existing.indexOfFirst { it.cleanKey == cleanKey }
            if (idx >= 0) {
                existing[idx] = existing[idx].copy(label = cleanLabel)
            } else {
                existing.add(
                    com.andalushospital.warddoctor.ai.GeminiKeyProfile(
                        id = "acct_${System.currentTimeMillis()}_${existing.size}",
                        label = cleanLabel,
                        apiKey = cleanKey
                    )
                )
            }
            preferences.saveGeminiKeyProfiles(existing)
            if (existing.size == 1) {
                preferences.setActiveAiProvider(AiProvider.GEMINI)
            }
            _aiState.update { it.copy(quotaRefreshTick = it.quotaRefreshTick + 1) }
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "تمت إضافة $cleanLabel بنجاح — إجمالي حسابات Gemini: ${existing.size} ✓"
                else "Added $cleanLabel — total Gemini accounts: ${existing.size} ✓"
            )
        }
    }

    fun removeGeminiKeyProfile(profileId: String) {
        viewModelScope.launch {
            val remaining = sessionPrefs.value.allGeminiKeyProfiles().filter { it.id != profileId }
            preferences.saveGeminiKeyProfiles(remaining)
            _aiState.update { it.copy(quotaRefreshTick = it.quotaRefreshTick + 1) }
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم حذف الحساب من القائمة" else "Removed Gemini account")
        }
    }

    fun promoteGeminiKeyProfile(profileId: String) {
        viewModelScope.launch {
            val all = sessionPrefs.value.allGeminiKeyProfiles().toMutableList()
            val idx = all.indexOfFirst { it.id == profileId }
            if (idx > 0) {
                val chosen = all.removeAt(idx)
                all.add(0, chosen)
                preferences.saveGeminiKeyProfiles(all)
                _aiState.update { it.copy(quotaRefreshTick = it.quotaRefreshTick + 1) }
                val ar = sessionPrefs.value.appLanguage != "en"
                showMessage(
                    if (ar) "أصبح ${chosen.label} الحساب الأساسي لـ Gemini ✓"
                    else "${chosen.label} is now primary Gemini account ✓"
                )
            }
        }
    }

    fun resetLocalQuotaCounters() {
        com.andalushospital.warddoctor.ai.AiQuotaTracker.clearAll()
        com.andalushospital.warddoctor.ai.AiModelHealthTracker.clearAll()
        _aiState.update { it.copy(quotaRefreshTick = it.quotaRefreshTick + 1) }
        val ar = sessionPrefs.value.appLanguage != "en"
        showMessage(if (ar) "تم تصفير عدادات الـ Quota وفترات التهدئة ✓" else "Reset local quota & cooldown counters ✓")
    }

    fun setGeminiBackupApiKeys(rawKeys: String) {
        viewModelScope.launch {
            preferences.setGeminiBackupApiKeys(rawKeys)
            val count = rawKeys
                .split('\n', ',', ';')
                .map { it.trim().trim('"', '\'') }
                .filter { it.length >= 8 }
                .distinct()
                .size
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) {
                    if (count > 0) "تم حفظ $count مفتاح Gemini احتياطي للتبديل التلقائي ✓"
                    else "تم مسح مفاتيح Gemini الاحتياطية"
                } else {
                    if (count > 0) "Saved $count backup Gemini key(s) for auto-rotation ✓"
                    else "Cleared backup Gemini keys"
                }
            )
        }
    }

    fun saveGeminiConfig(apiKey: String, model: String) {
        saveProviderConfig(AiProvider.GEMINI, apiKey, model, makeActive = true)
    }

    fun saveVitalThresholds(thresholds: com.andalushospital.warddoctor.domain.VitalAlertThresholds) {
        viewModelScope.launch {
            preferences.setVitalThresholds(thresholds)
            showMessage("Vitals alert thresholds updated — floor cards refreshed")
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            repository.clearDemoData()
            showMessage("All demo cases cleared — ready for your real shift")
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            showMessage("Al-Andalus demo dataset restored")
        }
    }

    // ==================== Patient & Clinical Sheet Operations ====================

    fun admitPatient(patient: PatientEntity, onAdmitted: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.admitPatient(patient)
            showMessage("Admitted ${patient.fullName} to Room ${patient.roomNumber}")
            onAdmitted(id)
        }
    }

    fun updatePatient(patient: PatientEntity, showToast: Boolean = false) {
        viewModelScope.launch {
            repository.updatePatient(patient)
            if (showToast) {
                val ar = sessionPrefs.value.appLanguage != "en"
                showMessage(if (ar) "تم حفظ تعديلات المريض ✓" else "Patient details saved ✓")
            }
        }
    }

    fun dischargePatient(patient: PatientEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.dischargePatient(patient)
            showMessage("Room ${patient.roomNumber} cleared (${patient.fullName} discharged)")
            onDone()
        }
    }

    fun transferPatient(patient: PatientEntity, targetRoom: Int) {
        viewModelScope.launch {
            val ok = repository.transferPatientToRoom(patient, targetRoom)
            if (ok) showMessage("Transferred to Room $targetRoom")
            else showMessage("Room $targetRoom is occupied or invalid")
        }
    }

    fun recordVital(vital: VitalSignEntity, showToast: Boolean = true) {
        viewModelScope.launch {
            repository.recordVitalSign(vital)
            val prefs = sessionPrefs.value
            val ar = prefs.appLanguage != "en"
            val news = com.andalushospital.warddoctor.domain.News2Calculator.evaluate(vital)
            val redFlags = com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(vital, prefs.vitalThresholds)
            if ((news.totalScore >= 7 || redFlags.hasAlert) &&
                prefs.notifications.isCategoryEnabled(com.andalushospital.warddoctor.notifications.WardNotificationCategory.CRITICAL)
            ) {
                val matchedPatient = allActiveCharts.value.firstOrNull { it.patient.id == vital.patientId }?.patient
                val roomTag = matchedPatient?.let { if (ar) "غرفة ${it.roomNumber} (${it.fullName})" else "Room ${it.roomNumber} (${it.fullName})" }.orEmpty()
                val summary = (redFlags.triggeredFlags + if (news.totalScore >= 7) listOf("NEWS2 ${news.totalScore}") else emptyList()).joinToString(" • ")
                com.andalushospital.warddoctor.notifications.WardNotificationManager.showNotification(
                    context = getApplication(),
                    category = com.andalushospital.warddoctor.notifications.WardNotificationCategory.CRITICAL,
                    notificationId = (91000 + (vital.patientId % 9000L)).toInt(),
                    title = if (ar) "🚨 تنبيه علامات حرجة — $roomTag" else "🚨 Critical Vitals Alert — $roomTag",
                    body = summary.ifBlank { if (ar) "تحتاج تقييماً فورياً" else "Requires immediate bedside review" },
                    prefs = prefs.notifications,
                    ar = ar
                )
            }
            if (showToast) showMessage("Vitals recorded")
        }
    }

    fun updateVital(vital: VitalSignEntity) {
        viewModelScope.launch {
            repository.updateVitalSign(vital)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم تحديث العلامات الحيوية ✓" else "Vitals updated ✓")
        }
    }

    fun toggleVitalPaperCharted(vital: VitalSignEntity) {
        viewModelScope.launch { repository.toggleVitalPaperCharted(vital) }
    }

    fun deleteVital(vital: VitalSignEntity) {
        viewModelScope.launch { repository.deleteVitalSign(vital) }
    }

    fun addMedication(med: MedicationEntity) {
        viewModelScope.launch {
            repository.addMedication(med)
            showMessage("Added to ${med.sheetType.shortLabel}")
        }
    }

    fun updateMedication(med: MedicationEntity) {
        viewModelScope.launch {
            repository.updateMedication(med)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم تحديث الدواء ✓" else "Medication updated ✓")
        }
    }

    fun toggleMedicationPaper(med: MedicationEntity) {
        viewModelScope.launch { repository.toggleMedicationPaperCharted(med) }
    }

    fun toggleMedicationAdministered(med: MedicationEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val next = !med.isAdministered
            repository.updateMedication(
                med.copy(
                    isAdministered = next,
                    administeredAt = if (next) (med.administeredAt ?: now) else null
                )
            )
        }
    }

    fun toggleMedicationActive(med: MedicationEntity) {
        viewModelScope.launch { repository.toggleMedicationActive(med) }
    }

    fun deleteMedication(med: MedicationEntity) {
        viewModelScope.launch { repository.deleteMedication(med) }
    }

    fun addClinicalOrder(order: ClinicalOrderEntity) {
        viewModelScope.launch {
            repository.addClinicalOrder(order)
            showMessage("${order.category.label} added")
        }
    }

    fun updateClinicalOrder(order: ClinicalOrderEntity) {
        viewModelScope.launch {
            repository.updateClinicalOrder(order)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم تحديث الطلب ✓" else "Order updated ✓")
        }
    }

    fun toggleOrderPaper(order: ClinicalOrderEntity) {
        viewModelScope.launch { repository.toggleOrderPaperWritten(order) }
    }

    fun deleteClinicalOrder(order: ClinicalOrderEntity) {
        viewModelScope.launch { repository.deleteClinicalOrder(order) }
    }

    fun logEvent(event: ClinicalEventEntity) {
        viewModelScope.launch {
            repository.logClinicalEvent(event)
            showMessage("Clinical event logged")
        }
    }

    fun updateEvent(event: ClinicalEventEntity) {
        viewModelScope.launch {
            repository.updateClinicalEvent(event)
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم تحديث الحدث ✓" else "Clinical event updated ✓")
        }
    }

    fun deleteEvent(event: ClinicalEventEntity) {
        viewModelScope.launch { repository.deleteClinicalEvent(event) }
    }

    fun logDoctorCallWithOrders(
        patient: PatientEntity,
        eventType: EventType,
        severity: EventSeverity,
        title: String,
        details: String,
        contactedPerson: String,
        contactMode: String,
        doctorResponse: String,
        orders: List<DispatchedOrderDraft>
    ) {
        viewModelScope.launch {
            repository.logDoctorCallWithOrders(
                patient = patient,
                eventType = eventType,
                severity = severity,
                title = title,
                details = details,
                contactedPerson = contactedPerson,
                contactMode = contactMode,
                doctorResponse = doctorResponse,
                dispatchedOrders = orders
            )
            val extra = if (orders.isNotEmpty()) " + ${orders.size} order(s) dispatched" else ""
            showMessage("Doctor communication saved$extra")
        }
    }

    fun addTask(task: WardTaskEntity) {
        viewModelScope.launch {
            val insertedId = repository.addTask(task)
            val prefs = sessionPrefs.value
            com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleTaskReminder(
                context = getApplication(),
                task = task.copy(id = insertedId),
                prefs = prefs.notifications,
                ar = prefs.appLanguage != "en"
            )
            showMessage("Follow-up reminder added")
        }
    }

    fun updateTask(task: WardTaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
            val prefs = sessionPrefs.value
            if (task.isCompleted) {
                com.andalushospital.warddoctor.notifications.WardNotificationManager.cancelTaskReminder(getApplication(), task.id)
            } else {
                com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleTaskReminder(
                    context = getApplication(),
                    task = task,
                    prefs = prefs.notifications,
                    ar = prefs.appLanguage != "en"
                )
            }
            val ar = prefs.appLanguage != "en"
            showMessage(if (ar) "تم تحديث المهمة ✓" else "Task updated ✓")
        }
    }

    fun toggleTask(task: WardTaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task)
            val prefs = sessionPrefs.value
            if (!task.isCompleted) {
                com.andalushospital.warddoctor.notifications.WardNotificationManager.cancelTaskReminder(getApplication(), task.id)
            } else {
                com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleTaskReminder(
                    context = getApplication(),
                    task = task.copy(isCompleted = false),
                    prefs = prefs.notifications,
                    ar = prefs.appLanguage != "en"
                )
            }
        }
    }

    fun snoozeTask(task: WardTaskEntity, minutes: Int) {
        viewModelScope.launch {
            repository.snoozeTask(task, minutes)
            val base = maxOf(System.currentTimeMillis(), task.dueAt ?: System.currentTimeMillis())
            val prefs = sessionPrefs.value
            com.andalushospital.warddoctor.notifications.WardNotificationManager.scheduleTaskReminder(
                context = getApplication(),
                task = task.copy(dueAt = base + minutes * 60_000L, isCompleted = false),
                prefs = prefs.notifications,
                ar = prefs.appLanguage != "en"
            )
            showMessage("Snoozed +${minutes}m")
        }
    }

    fun deleteTask(task: WardTaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            com.andalushospital.warddoctor.notifications.WardNotificationManager.cancelTaskReminder(getApplication(), task.id)
        }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch {
            repository.clearCompletedTasks(activeFloor.value.floorNumber)
            showMessage("Cleared completed tasks")
        }
    }

    fun saveDoctor(doctor: DoctorEntity) {
        viewModelScope.launch {
            repository.saveDoctor(doctor)
            showMessage("Saved ${doctor.name}")
        }
    }

    fun deleteDoctor(doctor: DoctorEntity) {
        viewModelScope.launch { repository.deleteDoctor(doctor) }
    }

    // ==================== SBAR Handover & Gemini Multimodal AI ====================

    fun buildCurrentSbarHandover(): String {
        val prefs = sessionPrefs.value
        return SbarHandoverGenerator.generateFloorHandover(
            hospitalName = prefs.hospitalName,
            floor = activeFloor.value,
            shiftDate = prefs.shiftDateLabel,
            shiftLabel = prefs.activeShiftDisplayLabel,
            outgoingDoctor = prefs.doctorName,
            charts = activeFloorCharts.value
        )
    }

    fun cancelAiRequest() {
        activeAiJob?.cancel()
        activeAiJob = null
        _aiState.update {
            it.copy(
                isLoading = false,
                isTestingConnection = false,
                loadingLabel = "",
                stepLog = it.stepLog + "⏹ تم إيقاف الطلب بواسطة الطبيب."
            )
        }
    }

    private fun handleStreamProgress(progress: AiStreamProgress) {
        _aiState.update { cur ->
            val updatedSteps = if (!progress.stepLogEntry.isNullOrBlank()) {
                (cur.stepLog + progress.stepLogEntry).takeLast(24)
            } else {
                cur.stepLog
            }
            val updatedThinking = if (!progress.thinkingDelta.isNullOrEmpty()) {
                val combined = cur.thinkingText + progress.thinkingDelta
                if (combined.length > 12_000) combined.takeLast(12_000) else combined
            } else {
                cur.thinkingText
            }
            cur.copy(
                loadingLabel = progress.statusLabel,
                activeProvider = progress.provider,
                activeModelLabel = progress.model,
                thinkingText = updatedThinking,
                stepLog = updatedSteps,
                outputChars = maxOf(cur.outputChars, progress.outputChars)
            )
        }
    }

    fun retryLastAiWithProvider(provider: AiProvider? = null) {
        lastAiRetryRunner?.invoke(provider)
    }

    /** Switches Gemini thinking depth to LOW (fast + MEDIA_RESOLUTION_MEDIUM) and immediately retries the last AI request. */
    fun retryLastAiWithLowDepth() {
        viewModelScope.launch {
            preferences.setAiThinkingDepth(com.andalushospital.warddoctor.ai.AiThinkingDepth.LOW)
            // Brief yield so StateFlow reflects LOW before runner reads sessionPrefs.value
            kotlinx.coroutines.delay(60)
            lastAiRetryRunner?.invoke(null)
        }
    }

    fun fetchProviderModels(provider: AiProvider, apiKey: String, baseUrl: String = "") {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val slot = ProviderSlotConfig(provider, apiKey, provider.defaultVisionModel, baseUrl)
            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = true,
                    activeProvider = provider,
                    loadingLabel = "جاري جلب الموديلات المتاحة على ${provider.shortName}...",
                    stepLog = listOf("🔍 جاري جلب قائمة موديلات ${provider.shortName}..."),
                    error = null
                )
            }
            val result = aiRouter.listModels(slot)
            result.fold(
                onSuccess = { models ->
                    val statusMsg = if (models.isNotEmpty()) {
                        "تم العثور على ${models.size} موديل على ${provider.shortName} ✓"
                    } else null
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isTestingConnection = false,
                            availableModels = if (provider == AiProvider.GEMINI) models else cur.availableModels,
                            availableModelsByProvider = cur.availableModelsByProvider + (provider to models),
                            providerTestStatus = if (statusMsg != null) cur.providerTestStatus + (provider to statusMsg) else cur.providerTestStatus,
                            testResult = statusMsg,
                            stepLog = cur.stepLog + (statusMsg ?: "لم ترجع قائمة موديلات."),
                            error = if (models.isEmpty()) "لم يتم إرجاع موديلات متاحة لهذا المفتاح." else null
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isTestingConnection = false,
                            error = e.message ?: "تعذر جلب الموديلات",
                            stepLog = cur.stepLog + "✗ ${e.message.orEmpty().take(120)}"
                        )
                    }
                }
            )
        }
    }

    fun fetchAvailableGeminiModels(apiKey: String) {
        fetchProviderModels(AiProvider.GEMINI, apiKey)
    }

    fun testProviderConnection(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = ""
    ) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val slot = ProviderSlotConfig(provider, apiKey, model, baseUrl)
            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = true,
                    activeProvider = provider,
                    activeModelLabel = slot.effectiveModel,
                    loadingLabel = "اختبار سريع لـ ${provider.shortName}...",
                    stepLog = listOf("⚡ اختبار الاتصال بـ ${provider.shortName} (${slot.effectiveModel})..."),
                    thinkingText = "",
                    error = null,
                    testResult = null
                )
            }
            val result = aiRouter.testConnection(slot) { step ->
                _aiState.update { cur -> cur.copy(loadingLabel = step, stepLog = cur.stepLog + step) }
            }
            result.fold(
                onSuccess = { (msg, switchedModel) ->
                    if (!switchedModel.isNullOrBlank()) {
                        preferences.setProviderConfig(provider, apiKey, switchedModel, baseUrl, makeActive = true)
                    } else {
                        preferences.setProviderConfig(provider, apiKey, slot.effectiveModel, baseUrl, makeActive = true)
                    }
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isTestingConnection = false,
                            testResult = msg,
                            providerTestStatus = cur.providerTestStatus + (provider to msg),
                            stepLog = cur.stepLog + "✓ $msg",
                            error = null,
                            technicalErrorLog = null
                        )
                    }
                },
                onFailure = { e ->
                    val errText = e.message ?: "فشل الاتصال"
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isTestingConnection = false,
                            error = errText,
                            technicalErrorLog = buildSafeDiagnosticLog(e, provider, slot.effectiveModel, cur.stepLog),
                            testResult = null,
                            stepLog = cur.stepLog + "✗ $errText"
                        )
                    }
                }
            )
        }
    }

    private fun buildSafeDiagnosticLog(
        e: Throwable,
        provider: AiProvider,
        model: String,
        steps: List<String>
    ): String {
        val raw = if (e is com.andalushospital.warddoctor.ai.AiDiagnosticException) {
            e.technicalReport
        } else {
            buildString {
                append("${e.javaClass.simpleName}: ${e.message.orEmpty()}")
                e.cause?.let { c -> append("\nCause: ${c.javaClass.simpleName}: ${c.message.orEmpty()}") }
            }
        }
        val combined = buildString {
            appendLine("=== Andalus Ward v1.7.0 AI Diagnostic ===")
            appendLine("Provider: ${provider.shortName} | Model: $model")
            appendLine("Steps:")
            steps.forEach { appendLine("  - $it") }
            appendLine("Error Detail:")
            appendLine(raw)
        }
        // Double-safety redaction: never include anything resembling an API key
        return combined
            .replace(Regex("(AIza[0-9A-Za-z_\\-]{10,})"), "[REDACTED_KEY]")
            .replace(Regex("(gsk_[0-9A-Za-z_\\-]{10,})"), "[REDACTED_KEY]")
            .replace(Regex("(sk-[0-9A-Za-z_\\-]{10,})"), "[REDACTED_KEY]")
            .replace(Regex("(AQ\\.[0-9A-Za-z_\\-.]{10,})"), "[REDACTED_KEY]")
    }

    private suspend fun persistWorkingGeminiModelIfNeeded(
        usedProvider: AiProvider,
        usedModel: String,
        prefs: WardSessionPrefs
    ) {
        if (usedProvider != AiProvider.GEMINI || usedModel.isBlank()) return
        val activeKey = prefs.allGeminiApiKeys().firstOrNull().orEmpty()
        if (activeKey.length < 8 || usedModel == prefs.geminiModel) return
        // Auto-save when:
        // 1) No model chosen yet, OR
        // 2) Same-tier heavy reasoning sibling succeeded after the configured one struggled (e.g. `gemini-helium` -> `gemini-4-helium`)!
        // Never silently downgrade a Pro choice down to Flash-Lite in Settings.
        val sameHeavyTier = GeminiClinicalService.isHeavyReasoningModel(usedModel) &&
            GeminiClinicalService.isHeavyReasoningModel(prefs.geminiModel)
        if (prefs.geminiModel.isBlank() || sameHeavyTier) {
            preferences.setProviderConfig(
                provider = AiProvider.GEMINI,
                apiKey = activeKey,
                model = usedModel,
                makeActive = prefs.effectiveActiveProvider == AiProvider.GEMINI
            )
        }
    }

    fun testGeminiConnection(apiKey: String, model: String) {
        testProviderConnection(AiProvider.GEMINI, apiKey, model)
    }

    fun scanHandwrittenSheetUris(
        uris: List<Uri>,
        focusRoomNumber: Int? = null,
        doctorNote: String = "",
        paperSkill: com.andalushospital.warddoctor.ai.HospitalPaperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.AUTO_DETECT,
        preferredProviderOverride: AiProvider? = null
    ) {
        lastAiRetryRunner = { overrideProv ->
            scanHandwrittenSheetUris(uris, focusRoomNumber, doctorNote, paperSkill, overrideProv)
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val startProv = preferredProviderOverride ?: prefs.effectiveActiveProvider
            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = false,
                    isRefiningOrAuditing = false,
                    activeProvider = startProv,
                    activeModelLabel = prefs.slotFor(startProv).effectiveModel,
                    lastUsedProvider = null,
                    lastUsedModel = "",
                    loadingLabel = "جاري تجهيز ${uris.size} صفحة للقراءة الطبية...",
                    thinkingText = "",
                    stepLog = listOf("تحضير ${uris.size} صورة/ملف بوضوح عالٍ (1440px — ${paperSkill.labelAr})"),
                    outputChars = 0,
                    lastDurationSec = null,
                    canRetryLastRequest = true,
                    error = null,
                    technicalErrorLog = null,
                    extractionResult = null,
                    chatTurns = emptyList(),
                    lastApplySummary = null
                )
            }
            val jpegList = withContext(Dispatchers.IO) {
                uris.flatMap { ImagePrepHelper.uriToJpegPages(getApplication(), it, maxEdgePx = 1440) }
            }
            if (jpegList.isEmpty()) {
                _aiState.update {
                    it.copy(
                        isLoading = false,
                        error = "تعذر قراءة الصورة المختارة — جرب اختيار صورة أخرى.",
                        technicalErrorLog = "ImagePrepHelper.uriToJpegPages returned empty for ${uris.size} URI(s).",
                        stepLog = it.stepLog + "✗ تعذر فك تشفير الصورة."
                    )
                }
                return@launch
            }
            lastReviewJpegPages = jpegList
            lastReviewAudioBytes = null
            lastReviewRawText = doctorNote
            lastReviewFocusRoom = focusRoomNumber

            val result = aiRouter.analyzeHandwrittenSheets(
                prefs = prefs,
                jpegPages = jpegList,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                activeCharts = activeFloorCharts.value,
                focusRoomNumber = focusRoomNumber,
                doctorNote = doctorNote,
                paperSkill = paperSkill,
                knownDoctors = doctors.value,
                cachedGeminiModels = _aiState.value.availableModels,
                preferredProviderOverride = preferredProviderOverride,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            extractionResult = outcome.data,
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            thinkingText = cur.thinkingText.ifBlank { outcome.thinkingSummary },
                            error = null,
                            technicalErrorLog = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            error = e.message ?: "تعذر تحليل الورقة",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    fun processVoiceDictation(
        audioBytes: ByteArray,
        focusRoomNumber: Int? = null,
        preferredProviderOverride: AiProvider? = null,
        consultFocusMode: Boolean = false
    ) {
        lastAiRetryRunner = { overrideProv ->
            processVoiceDictation(audioBytes, focusRoomNumber, overrideProv, consultFocusMode)
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val startProv = preferredProviderOverride ?: prefs.effectiveActiveProvider
            lastReviewJpegPages = emptyList()
            lastReviewAudioBytes = audioBytes
            lastReviewRawText = ""
            lastReviewFocusRoom = focusRoomNumber

            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = false,
                    isRefiningOrAuditing = false,
                    activeProvider = startProv,
                    activeModelLabel = prefs.slotFor(startProv).effectiveModel,
                    lastUsedProvider = null,
                    lastUsedModel = "",
                    loadingLabel = if (consultFocusMode) {
                        "جاري تجهيز صيغة طلب العرض للواتساب وترتيب استشاريي اليوم..."
                    } else {
                        "جاري تفريغ الصوت المصري واستخراج الأوامر الطبية..."
                    },
                    thinkingText = "",
                    stepLog = emptyList(),
                    outputChars = 0,
                    lastDurationSec = null,
                    canRetryLastRequest = true,
                    error = null,
                    technicalErrorLog = null,
                    extractionResult = null,
                    chatTurns = emptyList(),
                    lastApplySummary = null
                )
            }
            val result = aiRouter.analyzeVoiceDictation(
                prefs = prefs,
                audioBytes = audioBytes,
                mimeType = "audio/mp4",
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                activeCharts = activeFloorCharts.value,
                focusRoomNumber = focusRoomNumber,
                knownDoctors = doctors.value,
                cachedGeminiModels = _aiState.value.availableModels,
                preferredProviderOverride = preferredProviderOverride,
                consultFocusMode = consultFocusMode,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            extractionResult = outcome.data,
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            thinkingText = cur.thinkingText.ifBlank { outcome.thinkingSummary },
                            error = null,
                            technicalErrorLog = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            error = e.message ?: "تعذر معالجة الصوت",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    fun processClinicalTextNote(
        text: String,
        focusRoomNumber: Int? = null,
        preferredProviderOverride: AiProvider? = null
    ) {
        lastAiRetryRunner = { overrideProv ->
            processClinicalTextNote(text, focusRoomNumber, overrideProv)
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val startProv = preferredProviderOverride ?: prefs.effectiveActiveProvider
            lastReviewJpegPages = emptyList()
            lastReviewAudioBytes = null
            lastReviewRawText = text
            lastReviewFocusRoom = focusRoomNumber

            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = false,
                    isRefiningOrAuditing = false,
                    activeProvider = startProv,
                    activeModelLabel = prefs.slotFor(startProv).effectiveModel,
                    lastUsedProvider = null,
                    lastUsedModel = "",
                    loadingLabel = "جاري تحليل الملاحظات وتنظيمها على الغرف...",
                    thinkingText = "",
                    stepLog = emptyList(),
                    outputChars = 0,
                    lastDurationSec = null,
                    canRetryLastRequest = true,
                    error = null,
                    technicalErrorLog = null,
                    extractionResult = null,
                    chatTurns = emptyList(),
                    lastApplySummary = null
                )
            }
            val result = aiRouter.analyzeClinicalText(
                prefs = prefs,
                rawText = text,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                activeCharts = activeFloorCharts.value,
                focusRoomNumber = focusRoomNumber,
                knownDoctors = doctors.value,
                cachedGeminiModels = _aiState.value.availableModels,
                preferredProviderOverride = preferredProviderOverride,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            extractionResult = outcome.data,
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            thinkingText = cur.thinkingText.ifBlank { outcome.thinkingSummary },
                            error = null,
                            technicalErrorLog = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            error = e.message ?: "تعذر تحليل النص",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    /**
     * 1-Tap 120% Adversarial Self-Audit ("راجع بدقة 120%"):
     * Keeps the Confirmation Box visible while re-auditing original photos/audio against the current draft!
     */
    fun reVerifyCurrentExtraction(currentDraft: AiExtractionResult) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val ar = prefs.appLanguage != "en"
            _aiState.update { cur ->
                cur.copy(
                    isLoading = true,
                    isRefiningOrAuditing = true,
                    loadingLabel = if (ar) "🔍 جاري المراجعة الذاتية بدقة 120%..." else "🔍 Running 120% Clinical Self-Audit...",
                    error = null
                )
            }
            val result = aiRouter.auditExtraction120(
                prefs = prefs,
                currentDraft = currentDraft,
                originalJpegPages = lastReviewJpegPages,
                originalAudioBytes = lastReviewAudioBytes,
                originalRawText = lastReviewRawText,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                activeCharts = activeFloorCharts.value,
                focusRoomNumber = lastReviewFocusRoom,
                knownDoctors = doctors.value,
                cachedGeminiModels = _aiState.value.availableModels,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    val auditNote = outcome.data.assistantReply?.takeIf { it.isNotBlank() }
                        ?: outcome.data.selfAudit?.verifiedSummaryAr?.takeIf { it.isNotBlank() }
                        ?: (if (ar) "تمت مراجعة كل الأرقام والأسماء والجرعات والتاسكات بدقة ✓" else "Completed 120% clinical audit ✓")
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isRefiningOrAuditing = false,
                            extractionResult = outcome.data,
                            chatTurns = cur.chatTurns + com.andalushospital.warddoctor.ai.AiChatTurn(isUser = false, text = "🔍 $auditNote"),
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            error = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                    showMessage(if (ar) "تمت المراجعة والتدقيق بدقة 120% ✓" else "120% Self-Audit complete ✓")
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isRefiningOrAuditing = false,
                            error = e.message ?: "تعذر إتمام المراجعة",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    /**
     * Post-Read Interactive Follow-Up Chat ("محادثة تعديل مباشر مع الموديل"):
     * Doctor chats freely to fix names, doses, handwriting, or generate WhatsApp consult messages live!
     */
    fun chatRefineCurrentExtraction(instruction: String, currentDraft: AiExtractionResult) {
        val cleanMsg = instruction.trim()
        if (cleanMsg.isBlank()) return
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val ar = prefs.appLanguage != "en"
            val updatedHistory = _aiState.value.chatTurns + com.andalushospital.warddoctor.ai.AiChatTurn(isUser = true, text = cleanMsg)
            _aiState.update { cur ->
                cur.copy(
                    isLoading = true,
                    isRefiningOrAuditing = true,
                    chatTurns = updatedHistory,
                    loadingLabel = if (ar) "💬 جاري تنفيذ تعديلك ومراجعة الورقة..." else "💬 Applying your refinement...",
                    error = null
                )
            }
            val result = aiRouter.refineExtractionWithChat(
                prefs = prefs,
                doctorInstruction = cleanMsg,
                chatHistory = updatedHistory,
                currentDraft = currentDraft,
                originalJpegPages = lastReviewJpegPages,
                originalAudioBytes = lastReviewAudioBytes,
                originalRawText = lastReviewRawText,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                activeCharts = activeFloorCharts.value,
                focusRoomNumber = lastReviewFocusRoom,
                knownDoctors = doctors.value,
                cachedGeminiModels = _aiState.value.availableModels,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    val reply = outcome.data.assistantReply?.takeIf { it.isNotBlank() }
                        ?: (if (ar) "تم تحديث البيانات حسب طلبك ✓" else "Updated draft per your instruction ✓")
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isRefiningOrAuditing = false,
                            extractionResult = outcome.data,
                            chatTurns = cur.chatTurns + com.andalushospital.warddoctor.ai.AiChatTurn(isUser = false, text = reply),
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            error = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            isRefiningOrAuditing = false,
                            error = e.message ?: "تعذر تنفيذ التعديل",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    fun applyVerifiedAiUpdates(verifiedUpdates: List<AiRoomUpdate>, sourceMode: String) {
        viewModelScope.launch {
            val sourceLabel = when (sourceMode) {
                "PAPER_SCAN" -> "AI Paper Scan"
                "VOICE_DICTATION", "VOICE_CONSULT" -> "AI Voice"
                else -> "AI Import"
            }
            val summary = aiApplier.applyVerifiedUpdates(
                updates = verifiedUpdates,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                sourceLabel = sourceLabel
            )
            lastReviewJpegPages = emptyList()
            lastReviewAudioBytes = null
            lastReviewRawText = ""
            _aiState.update {
                it.copy(
                    extractionResult = null,
                    chatTurns = emptyList(),
                    isRefiningOrAuditing = false,
                    lastApplySummary = summary,
                    error = null,
                    technicalErrorLog = null
                )
            }
            val extras = buildList {
                if (summary.vitalsAdded > 0) add("${summary.vitalsAdded} vitals")
                if (summary.medsAdded > 0) add("${summary.medsAdded} meds")
                if (summary.medsModifiedOrStopped > 0) add("${summary.medsModifiedOrStopped} med edits/stops")
                if (summary.ordersAdded > 0) add("${summary.ordersAdded} orders")
                if (summary.ordersUpdated > 0) add("${summary.ordersUpdated} order updates")
                if (summary.eventsAdded > 0) add("${summary.eventsAdded} events")
                if (summary.tasksAdded > 0) add("${summary.tasksAdded} tasks")
            }.joinToString(", ")
            showMessage("Applied to ${summary.roomsUpdated} room(s)${if (extras.isNotBlank()) ": $extras" else ""}")
        }
    }

    fun polishHandoverWithAi() {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val raw = buildCurrentSbarHandover()
            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = false,
                    activeProvider = prefs.effectiveActiveProvider,
                    activeModelLabel = prefs.activeSlot.effectiveModel,
                    loadingLabel = "جاري تحسين تنسيق تقرير التسليم SBAR...",
                    thinkingText = "",
                    stepLog = emptyList(),
                    error = null,
                    technicalErrorLog = null
                )
            }
            val result = aiRouter.polishSbarHandover(
                prefs = prefs,
                rawSbar = raw,
                cachedGeminiModels = _aiState.value.availableModels,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            polishedSbar = outcome.data,
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            error = e.message,
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    fun clearAiReview() {
        lastReviewJpegPages = emptyList()
        lastReviewAudioBytes = null
        lastReviewRawText = ""
        _aiState.update {
            it.copy(
                extractionResult = null,
                chatTurns = emptyList(),
                isRefiningOrAuditing = false,
                residentScheduleResult = null,
                error = null,
                technicalErrorLog = null
            )
        }
    }

    fun clearPolishedSbar() {
        _aiState.update { it.copy(polishedSbar = null) }
    }

    /** Test-only helper to preview live expandable thinking UI & organized confirmation box deterministically in screenshot QA. */
    internal fun previewAiThinkingStateForTest(state: AiUiState) {
        _aiState.value = state
    }

    fun toggleDoctorOnDuty(doctor: DoctorEntity) {
        viewModelScope.launch { repository.toggleDoctorOnDuty(doctor) }
    }

    fun scanDoctorsScheduleUris(
        uris: List<Uri>,
        defaultRole: com.andalushospital.warddoctor.data.model.DoctorRole = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT
    ) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            val label = if (defaultRole == com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT) {
                "جاري قراءة جدول الاستشاريين (صورة / PDF)..."
            } else {
                "جاري قراءة جدول النواب النبطشيين..."
            }
            _aiState.update {
                it.copy(
                    isLoading = true,
                    isTestingConnection = false,
                    activeProvider = prefs.effectiveActiveProvider,
                    activeModelLabel = prefs.activeSlot.effectiveModel,
                    loadingLabel = label,
                    thinkingText = "",
                    stepLog = listOf("📋 تحضير ${uris.size} ملف/صورة من الجدول..."),
                    outputChars = 0,
                    error = null,
                    technicalErrorLog = null,
                    residentScheduleResult = null
                )
            }
            val jpegList = withContext(Dispatchers.IO) {
                uris.flatMap { ImagePrepHelper.uriToJpegPages(getApplication(), it, maxEdgePx = 1600) }
            }
            if (jpegList.isEmpty()) {
                _aiState.update { it.copy(isLoading = false, error = "تعذر قراءة ملف أو صورة الجدول.") }
                return@launch
            }
            _aiState.update { cur ->
                cur.copy(stepLog = cur.stepLog + "📄 تم تجهيز ${jpegList.size} صفحة عالية الدقة للتحليل")
            }
            val result = aiRouter.scanDoctorsSchedule(
                prefs = prefs,
                jpegPages = jpegList,
                defaultRole = defaultRole.name,
                cachedGeminiModels = _aiState.value.availableModels,
                onProgress = ::handleStreamProgress
            )
            result.fold(
                onSuccess = { outcome ->
                    persistWorkingGeminiModelIfNeeded(outcome.usedProvider, outcome.usedModel, prefs)
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            residentScheduleResult = outcome.data,
                            lastDurationSec = outcome.durationSec,
                            lastUsedProvider = outcome.usedProvider,
                            lastUsedModel = outcome.usedModel,
                            error = null,
                            technicalErrorLog = null,
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                },
                onFailure = { e ->
                    _aiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            error = e.message ?: "تعذر قراءة الجدول",
                            technicalErrorLog = buildSafeDiagnosticLog(e, cur.activeProvider, cur.activeModelLabel, cur.stepLog),
                            quotaRefreshTick = cur.quotaRefreshTick + 1
                        )
                    }
                }
            )
        }
    }

    fun applyScannedDoctors(
        scanned: List<com.andalushospital.warddoctor.ai.AiScannedResident>,
        targetRole: com.andalushospital.warddoctor.data.model.DoctorRole,
        replaceExistingToday: Boolean
    ) {
        viewModelScope.launch {
            val prefs = sessionPrefs.value
            val ar = prefs.appLanguage != "en"
            val scanMeta = _aiState.value.residentScheduleResult
            val isMonthlyConsultantSchedule = targetRole == com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT &&
                (scanned.any { it.hasScheduleRule } || scanMeta?.isRecurringMonthlyOrWeekly == true)

            if (isMonthlyConsultantSchedule) {
                val periodLabel = scanMeta?.schedulePeriodLabel?.ifBlank { scanMeta.shiftDateDetected }.orEmpty()
                val existing = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.loadSchedule(getApplication())
                val merged = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.mergeSchedules(
                    existing = existing,
                    incomingEntries = scanned,
                    periodLabel = periodLabel,
                    replaceMatchingSpecialtiesOnly = true
                )
                com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.saveSchedule(getApplication(), merged)
                _savedConsultantSchedule.value = merged
                val activatedCount = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.syncTodaysConsultantsToRepository(
                    context = getApplication(),
                    repository = repository,
                    ar = ar
                )
                _aiState.update { it.copy(residentScheduleResult = null, error = null) }
                showMessage(
                    if (ar) "تم حفظ جدول الاستشاريين الشهري (${merged.distinctSpecialtiesCount} تخصص) وتفعيل $activatedCount استشاري لليوم تلقائياً ✓"
                    else "Saved Monthly Consultant Schedule (${merged.distinctSpecialtiesCount} specialties) & activated $activatedCount on-call today ✓"
                )
                return@launch
            }

            val entities = scanned.filter { it.name.isNotBlank() }.map { r ->
                val spec = com.andalushospital.warddoctor.data.model.Specialty.fromFlexible(r.specialty)
                val customSpec = if (spec == com.andalushospital.warddoctor.data.model.Specialty.OTHER && r.specialty.isNotBlank()) r.specialty.trim() else ""
                val role = runCatching {
                    com.andalushospital.warddoctor.data.model.DoctorRole.valueOf(r.role.uppercase())
                }.getOrDefault(targetRole)
                DoctorEntity(
                    name = r.name.trim(),
                    role = role,
                    specialty = spec,
                    customSpecialtyLabel = customSpec,
                    phone = r.phone.trim(),
                    notes = r.notes.trim(),
                    isOnDutyToday = true,
                    isDemo = false
                )
            }
            repository.applyOnDutyDoctors(entities, targetRole, replaceExistingToday)
            _aiState.value = _aiState.value.copy(residentScheduleResult = null, error = null)
            val roleWord = if (targetRole == com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT) {
                if (ar) "الاستشاريين" else "Consultants"
            } else {
                if (ar) "النواب" else "Residents"
            }
            showMessage(
                if (ar) "تم تحديث جدول $roleWord اليوم (${entities.size} طبيب) ✓"
                else "Updated today's On-Call $roleWord (${entities.size} added) ✓"
            )
        }
    }

    fun syncTodaysConsultantsNow() {
        viewModelScope.launch {
            val ar = sessionPrefs.value.appLanguage != "en"
            val count = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.syncTodaysConsultantsToRepository(
                context = getApplication(),
                repository = repository,
                ar = ar
            )
            showMessage(
                if (ar) "تم تحديث استشاريي اليوم من الجدول الشهري ($count استشاري) ✓"
                else "Synced today's consultants from monthly schedule ($count active) ✓"
            )
        }
    }

    fun clearMonthlyConsultantSchedule() {
        viewModelScope.launch {
            com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.clearSchedule(getApplication())
            _savedConsultantSchedule.value = com.andalushospital.warddoctor.domain.SavedConsultantSchedule()
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(if (ar) "تم مسح جدول الاستشاريين الشهري المحفوظ" else "Cleared stored monthly consultant schedule")
        }
    }
}
