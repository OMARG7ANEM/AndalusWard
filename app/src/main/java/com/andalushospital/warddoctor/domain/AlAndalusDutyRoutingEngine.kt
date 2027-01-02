package com.andalushospital.warddoctor.domain

import android.content.Context
import android.content.Intent
import com.andalushospital.warddoctor.ai.AiScannedResident
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Specialty
import java.util.Calendar

/**
 * Official Al-Andalus Hospital (مستشفى الأندلس — الزقازيق) Resident Duty Routing & Consultant Escalation Engine.
 *
 * Encodes the exact hospital duty rules confirmed by Ward Administration (Dr. Abdelrahman Shadad):
 * 1) Internal Medicine (all subspecialties: Cardio, Chest, Nephro, GI, Endo, Hemato, Rheum, Medical Neuro)
 *    + Oncology cases -> followed by **Internal Medicine Resident**, listed on the daily schedule as
 *    `طبيب الطوارئ` (Emergency/Ward Internal Medicine Doctor) — **NEVER** `عناية الباطنة` (Medical ICU)!
 * 2) Orthopedics + Spine Neurosurgery (`spine`, `عمود فقري`, `غضروف`) -> followed by **Orthopedics Resident** (`طبيب عظام`).
 * 3) General Surgery + Vascular + Plastic + Brain Neurosurgery + Cardiothoracic + Pediatric Surgery
 *    -> followed by **General Surgery Resident** (`جراحة عامة`).
 * 4) Urology -> `طبيب مسالك` | ENT -> `أنف وأذن` | OB/GYN -> `نساء وتوليد` | Pediatrics -> `طبيب أطفال`.
 * 5) Emergency case -> call the **Specialty Resident** directly (NOT Emergency doctor unless Internal Medicine/Oncology).
 * 6) Universal Escalation Rule -> If the specialty resident does not answer and you are stuck, call
 *    today's **Administrative Resident (`النائب الإداري`)**!
 */
object AlAndalusDutyRoutingEngine {

    enum class ResidentDeskGroup(val labelAr: String, val labelEn: String) {
        INTERNAL_MEDICINE_WARD("نائب الباطنة (طبيب الطوارئ)", "Internal Medicine Resident (ER/Ward)"),
        ORTHOPEDICS_AND_SPINE("نائب العظام (والعمود الفقري)", "Orthopedics & Spine Resident"),
        GENERAL_SURGERY("نائب الجراحة العامة", "General Surgery Resident"),
        UROLOGY("أخصائي/نائب المسالك", "Urology Resident"),
        ENT("نائب الأنف والأذن", "ENT Resident"),
        OB_GYN("نائب النساء والتوليد", "OB/GYN Resident"),
        PEDIATRICS("نائب الأطفال", "Pediatrics Resident"),
        ADMIN_RESIDENT("النائب الإداري (تصعيد)", "Administrative Resident (Escalation)")
    }

    /** True if a doctor entry is Medical ICU (`عناية باطنة`) or Anesthesia ICU (`عناية تخدير`) — NOT floor Internal Medicine resident! */
    fun isIcuOnlyResident(doc: DoctorEntity): Boolean {
        val text = "${doc.customSpecialtyLabel} ${doc.notes}".lowercase()
        if (doc.specialty == Specialty.POST_ICU) return true
        return "عناية باطنة" in text ||
            "عنايه باطنه" in text ||
            "عناية تخدير" in text ||
            "عنايه تخدير" in text ||
            "medical icu" in text ||
            "anesthesia icu" in text ||
            (("icu" in text || "عناية" in text || "عنايه" in text) && "طوارئ" !in text && "طواري" !in text)
    }

    /** True if a resident entry represents the Administrative Resident (`نائب إداري`). */
    fun isAdministrativeResident(doc: DoctorEntity): Boolean {
        val text = "${doc.customSpecialtyLabel} ${doc.notes} ${doc.name}".lowercase()
        return "نائب إداري" in text ||
            "نائب اداري" in text ||
            "نائب ادارى" in text ||
            "اداري" in text ||
            "إداري" in text ||
            "admin" in text
    }

    /** True if a resident entry is the `طبيب الطوارئ` (Al-Andalus floor Internal Medicine Resident). */
    fun isEmergencyInternalMedResident(doc: DoctorEntity): Boolean {
        val text = "${doc.customSpecialtyLabel} ${doc.notes}".lowercase()
        return "طبيب طوارئ" in text ||
            "طبيب الطوارئ" in text ||
            "طبيب طواري" in text ||
            "نائب الباطنة" in text ||
            "نائب باطنة" in text ||
            "er/ward" in text ||
            "emergency" in text
    }

    /** Determines the exact Al-Andalus Resident Desk responsible for a patient based on specialty + diagnosis. */
    fun targetDeskForPatient(
        specialty: Specialty,
        customSpecialtyLabel: String = "",
        diagnosis: String = ""
    ): ResidentDeskGroup {
        val combined = "$customSpecialtyLabel $diagnosis".lowercase()

        // Spine Neurosurgery -> Orthopedics Resident per hospital protocol!
        val isSpine = "spine" in combined ||
            "عمود فقري" in combined ||
            "عمود فقرى" in combined ||
            "فقرات" in combined ||
            "غضروف" in combined ||
            "انزلاق غضروفي" in combined ||
            "lumbar" in combined ||
            "cervical disc" in combined ||
            "spondyl" in combined
        if (isSpine && (specialty == Specialty.NEUROLOGY || specialty == Specialty.ORTHOPEDICS || specialty == Specialty.OTHER)) {
            return ResidentDeskGroup.ORTHOPEDICS_AND_SPINE
        }

        // Surgical subspecialties covered by General Surgery Resident:
        // Brain Neurosurgery, Cardiothoracic Surgery, Plastic Surgery, Pediatric Surgery, Vascular Surgery
        val isSurgicalBrainOrSubspecialty =
            "جراحة مخ" in combined || "جراحات المخ" in combined || "جراحه مخ" in combined ||
                "neurosurg" in combined || "craniotomy" in combined || "subdural" in combined || "epidural hematoma" in combined ||
                "جراحة قلب" in combined || "قلب وصدر" in combined || "cardiothoracic" in combined ||
                "تجميل" in combined || "plastic" in combined ||
                "جراحة أطفال" in combined || "جراحة اطفال" in combined || "pediatric surgery" in combined
        if (isSurgicalBrainOrSubspecialty) return ResidentDeskGroup.GENERAL_SURGERY

        return when (specialty) {
            Specialty.ORTHOPEDICS -> ResidentDeskGroup.ORTHOPEDICS_AND_SPINE
            Specialty.GENERAL_SURGERY, Specialty.VASCULAR -> ResidentDeskGroup.GENERAL_SURGERY
            Specialty.UROLOGY -> ResidentDeskGroup.UROLOGY
            Specialty.ENT -> ResidentDeskGroup.ENT
            Specialty.OB_GYN -> ResidentDeskGroup.OB_GYN
            Specialty.PEDIATRICS -> ResidentDeskGroup.PEDIATRICS
            Specialty.INTERNAL_MEDICINE,
            Specialty.CARDIOLOGY,
            Specialty.PULMONOLOGY,
            Specialty.NEPHROLOGY,
            Specialty.NEUROLOGY,
            Specialty.ONCOLOGY,
            Specialty.POST_ICU -> ResidentDeskGroup.INTERNAL_MEDICINE_WARD
            else -> when {
                "عظام" in combined || "عظم" in combined || "ortho" in combined -> ResidentDeskGroup.ORTHOPEDICS_AND_SPINE
                "جراحة" in combined || "جراحه" in combined || "surg" in combined || "أوعية" in combined -> ResidentDeskGroup.GENERAL_SURGERY
                "مسالك" in combined || "urol" in combined -> ResidentDeskGroup.UROLOGY
                "أنف" in combined || "انف" in combined || "أذن" in combined || "ent" in combined -> ResidentDeskGroup.ENT
                "نسا" in combined || "توليد" in combined || "ob" in combined || "gyn" in combined -> ResidentDeskGroup.OB_GYN
                "أطفال" in combined || "اطفال" in combined || "ped" in combined -> ResidentDeskGroup.PEDIATRICS
                else -> ResidentDeskGroup.INTERNAL_MEDICINE_WARD
            }
        }
    }

    /**
     * Finds Today's exact responsible On-Call Resident for a patient following Al-Andalus protocol
     * (e.g. picks `طبيب الطوارئ` for Internal Medicine/Oncology, NEVER mistakenly picking `عناية الباطنة`!).
     */
    fun findResponsibleResidentForPatient(
        doctors: List<DoctorEntity>,
        specialty: Specialty,
        customSpecialtyLabel: String = "",
        diagnosis: String = ""
    ): DoctorEntity? {
        val onDutyResidents = doctors.filter { it.role == DoctorRole.RESIDENT && it.isOnDutyToday }
        if (onDutyResidents.isEmpty()) return null

        val desk = targetDeskForPatient(specialty, customSpecialtyLabel, diagnosis)
        return when (desk) {
            ResidentDeskGroup.INTERNAL_MEDICINE_WARD -> {
                // 1) Prefer explicitly marked `طبيب الطوارئ` (Al-Andalus Floor Internal Medicine resident)
                onDutyResidents.firstOrNull { isEmergencyInternalMedResident(it) && !isIcuOnlyResident(it) }
                    // 2) Else Internal Medicine resident who is NOT ICU (`عناية باطنة`)
                    ?: onDutyResidents.firstOrNull {
                        it.specialty == Specialty.INTERNAL_MEDICINE &&
                            !isIcuOnlyResident(it) &&
                            !isAdministrativeResident(it)
                    }
                    // 3) Exact specialty resident (e.g. Cardiology/Chest resident if exists) excluding ICU
                    ?: onDutyResidents.firstOrNull {
                        it.specialty == specialty && !isIcuOnlyResident(it) && !isAdministrativeResident(it)
                    }
            }
            ResidentDeskGroup.ORTHOPEDICS_AND_SPINE -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.ORTHOPEDICS ||
                        "عظام" in it.customSpecialtyLabel || "عظم" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.GENERAL_SURGERY -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.GENERAL_SURGERY ||
                        "جراحة" in it.customSpecialtyLabel || "جراحه" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.UROLOGY -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.UROLOGY || "مسالك" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.ENT -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.ENT ||
                        "أنف" in it.customSpecialtyLabel || "انف" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.OB_GYN -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.OB_GYN || "نسا" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.PEDIATRICS -> {
                onDutyResidents.firstOrNull {
                    it.specialty == Specialty.PEDIATRICS ||
                        "أطفال" in it.customSpecialtyLabel || "اطفال" in it.customSpecialtyLabel
                }
            }
            ResidentDeskGroup.ADMIN_RESIDENT -> findAdministrativeResident(doctors)
        }
    }

    /** Finds Today's Administrative Resident (`النائب الإداري`) for escalation when a specialty resident doesn't answer. */
    fun findAdministrativeResident(doctors: List<DoctorEntity>): DoctorEntity? {
        val residents = doctors.filter { it.role == DoctorRole.RESIDENT }
        return residents.firstOrNull { it.isOnDutyToday && isAdministrativeResident(it) }
            ?: residents.firstOrNull { isAdministrativeResident(it) }
    }

    /** Ordered consultant entry for sequential consult calling (1st Call -> 2nd Call -> 3rd Call). */
    data class OrderedConsultDoctor(
        val name: String,
        val phone: String,
        val specialtyLabel: String,
        val callOrder: Int,
        val timeWindow: String = "",
        val sourceTagAr: String = "",
        val sourceTagEn: String = ""
    )

    private fun specialtyMatchesQuery(entrySpecialty: String, query: String): Boolean {
        val q = query.trim().lowercase()
        val e = entrySpecialty.trim().lowercase()
        if (q.isBlank() || e.isBlank()) return false
        if (e == q || e.contains(q) || q.contains(e)) return true

        val spQ = Specialty.fromFlexible(query)
        val spE = Specialty.fromFlexible(entrySpecialty)
        if (spQ != Specialty.OTHER && spQ == spE) return true

        // Handle subspecialties that map to OTHER (GI, Neurosurgery, Cardiothoracic, Plastic, Psych, Pain, Rheum, Hematology)
        val aliases = listOf(
            listOf("جهاز هضمي", "مناظير", "هضمى", "هضمي", "gastro", "gi", "endoscop"),
            listOf("جراحة مخ", "جراحه مخ", "مخ واعصاب جراحه", "neurosurg"),
            listOf("قلب وصدر", "ج القلب", "cardiothoracic"),
            listOf("تجميل", "حروق", "plastic"),
            listOf("نفسية", "نفسيه", "psych"),
            listOf("ألم", "الام", "آلام", "pain"),
            listOf("روماتيزم", "rheum"),
            listOf("أمراض دم", "امراض دم", "hematol"),
            listOf("تغذية", "تغذيه", "nutrition"),
            listOf("جراحة أطفال", "جراحة اطفال", "pediatric surg"),
            listOf("صدر", "صدرية", "صدريه", "pulmon", "chest"),
            listOf("قلب", "ايكو", "إيكو", "cardio"),
            listOf("باطنة", "باطنه", "internal"),
            listOf("كلى", "كلي", "nephro"),
            listOf("عظام", "عظم", "ortho"),
            listOf("مسالك", "urol"),
            listOf("أنف", "انف", "أذن", "اذن", "ent"),
            listOf("نسا", "توليد", "ob", "gyn"),
            listOf("أورام", "اورام", "oncol"),
            listOf("أوعية", "اوعية", "اوعيه", "vascular"),
            listOf("مخ وأعصاب", "مخ واعصاب", "عصبية", "neuro")
        )
        return aliases.any { group -> group.any { it in q } && group.any { it in e } }
    }

    /**
     * Resolves Today's Ordered Consultant Call Ladder for a requested consult specialty
     * from the stored Monthly Consultant Schedule + saved Doctors Roster.
     * Returns consultants strictly ordered by `callOrder` (1st Call -> 2nd Call -> 3rd Call).
     */
    fun resolveOrderedConsultantsForToday(
        schedule: SavedConsultantSchedule,
        savedDoctors: List<DoctorEntity>,
        consultSpecialtyQuery: String,
        calendar: Calendar = Calendar.getInstance()
    ): List<OrderedConsultDoctor> {
        val result = mutableListOf<OrderedConsultDoctor>()
        val isoDate = ConsultantScheduleEngine.isoDateForCalendar(calendar)
        val dayCode = ConsultantScheduleEngine.dayCodeForCalendar(calendar)
        val dayAr = ConsultantScheduleEngine.arabicDayLabel(dayCode)
        val dayEn = ConsultantScheduleEngine.englishDayLabel(dayCode)

        // 1) Primary source: Monthly Consultant Schedule for TODAY's exact date/weekday!
        val todaysFromSchedule: List<AiScannedResident> =
            ConsultantScheduleEngine.resolveConsultantsForDate(schedule, isoDate, dayCode)
                .filter { specialtyMatchesQuery(it.specialty, consultSpecialtyQuery) }
                .sortedBy { it.callOrder.coerceAtLeast(1) }

        todaysFromSchedule.forEachIndexed { idx, item ->
            val order = item.callOrder.coerceAtLeast(idx + 1)
            val isRotation = item.specificDates.any { ConsultantScheduleEngine.normalizeIsoDate(it) == isoDate }
            result.add(
                OrderedConsultDoctor(
                    name = item.name.trim(),
                    phone = item.phone.trim(),
                    specialtyLabel = item.specialty.trim(),
                    callOrder = order,
                    timeWindow = item.timeWindow.trim(),
                    sourceTagAr = if (isRotation) "جدول تبادل اليوم ($dayAr)" else "جدول اليوم ($dayAr)",
                    sourceTagEn = if (isRotation) "Today's Rotation ($dayEn)" else "Today's Schedule ($dayEn)"
                )
            )
        }

        // 2) Supplement with any on-duty saved Consultants in Room DB matching that specialty (deduplicated by name)
        val existingNames = result.map { stripDoctorPrefix(it.name).lowercase() }.toMutableSet()
        val matchingRoomConsultants = savedDoctors
            .filter {
                (it.role == DoctorRole.CONSULTANT || it.role == DoctorRole.ANESTHESIA) &&
                    specialtyMatchesQuery(it.displaySpecialty, consultSpecialtyQuery)
            }
            .sortedWith(
                compareByDescending<DoctorEntity> { it.isOnDutyToday }
                    .thenBy { extractCallOrderHint(it.notes) }
                    .thenBy { it.name.lowercase() }
            )

        matchingRoomConsultants.forEach { doc ->
            val norm = stripDoctorPrefix(doc.name).lowercase()
            if (norm.isNotBlank() && norm !in existingNames) {
                existingNames.add(norm)
                val nextOrder = result.size + 1
                result.add(
                    OrderedConsultDoctor(
                        name = doc.name.trim(),
                        phone = doc.phone.trim(),
                        specialtyLabel = doc.displaySpecialty,
                        callOrder = nextOrder,
                        timeWindow = "",
                        sourceTagAr = if (doc.isOnDutyToday) "نبطشي اليوم" else "دليل المستشفى",
                        sourceTagEn = if (doc.isOnDutyToday) "On Duty Today" else "Hospital Directory"
                    )
                )
            }
        }

        return result
    }

    private fun extractCallOrderHint(notes: String): Int {
        val l = notes.lowercase()
        return when {
            "استدعاء أول" in l || "1st" in l || "#1" in l -> 1
            "استدعاء ثاني" in l || "2nd" in l || "#2" in l -> 2
            "استدعاء ثالث" in l || "3rd" in l || "#3" in l -> 3
            else -> 5
        }
    }

    fun stripDoctorPrefix(raw: String): String = raw.trim()
        .replace(Regex("^(?:أ\\.د\\s*/\\s*|أ\\.د\\.?\\s+|د\\s*/\\s*|د\\.?\\s+|دكتور\\s+|Prof\\.?\\s*Dr\\.?\\s+|Dr\\.?\\s+)", RegexOption.IGNORE_CASE), "")
        .trim()

    fun arabicSpecialtyShort(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        // Already Arabic? Keep it clean!
        if (trimmed.any { it in '\u0600'..'\u06FF' }) return trimmed
        if (trimmed.contains("anesthes", ignoreCase = true)) return "تخدير"
        return when (Specialty.fromFlexible(trimmed)) {
            Specialty.INTERNAL_MEDICINE -> "باطنة"
            Specialty.CARDIOLOGY -> "قلب"
            Specialty.PULMONOLOGY -> "صدر"
            Specialty.NEPHROLOGY -> "كلى"
            Specialty.GENERAL_SURGERY -> "جراحة عامة"
            Specialty.ORTHOPEDICS -> "عظام"
            Specialty.UROLOGY -> "مسالك"
            Specialty.ENT -> "أنف وأذن"
            Specialty.OB_GYN -> "نساء وتوليد"
            Specialty.PEDIATRICS -> "أطفال"
            Specialty.NEUROLOGY -> "مخ وأعصاب"
            Specialty.VASCULAR -> "أوعية دموية"
            Specialty.ONCOLOGY -> "أورام"
            Specialty.POST_ICU -> "عناية مركزة"
            else -> trimmed
        }
    }

    /**
     * Generates the EXACT Al-Andalus Hospital WhatsApp Group (`اطباء ادوار الاندلس`) Consultation Message:
     * Example:
     *   مطلوب عرض باطنة لحالة منصور عبدالعزيز غرفة 612 تبع د. خالد عبدالصمد (مسالك)
     *   تم التواصل مع د. وليد عفيفي وهيمر كمان ساعتين ان شاء الله
     */
    fun buildAlAndalusWhatsAppConsultMessage(
        consultSpecialty: String,
        patientName: String,
        roomNumber: Int?,
        attendingDoctor: String,
        patientSpecialty: String = "",
        reasonOrProcedure: String = "",
        contactedDoctorName: String = "",
        contactedDoctorReply: String = "",
        isCancellation: Boolean = false,
        cancellationReason: String = ""
    ): String {
        val specAr = arabicSpecialtyShort(consultSpecialty).ifBlank { "التخصص" }
        val roomStr = roomNumber?.toString().orEmpty()
        val pName = patientName.trim()
        val attClean = stripDoctorPrefix(attendingDoctor)
        val patSpecAr = arabicSpecialtyShort(patientSpecialty)
        val contactedClean = stripDoctorPrefix(contactedDoctorName)
        val reasonClean = reasonOrProcedure.trim()
        val replyClean = contactedDoctorReply.trim()

        if (isCancellation) {
            return buildString {
                append("تم إلغاء عرض $specAr")
                if (pName.isNotBlank()) append(" لحالة $pName")
                if (roomStr.isNotBlank()) append(" غرفة $roomStr")
                if (cancellationReason.isNotBlank()) append(" — ${cancellationReason.trim()}")
            }.trim()
        }

        val line1 = buildString {
            append("مطلوب عرض $specAr")
            if (reasonClean.isNotBlank()) append(" $reasonClean")
            append(" لحالة")
            if (roomStr.isNotBlank()) append(" غرفة $roomStr")
            if (pName.isNotBlank()) append(" $pName")
            if (attClean.isNotBlank()) {
                append(" تبع د. $attClean")
                if (patSpecAr.isNotBlank() && !patSpecAr.equals(specAr, ignoreCase = true)) {
                    append(" $patSpecAr")
                }
            }
        }.trim()

        val line2 = if (contactedClean.isNotBlank()) {
            val replyPart = if (replyClean.isNotBlank()) {
                if (replyClean.startsWith("و") || replyClean.startsWith("قال")) " $replyClean" else " وقال $replyClean"
            } else {
                " وهيمر إن شاء الله"
            }
            "تم التواصل مع د. $contactedClean$replyPart"
        } else {
            ""
        }

        return if (line2.isNotBlank()) "$line1\n$line2" else line1
    }

    /**
     * Opens WhatsApp directly with [message] prefilled (tries WhatsApp -> WhatsApp Business -> system Share Sheet).
     */
    fun shareToWhatsApp(context: Context, message: String) {
        val text = message.trim()
        if (text.isBlank()) return
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                runCatching {
                    context.startActivity(intent)
                    return
                }
            }
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(fallback, "إرسال عبر واتساب / Share").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}
