package com.andalushospital.warddoctor.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andalushospital.warddoctor.ai.AiApplySummary
import com.andalushospital.warddoctor.ai.AiClinicalApplier
import com.andalushospital.warddoctor.ai.AiExtractionResult
import com.andalushospital.warddoctor.ai.AiRoomUpdate
import com.andalushospital.warddoctor.ai.GeminiClinicalService
import com.andalushospital.warddoctor.ai.ImagePrepHelper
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AiUiState(
    val isLoading: Boolean = false,
    val loadingLabel: String = "",
    val error: String? = null,
    val extractionResult: AiExtractionResult? = null,
    val residentScheduleResult: com.andalushospital.warddoctor.ai.AiResidentScheduleResult? = null,
    val lastApplySummary: AiApplySummary? = null,
    val testResult: String? = null,
    val availableModels: List<String> = emptyList(),
    val polishedSbar: String? = null
)

class WardViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AndalusDatabase.getInstance(application)
    val repository = WardRepository(db)
    val preferences = WardPreferences(application)
    private val geminiService = GeminiClinicalService()
    private val aiApplier = AiClinicalApplier(repository)
    private var activeAiJob: Job? = null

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

    private val _aiState = MutableStateFlow(AiUiState())
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultFloors()
            val prefs = preferences.sessionFlow.first()
            if (!prefs.hasSeededDemo) {
                repository.seedDemoIfEmpty()
                preferences.markDemoSeeded()
            }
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
            val ar = sessionPrefs.value.appLanguage != "en"
            showMessage(
                if (ar) "تم تحديث فترة قياس العلامات: كل $clamped ساعة"
                else "Vitals round interval set to every ${clamped}h"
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

    fun saveGeminiConfig(apiKey: String, model: String) {
        viewModelScope.launch {
            preferences.setGeminiConfig(apiKey, model)
            showMessage("AI settings saved")
        }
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

    fun updatePatient(patient: PatientEntity) {
        viewModelScope.launch { repository.updatePatient(patient) }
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
            if (showToast) showMessage("Vitals recorded")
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

    fun toggleMedicationPaper(med: MedicationEntity) {
        viewModelScope.launch { repository.toggleMedicationPaperCharted(med) }
    }

    fun toggleMedicationAdministered(med: MedicationEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val next = !med.isAdministered
            repository.addMedication(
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
        viewModelScope.launch { repository.updateClinicalOrder(order) }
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
            repository.addTask(task)
            showMessage("Follow-up reminder added")
        }
    }

    fun toggleTask(task: WardTaskEntity) {
        viewModelScope.launch { repository.toggleTaskCompleted(task) }
    }

    fun snoozeTask(task: WardTaskEntity, minutes: Int) {
        viewModelScope.launch {
            repository.snoozeTask(task, minutes)
            showMessage("Snoozed +${minutes}m")
        }
    }

    fun deleteTask(task: WardTaskEntity) {
        viewModelScope.launch { repository.deleteTask(task) }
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
        _aiState.value = _aiState.value.copy(
            isLoading = false,
            loadingLabel = ""
        )
    }

    fun fetchAvailableGeminiModels(apiKey: String) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = _aiState.value.copy(
                isLoading = true,
                loadingLabel = "Fetching models enabled on your key...",
                error = null
            )
            val result = geminiService.listAvailableModels(apiKey)
            result.fold(
                onSuccess = { models ->
                    _aiState.value = _aiState.value.copy(
                        isLoading = false,
                        availableModels = models,
                        testResult = if (models.isNotEmpty()) "Found ${models.size} Gemini model(s) on your key" else null,
                        error = if (models.isEmpty()) "No generateContent Gemini models returned." else null
                    )
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "Could not fetch models")
                }
            )
        }
    }

    fun testGeminiConnection(apiKey: String, model: String) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = _aiState.value.copy(isLoading = true, loadingLabel = "Testing Gemini API...", error = null, testResult = null)
            val result = geminiService.testConnection(apiKey, model)
            result.fold(
                onSuccess = { msg ->
                    val slowHint = if ("hydrogen" in model.lowercase() || "pro" in model.lowercase()) {
                        " (Note: Flash is much faster for Paper Scan)"
                    } else ""
                    _aiState.value = _aiState.value.copy(isLoading = false, testResult = "$msg$slowHint", error = null)
                },
                onFailure = { e ->
                    val errText = e.message.orEmpty()
                    val isAuthOrOffline = errText.contains("(401)") ||
                        errText.contains("(403)") ||
                        errText.contains("Unable to resolve host", ignoreCase = true) ||
                        errText.contains("Failed to connect", ignoreCase = true)
                    if (!isAuthOrOffline) {
                        _aiState.value = _aiState.value.copy(loadingLabel = "Testing fast Flash model...")
                        val modelsRes = geminiService.listAvailableModels(apiKey)
                        val discovered = modelsRes.getOrNull().orEmpty()
                        val best = GeminiClinicalService.pickFastFallbackModel(discovered, model)
                        if (best != null) {
                            val retry = geminiService.testConnection(apiKey, best)
                            retry.fold(
                                onSuccess = { okMsg ->
                                    preferences.setGeminiConfig(apiKey, best)
                                    _aiState.value = _aiState.value.copy(
                                        isLoading = false,
                                        availableModels = discovered,
                                        testResult = "Auto-switched to fast $best • $okMsg",
                                        error = null
                                    )
                                    return@launch
                                },
                                onFailure = { /* fall through to show error */ }
                            )
                        }
                        _aiState.value = _aiState.value.copy(
                            isLoading = false,
                            availableModels = discovered,
                            error = e.message ?: "Connection failed",
                            testResult = null
                        )
                    } else {
                        _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "Connection failed", testResult = null)
                    }
                }
            )
        }
    }

    fun scanHandwrittenSheetUris(
        uris: List<Uri>,
        focusRoomNumber: Int? = null,
        doctorNote: String = ""
    ) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            _aiState.value = _aiState.value.copy(
                isLoading = true,
                loadingLabel = "Reading ${uris.size} handwritten sheet page(s) with precision OCR...",
                error = null,
                extractionResult = null,
                lastApplySummary = null
            )
            val jpegList = withContext(Dispatchers.IO) {
                uris.mapNotNull { ImagePrepHelper.uriToHighClarityJpeg(getApplication(), it) }
            }
            if (jpegList.isEmpty()) {
                _aiState.value = _aiState.value.copy(isLoading = false, error = "Could not load selected image(s).")
                return@launch
            }
            val floor = activeFloor.value
            val allFloors = floors.value
            val activeCharts = activeFloorCharts.value
            var fallbackUsed: String? = null

            val result = geminiService.analyzeHandwrittenSheets(
                apiKey = prefs.geminiApiKey,
                model = prefs.geminiModel,
                jpegPages = jpegList,
                activeFloor = floor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber,
                doctorContextNote = doctorNote,
                availableModels = _aiState.value.availableModels,
                onFallbackModel = { fast ->
                    fallbackUsed = fast
                    _aiState.value = _aiState.value.copy(
                        loadingLabel = "Primary model was slow — retrying quickly with $fast..."
                    )
                }
            )
            result.fold(
                onSuccess = { extracted ->
                    fallbackUsed?.let { fast -> preferences.setGeminiConfig(prefs.geminiApiKey, fast) }
                    _aiState.value = _aiState.value.copy(isLoading = false, extractionResult = extracted, error = null)
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "OCR analysis failed")
                }
            )
        }
    }

    fun processVoiceDictation(audioBytes: ByteArray, focusRoomNumber: Int? = null) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            _aiState.value = _aiState.value.copy(
                isLoading = true,
                loadingLabel = "Transcribing Arabic/English voice note & extracting clinical orders...",
                error = null,
                extractionResult = null,
                lastApplySummary = null
            )
            val floor = activeFloor.value
            val allFloors = floors.value
            val activeCharts = activeFloorCharts.value

            val result = geminiService.analyzeVoiceDictation(
                apiKey = prefs.geminiApiKey,
                model = prefs.geminiModel,
                audioBytes = audioBytes,
                mimeType = "audio/mp4",
                activeFloor = floor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber,
                availableModels = _aiState.value.availableModels,
                onFallbackModel = { fast ->
                    _aiState.value = _aiState.value.copy(loadingLabel = "Switching to fast $fast...")
                }
            )
            result.fold(
                onSuccess = { extracted ->
                    _aiState.value = _aiState.value.copy(isLoading = false, extractionResult = extracted, error = null)
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "Voice processing failed")
                }
            )
        }
    }

    fun processClinicalTextNote(text: String, focusRoomNumber: Int? = null) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val prefs = sessionPrefs.value
            _aiState.value = _aiState.value.copy(
                isLoading = true,
                loadingLabel = "Parsing clinical handover text into structured room charts...",
                error = null,
                extractionResult = null,
                lastApplySummary = null
            )
            val floor = activeFloor.value
            val allFloors = floors.value
            val activeCharts = activeFloorCharts.value

            val result = geminiService.analyzeClinicalText(
                apiKey = prefs.geminiApiKey,
                model = prefs.geminiModel,
                rawText = text,
                activeFloor = floor,
                allFloors = allFloors,
                activeCharts = activeCharts,
                focusRoomNumber = focusRoomNumber,
                availableModels = _aiState.value.availableModels,
                onFallbackModel = { fast ->
                    _aiState.value = _aiState.value.copy(loadingLabel = "Switching to fast $fast...")
                }
            )
            result.fold(
                onSuccess = { extracted ->
                    _aiState.value = _aiState.value.copy(isLoading = false, extractionResult = extracted, error = null)
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "Text parsing failed")
                }
            )
        }
    }

    fun applyVerifiedAiUpdates(verifiedUpdates: List<AiRoomUpdate>, sourceMode: String) {
        viewModelScope.launch {
            val sourceLabel = when (sourceMode) {
                "PAPER_SCAN" -> "AI Paper Scan"
                "VOICE_DICTATION" -> "AI Voice"
                else -> "AI Import"
            }
            val summary = aiApplier.applyVerifiedUpdates(
                updates = verifiedUpdates,
                activeFloor = activeFloor.value,
                allFloors = floors.value,
                sourceLabel = sourceLabel
            )
            _aiState.value = _aiState.value.copy(
                extractionResult = null,
                lastApplySummary = summary,
                error = null
            )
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
            _aiState.value = _aiState.value.copy(isLoading = true, loadingLabel = "Polishing SBAR handover...", error = null)
            val result = geminiService.polishSbarHandover(prefs.geminiApiKey, prefs.geminiModel, raw)
            result.fold(
                onSuccess = { polished ->
                    _aiState.value = _aiState.value.copy(isLoading = false, polishedSbar = polished)
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message)
                }
            )
        }
    }

    fun clearAiReview() {
        _aiState.value = _aiState.value.copy(extractionResult = null, residentScheduleResult = null, error = null)
    }

    fun clearPolishedSbar() {
        _aiState.value = _aiState.value.copy(polishedSbar = null)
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
                "Reading today's On-Call Consultants schedule..."
            } else {
                "Reading today's On-Call Residents schedule..."
            }
            _aiState.value = _aiState.value.copy(
                isLoading = true,
                loadingLabel = label,
                error = null,
                residentScheduleResult = null
            )
            val jpegList = withContext(Dispatchers.IO) {
                uris.mapNotNull { ImagePrepHelper.uriToHighClarityJpeg(getApplication(), it) }
            }
            if (jpegList.isEmpty()) {
                _aiState.value = _aiState.value.copy(isLoading = false, error = "Could not load selected photo.")
                return@launch
            }
            val result = geminiService.scanDoctorsSchedule(
                apiKey = prefs.geminiApiKey,
                model = prefs.geminiModel,
                jpegPages = jpegList,
                defaultRole = defaultRole.name,
                availableModels = _aiState.value.availableModels,
                onFallbackModel = { fast ->
                    _aiState.value = _aiState.value.copy(loadingLabel = "Switching to fast $fast...")
                }
            )
            result.fold(
                onSuccess = { parsed ->
                    _aiState.value = _aiState.value.copy(isLoading = false, residentScheduleResult = parsed, error = null)
                },
                onFailure = { e ->
                    _aiState.value = _aiState.value.copy(isLoading = false, error = e.message ?: "Schedule scan failed")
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
            val roleWord = if (targetRole == com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT) "Consultants" else "Residents"
            showMessage("Updated today's On-Call $roleWord (${entities.size} added)")
        }
    }
}
