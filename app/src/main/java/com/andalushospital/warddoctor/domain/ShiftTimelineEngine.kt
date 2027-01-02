package com.andalushospital.warddoctor.domain

import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.TaskCategory
import java.util.Calendar
import java.util.Locale

/**
 * 12-Hour Hospital Ward Shift Window (Al-Andalus Hospital standard 8-to-8 shifts):
 * - DAY:   08:00 AM → 08:00 PM (الشيفت الصباحي: 8 ص ← 8 م)
 * - NIGHT: 08:00 PM → 08:00 AM (الشيفت المسائي: 8 م ← 8 ص)
 */
enum class WardShiftWindow(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val shortRangeAr: String,
    val shortRangeEn: String,
    val hoursOrder: List<Int>
) {
    DAY(
        id = "day",
        labelAr = "شيفت صباحي",
        labelEn = "Day Shift",
        shortRangeAr = "8 ص – 8 م",
        shortRangeEn = "8 AM – 8 PM",
        hoursOrder = listOf(8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19)
    ),
    NIGHT(
        id = "night",
        labelAr = "شيفت مسائي",
        labelEn = "Night Shift",
        shortRangeAr = "8 م – 8 ص",
        shortRangeEn = "8 PM – 8 AM",
        hoursOrder = listOf(20, 21, 22, 23, 0, 1, 2, 3, 4, 5, 6, 7)
    );

    companion object {
        fun detectCurrent(nowMs: Long = System.currentTimeMillis()): WardShiftWindow {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            return if (hour in 8..19) DAY else NIGHT
        }
    }
}

enum class ShiftBlockKind {
    TASK_BLOCK,
    VITALS_DUE,
    OR_EVENT,
    CONSULT_OR_BLOOD,
    LOGGED_EVENT
}

data class ShiftTimelineItem(
    val id: String,
    val kind: ShiftBlockKind,
    val hourOfDay: Int,
    val startAtMs: Long,
    val durationMinutes: Int,
    val title: String,
    val subtitle: String = "",
    val roomNumber: Int? = null,
    val patientId: Long? = null,
    val patientName: String = "",
    val doctorName: String = "",
    val category: TaskCategory = TaskCategory.GENERAL,
    val isUrgent: Boolean = false,
    val isOverdue: Boolean = false,
    val isCompleted: Boolean = false,
    val sourceTask: WardTaskEntity? = null,
    val sourceOrder: ClinicalOrderEntity? = null,
    val sourceEvent: ClinicalEventEntity? = null
)

data class ShiftHourBucket(
    val hourOfDay: Int,
    val slotStartMs: Long,
    val isCurrentHour: Boolean,
    val items: List<ShiftTimelineItem>
)

data class ShiftTimelineSnapshot(
    val shift: WardShiftWindow,
    val shiftStartMs: Long,
    val shiftEndMs: Long,
    val progressFraction: Float,
    val remainingMinutes: Int,
    val isViewingActiveShift: Boolean,
    val buckets: List<ShiftHourBucket>,
    val unscheduledTasks: List<WardTaskEntity>,
    val totalScheduledTasks: Int,
    val overdueCount: Int,
    val completedCount: Int
)

data class QuickParsedTimeBlock(
    val cleanTitle: String,
    val hourOfDay: Int?,
    val minute: Int,
    val durationMinutes: Int,
    val roomNumber: Int?,
    val dueAtMs: Long?,
    val category: TaskCategory,
    val isUrgent: Boolean
)

/**
 * Zero-schema-migration codec storing optional Time-Block duration inside `WardTaskEntity.details`
 * so Time Blocks persist cleanly in Room & sync bidirectionally with Ward Sheet, Patient Chart & Radar.
 */
object ShiftTimeBlockCodec {
    private val DURATION_TAG_REGEX = Regex("""^\s*\[⏱\s*(\d{1,3})\s*(?:د|m|min)?\]\s*""")

    fun parseDurationMinutes(details: String, defaultMinutes: Int = 30): Int {
        val m = DURATION_TAG_REGEX.find(details) ?: return defaultMinutes
        return m.groupValues.getOrNull(1)?.toIntOrNull()?.coerceIn(10, 240) ?: defaultMinutes
    }

    fun hasExplicitDuration(details: String): Boolean = DURATION_TAG_REGEX.containsMatchIn(details)

    fun stripDurationTag(details: String): String =
        details.replace(DURATION_TAG_REGEX, "").trim()

    fun attachDurationTag(cleanDetails: String, durationMinutes: Int?): String {
        val base = stripDurationTag(cleanDetails)
        if (durationMinutes == null || durationMinutes <= 0) return base
        val tag = "[⏱ ${durationMinutes.coerceIn(10, 240)}د]"
        return if (base.isBlank()) tag else "$tag $base"
    }
}

object ShiftTimelineEngine {
    private const val TWELVE_HOURS_MS = 12L * 60L * 60L * 1000L

    /** Computes exact `[startMs, endMs)` bounds for a 12-hour shift relative to `nowMs`. */
    fun shiftWindowBounds(shift: WardShiftWindow, nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val curHour = nowCal.get(Calendar.HOUR_OF_DAY)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (shift) {
            WardShiftWindow.DAY -> {
                startCal.set(Calendar.HOUR_OF_DAY, 8)
            }
            WardShiftWindow.NIGHT -> {
                if (curHour < 8) {
                    // Currently in early morning (00:00..07:59) of the Night shift that started yesterday at 20:00
                    startCal.add(Calendar.DAY_OF_YEAR, -1)
                }
                startCal.set(Calendar.HOUR_OF_DAY, 20)
            }
        }
        val startMs = startCal.timeInMillis
        return startMs to (startMs + TWELVE_HOURS_MS)
    }

    /** Computes exact epoch timestamp for a given `(hourOfDay, minute)` inside `shift`. */
    fun timestampForSlot(
        shift: WardShiftWindow,
        hourOfDay: Int,
        minute: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val (shiftStartMs, _) = shiftWindowBounds(shift, nowMs)
        val idx = shift.hoursOrder.indexOf(hourOfDay.coerceIn(0, 23))
        val offsetHours = if (idx >= 0) idx else 0
        return shiftStartMs + offsetHours * 3_600_000L + minute.coerceIn(0, 59) * 60_000L
    }

    fun formatHourLabel(hour24: Int, isArabic: Boolean): String {
        val h = ((hour24 % 24) + 24) % 24
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val suffix = if (isArabic) {
            if (h < 12) "ص" else "م"
        } else {
            if (h < 12) "AM" else "PM"
        }
        return "$h12:00 $suffix"
    }

    fun formatTimeShort(epochMs: Long, isArabic: Boolean): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val suffix = if (isArabic) {
            if (h < 12) "ص" else "م"
        } else {
            if (h < 12) "AM" else "PM"
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
    }

    fun formatTimeBlockRange(startMs: Long, durationMinutes: Int, isArabic: Boolean): String {
        val endMs = startMs + durationMinutes.coerceAtLeast(5) * 60_000L
        return "${formatTimeShort(startMs, isArabic)} – ${formatTimeShort(endMs, isArabic)}"
    }

    fun normalizeArabicDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '٠', '۰' -> sb.append('0')
                '١', '۱' -> sb.append('1')
                '٢', '۲' -> sb.append('2')
                '٣', '۳' -> sb.append('3')
                '٤', '۴' -> sb.append('4')
                '٥', '۵' -> sb.append('5')
                '٦', '۶' -> sb.append('6')
                '٧', '۷' -> sb.append('7')
                '٨', '۸' -> sb.append('8')
                '٩', '۹' -> sb.append('9')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Parses free-typed Arabic or English notes into an optional time-blocked schedule item!
     * Examples:
     * - "10:30 إعادة قياس الضغط غرفة 501" -> 10:30, Room 501, VITALS_FOLLOWUP
     * - "الساعة 2 ونص متابعة CBC أوضة 604" -> 14:30 (or 02:30 in Night shift!), Room 604, LAB_FOLLOWUP
     * - "كتابة شيتات الدخول" -> Unscheduled (hourOfDay = null), PAPERWORK
     */
    fun parseQuickTypedEntry(
        rawInput: String,
        shift: WardShiftWindow,
        knownRoomNumbers: Set<Int> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): QuickParsedTimeBlock {
        val normalized = normalizeArabicDigits(rawInput).trim()
        var working = normalized

        var parsedHour: Int? = null
        var parsedMinute = 0

        // 1. Match explicit HH:mm (with optional ص/م/AM/PM)
        val hhmmRegex = Regex("""(?:^|\s)(?:الساعة\s+|ساعة\s+|@\s*)?(\d{1,2})\s*:\s*(\d{2})(?:\s*(ص|صباحا|صباحاً|م|مساء|مساءً|am|pm))?(?=\s|$)""", RegexOption.IGNORE_CASE)
        val hhmmMatch = hhmmRegex.find(working)
        if (hhmmMatch != null) {
            val hRaw = hhmmMatch.groupValues[1].toIntOrNull()
            val mRaw = hhmmMatch.groupValues[2].toIntOrNull() ?: 0
            val ampm = hhmmMatch.groupValues[3]
            if (hRaw != null && hRaw in 0..23 && mRaw in 0..59) {
                parsedHour = resolveHourInShift(hRaw, ampm, shift)
                parsedMinute = mRaw
                working = working.removeRange(hhmmMatch.range).trim()
            }
        } else {
            // 2. Match spoken Arabic "الساعة 2 ونص" / "الساعة 11" / "10 م"
            val spokenRegex = Regex("""(?:^|\s)(?:الساعة\s+|ساعة\s+|@\s*)(\d{1,2})(?:\s*(ونص|ونصف|وربع|إلا ربع|الا ربع))?(?:\s*(ص|صباحا|صباحاً|م|مساء|مساءً|am|pm))?(?=\s|$)""", RegexOption.IGNORE_CASE)
            val spokenMatch = spokenRegex.find(working)
            if (spokenMatch != null) {
                val hRaw = spokenMatch.groupValues[1].toIntOrNull()
                val frac = spokenMatch.groupValues[2]
                val ampm = spokenMatch.groupValues[3]
                if (hRaw != null && hRaw in 0..23) {
                    var h = resolveHourInShift(hRaw, ampm, shift)
                    when {
                        frac.contains("نص") -> parsedMinute = 30
                        frac.contains("إلا") || frac.contains("الا") -> {
                            h = (h + 23) % 24
                            parsedMinute = 45
                        }
                        frac.contains("ربع") -> parsedMinute = 15
                    }
                    parsedHour = h
                    working = working.removeRange(spokenMatch.range).trim()
                }
            }
        }

        // 3. Parse optional duration like "لمدة 60 دقيقة" or "30د" or "45m" or "ساعة"
        var durationMin = 30
        val durRegex = Regex("""(?:لمدة\s+)?(\d{1,3})\s*(?:دقيقة|دقائق|د|min|m)(?=\s|$|[،,.\-!])""", RegexOption.IGNORE_CASE)
        val durMatch = durRegex.find(working)
        if (durMatch != null) {
            durationMin = durMatch.groupValues[1].toIntOrNull()?.coerceIn(10, 180) ?: 30
            working = working.removeRange(durMatch.range).trim()
        } else if (working.contains("لمدة ساعتين") || working.contains("2h")) {
            durationMin = 120
        } else if (working.contains("لمدة ساعة") || working.contains("1h")) {
            durationMin = 60
        }

        // 4. Parse room number ("غرفة 501", "أوضة 604", "room 502", or known 3-4 digit room)
        var detectedRoom: Int? = null
        val roomRegex = Regex("""(?:غرفة|غرفه|أوضة|اوضة|أوضه|اوضه|room|rm)\s*#?\s*(\d{3,4})(?=\s|$|[،,.\-!])""", RegexOption.IGNORE_CASE)
        val roomMatch = roomRegex.find(working)
        if (roomMatch != null) {
            detectedRoom = roomMatch.groupValues[1].toIntOrNull()
        } else if (knownRoomNumbers.isNotEmpty()) {
            val bareNum = Regex("""\b(\d{3,4})\b""").findAll(working)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .firstOrNull { it in knownRoomNumbers }
            if (bareNum != null) detectedRoom = bareNum
        }

        val lower = normalized.lowercase(Locale.ROOT)
        val category = when {
            lower.contains("فيتلة") || lower.contains("فيتله") || lower.contains("ضغط") ||
                lower.contains("سكر") || lower.contains("أكسجين") || lower.contains("اكسجين") ||
                lower.contains("حرارة") || lower.contains("vital") || lower.contains("bp") ||
                lower.contains("rbs") || lower.contains("spo2") -> TaskCategory.VITALS_FOLLOWUP
            lower.contains("شيت") || lower.contains("تشييت") || lower.contains("ورقة") ||
                lower.contains("دخول") || lower.contains("paper") || lower.contains("sheet") -> TaskCategory.PAPERWORK
            lower.contains("تحليل") || lower.contains("معمل") || lower.contains("cbc") ||
                lower.contains("troponin") || lower.contains("lab") -> TaskCategory.LAB_FOLLOWUP
            lower.contains("أشعة") || lower.contains("اشعة") || lower.contains("سونار") ||
                lower.contains("إيكو") || lower.contains("ايكو") || lower.contains("ecg") ||
                lower.contains("ct") -> TaskCategory.RAD_FOLLOWUP
            lower.contains("دم") || lower.contains("بلازما") || lower.contains("blood") -> TaskCategory.BLOOD_FOLLOWUP
            lower.contains("عملية") || lower.contains("عمليات") || lower.contains("post-op") ||
                lower.contains("or ") -> TaskCategory.POST_OP_CHECK
            lower.contains("اتصال") || lower.contains("تبليغ") || lower.contains("استشاري") ||
                lower.contains("نائب") || lower.contains("عرض") || lower.contains("call") -> TaskCategory.DOCTOR_CALLBACK
            else -> TaskCategory.GENERAL
        }
        val isUrgent = lower.contains("عاجل") || lower.contains("حرج") || lower.contains("طوارئ") ||
            lower.contains("فوراً") || lower.contains("فورا") || lower.contains("stat") || lower.contains("urgent")

        val dueAt = parsedHour?.let { timestampForSlot(shift, it, parsedMinute, nowMs) }
        val cleanTitle = working.replace(Regex("""\s{2,}"""), " ").trim().ifBlank { normalized }

        return QuickParsedTimeBlock(
            cleanTitle = cleanTitle,
            hourOfDay = parsedHour,
            minute = parsedMinute,
            durationMinutes = durationMin,
            roomNumber = detectedRoom,
            dueAtMs = dueAt,
            category = category,
            isUrgent = isUrgent
        )
    }

    private fun resolveHourInShift(rawHour: Int, ampm: String, shift: WardShiftWindow): Int {
        val marker = ampm.trim().lowercase(Locale.ROOT)
        if (marker.startsWith("ص") || marker == "am") {
            return if (rawHour == 12) 0 else rawHour.coerceIn(0, 11)
        }
        if (marker.startsWith("م") || marker == "pm") {
            return if (rawHour == 12) 12 else (rawHour % 12) + 12
        }
        // No explicit AM/PM: if rawHour >= 13 it is already 24h; otherwise map intelligently into the selected 12h shift!
        if (rawHour >= 13 || rawHour == 0) return rawHour.coerceIn(0, 23)
        val candAm = if (rawHour == 12) 0 else rawHour
        val candPm = if (rawHour == 12) 12 else rawHour + 12
        return when {
            candAm in shift.hoursOrder -> candAm
            candPm in shift.hoursOrder -> candPm
            else -> rawHour.coerceIn(0, 23)
        }
    }

    /**
     * Projects ALL floor tasks/reminders, vitals due times, OR times, Consult ETAs, and (optionally) logged events
     * onto the 12 hourly slots (`8→8`) of the selected Day or Night shift!
     */
    fun buildShiftSnapshot(
        shift: WardShiftWindow,
        tasks: List<WardTaskEntity>,
        charts: List<PatientFullChart>,
        vitalsIntervalHours: Int = 4,
        includeVitalsAndOr: Boolean = true,
        includeLoggedEvents: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): ShiftTimelineSnapshot {
        val (shiftStartMs, shiftEndMs) = shiftWindowBounds(shift, nowMs)
        val isViewingActiveShift = nowMs in shiftStartMs until shiftEndMs
        val currentHour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        val patientById = charts.associate { it.patient.id to it.patient }

        val itemsByHour = shift.hoursOrder.associateWith { mutableListOf<ShiftTimelineItem>() }
        val unscheduled = mutableListOf<WardTaskEntity>()

        fun bucketHourFor(epochMs: Long): Int? {
            if (epochMs !in shiftStartMs until shiftEndMs) return null
            val h = Calendar.getInstance().apply { timeInMillis = epochMs }.get(Calendar.HOUR_OF_DAY)
            return if (h in itemsByHour) h else null
        }

        // 1. Real Ward Tasks & Time Blocks (syncs 2-way with Ward Sheet, Patient Chart, Radar & AlarmManager!)
        var scheduledTasksCount = 0
        var overdueCount = 0
        var completedCount = 0
        for (task in tasks) {
            val due = task.dueAt
            if (due == null) {
                if (!task.isCompleted) unscheduled.add(task)
                continue
            }
            val inShift = due in shiftStartMs until shiftEndMs
            // Overdue open tasks from just before shift start (up to 6h ago) are pinned into the first hour so never missed!
            val pinnedEarlyOverdue = !task.isCompleted && due < shiftStartMs && due >= (shiftStartMs - 6L * 3_600_000L)
            if (!inShift && !pinnedEarlyOverdue) continue

            val targetHour = if (pinnedEarlyOverdue) shift.hoursOrder.first() else (bucketHourFor(due) ?: continue)
            val isOverdue = !task.isCompleted && due < nowMs
            scheduledTasksCount++
            if (isOverdue) overdueCount++
            if (task.isCompleted) completedCount++

            val patient: PatientEntity? = task.patientId?.let { patientById[it] }
            val durationMin = ShiftTimeBlockCodec.parseDurationMinutes(task.details, defaultMinutes = 30)
            val cleanDetails = ShiftTimeBlockCodec.stripDurationTag(task.details)

            itemsByHour[targetHour]?.add(
                ShiftTimelineItem(
                    id = "task_${task.id}",
                    kind = ShiftBlockKind.TASK_BLOCK,
                    hourOfDay = targetHour,
                    startAtMs = due,
                    durationMinutes = durationMin,
                    title = task.title,
                    subtitle = cleanDetails,
                    roomNumber = task.roomNumber ?: patient?.roomNumber,
                    patientId = task.patientId,
                    patientName = patient?.fullName.orEmpty(),
                    doctorName = patient?.attendingDoctorName.orEmpty(),
                    category = task.category,
                    isUrgent = task.isUrgent,
                    isOverdue = isOverdue,
                    isCompleted = task.isCompleted,
                    sourceTask = task
                )
            )
        }

        // 2. Auto-projected Vitals Due Rounds, Scheduled OR Times & Consult ETAs
        if (includeVitalsAndOr) {
            val intervalMs = vitalsIntervalHours.coerceIn(1, 12) * 3_600_000L
            for (chart in charts) {
                val p = chart.patient
                // Next Vitals Due projection
                val lastVitalAt = chart.latestVital?.recordedAt
                if (lastVitalAt != null) {
                    val nextDue = lastVitalAt + intervalMs
                    val h = bucketHourFor(nextDue)
                    if (h != null) {
                        itemsByHour[h]?.add(
                            ShiftTimelineItem(
                                id = "vital_due_${p.id}_$h",
                                kind = ShiftBlockKind.VITALS_DUE,
                                hourOfDay = h,
                                startAtMs = nextDue,
                                durationMinutes = 15,
                                title = "موعد فيتلة (كل $vitalsIntervalHours س) — غرفة ${p.roomNumber}",
                                subtitle = p.fullName,
                                roomNumber = p.roomNumber,
                                patientId = p.id,
                                patientName = p.fullName,
                                doctorName = p.attendingDoctorName,
                                category = TaskCategory.VITALS_FOLLOWUP,
                                isUrgent = nextDue < nowMs,
                                isOverdue = nextDue < nowMs
                            )
                        )
                    }
                }

                // Scheduled OR time or OR departure/return inside this shift
                if (p.isSurgicalCase && p.scheduledOrTime.isNotBlank()) {
                    val orMs = parseSimpleTimeIntoShift(p.scheduledOrTime, shift, nowMs)
                    val h = orMs?.let { bucketHourFor(it) }
                    if (orMs != null && h != null) {
                        itemsByHour[h]?.add(
                            ShiftTimelineItem(
                                id = "or_sched_${p.id}",
                                kind = ShiftBlockKind.OR_EVENT,
                                hourOfDay = h,
                                startAtMs = orMs,
                                durationMinutes = 60,
                                title = "موعد عمليات: ${p.procedureName.ifBlank { "جراحة" }}",
                                subtitle = "غرفة ${p.roomNumber} • ${p.fullName}",
                                roomNumber = p.roomNumber,
                                patientId = p.id,
                                patientName = p.fullName,
                                doctorName = p.attendingDoctorName,
                                category = TaskCategory.POST_OP_CHECK,
                                isUrgent = true
                            )
                        )
                    }
                }

                // Pending Consult Expected Visit times or active Blood Transfusion
                chart.pendingOrders.forEach { ord ->
                    if (ord.category == OrderCategory.CONSULT && ord.consultExpectedVisit.isNotBlank()) {
                        val etaMs = parseSimpleTimeIntoShift(ord.consultExpectedVisit, shift, nowMs)
                        val h = etaMs?.let { bucketHourFor(it) }
                        if (etaMs != null && h != null) {
                            itemsByHour[h]?.add(
                                ShiftTimelineItem(
                                    id = "consult_eta_${ord.id}",
                                    kind = ShiftBlockKind.CONSULT_OR_BLOOD,
                                    hourOfDay = h,
                                    startAtMs = etaMs,
                                    durationMinutes = 30,
                                    title = "مرور عرض: ${ord.title}",
                                    subtitle = buildString {
                                        if (ord.consultDoctorName.isNotBlank()) append(ord.consultDoctorName)
                                        if (ord.consultExpectedVisit.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(ord.consultExpectedVisit)
                                        }
                                    },
                                    roomNumber = p.roomNumber,
                                    patientId = p.id,
                                    patientName = p.fullName,
                                    doctorName = ord.consultDoctorName.ifBlank { p.attendingDoctorName },
                                    category = TaskCategory.DOCTOR_CALLBACK,
                                    sourceOrder = ord
                                )
                            )
                        }
                    } else if (ord.category == OrderCategory.BLOOD && ord.startedAt != null) {
                        val h = bucketHourFor(ord.startedAt)
                        if (h != null) {
                            itemsByHour[h]?.add(
                                ShiftTimelineItem(
                                    id = "blood_${ord.id}",
                                    kind = ShiftBlockKind.CONSULT_OR_BLOOD,
                                    hourOfDay = h,
                                    startAtMs = ord.startedAt,
                                    durationMinutes = 120,
                                    title = "نقل دم: ${ord.title}",
                                    subtitle = "غرفة ${p.roomNumber} • ${p.fullName}",
                                    roomNumber = p.roomNumber,
                                    patientId = p.id,
                                    patientName = p.fullName,
                                    doctorName = p.attendingDoctorName,
                                    category = TaskCategory.BLOOD_FOLLOWUP,
                                    isUrgent = true,
                                    sourceOrder = ord
                                )
                            )
                        }
                    }
                }
            }
        }

        // 3. Optional: Patient Timeline Clinical Events recorded during this shift
        if (includeLoggedEvents) {
            for (chart in charts) {
                val p = chart.patient
                for (ev in chart.events) {
                    val h = bucketHourFor(ev.createdAt) ?: continue
                    itemsByHour[h]?.add(
                        ShiftTimelineItem(
                            id = "ev_${ev.id}",
                            kind = ShiftBlockKind.LOGGED_EVENT,
                            hourOfDay = h,
                            startAtMs = ev.createdAt,
                            durationMinutes = 15,
                            title = ev.title,
                            subtitle = ev.details.ifBlank { ev.doctorResponse },
                            roomNumber = p.roomNumber,
                            patientId = p.id,
                            patientName = p.fullName,
                            doctorName = ev.contactedPerson.ifBlank { p.attendingDoctorName },
                            category = TaskCategory.GENERAL,
                            isCompleted = true,
                            sourceEvent = ev
                        )
                    )
                }
            }
        }

        val buckets = shift.hoursOrder.mapIndexed { idx, h ->
            val slotStart = shiftStartMs + idx * 3_600_000L
            val sortedItems = itemsByHour[h].orEmpty().sortedWith(
                compareBy<ShiftTimelineItem> { it.isCompleted }
                    .thenBy { it.startAtMs }
                    .thenByDescending { it.isUrgent }
            )
            ShiftHourBucket(
                hourOfDay = h,
                slotStartMs = slotStart,
                isCurrentHour = isViewingActiveShift && h == currentHour,
                items = sortedItems
            )
        }

        val progress = if (isViewingActiveShift) {
            ((nowMs - shiftStartMs).toFloat() / TWELVE_HOURS_MS.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val remainingMin = if (isViewingActiveShift) {
            ((shiftEndMs - nowMs) / 60_000L).toInt().coerceAtLeast(0)
        } else 720

        return ShiftTimelineSnapshot(
            shift = shift,
            shiftStartMs = shiftStartMs,
            shiftEndMs = shiftEndMs,
            progressFraction = progress,
            remainingMinutes = remainingMin,
            isViewingActiveShift = isViewingActiveShift,
            buckets = buckets,
            unscheduledTasks = unscheduled.sortedWith(
                compareByDescending<WardTaskEntity> { it.isUrgent }.thenByDescending { it.createdAt }
            ),
            totalScheduledTasks = scheduledTasksCount,
            overdueCount = overdueCount,
            completedCount = completedCount
        )
    }

    private fun parseSimpleTimeIntoShift(raw: String, shift: WardShiftWindow, nowMs: Long): Long? {
        val norm = normalizeArabicDigits(raw)
        val m = Regex("""(\d{1,2})\s*:\s*(\d{2})(?:\s*(ص|م|am|pm))?""", RegexOption.IGNORE_CASE).find(norm)
            ?: return null
        val hRaw = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val ampm = m.groupValues[3]
        if (hRaw !in 0..23 || min !in 0..59) return null
        val resolvedHour = resolveHourInShift(hRaw, ampm, shift)
        if (resolvedHour !in shift.hoursOrder) return null
        return timestampForSlot(shift, resolvedHour, min, nowMs)
    }
}
