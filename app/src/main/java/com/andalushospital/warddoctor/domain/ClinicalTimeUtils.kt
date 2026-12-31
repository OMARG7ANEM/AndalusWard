package com.andalushospital.warddoctor.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ClinicalTimeUtils {
    private val hhmmFormat = SimpleDateFormat("HH:mm", Locale.US)
    private val hhmm12Format = SimpleDateFormat("hh:mm a", Locale.US)
    private val dateTimeFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.US)

    fun formatTime24(epochMs: Long): String = hhmmFormat.format(Date(epochMs))

    fun formatTime12(epochMs: Long): String = hhmm12Format.format(Date(epochMs))

    fun formatDateTime(epochMs: Long): String = dateTimeFormat.format(Date(epochMs))

    fun formatTimeRange(startMs: Long, endMs: Long?): String {
        val start = formatTime24(startMs)
        if (endMs == null || endMs <= startMs) return start
        val end = formatTime24(endMs)
        val mins = ((endMs - startMs) / 60_000L).toInt()
        val dur = formatDurationMinutes(mins)
        return "$start → $end ($dur)"
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatRelativeAgo(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffMin = ((nowMs - epochMs) / 60_000L).toInt()
        val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
        return if (ar) {
            when {
                diffMin < 1 -> "الآن"
                diffMin < 60 -> "منذ $diffMin د"
                diffMin < 24 * 60 -> {
                    val h = diffMin / 60
                    val m = diffMin % 60
                    if (m > 0) "منذ ${h} س ${m} د" else "منذ ${h} س"
                }
                else -> formatDateTime(epochMs)
            }
        } else {
            when {
                diffMin < 1 -> "Just now"
                diffMin < 60 -> "${diffMin}m ago"
                diffMin < 24 * 60 -> {
                    val h = diffMin / 60
                    val m = diffMin % 60
                    if (m > 0) "${h}h ${m}m ago" else "${h}h ago"
                }
                else -> formatDateTime(epochMs)
            }
        }
    }

    /**
     * Parses an "HH:mm" (24h) or "H:mm AM/PM" clinical time string into an epoch millisecond
     * timestamp relative to referenceNow (if parsed time is > 6 hours in the future, assumes
     * it occurred earlier during a night shift on the previous calendar day).
     */
    fun parseClinicalTime(raw: String?, referenceNow: Long = System.currentTimeMillis()): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().uppercase(Locale.US)
        val regex = Regex("""^(\d{1,2})[:.](\d{2})\s*(AM|PM)?$""")
        val match = regex.find(cleaned) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val amPm = match.groupValues[3]
        if (minute !in 0..59) return null

        if (amPm.isNotEmpty()) {
            if (hour !in 1..12) return null
            if (amPm == "PM" && hour < 12) hour += 12
            if (amPm == "AM" && hour == 12) hour = 0
        } else {
            if (hour !in 0..23) return null
        }

        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceNow
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Handle overnight shift wrap-around (e.g., at 01:00 AM logging a 22:30 event from last night)
        if (cal.timeInMillis > referenceNow + 6 * 3_600_000L) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return cal.timeInMillis
    }

    /**
     * Parses an end time relative to a known start time (handles crossing midnight cleanly).
     */
    fun parseEndTimeAfter(rawEnd: String?, startMs: Long, referenceNow: Long = System.currentTimeMillis()): Long? {
        val parsed = parseClinicalTime(rawEnd, referenceNow) ?: return null
        return if (parsed < startMs) parsed + 24 * 3_600_000L else parsed
    }
}
