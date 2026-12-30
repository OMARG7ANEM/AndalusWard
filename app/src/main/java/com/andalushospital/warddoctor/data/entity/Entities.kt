package com.andalushospital.warddoctor.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.AvpuStatus
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.OxygenSupport
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.TaskCategory

@Entity(tableName = "floor_configs")
data class FloorConfigEntity(
    @PrimaryKey val floorNumber: Int,
    val title: String,
    val shortTitle: String,
    val roomCount: Int,
    val roomBase: Int,
    val sortOrder: Int = floorNumber,
    val isDefault: Boolean = false
) {
    val roomNumbers: List<Int>
        get() = (1..roomCount).map { roomBase + it }

    val roomRangeLabel: String
        get() = if (roomCount > 0) "${roomBase + 1}–${roomBase + roomCount}" else "No rooms"
}

@Entity(
    tableName = "custom_options",
    indices = [Index(value = ["optionType", "label"], unique = true)]
)
data class CustomOptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val optionType: CustomOptionType,
    val label: String,
    val secondaryValue: String = "",
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "shift_logs")
data class ShiftLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val floorNumber: Int,
    val shiftType: ShiftType,
    val shiftTypeLabel: String = shiftType.label,
    val shiftDateLabel: String,
    val doctorName: String,
    val startedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "doctors")
data class DoctorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val role: DoctorRole = DoctorRole.CONSULTANT,
    val specialty: Specialty = Specialty.INTERNAL_MEDICINE,
    val customSpecialtyLabel: String = "",
    val phone: String = "",
    val notes: String = "",
    val isOnDutyToday: Boolean = false,
    val isDemo: Boolean = false
) {
    val displaySpecialty: String
        get() = customSpecialtyLabel.ifBlank { specialty.label }
}

@Entity(
    tableName = "patients",
    indices = [
        Index(value = ["floorNumber", "roomNumber", "isActive"]),
        Index(value = ["attendingDoctorName"])
    ]
)
data class PatientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val floorNumber: Int,
    val roomNumber: Int,
    val isActive: Boolean = true,
    val isDemo: Boolean = false,

    // Identity & Team
    val fullName: String,
    val age: Int = 0,
    val gender: Gender = Gender.MALE,
    val mrn: String = "",
    val specialty: Specialty = Specialty.INTERNAL_MEDICINE,
    val customSpecialtyLabel: String = "",
    val attendingDoctorName: String = "",
    val attendingDoctorPhone: String = "",
    val residentName: String = "",
    val residentPhone: String = "",

    // Clinical Status & Flags
    val primaryDiagnosis: String = "",
    val acuity: AcuityLevel = AcuityLevel.STABLE,
    val careStatus: CareStatus = CareStatus.ADMITTED,
    val allergies: String = "",
    val comorbidities: String = "",
    val customTags: String = "",
    val isNpo: Boolean = false,
    val isPostIcu: Boolean = false,
    val isIsolation: Boolean = false,
    val isFallRisk: Boolean = false,
    val isOnAnticoagulant: Boolean = false,

    // Blood Group / Rh & OB-GYN (LMP -> Gestational Age & EDD + Structured Obstetric History)
    val bloodGroupRh: String = "",
    val lmpDateIso: String = "",
    val obstetricSummary: String = "",
    val obGravida: Int = 0,
    val obNvdCount: Int = 0,
    val obCsCount: Int = 0,
    val obAbortionCount: Int = 0,
    val obLiquorLeak: Boolean = false,
    val obVaginalBleeding: Boolean = false,
    val obAbdominalPain: Boolean = false,
    val obFetalMovement: String = "", // "", "Good", "Reduced", "Absent"
    val obNotes: String = "",

    // Admission History & Examination Sheet
    val chiefComplaint: String = "",
    val hpi: String = "",
    val pastMedicalHistory: String = "",
    val pastSurgicalHistory: String = "",
    val homeMedications: String = "",
    val physicalExam: String = "",
    val initialPlan: String = "",

    // Lines, Drains & Fluid Balance
    val ivAccess: String = "",
    val foleyCatheter: String = "",
    val drainsNotes: String = "",
    val fluidBalanceNotes: String = "",

    // Hospital Paper Chart Tracking
    val admissionSheetWritten: Boolean = false,
    val consentSigned: Boolean = false,
    val initialDrugSheetWritten: Boolean = false,
    val vitalsChartUpdated: Boolean = false,
    val dischargeSummaryReady: Boolean = false,

    // Surgical / OR Pathway
    val isSurgicalCase: Boolean = false,
    val procedureName: String = "",
    val surgeonName: String = "",
    val scheduledOrTime: String = "",
    val sentToOrAt: Long? = null,
    val returnedFromOrAt: Long? = null,
    val anesthesiaType: String = "",
    val postOpSummary: String = "",
    val preOpNpoChecked: Boolean = false,
    val preOpConsentChecked: Boolean = false,
    val preOpLabsEcgChecked: Boolean = false,
    val preOpBloodReserved: Boolean = false,
    val preOpIvMedsChecked: Boolean = false,
    val preOpFileReady: Boolean = false,
    val postOpVitalsDone: Boolean = false,
    val postOpDrugSheetDone: Boolean = false,
    val postOpOnceSheetDone: Boolean = false,
    val postOpFluidsPlanDone: Boolean = false,
    val postOpLabsOrdered: Boolean = false,

    // Timestamps
    val admittedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val dischargedAt: Long? = null
)

@Entity(
    tableName = "vital_signs",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["patientId", "recordedAt"])]
)
data class VitalSignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val patientId: Long,
    val recordedAt: Long = System.currentTimeMillis(),
    val bpSystolic: Int? = null,
    val bpDiastolic: Int? = null,
    val heartRate: Int? = null,
    val spo2: Int? = null,
    val oxygenSupport: OxygenSupport = OxygenSupport.ROOM_AIR,
    val oxygenLiters: Float? = null,
    val temperature: Float? = null,
    val respiratoryRate: Int? = null,
    val rbs: Int? = null,
    val gcs: Int? = 15,
    val avpu: AvpuStatus = AvpuStatus.ALERT,
    val painScore: Int? = null,
    val urineOutputNote: String = "",
    val notes: String = "",
    val news2Score: Int = 0,
    val isPaperCharted: Boolean = false
)

@Entity(
    tableName = "medications",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["patientId", "sheetType"])]
)
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val patientId: Long,
    val sheetType: MedicationSheetType,
    val drugName: String,
    val dose: String = "",
    val route: String = "IV",
    val frequency: String = "q12h",
    val indication: String = "",
    val orderedBy: String = "",
    val sourceLabel: String = "Ward",
    val isActive: Boolean = true,
    val isWrittenOnPaperSheet: Boolean = false,
    val isAdministered: Boolean = false,
    val administeredAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val stoppedAt: Long? = null
)

@Entity(
    tableName = "clinical_orders",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["patientId", "category"])]
)
data class ClinicalOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val patientId: Long,
    val category: OrderCategory,
    val title: String,
    val details: String = "",
    val urgency: OrderUrgency = OrderUrgency.ROUTINE,
    val status: OrderStatus = OrderStatus.ORDERED,
    val orderedBy: String = "",
    val isWrittenOnPaperForm: Boolean = false,
    val resultSummary: String = "",
    val isCriticalResult: Boolean = false,
    val startedAt: Long? = null,
    val completedAt: Long? = null,
    // Specialty Consult (طلب عرض) call tracking
    val consultDoctorName: String = "",
    val consultDoctorPhone: String = "",
    val consultCallOutcome: String = "", // "Not Called", "No Answer", "Will Visit", "Seen"
    val consultAnsweredAt: Long? = null,
    val consultExpectedVisit: String = "", // e.g. "17:30" or "Will pass by (no fixed time)"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "clinical_events",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["patientId", "createdAt"])]
)
data class ClinicalEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val patientId: Long,
    val eventType: EventType,
    val severity: EventSeverity = EventSeverity.INFO,
    val title: String,
    val details: String = "",
    val contactedPerson: String = "",
    val contactMode: String = "",
    val doctorResponse: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val endAt: Long? = null
)

@Entity(
    tableName = "ward_tasks",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["floorNumber", "isCompleted"]), Index(value = ["patientId"])]
)
data class WardTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val patientId: Long? = null,
    val floorNumber: Int,
    val roomNumber: Int? = null,
    val title: String,
    val details: String = "",
    val category: TaskCategory = TaskCategory.GENERAL,
    val isUrgent: Boolean = false,
    val dueAt: Long? = null,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
