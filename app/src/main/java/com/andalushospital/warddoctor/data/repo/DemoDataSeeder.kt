package com.andalushospital.warddoctor.data.repo

import com.andalushospital.warddoctor.data.db.AndalusDatabase
import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.AvpuStatus
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.OxygenSupport
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.News2Calculator

/**
 * Populates realistic Al-Andalus Hospital demo cases across Floors 5, 6, 7, and 10
 * (with Arabic patient names + English clinical documentation) so the ward doctor can
 * immediately explore every workflow and clear all demo cases in one tap when ready.
 */
object DemoDataSeeder {

    suspend fun seed(db: AndalusDatabase) {
        val now = System.currentTimeMillis()
        val min = 60_000L
        val hr = 3_600_000L

        val doctorDao = db.doctorDao()
        val patientDao = db.patientDao()
        val vitalDao = db.vitalSignDao()
        val medDao = db.medicationDao()
        val orderDao = db.clinicalOrderDao()
        val eventDao = db.clinicalEventDao()
        val taskDao = db.wardTaskDao()

        // 1. Seed Hospital Consultants & Residents Directory
        val demoDoctors = listOf(
            DoctorEntity(name = "Dr. Khaled Nasser", role = DoctorRole.CONSULTANT, specialty = Specialty.CARDIOLOGY, phone = "01001234501", notes = "Cardiology 1st Call • Post-ICU rounds ~11:00 AM", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Sameh El-Banna", role = DoctorRole.CONSULTANT, specialty = Specialty.CARDIOLOGY, phone = "01001234511", notes = "Cardiology 2nd Call / Backup Consult", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Hany El-Sayed", role = DoctorRole.CONSULTANT, specialty = Specialty.GENERAL_SURGERY, phone = "01001234502", notes = "General Surgery 1st Call", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Ehab Ghoneim", role = DoctorRole.CONSULTANT, specialty = Specialty.GENERAL_SURGERY, phone = "01001234512", notes = "General Surgery 2nd Call / Backup", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Tamer Mostafa", role = DoctorRole.CONSULTANT, specialty = Specialty.INTERNAL_MEDICINE, phone = "01001234503", notes = "Internal Medicine & Endocrinology", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Sherif Abdelrahman", role = DoctorRole.CONSULTANT, specialty = Specialty.UROLOGY, phone = "01001234504", notes = "Urology & Endourology", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Mona El-Gamal", role = DoctorRole.CONSULTANT, specialty = Specialty.OB_GYN, phone = "01001234505", notes = "OB/GYN Consultant", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Ashraf Fathy", role = DoctorRole.CONSULTANT, specialty = Specialty.ORTHOPEDICS, phone = "01001234506", notes = "Orthopedic Trauma", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Walid Mansour", role = DoctorRole.CONSULTANT, specialty = Specialty.PULMONOLOGY, phone = "01001234507", notes = "Pulmonology & Chest / Post-ICU", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Amr El-Kholy", role = DoctorRole.CONSULTANT, specialty = Specialty.NEUROLOGY, phone = "01001234508", notes = "Neurology & Stroke Unit", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Omar Tarek", role = DoctorRole.RESIDENT, specialty = Specialty.INTERNAL_MEDICINE, phone = "01119876501", notes = "Today's Internal Medicine On-Call Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Youssef Adel", role = DoctorRole.RESIDENT, specialty = Specialty.GENERAL_SURGERY, phone = "01119876502", notes = "Today's General Surgery On-Call Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Salma Hesham", role = DoctorRole.RESIDENT, specialty = Specialty.UROLOGY, phone = "01119876503", notes = "Today's Urology On-Call Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Karim Essam", role = DoctorRole.RESIDENT, specialty = Specialty.CARDIOLOGY, phone = "01119876504", notes = "Today's Cardiology / Post-ICU Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Nourhan Magdy", role = DoctorRole.RESIDENT, specialty = Specialty.OB_GYN, phone = "01119876505", notes = "Today's OB/GYN On-Call Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Mahmoud Salah", role = DoctorRole.RESIDENT, specialty = Specialty.ORTHOPEDICS, phone = "01119876506", notes = "Today's Orthopedics On-Call Resident", isOnDutyToday = true, isDemo = true),
            DoctorEntity(name = "Dr. Mostafa Reda", role = DoctorRole.RESIDENT, specialty = Specialty.POST_ICU, phone = "01119876507", notes = "Today's ICU / Post-ICU Resident", isOnDutyToday = true, isDemo = true)
        )
        demoDoctors.forEach { doctorDao.insert(it) }

        suspend fun addVital(
            pid: Long,
            agoMs: Long,
            sbp: Int?,
            dbp: Int?,
            hrVal: Int?,
            spo2: Int?,
            o2: OxygenSupport = OxygenSupport.ROOM_AIR,
            o2L: Float? = null,
            temp: Float? = 36.8f,
            rr: Int? = 18,
            rbs: Int? = null,
            gcs: Int = 15,
            avpu: AvpuStatus = AvpuStatus.ALERT,
            pain: Int? = 0,
            paperCharted: Boolean = true,
            note: String = ""
        ) {
            val score = News2Calculator.evaluate(sbp, dbp, hrVal, spo2, o2, temp, rr, rbs, gcs, avpu).totalScore
            vitalDao.insert(
                VitalSignEntity(
                    patientId = pid,
                    recordedAt = now - agoMs,
                    bpSystolic = sbp,
                    bpDiastolic = dbp,
                    heartRate = hrVal,
                    spo2 = spo2,
                    oxygenSupport = o2,
                    oxygenLiters = o2L,
                    temperature = temp,
                    respiratoryRate = rr,
                    rbs = rbs,
                    gcs = gcs,
                    avpu = avpu,
                    painScore = pain,
                    notes = note,
                    news2Score = score,
                    isPaperCharted = paperCharted
                )
            )
        }

        // ==================== FLOOR 5 (11 Active Patients) ====================

        // Room 501: CRITICAL — Post-ICU Cardiology
        val p501 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 501, isDemo = true,
                fullName = "أحمد محمود عبد الرحمن", age = 64, gender = Gender.MALE, mrn = "AND-50184",
                specialty = Specialty.CARDIOLOGY, isPostIcu = true,
                attendingDoctorName = "Dr. Khaled Nasser", attendingDoctorPhone = "01001234501",
                residentName = "Dr. Omar Tarek", residentPhone = "01119876501",
                primaryDiagnosis = "Post-ICU NSTEMI + Mild Pulmonary Congestion",
                acuity = AcuityLevel.CRITICAL, careStatus = CareStatus.ADMITTED,
                allergies = "Penicillin", comorbidities = "HTN, DM Type 2, IHD",
                isOnAnticoagulant = true, isFallRisk = true,
                chiefComplaint = "Stepped down from CCU/ICU 6 hours ago; mild exertional dyspnea and chest tightness 25 min ago.",
                hpi = "Admitted 3 days ago with NSTEMI, stabilized in ICU, transferred to Floor 5 today. Developed BP spike 168/98 and mild desaturation to 93%.",
                pastMedicalHistory = "HTN x 12y, T2DM x 8y, previous PCI 2022.",
                homeMedications = "Aspirin 75mg, Clopidogrel 75mg, Bisoprolol 5mg, Atorvastatin 40mg, Metformin",
                physicalExam = "Conscious, mild bilateral basal crepitations, S1 S2 regular no murmur, mild pedal edema.",
                initialPlan = "Strict I/O, O2 to keep SpO2 > 94%, hourly BP x4h, repeat ECG & Troponin.",
                ivAccess = "20G Rt Forearm", foleyCatheter = "16Fr Foley — UOP 65ml/hr",
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 6 * hr, updatedAt = now - 15 * min
            )
        )
        addVital(p501, 4 * hr, 142, 86, 88, 96, OxygenSupport.NASAL_CANNULA, 2f, 36.7f, 19, 178, pain = 1)
        addVital(p501, 2 * hr, 154, 92, 96, 95, OxygenSupport.NASAL_CANNULA, 2f, 36.8f, 21, 192, pain = 3)
        addVital(p501, 20 * min, 168, 98, 108, 93, OxygenSupport.NASAL_CANNULA, 3f, 36.9f, 23, 205, pain = 5, paperCharted = false, note = "Mild chest tightness")
        medDao.insert(MedicationEntity(patientId = p501, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Clexane (Enoxaparin)", dose = "60 mg", route = "SC", frequency = "q12h", orderedBy = "Dr. Khaled Nasser", sourceLabel = "Post-ICU", isWrittenOnPaperSheet = true, createdAt = now - 5 * hr))
        medDao.insert(MedicationEntity(patientId = p501, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Plavix (Clopidogrel)", dose = "75 mg", route = "PO", frequency = "OD", orderedBy = "Dr. Khaled Nasser", sourceLabel = "Post-ICU", isWrittenOnPaperSheet = true, createdAt = now - 5 * hr))
        medDao.insert(MedicationEntity(patientId = p501, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Lasix (Furosemide)", dose = "40 mg", route = "IV", frequency = "q12h", orderedBy = "Dr. Khaled Nasser", sourceLabel = "Doctor Call", isWrittenOnPaperSheet = false, createdAt = now - 15 * min))
        medDao.insert(MedicationEntity(patientId = p501, sheetType = MedicationSheetType.ONCE_SHEET, drugName = "Lasix (Furosemide)", dose = "40 mg", route = "IV", frequency = "ONCE", indication = "Pulmonary congestion + BP 168/98", orderedBy = "Dr. Khaled Nasser", sourceLabel = "Doctor Call", isWrittenOnPaperSheet = false, isAdministered = true, administeredAt = now - 12 * min, createdAt = now - 15 * min))
        orderDao.insert(ClinicalOrderEntity(patientId = p501, category = OrderCategory.LAB, title = "High-Sensitivity Troponin I + K+ & Creatinine", details = "STAT repeat after chest tightness", urgency = OrderUrgency.STAT, status = OrderStatus.IN_PROGRESS, orderedBy = "Dr. Khaled Nasser", isWrittenOnPaperForm = true, createdAt = now - 15 * min))
        orderDao.insert(ClinicalOrderEntity(patientId = p501, category = OrderCategory.RADIOLOGY, title = "12-Lead ECG + Portable CXR", details = "Compare with ICU discharge ECG", urgency = OrderUrgency.STAT, status = OrderStatus.ORDERED, orderedBy = "Dr. Khaled Nasser", isWrittenOnPaperForm = false, createdAt = now - 15 * min))
        eventDao.insert(ClinicalEventEntity(patientId = p501, eventType = EventType.COMPLICATION, severity = EventSeverity.CRITICAL, title = "Chest tightness + BP spike 168/98 + SpO2 93%", details = "Patient complained of retrosternal heaviness, mild tachypnea. Increased NC to 3L/min.", createdAt = now - 20 * min))
        eventDao.insert(ClinicalEventEntity(patientId = p501, eventType = EventType.DOCTOR_CALL, severity = EventSeverity.CRITICAL, title = "Called Consultant — Urgent BP & Chest Tightness", contactedPerson = "Dr. Khaled Nasser", contactMode = "Phone Call", details = "Reported BP 168/98, HR 108, SpO2 93%, basal creps.", doctorResponse = "Give Lasix 40mg IV STAT (Once) & start q12h, order STAT ECG + Troponin + K+, recheck BP & SpO2 in 45 min. Call back immediately if pain persists.", createdAt = now - 15 * min))
        taskDao.insert(WardTaskEntity(patientId = p501, floorNumber = 5, roomNumber = 501, title = "Recheck BP, HR & SpO2 post-Lasix", details = "Target SBP < 145 and SpO2 >= 95%. Notify Dr. Khaled if unchanged.", category = TaskCategory.VITALS_FOLLOWUP, isUrgent = true, dueAt = now + 25 * min))

        // Room 502: WATCH — General Surgery Post-Op D0 (Just returned from OR!)
        val p502 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 502, isDemo = true,
                fullName = "فاطمة السيد إبراهيم", age = 48, gender = Gender.FEMALE, mrn = "AND-50219",
                specialty = Specialty.GENERAL_SURGERY,
                attendingDoctorName = "Dr. Hany El-Sayed", attendingDoctorPhone = "01001234502",
                residentName = "Dr. Youssef Adel", residentPhone = "01119876502",
                primaryDiagnosis = "Post-Op D0 Laparoscopic Cholecystectomy",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.POST_OP,
                comorbidities = "Controlled HTN", isNpo = true,
                chiefComplaint = "Returned from OR 40 minutes ago following elective Lap Cholecystectomy.",
                physicalExam = "Drowsy but easily arousable (GCS 15), abdomen soft with clean port dressings, subhepatic drain minimal serosanguinous.",
                drainsNotes = "Subhepatic drain: 25 ml serosanguinous", ivAccess = "18G Lt Hand",
                isSurgicalCase = true, procedureName = "Laparoscopic Cholecystectomy",
                surgeonName = "Dr. Hany El-Sayed", anesthesiaType = "General Anesthesia",
                sentToOrAt = now - 3 * hr,
                returnedFromOrAt = now - 40 * min,
                postOpSummary = "Uncomplicated lap chole. Keep NPO 6 hours then sips. Transcribe post-op antibiotics, PPI, analgesia & IV fluids.",
                preOpNpoChecked = true, preOpConsentChecked = true, preOpLabsEcgChecked = true, preOpIvMedsChecked = true, preOpFileReady = true,
                postOpVitalsDone = true, postOpDrugSheetDone = false, postOpOnceSheetDone = true, postOpFluidsPlanDone = false,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = false, vitalsChartUpdated = true,
                admittedAt = now - 8 * hr, updatedAt = now - 35 * min
            )
        )
        addVital(p502, 35 * min, 128, 78, 86, 98, OxygenSupport.ROOM_AIR, temp = 36.6f, rr = 16, pain = 4)
        medDao.insert(MedicationEntity(patientId = p502, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Ceftriaxone", dose = "1 g", route = "IV", frequency = "q12h", orderedBy = "Dr. Hany El-Sayed", sourceLabel = "Post-Op", isWrittenOnPaperSheet = false, createdAt = now - 30 * min))
        medDao.insert(MedicationEntity(patientId = p502, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Perfalgan (Paracetamol)", dose = "1 g", route = "IV", frequency = "q8h", orderedBy = "Dr. Hany El-Sayed", sourceLabel = "Post-Op", isWrittenOnPaperSheet = false, createdAt = now - 30 * min))
        medDao.insert(MedicationEntity(patientId = p502, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Controloc (Pantoprazole)", dose = "40 mg", route = "IV", frequency = "OD", orderedBy = "Dr. Hany El-Sayed", sourceLabel = "Post-Op", isWrittenOnPaperSheet = false, createdAt = now - 30 * min))
        medDao.insert(MedicationEntity(patientId = p502, sheetType = MedicationSheetType.ONCE_SHEET, drugName = "Ketolac (Ketorolac)", dose = "30 mg", route = "IV", frequency = "ONCE", indication = "Immediate post-op port-site pain", orderedBy = "Dr. Hany El-Sayed", sourceLabel = "Post-Op", isWrittenOnPaperSheet = true, isAdministered = true, administeredAt = now - 28 * min, createdAt = now - 30 * min))
        eventDao.insert(ClinicalEventEntity(patientId = p502, eventType = EventType.POST_OP_RETURN, severity = EventSeverity.INFO, title = "Returned from OR — Post-Op Orders Received", details = "Stable recovery. Needs regular post-op Drug Sheet & IV fluid orders copied to paper chart.", createdAt = now - 40 * min))
        taskDao.insert(WardTaskEntity(patientId = p502, floorNumber = 5, roomNumber = 502, title = "Transcribe Post-Op Drug Sheet & IV Fluids on paper", details = "Ceftriaxone, Perfalgan, Controloc + Ringer/Saline q8h.", category = TaskCategory.POST_OP_CHECK, isUrgent = true, dueAt = now + 15 * min))

        // Room 503: WATCH — Internal Medicine (Uncontrolled DM + Allergy)
        val p503 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 503, isDemo = true,
                fullName = "محمد حسين علي", age = 58, gender = Gender.MALE, mrn = "AND-50307",
                specialty = Specialty.INTERNAL_MEDICINE,
                attendingDoctorName = "Dr. Tamer Mostafa", attendingDoctorPhone = "01001234503",
                residentName = "Dr. Omar Tarek", residentPhone = "01119876501",
                primaryDiagnosis = "Uncontrolled T2DM + Right Foot Cellulitis",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.ADMITTED,
                allergies = "Sulfonamides", comorbidities = "DM Type 2, HTN, Mild CKD",
                chiefComplaint = "Hyperglycemia (RBS 360 on admission) with tender erythematous right dorsum of foot.",
                ivAccess = "20G Lt Forearm",
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 26 * hr, updatedAt = now - 1 * hr
            )
        )
        addVital(p503, 5 * hr, 138, 84, 92, 97, temp = 37.9f, rr = 18, rbs = 312)
        addVital(p503, 1 * hr, 134, 80, 88, 98, temp = 37.6f, rr = 17, rbs = 268)
        medDao.insert(MedicationEntity(patientId = p503, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Unasyn (Ampicillin/Sulbactam)", dose = "1.5 g", route = "IV", frequency = "q8h", orderedBy = "Dr. Tamer Mostafa", isWrittenOnPaperSheet = true))
        medDao.insert(MedicationEntity(patientId = p503, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Insulin Actrapid Sliding Scale", dose = "Per RBS", route = "SC", frequency = "q6h", orderedBy = "Dr. Tamer Mostafa", isWrittenOnPaperSheet = true))
        orderDao.insert(ClinicalOrderEntity(patientId = p503, category = OrderCategory.LAB, title = "CBC + CRP + HbA1c + Creatinine", urgency = OrderUrgency.ROUTINE, status = OrderStatus.RESULT_READY, orderedBy = "Dr. Tamer Mostafa", isWrittenOnPaperForm = true, resultSummary = "WBC 13.8k, CRP 68, Cr 1.5, HbA1c 10.4%"))
        orderDao.insert(ClinicalOrderEntity(patientId = p503, category = OrderCategory.RADIOLOGY, title = "Arterial & Venous Doppler Rt Lower Limb", urgency = OrderUrgency.ROUTINE, status = OrderStatus.IN_PROGRESS, orderedBy = "Dr. Tamer Mostafa", isWrittenOnPaperForm = true))
        eventDao.insert(ClinicalEventEntity(patientId = p503, eventType = EventType.DOCTOR_VISIT, severity = EventSeverity.INFO, title = "Morning Round — Dr. Tamer Mostafa", contactedPerson = "Dr. Tamer Mostafa", contactMode = "In-Person Round", doctorResponse = "Continue IV Unasyn, strict q4h RBS chart, follow up Lower Limb Doppler.", createdAt = now - 3 * hr))
        taskDao.insert(WardTaskEntity(patientId = p503, floorNumber = 5, roomNumber = 503, title = "Check q4h RBS & adjust Actrapid dose", details = "Last RBS was 268 mg/dL 1h ago.", category = TaskCategory.VITALS_FOLLOWUP, dueAt = now + 90 * min))

        // Room 504: IN OR — Urology
        val p504 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 504, isDemo = true,
                fullName = "طارق جمال مصطفى", age = 52, gender = Gender.MALE, mrn = "AND-50412",
                specialty = Specialty.UROLOGY,
                attendingDoctorName = "Dr. Sherif Abdelrahman", attendingDoctorPhone = "01001234504",
                residentName = "Dr. Salma Hesham", residentPhone = "01119876503",
                primaryDiagnosis = "Left Lower Ureteric Stone (8mm) — URS + DJ Stent",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.IN_OR,
                isNpo = true, isSurgicalCase = true,
                procedureName = "Ureteroscopy (URS) + Laser Lithotripsy + DJ Stent",
                surgeonName = "Dr. Sherif Abdelrahman", scheduledOrTime = "In OR",
                sentToOrAt = now - 90 * min,
                preOpNpoChecked = true, preOpConsentChecked = true, preOpLabsEcgChecked = true, preOpIvMedsChecked = true, preOpFileReady = true,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 7 * hr, updatedAt = now - 45 * min
            )
        )
        addVital(p504, 3 * hr, 124, 78, 76, 99, temp = 36.7f, rr = 16)
        eventDao.insert(ClinicalEventEntity(patientId = p504, eventType = EventType.PROCEDURE, severity = EventSeverity.INFO, title = "Transferred to OR — URS + DJ Stent", details = "Pre-op checklist 100% completed, prophylactic Ceftriaxone 1g IV given.", createdAt = now - 90 * min))
        taskDao.insert(WardTaskEntity(patientId = p504, floorNumber = 5, roomNumber = 504, title = "Await OR Return & Sheet Post-Op Orders", details = "Check hematuria/Foley output, post-op vitals, and transcribe Drug & Once sheets.", category = TaskCategory.POST_OP_CHECK, isUrgent = true, dueAt = now + 40 * min))

        // Room 505: STABLE — OB/GYN (with Rh Negative Anti-D Flag + LMP -> GA & EDD demo!)
        val p505 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 505, isDemo = true,
                fullName = "مريم أشرف حسن", age = 29, gender = Gender.FEMALE, mrn = "AND-50590",
                specialty = Specialty.OB_GYN,
                attendingDoctorName = "Dr. Mona El-Gamal", attendingDoctorPhone = "01001234505",
                primaryDiagnosis = "Post-Cesarean Section Day 1 (Rh- Mother • Check Anti-D)",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.POST_OP,
                bloodGroupRh = "O-",
                lmpDateIso = com.andalushospital.warddoctor.domain.ObstetricCalculator.defaultLmpWeeksAgo(38, 2),
                obstetricSummary = "G2 P1+0 (1 C/S)",
                obGravida = 2,
                obNvdCount = 0,
                obCsCount = 1,
                obAbortionCount = 0,
                obLiquorLeak = false,
                obVaginalBleeding = false,
                obAbdominalPain = false,
                obFetalMovement = "Good",
                obNotes = "Delivered healthy baby via LSCS; confirm baby Rh & give Anti-D 300mcg IM within 72h if baby Rh+.",
                isSurgicalCase = true, procedureName = "Lower Segment Cesarean Section (LSCS)",
                surgeonName = "Dr. Mona El-Gamal", anesthesiaType = "Spinal Anesthesia",
                postOpVitalsDone = true, postOpDrugSheetDone = true, postOpOnceSheetDone = true, postOpFluidsPlanDone = true, postOpLabsOrdered = true,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 22 * hr, updatedAt = now - 2 * hr
            )
        )
        addVital(p505, 2 * hr, 114, 72, 82, 99, temp = 36.8f, rr = 16, pain = 2)
        medDao.insert(MedicationEntity(patientId = p505, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Augmentin", dose = "1.2 g", route = "IV", frequency = "q12h", orderedBy = "Dr. Mona El-Gamal", isWrittenOnPaperSheet = true))
        medDao.insert(MedicationEntity(patientId = p505, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Perfalgan", dose = "1 g", route = "IV", frequency = "q8h", orderedBy = "Dr. Mona El-Gamal", isWrittenOnPaperSheet = true))
        orderDao.insert(ClinicalOrderEntity(patientId = p505, category = OrderCategory.LAB, title = "Post-Op CBC (Day 1 Hb Check)", urgency = OrderUrgency.ROUTINE, status = OrderStatus.IN_PROGRESS, orderedBy = "Dr. Mona El-Gamal", isWrittenOnPaperForm = true))

        // Room 506: WATCH — Orthopedics Pre-Op (Blood Transfusion Start->End demo!)
        val p506 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 506, isDemo = true,
                fullName = "خالد سمير فتحي", age = 71, gender = Gender.MALE, mrn = "AND-50644",
                specialty = Specialty.ORTHOPEDICS,
                attendingDoctorName = "Dr. Ashraf Fathy", attendingDoctorPhone = "01001234506",
                primaryDiagnosis = "Right Neck of Femur Fracture (ORIF Planned)",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.PRE_OP,
                comorbidities = "HTN, Mild Anemia", isNpo = true, isFallRisk = true,
                isSurgicalCase = true, procedureName = "Right Bipolar Hemiarthroplasty",
                surgeonName = "Dr. Ashraf Fathy", scheduledOrTime = "Tomorrow 09:00 AM",
                preOpNpoChecked = true, preOpConsentChecked = true, preOpLabsEcgChecked = true, preOpBloodReserved = false, preOpFileReady = false,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 14 * hr, updatedAt = now - 1 * hr
            )
        )
        addVital(p506, 90 * min, 136, 82, 84, 97, temp = 36.7f, rr = 17, pain = 3)
        orderDao.insert(ClinicalOrderEntity(patientId = p506, category = OrderCategory.BLOOD, title = "1 Unit Packed RBCs (O+) Transfused", details = "Pre-op Hb 8.6 g/dL • No transfusion reaction", urgency = OrderUrgency.URGENT, status = OrderStatus.COMPLETED, orderedBy = "Dr. Ashraf Fathy", isWrittenOnPaperForm = true, startedAt = now - 4 * hr, completedAt = now - 90 * min, createdAt = now - 5 * hr))
        orderDao.insert(ClinicalOrderEntity(patientId = p506, category = OrderCategory.BLOOD, title = "2 Units Packed RBCs — Group & Cross-Match", details = "Reserve for OR tomorrow morning", urgency = OrderUrgency.URGENT, status = OrderStatus.IN_PROGRESS, orderedBy = "Dr. Ashraf Fathy", isWrittenOnPaperForm = true, createdAt = now - 2 * hr))
        orderDao.insert(ClinicalOrderEntity(patientId = p506, category = OrderCategory.CONSULT, title = "Cardiology & Anesthesia Pre-Op Clearance", details = "71y HTN, needs Echo clearance before OR", urgency = OrderUrgency.URGENT, status = OrderStatus.ORDERED, orderedBy = "Dr. Ashraf Fathy", isWrittenOnPaperForm = false))
        taskDao.insert(WardTaskEntity(patientId = p506, floorNumber = 5, roomNumber = 506, title = "Confirm Blood Bank Cross-Match (2 Units PRBCs)", details = "Must be ready before morning OR list.", category = TaskCategory.BLOOD_FOLLOWUP, isUrgent = true, dueAt = now + 2 * hr))

        // Room 507: WATCH — Post-ICU Pulmonology
        val p507 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 507, isDemo = true,
                fullName = "نادية عبد الله سالم", age = 61, gender = Gender.FEMALE, mrn = "AND-50715",
                specialty = Specialty.POST_ICU, isPostIcu = true,
                attendingDoctorName = "Dr. Walid Mansour", attendingDoctorPhone = "01001234507",
                residentName = "Dr. Omar Tarek", residentPhone = "01119876501",
                primaryDiagnosis = "Post-ICU Acute Exacerbation of COPD",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.ADMITTED,
                comorbidities = "COPD, HTN",
                chiefComplaint = "Transferred from ICU after 48h BiPAP stabilization; productive cough and mild wheezing.",
                admissionSheetWritten = false, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 5 * hr, updatedAt = now - 50 * min
            )
        )
        addVital(p507, 50 * min, 132, 80, 94, 92, OxygenSupport.NASAL_CANNULA, 2f, 37.3f, 22)
        medDao.insert(MedicationEntity(patientId = p507, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Farcolin + Atrovent Nebulizer", dose = "1 amp + 1 ml", route = "Neb", frequency = "q6h", orderedBy = "Dr. Walid Mansour", isWrittenOnPaperSheet = true))
        medDao.insert(MedicationEntity(patientId = p507, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Solu-Medrol", dose = "40 mg", route = "IV", frequency = "q12h", orderedBy = "Dr. Walid Mansour", isWrittenOnPaperSheet = true))
        orderDao.insert(ClinicalOrderEntity(patientId = p507, category = OrderCategory.LAB, title = "Repeat ABG on 2L Nasal Cannula", urgency = OrderUrgency.URGENT, status = OrderStatus.ORDERED, orderedBy = "Dr. Walid Mansour", isWrittenOnPaperForm = false))
        eventDao.insert(ClinicalEventEntity(patientId = p507, eventType = EventType.HANDOVER_NOTE, severity = EventSeverity.WARNING, title = "Post-ICU Target SpO2 88–92% (CO2 Retainer)", details = "Avoid high-flow O2; keep NC 1–2L max.", createdAt = now - 4 * hr))

        // Room 508: STABLE — Internal Medicine (Same consultant Dr. Tamer Mostafa for Rounds demo!)
        val p508 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 508, isDemo = true,
                fullName = "عمر فاروق محمد", age = 45, gender = Gender.MALE, mrn = "AND-50833",
                specialty = Specialty.INTERNAL_MEDICINE,
                attendingDoctorName = "Dr. Tamer Mostafa", attendingDoctorPhone = "01001234503",
                residentName = "Dr. Omar Tarek", residentPhone = "01119876501",
                primaryDiagnosis = "Right Lower Lobe Community-Acquired Pneumonia",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.ADMITTED,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 36 * hr, updatedAt = now - 2 * hr
            )
        )
        addVital(p508, 2 * hr, 118, 74, 80, 97, temp = 37.4f, rr = 18)
        medDao.insert(MedicationEntity(patientId = p508, sheetType = MedicationSheetType.DRUG_SHEET, drugName = "Levofloxacin", dose = "750 mg", route = "IV", frequency = "OD", orderedBy = "Dr. Tamer Mostafa", isWrittenOnPaperSheet = true))

        // Room 509: STABLE — Discharge Planned General Surgery
        val p509 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 509, isDemo = true,
                fullName = "سارة محمود رجب", age = 35, gender = Gender.FEMALE, mrn = "AND-50921",
                specialty = Specialty.GENERAL_SURGERY,
                attendingDoctorName = "Dr. Hany El-Sayed", attendingDoctorPhone = "01001234502",
                residentName = "Dr. Youssef Adel", residentPhone = "01119876502",
                primaryDiagnosis = "Post-Op Day 2 Laparoscopic Appendectomy",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.DISCHARGE_PLANNED,
                isSurgicalCase = true, procedureName = "Laparoscopic Appendectomy",
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true, dischargeSummaryReady = false,
                admittedAt = now - 48 * hr, updatedAt = now - 3 * hr
            )
        )
        addVital(p509, 3 * hr, 112, 70, 74, 99, temp = 36.6f, rr = 15)
        eventDao.insert(ClinicalEventEntity(patientId = p509, eventType = EventType.DOCTOR_VISIT, severity = EventSeverity.INFO, title = "Cleared for Discharge Today", contactedPerson = "Dr. Hany El-Sayed", contactMode = "In-Person Round", doctorResponse = "Tolerating oral diet well, clean wound. Prepare discharge summary & oral Augmentin + analgesia.", createdAt = now - 3 * hr))

        // Room 511: WATCH — Post-ICU Neurology (GCS 13 demo!)
        val p511 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 511, isDemo = true,
                fullName = "إبراهيم توفيق شريف", age = 69, gender = Gender.MALE, mrn = "AND-51109",
                specialty = Specialty.NEUROLOGY, isPostIcu = true,
                attendingDoctorName = "Dr. Amr El-Kholy", attendingDoctorPhone = "01001234508",
                primaryDiagnosis = "Post-ICU Acute Ischemic Stroke (Lt Hemiparesis)",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.ADMITTED,
                comorbidities = "AFib, HTN, DM", isFallRisk = true, isOnAnticoagulant = true,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 18 * hr, updatedAt = now - 2 * hr
            )
        )
        addVital(p511, 2 * hr, 148, 86, 86, 96, temp = 36.9f, rr = 17, rbs = 164, gcs = 13, note = "Mildly drowsy (baseline post-stroke GCS 13)")
        orderDao.insert(ClinicalOrderEntity(patientId = p511, category = OrderCategory.RADIOLOGY, title = "Follow-Up CT Brain (Non-Contrast)", details = "Rule out hemorrhagic transformation after 48h", urgency = OrderUrgency.ROUTINE, status = OrderStatus.FORM_WRITTEN, orderedBy = "Dr. Amr El-Kholy", isWrittenOnPaperForm = true))

        // Room 514: STABLE — Urology
        val p514 = patientDao.insert(
            PatientEntity(
                floorNumber = 5, roomNumber = 514, isDemo = true,
                fullName = "يوسف عادل منصور", age = 63, gender = Gender.MALE, mrn = "AND-51402",
                specialty = Specialty.UROLOGY,
                attendingDoctorName = "Dr. Sherif Abdelrahman", attendingDoctorPhone = "01001234504",
                residentName = "Dr. Salma Hesham", residentPhone = "01119876503",
                primaryDiagnosis = "BPH + Acute Urinary Retention (Post-Obstructive Diuresis Watch)",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.ADMITTED,
                foleyCatheter = "18Fr Foley — Clear urine 180ml/hr",
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true,
                admittedAt = now - 10 * hr, updatedAt = now - 2 * hr
            )
        )
        addVital(p514, 2 * hr, 126, 78, 78, 98, temp = 36.7f, rr = 16)
        orderDao.insert(ClinicalOrderEntity(patientId = p514, category = OrderCategory.LAB, title = "Serum Creatinine + Na/K+", urgency = OrderUrgency.ROUTINE, status = OrderStatus.IN_PROGRESS, orderedBy = "Dr. Sherif Abdelrahman", isWrittenOnPaperForm = true))

        // ==================== SAMPLE OCCUPANCY ON FLOORS 6, 7 & 10 ====================
        val p601 = patientDao.insert(
            PatientEntity(
                floorNumber = 6, roomNumber = 601, isDemo = true,
                fullName = "حسام الدين علي", age = 55, gender = Gender.MALE, mrn = "AND-60110",
                specialty = Specialty.INTERNAL_MEDICINE,
                attendingDoctorName = "Dr. Tamer Mostafa", attendingDoctorPhone = "01001234503",
                primaryDiagnosis = "Acute Gastroenteritis + Mild Dehydration",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.ADMITTED,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true
            )
        )
        addVital(p601, 2 * hr, 110, 70, 90, 98, temp = 37.5f, rr = 17)

        val p605 = patientDao.insert(
            PatientEntity(
                floorNumber = 6, roomNumber = 605, isDemo = true,
                fullName = "هدى مصطفى كامل", age = 41, gender = Gender.FEMALE, mrn = "AND-60522",
                specialty = Specialty.OB_GYN,
                attendingDoctorName = "Dr. Mona El-Gamal", attendingDoctorPhone = "01001234505",
                primaryDiagnosis = "Hyperemesis Gravidarum (14 Weeks)",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.ADMITTED,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true
            )
        )
        addVital(p605, 1 * hr, 102, 66, 98, 99, temp = 36.8f, rr = 16)

        val p702 = patientDao.insert(
            PatientEntity(
                floorNumber = 7, roomNumber = 702, isDemo = true,
                fullName = "مجدي فؤاد زكي", age = 60, gender = Gender.MALE, mrn = "AND-70214",
                specialty = Specialty.GENERAL_SURGERY,
                attendingDoctorName = "Dr. Hany El-Sayed", attendingDoctorPhone = "01001234502",
                primaryDiagnosis = "Inguinal Hernia Repair — Post-Op Day 1",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.POST_OP, isSurgicalCase = true,
                procedureName = "Right Inguinal Mesh Hernioplasty",
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true
            )
        )
        addVital(p702, 2 * hr, 124, 78, 76, 98, temp = 36.8f, rr = 16)

        val p1001 = patientDao.insert(
            PatientEntity(
                floorNumber = 10, roomNumber = 1001, isDemo = true,
                fullName = "عبد العزيز سالم حسن", age = 67, gender = Gender.MALE, mrn = "AND-10018",
                specialty = Specialty.CARDIOLOGY, isPostIcu = true,
                attendingDoctorName = "Dr. Khaled Nasser", attendingDoctorPhone = "01001234501",
                primaryDiagnosis = "Post-ICU Controlled Atrial Fibrillation (VIP Wing)",
                acuity = AcuityLevel.WATCH, careStatus = CareStatus.ADMITTED, isOnAnticoagulant = true,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true
            )
        )
        addVital(p1001, 1 * hr, 130, 80, 92, 97, temp = 36.7f, rr = 17)

        val p1004 = patientDao.insert(
            PatientEntity(
                floorNumber = 10, roomNumber = 1004, isDemo = true,
                fullName = "رانيا شريف محسن", age = 32, gender = Gender.FEMALE, mrn = "AND-10045",
                specialty = Specialty.OB_GYN,
                attendingDoctorName = "Dr. Mona El-Gamal", attendingDoctorPhone = "01001234505",
                primaryDiagnosis = "Post-CS Day 1 (VIP Suite)",
                acuity = AcuityLevel.STABLE, careStatus = CareStatus.POST_OP, isSurgicalCase = true,
                admissionSheetWritten = true, consentSigned = true, initialDrugSheetWritten = true, vitalsChartUpdated = true
            )
        )
        addVital(p1004, 2 * hr, 116, 74, 80, 99, temp = 36.7f, rr = 16)
    }
}
