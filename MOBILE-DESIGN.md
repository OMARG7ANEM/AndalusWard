# Andalus Ward — Mobile Design Commitment (`MOBILE-DESIGN.md`)

> Crafted with `mobile-taste` (`draftbit/mobile-taste-skill`), `hig-doctor` (`raintree-technology/hig-doctor`), and `material3-expressive-clinical-ux`.

## 1. App Read
- **Purpose**: Offline-first clinical ward companion for the Ward Doctor (*طبيب دور*) at Al-Andalus Hospital (Zagazig, Egypt) — enabling < 2-second patient lookup during rounds/calls, handwritten chart OCR & voice dictation via multi-provider AI, and safe SBAR shift handover.
- **Offline posture**: 100% local-first Room database (core clinical charting works with zero internet). AI scanning/dictation degrades gracefully with live stage progress, automatic failover, and plain-language recovery actions.
- **Design Dials**:
  - `EXPRESSION: 4` — Calm clinical authority; subtle tonal surfaces, zero indigo-gradient slop, zero decorative clutter.
  - `MOTION: 4` — Native navigation transitions, responsive press feedback, smooth collapsible state panels.
  - `DENSITY: 6` — High-scannability medical density: room number, patient, diagnosis, critical vitals, consultant & pending tasks visible at a glance without cramped walls of badges.

## 2. Nav Read & Trunk Test Rules
- **Primary 5-tab bar**:
  1. `ورقة الدور` (`Routes.SHEET`) — Default paper-sheet ward master view.
  2. `مسح ذكي` (`Routes.AI`) — Paper OCR, voice dictation, and clinical text AI capture.
  3. `الأطباء` (`Routes.RESIDENTS`) — On-call residents & consultants directory.
  4. `التسليم` (`Routes.HANDOVER`) — SBAR WhatsApp shift handover generator.
  5. `الإعدادات` (`Routes.SETTINGS`) — Floor setup, AI providers, backup keys, and backup/restore.
- **Secondary views pushed from `ورقة الدور`**:
  - `كروت الحالات التفصيلية` (`Routes.FLOOR`) — MUST display a prominent top-bar **Back / «ورقة الدور»** return button so the doctor is never trapped (Trunk Test Q4 PASS).
  - `رادار المهام والطلبات` (`Routes.TODO`) — MUST display a prominent top-bar **Back / «ورقة الدور»** return button.
  - `غرفة {room}` (`Routes.ROOM`) — Standard top-bar Back arrow returning cleanly to the previous view.

## 3. Non-Negotiable Craft Rules
1. **Touch target floor**: Every icon button, close/delete control, and header pill is `>= 48dp` interactive target.
2. **Vector icons over emoji**: Primary buttons, top bars, and section actions use `Icons.Rounded.*` — never raw emoji icons on interactive controls.
3. **Arabic RTL + English medical BiDi hygiene**: Never fuse Arabic prefixes directly onto Latin acronyms (`بالAI` → `ذكي`). Start Arabic helper lines with Arabic prose so RTL alignment anchors cleanly on the right edge.
4. **HIG Generative AI & Error Transparency**:
   - During AI streaming, display explicit 3-stage progress (*1. تجهيز ← 2. تفكير ← 3. تنظيم*), live elapsed timer, collapsible live reasoning stream, and Cancel.
   - On failure, show a plain-Arabic headline + 1-tap recovery actions (*إعادة المحاولة*, *إعادة بعمق سريع LOW*, *الإعدادات*), tucking raw parser/HTTP diagnostics inside the collapsible technical report.
5. **Dark + Light parity**: Semantic Material 3 tonal surfaces + clinical severity tokens verified visually via Robolectric Compose screenshot suite.
