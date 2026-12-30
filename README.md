# Andalus Ward — Clinical Ward Doctor Assistant (Android, Material 3)

A fast, offline-first **Material 3 (Jetpack Compose + Room)** Android application engineered for Hospital Ward Doctors (*طبيب الدور*), pre-configured for **Al-Andalus Hospital** and fully customizable for any hospital.

## Direct Download (Android APK)
- **[Download AndalusWard v1.1.0 APK](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.1.0.apk)** — Complete **Material 3 Expressive UI/UX Overhaul** (Dynamic Material You / Warm Pixel / Clinical Teal themes, dark-mode-native clinical colors, top-bottom symmetrical rounded workspace sheets, zero overlapping FABs) + **Dedicated OB/GYN Clinical Module** (Rh- Anti-D safety alert, LMP → auto GA & EDD calculator, Gravida/NVD/C-S/Abortion, Liquor Leak, PV Bleeding, Abd Pain, Fetal Movement) + **1-Tap Single-Patient WhatsApp SBAR Updates** + **Offline Ward Calculators & 3 AM Protocols** + **Gemini `AQ.` Auth Key (`x-goog-api-key`) & 2026 Models** with **Test & Auto-Match**.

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
