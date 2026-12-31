# Andalus Ward — Clinical Ward Doctor Assistant (Android, Material 3)

A fast, offline-first **Material 3 (Jetpack Compose + Room)** Android application engineered for Hospital Ward Doctors (*طبيب الدور*), pre-configured for **Al-Andalus Hospital** and fully customizable for any hospital.

## Direct Download (Android APK & Arabic Tutorial Video)
- **[Download AndalusWard v1.3.0 APK (~2.1 MB — In-Place Update)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.3.0.apk)** — **Major Multi-Provider Free AI, Live Model Thinking, Full-Detail Confirmation Box & Senior UI/UX Polish Release**:
  - **Multi-Provider Free Clinical AI + Automatic Failover**: Choose **Groq ⚡ (FREE, 1–2s ultra-fast Llama 4 Vision + Whisper Large v3 Turbo voice)**, **Google Gemini (hardened SSE streaming + 5-model fast cascade + instant <2.5s Quick Test)**, **OpenRouter (`:free` Vision & Reasoning)**, **Mistral AI (Free Pixtral OCR)**, or **Custom OpenAI-Compatible API**. If any server hits 503 overload or stalls, the app automatically fails over to your next configured free provider!
  - **Live Expandable Model Thinking (`تفكير الموديل المباشر`)**: Watch live streaming thought tokens, step-by-step execution trace, output char count, elapsed seconds, and automatic failover switches in real time — plus expandable **Copyable Technical Error Diagnostics (`📋 نسخ تفاصيل الخطأ`)** with automatic API-key redaction.
  - **100% Patient Detail AI Extraction + Ultra-Organized Confirmation Box**: AI now extracts EVERY patient detail (attending doctor & phone, resident, MRN, single or multiple vitals readings, Blood Group & Rh, full OB/GYN G/P/LMP/EDD/symptoms, history/exam/lines/drains, OR/surgery, hospital paper flags, Drug/Once sheets, orders, events, To-Do tasks, and edits/stops) — displayed first in a cleanly sectioned Confirmation Box with **per-section & per-item checkboxes**, inline editable Room/Name/Doctor fields, and Approve/Reject controls.
  - **15+ Senior UI/UX & Tactile Polish Upgrades**: Clean tabbed Multi-Provider Settings card with 1-tap free key signup links, 1-tap Active Provider Quick-Switcher, full un-truncated Arabic patient names, merged 3-way Meds/Once/Orders toggle, Ward Radar 1-tap Paper Checkboxes + Urgent filter, Arabic Room Grid badges, smooth auto-scroll on Patient To-Do presets, and subtle haptic feedback. Installs directly over `v1.0.0`/`v1.1.0`/`v1.2.0` with **zero uninstall & zero data loss**.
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
