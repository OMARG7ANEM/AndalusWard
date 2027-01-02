package com.andalushospital.warddoctor.domain

import android.content.Context
import com.andalushospital.warddoctor.ai.AiScannedResident
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.repo.WardRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Stored Monthly / Weekly Al-Andalus Consultant On-Call Schedule:
 * Saved locally as JSON (zero Room migration risk -> 100% safe upgrade continuity!)
 * and evaluated automatically EVERY DAY so today's exact on-call consultants (including
 * 1st/2nd call priority, time-split shifts, and Friday rotation "أيام التبادل" dates)
 * become active automatically without re-scanning for the whole month!
 */
@Serializable
data class SavedConsultantSchedule(
    val periodLabel: String = "",
    val updatedAtMs: Long = 0L,
    val entries: List<AiScannedResident> = emptyList()
) {
    val distinctSpecialtiesCount: Int
        get() = entries.map { it.specialty.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size
}

object ConsultantScheduleEngine {
    private const val SCHEDULE_FILE = "andalus_consultant_monthly_schedule_v1.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    val WEEKDAY_CODES = listOf("SAT", "SUN", "MON", "TUE", "WED", "THU", "FRI")

    fun dayCodeForCalendar(cal: Calendar = Calendar.getInstance()): String = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "SAT"
        Calendar.SUNDAY -> "SUN"
        Calendar.MONDAY -> "MON"
        Calendar.TUESDAY -> "TUE"
        Calendar.WEDNESDAY -> "WED"
        Calendar.THURSDAY -> "THU"
        Calendar.FRIDAY -> "FRI"
        else -> "SAT"
    }

    fun isoDateForCalendar(cal: Calendar = Calendar.getInstance()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    fun arabicDayLabel(code: String): String = when (normalizeDayCode(code)) {
        "SAT" -> "السبت"
        "SUN" -> "الأحد"
        "MON" -> "الإثنين"
        "TUE" -> "الثلاثاء"
        "WED" -> "الأربعاء"
        "THU" -> "الخميس"
        "FRI" -> "الجمعة"
        "ALL" -> "كل الأيام"
        else -> code
    }

    fun englishDayLabel(code: String): String = when (normalizeDayCode(code)) {
        "SAT" -> "Sat"
        "SUN" -> "Sun"
        "MON" -> "Mon"
        "TUE" -> "Tue"
        "WED" -> "Wed"
        "THU" -> "Thu"
        "FRI" -> "Fri"
        "ALL" -> "Daily"
        else -> code
    }

    fun normalizeDayCode(raw: String): String {
        val s = raw.trim().lowercase()
        return when {
            s == "all" || s == "daily" || s == "every day" || "كل" in s || "يومي" in s -> "ALL"
            s.startsWith("sat") || "سبت" in s -> "SAT"
            s.startsWith("sun") || "احد" in s || "أحد" in s -> "SUN"
            s.startsWith("mon") || "اثنين" in s || "إثنين" in s -> "MON"
            s.startsWith("tue") || "ثلاثاء" in s || "تلات" in s -> "TUE"
            s.startsWith("wed") || "اربعاء" in s || "أربعاء" in s -> "WED"
            s.startsWith("thu") || "خميس" in s -> "THU"
            s.startsWith("fri") || "جمعة" in s || "جمعه" in s -> "FRI"
            else -> s.uppercase()
        }
    }

    /** Normalizes flexible date strings ("8/1/2027", "08-01-2027", "2027-01-08") into "yyyy-MM-dd". */
    fun normalizeIsoDate(raw: String): String {
        val clean = raw.trim()
            .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
            .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
        val isoRegex = Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""")
        isoRegex.matchEntire(clean)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt().coerceIn(1, 12)
            val d = m.groupValues[3].toInt().coerceIn(1, 31)
            return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
        }
        val dmyRegex = Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{2,4})$""")
        dmyRegex.matchEntire(clean)?.let { m ->
            val d = m.groupValues[1].toInt().coerceIn(1, 31)
            val mo = m.groupValues[2].toInt().coerceIn(1, 12)
            val rawY = m.groupValues[3].toInt()
            val y = if (rawY < 100) 2000 + rawY else rawY
            return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
        }
        return clean
    }

    fun loadSchedule(context: Context): SavedConsultantSchedule {
        val f = File(context.filesDir, SCHEDULE_FILE)
        if (!f.exists()) return SavedConsultantSchedule()
        return runCatching {
            json.decodeFromString(SavedConsultantSchedule.serializer(), f.readText())
        }.getOrDefault(SavedConsultantSchedule())
    }

    fun saveSchedule(context: Context, schedule: SavedConsultantSchedule) {
        runCatching {
            val f = File(context.filesDir, SCHEDULE_FILE)
            f.writeText(json.encodeToString(SavedConsultantSchedule.serializer(), schedule))
        }
    }

    fun clearSchedule(context: Context) {
        runCatching {
            val f = File(context.filesDir, SCHEDULE_FILE)
            if (f.exists()) f.delete()
        }
    }

    /**
     * Merges a newly scanned consultant schedule into the existing monthly schedule:
     * - If `replaceMatchingSpecialtiesOnly` is true (default), replaces ONLY the specialties
     *   contained in the new PDF/photo while preserving all other specialties already stored
     *   (e.g., importing the Internal Medicine/GI PDF keeps all 17 Surgery/Cardio/ENT specialties intact!).
     */
    fun mergeSchedules(
        existing: SavedConsultantSchedule,
        incomingEntries: List<AiScannedResident>,
        periodLabel: String,
        replaceMatchingSpecialtiesOnly: Boolean = true
    ): SavedConsultantSchedule {
        val cleanedIncoming = incomingEntries
            .filter { it.name.isNotBlank() }
            .map { e ->
                e.copy(
                    name = e.name.trim(),
                    specialty = e.specialty.trim(),
                    phone = e.phone.trim(),
                    role = if (e.role.equals("ANESTHESIA", true)) "ANESTHESIA" else "CONSULTANT",
                    daysOfWeek = e.daysOfWeek.map(::normalizeDayCode).filter { it.isNotBlank() }.distinct(),
                    specificDates = e.specificDates.map(::normalizeIsoDate).filter { it.isNotBlank() }.distinct()
                )
            }
        val merged = if (replaceMatchingSpecialtiesOnly && existing.entries.isNotEmpty()) {
            val incomingSpecs = cleanedIncoming.map { it.specialty.lowercase() }.toSet()
            existing.entries.filter { it.specialty.trim().lowercase() !in incomingSpecs } + cleanedIncoming
        } else {
            cleanedIncoming
        }
        return SavedConsultantSchedule(
            periodLabel = periodLabel.ifBlank { existing.periodLabel },
            updatedAtMs = System.currentTimeMillis(),
            entries = merged
        )
    }

    /**
     * Resolves which consultants are ON CALL for a specific calendar date (`isoDate` + `dayCode`).
     * Rule priority per specialty:
     * 1) If ANY entry for that specialty explicitly lists `isoDate` in `specificDates`
     *    (e.g., Friday rotation table "أيام التبادل" such as 8/1/2027), those exact-date entries win!
     * 2) Otherwise, entries whose `daysOfWeek` includes `dayCode` or `"ALL"` are active!
     * Results are sorted cleanly by specialty then `callOrder` (1st Call -> 2nd Call -> Backup).
     */
    fun resolveConsultantsForDate(
        schedule: SavedConsultantSchedule,
        isoDate: String,
        dayCode: String
    ): List<AiScannedResident> {
        if (schedule.entries.isEmpty()) return emptyList()
        val normDay = normalizeDayCode(dayCode)
        val normDate = normalizeIsoDate(isoDate)

        // Backfill missing phone numbers from another day's entry for the same doctor name
        val phoneByName = schedule.entries
            .filter { it.phone.isNotBlank() }
            .associate { it.name.trim().lowercase() to it.phone.trim() }

        val bySpec = schedule.entries.groupBy { it.specialty.trim().lowercase() }
        val active = mutableListOf<AiScannedResident>()

        for ((_, specEntries) in bySpec) {
            val exactMatches = specEntries.filter { e ->
                e.specificDates.any { normalizeIsoDate(it) == normDate }
            }
            val chosen = if (exactMatches.isNotEmpty()) {
                // Keep exact-date rotation winners PLUS any "ALL" daily consultants for that specialty
                val daily = specEntries.filter { e ->
                    e.daysOfWeek.any { normalizeDayCode(it) == "ALL" } && e !in exactMatches
                }
                exactMatches + daily
            } else {
                specEntries.filter { e ->
                    val days = e.daysOfWeek.map(::normalizeDayCode)
                    "ALL" in days || normDay in days
                }
            }
            chosen.sortedBy { it.callOrder.coerceAtLeast(1) }.forEach { entry ->
                val resolvedPhone = entry.phone.ifBlank { phoneByName[entry.name.trim().lowercase()].orEmpty() }
                active.add(entry.copy(phone = resolvedPhone))
            }
        }
        return active.distinctBy { "${it.specialty.lowercase()}|${it.name.lowercase()}|${it.timeWindow.lowercase()}" }
    }

    /** Formats human-readable schedule summary for a single scanned entry (used in review & doctor notes). */
    fun formatScheduleTag(entry: AiScannedResident, ar: Boolean): String {
        val parts = mutableListOf<String>()
        when (entry.callOrder) {
            1 -> parts.add(if (ar) "استدعاء أول" else "1st Call")
            2 -> parts.add(if (ar) "استدعاء ثاني" else "2nd Call")
            3 -> parts.add(if (ar) "استدعاء ثالث" else "3rd Call")
            else -> if (entry.callOrder > 3) parts.add("#${entry.callOrder}")
        }
        if (entry.timeWindow.isNotBlank()) parts.add(entry.timeWindow.trim())
        if (entry.specificDates.isNotEmpty()) {
            parts.add((if (ar) "تواريخ: " else "Dates: ") + entry.specificDates.take(3).joinToString(", "))
        } else if (entry.daysOfWeek.isNotEmpty()) {
            val daysStr = entry.daysOfWeek.joinToString("، ") { if (ar) arabicDayLabel(it) else englishDayLabel(it) }
            parts.add(daysStr)
        }
        if (entry.notes.isNotBlank() && parts.none { it.contains(entry.notes, ignoreCase = true) }) {
            parts.add(entry.notes.trim())
        }
        return parts.joinToString(" • ")
    }

    /**
     * Synchronizes today's active consultants from the stored Monthly/Weekly schedule into the Room Doctors roster!
     * Returns the count of active consultants activated for today (0 if no recurring schedule is stored).
     */
    suspend fun syncTodaysConsultantsToRepository(
        context: Context,
        repository: WardRepository,
        calendar: Calendar = Calendar.getInstance(),
        ar: Boolean = true
    ): Int {
        val schedule = loadSchedule(context)
        if (schedule.entries.isEmpty()) return 0
        val isoDate = isoDateForCalendar(calendar)
        val dayCode = dayCodeForCalendar(calendar)
        val todaysList = resolveConsultantsForDate(schedule, isoDate, dayCode)
        if (todaysList.isEmpty()) return 0

        val mapped = todaysList.map { item ->
            val sp = Specialty.fromFlexible(item.specialty)
            val customSp = if (sp == Specialty.OTHER) item.specialty.trim() else ""
            val role = if (item.role.equals("ANESTHESIA", true) ||
                item.specialty.contains("تخدير", ignoreCase = true) ||
                item.specialty.contains("anesthes", ignoreCase = true)
            ) {
                DoctorRole.ANESTHESIA
            } else {
                DoctorRole.CONSULTANT
            }
            val dayBadge = if (ar) arabicDayLabel(dayCode) else englishDayLabel(dayCode)
            val noteSummary = buildList {
                when (item.callOrder) {
                    1 -> add(if (ar) "استدعاء أول (1st Call)" else "1st Call")
                    2 -> add(if (ar) "استدعاء ثاني (2nd Call)" else "2nd Call")
                    else -> add("Call #${item.callOrder}")
                }
                if (item.timeWindow.isNotBlank()) add(item.timeWindow.trim())
                if (item.specificDates.any { normalizeIsoDate(it) == isoDate }) {
                    add(if (ar) "تبادل $isoDate" else "Rotation $isoDate")
                } else {
                    add(dayBadge)
                }
                if (item.notes.isNotBlank()) add(item.notes.trim())
            }.joinToString(" • ")
            DoctorEntity(
                name = item.name.trim(),
                role = role,
                specialty = sp,
                customSpecialtyLabel = customSp,
                phone = item.phone.trim(),
                notes = noteSummary,
                isOnDutyToday = true
            )
        }
        repository.applyOnDutyDoctors(mapped, DoctorRole.CONSULTANT, replaceExistingToday = true)
        return mapped.size
    }
}
