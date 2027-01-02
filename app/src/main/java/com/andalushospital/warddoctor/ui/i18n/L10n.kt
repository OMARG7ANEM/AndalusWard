package com.andalushospital.warddoctor.ui.i18n

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * Global UI language holder (Compose snapshot state, so every Text recomposes immediately on switch).
 * Translates both static and interpolated UI labels to natural Egyptian Arabic while keeping
 * medical terms, drug names, and clinical abbreviations in English.
 */
object L10n {
    var isArabic by mutableStateOf(true)

    // Precompiled regexes (zero per-frame compilation overhead at 120 Hz!)
    private val countParenRegex = Regex("^(.+?) \\((\\d+)\\)$")
    private val roomOnlyRegex = Regex("^Room (\\S+)$", RegexOption.IGNORE_CASE)
    private val roomDashRegex = Regex("^Room (\\S+) — (.+)$", RegexOption.IGNORE_CASE)
    private val roomsSlashRegex = Regex("^(\\d+)/(\\d+) rooms$", RegexOption.IGNORE_CASE)
    private val roomsCountRegex = Regex("^(\\d+) rooms(?: \\((.+)\\))?$", RegexOption.IGNORE_CASE)
    private val paperCountRegex = Regex("^(\\d+) paper$", RegexOption.IGNORE_CASE)
    private val paperPendingRegex = Regex("^(\\d+) Paper Pending$", RegexOption.IGNORE_CASE)
    private val checkedIntervalRegex = Regex("^(\\d+)/(\\d+) checked \\(last (\\d+)h\\)$", RegexOption.IGNORE_CASE)
    private val dueTimeRegex = Regex("^Due (.+)$", RegexOption.IGNORE_CASE)
    private val signUnderRegex = Regex("^Sign under: (.+)$", RegexOption.IGNORE_CASE)
    private val allergyRegex = Regex("^Allergy: (.+)$", RegexOption.IGNORE_CASE)
    private val bloodRegex = Regex("^Blood: (.+)$", RegexOption.IGNORE_CASE)
    private val consultantRegex = Regex("^Consultant: (.+)$", RegexOption.IGNORE_CASE)
    private val resultRegex = Regex("^Result: (.+)$", RegexOption.IGNORE_CASE)
    private val attendingRegex = Regex("^Attending: (.+)$", RegexOption.IGNORE_CASE)
    private val residentRegex = Regex("^Resident: (.+)$", RegexOption.IGNORE_CASE)
    private val writeOnRegex = Regex("^Write on (.+)$", RegexOption.IGNORE_CASE)
    private val writeFormRegex = Regex("^Write (.+) Form$", RegexOption.IGNORE_CASE)
    private val saveNextRegex = Regex("^Save & Next \\((\\d+)\\) →$", RegexOption.IGNORE_CASE)
    private val dischargeRoomRegex = Regex("^Discharge Room (\\d+)\\?$", RegexOption.IGNORE_CASE)
    private val focusedRoomRegex = Regex("^Focused on Room (\\d+)$", RegexOption.IGNORE_CASE)
    private val analyzingRegex = Regex("^Analyzing with (.+?)\\.\\.\\. \\((\\d+)s\\)$")
    private val readingPagesRegex = Regex("^Reading (\\d+) handwritten sheet page\\(s\\).*$")
    private val pagesReadyRegex = Regex("^(\\d+) page\\(s\\) ready for precision OCR:$")
    private val analyzeSheetsRegex = Regex("^Analyze (\\d+) Sheet\\(s\\) with High-Precision AI$")
    private val pageItemRegex = Regex("^Page (\\d+) \\((.+)\\)$")
    private val outgoingSbarRegex = Regex("^Outgoing SBAR Handover \\((\\d+) Rooms\\)$")
    private val floorTitleEmptyRegex = Regex("^(.+) is Empty$")
    private val floorNoPatientsRegex = Regex("^No Patients on (.+)$")
    private val floorAllClearRegex = Regex("^All Clear on (.+)$")
    private val floorOccupiedRegex = Regex("^(\\d+) occupied • (\\d+) crit$")
    private val lastVitalsRegex = Regex("^Last: (.+)$")
    private val minRegex = Regex("^(\\d+) ?min$", RegexOption.IGNORE_CASE)
    private val statusDropdownRegex = Regex("^(.+) ▾$")
    private val notifyDrSuffixRegex = Regex("^(.+) — Notify Dr$")
    private val addToRegex = Regex("^Add to (.+)$", RegexOption.IGNORE_CASE)
    private val newCatRegex = Regex("^New (.+)$")
    private val addCatRegex = Regex("^Add (.+)$")
    private val admitFloorRegex = Regex("^Admit Patient — (.+)$")
    private val reminderRoomRegex = Regex("^Reminder — Room (\\d+)$")
    private val switchingFastRegex = Regex("^Switching to fast (.+)\\.\\.\\.$")
    private val primarySlowRegex = Regex("^Primary model was slow — retrying quickly with (.+)\\.\\.\\.$")
    private val floorNumRegex = Regex("^Floor (\\d+)$", RegexOption.IGNORE_CASE)
    private val readingsCountRegex = Regex("^(\\d+) readings$")
    private val roundDocRegex = Regex("^Round: (.+)$")

    private fun translateAtom(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return raw

        // 1. Exact dictionary hit (fast O(1) HashMap lookup)
        ArabicDictionary.map[trimmed.lowercase()]?.let { return it }

        // 2. Dynamic / interpolated clinical patterns
        notifyDrSuffixRegex.matchEntire(trimmed)?.let { m ->
            return "${m.groupValues[1]} — بلّغ الدكتور"
        }
        statusDropdownRegex.matchEntire(trimmed)?.let { m ->
            return "${translateAtom(m.groupValues[1])} ▾"
        }
        outgoingSbarRegex.matchEntire(trimmed)?.let { return "تسليم الشيفت SBAR (${it.groupValues[1]} غرفة)" }
        countParenRegex.matchEntire(trimmed)?.let { m ->
            val base = m.groupValues[1]
            val num = m.groupValues[2]
            val trBase = ArabicDictionary.map[base.lowercase()]
            if (trBase != null) return "$trBase ($num)"
        }
        val parenIdx = trimmed.indexOf(" (")
        if (parenIdx > 0 && trimmed.endsWith(")")) {
            val base = trimmed.substring(0, parenIdx)
            val inside = trimmed.substring(parenIdx + 2, trimmed.length - 1)
            val trBase = ArabicDictionary.map[base.lowercase()]
            if (trBase != null) return "$trBase ($inside)"
        }
        roomOnlyRegex.matchEntire(trimmed)?.let { return "غرفة ${it.groupValues[1]}" }
        roomDashRegex.matchEntire(trimmed)?.let {
            return "غرفة ${it.groupValues[1]} — ${translateAtom(it.groupValues[2])}"
        }
        roomsSlashRegex.matchEntire(trimmed)?.let {
            return "${it.groupValues[1]}/${it.groupValues[2]} غرفة"
        }
        roomsCountRegex.matchEntire(trimmed)?.let {
            val range = it.groupValues[2]
            return if (range.isNotBlank()) "${it.groupValues[1]} غرفة ($range)" else "${it.groupValues[1]} غرفة"
        }
        paperCountRegex.matchEntire(trimmed)?.let { return "${it.groupValues[1]} ورق" }
        paperPendingRegex.matchEntire(trimmed)?.let { return "${it.groupValues[1]} ورق لم يُكتب" }
        checkedIntervalRegex.matchEntire(trimmed)?.let { m ->
            val hrs = m.groupValues[3].toIntOrNull() ?: 4
            val hrsText = when (hrs) {
                1 -> "آخر ساعة"
                2 -> "آخر ساعتين"
                in 3..10 -> "آخر $hrs ساعات"
                else -> "آخر $hrs ساعة"
            }
            return "اتقاس ${m.groupValues[1]}/${m.groupValues[2]} ($hrsText)"
        }
        dueTimeRegex.matchEntire(trimmed)?.let { return "الميعاد ${it.groupValues[1]}" }
        signUnderRegex.matchEntire(trimmed)?.let { return "التوقيع باسم النائب: ${it.groupValues[1]}" }
        allergyRegex.matchEntire(trimmed)?.let { return "حساسية: ${it.groupValues[1]}" }
        bloodRegex.matchEntire(trimmed)?.let { return "فصيلة: ${it.groupValues[1]}" }
        consultantRegex.matchEntire(trimmed)?.let { return "الاستشاري: ${translateAtom(it.groupValues[1])}" }
        resultRegex.matchEntire(trimmed)?.let { return "النتيجة: ${it.groupValues[1]}" }
        attendingRegex.matchEntire(trimmed)?.let { return "المعالج: ${translateAtom(it.groupValues[1])}" }
        residentRegex.matchEntire(trimmed)?.let { return "النائب: ${it.groupValues[1]}" }
        writeOnRegex.matchEntire(trimmed)?.let { return "اكتب في ${translateAtom(it.groupValues[1])}" }
        writeFormRegex.matchEntire(trimmed)?.let { return "اكتب استمارة ${translateAtom(it.groupValues[1])}" }
        saveNextRegex.matchEntire(trimmed)?.let { return "حفظ والتالي (${it.groupValues[1]}) ←" }
        dischargeRoomRegex.matchEntire(trimmed)?.let { return "خروج غرفة ${it.groupValues[1]}؟" }
        focusedRoomRegex.matchEntire(trimmed)?.let { return "مخصص لغرفة ${it.groupValues[1]}" }
        analyzingRegex.matchEntire(trimmed)?.let {
            return "جاري التحليل بـ ${it.groupValues[1]}... (${it.groupValues[2]}ث)"
        }
        readingPagesRegex.matchEntire(trimmed)?.let {
            return "جاري قراءة ${it.groupValues[1]} صفحة بخط اليد بدقة..."
        }
        pagesReadyRegex.matchEntire(trimmed)?.let {
            return "${it.groupValues[1]} صفحة جاهزة للقراءة الذكية:"
        }
        analyzeSheetsRegex.matchEntire(trimmed)?.let {
            return "تحليل ${it.groupValues[1]} صفحة بالذكاء الاصطناعي"
        }
        pageItemRegex.matchEntire(trimmed)?.let { return "صفحة ${it.groupValues[1]} (${it.groupValues[2]})" }
        outgoingSbarRegex.matchEntire(trimmed)?.let { return "تسليم الشيفت SBAR (${it.groupValues[1]} غرفة)" }
        floorTitleEmptyRegex.matchEntire(trimmed)?.let { return "${translateAtom(it.groupValues[1])} فاضي" }
        floorNoPatientsRegex.matchEntire(trimmed)?.let { return "لا يوجد مرضى في ${translateAtom(it.groupValues[1])}" }
        floorAllClearRegex.matchEntire(trimmed)?.let { return "كله تمام في ${translateAtom(it.groupValues[1])}" }
        floorOccupiedRegex.matchEntire(trimmed)?.let {
            return "${it.groupValues[1]} مشغول • ${it.groupValues[2]} حرج"
        }
        lastVitalsRegex.matchEntire(trimmed)?.let { return "آخر قياس: ${it.groupValues[1]}" }
        minRegex.matchEntire(trimmed)?.let { return "${it.groupValues[1]} د" }
        addToRegex.matchEntire(trimmed)?.let { return "إضافة إلى ${translateAtom(it.groupValues[1])}" }
        newCatRegex.matchEntire(trimmed)?.let {
            val base = ArabicDictionary.map[it.groupValues[1].lowercase()]
            if (base != null) return "$base جديد"
        }
        addCatRegex.matchEntire(trimmed)?.let {
            val base = ArabicDictionary.map[it.groupValues[1].lowercase()]
            if (base != null) return "إضافة $base"
        }
        admitFloorRegex.matchEntire(trimmed)?.let { return "دخول مريض — ${translateAtom(it.groupValues[1])}" }
        reminderRoomRegex.matchEntire(trimmed)?.let { return "تذكير — غرفة ${it.groupValues[1]}" }
        switchingFastRegex.matchEntire(trimmed)?.let { return "جاري التحويل السريع إلى ${it.groupValues[1]}..." }
        primarySlowRegex.matchEntire(trimmed)?.let {
            return "الموديل الأول كان بطيء — جاري الإعادة السريعة بـ ${it.groupValues[1]}..."
        }
        floorNumRegex.matchEntire(trimmed)?.let { return "الدور ${it.groupValues[1]}" }
        readingsCountRegex.matchEntire(trimmed)?.let { return "${it.groupValues[1]} قراءة" }
        roundDocRegex.matchEntire(trimmed)?.let { return "مرور: ${it.groupValues[1]}" }

        return raw
    }

    /** Shorthand alias for [tr] used by Select Menus, Sliders & Dialogs. */
    fun t(s: String): String = tr(s)

    /** Translates a UI string; also handles "A • B • C" composites cleanly. Unknown clinical text stays intact. */
    fun tr(s: String): String {
        if (!isArabic || s.isEmpty()) return s
        val hit = translateAtom(s)
        if (hit != s) return hit
        if (" • " in s) {
            return s.split(" • ").joinToString(" • ") { translateAtom(it) }
        }
        return s
    }
}

/**
 * Drop-in replacement for Material 3 Text:
 * - Translates UI labels cleanly to Arabic when Arabic mode is enabled (remembered for 120 Hz zero-jank scrolling).
 * - Preserves English medical terminology, drug names, and mixed Arabic/English BiDi direction (via WardTypography).
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    val arabic = L10n.isArabic
    val display = remember(text, arabic) { L10n.tr(text) }
    M3Text(
        text = display,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    M3Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style
    )
}
