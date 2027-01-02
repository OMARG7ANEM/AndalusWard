package com.andalushospital.warddoctor.data.repo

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
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.FloorStats
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.News2Calculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

sealed class DispatchedOrderDraft {
    data class DrugSheet(
        val drugName: String,
        val dose: String,
        val route: String,
        val frequency: String,
        val indication: String = ""
    ) : DispatchedOrderDraft()

    data class OnceSheet(
        val drugName: String,
        val dose: String,
        val route: String,
        val indication: String = ""
    ) : DispatchedOrderDraft()

    data class ClinicalRequest(
        val category: OrderCategory,
        val title: String,
        val details: String = "",
        val urgency: OrderUrgency = OrderUrgency.ROUTINE
    ) : DispatchedOrderDraft()

    data class MonitoringTask(
        val title: String,
        val details: String = "",
        val category: TaskCategory = TaskCategory.VITALS_FOLLOWUP,
        val dueInMinutes: Int? = 60,
        val isUrgent: Boolean = false
    ) : DispatchedOrderDraft()
}

class WardRepository(private val db: AndalusDatabase) {

    private val floorDao = db.floorConfigDao()
    private val customOptionDao = db.customOptionDao()
    private val patientDao = db.patientDao()
    private val vitalDao = db.vitalSignDao()
    private val medDao = db.medicationDao()
    private val orderDao = db.clinicalOrderDao()
    private val eventDao = db.clinicalEventDao()
    private val taskDao = db.wardTaskDao()
    private val doctorDao = db.doctorDao()
    private val shiftDao = db.shiftLogDao()

    fun observeFloors(): Flow<List<FloorConfigEntity>> =
        floorDao.observeAllFloors().map { list ->
            list.ifEmpty { HospitalTopology.defaultAlAndalusFloors() }
        }

    fun observeCustomOptions(): Flow<List<CustomOptionEntity>> =
        customOptionDao.observeAllOptions()

    fun observeAllActiveCharts(): Flow<List<PatientFullChart>> = combine(
        patientDao.observeAllActivePatients(),
        vitalDao.observeAllVitals(),
        medDao.observeAllMedications(),
        orderDao.observeAllOrders(),
        eventDao.observeAllEvents(),
        taskDao.observeAllTasks()
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val patients = array[0] as List<PatientEntity>
        @Suppress("UNCHECKED_CAST")
        val vitals = (array[1] as List<VitalSignEntity>).groupBy { it.patientId }
        @Suppress("UNCHECKED_CAST")
        val meds = (array[2] as List<MedicationEntity>).groupBy { it.patientId }
        @Suppress("UNCHECKED_CAST")
        val orders = (array[3] as List<ClinicalOrderEntity>).groupBy { it.patientId }
        @Suppress("UNCHECKED_CAST")
        val events = (array[4] as List<ClinicalEventEntity>).groupBy { it.patientId }
        @Suppress("UNCHECKED_CAST")
        val tasks = (array[5] as List<WardTaskEntity>).filter { it.patientId != null }.groupBy { it.patientId!! }

        patients.map { p ->
            PatientFullChart(
                patient = p,
                vitals = vitals[p.id].orEmpty(),
                medications = meds[p.id].orEmpty(),
                orders = orders[p.id].orEmpty(),
                events = events[p.id].orEmpty(),
                tasks = tasks[p.id].orEmpty()
            )
        }
    }

    fun observeFloorStats(): Flow<Map<Int, FloorStats>> =
        combine(observeFloors(), observeAllActiveCharts(), taskDao.observeAllTasks()) { floors, allCharts, allTasks ->
            floors.associate { floor ->
                val floorCharts = allCharts.filter { it.patient.floorNumber == floor.floorNumber }
                val floorTasks = allTasks.filter { it.floorNumber == floor.floorNumber && !it.isCompleted }
                floor.floorNumber to FloorStats(
                    floor = floor,
                    occupiedCount = floorCharts.size,
                    criticalCount = floorCharts.count { it.patient.acuity.sortPriority == 0 },
                    watchCount = floorCharts.count { it.patient.acuity.sortPriority == 1 },
                    orAndPostOpCount = floorCharts.count {
                        it.patient.careStatus in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP)
                    },
                    pendingOrdersCount = floorCharts.sumOf { it.pendingOrders.size },
                    openTasksCount = floorTasks.size,
                    unchartedPaperCount = floorCharts.sumOf { it.totalUnchartedPaperItems }
                )
            }
        }

    fun observePatientChart(patientId: Long): Flow<PatientFullChart?> = combine(
        patientDao.observePatient(patientId),
        vitalDao.observeVitalsForPatient(patientId),
        medDao.observeMedicationsForPatient(patientId),
        orderDao.observeOrdersForPatient(patientId),
        eventDao.observeEventsForPatient(patientId),
        taskDao.observeTasksForPatient(patientId)
    ) { array ->
        val patient = array[0] as? PatientEntity ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        PatientFullChart(
            patient = patient,
            vitals = array[1] as List<VitalSignEntity>,
            medications = array[2] as List<MedicationEntity>,
            orders = array[3] as List<ClinicalOrderEntity>,
            events = array[4] as List<ClinicalEventEntity>,
            tasks = array[5] as List<WardTaskEntity>
        )
    }

    fun observeTasksForFloor(floorNumber: Int): Flow<List<WardTaskEntity>> =
        taskDao.observeTasksByFloor(floorNumber)

    fun observeAllTasks(): Flow<List<WardTaskEntity>> = taskDao.observeAllTasks()

    fun observeDoctors(): Flow<List<DoctorEntity>> = doctorDao.observeAllDoctors()

    fun observeShiftLogs(): Flow<List<ShiftLogEntity>> = shiftDao.observeRecentShifts()

    fun observeDischargedPatients(): Flow<List<PatientEntity>> = patientDao.observeDischargedPatients()

    suspend fun getFloorsSync(): List<FloorConfigEntity> {
        ensureDefaultFloors()
        return floorDao.getAllFloorsSync()
    }

    suspend fun getActivePatientsOnFloorSync(floorNumber: Int): List<PatientEntity> =
        patientDao.getActivePatientsByFloorSync(floorNumber)

    suspend fun getActivePatientInRoom(roomNumber: Int): PatientEntity? =
        patientDao.getActivePatientInRoom(roomNumber)

    suspend fun getPatientMedicationsSync(patientId: Long): List<MedicationEntity> =
        medDao.getMedicationsForPatientSync(patientId)

    suspend fun getPatientOrdersSync(patientId: Long): List<ClinicalOrderEntity> =
        orderDao.getOrdersForPatientSync(patientId)

    suspend fun getPatientTasksSync(patientId: Long): List<WardTaskEntity> =
        taskDao.getTasksForPatientSync(patientId)

    // ==================== Floors & Custom Options ====================

    suspend fun ensureDefaultFloors() {
        if (floorDao.countFloors() == 0) {
            floorDao.upsertAll(HospitalTopology.defaultAlAndalusFloors())
        }
    }

    suspend fun upsertFloor(floor: FloorConfigEntity) {
        floorDao.upsert(floor)
    }

    suspend fun deleteFloor(floor: FloorConfigEntity) {
        floorDao.delete(floor)
        if (floorDao.countFloors() == 0) {
            floorDao.upsertAll(HospitalTopology.defaultAlAndalusFloors())
        }
    }

    suspend fun resetFloorsToAlAndalus() {
        floorDao.deleteAll()
        floorDao.upsertAll(HospitalTopology.defaultAlAndalusFloors())
    }

    suspend fun addCustomOption(type: CustomOptionType, label: String, secondaryValue: String = "") {
        val clean = label.trim()
        if (clean.isEmpty()) return
        customOptionDao.insert(
            CustomOptionEntity(
                optionType = type,
                label = clean,
                secondaryValue = secondaryValue.trim()
            )
        )
    }

    suspend fun deleteCustomOption(option: CustomOptionEntity) {
        customOptionDao.delete(option)
    }

    // ==================== Patient Lifecycle ====================

    suspend fun admitPatient(patient: PatientEntity): Long {
        val now = System.currentTimeMillis()
        val id = patientDao.insert(patient.copy(admittedAt = now, updatedAt = now, isActive = true))
        eventDao.insert(
            ClinicalEventEntity(
                patientId = id,
                eventType = EventType.HANDOVER_NOTE,
                severity = EventSeverity.INFO,
                title = "Admitted to Room ${patient.roomNumber}",
                details = buildString {
                    append(patient.customSpecialtyLabel.ifBlank { patient.specialty.label })
                    if (patient.isPostIcu) append(" • Post-ICU Transfer")
                    if (patient.primaryDiagnosis.isNotBlank()) append(" — Dx: ${patient.primaryDiagnosis}")
                    if (patient.attendingDoctorName.isNotBlank()) append(" • Under ${patient.attendingDoctorName}")
                },
                createdAt = now
            )
        )
        return id
    }

    suspend fun updatePatient(patient: PatientEntity) {
        patientDao.update(patient.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun dischargePatient(patient: PatientEntity) {
        val now = System.currentTimeMillis()
        patientDao.update(
            patient.copy(
                isActive = false,
                careStatus = CareStatus.DISCHARGED,
                dischargedAt = now,
                updatedAt = now
            )
        )
        eventDao.insert(
            ClinicalEventEntity(
                patientId = patient.id,
                eventType = EventType.HANDOVER_NOTE,
                severity = EventSeverity.INFO,
                title = "Patient Discharged from Room ${patient.roomNumber}",
                details = "Room cleared and archived.",
                createdAt = now
            )
        )
    }

    suspend fun transferPatientToRoom(patient: PatientEntity, targetRoom: Int): Boolean {
        val floors = getFloorsSync()
        val targetFloor = HospitalTopology.floorForRoom(targetRoom, floors) ?: return false
        val existing = patientDao.getActivePatientInRoom(targetRoom)
        if (existing != null && existing.id != patient.id) return false
        val oldRoom = patient.roomNumber
        patientDao.update(
            patient.copy(
                floorNumber = targetFloor.floorNumber,
                roomNumber = targetRoom,
                updatedAt = System.currentTimeMillis()
            )
        )
        eventDao.insert(
            ClinicalEventEntity(
                patientId = patient.id,
                eventType = EventType.HANDOVER_NOTE,
                severity = EventSeverity.INFO,
                title = "Transferred: Room $oldRoom → Room $targetRoom",
                details = "Moved to ${targetFloor.title}, Room $targetRoom."
            )
        )
        return true
    }

    // ==================== Vitals, Meds, Orders, Events, Tasks ====================

    suspend fun recordVitalSign(vital: VitalSignEntity): Long {
        val assessment = News2Calculator.evaluate(vital)
        val enriched = vital.copy(news2Score = assessment.totalScore)
        val id = vitalDao.insert(enriched)
        val patient = patientDao.getPatientById(vital.patientId)
        if (patient != null) {
            patientDao.update(
                patient.copy(
                    vitalsChartUpdated = vital.isPaperCharted || patient.vitalsChartUpdated,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return id
    }

    suspend fun updateVitalSign(vital: VitalSignEntity) {
        val assessment = News2Calculator.evaluate(vital)
        val enriched = vital.copy(news2Score = assessment.totalScore)
        vitalDao.update(enriched)
        patientDao.getPatientById(vital.patientId)?.let { patient ->
            patientDao.update(
                patient.copy(
                    vitalsChartUpdated = vital.isPaperCharted || patient.vitalsChartUpdated,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleVitalPaperCharted(vital: VitalSignEntity) {
        vitalDao.update(vital.copy(isPaperCharted = !vital.isPaperCharted))
    }

    suspend fun deleteVitalSign(vital: VitalSignEntity) = vitalDao.delete(vital)

    suspend fun addMedication(med: MedicationEntity): Long = medDao.insert(med)

    suspend fun updateMedication(med: MedicationEntity) = medDao.update(med)

    suspend fun toggleMedicationPaperCharted(med: MedicationEntity) {
        medDao.update(med.copy(isWrittenOnPaperSheet = !med.isWrittenOnPaperSheet))
    }

    suspend fun toggleMedicationAdministered(med: MedicationEntity) {
        medDao.update(med.copy(isAdministered = !med.isAdministered))
    }

    suspend fun toggleMedicationActive(med: MedicationEntity) {
        val nextActive = !med.isActive
        medDao.update(
            med.copy(
                isActive = nextActive,
                stoppedAt = if (nextActive) null else System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMedication(med: MedicationEntity) = medDao.delete(med)

    suspend fun addClinicalOrder(order: ClinicalOrderEntity): Long = orderDao.insert(order)

    suspend fun updateClinicalOrder(order: ClinicalOrderEntity) {
        orderDao.update(order.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleOrderPaperWritten(order: ClinicalOrderEntity) {
        val nextWritten = !order.isWrittenOnPaperForm
        val nextStatus = if (nextWritten && order.status == OrderStatus.ORDERED) {
            OrderStatus.FORM_WRITTEN
        } else {
            order.status
        }
        orderDao.update(
            order.copy(
                isWrittenOnPaperForm = nextWritten,
                status = nextStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteClinicalOrder(order: ClinicalOrderEntity) = orderDao.delete(order)

    suspend fun logClinicalEvent(event: ClinicalEventEntity): Long = eventDao.insert(event)

    suspend fun updateClinicalEvent(event: ClinicalEventEntity) = eventDao.update(event)

    suspend fun deleteClinicalEvent(event: ClinicalEventEntity) = eventDao.delete(event)

    suspend fun logDoctorCallWithOrders(
        patient: PatientEntity,
        eventType: EventType,
        severity: EventSeverity,
        title: String,
        details: String,
        contactedPerson: String,
        contactMode: String,
        doctorResponse: String,
        dispatchedOrders: List<DispatchedOrderDraft>
    ) {
        val now = System.currentTimeMillis()
        val ordersSummary = if (dispatchedOrders.isNotEmpty()) {
            val labels = dispatchedOrders.map {
                when (it) {
                    is DispatchedOrderDraft.DrugSheet -> "Drug Sheet: ${it.drugName} ${it.dose} ${it.route} ${it.frequency}"
                    is DispatchedOrderDraft.OnceSheet -> "Once: ${it.drugName} ${it.dose} ${it.route}"
                    is DispatchedOrderDraft.ClinicalRequest -> "${it.category.shortLabel}: ${it.title}"
                    is DispatchedOrderDraft.MonitoringTask -> "Follow-up: ${it.title}"
                }
            }
            "\nDispatched orders:\n• " + labels.joinToString("\n• ")
        } else ""

        eventDao.insert(
            ClinicalEventEntity(
                patientId = patient.id,
                eventType = eventType,
                severity = severity,
                title = title,
                details = details,
                contactedPerson = contactedPerson,
                contactMode = contactMode,
                doctorResponse = (doctorResponse + ordersSummary).trim(),
                createdAt = now
            )
        )

        val sourceLabel = if (eventType == EventType.DOCTOR_VISIT) "Doctor Round" else "Doctor Call"
        for (draft in dispatchedOrders) {
            when (draft) {
                is DispatchedOrderDraft.DrugSheet -> medDao.insert(
                    MedicationEntity(
                        patientId = patient.id,
                        sheetType = MedicationSheetType.DRUG_SHEET,
                        drugName = draft.drugName,
                        dose = draft.dose,
                        route = draft.route,
                        frequency = draft.frequency,
                        indication = draft.indication,
                        orderedBy = contactedPerson,
                        sourceLabel = sourceLabel,
                        isWrittenOnPaperSheet = false,
                        createdAt = now
                    )
                )
                is DispatchedOrderDraft.OnceSheet -> medDao.insert(
                    MedicationEntity(
                        patientId = patient.id,
                        sheetType = MedicationSheetType.ONCE_SHEET,
                        drugName = draft.drugName,
                        dose = draft.dose,
                        route = draft.route,
                        frequency = "ONCE",
                        indication = draft.indication,
                        orderedBy = contactedPerson,
                        sourceLabel = sourceLabel,
                        isWrittenOnPaperSheet = false,
                        createdAt = now
                    )
                )
                is DispatchedOrderDraft.ClinicalRequest -> orderDao.insert(
                    ClinicalOrderEntity(
                        patientId = patient.id,
                        category = draft.category,
                        title = draft.title,
                        details = draft.details,
                        urgency = draft.urgency,
                        status = OrderStatus.ORDERED,
                        orderedBy = contactedPerson,
                        isWrittenOnPaperForm = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                is DispatchedOrderDraft.MonitoringTask -> taskDao.insert(
                    WardTaskEntity(
                        patientId = patient.id,
                        floorNumber = patient.floorNumber,
                        roomNumber = patient.roomNumber,
                        title = draft.title,
                        details = draft.details,
                        category = draft.category,
                        isUrgent = draft.isUrgent,
                        dueAt = draft.dueInMinutes?.let { now + it * 60_000L },
                        createdAt = now
                    )
                )
            }
        }
        patientDao.update(patient.copy(updatedAt = now))
    }

    suspend fun addTask(task: WardTaskEntity): Long = taskDao.insert(task)

    suspend fun updateTask(task: WardTaskEntity) = taskDao.update(task)

    suspend fun toggleTaskCompleted(task: WardTaskEntity) {
        val next = !task.isCompleted
        taskDao.update(
            task.copy(
                isCompleted = next,
                completedAt = if (next) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun snoozeTask(task: WardTaskEntity, addMinutes: Int) {
        val base = maxOf(task.dueAt ?: System.currentTimeMillis(), System.currentTimeMillis())
        taskDao.update(task.copy(dueAt = base + addMinutes * 60_000L))
    }

    suspend fun deleteTask(task: WardTaskEntity) = taskDao.delete(task)

    suspend fun clearCompletedTasks(floorNumber: Int) = taskDao.clearCompletedTasks(floorNumber)

    suspend fun saveDoctor(doctor: DoctorEntity): Long = doctorDao.insert(doctor)

    suspend fun toggleDoctorOnDuty(doctor: DoctorEntity) {
        doctorDao.update(doctor.copy(isOnDutyToday = !doctor.isOnDutyToday))
    }

    suspend fun applyOnDutyDoctors(
        scanned: List<DoctorEntity>,
        targetRole: com.andalushospital.warddoctor.data.model.DoctorRole,
        replaceExistingToday: Boolean
    ) {
        if (replaceExistingToday) {
            doctorDao.clearRoleOnDutyFlags(targetRole)
        }
        val existing = doctorDao.getAllDoctorsSync()
        for (doc in scanned) {
            val match = existing.firstOrNull {
                it.name.equals(doc.name, ignoreCase = true) && it.role == doc.role
            }
            if (match != null) {
                doctorDao.update(
                    match.copy(
                        specialty = doc.specialty,
                        customSpecialtyLabel = doc.customSpecialtyLabel.ifBlank { match.customSpecialtyLabel },
                        phone = doc.phone.ifBlank { match.phone },
                        notes = doc.notes.ifBlank { match.notes },
                        isOnDutyToday = true
                    )
                )
            } else {
                doctorDao.insert(doc.copy(isOnDutyToday = true, isDemo = false))
            }
        }
    }

    suspend fun deleteDoctor(doctor: DoctorEntity) = doctorDao.delete(doctor)

    suspend fun logShiftStart(
        floorNumber: Int,
        shiftType: ShiftType,
        shiftLabel: String,
        dateLabel: String,
        doctorName: String
    ) {
        shiftDao.insert(
            ShiftLogEntity(
                floorNumber = floorNumber,
                shiftType = shiftType,
                shiftTypeLabel = shiftLabel,
                shiftDateLabel = dateLabel,
                doctorName = doctorName
            )
        )
    }

    suspend fun seedDemoIfEmpty(): Boolean {
        ensureDefaultFloors()
        if (patientDao.countAllPatients() > 0) return false
        DemoDataSeeder.seed(db)
        return true
    }

    suspend fun clearDemoData() {
        patientDao.deleteDemoPatients()
        doctorDao.deleteDemoDoctors()
    }

    suspend fun resetDemoData() {
        ensureDefaultFloors()
        patientDao.deleteDemoPatients()
        doctorDao.deleteDemoDoctors()
        DemoDataSeeder.seed(db)
    }
}
