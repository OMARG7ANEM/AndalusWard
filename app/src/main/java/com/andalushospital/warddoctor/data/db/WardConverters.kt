package com.andalushospital.warddoctor.data.db

import androidx.room.TypeConverter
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

class WardConverters {
    @TypeConverter fun fromShiftType(v: ShiftType): String = v.name
    @TypeConverter fun toShiftType(v: String): ShiftType = runCatching { ShiftType.valueOf(v) }.getOrDefault(ShiftType.DAY_12H)

    @TypeConverter fun fromSpecialty(v: Specialty): String = v.name
    @TypeConverter fun toSpecialty(v: String): Specialty = runCatching { Specialty.valueOf(v) }.getOrDefault(Specialty.INTERNAL_MEDICINE)

    @TypeConverter fun fromAcuity(v: AcuityLevel): String = v.name
    @TypeConverter fun toAcuity(v: String): AcuityLevel = runCatching { AcuityLevel.valueOf(v) }.getOrDefault(AcuityLevel.STABLE)

    @TypeConverter fun fromCareStatus(v: CareStatus): String = v.name
    @TypeConverter fun toCareStatus(v: String): CareStatus = runCatching { CareStatus.valueOf(v) }.getOrDefault(CareStatus.ADMITTED)

    @TypeConverter fun fromGender(v: Gender): String = v.name
    @TypeConverter fun toGender(v: String): Gender = runCatching { Gender.valueOf(v) }.getOrDefault(Gender.MALE)

    @TypeConverter fun fromAvpu(v: AvpuStatus): String = v.name
    @TypeConverter fun toAvpu(v: String): AvpuStatus = runCatching { AvpuStatus.valueOf(v) }.getOrDefault(AvpuStatus.ALERT)

    @TypeConverter fun fromOxygenSupport(v: OxygenSupport): String = v.name
    @TypeConverter fun toOxygenSupport(v: String): OxygenSupport = runCatching { OxygenSupport.valueOf(v) }.getOrDefault(OxygenSupport.ROOM_AIR)

    @TypeConverter fun fromMedicationSheet(v: MedicationSheetType): String = v.name
    @TypeConverter fun toMedicationSheet(v: String): MedicationSheetType = runCatching { MedicationSheetType.valueOf(v) }.getOrDefault(MedicationSheetType.DRUG_SHEET)

    @TypeConverter fun fromOrderCategory(v: OrderCategory): String = v.name
    @TypeConverter fun toOrderCategory(v: String): OrderCategory = runCatching { OrderCategory.valueOf(v) }.getOrDefault(OrderCategory.LAB)

    @TypeConverter fun fromOrderStatus(v: OrderStatus): String = v.name
    @TypeConverter fun toOrderStatus(v: String): OrderStatus = runCatching { OrderStatus.valueOf(v) }.getOrDefault(OrderStatus.ORDERED)

    @TypeConverter fun fromOrderUrgency(v: OrderUrgency): String = v.name
    @TypeConverter fun toOrderUrgency(v: String): OrderUrgency = runCatching { OrderUrgency.valueOf(v) }.getOrDefault(OrderUrgency.ROUTINE)

    @TypeConverter fun fromEventType(v: EventType): String = v.name
    @TypeConverter fun toEventType(v: String): EventType = runCatching { EventType.valueOf(v) }.getOrDefault(EventType.COMPLAINT)

    @TypeConverter fun fromEventSeverity(v: EventSeverity): String = v.name
    @TypeConverter fun toEventSeverity(v: String): EventSeverity = runCatching { EventSeverity.valueOf(v) }.getOrDefault(EventSeverity.INFO)

    @TypeConverter fun fromTaskCategory(v: TaskCategory): String = v.name
    @TypeConverter fun toTaskCategory(v: String): TaskCategory = runCatching { TaskCategory.valueOf(v) }.getOrDefault(TaskCategory.GENERAL)

    @TypeConverter fun fromDoctorRole(v: DoctorRole): String = v.name
    @TypeConverter fun toDoctorRole(v: String): DoctorRole = runCatching { DoctorRole.valueOf(v) }.getOrDefault(DoctorRole.CONSULTANT)

    @TypeConverter fun fromCustomOptionType(v: CustomOptionType): String = v.name
    @TypeConverter fun toCustomOptionType(v: String): CustomOptionType = runCatching { CustomOptionType.valueOf(v) }.getOrDefault(CustomOptionType.SPECIALTY)
}
