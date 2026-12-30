package com.andalushospital.warddoctor.data.model

import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity

/**
 * Aggregated read model for a single inpatient with all associated clinical sheets,
 * vitals trends, requests, events, and follow-up tasks.
 */
data class PatientFullChart(
    val patient: PatientEntity,
    val vitals: List<VitalSignEntity> = emptyList(),
    val medications: List<MedicationEntity> = emptyList(),
    val orders: List<ClinicalOrderEntity> = emptyList(),
    val events: List<ClinicalEventEntity> = emptyList(),
    val tasks: List<WardTaskEntity> = emptyList()
) {
    val latestVital: VitalSignEntity?
        get() = vitals.maxByOrNull { it.recordedAt }

    val latestEvent: ClinicalEventEntity?
        get() = events.maxByOrNull { it.createdAt }

    val latestDoctorContact: ClinicalEventEntity?
        get() = events
            .filter { it.eventType == EventType.DOCTOR_CALL || it.eventType == EventType.DOCTOR_VISIT }
            .maxByOrNull { it.createdAt }

    val activeDrugSheet: List<MedicationEntity>
        get() = medications.filter { it.sheetType == MedicationSheetType.DRUG_SHEET && it.isActive }

    val stoppedDrugSheet: List<MedicationEntity>
        get() = medications.filter { it.sheetType == MedicationSheetType.DRUG_SHEET && !it.isActive }

    val onceSheetMeds: List<MedicationEntity>
        get() = medications.filter { it.sheetType == MedicationSheetType.ONCE_SHEET }

    val pendingOrders: List<ClinicalOrderEntity>
        get() = orders.filter { it.status.isPending }

    val openTasks: List<WardTaskEntity>
        get() = tasks.filter { !it.isCompleted }

    val overdueTasksCount: Int
        get() {
            val now = System.currentTimeMillis()
            return openTasks.count { it.dueAt != null && it.dueAt < now }
        }

    val unchartedPaperMedsCount: Int
        get() = medications.count { !it.isWrittenOnPaperSheet && (it.sheetType == MedicationSheetType.ONCE_SHEET || it.isActive) }

    val unchartedPaperOrdersCount: Int
        get() = orders.count { !it.isWrittenOnPaperForm && it.status.isPending }

    val unchartedPaperVitalsCount: Int
        get() = vitals.count { !it.isPaperCharted }

    val totalUnchartedPaperItems: Int
        get() = unchartedPaperMedsCount +
            unchartedPaperOrdersCount +
            (if (!patient.admissionSheetWritten) 1 else 0) +
            (if (patient.careStatus == CareStatus.POST_OP && !patient.postOpDrugSheetDone) 1 else 0)

    val displaySpecialty: String
        get() = patient.customSpecialtyLabel.ifBlank { patient.specialty.label }

    val customTagList: List<String>
        get() = patient.customTags
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val comorbidityList: List<String>
        get() = patient.comorbidities
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

data class FloorStats(
    val floor: com.andalushospital.warddoctor.data.entity.FloorConfigEntity,
    val occupiedCount: Int,
    val criticalCount: Int,
    val watchCount: Int,
    val orAndPostOpCount: Int,
    val pendingOrdersCount: Int,
    val openTasksCount: Int,
    val unchartedPaperCount: Int
)
