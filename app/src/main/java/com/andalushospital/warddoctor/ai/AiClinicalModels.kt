package com.andalushospital.warddoctor.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiExtractionResult(
    val sourceMode: String = "PAPER_SCAN",
    val transcriptOrOcrSummary: String = "",
    val globalWarnings: List<String> = emptyList(),
    val roomUpdates: List<AiRoomUpdate> = emptyList(),
    val consultRequest: AiConsultRequestDraft? = null,
    val selfAudit: AiSelfAudit? = null,
    val assistantReply: String? = null
)

/**
 * Exact Al-Andalus Hospital WhatsApp Consultation Request payload extracted from Voice / Text / Paper.
 */
@Serializable
data class AiConsultRequestDraft(
    val consultSpecialty: String = "",
    val roomNumber: Int? = null,
    val patientName: String = "",
    val attendingDoctor: String = "",
    val patientSpecialty: String = "",
    val reasonOrProcedure: String = "",
    val contactedDoctorName: String = "",
    val contactedDoctorReply: String = "",
    val whatsappMessage: String = "",
    val isCancellation: Boolean = false,
    val cancellationReason: String = ""
) {
    val hasContent: Boolean
        get() = consultSpecialty.isNotBlank() || whatsappMessage.isNotBlank()
}

/**
 * Built-in AI Self-Audit summary showing accuracy confidence and self-corrections caught before presenting results.
 */
@Serializable
data class AiSelfAudit(
    val confidencePercent: Int = 95,
    val verifiedSummaryAr: String = "",
    val correctionsMade: List<String> = emptyList(),
    val needsDoctorCheck: List<String> = emptyList()
)

data class AiChatTurn(
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class AiRoomUpdate(
    val roomNumber: Int? = null,
    val roomNumberRaw: String = "",

    // 1. Identity & Medical Team
    val patientName: String? = null,
    val age: Int? = null,
    val gender: String? = null,
    val mrn: String? = null,
    val specialty: String? = null,
    val isPostIcu: Boolean? = null,
    val attendingDoctor: String? = null,
    val attendingDoctorPhone: String? = null,
    val residentDoctor: String? = null,
    val residentPhone: String? = null,

    // 2. Clinical Status & Safety Flags
    val diagnosis: String? = null,
    val careStatus: String? = null,
    val acuity: String? = null,
    val allergies: String? = null,
    val comorbidities: String? = null,
    val customTags: String? = null,
    val isNpo: Boolean? = null,
    val isIsolation: Boolean? = null,
    val isFallRisk: Boolean? = null,
    val isOnAnticoagulant: Boolean? = null,

    // 3. Blood Group / Rh & Full OB/GYN Sheet
    val bloodGroupRh: String? = null,
    val lmpDateIso: String? = null,
    val obstetricSummary: String? = null,
    val obGravida: Int? = null,
    val obNvdCount: Int? = null,
    val obCsCount: Int? = null,
    val obAbortionCount: Int? = null,
    val obLiquorLeak: Boolean? = null,
    val obVaginalBleeding: Boolean? = null,
    val obAbdominalPain: Boolean? = null,
    val obFetalMovement: String? = null,
    val obNotes: String? = null,

    // 4. Admission History, Examination, Lines & Drains
    val chiefComplaint: String? = null,
    val historyNote: String? = null,
    val pastMedicalHistory: String? = null,
    val pastSurgicalHistory: String? = null,
    val homeMedications: String? = null,
    val examNote: String? = null,
    val initialPlan: String? = null,
    val ivAccess: String? = null,
    val foleyCatheter: String? = null,
    val linesDrainsNote: String? = null,
    val fluidBalanceNotes: String? = null,

    // 5. Surgical / OR Pathway & Timestamps
    val isSurgicalCase: Boolean? = null,
    val procedureName: String? = null,
    val surgeonName: String? = null,
    val scheduledOrTime: String? = null,
    val anesthesiaType: String? = null,
    val postOpSummary: String? = null,
    val admittedTime: String? = null,
    val sentToOrTime: String? = null,
    val returnedFromOrTime: String? = null,

    // 6. Paper Chart Completion Flags (when mentioned or scanned directly from the written sheet)
    val admissionSheetWritten: Boolean? = null,
    val consentSigned: Boolean? = null,
    val initialDrugSheetWritten: Boolean? = null,
    val vitalsChartUpdated: Boolean? = null,
    val postOpDrugSheetDone: Boolean? = null,
    val dischargeSummaryReady: Boolean? = null,

    // 7. Vitals (supports both single `vitals` and multiple readings in `vitalsList`)
    val vitals: AiVitalDraft? = null,
    val vitalsList: List<AiVitalDraft> = emptyList(),

    // 8. Meds, Orders, Events, Tasks
    val medications: List<AiMedicationDraft> = emptyList(),
    val orders: List<AiOrderDraft> = emptyList(),
    val events: List<AiEventDraft> = emptyList(),
    val tasks: List<AiTaskDraft> = emptyList(),

    // 9. Safe Edit / Stop / Update operations on existing patient chart data
    val overwriteExistingFields: Boolean = false,
    val medicationsToStop: List<String> = emptyList(),
    val medicationEdits: List<AiMedEditDraft> = emptyList(),
    val orderUpdates: List<AiOrderUpdateDraft> = emptyList(),
    val completeTasksMatching: List<String> = emptyList(),
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    fun allVitals(): List<AiVitalDraft> = buildList {
        vitals?.takeIf { it.hasAnyReading() }?.let { add(it) }
        vitalsList.filter { it.hasAnyReading() }.forEach { add(it) }
    }

    val hasIdentityOrStatusData: Boolean
        get() = !patientName.isNullOrBlank() ||
            (age ?: 0) > 0 ||
            !gender.isNullOrBlank() ||
            !mrn.isNullOrBlank() ||
            !specialty.isNullOrBlank() ||
            !attendingDoctor.isNullOrBlank() ||
            !attendingDoctorPhone.isNullOrBlank() ||
            !residentDoctor.isNullOrBlank() ||
            !residentPhone.isNullOrBlank() ||
            !diagnosis.isNullOrBlank() ||
            !careStatus.isNullOrBlank() ||
            !acuity.isNullOrBlank() ||
            !allergies.isNullOrBlank() ||
            !comorbidities.isNullOrBlank() ||
            !customTags.isNullOrBlank() ||
            isNpo != null ||
            isPostIcu != null ||
            isIsolation != null ||
            isFallRisk != null ||
            isOnAnticoagulant != null ||
            !admittedTime.isNullOrBlank()

    val hasObGynOrBloodData: Boolean
        get() = !bloodGroupRh.isNullOrBlank() ||
            !lmpDateIso.isNullOrBlank() ||
            !obstetricSummary.isNullOrBlank() ||
            (obGravida ?: 0) > 0 ||
            (obNvdCount ?: 0) > 0 ||
            (obCsCount ?: 0) > 0 ||
            (obAbortionCount ?: 0) > 0 ||
            obLiquorLeak != null ||
            obVaginalBleeding != null ||
            obAbdominalPain != null ||
            !obFetalMovement.isNullOrBlank() ||
            !obNotes.isNullOrBlank()

    val hasHistoryExamOrLinesData: Boolean
        get() = !chiefComplaint.isNullOrBlank() ||
            !historyNote.isNullOrBlank() ||
            !pastMedicalHistory.isNullOrBlank() ||
            !pastSurgicalHistory.isNullOrBlank() ||
            !homeMedications.isNullOrBlank() ||
            !examNote.isNullOrBlank() ||
            !initialPlan.isNullOrBlank() ||
            !ivAccess.isNullOrBlank() ||
            !foleyCatheter.isNullOrBlank() ||
            !linesDrainsNote.isNullOrBlank() ||
            !fluidBalanceNotes.isNullOrBlank()

    val hasSurgicalOrData: Boolean
        get() = isSurgicalCase == true ||
            !procedureName.isNullOrBlank() ||
            !surgeonName.isNullOrBlank() ||
            !scheduledOrTime.isNullOrBlank() ||
            !anesthesiaType.isNullOrBlank() ||
            !postOpSummary.isNullOrBlank() ||
            !sentToOrTime.isNullOrBlank() ||
            !returnedFromOrTime.isNullOrBlank()

    val hasPaperFlagsData: Boolean
        get() = admissionSheetWritten != null ||
            consentSigned != null ||
            initialDrugSheetWritten != null ||
            vitalsChartUpdated != null ||
            postOpDrugSheetDone != null ||
            dischargeSummaryReady != null

    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank() ||
            roomNumber == null ||
            overwriteExistingFields ||
            medicationsToStop.isNotEmpty() ||
            medicationEdits.isNotEmpty() ||
            allVitals().any { it.needsVerification } ||
            medications.any { it.needsVerification } ||
            orders.any { it.needsVerification } ||
            events.any { it.needsVerification } ||
            tasks.any { it.needsVerification }
}

@Serializable
data class AiVitalDraft(
    val bpSystolic: Int? = null,
    val bpDiastolic: Int? = null,
    val heartRate: Int? = null,
    val spo2: Int? = null,
    val oxygenSupport: String? = null,
    val oxygenLiters: Float? = null,
    val temperature: Float? = null,
    val respiratoryRate: Int? = null,
    val rbs: Int? = null,
    val gcs: Int? = null,
    val avpu: String? = null,
    val painScore: Int? = null,
    val urineOutputNote: String? = null,
    val recordedTime: String? = null,
    val notes: String? = null,
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    fun hasAnyReading(): Boolean =
        bpSystolic != null || bpDiastolic != null || heartRate != null || spo2 != null ||
            temperature != null || respiratoryRate != null || rbs != null || gcs != null ||
            painScore != null || !urineOutputNote.isNullOrBlank() || !notes.isNullOrBlank()

    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank()

    fun summaryLine(): String = buildList {
        if (!recordedTime.isNullOrBlank()) add("@$recordedTime")
        if (bpSystolic != null && bpDiastolic != null) add("BP $bpSystolic/$bpDiastolic")
        else if (bpSystolic != null) add("SBP $bpSystolic")
        if (heartRate != null) add("HR $heartRate")
        if (spo2 != null) add("SpO2 $spo2%")
        if (gcs != null) add("GCS $gcs/15")
        if (temperature != null) add("T ${"%.1f".format(temperature)}°C")
        if (respiratoryRate != null) add("RR $respiratoryRate")
        if (rbs != null) add("RBS $rbs")
        if (painScore != null) add("Pain $painScore/10")
        if (!oxygenSupport.isNullOrBlank() && !oxygenSupport.equals("ROOM_AIR", ignoreCase = true)) {
            add("O2: $oxygenSupport${oxygenLiters?.let { " ${it}L" } ?: ""}")
        }
        if (!urineOutputNote.isNullOrBlank()) add("UOP: $urineOutputNote")
    }.joinToString(" • ")
}

@Serializable
data class AiMedicationDraft(
    val sheetType: String = "DRUG_SHEET",
    val drugName: String = "",
    val dose: String = "",
    val route: String = "IV",
    val frequency: String = "q12h",
    val indication: String = "",
    val orderedBy: String = "",
    val givenTime: String? = null,
    val verbatimText: String = "",
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank() ||
            dose.isBlank()
}

@Serializable
data class AiOrderDraft(
    val category: String = "LAB",
    val title: String = "",
    val details: String = "",
    val urgency: String = "ROUTINE",
    val resultSummary: String = "",
    val orderedBy: String = "",
    val orderedTime: String? = null,
    val startedTime: String? = null,
    val endedTime: String? = null,
    val verbatimText: String = "",
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank()
}

@Serializable
data class AiEventDraft(
    val eventType: String = "COMPLAINT",
    val severity: String = "INFO",
    val title: String = "",
    val details: String = "",
    val contactedPerson: String = "",
    val contactMode: String = "",
    val doctorResponse: String = "",
    val eventTime: String? = null,
    val endTime: String? = null,
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank()
}

@Serializable
data class AiTaskDraft(
    val title: String = "",
    val details: String = "",
    val category: String = "GENERAL",
    val dueInMinutes: Int? = null,
    val isUrgent: Boolean = false,
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank()
}

@Serializable
data class AiResidentScheduleResult(
    val shiftDateDetected: String = "",
    val schedulePeriodLabel: String = "",
    val isRecurringMonthlyOrWeekly: Boolean = false,
    val notes: String = "",
    val residents: List<AiScannedResident> = emptyList()
)

@Serializable
data class AiScannedResident(
    val name: String = "",
    val specialty: String = "",
    val phone: String = "",
    val role: String = "RESIDENT",
    val notes: String = "",
    val confidence: String = "HIGH",
    val daysOfWeek: List<String> = emptyList(),
    val specificDates: List<String> = emptyList(),
    val callOrder: Int = 1,
    val timeWindow: String = ""
) {
    val hasScheduleRule: Boolean
        get() = daysOfWeek.isNotEmpty() || specificDates.isNotEmpty()
}

@Serializable
data class AiMedEditDraft(
    val drugNameMatch: String = "",
    val newDose: String? = null,
    val newRoute: String? = null,
    val newFrequency: String? = null,
    val note: String? = null,
    val warningNote: String? = null
)

@Serializable
data class AiOrderUpdateDraft(
    val orderTitleMatch: String = "",
    val newStatus: String? = null, // "IN_PROGRESS", "RESULT_READY", "COMPLETED"
    val resultSummary: String? = null,
    val isCritical: Boolean? = null,
    val endedTime: String? = null,
    val consultDoctorName: String? = null,
    val consultCallOutcome: String? = null,
    val consultExpectedVisit: String? = null
)
