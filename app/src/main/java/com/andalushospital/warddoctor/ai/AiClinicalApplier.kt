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
import com.andalushospital.warddoctor.domain.ObstetricCalculator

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
 * covering 100% of every patient detail (identity, attending/resident doctors & phones,
 * MRN, blood group/Rh, full OB/GYN, history/exam/lines/drains, OR/surgery, paper flags,
 * single or multiple vitals readings, Drug & Once sheets, orders, events, tasks, and safe edits).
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
            val normalizedLmp = u.lmpDateIso?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
                ObstetricCalculator.normalizeToIso(raw) ?: raw
            }
            val normalizedBloodRh = normalizeBloodGroupRh(u.bloodGroupRh)
            val obSummaryResolved = u.obstetricSummary?.trim()?.takeIf { it.isNotBlank() }
                ?: buildObSummaryIfNumbers(u.obGravida, u.obNvdCount, u.obCsCount, u.obAbortionCount)

            val patient: PatientEntity = if (existing == null) {
                val parsedSpecialty = Specialty.fromFlexible(u.specialty)
                val customSpec = if (parsedSpecialty == Specialty.OTHER && !u.specialty.isNullOrBlank()) {
                    u.specialty.trim()
                } else ""
                val careStatus = CareStatus.fromFlexible(u.careStatus)
                val isPostIcu = u.isPostIcu == true || parsedSpecialty == Specialty.POST_ICU || careStatus == CareStatus.POST_ICU
                val isSurgical = u.isSurgicalCase == true ||
                    !u.procedureName.isNullOrBlank() ||
                    !u.surgeonName.isNullOrBlank() ||
                    parsedSentToOrAt != null ||
                    parsedReturnedFromOrAt != null ||
                    careStatus in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP)

                val newPatient = PatientEntity(
                    floorNumber = targetFloor.floorNumber,
                    roomNumber = roomNum,
                    fullName = u.patientName?.trim()?.takeIf { it.isNotBlank() } ?: "Patient Room $roomNum",
                    age = u.age ?: 0,
                    gender = Gender.fromFlexible(u.gender),
                    mrn = u.mrn?.trim().orEmpty(),
                    specialty = parsedSpecialty,
                    customSpecialtyLabel = customSpec,
                    isPostIcu = isPostIcu,
                    attendingDoctorName = u.attendingDoctor?.trim().orEmpty(),
                    attendingDoctorPhone = u.attendingDoctorPhone?.trim().orEmpty(),
                    residentName = u.residentDoctor?.trim().orEmpty(),
                    residentPhone = u.residentPhone?.trim().orEmpty(),
                    primaryDiagnosis = u.diagnosis?.trim().orEmpty(),
                    acuity = AcuityLevel.fromFlexible(u.acuity),
                    careStatus = careStatus,
                    allergies = u.allergies?.trim().orEmpty(),
                    comorbidities = u.comorbidities?.trim().orEmpty(),
                    customTags = u.customTags?.trim().orEmpty(),
                    isNpo = u.isNpo ?: false,
                    isIsolation = u.isIsolation ?: false,
                    isFallRisk = u.isFallRisk ?: false,
                    isOnAnticoagulant = u.isOnAnticoagulant ?: false,
                    bloodGroupRh = normalizedBloodRh.orEmpty(),
                    lmpDateIso = normalizedLmp.orEmpty(),
                    obstetricSummary = obSummaryResolved.orEmpty(),
                    obGravida = u.obGravida ?: 0,
                    obNvdCount = u.obNvdCount ?: 0,
                    obCsCount = u.obCsCount ?: 0,
                    obAbortionCount = u.obAbortionCount ?: 0,
                    obLiquorLeak = u.obLiquorLeak ?: false,
                    obVaginalBleeding = u.obVaginalBleeding ?: false,
                    obAbdominalPain = u.obAbdominalPain ?: false,
                    obFetalMovement = u.obFetalMovement?.trim().orEmpty(),
                    obNotes = u.obNotes?.trim().orEmpty(),
                    chiefComplaint = u.chiefComplaint?.trim().orEmpty(),
                    hpi = u.historyNote?.trim().orEmpty(),
                    pastMedicalHistory = u.pastMedicalHistory?.trim().orEmpty(),
                    pastSurgicalHistory = u.pastSurgicalHistory?.trim().orEmpty(),
                    homeMedications = u.homeMedications?.trim().orEmpty(),
                    physicalExam = u.examNote?.trim().orEmpty(),
                    initialPlan = u.initialPlan?.trim().orEmpty(),
                    ivAccess = u.ivAccess?.trim().orEmpty(),
                    foleyCatheter = u.foleyCatheter?.trim().orEmpty(),
                    drainsNotes = u.linesDrainsNote?.trim().orEmpty(),
                    fluidBalanceNotes = u.fluidBalanceNotes?.trim().orEmpty(),
                    admissionSheetWritten = u.admissionSheetWritten ?: false,
                    consentSigned = u.consentSigned ?: false,
                    initialDrugSheetWritten = u.initialDrugSheetWritten ?: false,
                    vitalsChartUpdated = u.vitalsChartUpdated ?: false,
                    postOpDrugSheetDone = u.postOpDrugSheetDone ?: false,
                    dischargeSummaryReady = u.dischargeSummaryReady ?: false,
                    isSurgicalCase = isSurgical,
                    procedureName = u.procedureName?.trim().orEmpty(),
                    surgeonName = u.surgeonName?.trim().orEmpty(),
                    scheduledOrTime = u.scheduledOrTime?.trim().orEmpty(),
                    anesthesiaType = u.anesthesiaType?.trim().orEmpty(),
                    postOpSummary = u.postOpSummary?.trim().orEmpty(),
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
                val nextSpec = if (!u.specialty.isNullOrBlank()) Specialty.fromFlexible(u.specialty) else existing.specialty
                val nextCustomSpec = if (!u.specialty.isNullOrBlank() && nextSpec == Specialty.OTHER) {
                    u.specialty.trim()
                } else existing.customSpecialtyLabel

                val updated = existing.copy(
                    // Because every field was explicitly reviewed & approved in the Confirmation Box, apply approved non-blank values cleanly!
                    fullName = u.patientName?.trim()?.takeIf { it.isNotBlank() } ?: existing.fullName,
                    age = u.age?.takeIf { it > 0 } ?: existing.age,
                    gender = if (!u.gender.isNullOrBlank()) Gender.fromFlexible(u.gender) else existing.gender,
                    mrn = u.mrn?.trim()?.takeIf { it.isNotBlank() } ?: existing.mrn,
                    specialty = nextSpec,
                    customSpecialtyLabel = nextCustomSpec,
                    isPostIcu = u.isPostIcu ?: (existing.isPostIcu || nextCareStatus == CareStatus.POST_ICU),
                    attendingDoctorName = u.attendingDoctor?.trim()?.takeIf { it.isNotBlank() } ?: existing.attendingDoctorName,
                    attendingDoctorPhone = u.attendingDoctorPhone?.trim()?.takeIf { it.isNotBlank() } ?: existing.attendingDoctorPhone,
                    residentName = u.residentDoctor?.trim()?.takeIf { it.isNotBlank() } ?: existing.residentName,
                    residentPhone = u.residentPhone?.trim()?.takeIf { it.isNotBlank() } ?: existing.residentPhone,
                    primaryDiagnosis = u.diagnosis?.trim()?.takeIf { it.isNotBlank() } ?: existing.primaryDiagnosis,
                    acuity = if (!u.acuity.isNullOrBlank()) AcuityLevel.fromFlexible(u.acuity) else existing.acuity,
                    careStatus = nextCareStatus,
                    allergies = if (forceEdit && u.allergies != null) u.allergies.trim() else mergeUniqueText(existing.allergies, u.allergies),
                    comorbidities = if (forceEdit && u.comorbidities != null) u.comorbidities.trim() else mergeUniqueText(existing.comorbidities, u.comorbidities),
                    customTags = if (forceEdit && u.customTags != null) u.customTags.trim() else mergeUniqueText(existing.customTags, u.customTags),
                    isNpo = u.isNpo ?: existing.isNpo,
                    isIsolation = u.isIsolation ?: existing.isIsolation,
                    isFallRisk = u.isFallRisk ?: existing.isFallRisk,
                    isOnAnticoagulant = u.isOnAnticoagulant ?: existing.isOnAnticoagulant,
                    bloodGroupRh = normalizedBloodRh ?: existing.bloodGroupRh,
                    lmpDateIso = normalizedLmp ?: existing.lmpDateIso,
                    obstetricSummary = obSummaryResolved ?: existing.obstetricSummary,
                    obGravida = u.obGravida ?: existing.obGravida,
                    obNvdCount = u.obNvdCount ?: existing.obNvdCount,
                    obCsCount = u.obCsCount ?: existing.obCsCount,
                    obAbortionCount = u.obAbortionCount ?: existing.obAbortionCount,
                    obLiquorLeak = u.obLiquorLeak ?: existing.obLiquorLeak,
                    obVaginalBleeding = u.obVaginalBleeding ?: existing.obVaginalBleeding,
                    obAbdominalPain = u.obAbdominalPain ?: existing.obAbdominalPain,
                    obFetalMovement = u.obFetalMovement?.trim()?.takeIf { it.isNotBlank() } ?: existing.obFetalMovement,
                    obNotes = if (forceEdit && u.obNotes != null) u.obNotes.trim() else appendNote(existing.obNotes, u.obNotes),
                    chiefComplaint = if (forceEdit && u.chiefComplaint != null) u.chiefComplaint.trim() else appendNote(existing.chiefComplaint, u.chiefComplaint),
                    hpi = if (forceEdit && u.historyNote != null) u.historyNote.trim() else appendNote(existing.hpi, u.historyNote),
                    pastMedicalHistory = if (forceEdit && u.pastMedicalHistory != null) u.pastMedicalHistory.trim() else mergeUniqueText(existing.pastMedicalHistory, u.pastMedicalHistory),
                    pastSurgicalHistory = if (forceEdit && u.pastSurgicalHistory != null) u.pastSurgicalHistory.trim() else mergeUniqueText(existing.pastSurgicalHistory, u.pastSurgicalHistory),
                    homeMedications = if (forceEdit && u.homeMedications != null) u.homeMedications.trim() else mergeUniqueText(existing.homeMedications, u.homeMedications),
                    physicalExam = if (forceEdit && u.examNote != null) u.examNote.trim() else appendNote(existing.physicalExam, u.examNote),
                    initialPlan = if (forceEdit && u.initialPlan != null) u.initialPlan.trim() else appendNote(existing.initialPlan, u.initialPlan),
                    ivAccess = u.ivAccess?.trim()?.takeIf { it.isNotBlank() } ?: existing.ivAccess,
                    foleyCatheter = u.foleyCatheter?.trim()?.takeIf { it.isNotBlank() } ?: existing.foleyCatheter,
                    drainsNotes = if (forceEdit && u.linesDrainsNote != null) u.linesDrainsNote.trim() else appendNote(existing.drainsNotes, u.linesDrainsNote),
                    fluidBalanceNotes = if (forceEdit && u.fluidBalanceNotes != null) u.fluidBalanceNotes.trim() else appendNote(existing.fluidBalanceNotes, u.fluidBalanceNotes),
                    admissionSheetWritten = u.admissionSheetWritten ?: existing.admissionSheetWritten,
                    consentSigned = u.consentSigned ?: existing.consentSigned,
                    initialDrugSheetWritten = u.initialDrugSheetWritten ?: existing.initialDrugSheetWritten,
                    vitalsChartUpdated = u.vitalsChartUpdated ?: existing.vitalsChartUpdated,
                    postOpDrugSheetDone = u.postOpDrugSheetDone ?: existing.postOpDrugSheetDone,
                    dischargeSummaryReady = u.dischargeSummaryReady ?: existing.dischargeSummaryReady,
                    isSurgicalCase = u.isSurgicalCase ?: (existing.isSurgicalCase || !u.procedureName.isNullOrBlank() || parsedSentToOrAt != null || parsedReturnedFromOrAt != null),
                    procedureName = u.procedureName?.trim()?.takeIf { it.isNotBlank() } ?: existing.procedureName,
                    surgeonName = u.surgeonName?.trim()?.takeIf { it.isNotBlank() } ?: existing.surgeonName,
                    scheduledOrTime = u.scheduledOrTime?.trim()?.takeIf { it.isNotBlank() } ?: existing.scheduledOrTime,
                    anesthesiaType = u.anesthesiaType?.trim()?.takeIf { it.isNotBlank() } ?: existing.anesthesiaType,
                    postOpSummary = if (forceEdit && u.postOpSummary != null) u.postOpSummary.trim() else appendNote(existing.postOpSummary, u.postOpSummary),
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

            // Vitals — supports BOTH single `vitals` AND multiple readings in `vitalsList`!
            for (v in u.allVitals()) {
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

    private fun normalizeBloodGroupRh(raw: String?): String? {
        val clean = raw?.trim()?.uppercase()?.replace(" ", "")?.replace("POSITIVE", "+")
            ?.replace("POS", "+")?.replace("+VE", "+")
            ?.replace("NEGATIVE", "-")?.replace("NEG", "-")?.replace("-VE", "-")
            ?.replace("موجب", "+")?.replace("سالب", "-")
            ?: return null
        return clean.takeIf { it.isNotBlank() }
    }

    private fun buildObSummaryIfNumbers(g: Int?, nvd: Int?, cs: Int?, ab: Int?): String? {
        if ((g ?: 0) <= 0 && (nvd ?: 0) <= 0 && (cs ?: 0) <= 0 && (ab ?: 0) <= 0) return null
        val p = (nvd ?: 0) + (cs ?: 0)
        val abVal = ab ?: 0
        val csPart = if ((cs ?: 0) > 0) " (${cs} C/S)" else ""
        return "G${g ?: (p + abVal + 1)} P$p+$abVal$csPart"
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
