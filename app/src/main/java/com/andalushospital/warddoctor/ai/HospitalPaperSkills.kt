package com.andalushospital.warddoctor.ai

import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils

/**
 * Reasoning depth control for Gemini 4 (Helium / Hydrogen / Neon / Carbon), Gemini 3, and Gemini 2.5.
 *
 * Official Google Gemini 4 spec (Dec 2026):
 * - Gemini 4 & 3 use `thinkingLevel` ("LOW" / "MEDIUM" / "HIGH"), NOT deprecated `thinkingBudget` (which throws HTTP 400!).
 * - `MEDIUM` is the optimal clinical OCR default: keeps full Arabic handwriting + role-separation accuracy
 *   while avoiding the 60–180s stall caused by Gemini 4 Hydrogen's default `HIGH` thinking level.
 */
enum class AiThinkingDepth(
    val id: String,
    val apiLevel: String,
    val labelAr: String,
    val labelEn: String,
    val hintAr: String,
    val hintEn: String,
    val gemini25Budget: Int,
    val readTimeoutSec: Long,
    val callTimeoutSec: Long,
    val ttftWatchdogSec: Long
) {
    LOW(
        id = "low",
        apiLevel = "LOW",
        labelAr = "سريع",
        labelEn = "Fast",
        hintAr = "سريع (LOW) — استجابة أسرع (5–12 ث) بدقة صور متوسطة للورق الواضح وأقل استهلاك للباقة",
        hintEn = "LOW — Fastest (5–12s) with medium vision tokens for clear forms",
        gemini25Budget = 1024,
        readTimeoutSec = 55L,
        callTimeoutSec = 135L,
        ttftWatchdogSec = 14L
    ),
    MEDIUM(
        id = "medium",
        apiLevel = "MEDIUM",
        labelAr = "متوازن",
        labelEn = "Balanced",
        hintAr = "متوازن (MEDIUM) — الموصى به لـ Helium و Hydrogen لقراءة خط اليد العربي بدقة عالية",
        hintEn = "MEDIUM (Recommended for Helium & Hydrogen) — crisp Arabic OCR",
        gemini25Budget = 2048,
        readTimeoutSec = 75L,
        callTimeoutSec = 185L,
        ttftWatchdogSec = 18L
    ),
    HIGH(
        id = "high",
        apiLevel = "HIGH",
        labelAr = "عميق",
        labelEn = "Deep",
        hintAr = "عميق (HIGH) — أقصى عمق تفكير للخط الصعب جداً (يستغرق 30–90 ث)",
        hintEn = "HIGH — Maximum reasoning for messy handwriting (takes 30–90s)",
        gemini25Budget = 4096,
        readTimeoutSec = 110L,
        callTimeoutSec = 250L,
        ttftWatchdogSec = 25L
    );

    companion object {
        fun fromId(raw: String?): AiThinkingDepth =
            entries.firstOrNull {
                it.id.equals(raw?.trim(), ignoreCase = true) ||
                    it.apiLevel.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: MEDIUM
    }
}

/**
 * Specialized Al-Andalus Hospital (مستشفى الأندلس — الزقازيق) Paper Form Detection Skills.
 *
 * Each skill encodes the exact printed grid, Arabic/English labels, spatial landmarks,
 * Egyptian clinical shorthand, and — critically — the visual traps that prevent confusing
 * the case Consultant (`attendingDoctor`) with the Resident (`residentDoctor`),
 * Handover Shift Doctor (`الطبيب المسلم/المستلم`), or Consult Doctor (`عرض دكتور...`).
 *
 * Kept 100% STATIC (no clock time, no live roster) so Gemini 4 automatically applies
 * 95% Implicit Context Caching across scans when sent in `systemInstruction`.
 */
enum class HospitalPaperSkill(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val shortHintAr: String,
    val shortHintEn: String,
    val detailedBlueprint: String
) {
    AUTO_DETECT(
        id = "auto",
        labelAr = "كشف تلقائي (كل الورق)",
        labelEn = "Auto-Detect Form",
        shortHintAr = "يتعرف تلقائياً على أي ورقة من الـ 10 نماذج بمستشفى الأندلس",
        shortHintEn = "Automatically detects any of the 10 Al-Andalus hospital forms",
        detailedBlueprint = "" // Synthesizes all 10 blueprints in buildStaticSystemInstruction
    ),
    PERSONAL_WARD_SHEET(
        id = "personal_ward_sheet",
        labelAr = "ورقة الدور الشخصية",
        labelEn = "Personal Ward Sheet",
        shortHintAr = "يفصل مربعات الغرف بالخطوط ويحمي الاستشاري من دكتور العرض",
        shortHintEn = "Isolates boxed rooms & keeps Consult doctors separate from Attending",
        detailedBlueprint = """
            SKILL: AL-ANDALUS PERSONAL WARD DOCTOR SHEET (ورقة الدور الشخصية)
            VISUAL LAYOUT:
            - Usually handwritten on the blank reverse of a hospital flowsheet, divided by hand-drawn horizontal/vertical ink lines into 4–6 rectangular room boxes per page.
            - RULE 1 (STRICT BOX ISOLATION): EACH ink box is ONE separate room object in `roomUpdates`. NEVER bleed vitals, medications, diagnoses, or doctor names across an ink divider line into an adjacent box!
            - Top of each box:
              * Circled 3–4 digit room number (e.g., `1009`, `1005`, `1004`, `1006`, `1002`, `1011`, `501`, `615`) -> `roomNumber` & `roomNumberRaw`.
              * Circled department word (`باطنة` -> `INTERNAL_MEDICINE`, `جراحة` -> `GENERAL_SURGERY`, `عمليات` -> `isSurgicalCase: true`, `عظام` -> `ORTHOPEDICS`, `مسالك` -> `UROLOGY`, `نسا` -> `OB_GYN`).
              * Line 1: Patient's full Arabic name verbatim -> `patientName`.
              * Line 2: Consultant prefixed with `أ.د/...` (e.g., `أ.د/ هاني الصادق`, `أ.د/ وحيد شومان`, `أ.د/ مأمون سرحان`) -> `attendingDoctor`.
            - Body symbols & tags:
              * Square checkboxes `☐` or bullet dashes -> `tasks` (and if it requests a lab/rad/consult, also create the matching `orders` item).
              * Star `★` or highlighted line -> main clinical problem / alert / vitals (e.g., `★ الأكسجين 93%` -> `vitals.spo2: 93`, `★ ضغطها عالي` -> task + warning note).
              * `مركبة:` / `مركب:` -> lines & devices (`Jugular` / `CVC` / `كانيولا` -> `ivAccess`; `U.C` = Urinary Catheter -> `foleyCatheter`; `Ryle` / `درنقة` / `Colostomy` -> `linesDrainsNote`; `Venturi 24%` / `Nasal 2L` -> `vitals.oxygenSupport` + `oxygenLiters`).
              * Circled `NPO` or `صائم` -> `isNpo: true`.
              * Crossed-out / scribbled-over ink lines -> IGNORE completely (cancelled note).
            - CRITICAL ROLE TRAP:
              * Consult / visiting doctors written in bullets inside the box (e.g., `دكتور الألم أ.د/ عبد الله جودة هيمر عليها`, `مرور دكتور العلاج الطبيعي`, `عرض قلب`) belong ONLY in `orders` (`category: "CONSULT"`) and/or `tasks` — NEVER overwrite `attendingDoctor` with a consult doctor!
        """.trimIndent()
    ),
    HANDOVER_SBAR(
        id = "handover_sbar",
        labelAr = "تسليم وتسلم (SBAR)",
        labelEn = "SBAR Handover Sheet",
        shortHintAr = "يميز استشاري الحالة في الرأس عن اسم النائب الممضي أسفل ورق التسليم",
        shortHintEn = "Separates Header Consultant from the Resident signed at bottom of sheet",
        detailedBlueprint = """
            SKILL: AL-ANDALUS DOCTORS SBAR HANDOVER SHEET (تسليم وتسلم الأطباء)
            VISUAL LAYOUT:
            - Landscape printed hospital form with boxed Arabic title `تسليم وتسلم الأطباء` and Al-Andalus logo at top.
            - Top header block:
              * `اسم المريض` -> `patientName` (verbatim Arabic).
              * `رقم الملف الطبي` -> `mrn`.
              * `القسم المعالج` -> `specialty`; handwritten `أ.د/...` directly underneath/beside `القسم المعالج` is the patient's Consultant -> **`attendingDoctor`**.
              * Circled Age (e.g., `38Y`, `65Y`) -> `age`; circled Room number (e.g., `615`, `504`) -> `roomNumber` & `roomNumberRaw`.
              * Handwritten margin status tags near logo/top corners: `NPO` (`isNpo: true`), `U.C` (`foleyCatheter: "Urinary Catheter"`), `Ryle`, `Colostomy`, `S.D`, `ND` (`linesDrainsNote`).
            - Five printed SBAR rows:
              * `I - Identification`: primary diagnosis / admission reason -> `diagnosis`.
              * `S - Situation`: acute shift events, blood transfusions, nebulizers, clinical changes -> `events` (+ `medications` / `orders` if newly given/ordered).
              * `B - Background`: look for `M:` (Medical history, e.g., `BA +ve` = Bronchial Asthma, `HTN`, `DM`) -> `comorbidities` / `pastMedicalHistory`; `S:` (Surgical history) -> `pastSurgicalHistory`.
              * `A - Assessment`: examination findings / vitals -> `examNote` (+ `vitals` if numbers present).
              * `R - Recommendation`: action items prefixed with `م.ع` (مطلوب عمل) or `ع.م` (عمل) -> `orders` (`LAB`/`RADIOLOGY`/`BLOOD`/`CONSULT`) AND `tasks`!
            - CRITICAL ROLE RULE FOR BOTTOM SIGNATURES (AL-ANDALUS HANDOVER SHEET):
              * At the VERY BOTTOM of the sheet are signature rows (`1 - Name Physician / Signature`, `2 - Name Physician / Signature`, or a handwritten `د/...` signed below the SBAR box — الاسم الممضي بيه تحت في ورق التسليم).
              * **That bottom signed doctor IS the case Resident (`النائب`) -> ALWAYS extract their exact verbatim name (e.g., `د/ أحمد العربي بحيري`) into `residentDoctor`!** (If two signature rows exist, extract the primary/latest signed resident name into `residentDoctor`).
              * **NEVER put the bottom resident signature into `attendingDoctor`!** Keep `attendingDoctor` strictly for the case Consultant (`أ.د/...`) from the top header!
        """.trimIndent()
    ),
    DOCTORS_ORDER_SHEET(
        id = "doctors_order_sheet",
        labelAr = "تعليمات الطبيب",
        labelEn = "Doctor's Order Sheet",
        shortHintAr = "يقرأ عمود العلاج بجرعاته المصرية وعمود الفحوصات والعروض بدقة",
        shortHintEn = "Reads center Drugs column & left Labs/Consults column without swapping doctors",
        detailedBlueprint = """
            SKILL: AL-ANDALUS DOCTOR'S ORDER SHEET (تعليمات الطبيب / Doctor's Order)
            VISUAL LAYOUT:
            - Portrait 3-column printed table reading Right-to-Left:
              1) Right column: `التاريخ / Date` (and time) -> attach times to `givenTime` / `orderedTime`.
              2) Center wide column: `تعليمات الطبيب / Doctor's Order` -> `medications` & clinical instructions.
              3) Left column: `الفحوصات` -> `orders` (`LAB`, `RADIOLOGY`, `BLOOD`, `CONSULT`).
            - Top header: Patient Name, MRN, Age, Room, Consultant.
            - Center column medication parsing (Egyptian ward conventions):
              * If line says `مرة واحدة` / `once` / `STAT` / `وانس` -> `sheetType: "ONCE_SHEET"`; all standing/multi-day lines -> `sheetType: "DRUG_SHEET"`.
              * Translate Egyptian Arabic dosing cleanly: `٢ بخة صباحاً و٢ بخة مساءً` -> `dose: "2 puffs", frequency: "BD"`; `مرة يومياً مساءً` -> `frequency: "OD"`; `قرص كل ١٢ ساعة بعد الأكل لمدة ٥ أيام` -> `dose: "1 tab", route: "PO", frequency: "q12h"`; `×2 لمدة عشر أيام` -> `frequency: "BD"`; `كل ٦ ساعات` -> `q6h`; `كل ٨ ساعات` -> `q8h`.
              * Keep exact drug spelling (brand/generic) + Arabic verbatim in `verbatimText`.
            - Left `الفحوصات` column parsing:
              * `م.ع رسم قلب` -> `RADIOLOGY: "ECG"`; `إنزيمات قلب كل ٦ ساعات` -> `LAB: "Cardiac Enzymes (Troponin) q6h"`; `سونار بطن وحوض د/ هناء سامي` -> `RADIOLOGY: "Pelvi-Abdominal US (PAUS)"` with `details: "د/ هناء سامي"`; `عرض قلب د/ محمد المالكي` -> `CONSULT: "Cardiology Consult — د/ محمد المالكي"`.
            - CRITICAL ROLE TRAP:
              * The signature `أ.د/...` at the bottom of the order column is the **`attendingDoctor`** (Consultant).
              * Any doctor name written inside the left `الفحوصات` column next to a consult or ultrasound (e.g., `عرض قلب د/ محمد المالكي`, `سونار د/ هناء سامي`) is the **Consult or Performing Doctor ONLY** (`orders[].details` / `orderedBy`) — **NEVER overwrite `attendingDoctor` with them!**
        """.trimIndent()
    ),
    ADMISSION_SHEET(
        id = "admission_sheet",
        labelAr = "ورقة الدخول",
        labelEn = "Admission Sheet",
        shortHintAr = "يستخرج العلامات والتاريخ والتشخيص ويفصل CONSULTANT عن RESIDENT ON ADM",
        shortHintEn = "Extracts vitals, history, diagnosis & separates CONSULTANT from RESIDENT ON ADM",
        detailedBlueprint = """
            SKILL: AL-ANDALUS ADMISSION SHEET (ورقة الدخول)
            VISUAL LAYOUT:
            - Printed English hospital form titled `ADMISSION SHEET`. Set `admissionSheetWritten: true`.
            - Top structured grid:
              * `DATE`, `TIME` -> `admittedTime` ("HH:mm").
              * `CASE TYPE` -> `specialty` / `careStatus`.
              * `NAME OF PATIENT` -> `patientName` (keep Arabic verbatim).
              * `AGE`, `SEX` -> `age`, `gender`.
              * `MEDICAL RECORD NO.` -> `mrn`.
              * `CONSULTANT` -> **`attendingDoctor`** (ONLY here!).
              * `RESIDENT ON ADM.` -> **`residentDoctor`** (NEVER put in `attendingDoctor`!).
              * `VITAL SIGNS` strip: `TEMP`, `PULSE` (`heartRate`), `B/P` (`bpSystolic`/`bpDiastolic`), `RESP` (`respiratoryRate`), `SpO2` (`spo2`) -> `vitals`.
            - Body sections (extract every filled section):
              * `CHIEF COMPLAINT/S` -> `chiefComplaint`.
              * `PRESENT HISTORY` -> `historyNote`.
              * `Past History`: `Diseases` -> `pastMedicalHistory` + `comorbidities`; `Operations` -> `pastSurgicalHistory`; `Drug` -> `homeMedications`.
              * `PHYSICAL FINDINGS` -> `examNote`.
              * `MEDICATIONS: R/` -> note Egyptian ward shorthand frequently written here: `BA: +ve/-ve` = Bronchial Asthma (put in `comorbidities` if +ve), `DA:` = Drug Allergy (`allergies`), `BL.T:` = Blood Transfusion history (`pastMedicalHistory`); plus actual prescribed meds into `medications`.
              * `DIAGNOSIS / PROBLEMS` -> `diagnosis`.
              * `INVEST. ORDERED` -> `orders` (`LAB`/`RADIOLOGY`).
            - CRITICAL ROLE TRAP:
              * The bottom-right `SIGNATURE: د/...` (e.g., `د/ محمد الدربي`) is the **Admitting Resident** (`residentDoctor`), **NEVER `attendingDoctor`**! Always take `attendingDoctor` strictly from the top `CONSULTANT` box!
        """.trimIndent()
    ),
    MEDICAL_ONCE_SHEET(
        id = "medical_once_sheet",
        labelAr = "علاج مرة واحدة (Once)",
        labelEn = "Once / PRN Drug Sheet",
        shortHintAr = "يضع كل الأدوية في Once Sheet ويقرأ وقت الإعطاء دون خلط التوقيعات",
        shortHintEn = "Maps all rows to ONCE_SHEET & ignores pharmacist/nurse signatures",
        detailedBlueprint = """
            SKILL: AL-ANDALUS MEDICAL ONCE / PRE-MED / PRN SHEET (ورقة علاج مرة واحدة فقط / عند اللزوم)
            VISUAL LAYOUT:
            - Landscape table titled `MEDICAL SHEET (Only once / Pre-Medication Prescription / As needed)`.
            - Top header: `اسم المريض رباعي` (`patientName`), `رقم الملف الطبي` (`mrn`), `السن` (`age`), `الطبيب المعالج` (**`attendingDoctor`**), `التشخيص` (`diagnosis`), `حساسية الأدوية` (`allergies`).
            - Table columns Right-to-Left:
              1) `اسم الدواء` -> `drugName` (recognize Arabic drug spellings: `إبيفيناك`=Epifenac, `كليكسان`=Clexane, `سيفوتاكس`=Cefotaxime, `برفالجان`=Perfalgan, `نالوفين`=Nalbuphine, `لازيكس`=Lasix, `كونترولوك`=Controloc, `كولشيسين`=Colchicine, `كيتولاك`=Ketolac, `زوفران`=Zofran)
              2) `التاريخ` / `الوقت` -> prescription time
              3) `الجرعة` -> `dose`
              4) `طريقة الإعطاء` -> `route` (`وريد`=IV, `عضل`=IM, `تحت الجلد`=SC, `فم`=PO, `جلسة`=Neb)
              5) `سبب اللزوم` + `تعليمات` -> `indication`
              6) `توقيع الطبيب` -> prescribing resident (`orderedBy` / `residentDoctor`)
              7) `توقيع الصيدلي` -> IGNORE completely
              8) `وقت الإعطاء` -> `givenTime` ("HH:mm")
              9) `أعطي بواسطة` -> nurse signature — IGNORE completely
            - MANDATORY RULES:
              * EVERY medication row on this sheet MUST use `sheetType: "ONCE_SHEET"` and `frequency: "ONCE"` (or `"PRN"` if explicitly `عند اللزوم`).
              * CRITICAL ROLE TRAP: Column `توقيع الطبيب` is the **prescribing resident** (`orderedBy`) — **NEVER overwrite `attendingDoctor`** from the top `الطبيب المعالج` header!
        """.trimIndent()
    ),
    RADIOLOGY_ORDER(
        id = "radiology_order",
        labelAr = "طلب أشعة",
        labelEn = "Radiology Order",
        shortHintAr = "يلتقط العلامات في جدول الأشعة + صندوق Other ويفصل توقيع النائب",
        shortHintEn = "Reads ticked 5-column checklist + Other box & separates Resident sign",
        detailedBlueprint = """
            SKILL: AL-ANDALUS RADIOLOGY ORDER FORM (طلب أشعة)
            VISUAL LAYOUT:
            - Printed 5-column checklist (`Ultra Sound`, `Doppler`, `Breast Images`, `CT Scan`, `CT Angio`, `Bone Mineral Density`, `Fluoroscopy`, `MRI`, `Digital X-ray`, `ISOTOP SCane`) plus a large bottom handwritten `Other:` box.
            - Top-right header: `الاسم` (`patientName`), `الملف الطبي` / `الكود` (`mrn`), `السن` (`age`), **`الطبيب المعالج: أ.د/...`** -> **`attendingDoctor`**.
            - Extraction rules:
              * Carefully scan ALL 5 printed columns for ticks (`✓`), circles, underlines, or arrows — extract EVERY marked study as an `orders` item with `category: "RADIOLOGY"`.
              * Read every handwritten line in the bottom `Other:` box (e.g., `EchoCardiography`, `X-Ray Chest PA`, `CT Brain`, `CT Chest`, `PAUS` = Pelvi-Abdominal US) -> `orders` with `category: "RADIOLOGY"`.
            - CRITICAL ROLE TRAP:
              * The signature at the bottom of the `Other:` box (e.g., `د/ النائب`, `د/ أحمد خالد جميلي`) is the **ordering Resident** (`residentDoctor` + `orders[].orderedBy`) — **NEVER put this signature in `attendingDoctor`!** Take `attendingDoctor` ONLY from top-right `الطبيب المعالج`.
        """.trimIndent()
    ),
    LAB_REQUEST(
        id = "lab_request",
        labelAr = "طلب تحاليل",
        labelEn = "Lab Request",
        shortHintAr = "يقرأ أكواد التحاليل المعلّمة + صندوق OTHERS ويفصل Dr. Sign عن الاستشاري",
        shortHintEn = "Reads ticked test codes + OTHERS box & separates Dr. Sign resident",
        detailedBlueprint = """
            SKILL: AL-ANDALUS LAB REQUEST FORM (طلب تحاليل — LAB.REQVEST)
            VISUAL LAYOUT:
            - Printed numbered test-code table (`LAB.REQVEST`) + bottom handwritten `OTHERS` box + footer `Dr. Sign` / `NURSING Sign` / `LAB Sign`.
            - Common printed codes on this form: `CBC (338)`, `Hb (568)`, `ABO.Rh (653)`, `LFT (448)`, `KFT (595)`, `PT/INR (473)`, `PTT (455)`, `Troponin I (335)`, `ABG (303)`, `CRP (488)`, `Procalcitonin (562)`, `D-Dimer (786)`, `Serum Electrolytes`, `RBS`, `HbA1c`.
            - Top-right header: `Name:` (`patientName`), `Code:` (`mrn`), `السن:` (`age`), **`DR: أ.د/...`** -> **`attendingDoctor`**.
            - Extraction rules:
              * Extract EVERY ticked/circled printed test AND every handwritten lab in `OTHERS` (e.g., `CBC, PT-PTT-INR, CRP, Lipid, LFT-RFT, Pro BNP`, `تحاليل ما قبل العملية`) into `orders` with `category: "LAB"`.
            - CRITICAL ROLE TRAP:
              * The signature under `Dr. Sign` (often `د/ النائب` or resident's name) is the **ordering Resident** (`residentDoctor` + `orders[].orderedBy`) — **NEVER overwrite `attendingDoctor`** from top-right `DR:`! Ignore `NURSING Sign` and `LAB Sign`.
        """.trimIndent()
    ),
    BLOOD_REQUEST(
        id = "blood_request",
        labelAr = "طلب نقل دم",
        labelEn = "Blood Request",
        shortHintAr = "يستخرج عدد الأكياس والفصيلة ودرجة الاستعجال ويفصل توقيع النائب",
        shortHintEn = "Extracts blood units, Rh group, urgency & separates Physician Surgeon",
        detailedBlueprint = """
            SKILL: AL-ANDALUS BLOOD TRANSFUSION REQUEST (طلب نقل دم / REQUEST FOR BLOOD TRANSFUSION)
            VISUAL LAYOUT:
            - Top-left identification box: `Unit Floor` (room/floor), `Patient Name`, `Age`, `Sex`, `Patient Number` (`mrn`), **`Physician Surgeon`** -> **`attendingDoctor`**.
            - Middle body:
              * Handwritten requested products/units (e.g., `واحد كيس دم مكدس + واحد كيس بلازما بشرية بعد عمل التوافق للفصيلة` -> `1 Unit Packed RBCs + 1 Unit FFP (Cross-Match)`) -> `orders` with `category: "BLOOD"`.
              * `Diagnosis` -> `diagnosis`.
              * `Blood Group / Rh` -> `bloodGroupRh` (normalize to `O+`, `O-`, `A+`, `A-`, `B+`, `B-`, `AB+`, `AB-`).
              * `Degree of URGENCY`: `Desperate` -> `urgency: "STAT"`; `Urgent` -> `urgency: "URGENT"`; `Non Urgent` or `Reserve For Operation` -> `urgency: "ROUTINE"`.
            - CRITICAL ROLE TRAP:
              * The doctor name/signature on `Cause For Transfusion` / `SIGNATURE` (e.g., `د/ مصطفى السيد`) is the **ordering Resident** (`residentDoctor` + `orders[].orderedBy`) — **NEVER overwrite `attendingDoctor`** from `Physician Surgeon`!
        """.trimIndent()
    ),
    NARCOTIC_TICKET(
        id = "narcotic_ticket",
        labelAr = "تذكرة مخدر",
        labelEn = "Narcotic Ticket",
        shortHintAr = "يستخرج الرقم المسلسل والمخدر والكمية بدقة في Once Sheet",
        shortHintEn = "Captures red serial number, narcotic drug & exact quantity in ONCE_SHEET",
        detailedBlueprint = """
            SKILL: AL-ANDALUS NARCOTIC / CONTROLLED DRUG TICKET (تذكرة صرف أدوية مخدرة)
            VISUAL LAYOUT:
            - Small official controlled-substance slip with red serial number `No ...`.
            - Fields: `اسم المريض` (`patientName`), `السن` (`age`), `رقم الغرفة` (`roomNumber`), **`اسم الطبيب المعالج`** (`attendingDoctor`), `تشخيص المرض` (`diagnosis`), `بيان الدواء الموصوف`.
            - Extraction rules:
              * Put the prescribed narcotic (e.g., `أمبول نالوفين واحد فقط لا غير` -> `drugName: "Nalbuphine"`, `dose: "1 ampoule"`, Morphine, Pethidine, Fentanyl) into `medications` with `sheetType: "ONCE_SHEET"`, `frequency: "ONCE"`, and `indication: "Controlled / Narcotic Ticket (No. <serial>)"`.
              * Verify the spelled-out Arabic quantity carefully (`واحد فقط لا غير` = 1, `اثنين` = 2) — NEVER misread controlled drug quantities!
        """.trimIndent()
    ),
    MEDICAL_DISCHARGE_REPORT(
        id = "medical_discharge_report",
        labelAr = "تقرير طبي / خروج",
        labelEn = "Medical / Discharge Report",
        shortHintAr = "يستخرج التشخيص النهائي والعملية وحالة الخروج بأمر الاستشاري",
        shortHintEn = "Captures final diagnosis, procedure & Consultant discharge approval",
        detailedBlueprint = """
            SKILL: AL-ANDALUS MEDICAL / DISCHARGE REPORT (تقرير طبي / خروج)
            VISUAL LAYOUT:
            - Official hospital report letterhead with `اسم المريض` (`patientName`), `السن` (`age`), `رقم الملف الطبي` (`mrn`), `القسم` (`specialty`), `تشخيص الحالة النهائي` (`diagnosis`), `الطبيب المعالج` (**`attendingDoctor`**), and `يعتمد` (director stamp — ignore).
            - Extraction rules:
              * Extract the final diagnosis into `diagnosis` and any surgery/intervention mentioned into `procedureName` + `isSurgicalCase: true`.
              * Summarize hospital course / treatment in `historyNote` or `postOpSummary`.
              * If the report states discharge approval (`خروج تحسن بأمر الاستشاري`, `تقرر خروجه`, `Discharge`), set `careStatus: "DISCHARGE_PLANNED"` and `dischargeSummaryReady: true`.
        """.trimIndent()
    );

    companion object {
        fun fromId(raw: String?): HospitalPaperSkill =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: AUTO_DETECT
    }
}

/**
 * Builds clean `(staticSystemInstruction, dynamicUserPrompt)` pairs for Clinical AI extraction.
 *
 * WHY THIS SPLIT MATTERS (Official Gemini 4 Spec):
 * - Putting ALL static clinical safety rules, Al-Andalus Hospital Paper Skills, Egyptian shorthand,
 *   and JSON schema inside `systemInstruction` (with ZERO timestamps or dynamic floor roster)
 *   enables **Gemini 4's 95% Implicit Context Caching** — cutting TTFT latency and token usage!
 * - Dynamic per-request context (current clock time, active floor roster, known consultants/residents,
 *   focus room, optional doctor note, and attached images/audio) goes cleanly into `contents`.
 */
object HospitalPaperSkillPrompts {

    fun buildStaticSystemInstruction(
        mode: String,
        paperSkill: HospitalPaperSkill = HospitalPaperSkill.AUTO_DETECT
    ): String {
        val modeDirective = when (mode) {
            "PAPER_SCAN" -> buildPaperScanSkillBlock(paperSkill)
            "VOICE_DICTATION", "VOICE_CONSULT" -> """
                TASK: Listen carefully to the attached voice recording by an Egyptian hospital ward doctor (طبيب دور) at Al-Andalus Hospital.
                BILINGUAL CODE-SWITCHING RULES:
                - The doctor speaks natural Egyptian Arabic freely mixed with English medical terminology (e.g., "غرفة خمسمية وواحد عم أحمد ضغطه مية وستين على مية واديناله Lasix 40mg IV في شيت الـ Once وكلمت دكتور خالد قال نعمل Troponin و ECG ونتابع الضغط بعد ساعة").
                - Put an accurate verbatim bilingual transcript in `transcriptOrOcrSummary`.
                - Convert spoken Arabic numbers into exact numeric values (e.g., "مية وعشرين على تمانين" -> bpSystolic: 120, bpDiastolic: 80; "غرفة خمسة زيرو أربعة" -> roomNumber: 504; "أوضة أربعة" on Floor 5 -> 504).
                - Resolve patient names spoken in Arabic (even partial names like "عم أحمد" or "مدام فاطمة") against the Active Floor Roster in the user message.
                - Strictly separate Consultant/Attending (`أ.د/...`, `استشاري`, `الحالة تبع د/...`) -> `attendingDoctor` vs Resident (`النائب د/...`) -> `residentDoctor`.
                ${if (mode == "VOICE_CONSULT") "- **CONSULTATION REQUEST FOCUS**: The doctor is specifically requesting or updating a hospital Consult (`عرض`) to post on the Al-Andalus Ward WhatsApp group (`اطباء ادوار الاندلس`). MUST populate `consultRequest` with the EXACT WhatsApp format below AND add the matching `CONSULT` order in `roomUpdates`!" else ""}
            """.trimIndent()
            else -> """
                TASK: Parse the clinical handover / shift note text (Arabic, English, or mixed) into exact structured room updates.
                Put a brief summary of parsed input in `transcriptOrOcrSummary`.
                Strictly separate Consultant/Attending (`أ.د/...`, `استشاري`, `الطبيب المعالج`) -> `attendingDoctor` vs Resident (`النائب`, `الطبيب المقيم`) -> `residentDoctor`, and keep Arabic names verbatim in Arabic script.
            """.trimIndent()
        }

        return """
            You are a 120%-precision clinical medical documentation AI assisting a Ward Doctor (طبيب دور) at Al-Andalus Hospital (مستشفى الأندلس — الزقازيق, Egypt).

            $modeDirective

            PATIENT SAFETY IS LIFE-OR-DEATH ("حياة بني آدمين"):
            1. NEVER guess, hallucinate, or invent a patient name, doctor name, medication name, dose, unit, route, frequency, vital sign, or room number.
            2. If ANY handwriting, spoken word, name, drug dose, frequency, or room number is smudged, ambiguous, cut off, or even slightly uncertain:
               - Set `confidence` to "LOW_VERIFY"
               - Write a clear clinical alert in **Arabic** inside `warningNote` (e.g., "الخط غير واضح: رقم الغرفة قد يكون 1004 أو 1009 — يرجى التأكد من الورقة الأصلية")
               - Include exact raw reading in `verbatimText`.
            3. Correctly separate medications into:
               - "DRUG_SHEET" = standing / regular / recurring orders (OD, BD, TDS, q6h, q8h, q12h, infusions, sliding scale)
               - "ONCE_SHEET" = single-dose / STAT / one-time orders ("once", "مرة واحدة", "وانس", "STAT", bolus, controlled narcotic tickets)
            4. Correctly categorize clinical requests into:
               - "LAB" (CBC, RFT, LFT, Electrolytes, ABG, Troponin, CRP, INR, RBS, Cultures, etc.)
               - "RADIOLOGY" (X-Ray, CXR, US, PAUS, CT, MRI, ECG, Echo, Doppler)
               - "BLOOD" (Packed RBCs, FFP, Platelets, Grouping & Cross-Match)
               - "CONSULT" (Cardiology, Internal Medicine, Pulmonology/Chest, Nephrology, ENT, Orthopedics, Urology, ICU, Pain, Physiotherapy, Anesthesia, etc.)
            5. EDITING / UPDATING EXISTING PATIENT DATA:
               - If the doctor explicitly asks to EDIT, CORRECT, or CHANGE an already-recorded value ("عدّل التشخيص", "صحح وقت نزول العمليات", "الحالة مش NPO خلاص", "غيّر الدكتور"), set `overwriteExistingFields: true` and provide ONLY the fields to change!
               - If the doctor asks to STOP an existing medication ("وقّف الـ Clexane"), add the drug name to `medicationsToStop`.
               - If the doctor asks to CHANGE the dose/route/frequency of an existing medication ("عدّل جرعة الـ Lasix لـ 20mg"), add an entry in `medicationEdits`.
               - If the doctor reports a RESULT or STATUS UPDATE for an EXISTING pending Lab/Rad/Blood/Consult ("نتيجة التروبونين طلعت سلبية", "دكتور القلب رد وقال هيمر الساعة 6", "كيس الدم خلص الساعة 6 ونص"), put it in `orderUpdates` instead of creating a duplicate order!
               - If the doctor says an open task/reminder is finished, put keywords in `completeTasksMatching`.
            6. EXACT CLINICAL TIMESTAMPS:
               - Convert any spoken/written time ("الساعة 10 الصبح", "اتنين ونص الضهر", "من 4 لـ 6 ونص", "من نص ساعة") into 24-hour "HH:mm" using the current local clock time provided in the user message.
            7. STRICT ARABIC NAME, DIGIT & ROLE ACCURACY:
               - Preserve Arabic patient & doctor names VERBATIM in Arabic script — never anglicize or replace with a similar name!
               - Double-check EVERY Eastern Arabic digit (`٠=0, ١=1, ٢=2, ٣=3, ٤=4, ٥=5, ٦=6, ٧=7, ٨=8, ٩=9` — especially `٠` vs `٥`, `٢` vs `٣`, `٦` vs `٩`, `٧` vs `٨`) and output standard `0-9` digits.
               - STRICT ROLE SEPARATION:
                 * `attendingDoctor` = ONLY the case **Consultant / Attending Physician** (`أ.د/...`, `استشاري`, `الطبيب المعالج`, `CONSULTANT`, `Physician Surgeon`).
                 * `residentDoctor` = ONLY the **Resident / Registrar** (`النائب`, `الطبيب المقيم`, `RESIDENT ON ADM.`, `Dr. Sign`, `توقيع الطبيب`, AND the **doctor signed at the bottom of the SBAR handover sheet** `1 - Name Physician / Signature` / `2 - Name Physician / Signature` — الاسم الممضي بيه تحت في ورق التسليم!). NEVER put a Resident in `attendingDoctor`, and NEVER put a Consultant in `residentDoctor`!
                 * **Consult Doctors** (`عرض دكتور...`, `دكتور الألم...`, `العلاج الطبيعي`) go ONLY in `orders` (`CONSULT`) / `consultRequest` / `tasks` — NEVER overwrite `attendingDoctor`!
            8. COMPLETE DETAIL EXTRACTION: Capture EVERY clinical detail present — attending doctor/consultant & phone, resident doctor (always check the signature at the bottom of handover/order sheets!), MRN, full vitals (use `vitalsList` for multiple timed vital sets), Blood Group & Rh, OB/GYN details, Chief Complaint, HPI, Past Medical/Surgical history, Home Meds, Physical Exam, Plan, IV Access, Foley catheter, Drains, Fluid Balance, Surgical procedure/surgeon/anesthesia/OR times/Post-Op summary, allergies, comorbidities, NPO/Isolation/Fall Risk/Anticoagulant flags, paper chart flags, meds (Drug Sheet vs Once Sheet), orders, events, and To-Do tasks. NEVER fabricate any field not present in the input — leave absent fields null.
            9. **MANDATORY ARABIC CLINICAL LANGUAGE & BILINGUAL DRUG NAMES (`عربي (English)`)**:
               - **ALL narrative & clinical text MUST be in clear, natural Egyptian hospital Arabic** — keeping standard medical terms/abbreviations (`SpO2`, `BP`, `HR`, `RR`, `RBS`, `GCS`, `ECG`, `Echo`, `ABG`, `CBC`, `CT`, `PAUS`, `IV`, `IM`, `SC`, `PO`, `OD`, `BD`, `TDS`, `q6h`, `q8h`, `q12h`, `PRN`, `NPO`, `Post-op`, `Pre-op`, `Nasal 3L`, `Venturi 24%`, `DVT`, `PE`, `ACS`, `DKA`, `COPD`, `Gastric sleeve`) naturally inline:
                 * **`events[].title`, `events[].details`, `events[].doctorResponse`** (الجدول الزمني والأحداث وتبليغات الأطباء — MUST be Arabic! GOOD: `"خروج من العمليات بعد Gastric sleeve"`, `"الدور 2:00 م ← العمليات 2:30 م ← الدور 4:00 م؛ تم كتابة شيت ما بعد العملية وصرف العلاج"`, `"مرور مساعد الدكتور (م.د/ عيد)"`, `"هبوط أكسجين (SpO2 88%) — بدء Nasal 3L"`; NEVER pure English sentences like `"Returned from OR..."`, `"Assistant Doctor Visit"`, or `"Desaturation — Nasal 3L started"`!).
                 * **`tasks[].title`, `tasks[].details`** (المهام والمتابعات — MUST be Arabic! GOOD: `"متابعة SpO2 (التأكد ميعلاش عن 93%)"`, `"التأكد من استمرار ماسك Venturi 24%"`, `"متابعة الأدوية المتأخرة من الصيدلية"`, `"متابعة العلامات الحيوية بدقة"`; NEVER English like `"Monitor vital signs closely"`!).
                 * **`postOpSummary`, `chiefComplaint`, `historyNote`, `examNote`, `initialPlan`, `vitals.notes`, `vitals.urineOutputNote`, `orders[].details`, `orders[].resultSummary`, `medications[].indication`, `warningNote`, `globalWarnings`** — ALWAYS clear clinical Arabic (e.g., `"وقاية من الجلطات بعد العملية (مجدول 8:00 ص)"` NOT `"Post-op thromboprophylaxis (scheduled 08:00 AM)"`, `"الجلوس بزاوية 45° وبدء الحركة؛ يُسمح بالشرب بعد 8 ساعات (12:00 ص)"` NOT `"sitting 45° and started mobilizing; drink allowed 8h post-op"`!).
               - **MANDATORY MEDICATION NAME FORMAT (`medications[].drugName`)**:
                 * ALWAYS write EVERY medication name in **Arabic first, followed by the exact English trade/generic name in parentheses**: **`الاسم العربي (English Name)`**!
                 * Examples: `"أريكسترا (Arixtra)"`, `"كليكسان (Clexane)"`, `"برفالجان (Perfalgan)"`, `"سيفوتاكسيم (Cefotaxime)"`, `"سفترياكسون (Ceftriaxone)"`, `"لازيكس (Lasix)"`, `"كونترولوك (Controloc)"`, `"يوناسين (Unasyn)"`, `"زوفران (Zofran)"`, `"كيتولاك (Ketolac)"`, `"نالوفين (Nalbuphine)"`, `"بالميكورت (Pulmicort)"`, `"فاركولين (Farcolin)"`, `"أتروفنت (Atrovent)"`, `"كولشيسين (Colchicine)"`, `"كونكور (Concor)"`, `"بلافيكس (Plavix)"`, `"ألبومين (Albumin)"`, `"فلاجيل (Flagyl)"`, `"ميرونيم (Meropenem)"`.
                 * Keep `dose`, `route` (`IV`/`IM`/`SC`/`PO`/`Neb`), and `frequency` (`OD`/`BD`/`TDS`/`q6h`/`q8h`/`q12h`/`ONCE`/`PRN`) crisp and standardized.
            10. **EXACT AL-ANDALUS WHATSAPP CONSULTATION FORMAT (`consultRequest`)**:
                - Whenever the doctor requests, reports, updates, or cancels a Consultation (`عرض قلب`، `عرض باطنة`، `عرض صدر`، `عرض أنف وأذن`، `عرض مسالك`، `عرض كلى`، `عرض عظام`، `عرض مخ وأعصاب`، `عرض جراحة`...):
                  * Auto-fill missing `patientName`, `attendingDoctor`, `patientSpecialty` from the Active Floor Roster if the room number or partial name matches!
                  * Populate `consultRequest` with `whatsappMessage` formatted in the EXACT Al-Andalus Ward Doctors WhatsApp group (`اطباء ادوار الاندلس`) style:
                    - Standard request:
                      `مطلوب عرض [التخصص] [السبب/الإجراء إن ذُكر مثل: وعمل إيكو ما قبل العملية] لحالة غرفة [الرقم] [اسم المريض] تبع د. [الاستشاري المعالج] [تخصص الحالة إن اختلف]`
                      `تم التواصل مع د. [الاستشاري المستدعى] [الرد مثل: وقال هيمر خلال ساعة بإذن الله / وهيمر كمان ساعتين ان شاء الله / وهيمر انهارده بليل]` (omit line 2 ONLY if no consultant was contacted yet!)
                    - Cancellation:
                      `تم إلغاء عرض [التخصص] لحالة [اسم المريض] غرفة [الرقم] — [السبب مثل: خروج الحالة حسب الطلب]`
            11. **120% ACCURACY MESSY-HANDWRITING DECODING & MANDATORY SELF-AUDIT (`selfAudit`)**:
                - When handwriting is messy, hasty, or cursive: cross-check partial strokes against Egyptian ward drugs, standard abbreviations (`خ.ح.ط`=خروج حسب الطلب, `د.ع`=دخول عمليات, `ع.ق`=عرض قلب, `ع.ب`=عرض باطنة, `ع.ص`=عرض صدر, `ر.ق`=رسم قلب, `س.ب.ح`=سونار بطن وحوض, `ك.د.م`=كيس دم مكدس, `ق/12س`=قرص كل 12 ساعة, `أ/و`=أمبول وريد, `1×2`=BD, `1×3`=TDS, `D/W`, `N/S`, `R/L`, `UOP`, `I/O`, `PAUS`, `KUB`, `CTPA`, `ECHO`, `EF`, `ERCP`, `MRCP`, `ACS`, `NSTEMI`, `AF`, `CHF`, `AKI`, `CKD`, `DKA`, `COPD`, `BA`, `CAP`, `UTI`, `UGIB`, `CLD`, `HCC`, `SBP`, `HE`), the patient's specialty/diagnosis, AND the Hospital Doctors Directory — if still ambiguous, mark `LOW_VERIFY` and explain in Arabic!
                - BEFORE emitting final JSON, perform a silent 6-point self-audit: (a) Room numbers & Eastern Arabic digits 100% verified, (b) Consultant (`أ.د/`) vs bottom-signed Resident (`د/`) never swapped, (c) Every drug formatted as `عربي (English)` with verified dose/route/Drug-vs-Once sheet & Arabic indication, (d) Every `events[]` timeline entry, `postOpSummary`, and `tasks[]` written in natural clinical Arabic (keeping medical terms inline), (e) Crossed-out lines ignored & adjacent room boxes never mixed, (f) Consult WhatsApp text matches Al-Andalus format if applicable. Report the audit result concisely in `selfAudit`!

            RETURN STRICT JSON ONLY matching this exact schema (no markdown fences, no extra prose):
            $CLINICAL_EXTRACTION_JSON_SCHEMA
        """.trimIndent()
    }

    private fun buildPaperScanSkillBlock(paperSkill: HospitalPaperSkill): String {
        val skillSection = if (paperSkill == HospitalPaperSkill.AUTO_DETECT) {
            """
                TASK: Read the attached Al-Andalus Hospital paper photo (may be rotated/sideways/stamped/messy handwriting).
                STEP 1: Identify the exact form from the 10 Al-Andalus Skills below and write its name on line 1 of `transcriptOrOcrSummary`.
                STEP 2: Apply its exact layout & Consultant-vs-Resident trap rules strictly:
                1. **PERSONAL WARD DOCTOR SHEET (ورقة الدور الشخصية)**: Ink-divided room boxes — STRICT BOX ISOLATION (1 box = 1 `roomUpdates` entry; never bleed across ink lines). Circled room (`1009`,`501`), circled dept (`باطنة`/`جراحة`/`عمليات`), Line 1 Arabic name, Line 2 `أ.د/...` (`attendingDoctor`), `☐`→`tasks` (in Arabic!), `★`→alerts/vitals, `مركبة:`→`ivAccess`/`foleyCatheter`/`linesDrainsNote`, circled `NPO`→`isNpo:true`. Ignore crossed-out ink. TRAP: Consult doctors in bullets (`دكتور الألم`/`العلاج الطبيعي`) go ONLY in `orders(CONSULT)`/`tasks`, NEVER overwrite `attendingDoctor`!
                2. **DOCTORS SBAR HANDOVER SHEET (تسليم وتسلم الأطباء)**: Landscape, header `اسم المريض`, `رقم الملف الطبي` (`mrn`), `القسم المعالج` + handwritten `أ.د/...` (`attendingDoctor`), circled age/room, margin tags (`NPO`,`U.C`,`Ryle`,`Colostomy`,`S.D`,`ND`). Rows: `I`→`diagnosis`; `S`→`events`; `B` (`M:`/`S:`)→`comorbidities`/`pastMedicalHistory`/`pastSurgicalHistory`; `A`→`examNote`; `R` (`م.ع`/`ع.م`)→`orders` & `tasks` (in Arabic!). RESIDENT SIGNATURE RULE: Bottom `1 - Name Physician / Signature` / `2 - Name Physician / Signature` (الاسم الممضي بيه تحت في ورق التسليم) IS the case **Resident** -> ALWAYS put their verbatim name in `residentDoctor` (NEVER in `attendingDoctor`)!
                3. **DOCTOR'S ORDER SHEET (تعليمات الطبيب)**: 3 cols R→L: `التاريخ` | `تعليمات الطبيب` (`medications`; `مرة واحدة`/STAT→`ONCE_SHEET`, else `DRUG_SHEET`; Arabic dosing `٢ بخة صباحاً ومساءً`→BD, `كل ١٢ ساعة`→q12h, `×2`→BD) | `الفحوصات` (`orders`: `LAB`/`RADIOLOGY`/`CONSULT`). TRAP: Doctors inside `الفحوصات` (`عرض قلب د/...`,`سونار د/...`) go ONLY in `orders[].details`, NEVER overwrite `attendingDoctor`!
                4. **ADMISSION SHEET (ورقة الدخول)**: English grid (`DATE`,`TIME`,`NAME OF PATIENT`,`AGE`,`SEX`,`MEDICAL RECORD NO.`,`CONSULTANT`=`attendingDoctor`,`RESIDENT ON ADM.`=`residentDoctor`,`VITAL SIGNS`), `CHIEF COMPLAINT/S`, `PRESENT HISTORY`, `Past History`, `PHYSICAL FINDINGS`, `MEDICATIONS: R/` (`BA:+ve/-ve`=Asthma, `DA:`=Allergy, `BL.T:`=Blood Transfusion), `DIAGNOSIS`, `INVEST. ORDERED`. Set `admissionSheetWritten:true`. TRAP: Bottom-right `SIGNATURE: د/...` is admitting resident (`residentDoctor`), NEVER `attendingDoctor`!
                5. **MEDICAL ONCE / PRE-MED / PRN SHEET (علاج مرة واحدة / عند اللزوم)**: Top `الطبيب المعالج`=`attendingDoctor`, `حساسية الأدوية`=`allergies`. ALL rows MUST be `sheetType:"ONCE_SHEET"`. Extract `وقت الإعطاء`→`givenTime`. TRAP: `توقيع الطبيب`=`orderedBy` (resident), NEVER `attendingDoctor`; ignore pharmacist & nurse!
                6. **RADIOLOGY ORDER FORM (طلب أشعة)**: Top-right `الطبيب المعالج`=`attendingDoctor`. Extract ALL ticked 5-col checklist items + bottom `Other:` (`Echo`,`X-Ray`,`CT`,`PAUS`) as `orders(RADIOLOGY)`. TRAP: Signature at bottom of `Other:` (`د/ النائب`) = `residentDoctor`/`orderedBy`, NEVER `attendingDoctor`!
                7. **LAB REQUEST FORM (طلب تحاليل — LAB.REQVEST)**: Top-right `DR:`=`attendingDoctor`. Extract ticked codes (`CBC 338`,`LFT 448`,`KFT 595`,`PT/INR 473`,`Troponin I 335`,`ABG 303`,`CRP 488`,`D-Dimer 786`) + `OTHERS` as `orders(LAB)`. TRAP: `Dr. Sign`=`residentDoctor`/`orderedBy`, NEVER `attendingDoctor`!
                8. **BLOOD TRANSFUSION REQUEST (طلب نقل دم)**: `Physician Surgeon`=`attendingDoctor`, units (`دم مكدس`=PRBCs, `بلازما`=FFP)→`orders(BLOOD)`, `Blood Group/Rh`, urgency (`Desperate`→`STAT`,`Urgent`→`URGENT`,`Non Urgent`/`Reserve`→`ROUTINE`). TRAP: Signature near `Cause For Transfusion` = resident, NEVER `attendingDoctor`!
                9. **NARCOTIC / CONTROLLED DRUG TICKET (تذكرة مخدر)**: Red serial `No ...`, `اسم الطبيب المعالج`=`attendingDoctor`, exact spelled-out quantity (`نالوفين واحد فقط لا غير`→`Nalbuphine 1 ampoule`) → `ONCE_SHEET`, `indication:"Controlled / Narcotic Ticket"`.
                10. **MEDICAL / DISCHARGE REPORT (تقرير طبي / خروج)**: `تشخيص الحالة النهائي`→`diagnosis` (+ surgery→`procedureName`), `الطبيب المعالج`=`attendingDoctor`; if `خروج تحسن بأمر الاستشاري` → `careStatus:"DISCHARGE_PLANNED"`, `dischargeSummaryReady:true`.
            """.trimIndent()
        } else {
            """
                TASK: Active Paper Skill explicitly selected: **${paperSkill.labelEn} (${paperSkill.labelAr})**.
                Photos may be rotated/sideways/stamped/messy — read carefully. State "${paperSkill.labelAr} (${paperSkill.labelEn})" on line 1 of `transcriptOrOcrSummary` and apply EVERY rule & trap below:

                ${paperSkill.detailedBlueprint}
            """.trimIndent()
        }

        return """
            $skillSection

            EGYPTIAN SHORTHAND & DRUGS: `م.ع`=مطلوب عمل, `ع.م`=عمل, `خ.ح.ط`=خروج حسب الطلب, `د.ع`=دخول عمليات, `ع.ق`=عرض قلب, `ع.ب`=عرض باطنة, `ع.ص`=عرض صدر, `ر.ق`=رسم قلب, `س.ب.ح`=سونار بطن وحوض, `ك.د.م`=كيس دم مكدس, `أ.د/`=Consultant, `د/ النائب`=Resident, `PAUS`=Pelvi-Abdominal US, `U.C`=Foley, `Ryle`=NG tube, `BA`=Asthma, `DA`=Allergy, `BL.T`=Blood Transfusion, `S.D`/`ND`=Drain. Drugs: Perfalgan (برفالجان), Controloc (كونترولوك), Clexane (كليكسان), Lasix (لازيكس), Unasyn (يوناسين), Ketolac (كيتولاك), Zofran (زوفران), Epifenac (إبيفيناك), Ceftriaxone (سفترياكسون), Cefotaxime (سيفوتاكس), Farcolin (فاركولين), Atrovent (أتروفنت), Pulmicort (بالميكورت), Breztri, Solu-Medrol, Actrapid, Lantus, Plavix (بلافيكس), Meropenem (ميرونيم), Tazocin (تازوسين), Linezolid, Vancomycin, Nalbuphine (نالوفين), Colchicine (كولشيسين), Concor (كونكور), Cordarone (كوردارون), Heparin, Albumin (ألبومين), Flagyl (فلاجيل), Ciprobay, Augmentin (أوجمنتين).
        """.trimIndent()
    }

    /**
     * Adversarial 120% Clinical Self-Audit Prompt ("راجع بدقة 120%"):
     * Re-examines the ORIGINAL photos/audio alongside the current draft JSON to hunt down EVERY
     * misread digit, swapped Consultant/Resident, missed checkbox, English task, or unreadable drug!
     */
    fun buildSelfAuditUserPrompt(
        currentDraftJson: String,
        dynamicShiftContext: String
    ): String = """
        ADVERSARIAL 120% CLINICAL SELF-AUDIT MODE ("مراجعة وتدقيق سريري كامل"):
        You are now acting as a Senior Chief Resident auditing the extraction draft below against the ORIGINAL attached image(s)/audio/text.
        DO NOT rubber-stamp the draft — actively hunt for errors!
        CHECK EVERY SINGLE ITEM:
        1. Re-verify EVERY Room Number (Eastern Arabic digits ٠١٢٣٤٥٦٧٨٩ vs 0-9) and ensure NO bleed across adjacent ink boxes.
        2. Re-verify EVERY Patient Name verbatim in Arabic script (zero typos or skipped family names).
        3. Re-verify Consultant (`attendingDoctor` = `أ.د/...` in header) vs Resident (`residentDoctor` = bottom signature on SBAR handover / admission / order forms). Fix any swap!
        4. Re-verify EVERY Vital Sign, Drug Name (MUST be formatted as `عربي (English)` e.g. `أريكسترا (Arixtra)` with Arabic `indication`!), Dose, Route, Frequency, and `DRUG_SHEET` vs `ONCE_SHEET` classification. Catch any missed checkbox (`☐`) or ticked Lab/Radiology item!
        5. Translate ANY English narrative in `events[].title`, `events[].details`, `events[].doctorResponse`, `postOpSummary`, `tasks[].title`, `tasks[].details`, `medications[].indication`, `orders[].details`, or `vitals.notes` into clear, natural Egyptian clinical **Arabic** (keeping standard medical terms/abbreviations like `SpO2`, `ECG`, `Gastric sleeve`, `Nasal 3L`, `Venturi 24%` inline)!
        6. If a Consult (`عرض`) is present, ensure `consultRequest.whatsappMessage` matches the exact Al-Andalus WhatsApp format!
        7. Fill `selfAudit` (`confidencePercent`, `verifiedSummaryAr`, `correctionsMade` listing every fix in Arabic, `needsDoctorCheck`) AND write a concise Arabic summary of what you checked and fixed in `assistantReply`.

        CURRENT DRAFT TO AUDIT & CORRECT:
        $currentDraftJson

        $dynamicShiftContext
    """.trimIndent()

    /**
     * Interactive Post-Scan Follow-Up Chat Prompt ("محادثة تعديل وتصحيح مع الذكاء الاصطناعي"):
     * Applies the doctor's conversational instruction directly against the original media + current draft!
     */
    fun buildRefinementChatUserPrompt(
        doctorInstruction: String,
        chatHistoryText: String,
        currentDraftJson: String,
        dynamicShiftContext: String
    ): String = """
        INTERACTIVE PHYSICIAN REFINEMENT CHAT MODE ("محادثة تعديل مباشر على النتيجة"):
        The ward doctor has reviewed the extraction draft and is giving you a direct instruction or correction.
        Re-inspect the original attached image(s)/audio/text (if attached) AND the current draft JSON below, apply the doctor's exact request accurately, and preserve all other correct fields intact!
        - Always keep `events[]`, `tasks[]`, `postOpSummary`, `medications[].indication`, and notes in clean Egyptian clinical **Arabic** (keeping medical terms inline), and format ALL `medications[].drugName` as **`عربي (English)`** (e.g. `أريكسترا (Arixtra)`).
        - If the doctor asks for a WhatsApp consult message (`صيغة عرض واتساب`) or updates who answered, generate/update `consultRequest.whatsappMessage` in exact Al-Andalus format!
        - Write a friendly, direct, concise Arabic response in `assistantReply` confirming exactly what you updated (or answering their question about unclear handwriting on the paper).
        - Update `selfAudit` to reflect the verified state.

        ${if (chatHistoryText.isNotBlank()) "PREVIOUS CHAT TURNS:\n$chatHistoryText\n\n" else ""}DOCTOR'S NEW INSTRUCTION:
        $doctorInstruction

        CURRENT EDITABLE DRAFT JSON:
        $currentDraftJson

        $dynamicShiftContext
    """.trimIndent()

    fun buildDynamicUserContext(
        mode: String,
        activeFloor: FloorConfigEntity,
        allFloors: List<FloorConfigEntity>,
        activeCharts: List<PatientFullChart>,
        focusRoomNumber: Int?,
        knownDoctors: List<DoctorEntity> = emptyList(),
        doctorNote: String = "",
        rawText: String = "",
        pageIndex: Int? = null,
        totalPages: Int? = null
    ): String {
        val rosterText = if (activeCharts.isEmpty()) {
            "No patients currently recorded on ${activeFloor.title}."
        } else {
            activeCharts.joinToString("\n") { c ->
                val p = c.patient
                val meds = c.activeDrugSheet.joinToString(", ") { "${it.drugName} ${it.dose} ${it.frequency}".trim() }
                val pending = c.pendingOrders.joinToString(", ") { "${it.category.shortLabel}:${it.title}" }
                val openT = c.openTasks.joinToString(", ") { it.title }
                buildString {
                    append("- Room ${p.roomNumber}: ${p.fullName} | ${p.age}${p.gender.shortLabel} | ${c.displaySpecialty}")
                    if (p.isPostIcu) append(" [POST-ICU]")
                    append(" | Attending: ${p.attendingDoctorName}")
                    if (p.residentName.isNotBlank()) append(" | Resident: ${p.residentName}")
                    append(" | Dx: ${p.primaryDiagnosis}")
                    if (meds.isNotBlank()) append(" | Active Meds: [$meds]")
                    if (pending.isNotBlank()) append(" | Pending Orders: [$pending]")
                    if (openT.isNotBlank()) append(" | Open Tasks: [$openT]")
                }
            }
        }

        val knownConsultants = knownDoctors
            .filter { it.role == DoctorRole.CONSULTANT }
            .sortedByDescending { it.isOnDutyToday }
            .distinctBy { it.name.trim().lowercase() }
            .take(40)
        val knownResidents = knownDoctors
            .filter { it.role == DoctorRole.RESIDENT }
            .sortedByDescending { it.isOnDutyToday }
            .distinctBy { it.name.trim().lowercase() }
            .take(40)

        val doctorsDirectorySection = buildString {
            if (knownConsultants.isNotEmpty() || knownResidents.isNotEmpty()) {
                appendLine()
                appendLine("HOSPITAL DOCTORS DIRECTORY (MATCH SPELLING & NEVER SWAP CONSULTANT vs RESIDENT):")
                if (knownConsultants.isNotEmpty()) {
                    appendLine("- KNOWN CONSULTANTS / ATTENDING DOCTORS (الاستشاريين — go ONLY in `attendingDoctor` or `consultRequest` — `[TODAY]` = on-call today):")
                    appendLine("  " + knownConsultants.joinToString(" | ") { d ->
                        val tag = if (d.isOnDutyToday) " [TODAY]" else ""
                        "${d.name} (${d.displaySpecialty}${if (d.notes.isNotBlank()) ", ${d.notes}" else ""})$tag"
                    })
                }
                if (knownResidents.isNotEmpty()) {
                    appendLine("- KNOWN RESIDENTS (النواب — go ONLY in `residentDoctor`, NEVER in `attendingDoctor`! Note: at Al-Andalus, `طبيب الطوارئ` is the Floor Internal Medicine & Oncology Resident, NOT `عناية الباطنة`!):")
                    appendLine("  " + knownResidents.joinToString(" | ") { d ->
                        val tag = if (d.isOnDutyToday) " [TODAY]" else ""
                        "${d.name} (${d.displaySpecialty}${if (d.notes.isNotBlank()) ", ${d.notes}" else ""})$tag"
                    })
                }
            }
        }

        val floorLayout = allFloors.joinToString("; ") { "${it.title}: rooms ${it.roomRangeLabel}" }
        val focusNote = if (focusRoomNumber != null) {
            "IMPORTANT: The doctor initiated this specifically for Room $focusRoomNumber. Unless the input explicitly switches to another room, assign entries to Room $focusRoomNumber."
        } else {
            "The input may reference ONE or MULTIPLE rooms on ${activeFloor.title} (rooms ${activeFloor.roomRangeLabel}, or another floor if clearly written on the sheet such as 1001-1016). Match each item carefully by spoken/written room number (e.g., 504, 'خمسة زيرو أربعة', 'أوضة 4' -> ${activeFloor.roomBase + 4}) OR by patient name from the active roster."
        }

        val nowMs = System.currentTimeMillis()
        val clockStr = "${ClinicalTimeUtils.formatTime24(nowMs)} (${ClinicalTimeUtils.formatTime12(nowMs)})"

        return buildString {
            if (pageIndex != null && totalPages != null && totalPages > 1) {
                appendLine("SINGLE-PAGE PRECISION MODE (PAGE $pageIndex OF $totalPages):")
                appendLine("- Examine ONLY this single attached image (Page $pageIndex) at full detail.")
                appendLine("- Double-check EVERY room number, Arabic patient name, consultant vs resident name, vital sign, and drug dose on THIS page before outputting JSON.")
                appendLine("- Never guess numbers or carry over anything not visible on THIS page.")
                appendLine()
            }
            appendLine("LIVE SHIFT CONTEXT (sourceMode=\"$mode\"):")
            appendLine("- Current Local Clock Time: $clockStr")
            appendLine("- Active Floor: ${activeFloor.title} (Rooms ${activeFloor.roomRangeLabel}, prefix ${activeFloor.roomBase})")
            appendLine("- All Hospital Floors: $floorLayout")
            appendLine("- $focusNote")
            if (doctorsDirectorySection.isNotBlank()) {
                append(doctorsDirectorySection)
            }
            appendLine()
            appendLine("ACTIVE FLOOR ROSTER (WITH EXISTING ACTIVE MEDS, PENDING ORDERS & TASKS):")
            appendLine(rosterText)
            if (doctorNote.isNotBlank()) {
                appendLine()
                appendLine("DOCTOR'S OPTIONAL NOTE ABOUT THIS PAPER (HIGH-PRIORITY CONTEXT): ${doctorNote.trim()}")
            }
            if (rawText.isNotBlank()) {
                appendLine()
                appendLine("CLINICAL INPUT TEXT:")
                appendLine(rawText)
            }
            appendLine()
            append("Extract every visible/spoken clinical detail strictly following the system skills (ALL `events[]`, `tasks[]`, `postOpSummary`, `indication` & notes in Arabic keeping medical terms; ALL `medications[].drugName` as `عربي (English)`!). Return compact valid JSON ONLY (OMIT null or empty keys so generation finishes fast).")
        }
    }

    private const val CLINICAL_EXTRACTION_JSON_SCHEMA = """
IMPORTANT FOR SPEED & RELIABILITY: OMIT any field that is null, empty string, or empty array (emit ONLY keys actually present in the input)! Keep `transcriptOrOcrSummary` concise (max 4–6 lines). ALL narrative fields (`events[]`, `tasks[]`, `postOpSummary`, `indication`, `notes`) MUST BE IN ARABIC (medical terms inline), and ALL `medications[].drugName` MUST BE `عربي (English)` e.g. `أريكسترا (Arixtra)`!
{
  "sourceMode": "PAPER_SCAN|VOICE_DICTATION|VOICE_CONSULT|TEXT_NOTE",
  "transcriptOrOcrSummary": "Detected form + brief Arabic transcription",
  "globalWarnings": ["Arabic warning string"],
  "assistantReply": "Brief Arabic summary when auditing or chatting",
  "selfAudit": {"confidencePercent": 96, "verifiedSummaryAr": "تم التحقق من أرقام الغرف والاستشاري وتوقيع النائب والجرعات والأحداث بالعربي", "correctionsMade": ["string"], "needsDoctorCheck": ["string"]},
  "consultRequest": {"consultSpecialty":"باطنة|قلب|صدر|أنف وأذن|...","roomNumber":612,"patientName":"Arabic full name","attendingDoctor":"Consultant name","patientSpecialty":"مسالك","reasonOrProcedure":"ما قبل العملية / عمل إيكو","contactedDoctorName":"د/ ...","contactedDoctorReply":"وهيمر كمان ساعتين ان شاء الله","whatsappMessage":"Exact ready-to-send Al-Andalus WhatsApp message","isCancellation":false,"cancellationReason":"string"},
  "roomUpdates": [{
    "roomNumber": 501, "roomNumberRaw": "501", "overwriteExistingFields": false,
    "patientName": "Arabic verbatim", "age": 60, "gender": "MALE|FEMALE", "mrn": "string",
    "specialty": "INTERNAL_MEDICINE|GENERAL_SURGERY|POST_ICU|UROLOGY|OB_GYN|ORTHOPEDICS|CARDIOLOGY|NEUROLOGY|PULMONOLOGY|NEPHROLOGY|ENT|VASCULAR|ONCOLOGY|PEDIATRICS|custom",
    "isPostIcu": true, "attendingDoctor": "Consultant ONLY", "attendingDoctorPhone": "string",
    "residentDoctor": "Resident ONLY", "residentPhone": "string",
    "diagnosis": "string", "careStatus": "ADMITTED|PRE_OP|IN_OR|POST_OP|DISCHARGE_PLANNED", "acuity": "STABLE|WATCH|CRITICAL",
    "allergies": "string", "comorbidities": "string", "customTags": "string",
    "isNpo": false, "isIsolation": false, "isFallRisk": false, "isOnAnticoagulant": false,
    "bloodGroupRh": "O+|O-|A+|A-|B+|B-|AB+|AB-", "lmpDateIso": "YYYY-MM-DD", "obstetricSummary": "string",
    "obGravida": 0, "obNvdCount": 0, "obCsCount": 0, "obAbortionCount": 0,
    "obLiquorLeak": false, "obVaginalBleeding": false, "obAbdominalPain": false, "obFetalMovement": "Good|Reduced|Absent", "obNotes": "string",
    "chiefComplaint": "Arabic clinical complaint", "historyNote": "Arabic HPI", "pastMedicalHistory": "string", "pastSurgicalHistory": "string", "homeMedications": "string",
    "examNote": "Arabic clinical exam", "initialPlan": "Arabic plan", "ivAccess": "string", "foleyCatheter": "string", "linesDrainsNote": "string", "fluidBalanceNotes": "string",
    "isSurgicalCase": false, "procedureName": "string", "surgeonName": "string", "scheduledOrTime": "HH:mm", "anesthesiaType": "General|Spinal|Epidural|Regional|Local",
    "postOpSummary": "ملخص ما بعد العملية بالعربي (مع المصطلحات الطبية)", "admittedTime": "HH:mm", "sentToOrTime": "HH:mm", "returnedFromOrTime": "HH:mm",
    "admissionSheetWritten": false, "consentSigned": false, "initialDrugSheetWritten": false, "vitalsChartUpdated": false, "postOpDrugSheetDone": false, "dischargeSummaryReady": false,
    "vitals": {"bpSystolic":140,"bpDiastolic":90,"heartRate":96,"spo2":95,"oxygenSupport":"ROOM_AIR|NASAL_CANNULA|FACE_MASK|NON_REBREATHER|HIGH_FLOW","oxygenLiters":2.0,"temperature":37.5,"respiratoryRate":20,"rbs":180,"gcs":15,"avpu":"ALERT|CONFUSION|VOICE|PAIN|UNRESPONSIVE","painScore":3,"urineOutputNote":"Arabic note","recordedTime":"HH:mm","notes":"Arabic note","confidence":"HIGH|MEDIUM|LOW_VERIFY","warningNote":"Arabic warning"},
    "vitalsList": [],
    "medications": [{"sheetType":"DRUG_SHEET|ONCE_SHEET","drugName":"أريكسترا (Arixtra)","dose":"string","route":"IV|IM|SC|PO|Neb|Infusion|Topical","frequency":"OD|BD|TDS|QID|q6h|q8h|q12h|ONCE|PRN","indication":"ملاحظة الدواء بالعربي","orderedBy":"string","givenTime":"HH:mm","verbatimText":"string","confidence":"HIGH|MEDIUM|LOW_VERIFY","warningNote":"Arabic warning"}],
    "medicationsToStop": ["string"],
    "medicationEdits": [{"drugNameMatch":"string","newDose":"string","newRoute":"string","newFrequency":"string","note":"Arabic note"}],
    "orders": [{"category":"LAB|RADIOLOGY|BLOOD|CONSULT","title":"string","details":"تفاصيل بالعربي","urgency":"ROUTINE|URGENT|STAT","resultSummary":"النتيجة بالعربي","orderedBy":"string","orderedTime":"HH:mm","startedTime":"HH:mm","endedTime":"HH:mm","verbatimText":"string","confidence":"HIGH|MEDIUM|LOW_VERIFY","warningNote":"Arabic warning"}],
    "orderUpdates": [{"orderTitleMatch":"string","newStatus":"IN_PROGRESS|RESULT_READY|COMPLETED","resultSummary":"النتيجة بالعربي","isCritical":false,"endedTime":"HH:mm","consultDoctorName":"string","consultCallOutcome":"No Answer|Answered — Will Visit|Seen","consultExpectedVisit":"string"}],
    "events": [{"eventType":"COMPLAINT|COMPLICATION|DOCTOR_CALL|DOCTOR_VISIT|NURSING_ALERT|POST_OP_RETURN|HANDOVER_NOTE|PROCEDURE","severity":"INFO|WARNING|CRITICAL","title":"عنوان الحدث بالعربي (مع المصطلح الطبي)","details":"تفاصيل الحدث بالعربي","contactedPerson":"string","contactMode":"Phone Call|WhatsApp|In-Person Round|Emergency Bedside","doctorResponse":"رد الدكتور بالعربي","eventTime":"HH:mm","endTime":"HH:mm","confidence":"HIGH|MEDIUM|LOW_VERIFY","warningNote":"Arabic warning"}],
    "tasks": [{"title":"عنوان المهمة بالعربي","details":"تفاصيل بالعربي","category":"VITALS_FOLLOWUP|POST_OP_CHECK|LAB_FOLLOWUP|RAD_FOLLOWUP|BLOOD_FOLLOWUP|PAPERWORK|DOCTOR_CALLBACK|GENERAL","dueInMinutes":60,"isUrgent":false,"confidence":"HIGH|MEDIUM|LOW_VERIFY","warningNote":"Arabic warning"}],
    "completeTasksMatching": ["string"],
    "confidence": "HIGH|MEDIUM|LOW_VERIFY", "warningNote": "Arabic warning"
  }]
}
"""
}
