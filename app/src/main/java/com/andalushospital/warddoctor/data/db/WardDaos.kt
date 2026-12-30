package com.andalushospital.warddoctor.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.ShiftLogEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PatientDao {
    @Query("SELECT * FROM patients WHERE isActive = 1 ORDER BY roomNumber ASC")
    fun observeAllActivePatients(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE floorNumber = :floor AND isActive = 1 ORDER BY roomNumber ASC")
    fun observeActivePatientsByFloor(floor: Int): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE isActive = 0 ORDER BY dischargedAt DESC LIMIT 50")
    fun observeDischargedPatients(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE id = :patientId LIMIT 1")
    fun observePatient(patientId: Long): Flow<PatientEntity?>

    @Query("SELECT * FROM patients WHERE id = :patientId LIMIT 1")
    suspend fun getPatientById(patientId: Long): PatientEntity?

    @Query("SELECT * FROM patients WHERE roomNumber = :roomNumber AND isActive = 1 LIMIT 1")
    suspend fun getActivePatientInRoom(roomNumber: Int): PatientEntity?

    @Query("SELECT * FROM patients WHERE floorNumber = :floor AND isActive = 1 ORDER BY roomNumber ASC")
    suspend fun getActivePatientsByFloorSync(floor: Int): List<PatientEntity>

    @Query("SELECT COUNT(*) FROM patients")
    suspend fun countAllPatients(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(patient: PatientEntity): Long

    @Update
    suspend fun update(patient: PatientEntity)

    @Delete
    suspend fun delete(patient: PatientEntity)

    @Query("DELETE FROM patients WHERE isDemo = 1")
    suspend fun deleteDemoPatients()

    @Query("DELETE FROM patients")
    suspend fun deleteAllPatients()
}

@Dao
interface VitalSignDao {
    @Query("SELECT * FROM vital_signs ORDER BY recordedAt DESC")
    fun observeAllVitals(): Flow<List<VitalSignEntity>>

    @Query("SELECT * FROM vital_signs WHERE patientId = :patientId ORDER BY recordedAt DESC")
    fun observeVitalsForPatient(patientId: Long): Flow<List<VitalSignEntity>>

    @Query("SELECT * FROM vital_signs WHERE patientId = :patientId ORDER BY recordedAt DESC")
    suspend fun getVitalsForPatientSync(patientId: Long): List<VitalSignEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vital: VitalSignEntity): Long

    @Update
    suspend fun update(vital: VitalSignEntity)

    @Delete
    suspend fun delete(vital: VitalSignEntity)
}

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY createdAt DESC")
    fun observeAllMedications(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE patientId = :patientId ORDER BY isActive DESC, createdAt DESC")
    fun observeMedicationsForPatient(patientId: Long): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE patientId = :patientId ORDER BY createdAt DESC")
    suspend fun getMedicationsForPatientSync(patientId: Long): List<MedicationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(med: MedicationEntity): Long

    @Update
    suspend fun update(med: MedicationEntity)

    @Delete
    suspend fun delete(med: MedicationEntity)
}

@Dao
interface ClinicalOrderDao {
    @Query("SELECT * FROM clinical_orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<ClinicalOrderEntity>>

    @Query("SELECT * FROM clinical_orders WHERE patientId = :patientId ORDER BY createdAt DESC")
    fun observeOrdersForPatient(patientId: Long): Flow<List<ClinicalOrderEntity>>

    @Query("SELECT * FROM clinical_orders WHERE patientId = :patientId ORDER BY createdAt DESC")
    suspend fun getOrdersForPatientSync(patientId: Long): List<ClinicalOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(order: ClinicalOrderEntity): Long

    @Update
    suspend fun update(order: ClinicalOrderEntity)

    @Delete
    suspend fun delete(order: ClinicalOrderEntity)
}

@Dao
interface ClinicalEventDao {
    @Query("SELECT * FROM clinical_events ORDER BY createdAt DESC")
    fun observeAllEvents(): Flow<List<ClinicalEventEntity>>

    @Query("SELECT * FROM clinical_events WHERE patientId = :patientId ORDER BY createdAt DESC")
    fun observeEventsForPatient(patientId: Long): Flow<List<ClinicalEventEntity>>

    @Query("SELECT * FROM clinical_events WHERE patientId = :patientId ORDER BY createdAt DESC")
    suspend fun getEventsForPatientSync(patientId: Long): List<ClinicalEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ClinicalEventEntity): Long

    @Update
    suspend fun update(event: ClinicalEventEntity)

    @Delete
    suspend fun delete(event: ClinicalEventEntity)
}

@Dao
interface WardTaskDao {
    @Query("SELECT * FROM ward_tasks ORDER BY isCompleted ASC, isUrgent DESC, dueAt ASC, createdAt DESC")
    fun observeAllTasks(): Flow<List<WardTaskEntity>>

    @Query("SELECT * FROM ward_tasks WHERE floorNumber = :floor ORDER BY isCompleted ASC, isUrgent DESC, dueAt ASC, createdAt DESC")
    fun observeTasksByFloor(floor: Int): Flow<List<WardTaskEntity>>

    @Query("SELECT * FROM ward_tasks WHERE patientId = :patientId ORDER BY isCompleted ASC, dueAt ASC")
    fun observeTasksForPatient(patientId: Long): Flow<List<WardTaskEntity>>

    @Query("SELECT * FROM ward_tasks WHERE patientId = :patientId ORDER BY isCompleted ASC, dueAt ASC")
    suspend fun getTasksForPatientSync(patientId: Long): List<WardTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: WardTaskEntity): Long

    @Update
    suspend fun update(task: WardTaskEntity)

    @Delete
    suspend fun delete(task: WardTaskEntity)

    @Query("DELETE FROM ward_tasks WHERE floorNumber = :floor AND isCompleted = 1")
    suspend fun clearCompletedTasks(floor: Int)
}

@Dao
interface DoctorDao {
    @Query("SELECT * FROM doctors ORDER BY role ASC, name ASC")
    fun observeAllDoctors(): Flow<List<DoctorEntity>>

    @Query("SELECT * FROM doctors ORDER BY name ASC")
    suspend fun getAllDoctorsSync(): List<DoctorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doctor: DoctorEntity): Long

    @Update
    suspend fun update(doctor: DoctorEntity)

    @Delete
    suspend fun delete(doctor: DoctorEntity)

    @Query("UPDATE doctors SET isOnDutyToday = 0 WHERE role = :role")
    suspend fun clearRoleOnDutyFlags(role: com.andalushospital.warddoctor.data.model.DoctorRole)

    @Query("DELETE FROM doctors WHERE isDemo = 1")
    suspend fun deleteDemoDoctors()
}

@Dao
interface ShiftLogDao {
    @Query("SELECT * FROM shift_logs ORDER BY startedAt DESC LIMIT 30")
    fun observeRecentShifts(): Flow<List<ShiftLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shift: ShiftLogEntity): Long
}

@Dao
interface FloorConfigDao {
    @Query("SELECT * FROM floor_configs ORDER BY sortOrder ASC, floorNumber ASC")
    fun observeAllFloors(): Flow<List<com.andalushospital.warddoctor.data.entity.FloorConfigEntity>>

    @Query("SELECT * FROM floor_configs ORDER BY sortOrder ASC, floorNumber ASC")
    suspend fun getAllFloorsSync(): List<com.andalushospital.warddoctor.data.entity.FloorConfigEntity>

    @Query("SELECT COUNT(*) FROM floor_configs")
    suspend fun countFloors(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(floor: com.andalushospital.warddoctor.data.entity.FloorConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(floors: List<com.andalushospital.warddoctor.data.entity.FloorConfigEntity>)

    @Delete
    suspend fun delete(floor: com.andalushospital.warddoctor.data.entity.FloorConfigEntity)

    @Query("DELETE FROM floor_configs")
    suspend fun deleteAll()
}

@Dao
interface CustomOptionDao {
    @Query("SELECT * FROM custom_options ORDER BY optionType ASC, id ASC")
    fun observeAllOptions(): Flow<List<com.andalushospital.warddoctor.data.entity.CustomOptionEntity>>

    @Query("SELECT * FROM custom_options WHERE optionType = :type ORDER BY id ASC")
    fun observeOptionsByType(type: com.andalushospital.warddoctor.data.model.CustomOptionType): Flow<List<com.andalushospital.warddoctor.data.entity.CustomOptionEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(option: com.andalushospital.warddoctor.data.entity.CustomOptionEntity): Long

    @Delete
    suspend fun delete(option: com.andalushospital.warddoctor.data.entity.CustomOptionEntity)
}
