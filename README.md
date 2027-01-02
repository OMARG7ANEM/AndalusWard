# Andalus Ward — Clinical Ward Doctor Assistant (Android, Material 3)

A fast, offline-first **Material 3 (Jetpack Compose + Room)** Android application engineered for Hospital Ward Doctors (*طبيب الدور*), pre-configured for **Al-Andalus Hospital** and fully customizable for any hospital.

## Direct Download (Android APK & Arabic Tutorial Video)
- **[Download AndalusWard v1.7.0 APK (~2.6 MB — In-Place Update)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.7.0.apk)** — **12-Hour Shift Time-Blocking Schedule, Multi-Account Gemini Quota Pool & Smart 429 Engine, 4-Sound Phone Notifications, Monthly Consultant PDF Auto-Sync, Al-Andalus Consult Call Ladder + WhatsApp, 120% Self-Audit + Refinement Chat, Full Arabic Timeline / `عربي (English)` Meds & PixelPlayer Expressive UI**:
  - **12-Hour Interactive Shift Timeline (`الجدول` Tab — 8 AM–8 PM Day / 8 PM–8 AM Night)**: Full visual **Time-Blocking** across all 12 shift hours + free-text quick entry (`10:30 إعادة ضغط غرفة 501`) synced bidirectionally with Ward Sheet, Patient Chart, Ward Radar, Vitals rounds, OR times, Consult ETAs, and Phone Sound Notifications!
  - **Multi-Account Gemini Pool + Smart 429 Engine + 2027 Free Frontier OCR**: Pool multiple Google AI Studio accounts, view live per-account daily quota & ready fallback chain, choose fallback strategy (`ذكي تلقائي` / `حساب API آخر أولاً` / `موديلات Flash المجانية أولاً`), parse exact `limit=0` vs `RPM` vs `RPD`, realistic `48–75s` TTFT wait for `Hydrogen`/`Helium`, DoH (`8.8.8.8`/`1.1.1.1`) DNS resilience, plus 1-tap presets for **NVIDIA NIM (~40 RPM Free)**, **OpenRouter `Nemotron 3.5 Super VL 120B` / `Gemma 4 31B`**, and **Mistral `Pixtral Large`**!
  - **100% Arabic Clinical Timeline/Tasks + `عربي (English)` Drugs + 120% Self-Audit + Live Refinement Chat**: AI writes all events, tasks, post-op summaries, and indications in Egyptian clinical Arabic (keeping medical terms inline) and formats every medication as `أريكسترا (Arixtra)` — plus 1-tap **`🔍 راجع النتيجة بدقة 120%`** adversarial audit AND **Interactive Post-Read Chat** right inside the Confirmation Box!
  - **Exact Al-Andalus Consult Call Ladder + Direct WhatsApp + Monthly PDF Schedule**: Import multi-page monthly consultant PDFs once (auto-syncs every day including Friday rotations `أيام التبادل`), dial today's ordered consultants `#1 → #2 → #3` + **Administrative Resident (`النائب الإداري`)** escalation, and blast exact `اطباء ادوار الاندلس` WhatsApp messages in 1 tap. Official Dr. Shadad resident routing (`طبيب الطوارئ` ≠ `عناية الباطنة`, Spine → Ortho).
  - **4 Distinct Customizable Phone Notification Sounds + Full 1-Tap Manual Editing + PixelPlayer UI**: Custom built-in chimes + phone ringtone picker for Vitals, Paperwork, Critical Alerts, and Tasks; edit EVERY field (Patients, Meds, Vitals, Events, Orders, Tasks, Doctors); PixelPlayer 26-bar Canvas Voice Studio, pinch-to-zoom Image/PDF Previews, Sliders & Select Menus. Installs cleanly over `v1.0.0`–`v1.6.0` with **zero data loss**.
- **[Download AndalusWard v1.6.0 APK (~2.1 MB)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.6.0.apk)** — Rock-Solid Mobile AI Streaming, Indestructible JSON Auto-Repair, Multi-Key Free Rotation & `mobile-taste` / `hig-doctor` UX Polish.
- **[Download AndalusWard v1.5.0 APK (~2.1 MB)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.5.0.apk)** — Gemini 4 Helium & Hydrogen Official API Fix + 10-Form Al-Andalus Hospital Paper Skills Engine.
- **[Download AndalusWard v1.4.0 APK (~2.1 MB)](https://github.com/OMARG7ANEM/AndalusWard/raw/main/releases/AndalusWard-v1.4.0.apk)** — Simplified Paper-Style Ward Sheet Home, Page-by-Page Precision OCR & Diff-Compared Editable Confirmation Box.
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
