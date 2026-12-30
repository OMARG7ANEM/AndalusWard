package com.andalushospital.warddoctor.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiExtractionResult(
    val sourceMode: String = "PAPER_SCAN",
    val transcriptOrOcrSummary: String = "",
    val globalWarnings: List<String> = emptyList(),
    val roomUpdates: List<AiRoomUpdate> = emptyList()
)

@Serializable
data class AiRoomUpdate(
    val roomNumber: Int? = null,
    val roomNumberRaw: String = "",
    val patientName: String? = null,
    val age: Int? = null,
    val gender: String? = null,
    val specialty: String? = null,
    val isPostIcu: Boolean? = null,
    val attendingDoctor: String? = null,
    val residentDoctor: String? = null,
    val diagnosis: String? = null,
    val careStatus: String? = null,
    val acuity: String? = null,
    val allergies: String? = null,
    val comorbidities: String? = null,
    val isNpo: Boolean? = null,
    val admittedTime: String? = null,
    val sentToOrTime: String? = null,
    val returnedFromOrTime: String? = null,
    val historyNote: String? = null,
    val examNote: String? = null,
    val linesDrainsNote: String? = null,
    val vitals: AiVitalDraft? = null,
    val medications: List<AiMedicationDraft> = emptyList(),
    val orders: List<AiOrderDraft> = emptyList(),
    val events: List<AiEventDraft> = emptyList(),
    val tasks: List<AiTaskDraft> = emptyList(),
    // Safe Edit / Stop / Update operations on existing patient chart data
    val overwriteExistingFields: Boolean = false,
    val medicationsToStop: List<String> = emptyList(),
    val medicationEdits: List<AiMedEditDraft> = emptyList(),
    val orderUpdates: List<AiOrderUpdateDraft> = emptyList(),
    val completeTasksMatching: List<String> = emptyList(),
    val confidence: String = "HIGH",
    val warningNote: String? = null
) {
    val needsVerification: Boolean
        get() = confidence.equals("LOW_VERIFY", ignoreCase = true) ||
            confidence.equals("LOW", ignoreCase = true) ||
            !warningNote.isNullOrBlank() ||
            roomNumber == null ||
            overwriteExistingFields ||
            medicationsToStop.isNotEmpty() ||
            medicationEdits.isNotEmpty() ||
            vitals?.needsVerification == true ||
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
        if (!oxygenSupport.isNullOrBlank() && !oxygenSupport.equals("ROOM_AIR", ignoreCase = true)) {
            add("O2: $oxygenSupport${oxygenLiters?.let { " ${it}L" } ?: ""}")
        }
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
    val confidence: String = "HIGH"
)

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


