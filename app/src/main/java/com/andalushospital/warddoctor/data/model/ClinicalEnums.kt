package com.andalushospital.warddoctor.data.model

enum class ShiftType(val label: String, val hoursLabel: String) {
    MORNING_8H("Morning (8h)", "08:00–16:00"),
    EVENING_8H("Evening (8h)", "16:00–00:00"),
    NIGHT_8H("Night (8h)", "00:00–08:00"),
    DAY_12H("Day Shift (12h)", "08:00–20:00"),
    NIGHT_12H("Night Shift (12h)", "20:00–08:00"),
    ON_CALL_24H("24h On-Call", "08:00–08:00");

    companion object {
        fun fromName(value: String?): ShiftType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DAY_12H
    }
}

enum class Specialty(val label: String, val shortCode: String) {
    INTERNAL_MEDICINE("Internal Medicine", "IM"),
    GENERAL_SURGERY("General Surgery", "SURG"),
    POST_ICU("Post-ICU", "POST-ICU"),
    UROLOGY("Urology", "URO"),
    OB_GYN("OB / GYN", "OB/GYN"),
    ORTHOPEDICS("Orthopedics", "ORTHO"),
    CARDIOLOGY("Cardiology", "CARD"),
    NEUROLOGY("Neurology", "NEURO"),
    PULMONOLOGY("Pulmonology", "PULM"),
    NEPHROLOGY("Nephrology", "NEPH"),
    ENT("ENT", "ENT"),
    VASCULAR("Vascular Surgery", "VASC"),
    ONCOLOGY("Oncology", "ONC"),
    PEDIATRICS("Pediatrics", "PEDS"),
    OTHER("Other", "OTH");

    companion object {
        fun fromFlexible(raw: String?): Specialty {
            if (raw.isNullOrBlank()) return INTERNAL_MEDICINE
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull {
                it.name.lowercase() == normalized ||
                    it.label.lowercase() == normalized ||
                    it.shortCode.lowercase() == normalized
            } ?: when {
                "icu" in normalized || "عناية" in normalized || "عنايه" in normalized || "step" in normalized -> POST_ICU
                "intern" in normalized || "باطن" in normalized || "med" in normalized -> INTERNAL_MEDICINE
                "surg" in normalized || "جراح" in normalized -> GENERAL_SURGERY
                "uro" in normalized || "مسالك" in normalized -> UROLOGY
                "ob" in normalized || "gyn" in normalized || "نسا" in normalized || "ولاد" in normalized -> OB_GYN
                "ortho" in normalized || "عظام" in normalized -> ORTHOPEDICS
                "card" in normalized || "قلب" in normalized -> CARDIOLOGY
                "neuro" in normalized || "مخ" in normalized || "اعصاب" in normalized || "أعصاب" in normalized -> NEUROLOGY
                "pulm" in normalized || "chest" in normalized || "صدر" in normalized -> PULMONOLOGY
                "neph" in normalized || "كلى" in normalized -> NEPHROLOGY
                "ent" in normalized || "انف" in normalized || "أنف" in normalized -> ENT
                "vasc" in normalized || "أوعية" in normalized || "اوعية" in normalized -> VASCULAR
                "onc" in normalized || "أورام" in normalized || "اورام" in normalized -> ONCOLOGY
                "ped" in normalized || "أطفال" in normalized || "اطفال" in normalized -> PEDIATRICS
                else -> OTHER
            }
        }
    }
}

enum class AcuityLevel(val label: String, val sortPriority: Int) {
    CRITICAL("Critical", 0),
    WATCH("Watch", 1),
    STABLE("Stable", 2);

    companion object {
        fun fromFlexible(raw: String?): AcuityLevel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: when {
                    raw == null -> STABLE
                    "crit" in raw.lowercase() || "حرج" in raw -> CRITICAL
                    "watch" in raw.lowercase() || "متابع" in raw || "warn" in raw.lowercase() -> WATCH
                    else -> STABLE
                }
    }
}

enum class CareStatus(val label: String) {
    ADMITTED("In Ward"),
    FROM_ER("From ER"),
    PRE_OP("Pre-Op"),
    IN_OR("In OR"),
    POST_OP("Post-Op"),
    POST_ICU("Post-ICU"),
    IN_ICU("In ICU"),
    DISCHARGE_PLANNED("For Discharge"),
    DISCHARGED("Discharged");

    companion object {
        fun fromFlexible(raw: String?): CareStatus {
            if (raw.isNullOrBlank()) return ADMITTED
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.name.lowercase() == n || it.label.lowercase() == n }
                ?: when {
                    "in_icu" in n || "in icu" in n || "نزل العناية" in n || "نزل عناية" in n || "في العناية" in n -> IN_ICU
                    "post_icu" in n || "post icu" in n || "post-icu" in n || "طلع من العناية" in n || "طالع من العناية" in n -> POST_ICU
                    "er" == n || "from_er" in n || "emergency" in n || "طوارئ" in n || "استقبال" in n -> FROM_ER
                    "in_or" in n || "in or" in n || "في العمليات" in n || "نزل العمليات" in n -> IN_OR
                    "post" in n || "بعد العمليات" in n || "طلع من العمليات" in n || "طالع من العمليات" in n -> POST_OP
                    "pre" in n || "نازل عمليات" in n || "تحضير" in n -> PRE_OP
                    "discharg" in n || "خروج" in n -> DISCHARGE_PLANNED
                    else -> ADMITTED
                }
        }
    }
}

enum class Gender(val shortLabel: String, val label: String) {
    MALE("M", "Male"),
    FEMALE("F", "Female");

    companion object {
        fun fromFlexible(raw: String?): Gender =
            if (raw != null && (raw.trim().lowercase().startsWith("f") || "أنثى" in raw || "انثى" in raw || "ست" in raw)) {
                FEMALE
            } else {
                MALE
            }
    }
}

enum class AvpuStatus(val label: String, val shortCode: String, val news2Points: Int) {
    ALERT("Alert", "A", 0),
    CONFUSION("New Confusion", "C", 3),
    VOICE("Responds to Voice", "V", 3),
    PAIN("Responds to Pain", "P", 3),
    UNRESPONSIVE("Unresponsive", "U", 3);

    companion object {
        fun fromFlexible(raw: String?): AvpuStatus =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.shortCode.equals(raw?.trim(), ignoreCase = true)
            } ?: ALERT
    }
}

enum class OxygenSupport(val label: String, val isSupplemental: Boolean) {
    ROOM_AIR("Room Air", false),
    NASAL_CANNULA("Nasal Cannula", true),
    FACE_MASK("Face Mask", true),
    NON_REBREATHER("Non-Rebreather", true),
    HIGH_FLOW("High-Flow / BiPAP", true);

    companion object {
        fun fromFlexible(raw: String?): OxygenSupport {
            if (raw.isNullOrBlank()) return ROOM_AIR
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.name.lowercase() == n || it.label.lowercase() == n }
                ?: when {
                    "nasal" in n || "nc" == n || "cannula" in n -> NASAL_CANNULA
                    "nrb" in n || "rebreath" in n -> NON_REBREATHER
                    "mask" in n || "o2" in n || "أكسجين" in n -> FACE_MASK
                    "bipap" in n || "cpap" in n || "high" in n -> HIGH_FLOW
                    else -> ROOM_AIR
                }
        }
    }
}

enum class MedicationSheetType(val label: String, val shortLabel: String) {
    DRUG_SHEET("Regular Drug Sheet", "Drug Sheet"),
    ONCE_SHEET("Once / STAT Sheet", "Once Sheet");

    companion object {
        fun fromFlexible(raw: String?): MedicationSheetType {
            val n = raw?.trim()?.lowercase().orEmpty()
            return if ("once" in n || "stat" in n || "مرة" in n || "وانس" in n || "prn" in n) {
                ONCE_SHEET
            } else {
                DRUG_SHEET
            }
        }
    }
}

enum class OrderCategory(val label: String, val shortLabel: String) {
    LAB("Lab Request", "Lab"),
    RADIOLOGY("Radiology Request", "Radiology"),
    BLOOD("Blood Bank Request", "Blood"),
    CONSULT("Specialty Consult", "Consult");

    companion object {
        fun fromFlexible(raw: String?): OrderCategory {
            val n = raw?.trim()?.lowercase().orEmpty()
            return when {
                "rad" in n || "x-ray" in n || "xray" in n || "ct" in n || "us" in n || "echo" in n || "ecg" in n || "أشع" in n || "اشع" in n -> RADIOLOGY
                "blood" in n || "rbc" in n || "ffp" in n || "plat" in n || "دم" in n || "بلازما" in n -> BLOOD
                "consult" in n || "استشار" in n -> CONSULT
                else -> LAB
            }
        }
    }
}

enum class OrderStatus(val label: String) {
    ORDERED("Ordered"),
    FORM_WRITTEN("Form Written"),
    IN_PROGRESS("Sent / Pending"),
    RESULT_READY("Result Ready"),
    COMPLETED("Reviewed");

    val isPending: Boolean
        get() = this != COMPLETED
}

enum class OrderUrgency(val label: String) {
    ROUTINE("Routine"),
    URGENT("Urgent"),
    STAT("STAT");

    companion object {
        fun fromFlexible(raw: String?): OrderUrgency =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: when {
                    raw == null -> ROUTINE
                    "stat" in raw.lowercase() || "فور" in raw -> STAT
                    "urg" in raw.lowercase() || "عاجل" in raw -> URGENT
                    else -> ROUTINE
                }
    }
}

enum class EventType(val label: String) {
    COMPLAINT("Patient Complaint"),
    COMPLICATION("Complication"),
    DOCTOR_CALL("Doctor / Resident Call"),
    DOCTOR_VISIT("Doctor Round Visit"),
    NURSING_ALERT("Nursing Alert"),
    POST_OP_RETURN("Post-Op Return"),
    HANDOVER_NOTE("Handover Note"),
    PROCEDURE("Procedure"),
    AI_IMPORT("AI Scan / Voice Import");

    companion object {
        fun fromFlexible(raw: String?): EventType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: COMPLAINT
    }
}

enum class EventSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical");

    companion object {
        fun fromFlexible(raw: String?): EventSeverity =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: when {
                    raw == null -> INFO
                    "crit" in raw.lowercase() || "high" in raw.lowercase() || "خطير" in raw -> CRITICAL
                    "warn" in raw.lowercase() || "med" in raw.lowercase() -> WARNING
                    else -> INFO
                }
    }
}

enum class TaskCategory(val label: String) {
    VITALS_FOLLOWUP("Vitals Monitor"),
    POST_OP_CHECK("OR / Post-Op"),
    LAB_FOLLOWUP("Lab Follow-Up"),
    RAD_FOLLOWUP("Radiology"),
    BLOOD_FOLLOWUP("Blood Bank"),
    PAPERWORK("Paper Sheets"),
    DOCTOR_CALLBACK("Doctor Follow-Up"),
    GENERAL("Ward Task");

    companion object {
        fun fromFlexible(raw: String?): TaskCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: when {
                    raw == null -> GENERAL
                    "vital" in raw.lowercase() || "bp" in raw.lowercase() || "rbs" in raw.lowercase() || "ضغط" in raw || "سكر" in raw -> VITALS_FOLLOWUP
                    "op" in raw.lowercase() || "عملي" in raw -> POST_OP_CHECK
                    "lab" in raw.lowercase() || "تحل" in raw -> LAB_FOLLOWUP
                    "rad" in raw.lowercase() || "أشع" in raw -> RAD_FOLLOWUP
                    "blood" in raw.lowercase() || "دم" in raw -> BLOOD_FOLLOWUP
                    "sheet" in raw.lowercase() || "paper" in raw.lowercase() || "شيت" in raw -> PAPERWORK
                    "doc" in raw.lowercase() || "call" in raw.lowercase() || "دكتور" in raw -> DOCTOR_CALLBACK
                    else -> GENERAL
                }
    }
}

enum class DoctorRole(val label: String) {
    CONSULTANT("Consultant"),
    RESIDENT("Resident / Registrar"),
    ANESTHESIA("Anesthesiologist")
}

enum class ThemeModePref(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark (Night Shift)")
}

enum class ColorPalettePref(val label: String) {
    DYNAMIC("Material You"),
    WARM_ESPRESSO("Warm Pixel"),
    CLINICAL_TEAL("Clinical Teal")
}

enum class CustomOptionType(val label: String) {
    SPECIALTY("Specialties / Categories"),
    SHIFT_TYPE("Shift Types"),
    DRUG_PRESET("Drug Sheet Presets"),
    ONCE_PRESET("Once / STAT Presets"),
    LAB_PRESET("Lab Request Presets"),
    RADIOLOGY_PRESET("Radiology Presets"),
    BLOOD_PRESET("Blood Bank Presets"),
    EVENT_PRESET("Event / Complaint Presets"),
    CLINICAL_TAG("Clinical Alert Tags")
}

