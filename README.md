# Andalus Ward — Clinical Ward Doctor Assistant (Android, Material 3)

A fast, offline-first **Material 3 (Jetpack Compose + Room)** Android application engineered for Hospital Ward Doctors (*طبيب الدور*), pre-configured for **Al-Andalus Hospital** and fully customizable for any hospital.

## Direct Download (Android APK & Arabic Tutorial Video)
- **[Download AndalusWard v1.4.0 APK (~2.1 MB — In-Place Update)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.4.0.apk)** — **Simplified Paper-Style Ward Sheet Home, Full Helium/Hydrogen/Pro Gemini Support, Page-by-Page Precision OCR & Diff-Compared Editable Confirmation Box**:
  - **One-Glance Paper-Style "Ward Sheet" Home (`ورقة الدور`)**: Replaces cluttered navigation with a clean 3-tab layout (`الدور` • `العلامات` • `التسليم`) and a paper-inspired sheet mirroring a ward doctor's handwritten shift page: circled room quick-jump strip (`501`, `502`...), **1-tap Compact Index** (9 rooms on one screen!), circled room number + department bubble + full attending doctor name, **1-tap `تبليغ` (Doctor Report Sheet)** with ready Call / WhatsApp / Copy for a single case OR all cases of the same doctor, key vitals & lines, pending consults/orders, and live checkboxes (`☐`). Detailed Case Cards & Full Tasks Radar remain 1 tap away under `⋮`.
  - **Gemini Helium / Hydrogen / Carbon / Pro Models Fully Working**: Removed legacy model blocking for `gemini-4-hydrogen` & `gemini-helium`, added dedicated generous reasoning timeouts (`45s` test / `210s` stream) & 3-stage `thinkingConfig` compatibility, added `gemini-4-helium` / `gemini-4-hydrogen` / `gemini-pro-latest` presets, and stopped auto-downgrading a chosen Pro/Helium/Hydrogen model to Flash-Lite.
  - **Page-by-Page 2048px Precision OCR + Strict Consultant vs Resident Separation**: Multi-page scans now process **one high-res 2048px page at a time** and merge deterministically by room number (eliminating cross-page number scrambling!), inject the hospital's Consultants vs Residents directory into the prompt, and enforce strict letter-by-letter Arabic name preservation and role separation.
  - **Fully Editable Confirmation Box + Existing-Room Diff Comparison**: Every field (Name, Consultant, Resident + 1-tap `⇄ Swap`, Diagnosis, Age/MRN/Specialty/Allergies/Flags, Vitals, Lines/Notes, Meds, Orders, Events, Tasks) is freely editable inline before approving. If a room already exists, a **Before → After Comparison Card (`مقارنة التعديلات مع المسجّل حالياً`)** highlights every changed, new, and matching field. Installs directly over `v1.0.0`–`v1.3.0` with **zero data loss**.
- **[Download AndalusWard v1.3.0 APK (~2.1 MB)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.3.0.apk)** — Multi-Provider Free AI, Live Model Thinking & Full-Detail Confirmation Box.
- **[Watch / Download Arabic Step-by-Step Video Tutorial (MP4)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.2.0-Tutorial-AR.mp4)** — Mobile-friendly portrait Arabic guide walking through every screen, admitting a patient, `المطلوب` (To-Do), `Watch` vs `Stable` vs `Critical`, reporting to Consultant/Resident, Vitals, OB Calendar, AI Paper Scan, and Handover.

## Key Clinical Features
- **Al-Andalus Hospital Default Layout (Fully Customizable)**:
  - **5th Floor** (`501–516`), **6th Floor** (`601–616`), **7th Floor** (`701–716`), **10th Floor** (`1001–1011`).
  - Add/Edit/Delete floors, room counts, hospital name, specialties, shift types, drug presets, lab/radiology/blood presets, event presets, and clinical tags in **Settings → Customization**.
- **Floor Command Board & Patient Journey Tabs**:
  - Instant location/phase tabs: **All**, **In OR**, **Post-Op**, **Pre-Op**, **Post-ICU / ICU**, **Ward / ER**, and **Discharge**.
  - Filter by **Specialty** (`Internal Medicine`, `General Surgery`, `Post-ICU`, `Urology`, `OB / GYN`, `Orthopedics`, `Cardiology`, `Neurology`, `Pulmonology`, etc.) or **Attending Consultant (Doctor Rounds Mode)**.
  - Toggle between detailed **Patient Cards** and **Visual Room Grid Map**.
- **Customizable Vitals Red-Flag Alerts**:
  - Configure exact thresholds in Settings (`High SBP/DBP`, `Low SBP`, `Low SpO2`, `High/Low HR`, `Alert GCS`, `Fever`, `High/Low RBS`).
  - Patients breaching thresholds automatically surface at the top in **crimson red** with a `VITALS ALERT — NOTIFY DR` banner and 1-tap `Red Alerts` filter.
- **Fast Ward Vitals Round Mode**:
  - Tailored to ward rounding: **BP, Pulse, SpO2 + O2, and 1-tap Ward GCS (`15 Alert`, `14`, `13`, `12`, `10 DCL`, Custom)** with expandable Temp/RBS/RR/Pain/Time and **Save & Next Room →**.
  - Real-time **NEWS2 Early Warning Score** + Canvas **Vitals Trend Chart**.
- **Complete Patient Chart & Unified Chronological Timeline Table**:
  - Single master **Time Table** tracking exact timestamps & durations: Ward/ER Admission, OR Stay (`Sent → Returned`), Blood Transfusion (`Start → End`), Doctor Rounds/Calls, Vitals, Medications Given, and Complications.
  - **Drug Sheet (Regular)** vs **Once / STAT Sheet** with paper-transcription checkboxes.
  - **Orders (`Lab`, `Radiology`, `Blood Bank`, `Consult / طلب عرض`)**: Consult cards auto-list all On-Call Consultants per specialty (1st & 2nd call backup), track `No Answer / Answered Time / ETA`, and include 1-tap **Copy/Share to Ward Doctors WhatsApp Group**.
  - **Pre-Op & Post-Op Surgical Pathway** with checklists and 1-tap OR timestamps.
- **Quick On-Call Team Drawer (Top Bar)**:
  - **Residents (Sign-Under Reference)** and **Consultants (Consults)** with 1-tap Copy Name, Call, and **AI Photo Roster Scanning**.
- **Gemini Multimodal Clinical AI (Free Google AI Studio Key)**:
  - **Handwritten Paper Handover Scanner** (multi-page camera/gallery OCR flagging unclear handwriting).
  - **Egyptian Arabic + English Medical Voice Dictation** (understands spoken room numbers, patient names, past times/durations, new orders, AND safe edits/stops/result updates).
  - Mandatory **Doctor Safety Verification Panel** before saving any changes.
- **Anti-Forget To-Do & Paperwork Radar + SBAR Shift Handover**:
  - Automatically aggregates overdue reminders, unwritten paper Drug/Once/Lab forms, pending results, and unanswered consults.
  - 1-tap WhatsApp-ready **SBAR Shift Handover** generator with optional AI polish.

## Build & Install
```bash
gradle assembleDebug testDebugUnitTest
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
