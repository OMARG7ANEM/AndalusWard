package com.andalushospital.warddoctor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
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

@Database(
    entities = [
        FloorConfigEntity::class,
        CustomOptionEntity::class,
        ShiftLogEntity::class,
        DoctorEntity::class,
        PatientEntity::class,
        VitalSignEntity::class,
        MedicationEntity::class,
        ClinicalOrderEntity::class,
        ClinicalEventEntity::class,
        WardTaskEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(WardConverters::class)
abstract class AndalusDatabase : RoomDatabase() {
    abstract fun floorConfigDao(): FloorConfigDao
    abstract fun customOptionDao(): CustomOptionDao
    abstract fun patientDao(): PatientDao
    abstract fun vitalSignDao(): VitalSignDao
    abstract fun medicationDao(): MedicationDao
    abstract fun clinicalOrderDao(): ClinicalOrderDao
    abstract fun clinicalEventDao(): ClinicalEventDao
    abstract fun wardTaskDao(): WardTaskDao
    abstract fun doctorDao(): DoctorDao
    abstract fun shiftLogDao(): ShiftLogDao

    companion object {
        @Volatile
        private var INSTANCE: AndalusDatabase? = null

        fun getInstance(context: Context): AndalusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AndalusDatabase::class.java,
                    "andalus_ward_db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
