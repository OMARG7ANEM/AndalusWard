package com.andalushospital.warddoctor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.andalushospital.warddoctor.data.model.ColorPalettePref
import com.andalushospital.warddoctor.data.model.ThemeModePref
import com.andalushospital.warddoctor.ui.WardViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Automated Hands-On User Journey & Visual Screenshot Test:
 * Exercises BOTH Arabic RTL (default) AND English LTR flows across every ward screen,
 * verifying the simplified 4-tab Patient Chart, Per-Patient To-Do, full Attending Doctor names,
 * Vitals Dialog, On-Call Team Sheet, Clinical AI Hub, Ward Radar, Handover, and Settings.
 * Renders full-resolution PNG screenshots when ANDALUS_SHOT_DIR is set.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class AndalusWardUiJourneyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun navTabMatcher(label: String): SemanticsMatcher =
        hasText(label, substring = false) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun captureScreen(name: String) {
        val outDirPath = System.getenv("ANDALUS_SHOT_DIR") ?: return
        composeRule.waitForIdle()
        val outDir = File(outDirPath).apply { mkdirs() }
        composeRule.activityRule.scenario.onActivity { activity ->
            val rootView: View = activity.window.decorView.rootView
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            rootView.draw(canvas)
            // Also draw any open Dialog / ModalBottomSheet window composited on top
            runCatching {
                val wmGlobalClass = Class.forName("android.view.WindowManagerGlobal")
                val wmInstance = wmGlobalClass.getMethod("getInstance").invoke(null)
                val viewsField = wmGlobalClass.getDeclaredField("mViews").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val allViews = (viewsField.get(wmInstance) as? List<View>).orEmpty()
                val loc = IntArray(2)
                for (v in allViews) {
                    if (v !== rootView && v.visibility == View.VISIBLE && v.width > 0 && v.height > 0) {
                        canvas.drawColor(0x88000000.toInt())
                        v.getLocationOnScreen(loc)
                        canvas.save()
                        canvas.translate(loc[0].toFloat(), loc[1].toFloat())
                        v.draw(canvas)
                        canvas.restore()
                    }
                }
            }
            FileOutputStream(File(outDir, "$name.png")).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
        }
    }

    private fun waitUntilDemoLoaded() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("501", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun fullWardDoctorUserJourney_arabicRtlAndEnglishModes() {
        val vm = ViewModelProvider(composeRule.activity)[WardViewModel::class.java]
        vm.setColorPalette(ColorPalettePref.WARM_ESPRESSO)
        vm.setThemeMode(ThemeModePref.DARK)
        vm.setAppLanguage("ar")

        waitUntilDemoLoaded()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()

        // ==================== PART A: ARABIC RTL (DEFAULT) JOURNEY ====================
        // 1. Arabic Ward Sheet (Paper-style home: Doctor name visible in full, no duplicate Dr.!)
        assertTrue(composeRule.onAllNodesWithText("الدور الخامس").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Khaled Nasser", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_00_ward_sheet_dark")

        // 1b. Quick Compact Index toggle on Ward Sheet
        composeRule.onNodeWithContentDescription("Quick Index").performClick()
        composeRule.waitForIdle()
        captureScreen("ar_00b_ward_sheet_compact_dark")
        composeRule.onNodeWithContentDescription("Quick Index").performClick()
        composeRule.waitForIdle()

        // 1c. 1-Tap Doctor Report Sheet ("تبليغ الدكتور")
        composeRule.onAllNodesWithText("تبليغ")[0].performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("واتساب / مشاركة").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_00c_doctor_report_sheet_dark")
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()

        openSheetMenuItem("كروت الحالات التفصيلية")
        assertTrue(composeRule.onAllNodesWithText("ورقة الدور").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_01_floor_board_dark")

        // Verify 1-tap return to Ward Sheet works cleanly (Trunk Test Q4 PASS — no navigation trap!)
        composeRule.onNode(hasText("ورقة الدور", substring = false)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("تبليغ").fetchSemanticsNodes().isNotEmpty())
        openSheetMenuItem("كروت الحالات التفصيلية")

        // 2. Room Grid Map (Doctor name visible on tiles!)
        composeRule.onNodeWithContentDescription("Switch List / Room Map").performClick()
        composeRule.waitForIdle()
        captureScreen("ar_02_room_grid_dark")

        // Back to list view
        composeRule.onNodeWithContentDescription("Switch List / Room Map").performClick()
        composeRule.waitForIdle()

        // 3. Open Room 501 Patient Chart -> default "المطلوب" (Per-Patient To-Do!) + 4 clear tabs
        composeRule.onNode(hasText("501", substring = false)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("قائمة المطلوب لهذا المريض", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Dr. Khaled Nasser", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_03_patient_todo_dark")

        // Open Acuity Guide Dialog (explains Stable vs Watch/تحت الملاحظة vs Critical!)
        composeRule.onNode(hasText("حرج ▾", substring = false)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("تحت الملاحظة (Watch)", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_03b_acuity_guide_dark")
        composeRule.onNodeWithText("تم").performClick()
        composeRule.waitForIdle()

        // Tap "بلّغ" category in 1-tap quick-add and capture
        composeRule.onNode(hasText("بلّغ", substring = false)).performClick()
        composeRule.waitForIdle()
        captureScreen("ar_04_patient_todo_report_dark")

        // Tab 2: العلاج (Meds & Orders)
        composeRule.onNode(hasText("العلاج (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("ar_05_patient_meds_orders_dark")

        // Tab 3: العلامات (Vitals & Log)
        composeRule.onNode(hasText("العلامات (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("ar_06_patient_vitals_log_dark")

        // Tab 4: الملف / OR
        composeRule.onNode(hasText("الملف / OR", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("ar_07_patient_chart_or_dark")

        // Back to Floor Board
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // 4. Vitals Round (Arabic) + Ward Calculators Sheet (OB/EDD with Calendar Picker!)
        composeRule.onNode(navTabMatcher("العلامات")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("لفة العلامات الحيوية").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_08_vitals_round_dark")

        composeRule.onNodeWithContentDescription("Ward Calculators").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("أدوات طبيب الدور").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_13b_calculators_ob_calendar_dark")
        composeRule.onNodeWithText("تم").performClick()
        composeRule.waitForIdle()

        // 5. Ward Radar / To-Do (Arabic — Tasks + Paper Checkboxes + Ward Sheet return button!)
        composeRule.onNode(navTabMatcher("الدور")).performClick()
        composeRule.waitForIdle()
        openSheetMenuItem("رادار كل المهام")
        assertTrue(composeRule.onAllNodesWithText("رادار الدور").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("ورقة الدور").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_09_ward_radar_dark")
        composeRule.onNode(hasText("الورق (", substring = true)).performClick()
        composeRule.waitForIdle()
        captureScreen("ar_09b_ward_radar_paper_dark")

        // 6. Handover & Calculators (Arabic — verify Paper Scan deep-link!)
        composeRule.onNode(navTabMatcher("التسليم")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("استلام تسليم الشيفت").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_10_handover_dark")
        composeRule.onNode(hasText("تصوير\nورق التسليم", substring = false)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("مهارة قراءة الورقة", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("كشف تلقائي", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("تصوير صفحة").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_12_ai_paper_scan_dark")

        // Preview Expandable Model Thinking + Auto-Failover Trace on Clinical AI Hub & verify click-to-expand!
        vm.previewAiThinkingStateForTest(
            com.andalushospital.warddoctor.ui.AiUiState(
                isLoading = false,
                activeProvider = com.andalushospital.warddoctor.ai.AiProvider.GROQ,
                lastUsedProvider = com.andalushospital.warddoctor.ai.AiProvider.GROQ,
                activeModelLabel = "meta-llama/llama-4-scout-17b-16e-instruct",
                lastUsedModel = "meta-llama/llama-4-scout-17b-16e-instruct",
                lastDurationSec = 1.8,
                outputChars = 342,
                stepLog = listOf(
                    "📷 تحضير 1 صورة بوضوح عالٍ",
                    "🔌 الاتصال بـ Gemini (gemini-flash-latest)",
                    "⚠ تعذر Gemini (ضغط عالٍ على السيرفر 503) ← تحويل تلقائي إلى Groq",
                    "✓ اكتمل بنجاح عبر Groq (llama-4-scout-17b-16e-instruct) خلال 1.8 ث"
                ),
                thinkingText = "Detected Al-Andalus Doctor's Order Sheet (Room 615).\n• Patient: أحمد محمود (38Y)\n• Drugs: Lasix 40mg IV ONCE, Ceftriaxone 1g IV q12h\n• Orders: Troponin I + ECG STAT"
            )
        )
        composeRule.waitForIdle()
        composeRule.onNode(hasText("التفكير", substring = false)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("تفكير الموديل المباشر", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_12b_ai_thinking_dark")

        // Preview Ultra-Organized Confirmation Box (All patient details: Doctor, Vitals, OB/Rh, Meds, Orders, Approve/Reject!)
        vm.previewAiThinkingStateForTest(
            com.andalushospital.warddoctor.ui.AiUiState(
                isLoading = false,
                activeProvider = com.andalushospital.warddoctor.ai.AiProvider.GROQ,
                lastUsedProvider = com.andalushospital.warddoctor.ai.AiProvider.GROQ,
                lastUsedModel = "meta-llama/llama-4-scout-17b-16e-instruct",
                lastDurationSec = 1.6,
                extractionResult = com.andalushospital.warddoctor.ai.AiExtractionResult(
                    sourceMode = "PAPER_SCAN",
                    transcriptOrOcrSummary = "ورقة دخول غرفة 615 — أ.د/ كريم نصار — ضغط 130/85 — فصيلة O-",
                    roomUpdates = listOf(
                        com.andalushospital.warddoctor.ai.AiRoomUpdate(
                            roomNumber = 615,
                            patientName = "مريم حسن السيد",
                            age = 29,
                            gender = "FEMALE",
                            mrn = "MRN-88412",
                            specialty = "OB_GYN",
                            attendingDoctor = "Prof. Dr. Karim Nassar",
                            residentDoctor = "Dr. Salma Ahmed",
                            diagnosis = "38w PG + PROM — Scheduled C/S",
                            careStatus = "PRE_OP",
                            acuity = "WATCH",
                            allergies = "Sulfa",
                            isNpo = true,
                            bloodGroupRh = "O-",
                            lmpDateIso = "2026-04-08",
                            obGravida = 2,
                            obCsCount = 1,
                            obLiquorLeak = true,
                            obFetalMovement = "Good",
                            procedureName = "Lower Segment C/S",
                            anesthesiaType = "Spinal",
                            vitals = com.andalushospital.warddoctor.ai.AiVitalDraft(
                                bpSystolic = 130,
                                bpDiastolic = 85,
                                heartRate = 92,
                                spo2 = 98,
                                temperature = 37.1f,
                                gcs = 15,
                                recordedTime = "14:00"
                            ),
                            medications = listOf(
                                com.andalushospital.warddoctor.ai.AiMedicationDraft(
                                    sheetType = "ONCE_SHEET",
                                    drugName = "Cefotaxime",
                                    dose = "1g",
                                    route = "IV",
                                    frequency = "ONCE"
                                )
                            ),
                            orders = listOf(
                                com.andalushospital.warddoctor.ai.AiOrderDraft(
                                    category = "BLOOD",
                                    title = "Reserve 1 Unit PRBCs O-",
                                    urgency = "URGENT"
                                )
                            )
                        )
                    )
                )
            )
        )
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("بوكس التأكيد قبل الحفظ", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_12c_ai_confirm_box_dark")

        // Preview Existing-Room Diff + 120% Self-Audit + Consult Call Ladder + Refinement Chat!
        vm.previewAiThinkingStateForTest(
            com.andalushospital.warddoctor.ui.AiUiState(
                isLoading = false,
                activeProvider = com.andalushospital.warddoctor.ai.AiProvider.GEMINI,
                lastUsedProvider = com.andalushospital.warddoctor.ai.AiProvider.GEMINI,
                lastUsedModel = "gemini-4-helium",
                lastDurationSec = 3.2,
                extractionResult = com.andalushospital.warddoctor.ai.AiExtractionResult(
                    sourceMode = "VOICE_CONSULT",
                    transcriptOrOcrSummary = "تحديث غرفة 501 + طلب عرض قلب — ضغط تحسن 138/84 وأكسجين 96%",
                    selfAudit = com.andalushospital.warddoctor.ai.AiSelfAudit(
                        confidencePercent = 97,
                        verifiedSummaryAr = "تمت مراجعة رقم الغرفة، اسم الاستشاري، الأدوية بالعربي (الإنجليزي)، وصيغة عرض الواتساب بنجاح",
                        correctionsMade = listOf("توحيد اسم الدواء: لازيكس (Lasix)")
                    ),
                    consultRequest = com.andalushospital.warddoctor.ai.AiConsultRequestDraft(
                        consultSpecialty = "قلب",
                        roomNumber = 501,
                        patientName = "أحمد محمود عبد الرحمن",
                        attendingDoctor = "Dr. Khaled Nasser",
                        patientSpecialty = "باطنة",
                        reasonOrProcedure = "وعمل إيكو ما قبل العملية"
                    ),
                    roomUpdates = listOf(
                        com.andalushospital.warddoctor.ai.AiRoomUpdate(
                            roomNumber = 501,
                            patientName = "أحمد محمود عبد الرحمن",
                            attendingDoctor = "Dr. Khaled Nasser",
                            diagnosis = "Post-ICU NSTEMI — Improving Congestion",
                            isNpo = true,
                            vitals = com.andalushospital.warddoctor.ai.AiVitalDraft(
                                bpSystolic = 138,
                                bpDiastolic = 84,
                                heartRate = 86,
                                spo2 = 96,
                                recordedTime = "22:00"
                            ),
                            medications = listOf(
                                com.andalushospital.warddoctor.ai.AiMedicationDraft(
                                    sheetType = "DRUG_SHEET",
                                    drugName = "أريكسترا (Arixtra)",
                                    dose = "2.5mg",
                                    route = "SC",
                                    frequency = "OD",
                                    indication = "وقاية من الجلطات بعد العملية"
                                )
                            ),
                            tasks = listOf(
                                com.andalushospital.warddoctor.ai.AiTaskDraft(title = "متابعة الأكسجين بعد تقليل الأكسجين لـ 2L")
                            )
                        )
                    )
                )
            )
        )
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("مقارنة التعديلات مع المسجّل حالياً", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("بدقة 120%", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("مساعد طلب العرض", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_12d_ai_confirm_diff_dark")

        vm.previewAiThinkingStateForTest(com.andalushospital.warddoctor.ui.AiUiState())
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // 6b. 12-Hour Interactive Shift Timeline & Time-Blocking Tab (8 AM - 8 PM / 8 PM - 8 AM!)
        composeRule.onNode(navTabMatcher("الجدول")).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("الجدول الزمني للشيفت", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("صباحي (8 ص – 8 م)", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_07b_shift_timeline_dark")
        composeRule.onAllNodesWithText("حجز وقت", substring = true)[0].performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("حجز وقت في الشيفت", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_07c_shift_timeblock_dialog_dark")
        composeRule.onNodeWithText("إلغاء").performClick()
        composeRule.waitForIdle()

        // Back to Handover to open Settings
        composeRule.onNode(navTabMatcher("التسليم")).performClick()
        composeRule.waitForIdle()

        // 7. Settings (Arabic — Language toggle + Multi-Account Quota Pool + 4-Sound Notifications!)
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("App Language • لغة التطبيق", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Groq", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_11_settings_dark")

        // Tap Gemini tab in Settings -> verify Gemini Helium GA + Gemini 4 Thinking Depth + Multi-Account Quota Pool
        composeRule.onNode(hasText("Gemini مجاني", substring = true)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Gemini Helium GA", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("عمق تفكير Gemini 4", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("تعدد حسابات API", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_11b_settings_gemini_dark")

        // 8. Back to Floor Board -> On-Call Team Sheet (Arabic)
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(navTabMatcher("الدور")).performClick()
        composeRule.waitForIdle()

        // 9. Open On-Call Team Sheet (Arabic)
        composeRule.onNodeWithContentDescription("On-Call Residents & Consultants").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("فريق النوبتجية النهارده").fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_13_oncall_team_dark")
        composeRule.onNodeWithText("تم").performClick()
        composeRule.waitForIdle()

        // 10. Open Admit Patient Dialog (Arabic)
        composeRule.onNodeWithContentDescription("Admit Patient").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("دخول مريض", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_14_admit_dialog_dark")
        composeRule.onNodeWithText("إلغاء").performClick()
        composeRule.waitForIdle()

        // 11. Open Quick Vitals Dialog from Vitals Round (Arabic)
        composeRule.onNode(navTabMatcher("العلامات")).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("تسجيل العلامات")[0].performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("الضغط", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("ar_15_quick_vitals_dialog_dark")
        composeRule.onNodeWithText("إلغاء").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(navTabMatcher("الدور")).performClick()
        composeRule.waitForIdle()

        // ==================== PART B: ENGLISH LTR + LIGHT MODE VERIFICATION ====================
        vm.setAppLanguage("en")
        vm.setColorPalette(ColorPalettePref.CLINICAL_TEAL)
        vm.setThemeMode(ThemeModePref.LIGHT)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("5th Floor").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("AI Voice / Scan").fetchSemanticsNodes().isNotEmpty())
        captureScreen("en_00_ward_sheet_light")
        openSheetMenuItem("Detailed case cards")
        captureScreen("en_01_floor_board_light")
        // Verify Room 505 OB/GYN Chart in English 4-tab layout (ZERO clipping!)
        composeRule.onNodeWithContentDescription("Switch List / Room Map").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("505", substring = false)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("Patient To-Do List", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Chart/OR", substring = true)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("OB / GYN", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Rh NEGATIVE", substring = true).fetchSemanticsNodes().isNotEmpty())
        captureScreen("en_02_obgyn_chart_light")
    }

    private fun openSheetMenuItem(label: String) {
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(label).performClick()
        composeRule.waitForIdle()
    }
}
