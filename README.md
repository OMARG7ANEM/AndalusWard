# Andalus Ward — Clinical Ward Doctor Assistant (Android, Material 3)

A fast, offline-first **Material 3 (Jetpack Compose + Room)** Android application engineered for Hospital Ward Doctors (*طبيب الدور*), pre-configured for **Al-Andalus Hospital** and fully customizable for any hospital.

## Direct Download (Android APK & Arabic Tutorial Video)
- **[Download AndalusWard v1.2.0 APK (~2.0 MB — In-Place Update)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.2.0.apk)** — Full **Arabic RTL UI (default) + English Toggle** (`Settings → لغة التطبيق`) with mixed Arabic/English BiDi typing, **Reorganized 4-Tab Patient Chart + Per-Patient To-Do (`المطلوب`)**, interactive **Stable / Watch (`تحت الملاحظة`) / Critical** guide, **Fixed Camera Capture & Scan List** (`SafeTakePictureContract` + EXIF rotation), **Vitals Keypad `✓` Auto-Next**, **Customizable Vitals Round Interval** (default 4h Al-Andalus), **OB/GYN LMP Calendar Picker 🗓️ & Rh Missing Alerts**, **Full Attending Doctor Name on Every Card**, **Upgraded Fast & Reliable Clinical AI** trained on all **9 real Al-Andalus Hospital paper forms** with optional context notes & instant Cancel/fallback, and **120 Hz Smoothness + Compact R8 APK**. Installs directly over `v1.0.0`/`v1.1.0` with **zero uninstall & zero data loss**.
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
