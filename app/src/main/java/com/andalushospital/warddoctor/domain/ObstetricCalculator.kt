package com.andalushospital.warddoctor.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class ObstetricCalculation(
    val lmpDate: LocalDate,
    val eddDate: LocalDate,
    val totalDays: Int,
    val weeks: Int,
    val days: Int,
    val gaShortLabel: String,      // e.g. "37w + 2d"
    val eddFormatted: String,      // e.g. "20 Jan 2027"
    val lmpFormatted: String,      // e.g. "15 Apr 2026"
    val trimesterAndTermLabel: String // e.g. "3rd Trimester • Early Term"
)

/**
 * Pure OB/GYN Clinical Calculator for Hospital Ward Doctors:
 * - Parses LMP (first day of last menstrual period) in DD/MM/YYYY, YYYY-MM-DD, or DD-MM-YYYY
 * - Computes exact Gestational Age (GA = Weeks + Days)
 * - Computes EDD (Expected Date of Delivery via Naegele's Rule: LMP + 280 days)
 * - Detects Rh-Negative blood groups (critical Anti-D safety reminder!)
 */
object ObstetricCalculator {

    private val displayFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val shortFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.US)
    private val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

    private val acceptedFormats = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,                 // 2026-04-15
        DateTimeFormatter.ofPattern("d/M/yyyy"),          // 15/04/2026 or 5/4/2026
        DateTimeFormatter.ofPattern("d-M-yyyy"),          // 15-04-2026
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),        // 15.04.2026
        DateTimeFormatter.ofPattern("yyyy/M/d")           // 2026/4/15
    )

    fun parseDate(raw: String): LocalDate? {
        val cleaned = raw.trim()
            .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
            .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
        if (cleaned.isBlank()) return null
        for (fmt in acceptedFormats) {
            val parsed = runCatching { LocalDate.parse(cleaned, fmt) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun normalizeToIso(raw: String): String = parseDate(raw)?.format(isoFmt) ?: raw.trim()

    fun calculate(lmpRaw: String, referenceDate: LocalDate = LocalDate.now()): ObstetricCalculation? {
        val lmp = parseDate(lmpRaw) ?: return null
        val totalDaysLong = ChronoUnit.DAYS.between(lmp, referenceDate)
        if (totalDaysLong < 0 || totalDaysLong > 330) return null
        val totalDays = totalDaysLong.toInt()
        val weeks = totalDays / 7
        val days = totalDays % 7
        val edd = lmp.plusDays(280)

        val trimester = when {
            weeks < 14 -> "1st Trimester"
            weeks < 28 -> "2nd Trimester"
            else -> "3rd Trimester"
        }
        val termStatus = when {
            weeks < 28 -> "Pre-viable / Early"
            weeks < 37 -> "Preterm"
            weeks in 37..38 -> "Early Term"
            weeks in 39..40 -> "Full Term"
            weeks == 41 -> "Late Term"
            else -> "Post-Term"
        }

        return ObstetricCalculation(
            lmpDate = lmp,
            eddDate = edd,
            totalDays = totalDays,
            weeks = weeks,
            days = days,
            gaShortLabel = "${weeks}w+${days}d",
            eddFormatted = edd.format(displayFmt),
            lmpFormatted = lmp.format(displayFmt),
            trimesterAndTermLabel = "$trimester • $termStatus"
        )
    }

    fun compactSummaryPill(lmpRaw: String, referenceDate: LocalDate = LocalDate.now()): String? {
        val calc = calculate(lmpRaw, referenceDate) ?: return null
        return "GA ${calc.gaShortLabel} • EDD ${calc.eddDate.format(shortFmt)}"
    }

    /**
     * Detects Rh-Negative status across English & Arabic clinical shorthand
     * (e.g. "O-", "A-", "B-", "AB-", "Rh-", "Rh Negative", "سالب").
     */
    fun isRhNegative(bloodGroupRh: String): Boolean {
        val s = bloodGroupRh.trim().lowercase(Locale.US)
        if (s.isBlank()) return false
        return s.contains("neg") || s.contains("rh-") || s.endsWith("-") ||
            s.contains("-ve") || s.contains("سالب") || s.contains("سلب")
    }

    fun isRhPositive(bloodGroupRh: String): Boolean {
        val s = bloodGroupRh.trim().lowercase(Locale.US)
        if (s.isBlank() || isRhNegative(s)) return false
        return s.contains("pos") || s.contains("rh+") || s.endsWith("+") ||
            s.contains("+ve") || s.contains("موجب")
    }

    fun formatObstetricFormula(
        gravida: Int,
        nvdCount: Int,
        csCount: Int,
        abortionCount: Int,
        fallbackSummary: String = ""
    ): String {
        val para = nvdCount + csCount
        if (gravida <= 0 && para <= 0 && abortionCount <= 0) return fallbackSummary.trim()
        val g = if (gravida > 0) gravida else (para + abortionCount + 1)
        val modes = buildList {
            if (nvdCount > 0) add("$nvdCount NVD")
            if (csCount > 0) add("$csCount C/S")
        }.joinToString(", ")
        return buildString {
            append("G$g P$para+$abortionCount")
            if (modes.isNotBlank()) append(" ($modes)")
        }
    }

    fun defaultLmpWeeksAgo(weeksAgo: Long, extraDays: Long = 0, referenceDate: LocalDate = LocalDate.now()): String =
        referenceDate.minusDays(weeksAgo * 7 + extraDays).format(isoFmt)
}
