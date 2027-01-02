# Al-Andalus Hospital Paper Detection Skills (`HospitalPaperSkills`)

This document describes the 10 specialized paper OCR blueprints built into **Andalus Ward** (`v1.5.0+`) in [`HospitalPaperSkills.kt`](../app/src/main/java/com/andalushospital/warddoctor/ai/HospitalPaperSkills.kt).

Every skill is delivered inside the static **`systemInstruction`** (separated from dynamic shift clock time and live floor roster in `contents`), enabling **Gemini 4's automatic 95% Implicit Context Caching** for faster TTFT and consistent structured extraction across all providers (Gemini Helium/Hydrogen/Flash, Groq Llama 4 Vision, OpenRouter, Mistral Pixtral).

## Supported Paper Skills

| # | Skill ID | Arabic Name | Key Visual Landmarks | Critical Role-Separation Trap |
|---|---|---|---|---|
| 0 | `auto` | كشف تلقائي (كل الورق) | Automatically identifies any of the 10 forms below | Applies full role-separation & Arabic verbatim rules |
| 1 | `personal_ward_sheet` | ورقة الدور الشخصية | Ink-divided room boxes, circled room & dept, `☐` tasks, `★` alerts, `مركبة:` lines, circled `NPO` | Consult doctors in bullets (`دكتور الألم`, `العلاج الطبيعي`) NEVER overwrite `attendingDoctor` |
| 2 | `handover_sbar` | تسليم وتسلم (SBAR) | Landscape `تسليم وتسلم الأطباء`, rows `I/S/B/A/R`, `أ.د/...` under `القسم المعالج`, margin tags (`U.C`, `Ryle`, `NPO`) | Bottom `1 - Name Physician` / `2 - Name Physician` are shift handover doctors — NEVER `attendingDoctor` |
| 3 | `doctors_order_sheet` | تعليمات الطبيب | 3 columns R→L: `التاريخ` \| `تعليمات الطبيب` \| `الفحوصات` | Doctors inside `الفحوصات` (`عرض قلب د/...`, `سونار د/...`) are consult/US doctors ONLY |
| 4 | `admission_sheet` | ورقة الدخول | English `ADMISSION SHEET` grid, `CONSULTANT` vs `RESIDENT ON ADM.`, `VITAL SIGNS`, `BA/DA/BL.T` | Bottom-right `SIGNATURE: د/...` is Admitting Resident (`residentDoctor`), NEVER `attendingDoctor` |
| 5 | `medical_once_sheet` | علاج مرة واحدة (Once) | Landscape `MEDICAL SHEET (Only once / As needed)`, `الطبيب المعالج` header, `وقت الإعطاء` | ALL rows -> `ONCE_SHEET`; `توقيع الطبيب` is prescribing resident (`orderedBy`); ignore pharmacist/nurse |
| 6 | `radiology_order` | طلب أشعة | 5-column printed checklist + bottom `Other:` handwritten box, top-right `الطبيب المعالج` | Signature at bottom of `Other:` (`د/ النائب`) is ordering resident, NEVER `attendingDoctor` |
| 7 | `lab_request` | طلب تحاليل | Printed `LAB.REQVEST` numbered codes + `OTHERS` box, top-right `DR: أ.د/...` | `Dr. Sign` at bottom is ordering resident, NEVER `attendingDoctor` |
| 8 | `blood_request` | طلب نقل دم | `REQUEST FOR BLOOD TRANSFUSION`, `Physician Surgeon`, units, Rh, urgency (`Desperate`→`STAT`) | Signature near `Cause For Transfusion` is ordering resident, NEVER `attendingDoctor` |
| 9 | `narcotic_ticket` | تذكرة مخدر | Red serial `No ...`, `اسم الطبيب المعالج`, spelled-out Arabic quantity (`واحد فقط لا غير`) | Always `ONCE_SHEET` with exact serial number & verified quantity |
| 10 | `medical_discharge_report` | تقرير طبي / خروج | Official report, `تشخيص الحالة النهائي`, `الطبيب المعالج`, `يعتمد` | `خروج تحسن بأمر الاستشاري` -> `DISCHARGE_PLANNED` + `dischargeSummaryReady: true` |

## Gemini 4 Helium & Hydrogen Optimization Rules

1. **GA Model ID**: Supports both **`gemini-helium`** (GA — 40% fewer output tokens, matches Hydrogen intelligence) and **`gemini-4-helium`**, **`gemini-4-hydrogen`**, **`gemini-4-neon`**, **`gemini-4-carbon`**.
2. **`thinkingLevel` (NOT deprecated `thinkingBudget`)**: Gemini 4 & 3 reject `thinkingBudget` with HTTP 400. Andalus Ward sends `thinkingConfig: { "thinkingLevel": "LOW" | "MEDIUM" | "HIGH", "includeThoughts": true }` (default **`MEDIUM`** — avoids Hydrogen's 60–180s default `HIGH` stall!).
3. **No `temperature` on Gemini 4**: Omitted cleanly per official Gemini 4 API spec.
4. **503 High-Demand Backoff Retry**: Transient HTTP 503 spikes retry the same model up to 2× with jittered exponential backoff (`1.5s`, `3.2s`) before cascading to `gemini-helium` ↔ `gemini-4-hydrogen` ↔ `gemini-4-neon` ↔ `gemini-flash-latest`.
5. **1600px @ Q85 Image Prep**: Uploads ~2.5× faster (~280–380 KB) while exceeding Gemini 4's native `1120`-token high-resolution vision tile.
