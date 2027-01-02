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

    @Test
    fun geminiService_picksFastFlashFallbackOverHeavyModels() {
        val discovered = listOf("gemini-4-hydrogen", "gemini-flash-latest", "gemini-flash-lite-latest", "gemini-3.8-flash")
        val fallback = GeminiClinicalService.pickFastFallbackModel(discovered, "gemini-4-hydrogen")
        assertEquals("gemini-flash-lite-latest", fallback)

        val fallbackWhenPrimaryLite = GeminiClinicalService.pickFastFallbackModel(discovered, "gemini-flash-lite-latest")
        assertEquals("gemini-flash-latest", fallbackWhenPrimaryLite)
    }

    @Test
    fun geminiService_parsesAlAndalusSbarNarcoticAndBloodForms() {
        val service = GeminiClinicalService()
        val raw = """
            {
              "sourceMode": "PAPER_SCAN",
              "transcriptOrOcrSummary": "تسليم وتسلم الأطباء + تذكرة صرف أدوية مخدرة + طلب نقل دم",
              "globalWarnings": [],
              "roomUpdates": [
                {
                  "roomNumber": 615,
                  "patientName": "هبة الله سعيد محمد رجب",
                  "age": 38,
                  "gender": "FEMALE",
                  "specialty": "GENERAL_SURGERY",
                  "attendingDoctor": "أ.د/ وائل لطفي",
                  "diagnosis": "Post bowel resection 1w ago, vomiting & nausea",
                  "isNpo": true,
                  "linesDrainsNote": "U.C, Ryle, Colostomy",
                  "orders": [
                    { "category": "LAB", "title": "CBC morning", "urgency": "ROUTINE" },
                    { "category": "BLOOD", "title": "1 Unit Packed RBCs + 1 Unit FFP (Cross-Match)", "urgency": "URGENT" }
                  ],
                  "medications": [
                    { "sheetType": "ONCE_SHEET", "drugName": "Nalbuphine", "dose": "1 ampoule", "route": "IV", "frequency": "ONCE", "indication": "Controlled / Narcotic Ticket" }
                  ],
                  "tasks": [
                    { "title": "متابعة العلامات الحيوية", "category": "VITALS_FOLLOWUP", "isUrgent": false }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = service.parseExtractionJson(raw, "PAPER_SCAN")
        assertEquals(1, parsed.roomUpdates.size)
        val u = parsed.roomUpdates.first()
        assertEquals(615, u.roomNumber)
        assertEquals("أ.د/ وائل لطفي", u.attendingDoctor)
        assertTrue(u.isNpo == true)
        assertEquals(2, u.orders.size)
        assertEquals("BLOOD", u.orders[1].category)
        assertEquals("ONCE_SHEET", u.medications.first().sheetType)
        assertEquals("Nalbuphine", u.medications.first().drugName)
    }

    @Test
    fun arabicL10n_translatesStaticAndDynamicClinicalLabelsWhileKeepingMedicalTerms() {
        val prev = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
        try {
            com.andalushospital.warddoctor.ui.i18n.L10n.isArabic = true
            assertEquals("الدور الخامس", com.andalushospital.warddoctor.ui.i18n.L10n.tr("5th Floor"))
            assertEquals("الكل (11)", com.andalushospital.warddoctor.ui.i18n.L10n.tr("All (11)"))
            assertEquals("غرفة 501 — العلامات", com.andalushospital.warddoctor.ui.i18n.L10n.tr("Room 501 — Vitals"))
            assertEquals("3 ورق لم يُكتب", com.andalushospital.warddoctor.ui.i18n.L10n.tr("3 Paper Pending"))
            assertEquals("التوقيع باسم النائب: Dr. Karim", com.andalushospital.warddoctor.ui.i18n.L10n.tr("Sign under: Dr. Karim"))
            assertEquals("مستشفى الأندلس • 11/16 غرفة • 7 ورق", com.andalushospital.warddoctor.ui.i18n.L10n.tr("Al-Andalus Hospital • 11/16 rooms • 7 paper"))
            // Medical drug names stay English!
            assertEquals("Lasix 40mg IV ONCE", com.andalushospital.warddoctor.ui.i18n.L10n.tr("Lasix 40mg IV ONCE"))
        } finally {
            com.andalushospital.warddoctor.ui.i18n.L10n.isArabic = prev
        }
    }

    @Test
    fun geminiService_sanitizesMessyHandwrittenLlmJsonTypesWithoutCrashing() {
        val service = GeminiClinicalService()
        val messy = """
            ```json
            {
              "sourceMode": "PAPER_SCAN",
              "transcriptOrOcrSummary": "تذكرة مخدر غرفة ٧١٥",
              "globalWarnings": null,
              "roomUpdates": [
                {
                  "roomNumber": "٧١٥",
                  "age": "٤٥ سنة",
                  "isNpo": "true",
                  "vitals": {
                    "bpSystolic": "110",
                    "bpDiastolic": "60",
                    "spo2": "84%",
                    "temperature": "٣٧٫٤°C",
                    "oxygenLiters": "unknown",
                    "gcs": "15"
                  },
                  "medications": null,
                  "orders": null,
                  "events": null,
                  "tasks": [
                    { "title": "متابعة الأكسجين", "dueInMinutes": "30 min", "isUrgent": "yes" }
                  ]
                }
              ]
            }
            ```
        """.trimIndent()
        val parsed = service.parseExtractionJson(messy, "PAPER_SCAN")
        assertEquals(1, parsed.roomUpdates.size)
        val u = parsed.roomUpdates.first()
        assertEquals(715, u.roomNumber)
        assertEquals(45, u.age)
        assertEquals(true, u.isNpo)
        assertEquals(110, u.vitals?.bpSystolic)
        assertEquals(84, u.vitals?.spo2)
        assertEquals(37.4f, u.vitals?.temperature)
        assertEquals(null, u.vitals?.oxygenLiters)
        assertEquals(30, u.tasks.first().dueInMinutes)
        assertEquals(true, u.tasks.first().isUrgent)
    }

    @Test
    fun streamThoughtAccumulator_separatesSplitThinkTagsAndReasoningFields() {
        val deltas = mutableListOf<String>()
        var lastOutChars = 0
        val acc = com.andalushospital.warddoctor.ai.StreamThoughtAccumulator(
            onThinkingDelta = { deltas.add(it) },
            onOutputChars = { lastOutChars = it }
        )
        // Simulate SSE chunks splitting <think> and </think> across chunk boundaries!
        acc.appendContent("<thi")
        acc.appendContent("nk>Checking Room 615 ")
        acc.appendContent("BP 140/90</th")
        acc.appendContent("ink>{\"roomNumber\":615}")
        acc.appendReasoning(" + verified dose")
        acc.finish()

        assertEquals("Checking Room 615 BP 140/90 + verified dose", acc.thinkingText)
        assertEquals("{\"roomNumber\":615}", acc.outputText)
        assertTrue(deltas.isNotEmpty())
        assertTrue(lastOutChars > 0)
    }

    @Test
    fun openAiAndGeminiSseParsers_extractLiveThoughtTokensSeparatelyFromJson() {
        val gemini = GeminiClinicalService()
        val thoughts = StringBuilder()
        val out = StringBuilder()
        val line1 = """data: {"candidates":[{"content":{"parts":[{"text":"Reading room 501...","thought":true}]}}]}"""
        val line2 = """data: {"candidates":[{"content":{"parts":[{"text":"{\"ok\":true}","thought":false}]}}]}"""
        gemini.parseGeminiSseLine(line1, thoughts, out, null, null)
        gemini.parseGeminiSseLine(line2, thoughts, out, null, null)
        assertEquals("Reading room 501...", thoughts.toString())
        assertEquals("{\"ok\":true}", out.toString())

        val openAi = com.andalushospital.warddoctor.ai.OpenAiCompatibleAiService()
        val acc = com.andalushospital.warddoctor.ai.StreamThoughtAccumulator()
        openAi.parseSseDataLine("""data: {"choices":[{"delta":{"reasoning_content":"Verifying Lasix dose"}}]}""", acc)
        openAi.parseSseDataLine("""data: {"choices":[{"delta":{"content":"{\"room\":501}"}}]}""", acc)
        acc.finish()
        assertEquals("Verifying Lasix dose", acc.thinkingText)
        assertEquals("{\"room\":501}", acc.outputText)
    }

    @Test
    fun geminiFastCandidateChain_prioritizesFastFlashAliasesAheadOfSlowModels() {
        val userKeyModels = listOf(
            "gemini-pro-latest",
            "gemini-flash-latest",
            "gemini-flash-lite-latest",
            "gemini-4-helium",
            "gemini-4-neon",
            "gemini-4-carbon"
        )
        val chain = GeminiClinicalService.buildFastCandidateChain("gemini-3.8-flash", userKeyModels, maxCandidates = 4)
        assertEquals("gemini-3.8-flash", chain[0])
        assertEquals("gemini-flash-lite-latest", chain[1])
        assertEquals("gemini-flash-latest", chain[2])
        assertEquals("gemini-4-neon", chain[3])
    }

    @Test
    fun clinicalAiRouter_failsOverAutomaticallyFromGemini503ToGroq() = kotlinx.coroutines.runBlocking {
        val router = com.andalushospital.warddoctor.ai.ClinicalAiRouter()
        val chain = listOf(
            com.andalushospital.warddoctor.ai.ProviderSlotConfig(
                provider = com.andalushospital.warddoctor.ai.AiProvider.GEMINI,
                apiKey = "AIzaSyTestKey12345678",
                model = "gemini-flash-latest"
            ),
            com.andalushospital.warddoctor.ai.ProviderSlotConfig(
                provider = com.andalushospital.warddoctor.ai.AiProvider.GROQ,
                apiKey = "gsk_TestKey1234567890",
                model = "meta-llama/llama-4-scout-17b-16e-instruct"
            )
        )
        val stepLogs = mutableListOf<String>()
        val thoughtBuf = StringBuilder()

        val outcome = router.runFailoverChain(
            chain = chain,
            initialLog = "📄 تجهيز ورقة الدخول...",
            onProgress = { p ->
                p.stepLogEntry?.let { stepLogs.add(it) }
                p.thinkingDelta?.let { thoughtBuf.append(it) }
            }
        ) { slot, emitStep, emitThinking, emitChars ->
            if (slot.provider == com.andalushospital.warddoctor.ai.AiProvider.GEMINI) {
                throw IllegalStateException("Gemini API Error (503): This model is currently experiencing high demand.")
            }
            emitStep("قراءة ورقة الدخول عبر Groq Vision...")
            emitThinking("Detected Room 615, BP 140/90, Lasix 40mg IV")
            emitChars(128)
            Triple("PARSED_OK", "Detected Room 615", slot.effectiveModel)
        }

        assertTrue(outcome.isSuccess)
        val data = outcome.getOrThrow()
        assertEquals(com.andalushospital.warddoctor.ai.AiProvider.GROQ, data.usedProvider)
        assertEquals("PARSED_OK", data.data)
        assertTrue(stepLogs.any { it.contains("تحويل تلقائي إلى Groq") })
        assertTrue(thoughtBuf.toString().contains("Room 615"))
    }

    @Test
    fun clinicalJsonParser_extractsEveryPatientDetailIncludingDoctorVitalsObGynAndSurgery() {
        val service = GeminiClinicalService()
        val fullJson = """
            {
              "sourceMode": "PAPER_SCAN",
              "transcriptOrOcrSummary": "ورقة دخول كاملة غرفة 615 حالة أ.د/ كريم نصار",
              "roomUpdates": [
                {
                  "roomNumber": "٦١٥",
                  "patientName": "مريم حسن السيد",
                  "age": "29Y",
                  "gender": "FEMALE",
                  "mrn": "MRN-88412",
                  "specialty": "OB_GYN",
                  "attendingDoctor": "Prof. Dr. Karim Nassar",
                  "attendingDoctorPhone": "01012345678",
                  "residentDoctor": "Dr. Salma Ahmed",
                  "diagnosis": "38w PG + PROM — Scheduled C/S",
                  "careStatus": "PRE_OP",
                  "acuity": "WATCH",
                  "allergies": "Sulfa",
                  "isNpo": "true",
                  "isOnAnticoagulant": "false",
                  "bloodGroupRh": "O-",
                  "lmpDateIso": "08/04/2026",
                  "obGravida": "2",
                  "obNvdCount": "0",
                  "obCsCount": "1",
                  "obAbortionCount": "0",
                  "obLiquorLeak": "true",
                  "obFetalMovement": "Good",
                  "chiefComplaint": "Leaking liquor since 4 hours",
                  "ivAccess": "18G R forearm",
                  "foleyCatheter": "Foley 16Fr inserted",
                  "isSurgicalCase": "true",
                  "procedureName": "Lower Segment C/S",
                  "surgeonName": "Prof. Dr. Karim Nassar",
                  "anesthesiaType": "Spinal",
                  "admissionSheetWritten": "true",
                  "vitals": {
                    "bpSystolic": "125",
                    "bpDiastolic": "80",
                    "heartRate": "92",
                    "spo2": "98%",
                    "temperature": "٣٧٫١",
                    "rbs": "105",
                    "gcs": "15",
                    "recordedTime": "14:00"
                  },
                  "vitalsList": [
                    {
                      "bpSystolic": 130,
                      "bpDiastolic": 82,
                      "heartRate": 96,
                      "recordedTime": "16:00"
                    }
                  ],
                  "medications": [
                    { "sheetType": "ONCE_SHEET", "drugName": "Cefotaxime", "dose": "1g", "route": "IV", "frequency": "ONCE" }
                  ],
                  "orders": [
                    { "category": "BLOOD", "title": "Reserve 1 Unit PRBCs O-", "urgency": "URGENT" }
                  ],
                  "tasks": [
                    { "title": "Give Anti-D post-delivery", "isUrgent": "true", "dueInMinutes": "60" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = service.parseExtractionJson(fullJson, "PAPER_SCAN")
        assertEquals(1, parsed.roomUpdates.size)
        val u = parsed.roomUpdates.first()
        assertEquals(615, u.roomNumber)
        assertEquals("مريم حسن السيد", u.patientName)
        assertEquals("MRN-88412", u.mrn)
        assertEquals("Prof. Dr. Karim Nassar", u.attendingDoctor)
        assertEquals("01012345678", u.attendingDoctorPhone)
        assertEquals("Dr. Salma Ahmed", u.residentDoctor)
        assertEquals("O-", u.bloodGroupRh)
        assertEquals(2, u.obGravida)
        assertEquals(1, u.obCsCount)
        assertEquals(true, u.obLiquorLeak)
        assertEquals("18G R forearm", u.ivAccess)
        assertEquals("Lower Segment C/S", u.procedureName)
        assertEquals("Spinal", u.anesthesiaType)
        assertEquals(true, u.admissionSheetWritten)
        assertEquals(2, u.allVitals().size)
        assertEquals(125, u.allVitals()[0].bpSystolic)
        assertEquals(130, u.allVitals()[1].bpSystolic)
        assertTrue(u.hasIdentityOrStatusData)
        assertTrue(u.hasObGynOrBloodData)
        assertTrue(u.hasHistoryExamOrLinesData)
        assertTrue(u.hasSurgicalOrData)
        assertTrue(u.hasPaperFlagsData)
    }

    @Test
    fun geminiHeavyModelDetection_recognizesHeliumHydrogenCarbonAndPro() {
        assertTrue(GeminiClinicalService.isHeavyReasoningModel("gemini-4-helium"))
        assertTrue(GeminiClinicalService.isHeavyReasoningModel("gemini-4-hydrogen"))
        assertTrue(GeminiClinicalService.isHeavyReasoningModel("gemini-4-carbon"))
        assertTrue(GeminiClinicalService.isHeavyReasoningModel("gemini-pro-latest"))
        assertTrue(GeminiClinicalService.isHeavyReasoningModel("gemini-2.5-pro"))
        assertFalse(GeminiClinicalService.isHeavyReasoningModel("gemini-flash-latest"))
        assertFalse(GeminiClinicalService.isHeavyReasoningModel("gemini-flash-lite-latest"))

        val userModels = listOf(
            "gemini-4-hydrogen", "gemini-4-helium", "gemini-pro-latest",
            "gemini-flash-latest", "gemini-flash-lite-latest"
        )
        val proChain = GeminiClinicalService.buildFastCandidateChain("gemini-4-hydrogen", userModels, maxCandidates = 4)
        assertEquals("gemini-4-hydrogen", proChain[0])
        assertEquals("gemini-4-helium", proChain[1])
        assertEquals("gemini-pro-latest", proChain[2])
        assertEquals("gemini-flash-latest", proChain[3])
    }

    @Test
    fun multiPageOcrMerger_combinesSameRoomAndIsolatesDifferentRooms() {
        val page1 = com.andalushospital.warddoctor.ai.AiExtractionResult(
            sourceMode = "PAPER_SCAN",
            transcriptOrOcrSummary = "Page 1 handover",
            roomUpdates = listOf(
                com.andalushospital.warddoctor.ai.AiRoomUpdate(
                    roomNumber = 1004,
                    patientName = "شاهد شاكر إبراهيم",
                    attendingDoctor = "أ.د/ مأمون سرحان",
                    diagnosis = "Rt side Ischemic stroke",
                    isNpo = true,
                    tasks = listOf(com.andalushospital.warddoctor.ai.AiTaskDraft(title = "ضغطها عالي"))
                ),
                com.andalushospital.warddoctor.ai.AiRoomUpdate(
                    roomNumber = 1005,
                    patientName = "أميرة سعيد",
                    attendingDoctor = "أ.د/ وحيد شومان",
                    diagnosis = "Pneumonia"
                )
            )
        )
        val page2 = com.andalushospital.warddoctor.ai.AiExtractionResult(
            sourceMode = "PAPER_SCAN",
            transcriptOrOcrSummary = "Page 2 orders",
            roomUpdates = listOf(
                com.andalushospital.warddoctor.ai.AiRoomUpdate(
                    roomNumber = 1004,
                    vitals = com.andalushospital.warddoctor.ai.AiVitalDraft(bpSystolic = 170, bpDiastolic = 100, spo2 = 96),
                    orders = listOf(com.andalushospital.warddoctor.ai.AiOrderDraft(category = "CONSULT", title = "مرور دكتور العلاج الطبيعي"))
                ),
                com.andalushospital.warddoctor.ai.AiRoomUpdate(
                    roomNumber = 1011,
                    patientName = "خلود محمد بدوي",
                    attendingDoctor = "أ.د/ وحيد شومان",
                    ivAccess = "Nasal 2L"
                )
            )
        )

        val merged = com.andalushospital.warddoctor.ai.ClinicalAiRouter.mergePageExtractions(listOf(page1, page2))
        assertEquals(3, merged.roomUpdates.size)
        val r1004 = merged.roomUpdates.first { it.roomNumber == 1004 }
        assertEquals("شاهد شاكر إبراهيم", r1004.patientName)
        assertEquals("أ.د/ مأمون سرحان", r1004.attendingDoctor)
        assertEquals(170, r1004.vitals?.bpSystolic)
        assertEquals(1, r1004.orders.size)
        assertEquals(1, r1004.tasks.size)
        val r1011 = merged.roomUpdates.first { it.roomNumber == 1011 }
        assertEquals("خلود محمد بدوي", r1011.patientName)
        assertEquals("أ.د/ وحيد شومان", r1011.attendingDoctor)
    }

    @Test
    fun clinicalPrompt_separatesKnownConsultantsAndResidentsExplicitly() {
        val service = GeminiClinicalService()
        val floor = HospitalTopology.defaultAlAndalusFloors().first()
        val prompt = service.buildClinicalExtractionPrompt(
            mode = "PAPER_SCAN",
            activeFloor = floor,
            allFloors = listOf(floor),
            activeCharts = emptyList(),
            focusRoomNumber = null,
            knownDoctors = listOf(
                com.andalushospital.warddoctor.data.entity.DoctorEntity(
                    name = "أ.د/ وحيد شومان",
                    specialty = Specialty.INTERNAL_MEDICINE,
                    role = com.andalushospital.warddoctor.data.model.DoctorRole.CONSULTANT
                ),
                com.andalushospital.warddoctor.data.entity.DoctorEntity(
                    name = "د/ كريم عصام",
                    specialty = Specialty.INTERNAL_MEDICINE,
                    role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT
                )
            )
        )
        assertTrue(prompt.contains("KNOWN CONSULTANTS / ATTENDING DOCTORS"))
        assertTrue(prompt.contains("أ.د/ وحيد شومان"))
        assertTrue(prompt.contains("KNOWN RESIDENTS"))
        assertTrue(prompt.contains("د/ كريم عصام"))
        assertTrue(prompt.contains("NEVER in `attendingDoctor`"))
    }

    @Test
    fun wardSheetHelpers_formatDoctorNameWithoutDuplicationAndBuildDoctorReport() {
        assertEquals("Dr. Khaled Nasser", com.andalushospital.warddoctor.ui.screens.formatDoctorDisplayName("Dr. Khaled Nasser", isArabic = false))
        assertEquals("أ.د/ Khaled Nasser", com.andalushospital.warddoctor.ui.screens.formatDoctorDisplayName("Dr. Khaled Nasser", isArabic = true))
        assertEquals("أ.د/ وحيد شومان", com.andalushospital.warddoctor.ui.screens.formatDoctorDisplayName("أ.د/ وحيد شومان", isArabic = true))

        val p = PatientEntity(
            id = 1L,
            floorNumber = 10,
            roomNumber = 1005,
            fullName = "أميرة سعيد",
            age = 52,
            specialty = Specialty.INTERNAL_MEDICINE,
            attendingDoctorName = "أ.د/ وحيد شومان",
            primaryDiagnosis = "Dyspnea, pneumonia"
        )
        val chart = PatientFullChart(
            patient = p,
            vitals = listOf(VitalSignEntity(patientId = 1L, bpSystolic = 130, bpDiastolic = 80, spo2 = 93)),
            tasks = listOf(com.andalushospital.warddoctor.data.entity.WardTaskEntity(patientId = 1L, floorNumber = 10, roomNumber = 1005, title = "تابع الأكسجين"))
        )
        val report = com.andalushospital.warddoctor.ui.screens.buildDoctorReportText(
            charts = listOf(chart),
            doctorName = "أ.د/ وحيد شومان",
            floorTitle = "الدور العاشر",
            isArabic = true
        )
        assertTrue(report.contains("أ.د/ وحيد شومان"))
        assertTrue(report.contains("1005"))
        assertTrue(report.contains("SpO2 93%"))
        assertTrue(report.contains("تابع الأكسجين"))
    }

    @Test
    fun existingRoomDiffComparison_detectsChangedAddedAndSameFields() {
        val existing = PatientFullChart(
            patient = PatientEntity(
                id = 5L,
                floorNumber = 5,
                roomNumber = 501,
                fullName = "أحمد محمود عبد الرحمن",
                age = 64,
                specialty = Specialty.CARDIOLOGY,
                attendingDoctorName = "Dr. Khaled Nasser",
                primaryDiagnosis = "Post-ICU NSTEMI",
                isNpo = false
            ),
            vitals = listOf(VitalSignEntity(patientId = 5L, bpSystolic = 168, bpDiastolic = 98, spo2 = 93))
        )
        val incoming = com.andalushospital.warddoctor.ai.AiRoomUpdate(
            roomNumber = 501,
            patientName = "أحمد محمود عبد الرحمن", // SAME
            attendingDoctor = "أ.د/ خالد ناصر", // CHANGED script / spelling vs English
            diagnosis = "Post-ICU NSTEMI + Pulmonary Edema", // CHANGED
            isNpo = true, // CHANGED
            residentDoctor = "د/ كريم عصام", // ADDED
            vitals = com.andalushospital.warddoctor.ai.AiVitalDraft(bpSystolic = 140, bpDiastolic = 85, spo2 = 96), // CHANGED
            tasks = listOf(com.andalushospital.warddoctor.ai.AiTaskDraft(title = "متابعة الأكسجين")) // ADDED
        )
        val diffs = com.andalushospital.warddoctor.ui.components.computeRoomDiffs(existing, incoming, isArabic = true)
        assertTrue(diffs.any { it.label == "اسم المريض" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.SAME })
        assertTrue(diffs.any { it.label == "التشخيص" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.CHANGED })
        assertTrue(diffs.any { it.label == "صائم (NPO)" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.CHANGED })
        assertTrue(diffs.any { it.label == "النائب" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.ADDED })
        assertTrue(diffs.any { it.label == "العلامات الحيوية" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.CHANGED })
        assertTrue(diffs.any { it.label == "مهمة" && it.kind == com.andalushospital.warddoctor.ui.components.RoomDiffKind.ADDED })
    }

    @Test
    fun gemini4ApiCompliance_usesThinkingLevelAndOmitsTemperatureAndBudget() {
        // Model family detection
        assertTrue(GeminiClinicalService.isGemini4Model("gemini-helium"))
        assertTrue(GeminiClinicalService.isGemini4Model("gemini-4-helium"))
        assertTrue(GeminiClinicalService.isGemini4Model("gemini-4-hydrogen"))
        assertTrue(GeminiClinicalService.isGemini4Model("gemini-4-neon"))
        assertTrue(GeminiClinicalService.isGemini4Model("gemini-4-carbon"))
        assertFalse(GeminiClinicalService.isGemini4Model("gemini-2.5-pro"))
        assertFalse(GeminiClinicalService.isGemini4Model("gemini-flash-latest"))

        // Minimal thinking safety (Hydrogen & Neon reject MINIMAL with HTTP 400!)
        assertTrue(GeminiClinicalService.supportsMinimalThinking("gemini-helium"))
        assertFalse(GeminiClinicalService.supportsMinimalThinking("gemini-4-hydrogen"))
        assertFalse(GeminiClinicalService.supportsMinimalThinking("gemini-4-neon"))
        assertFalse(GeminiClinicalService.supportsMinimalThinking("gemini-4-carbon"))

        // Connection test payloads
        val heliumTest = GeminiClinicalService.buildTestConnectionPayload("gemini-helium").toString()
        assertTrue(heliumTest.contains("\"thinkingLevel\":\"MINIMAL\""))
        assertFalse(heliumTest.contains("thinkingBudget"))
        assertFalse(heliumTest.contains("temperature"))
        assertFalse(heliumTest.contains("maxOutputTokens"))

        val hydrogenTest = GeminiClinicalService.buildTestConnectionPayload("gemini-4-hydrogen").toString()
        assertTrue(hydrogenTest.contains("\"thinkingLevel\":\"LOW\""))
        assertFalse(hydrogenTest.contains("MINIMAL"))
        assertFalse(hydrogenTest.contains("thinkingBudget"))
        assertFalse(hydrogenTest.contains("temperature"))

        // Streaming payload for Gemini 4 Helium/Hydrogen with static systemInstruction caching
        val dummyParts = kotlinx.serialization.json.buildJsonArray {
            add(kotlinx.serialization.json.buildJsonObject { put("text", kotlinx.serialization.json.JsonPrimitive("user prompt")) })
        }
        val hydrogenStream = GeminiClinicalService.buildStreamPayload(
            model = "gemini-4-hydrogen",
            systemInstruction = "STATIC_AL_ANDALUS_SKILLS",
            parts = dummyParts,
            expectJson = true,
            thinkingDepth = com.andalushospital.warddoctor.ai.AiThinkingDepth.MEDIUM,
            stage = 0
        ).toString()
        assertTrue(hydrogenStream.contains("\"systemInstruction\""))
        assertTrue(hydrogenStream.contains("STATIC_AL_ANDALUS_SKILLS"))
        assertTrue(hydrogenStream.contains("\"thinkingLevel\":\"MEDIUM\""))
        assertTrue(hydrogenStream.contains("\"includeThoughts\":true"))
        assertFalse(hydrogenStream.contains("thinkingBudget"))
        assertFalse(hydrogenStream.contains("temperature"))

        // Gemini 2.5 keeps thinkingBudget on stage 0 and upgrades to thinkingLevel on stage 1 (for -latest aliases)
        val latestStage0 = GeminiClinicalService.buildStreamPayload(
            model = "gemini-pro-latest",
            systemInstruction = "STATIC_SKILLS",
            parts = dummyParts,
            expectJson = true,
            thinkingDepth = com.andalushospital.warddoctor.ai.AiThinkingDepth.MEDIUM,
            stage = 0
        ).toString()
        assertTrue(latestStage0.contains("\"thinkingBudget\":2048"))
        val latestStage1 = GeminiClinicalService.buildStreamPayload(
            model = "gemini-pro-latest",
            systemInstruction = "STATIC_SKILLS",
            parts = dummyParts,
            expectJson = true,
            thinkingDepth = com.andalushospital.warddoctor.ai.AiThinkingDepth.MEDIUM,
            stage = 1
        ).toString()
        assertTrue(latestStage1.contains("\"thinkingLevel\":\"MEDIUM\""))
        assertFalse(latestStage1.contains("thinkingBudget"))

        // GA gemini-helium prioritized right after primary when available on user's key
        val gaChain = GeminiClinicalService.buildFastCandidateChain(
            primaryModel = "gemini-4-helium",
            discoveredModels = listOf("gemini-helium", "gemini-4-helium", "gemini-4-hydrogen", "gemini-4-neon", "gemini-flash-latest"),
            maxCandidates = 5
        )
        assertEquals("gemini-4-helium", gaChain[0])
        assertEquals("gemini-helium", gaChain[1])
        assertEquals("gemini-4-hydrogen", gaChain[2])
        assertEquals("gemini-4-neon", gaChain[3])
    }

    @Test
    fun hospitalPaperSkills_coverAllTenFormsWithStaticCacheableSystemInstruction() {
        assertEquals(11, com.andalushospital.warddoctor.ai.HospitalPaperSkill.entries.size)

        // AUTO_DETECT includes all 10 hospital forms and stays 100% static (identical across calls for 95% cache hit!)
        val auto1 = com.andalushospital.warddoctor.ai.HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.AUTO_DETECT
        )
        val auto2 = com.andalushospital.warddoctor.ai.HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.AUTO_DETECT
        )
        assertEquals(auto1, auto2)
        assertFalse(auto1.contains("Current Local Clock Time"))
        assertTrue(auto1.contains("PERSONAL WARD DOCTOR SHEET"))
        assertTrue(auto1.contains("DOCTORS SBAR HANDOVER SHEET"))
        assertTrue(auto1.contains("DOCTOR'S ORDER SHEET"))
        assertTrue(auto1.contains("ADMISSION SHEET"))
        assertTrue(auto1.contains("MEDICAL ONCE / PRE-MED / PRN SHEET"))
        assertTrue(auto1.contains("RADIOLOGY ORDER FORM"))
        assertTrue(auto1.contains("LAB REQUEST FORM"))
        assertTrue(auto1.contains("BLOOD TRANSFUSION REQUEST"))
        assertTrue(auto1.contains("NARCOTIC / CONTROLLED DRUG TICKET"))
        assertTrue(auto1.contains("MEDICAL / DISCHARGE REPORT"))

        // Critical role-separation traps present in specific skills
        val sbarSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.HANDOVER_SBAR
        )
        assertTrue(sbarSkill.contains("الاسم الممضي بيه تحت في ورق التسليم"))
        assertTrue(sbarSkill.contains("NEVER put the bottom resident signature into `attendingDoctor`"))

        val personalSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.PERSONAL_WARD_SHEET
        )
        assertTrue(personalSkill.contains("STRICT BOX ISOLATION"))
        assertTrue(personalSkill.contains("NEVER overwrite `attendingDoctor` with a consult doctor"))

        val onceSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkillPrompts.buildStaticSystemInstruction(
            mode = "PAPER_SCAN",
            paperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.MEDICAL_ONCE_SHEET
        )
        assertTrue(onceSkill.contains("ONCE_SHEET"))
        assertTrue(onceSkill.contains("توقيع الطبيب"))
        // Keep AUTO_DETECT prompt compact & cacheable for free-tier TPM budget
        assertTrue("AUTO_DETECT should stay under 24 KB (was ${auto1.length})", auto1.length < 24_000)
    }

    @Test
    fun jsonAutoRepair_recoversExactHeliumMissingCommaAndTruncatedEof() {
        val service = GeminiClinicalService()

        // 1) Exact live v1.5.0 gemini-helium offset-8595 failure: missing comma between two room objects (`}\n        {`)
        val missingCommaJson = """
            {
              "sourceMode": "PAPER_SCAN",
              "transcriptOrOcrSummary": "ورقة الدور الخامس",
              "roomUpdates": [
                {
                  "roomNumber": 506,
                  "patientName": "أميرة سعيد",
                  "attendingDoctor": "Dr. Wahid Shouman",
                  "vitals": { "spo2": 93 },
                  "warningNote": null
                }
                {
                  "roomNumber": 507,
                  "patientName": "محمود حسن",
                  "attendingDoctor": "Dr. Mohamed Ahmed El-Marakbi",
                  "warningNote": null
                }
              ]
            }
        """.trimIndent()
        val parsedMissingComma = service.parseExtractionJson(missingCommaJson, "PAPER_SCAN")
        assertEquals(2, parsedMissingComma.roomUpdates.size)
        assertEquals(506, parsedMissingComma.roomUpdates[0].roomNumber)
        assertEquals(93, parsedMissingComma.roomUpdates[0].vitals?.spo2)
        assertEquals(507, parsedMissingComma.roomUpdates[1].roomNumber)
        assertEquals("Dr. Mohamed Ahmed El-Marakbi", parsedMissingComma.roomUpdates[1].attendingDoctor)

        // 2) Truncated EOF right after `"warningNote": null\n        }` (missing closing `]}`)
        val truncatedEofJson = """
            {
              "sourceMode": "PAPER_SCAN",
              "roomUpdates": [
                {
                  "roomNumber": 501,
                  "patientName": "أحمد محمود",
                  "diagnosis": "NSTEMI",
                  "warningNote": null
                }
        """.trimIndent()
        val parsedTruncated = service.parseExtractionJson(truncatedEofJson, "PAPER_SCAN")
        assertEquals(1, parsedTruncated.roomUpdates.size)
        assertEquals(501, parsedTruncated.roomUpdates[0].roomNumber)
        assertEquals("أحمد محمود", parsedTruncated.roomUpdates[0].patientName)

        // 3) Truncated mid-string + dangling key + trailing comma + unescaped newline inside Arabic text
        val messyMidStream = """
            {
              "roomUpdates": [
                {
                  "roomNumber": 615,
                  "patientName": "مريم حسن
            السيد",
                  "diagnosis": "PROM",
                },
                {
                  "roomNumber": 616,
                  "patientName": "فاطمة علي",
                  "diagnosis": "Post-op
        """.trimIndent()
        val parsedMessy = service.parseExtractionJson(messyMidStream, "PAPER_SCAN")
        assertEquals(2, parsedMessy.roomUpdates.size)
        assertEquals(615, parsedMessy.roomUpdates[0].roomNumber)
        assertEquals(616, parsedMessy.roomUpdates[1].roomNumber)
        assertEquals("Post-op", parsedMessy.roomUpdates[1].diagnosis)
    }

    @Test
    fun clinicalJsonSanitizer_handlesArraysInStringFieldsScalarsInListsAndEmptyVitalsArray() {
        val service = GeminiClinicalService()
        val messySchemaJson = """
            {
              "sourceMode": "PAPER_SCAN",
              "roomUpdates": [
                {
                  "roomNumber": "٦١٥",
                  "patientName": "سارة علي",
                  "allergies": ["Penicillin", "Sulfa"],
                  "medicationsToStop": "Clexane 60mg",
                  "vitals": [],
                  "isNpo": "نعم",
                  "overwriteExistingFields": null
                }
              ]
            }
        """.trimIndent()
        val parsed = service.parseExtractionJson(messySchemaJson, "PAPER_SCAN")
        assertEquals(1, parsed.roomUpdates.size)
        val r = parsed.roomUpdates.first()
        assertEquals(615, r.roomNumber)
        assertEquals("Penicillin, Sulfa", r.allergies)
        assertEquals(listOf("Clexane 60mg"), r.medicationsToStop)
        assertEquals(null, r.vitals)
        assertEquals(true, r.isNpo)
        assertEquals(false, r.overwriteExistingFields)
    }

    @Test
    fun aiModelHealthTracker_coolsDownAndPrioritizesHealthyBackupSlots() {
        val tracker = com.andalushospital.warddoctor.ai.AiModelHealthTracker
        tracker.clearAll()
        val now = 1_000_000L
        val slotKey1 = tracker.slotKey("gemini", "k1", "gemini-helium")
        val slotKey2 = tracker.slotKey("gemini", "k2", "gemini-helium")
        val slotFlash = tracker.slotKey("gemini", "k1", "gemini-flash-latest")

        tracker.recordRateLimit(slotKey1, isDailyQuota = false, nowMs = now)
        assertTrue(tracker.isCoolingDown(slotKey1, nowMs = now + 10_000L))
        assertFalse(tracker.isCoolingDown(slotKey2, nowMs = now + 10_000L))

        val reordered = tracker.prioritizeHealthy(listOf(slotKey1, slotKey2, slotFlash), { it }, nowMs = now + 10_000L)
        assertEquals(listOf(slotKey2, slotFlash, slotKey1), reordered)

        // Auto-recovers after 5-minute rate-limit cooldown expires
        assertTrue(tracker.isCoolingDown(slotKey1, nowMs = now + 70_000L))
        assertFalse(tracker.isCoolingDown(slotKey1, nowMs = now + 310_000L))

        // Transient 503 overload clears immediately on recordSuccess
        tracker.recordTransientOverload(slotKey2, nowMs = now)
        assertTrue(tracker.isCoolingDown(slotKey2, nowMs = now + 5_000L))
        tracker.recordSuccess(slotKey2)
        assertFalse(tracker.isCoolingDown(slotKey2, nowMs = now + 5_000L))
        tracker.clearAll()
    }

    @Test
    fun backupGeminiApiKeys_parseDeduplicateAndLowDepthSendsMediaResolutionMedium() {
        val prefs = com.andalushospital.warddoctor.data.prefs.WardSessionPrefs(
            geminiApiKey = "AIzaPrimaryKey12345",
            geminiBackupApiKeys = "AIzaBackupKeyOne123\nAIzaPrimaryKey12345, AIzaBackupKeyTwo456; short"
        )
        assertEquals(listOf("AIzaBackupKeyOne123", "AIzaBackupKeyTwo456"), prefs.backupGeminiApiKeysList())
        assertEquals(
            listOf("AIzaPrimaryKey12345", "AIzaBackupKeyOne123", "AIzaBackupKeyTwo456"),
            prefs.allGeminiApiKeys()
        )

        val imageParts = kotlinx.serialization.json.buildJsonArray {
            add(kotlinx.serialization.json.buildJsonObject { put("text", kotlinx.serialization.json.JsonPrimitive("scan")) })
            add(kotlinx.serialization.json.buildJsonObject {
                put("inline_data", kotlinx.serialization.json.buildJsonObject {
                    put("mime_type", kotlinx.serialization.json.JsonPrimitive("image/jpeg"))
                    put("data", kotlinx.serialization.json.JsonPrimitive("AAAA"))
                })
            })
        }
        val lowImgPayload = GeminiClinicalService.buildStreamPayload(
            model = "gemini-helium",
            systemInstruction = "SKILLS",
            parts = imageParts,
            expectJson = true,
            thinkingDepth = com.andalushospital.warddoctor.ai.AiThinkingDepth.LOW,
            stage = 0
        ).toString()
        assertTrue(lowImgPayload.contains("\"mediaResolution\":\"MEDIA_RESOLUTION_MEDIUM\""))
        assertTrue(lowImgPayload.contains("\"thinkingLevel\":\"LOW\""))
    }

    @Test
    fun shiftTimelineEngine_parsesArabicFreeTextTimeBlockingAndProjects12HourShift() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 2, 10, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis
        assertEquals(com.andalushospital.warddoctor.domain.WardShiftWindow.DAY, com.andalushospital.warddoctor.domain.WardShiftWindow.detectCurrent(nowMs))

        val parsed1 = com.andalushospital.warddoctor.domain.ShiftTimelineEngine.parseQuickTypedEntry(
            rawInput = "١٠:٣٠ إعادة قياس الضغط غرفة ٥٠١ لمدة 45 دقيقة",
            shift = com.andalushospital.warddoctor.domain.WardShiftWindow.DAY,
            knownRoomNumbers = setOf(501, 502),
            nowMs = nowMs
        )
        assertEquals(10, parsed1.hourOfDay)
        assertEquals(30, parsed1.minute)
        assertEquals(45, parsed1.durationMinutes)
        assertEquals(501, parsed1.roomNumber)
        assertEquals(com.andalushospital.warddoctor.data.model.TaskCategory.VITALS_FOLLOWUP, parsed1.category)
        assertNotNull(parsed1.dueAtMs)

        val parsedNight = com.andalushospital.warddoctor.domain.ShiftTimelineEngine.parseQuickTypedEntry(
            rawInput = "الساعة 2 ونص متابعة CBC أوضة 604 عاجل",
            shift = com.andalushospital.warddoctor.domain.WardShiftWindow.NIGHT,
            knownRoomNumbers = setOf(604),
            nowMs = nowMs
        )
        assertEquals(2, parsedNight.hourOfDay)
        assertEquals(30, parsedNight.minute)
        assertEquals(604, parsedNight.roomNumber)
        assertEquals(com.andalushospital.warddoctor.data.model.TaskCategory.LAB_FOLLOWUP, parsedNight.category)
        assertTrue(parsedNight.isUrgent)

        val tagged = com.andalushospital.warddoctor.domain.ShiftTimeBlockCodec.attachDurationTag("متابعة بعد لازيكس", 60)
        assertEquals(60, com.andalushospital.warddoctor.domain.ShiftTimeBlockCodec.parseDurationMinutes(tagged))
        assertEquals("متابعة بعد لازيكس", com.andalushospital.warddoctor.domain.ShiftTimeBlockCodec.stripDurationTag(tagged))

        val tTimed = com.andalushospital.warddoctor.data.entity.WardTaskEntity(
            id = 1L,
            floorNumber = 5,
            roomNumber = 501,
            title = "إعادة ضغط",
            details = tagged,
            category = com.andalushospital.warddoctor.data.model.TaskCategory.VITALS_FOLLOWUP,
            dueAt = parsed1.dueAtMs
        )
        val tUntimed = com.andalushospital.warddoctor.data.entity.WardTaskEntity(
            id = 2L,
            floorNumber = 5,
            title = "استكمال شيتات الدخول",
            dueAt = null
        )
        val snap = com.andalushospital.warddoctor.domain.ShiftTimelineEngine.buildShiftSnapshot(
            shift = com.andalushospital.warddoctor.domain.WardShiftWindow.DAY,
            tasks = listOf(tTimed, tUntimed),
            charts = emptyList(),
            nowMs = nowMs
        )
        assertEquals(12, snap.buckets.size)
        assertEquals(8, snap.buckets.first().hourOfDay)
        assertEquals(19, snap.buckets.last().hourOfDay)
        assertEquals(1, snap.totalScheduledTasks)
        assertEquals(1, snap.unscheduledTasks.size)
        val bucket10 = snap.buckets.first { it.hourOfDay == 10 }
        assertTrue(bucket10.isCurrentHour)
        assertEquals(1, bucket10.items.size)
        assertEquals(60, bucket10.items.first().durationMinutes)
    }

    @Test
    fun aiQuotaTracker_diagnoses429LimitZeroVsPerMinuteVsPerDayAndBuildsFallbackPreview() {
        com.andalushospital.warddoctor.ai.AiQuotaTracker.clearAll()

        val zeroDiag = com.andalushospital.warddoctor.ai.AiQuotaTracker.diagnoseQuota429(
            "You exceeded your current quota, limit: 0, model: gemini-4-neon"
        )
        assertEquals(com.andalushospital.warddoctor.ai.AiQuotaTracker.Quota429Kind.LIMIT_ZERO, zeroDiag.kind)
        assertEquals(0, zeroDiag.limitValue)

        val rpmDiag = com.andalushospital.warddoctor.ai.AiQuotaTracker.diagnoseQuota429(
            "Quota exceeded for metric: GenerateRequestsPerMinutePerProjectPerModel-FreeTier, limit: 2. Please retry in 38.4s"
        )
        assertEquals(com.andalushospital.warddoctor.ai.AiQuotaTracker.Quota429Kind.PER_MINUTE, rpmDiag.kind)
        assertEquals(38, rpmDiag.retryAfterSec)

        val rpdDiag = com.andalushospital.warddoctor.ai.AiQuotaTracker.diagnoseQuota429(
            "Quota exceeded for metric: GenerateRequestsPerDayPerProjectPerModel-FreeTier, limit: 20."
        )
        assertEquals(com.andalushospital.warddoctor.ai.AiQuotaTracker.Quota429Kind.PER_DAY, rpdDiag.kind)

        val now = 1_800_000_000_000L
        val profiles = listOf(
            com.andalushospital.warddoctor.ai.GeminiKeyProfile("a1", "حساب شخصي", "AIzaKeyAccountOne12345"),
            com.andalushospital.warddoctor.ai.GeminiKeyProfile("a2", "حساب عمل", "AIzaKeyAccountTwo67890")
        )
        com.andalushospital.warddoctor.ai.AiQuotaTracker.recordSuccess(profiles[0].apiKey, "gemini-4-helium", nowMs = now)
        com.andalushospital.warddoctor.ai.AiQuotaTracker.recordQuota429(
            rawKey = profiles[0].apiKey,
            model = "gemini-4-helium",
            errorBody = "GenerateRequestsPerDayPerProjectPerModel-FreeTier, limit: 20",
            nowMs = now
        )
        assertTrue(com.andalushospital.warddoctor.ai.AiQuotaTracker.isModelQuotaExhausted(profiles[0].apiKey, "gemini-4-helium", nowMs = now + 5_000L))
        assertFalse(com.andalushospital.warddoctor.ai.AiQuotaTracker.isModelQuotaExhausted(profiles[1].apiKey, "gemini-4-helium", nowMs = now + 5_000L))

        val preview = com.andalushospital.warddoctor.ai.AiQuotaTracker.buildAvailableFallbackPreview(
            profiles = profiles,
            policy = com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy.SMART_HYBRID,
            primaryModel = "gemini-4-helium",
            discoveredModels = listOf("gemini-4-helium", "gemini-4-hydrogen"),
            nowMs = now + 5_000L
        )
        assertTrue(preview.isNotEmpty())
        assertTrue(preview.any { it.model == "gemini-2.5-flash" && it.isReadyNow })
        com.andalushospital.warddoctor.ai.AiQuotaTracker.clearAll()
    }

    @Test
    fun alAndalusDutyRoutingEngine_separatesEmergencyVsIcuResidentsAndFormatsExactWhatsAppConsult() {
        val doctors = listOf(
            com.andalushospital.warddoctor.data.entity.DoctorEntity(
                id = 1, name = "د/ محمود الطوارئ", role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                specialty = Specialty.INTERNAL_MEDICINE, customSpecialtyLabel = "طبيب الطوارئ", phone = "01011111111", isOnDutyToday = true
            ),
            com.andalushospital.warddoctor.data.entity.DoctorEntity(
                id = 2, name = "د/ حسام عناية الباطنة", role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                specialty = Specialty.INTERNAL_MEDICINE, customSpecialtyLabel = "عناية الباطنة", phone = "01022222222", isOnDutyToday = true
            ),
            com.andalushospital.warddoctor.data.entity.DoctorEntity(
                id = 3, name = "د/ طارق عظام", role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                specialty = Specialty.ORTHOPEDICS, customSpecialtyLabel = "عظام", phone = "01033333333", isOnDutyToday = true
            ),
            com.andalushospital.warddoctor.data.entity.DoctorEntity(
                id = 4, name = "د/ كريم جراحة", role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                specialty = Specialty.GENERAL_SURGERY, customSpecialtyLabel = "جراحة عامة", phone = "01044444444", isOnDutyToday = true
            ),
            com.andalushospital.warddoctor.data.entity.DoctorEntity(
                id = 5, name = "د/ عادل النائب الإداري", role = com.andalushospital.warddoctor.data.model.DoctorRole.RESIDENT,
                specialty = Specialty.OTHER, customSpecialtyLabel = "النائب الإداري", phone = "01055555555", isOnDutyToday = true
            )
        )

        val imRes = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
            doctors, Specialty.INTERNAL_MEDICINE, "", "DKA"
        )
        assertEquals("د/ محمود الطوارئ", imRes?.name)
        val oncRes = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
            doctors, Specialty.ONCOLOGY, "", "Chemotherapy fever"
        )
        assertEquals("د/ محمود الطوارئ", oncRes?.name)

        val spineRes = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
            doctors, Specialty.OTHER, "جراحة مخ وأعصاب", "Lumbar spine disc prolapse"
        )
        assertEquals("د/ طارق عظام", spineRes?.name)
        val vascRes = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
            doctors, Specialty.VASCULAR, "", "Acute limb ischemia"
        )
        assertEquals("د/ كريم جراحة", vascRes?.name)

        val adminRes = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findAdministrativeResident(doctors)
        assertEquals("د/ عادل النائب الإداري", adminRes?.name)

        val msg = com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.buildAlAndalusWhatsAppConsultMessage(
            consultSpecialty = "قلب",
            roomNumber = 604,
            patientName = "هدى مصطفى حسين",
            attendingDoctor = "أ.د/ ثروت سليمان",
            patientSpecialty = "عظام",
            reasonOrProcedure = "وعمل إيكو ما قبل العملية",
            contactedDoctorName = "د/ أمجد لبيب",
            contactedDoctorReply = "وهيمر"
        )
        assertTrue(msg.contains("مطلوب عرض قلب"))
        assertTrue(msg.contains("604"))
        assertTrue(msg.contains("هدى مصطفى حسين"))
        assertTrue(msg.contains("ثروت سليمان"))
        assertTrue(msg.contains("تم التواصل مع د. أمجد لبيب وهيمر"))
    }

    @Test
    fun consultantScheduleEngine_andResilientDnsAndNotificationCategoryWorkReliably() {
        val schedule = com.andalushospital.warddoctor.domain.SavedConsultantSchedule(
            periodLabel = "نوفمبر 2026",
            entries = listOf(
                com.andalushospital.warddoctor.ai.AiScannedResident(
                    name = "أ.د/ وليد عفيفي",
                    specialty = "باطنة",
                    phone = "01099999999",
                    role = "CONSULTANT",
                    daysOfWeek = listOf("FRI"),
                    callOrder = 1
                ),
                com.andalushospital.warddoctor.ai.AiScannedResident(
                    name = "أ.د/ محمد متولي",
                    specialty = "باطنة",
                    phone = "",
                    role = "CONSULTANT",
                    specificDates = listOf("2026-11-06"),
                    callOrder = 1
                ),
                com.andalushospital.warddoctor.ai.AiScannedResident(
                    name = "أ.د/ محمد متولي",
                    specialty = "باطنة",
                    phone = "01088888888",
                    role = "CONSULTANT",
                    daysOfWeek = listOf("SAT"),
                    callOrder = 1
                )
            )
        )
        val resolved = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.resolveConsultantsForDate(
            schedule = schedule,
            isoDate = "2026-11-06",
            dayCode = "FRI"
        )
        assertEquals(1, resolved.size)
        assertEquals("أ.د/ محمد متولي", resolved.first().name)
        assertEquals("01088888888", resolved.first().phone)

        val ips = com.andalushospital.warddoctor.ai.ResilientAiDns.parseDohIpv4Answers(
            """{"Status":0,"Answer":[{"name":"generativelanguage.googleapis.com.","type":1,"TTL":300,"data":"142.250.185.202"}]}"""
        )
        assertEquals(listOf("142.250.185.202"), ips.map { it.hostAddress })

        val vitTask = com.andalushospital.warddoctor.data.entity.WardTaskEntity(
            floorNumber = 5, title = "إعادة ضغط", category = com.andalushospital.warddoctor.data.model.TaskCategory.VITALS_FOLLOWUP
        )
        val paperTask = com.andalushospital.warddoctor.data.entity.WardTaskEntity(
            floorNumber = 5, title = "شيت علاج", category = com.andalushospital.warddoctor.data.model.TaskCategory.PAPERWORK
        )
        val critTask = com.andalushospital.warddoctor.data.entity.WardTaskEntity(
            floorNumber = 5, title = "حالة حرجة", isUrgent = true
        )
        assertEquals(com.andalushospital.warddoctor.notifications.WardNotificationCategory.VITALS, com.andalushospital.warddoctor.notifications.WardNotificationManager.categoryForTask(vitTask))
        assertEquals(com.andalushospital.warddoctor.notifications.WardNotificationCategory.PAPERWORK, com.andalushospital.warddoctor.notifications.WardNotificationManager.categoryForTask(paperTask))
        assertEquals(com.andalushospital.warddoctor.notifications.WardNotificationCategory.CRITICAL, com.andalushospital.warddoctor.notifications.WardNotificationManager.categoryForTask(critTask))
    }
}





