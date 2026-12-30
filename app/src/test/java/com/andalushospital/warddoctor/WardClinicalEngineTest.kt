package com.andalushospital.warddoctor

import com.andalushospital.warddoctor.ai.GeminiClinicalService
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OxygenSupport
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.ClinicalTimelineBuilder
import com.andalushospital.warddoctor.domain.News2Calculator
import com.andalushospital.warddoctor.domain.News2Risk
import com.andalushospital.warddoctor.domain.SbarHandoverGenerator
import com.andalushospital.warddoctor.domain.VitalAlertEvaluator
import com.andalushospital.warddoctor.domain.VitalAlertThresholds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WardClinicalEngineTest {

    @Test
    fun alAndalusDefaultFloors_exactRoomsLayout() {
        val floors = HospitalTopology.defaultAlAndalusFloors()
        assertEquals(4, floors.size)

        val f5 = floors.first { it.floorNumber == 5 }
        val f6 = floors.first { it.floorNumber == 6 }
        val f7 = floors.first { it.floorNumber == 7 }
        val f10 = floors.first { it.floorNumber == 10 }

        assertEquals(16, f5.roomNumbers.size)
        assertEquals(501, f5.roomNumbers.first())
        assertEquals(516, f5.roomNumbers.last())

        assertEquals(16, f6.roomNumbers.size)
        assertEquals("601–616", f6.roomRangeLabel)

        assertEquals(16, f7.roomNumbers.size)
        assertEquals("701–716", f7.roomRangeLabel)

        assertEquals(11, f10.roomNumbers.size)
        assertEquals(1001, f10.roomNumbers.first())
        assertEquals(1011, f10.roomNumbers.last())
    }

    @Test
    fun news2AndWardGcs_detectsDclAndHypoxemia() {
        val stable = News2Calculator.evaluate(
            bpSystolic = 120, bpDiastolic = 80, heartRate = 78, spo2 = 98, gcs = 15
        )
        assertEquals(0, stable.totalScore)
        assertEquals(News2Risk.LOW, stable.risk)

        val dclPatient = News2Calculator.evaluate(
            bpSystolic = 88, bpDiastolic = 52, heartRate = 125, spo2 = 91,
            oxygenSupport = OxygenSupport.FACE_MASK, gcs = 10
        )
        assertTrue(dclPatient.totalScore >= 7)
        assertEquals(News2Risk.HIGH, dclPatient.risk)
        assertTrue(dclPatient.flags.any { it.contains("DCL") })
    }

    @Test
    fun customVitalThresholds_reactsImmediatelyToDoctorLimits() {
        val vital = VitalSignEntity(
            patientId = 1L,
            bpSystolic = 152,
            bpDiastolic = 92,
            heartRate = 105,
            spo2 = 94,
            gcs = 15
        )
        // Default thresholds (highSbp = 160, lowSpo2 = 93, highHr = 115) -> no alert
        val defaultEval = VitalAlertEvaluator.evaluate(vital, VitalAlertThresholds())
        assertFalse(defaultEval.hasAlert)

        // Doctor tightens thresholds (highSbp = 150, lowSpo2 = 94, highHr = 100) -> triggers 3 red alerts!
        val strictEval = VitalAlertEvaluator.evaluate(
            vital,
            VitalAlertThresholds(highSbp = 150, lowSpo2 = 94, highHr = 100)
        )
        assertTrue(strictEval.hasAlert)
        assertTrue(strictEval.isBpAbnormal)
        assertTrue(strictEval.isSpo2Abnormal)
        assertTrue(strictEval.isHrAbnormal)
        assertEquals(3, strictEval.triggeredFlags.size)
    }

    @Test
    fun clinicalTimeParser_handles24hAndDurations() {
        val ref = 1_700_000_000_000L
        val start = ClinicalTimeUtils.parseClinicalTime("14:30", ref)
        assertNotNull(start)
        val end = ClinicalTimeUtils.parseEndTimeAfter("17:00", start!!, ref)
        assertNotNull(end)
        val formatted = ClinicalTimeUtils.formatTimeRange(start, end)
        assertTrue(formatted.contains("14:30"))
        assertTrue(formatted.contains("17:00"))
        assertTrue(formatted.contains("2h 30m"))
    }

    @Test
    fun unifiedTimelineBuilder_includesOrStayAndBloodDuration() {
        val now = System.currentTimeMillis()
        val patient = PatientEntity(
            id = 10L, floorNumber = 5, roomNumber = 502, fullName = "فاطمة السيد",
            specialty = Specialty.GENERAL_SURGERY, isSurgicalCase = true,
            procedureName = "Lap Chole",
            admittedAt = now - 6 * 3_600_000L,
            sentToOrAt = now - 3 * 3_600_000L,
            returnedFromOrAt = now - 1 * 3_600_000L
        )
        val bloodOrder = ClinicalOrderEntity(
            id = 20L, patientId = 10L, category = OrderCategory.BLOOD,
            title = "1 Unit PRBCs", startedAt = now - 2 * 3_600_000L, completedAt = now - 30 * 60_000L
        )
        val rows = ClinicalTimelineBuilder.build(
            PatientFullChart(patient = patient, orders = listOf(bloodOrder))
        )
        assertTrue(rows.any { it.title.contains("OR Stay") && it.timeLabel.contains("2h") })
        assertTrue(rows.any { it.title.contains("PRBCs") && it.timeLabel.contains("1h 30m") })
    }

    @Test
    fun sbarGenerator_prioritizesCriticalAndPostIcu() {
        val f5 = HospitalTopology.defaultAlAndalusFloors().first()
        val pStable = PatientFullChart(
            PatientEntity(id = 1, floorNumber = 5, roomNumber = 502, fullName = "Stable Pt", acuity = AcuityLevel.STABLE)
        )
        val pCrit = PatientFullChart(
            PatientEntity(id = 2, floorNumber = 5, roomNumber = 510, fullName = "أحمد محمود", specialty = Specialty.CARDIOLOGY, isPostIcu = true, acuity = AcuityLevel.CRITICAL, allergies = "Penicillin")
        )
        val report = SbarHandoverGenerator.generateFloorHandover(
            hospitalName = "Al-Andalus Hospital",
            floor = f5,
            shiftDate = "Wed, 30 Dec 2026",
            shiftLabel = "Day Shift (12h)",
            outgoingDoctor = "Dr. Omar",
            charts = listOf(pStable, pCrit)
        )
        assertTrue(report.contains("AL-ANDALUS HOSPITAL"))
        assertTrue(report.indexOf("Room 510") < report.indexOf("Room 502"))
        assertTrue(report.contains("POST-ICU"))
        assertTrue(report.contains("Penicillin"))
    }

    @Test
    fun geminiParser_extractsVoiceJsonWithTimesAndVerificationFlag() {
        val sampleJson = """
            ```json
            {
              "sourceMode": "VOICE_DICTATION",
              "transcriptOrOcrSummary": "غرفة 501 عم أحمد ضغطه 170 على 100 والجلاسكو 13، ادينا Lasix 40mg IV once الساعة 15:10",
              "globalWarnings": [],
              "roomUpdates": [
                {
                  "roomNumber": 501,
                  "patientName": "أحمد محمود",
                  "vitals": {
                    "bpSystolic": 170,
                    "bpDiastolic": 100,
                    "gcs": 13,
                    "recordedTime": "15:05",
                    "confidence": "HIGH"
                  },
                  "medications": [
                    {
                      "sheetType": "ONCE_SHEET",
                      "drugName": "Lasix",
                      "dose": "40 mg",
                      "route": "IV",
                      "frequency": "ONCE",
                      "givenTime": "15:10",
                      "confidence": "LOW_VERIFY",
                      "warningNote": "Confirm dose on original sheet"
                    }
                  ],
                  "confidence": "HIGH"
                }
              ]
            }
            ```
        """.trimIndent()
        val parsed = GeminiClinicalService().parseExtractionJson(sampleJson, "VOICE_DICTATION")
        assertEquals(1, parsed.roomUpdates.size)
        val u = parsed.roomUpdates.first()
        assertEquals(501, u.roomNumber)
        assertEquals(13, u.vitals?.gcs)
        assertEquals("15:10", u.medications.first().givenTime)
        assertTrue(u.needsVerification)
    }

    @Test
    fun geminiParser_handlesSafeEditsStopMedsAndOrderResultUpdates() {
        val editJson = """
            {
              "sourceMode": "VOICE_DICTATION",
              "transcriptOrOcrSummary": "عدّل غرفة 501 وقّف الـ Clexane وعدّل جرعة Lasix لـ 20mg ونتيجة التروبونين طلعت سلبية",
              "globalWarnings": [],
              "roomUpdates": [
                {
                  "roomNumber": 501,
                  "overwriteExistingFields": true,
                  "careStatus": "IN_ICU",
                  "medicationsToStop": ["Clexane"],
                  "medicationEdits": [
                    { "drugNameMatch": "Lasix", "newDose": "20 mg", "newFrequency": "OD" }
                  ],
                  "orderUpdates": [
                    { "orderTitleMatch": "Troponin", "newStatus": "RESULT_READY", "resultSummary": "Negative (0.01)" }
                  ],
                  "confidence": "HIGH"
                }
              ]
            }
        """.trimIndent()
        val parsed = GeminiClinicalService().parseExtractionJson(editJson, "VOICE_DICTATION")
        val u = parsed.roomUpdates.first()
        assertTrue(u.overwriteExistingFields)
        assertTrue(u.needsVerification)
        assertEquals(listOf("Clexane"), u.medicationsToStop)
        assertEquals("20 mg", u.medicationEdits.first().newDose)
        assertEquals("Negative (0.01)", u.orderUpdates.first().resultSummary)
        assertEquals(
            com.andalushospital.warddoctor.data.model.CareStatus.IN_ICU,
            com.andalushospital.warddoctor.data.model.CareStatus.fromFlexible(u.careStatus)
        )
        assertEquals(
            com.andalushospital.warddoctor.data.model.CareStatus.FROM_ER,
            com.andalushospital.warddoctor.data.model.CareStatus.fromFlexible("طوارئ")
        )
    }

    @Test
    fun obstetricCalculator_computesGaEddRhNegativeAndArabicDigits() {
        val refDate = java.time.LocalDate.of(2026, 12, 30)
        // 15/04/2026 -> 37w + 0d on 2026-12-30; EDD = +280 days = 20 Jan 2027
        val calcEn = com.andalushospital.warddoctor.domain.ObstetricCalculator.calculate("15/04/2026", refDate)
        assertNotNull(calcEn)
        assertEquals(37, calcEn!!.weeks)
        assertEquals(0, calcEn.days)
        assertEquals("20 Jan 2027", calcEn.eddFormatted)
        assertTrue(calcEn.trimesterAndTermLabel.contains("3rd Trimester"))

        // Arabic numerals LMP: ١٥/٠٤/٢٠٢٦
        val calcAr = com.andalushospital.warddoctor.domain.ObstetricCalculator.calculate("١٥/٠٤/٢٠٢٦", refDate)
        assertNotNull(calcAr)
        assertEquals(calcEn.lmpDate, calcAr!!.lmpDate)
        assertEquals(calcEn.eddDate, calcAr.eddDate)

        // Rh Negative detection (EN & AR)
        assertTrue(com.andalushospital.warddoctor.domain.ObstetricCalculator.isRhNegative("O-"))
        assertTrue(com.andalushospital.warddoctor.domain.ObstetricCalculator.isRhNegative("A Rh Negative"))
        assertTrue(com.andalushospital.warddoctor.domain.ObstetricCalculator.isRhNegative("سالب"))
        assertFalse(com.andalushospital.warddoctor.domain.ObstetricCalculator.isRhNegative("O+"))

        // Obstetric formula (Gravida, NVD, C/S, Abortion)
        val formula = com.andalushospital.warddoctor.domain.ObstetricCalculator.formatObstetricFormula(
            gravida = 3, nvdCount = 1, csCount = 1, abortionCount = 1
        )
        assertEquals("G3 P2+1 (1 NVD, 1 C/S)", formula)
    }

    @Test
    fun singlePatientWhatsAppUpdate_includesObGynRhNegGaEddAndSymptoms() {
        val lmpIso = com.andalushospital.warddoctor.domain.ObstetricCalculator.defaultLmpWeeksAgo(38, 2)
        val obPatient = PatientEntity(
            id = 55L,
            floorNumber = 5,
            roomNumber = 505,
            fullName = "مريم أشرف حسن",
            age = 29,
            gender = com.andalushospital.warddoctor.data.model.Gender.FEMALE,
            specialty = Specialty.OB_GYN,
            attendingDoctorName = "Dr. Hanan Mansour",
            primaryDiagnosis = "G2P1 Prev 1 C/S at 38w+2d",
            bloodGroupRh = "O-",
            lmpDateIso = lmpIso,
            obGravida = 2,
            obNvdCount = 0,
            obCsCount = 1,
            obAbortionCount = 0,
            obLiquorLeak = true,
            obAbdominalPain = true,
            obFetalMovement = "Good"
        )
        val vital = VitalSignEntity(
            patientId = 55L,
            bpSystolic = 128,
            bpDiastolic = 82,
            heartRate = 86,
            spo2 = 99,
            gcs = 15
        )
        val msg = SbarHandoverGenerator.generateSinglePatientWhatsAppUpdate(
            floorTitle = "5th Floor",
            chart = PatientFullChart(patient = obPatient, vitals = listOf(vital))
        )
        assertTrue(msg.contains("Room 505"))
        assertTrue(msg.contains("Rh NEGATIVE (O-)"))
        assertTrue(msg.contains("Anti-D"))
        assertTrue(msg.contains("G2 P1+0 (1 C/S)"))
        assertTrue(msg.contains("GA 38w+2d"))
        assertTrue(msg.contains("EDD"))
        assertTrue(msg.contains("Liquor Leak (+)"))
        assertTrue(msg.contains("Abd Pain/Labor (+)"))
        assertTrue(msg.contains("Fetal Mvmt: Good"))
    }
}
