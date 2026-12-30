package com.andalushospital.warddoctor.ai

import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.AvpuStatus
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.OxygenSupport
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.data.repo.WardRepository
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils

data class AiApplySummary(
    val roomsUpdated: Int,
    val newPatientsAdmitted: Int,
    val vitalsAdded: Int,
    val medsAdded: Int,
    val medsModifiedOrStopped: Int,
    val ordersAdded: Int,
    val ordersUpdated: Int,
    val eventsAdded: Int,
    val tasksAdded: Int
)

/**
 * Commits ONLY physician-verified AI extractions into Room DB cleanly,
 * supporting BOTH adding new clinical entries AND safe edits/stops/result updates
 * on existing patient records.
 */
class AiClinicalApplier(private val repository: WardRepository) {

    suspend fun applyVerifiedUpdates(
        updates: List<AiRoomUpdate>,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        sourceLabel: String
    ): AiApplySummary {
        val now = System.currentTimeMillis()
        var roomsUpdated = 0
        var newPatientsAdmitted = 0
        var vitalsAdded = 0
        var medsAdded = 0
        var medsModifiedOrStopped = 0
        var ordersAdded = 0
        var ordersUpdated = 0
        var eventsAdded = 0
        var tasksAdded = 0

        for (u in updates) {
            val roomNum = u.roomNumber ?: continue
            val targetFloor = HospitalTopology.floorForRoom(roomNum, allFloors) ?: activeFloor
            val existing = repository.getActivePatientInRoom(roomNum)

            val parsedAdmittedAt = ClinicalTimeUtils.parseClinicalTime(u.admittedTime, now)
            val parsedSentToOrAt = ClinicalTimeUtils.parseClinicalTime(u.sentToOrTime, now)
            val parsedReturnedFromOrAt = if (parsedSentToOrAt != null) {
                ClinicalTimeUtils.parseEndTimeAfter(u.returnedFromOrTime, parsedSentToOrAt, now)
            } else {
                ClinicalTimeUtils.parseClinicalTime(u.returnedFromOrTime, now)
            }

            val patient: PatientEntity = if (existing == null) {
                val parsedSpecialty = Specialty.fromFlexible(u.specialty)
                val customSpec = if (parsedSpecialty == Specialty.OTHER && !u.specialty.isNullOrBlank()) {
                    u.specialty.trim()
                } else ""
                val careStatus = CareStatus.fromFlexible(u.careStatus)
                val isPostIcu = u.isPostIcu == true || parsedSpecialty == Specialty.POST_ICU || careStatus == CareStatus.POST_ICU
                val newPatient = PatientEntity(
                    floorNumber = targetFloor.floorNumber,
                    roomNumber = roomNum,
                    fullName = u.patientName?.takeIf { it.isNotBlank() } ?: "Patient Room $roomNum",
                    age = u.age ?: 0,
                    gender = Gender.fromFlexible(u.gender),
                    specialty = parsedSpecialty,
                    customSpecialtyLabel = customSpec,
                    isPostIcu = isPostIcu,
                    attendingDoctorName = u.attendingDoctor.orEmpty(),
                    residentName = u.residentDoctor.orEmpty(),
                    primaryDiagnosis = u.diagnosis.orEmpty(),
                    acuity = AcuityLevel.fromFlexible(u.acuity),
                    careStatus = careStatus,
                    allergies = u.allergies.orEmpty(),
                    comorbidities = u.comorbidities.orEmpty(),
                    isNpo = u.isNpo ?: false,
                    hpi = u.historyNote.orEmpty(),
                    physicalExam = u.examNote.orEmpty(),
                    drainsNotes = u.linesDrainsNote.orEmpty(),
                    isSurgicalCase = parsedSentToOrAt != null || parsedReturnedFromOrAt != null ||
                        careStatus in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP),
                    sentToOrAt = parsedSentToOrAt,
                    returnedFromOrAt = parsedReturnedFromOrAt,
                    admittedAt = parsedAdmittedAt ?: now
                )
                val newId = repository.admitPatient(newPatient)
                if (parsedAdmittedAt != null) {
                    repository.updatePatient(newPatient.copy(id = newId, admittedAt = parsedAdmittedAt))
                }
                newPatientsAdmitted++
                newPatient.copy(id = newId)
            } else {
                val forceEdit = u.overwriteExistingFields
                val nextCareStatus = if (!u.careStatus.isNullOrBlank()) CareStatus.fromFlexible(u.careStatus) else existing.careStatus
                val updated = existing.copy(
                    fullName = if ((forceEdit || existing.fullName.startsWith("Patient Room")) && !u.patientName.isNullOrBlank()) u.patientName else existing.fullName,
                    age = if ((forceEdit || existing.age == 0) && (u.age ?: 0) > 0) u.age!! else existing.age,
                    specialty = if (!u.specialty.isNullOrBlank()) Specialty.fromFlexible(u.specialty) else existing.specialty,
                    isPostIcu = u.isPostIcu ?: (existing.isPostIcu || nextCareStatus == CareStatus.POST_ICU),
                    attendingDoctorName = if ((forceEdit || existing.attendingDoctorName.isBlank()) && !u.attendingDoctor.isNullOrBlank()) u.attendingDoctor else existing.attendingDoctorName,
                    residentName = if ((forceEdit || existing.residentName.isBlank()) && !u.residentDoctor.isNullOrBlank()) u.residentDoctor else existing.residentName,
                    primaryDiagnosis = if ((forceEdit || existing.primaryDiagnosis.isBlank()) && !u.diagnosis.isNullOrBlank()) u.diagnosis else existing.primaryDiagnosis,
                    acuity = if (!u.acuity.isNullOrBlank()) AcuityLevel.fromFlexible(u.acuity) else existing.acuity,
                    careStatus = nextCareStatus,
                    allergies = if (forceEdit && u.allergies != null) u.allergies.trim() else mergeUniqueText(existing.allergies, u.allergies),
                    comorbidities = if (forceEdit && u.comorbidities != null) u.comorbidities.trim() else mergeUniqueText(existing.comorbidities, u.comorbidities),
                    isNpo = u.isNpo ?: existing.isNpo,
                    hpi = appendNote(existing.hpi, u.historyNote),
                    physicalExam = appendNote(existing.physicalExam, u.examNote),
                    drainsNotes = appendNote(existing.drainsNotes, u.linesDrainsNote),
                    isSurgicalCase = existing.isSurgicalCase || parsedSentToOrAt != null || parsedReturnedFromOrAt != null,
                    admittedAt = parsedAdmittedAt ?: existing.admittedAt,
                    sentToOrAt = parsedSentToOrAt ?: existing.sentToOrAt,
                    returnedFromOrAt = parsedReturnedFromOrAt ?: existing.returnedFromOrAt
                )
                repository.updatePatient(updated)
                updated
            }

            roomsUpdated++

            // Safe Stop Existing Medications
            if (u.medicationsToStop.isNotEmpty()) {
                val existingMeds = repository.getPatientMedicationsSync(patient.id)
                for (stopName in u.medicationsToStop) {
                    val needle = stopName.trim().lowercase()
                    if (needle.isEmpty()) continue
                    val target = existingMeds.firstOrNull {
                        it.isActive && it.drugName.lowercase().contains(needle)
                    }
                    if (target != null) {
                        repository.toggleMedicationActive(target)
                        medsModifiedOrStopped++
                    }
                }
            }

            // Safe Edit Dose / Route / Frequency on Existing Medications
            if (u.medicationEdits.isNotEmpty()) {
                val existingMeds = repository.getPatientMedicationsSync(patient.id)
                for (edit in u.medicationEdits) {
                    val needle = edit.drugNameMatch.trim().lowercase()
                    if (needle.isEmpty()) continue
                    val target = existingMeds.firstOrNull {
                        it.isActive && it.drugName.lowercase().contains(needle)
                    }
                    if (target != null) {
                        repository.addMedication(
                            target.copy(
                                dose = edit.newDose?.takeIf { it.isNotBlank() } ?: target.dose,
                                route = edit.newRoute?.takeIf { it.isNotBlank() } ?: target.route,
                                frequency = edit.newFrequency?.takeIf { it.isNotBlank() } ?: target.frequency,
                                indication = edit.note?.takeIf { it.isNotBlank() } ?: target.indication,
                                isWrittenOnPaperSheet = false
                            )
                        )
                        medsModifiedOrStopped++
                    }
                }
            }

            // Safe Update Existing Orders (Lab Result, Blood End Time, Consult Response/ETA!)
            if (u.orderUpdates.isNotEmpty()) {
                val existingOrders = repository.getPatientOrdersSync(patient.id)
                for (ou in u.orderUpdates) {
                    val needle = ou.orderTitleMatch.trim().lowercase()
                    if (needle.isEmpty()) continue
                    val target = existingOrders.firstOrNull {
                        it.title.lowercase().contains(needle) ||
                            it.category.shortLabel.lowercase().contains(needle)
                    }
                    if (target != null) {
                        val parsedEnd = if (target.startedAt != null) {
                            ClinicalTimeUtils.parseEndTimeAfter(ou.endedTime, target.startedAt, now)
                        } else {
                            ClinicalTimeUtils.parseClinicalTime(ou.endedTime, now)
                        }
                        val nextStatus = ou.newStatus?.let { raw ->
                            runCatching { OrderStatus.valueOf(raw.uppercase()) }.getOrNull()
                        } ?: when {
                            !ou.resultSummary.isNullOrBlank() -> OrderStatus.RESULT_READY
                            parsedEnd != null || ou.consultCallOutcome == "Seen" -> OrderStatus.COMPLETED
                            else -> target.status
                        }
                        repository.updateClinicalOrder(
                            target.copy(
                                status = nextStatus,
                                resultSummary = ou.resultSummary?.takeIf { it.isNotBlank() } ?: target.resultSummary,
                                isCriticalResult = ou.isCritical ?: target.isCriticalResult,
                                completedAt = parsedEnd ?: target.completedAt,
                                consultDoctorName = ou.consultDoctorName?.takeIf { it.isNotBlank() } ?: target.consultDoctorName,
                                consultCallOutcome = ou.consultCallOutcome?.takeIf { it.isNotBlank() } ?: target.consultCallOutcome,
                                consultAnsweredAt = if (ou.consultCallOutcome?.startsWith("Answered") == true) now else target.consultAnsweredAt,
                                consultExpectedVisit = ou.consultExpectedVisit?.takeIf { it.isNotBlank() } ?: target.consultExpectedVisit
                            )
                        )
                        ordersUpdated++
                    }
                }
            }

            // Complete Existing Tasks by Keyword
            if (u.completeTasksMatching.isNotEmpty()) {
                val existingTasks = repository.getPatientTasksSync(patient.id)
                for (kw in u.completeTasksMatching) {
                    val needle = kw.trim().lowercase()
                    if (needle.isEmpty()) continue
                    val match = existingTasks.firstOrNull { !it.isCompleted && it.title.lowercase().contains(needle) }
                    if (match != null) {
                        repository.toggleTaskCompleted(match)
                    }
                }
            }

            // Vitals with exact recorded time
            u.vitals?.let { v ->
                if (v.bpSystolic != null || v.heartRate != null || v.spo2 != null || v.temperature != null || v.rbs != null || v.respiratoryRate != null || v.gcs != null) {
                    val recAt = ClinicalTimeUtils.parseClinicalTime(v.recordedTime, now) ?: now
                    repository.recordVitalSign(
                        VitalSignEntity(
                            patientId = patient.id,
                            recordedAt = recAt,
                            bpSystolic = v.bpSystolic,
                            bpDiastolic = v.bpDiastolic,
                            heartRate = v.heartRate,
                            spo2 = v.spo2,
                            oxygenSupport = OxygenSupport.fromFlexible(v.oxygenSupport),
                            oxygenLiters = v.oxygenLiters,
                            temperature = v.temperature,
                            respiratoryRate = v.respiratoryRate,
                            rbs = v.rbs,
                            gcs = v.gcs ?: 15,
                            avpu = AvpuStatus.fromFlexible(v.avpu),
                            painScore = v.painScore,
                            urineOutputNote = v.urineOutputNote.orEmpty(),
                            notes = v.notes.orEmpty(),
                            isPaperCharted = sourceLabel == "AI Paper Scan"
                        )
                    )
                    vitalsAdded++
                }
            }

            // Medications (Drug Sheet / Once Sheet) with exact given/ordered time
            for (m in u.medications) {
                if (m.drugName.isBlank()) continue
                val sheet = MedicationSheetType.fromFlexible(m.sheetType)
                val givenAt = ClinicalTimeUtils.parseClinicalTime(m.givenTime, now)
                repository.addMedication(
                    MedicationEntity(
                        patientId = patient.id,
                        sheetType = sheet,
                        drugName = m.drugName.trim(),
                        dose = m.dose.trim(),
                        route = m.route.trim().ifBlank { "IV" },
                        frequency = if (sheet == MedicationSheetType.ONCE_SHEET) "ONCE" else m.frequency.trim().ifBlank { "q12h" },
                        indication = m.indication.trim(),
                        orderedBy = m.orderedBy.trim().ifBlank { patient.attendingDoctorName },
                        sourceLabel = sourceLabel,
                        isWrittenOnPaperSheet = sourceLabel == "AI Paper Scan",
                        isAdministered = givenAt != null,
                        administeredAt = givenAt,
                        createdAt = givenAt ?: now
                    )
                )
                medsAdded++
            }

            // New Clinical Orders
            for (o in u.orders) {
                if (o.title.isBlank()) continue
                val hasResult = o.resultSummary.isNotBlank()
                val ordAt = ClinicalTimeUtils.parseClinicalTime(o.orderedTime, now) ?: now
                val startAt = ClinicalTimeUtils.parseClinicalTime(o.startedTime, now)
                val endAt = if (startAt != null) {
                    ClinicalTimeUtils.parseEndTimeAfter(o.endedTime, startAt, now)
                } else {
                    ClinicalTimeUtils.parseClinicalTime(o.endedTime, now)
                }
                val status = when {
                    hasResult -> OrderStatus.RESULT_READY
                    endAt != null -> OrderStatus.COMPLETED
                    startAt != null -> OrderStatus.IN_PROGRESS
                    else -> OrderStatus.ORDERED
                }
                repository.addClinicalOrder(
                    ClinicalOrderEntity(
                        patientId = patient.id,
                        category = OrderCategory.fromFlexible(o.category),
                        title = o.title.trim(),
                        details = o.details.trim(),
                        urgency = OrderUrgency.fromFlexible(o.urgency),
                        status = status,
                        orderedBy = o.orderedBy.trim().ifBlank { patient.attendingDoctorName },
                        isWrittenOnPaperForm = sourceLabel == "AI Paper Scan",
                        resultSummary = o.resultSummary.trim(),
                        startedAt = startAt,
                        completedAt = endAt,
                        createdAt = ordAt,
                        updatedAt = now
                    )
                )
                ordersAdded++
            }

            // Clinical Events & Doctor Calls with exact start & end time
            for (ev in u.events) {
                if (ev.title.isBlank() && ev.details.isBlank()) continue
                val evStart = ClinicalTimeUtils.parseClinicalTime(ev.eventTime, now) ?: now
                val evEnd = ClinicalTimeUtils.parseEndTimeAfter(ev.endTime, evStart, now)
                repository.logClinicalEvent(
                    ClinicalEventEntity(
                        patientId = patient.id,
                        eventType = EventType.fromFlexible(ev.eventType),
                        severity = EventSeverity.fromFlexible(ev.severity),
                        title = ev.title.trim().ifBlank { "Clinical Update ($sourceLabel)" },
                        details = ev.details.trim(),
                        contactedPerson = ev.contactedPerson.trim(),
                        contactMode = ev.contactMode.trim(),
                        doctorResponse = ev.doctorResponse.trim(),
                        createdAt = evStart,
                        endAt = evEnd
                    )
                )
                eventsAdded++
            }

            // Monitoring & Follow-Up Tasks
            for (t in u.tasks) {
                if (t.title.isBlank()) continue
                repository.addTask(
                    WardTaskEntity(
                        patientId = patient.id,
                        floorNumber = targetFloor.floorNumber,
                        roomNumber = roomNum,
                        title = t.title.trim(),
                        details = t.details.trim(),
                        category = TaskCategory.fromFlexible(t.category),
                        isUrgent = t.isUrgent,
                        dueAt = t.dueInMinutes?.let { now + it * 60_000L },
                        createdAt = now
                    )
                )
                tasksAdded++
            }
        }

        return AiApplySummary(
            roomsUpdated = roomsUpdated,
            newPatientsAdmitted = newPatientsAdmitted,
            vitalsAdded = vitalsAdded,
            medsAdded = medsAdded,
            medsModifiedOrStopped = medsModifiedOrStopped,
            ordersAdded = ordersAdded,
            ordersUpdated = ordersUpdated,
            eventsAdded = eventsAdded,
            tasksAdded = tasksAdded
        )
    }

    private fun mergeUniqueText(existing: String, incoming: String?): String {
        if (incoming.isNullOrBlank()) return existing
        if (existing.isBlank()) return incoming.trim()
        val parts = (existing.split(",") + incoming.split(","))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        return parts.joinToString(", ")
    }

    private fun appendNote(existing: String, incoming: String?): String {
        if (incoming.isNullOrBlank()) return existing
        if (existing.isBlank()) return incoming.trim()
        if (existing.contains(incoming.trim(), ignoreCase = true)) return existing
        return "$existing\n• ${incoming.trim()}"
    }
}
