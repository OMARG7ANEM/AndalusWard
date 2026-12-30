package com.andalushospital.warddoctor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE patients ADD COLUMN bloodGroupRh TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE patients ADD COLUMN lmpDateIso TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE patients ADD COLUMN obstetricSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE patients ADD COLUMN obGravida INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obNvdCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obCsCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obAbortionCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obLiquorLeak INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obVaginalBleeding INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obAbdominalPain INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE patients ADD COLUMN obFetalMovement TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE patients ADD COLUMN obNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AndalusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AndalusDatabase::class.java,
                    "andalus_ward_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
