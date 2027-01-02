package com.andalushospital.warddoctor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean Material 3 Expressive Select Menu (`ExposedDropdownMenuBox`) with >= 48dp touch targets,
 * tonal checkmark highlight on the selected item, optional subtitles, and zero clutter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ClinicalSelectDropdown(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    optionLabel: (T) -> String,
    modifier: Modifier = Modifier,
    optionSubtitle: ((T) -> String?)? = null,
    placeholder: String = ""
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val displayText = optionLabel(selected).ifBlank { placeholder }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            options.forEach { item ->
                val isSelected = item == selected
                val sub = optionSubtitle?.invoke(item)
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = optionLabel(item),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                            else Color.Transparent
                        ),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = false
                        onSelect(item)
                    }
                )
            }
        }
    }
}

/**
 * Specialty Select Menu that smoothly reveals a custom specialty input when [Specialty.OTHER] is selected.
 */
@Composable
fun ClinicalSpecialtySelectField(
    specialty: Specialty,
    customSpecialtyLabel: String,
    onSpecialtyChange: (Specialty) -> Unit,
    onCustomLabelChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = if (L10n.isArabic) "التخصص" else "Specialty"
) {
    val ar = L10n.isArabic
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClinicalSelectDropdown(
            label = label,
            options = Specialty.entries,
            selected = specialty,
            onSelect = onSpecialtyChange,
            optionLabel = { L10n.t(it.label) },
            optionSubtitle = { if (ar) it.label else null },
            modifier = Modifier.fillMaxWidth()
        )
        AnimatedVisibility(visible = specialty == Specialty.OTHER) {
            OutlinedTextField(
                value = customSpecialtyLabel,
                onValueChange = onCustomLabelChange,
                label = { Text(if (ar) "اكتب اسم التخصص المخصص" else "Custom Specialty Name") },
                placeholder = { Text(if (ar) "مثال: أوعية دموية، مخ وأعصاب..." else "e.g., Vascular, Neurosurgery...") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Hybrid Select Menu + Free-Text Editor for Attending Consultant or Resident Doctor.
 *
 * Designed specifically for Al-Andalus Ward workflows:
 * - Lets the doctor pick from the Hospital Doctors Roster (with Today's On-Call doctor for the patient's
 *   specialty pinned at the top!) OR freely edit/type any name.
 * - For Residents, automatically surfaces 1-tap choice chips comparing:
 *   1) Today's On-Call Resident from the scanned On-Call Schedule (`جدول النواب`)
 *   2) The Resident signed at the bottom of the handover paper (`الممضي في الورقة`), if different
 *   — and displays a green `"✓ مطابق لنائب اليوم"` badge when both refer to the same resident!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClinicalDoctorSelectField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    doctors: List<DoctorEntity>,
    role: DoctorRole,
    specialty: Specialty? = null,
    customSpecialtyLabel: String = "",
    diagnosis: String = "",
    paperSignedResidentName: String? = null,
    onSelectDoctorWithPhone: ((name: String, phone: String) -> Unit)? = null,
    placeholder: String = "",
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    // Find today's exact responsible on-call doctor using Al-Andalus Hospital protocol!
    // (For Internal Medicine / Oncology -> picks `طبيب الطوارئ`, NEVER mistakenly picking `عناية الباطنة`!)
    val todayOnCallForSpecialty = remember(doctors, role, specialty, customSpecialtyLabel, diagnosis) {
        if (specialty == null && customSpecialtyLabel.isBlank()) null
        else if (role == DoctorRole.RESIDENT) {
            com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
                doctors = doctors,
                specialty = specialty ?: Specialty.INTERNAL_MEDICINE,
                customSpecialtyLabel = customSpecialtyLabel,
                diagnosis = diagnosis
            )
        } else {
            doctors.firstOrNull { d ->
                d.role == role && d.isOnDutyToday && (
                    if (customSpecialtyLabel.isNotBlank()) d.displaySpecialty.equals(customSpecialtyLabel, ignoreCase = true)
                    else d.specialty == specialty
                    )
            }
        }
    }

    // Sort roster: today's responsible on-call doctor first, then other on-duty doctors, then same specialty
    val orderedDoctors = remember(doctors, role, specialty, customSpecialtyLabel, todayOnCallForSpecialty) {
        doctors
            .filter { it.role == role }
            .sortedWith(
                compareByDescending<DoctorEntity> { it.id == todayOnCallForSpecialty?.id }
                    .thenByDescending {
                        it.isOnDutyToday && (
                            if (customSpecialtyLabel.isNotBlank()) it.displaySpecialty.equals(customSpecialtyLabel, true)
                            else specialty != null && it.specialty == specialty
                            )
                    }
                    .thenByDescending { it.isOnDutyToday }
                    .thenByDescending { specialty != null && it.specialty == specialty }
                    .thenBy { it.name.lowercase() }
            )
    }

    fun normalizeDoctorName(raw: String): String =
        raw.trim()
            .removePrefix("أ.د/").removePrefix("أ.د.").removePrefix("د/").removePrefix("د.")
            .removePrefix("Dr.").removePrefix("Dr ").removePrefix("Prof.").removePrefix("Prof ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()

    fun namesLikelySame(a: String, b: String): Boolean {
        val na = normalizeDoctorName(a)
        val nb = normalizeDoctorName(b)
        if (na.isBlank() || nb.isBlank()) return false
        return na == nb || na.contains(nb) || nb.contains(na)
    }

    val cleanPaperRes = paperSignedResidentName?.trim().orEmpty()
    val currentMatchesToday = todayOnCallForSpecialty != null && namesLikelySame(value, todayOnCallForSpecialty.name)
    val paperMatchesToday = todayOnCallForSpecialty != null && cleanPaperRes.isNotBlank() &&
        namesLikelySame(cleanPaperRes, todayOnCallForSpecialty.name)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder) }) else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (value.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onValueChange("")
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = if (ar) "مسح" else "Clear",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (orderedDoctors.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    menuExpanded = !menuExpanded
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDropDown,
                                    contentDescription = if (ar) "اختيار من جدول الأطباء" else "Select from roster",
                                    modifier = Modifier.rotate(if (menuExpanded) 180f else 0f)
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .heightIn(max = 320.dp)
            ) {
                orderedDoctors.forEach { doc ->
                    val isSelected = namesLikelySame(value, doc.name)
                    val isTodayMatch = doc.id == todayOnCallForSpecialty?.id
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected || isTodayMatch) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isTodayMatch) {
                                        ClinicalPill(
                                            text = if (ar) "نبطشي اليوم" else "On-Call Today",
                                            containerColor = ClinicalPalette.stableBg,
                                            contentColor = ClinicalPalette.stableFg
                                        )
                                    } else if (doc.isOnDutyToday) {
                                        ClinicalPill(
                                            text = if (ar) "اليوم" else "Today",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                val sub = buildList {
                                    add(L10n.t(doc.displaySpecialty))
                                    if (doc.phone.isNotBlank()) add(doc.phone)
                                }.joinToString(" • ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        trailingIcon = if (isSelected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                else Color.Transparent
                            ),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            menuExpanded = false
                            if (onSelectDoctorWithPhone != null) {
                                onSelectDoctorWithPhone(doc.name, doc.phone)
                            } else {
                                onValueChange(doc.name)
                            }
                        }
                    )
                }
            }
        }

        // Smart 1-Tap Choice Chips for Resident: Today's On-Call Resident vs Paper Signature!
        if (role == DoctorRole.RESIDENT && (todayOnCallForSpecialty != null || cleanPaperRes.isNotBlank())) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (todayOnCallForSpecialty != null) {
                    val specShort = L10n.t(todayOnCallForSpecialty.displaySpecialty)
                    FilterChip(
                        selected = currentMatchesToday,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (onSelectDoctorWithPhone != null) {
                                onSelectDoctorWithPhone(todayOnCallForSpecialty.name, todayOnCallForSpecialty.phone)
                            } else {
                                onValueChange(todayOnCallForSpecialty.name)
                            }
                        },
                        leadingIcon = if (currentMatchesToday) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = if (ar) {
                                    if (paperMatchesToday) "✓ نائب اليوم ($specShort): ${todayOnCallForSpecialty.name}"
                                    else "نائب $specShort اليوم: ${todayOnCallForSpecialty.name}"
                                } else {
                                    if (paperMatchesToday) "✓ Today's On-Call: ${todayOnCallForSpecialty.name}"
                                    else "Today's $specShort Res: ${todayOnCallForSpecialty.name}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }

                if (cleanPaperRes.isNotBlank() && !paperMatchesToday) {
                    val currentMatchesPaper = namesLikelySame(value, cleanPaperRes)
                    FilterChip(
                        selected = currentMatchesPaper,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val matchedPhone = doctors.firstOrNull { namesLikelySame(it.name, cleanPaperRes) }?.phone.orEmpty()
                            if (onSelectDoctorWithPhone != null) {
                                onSelectDoctorWithPhone(cleanPaperRes, matchedPhone)
                            } else {
                                onValueChange(cleanPaperRes)
                            }
                        },
                        leadingIcon = if (currentMatchesPaper) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = if (ar) "الممضي بالورقة: $cleanPaperRes" else "Signed on Sheet: $cleanPaperRes",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * Tactile Clinical Integer Slider with live colored value badge + 1-tap keyboard edit mode.
 * Ideal for Age, Vitals (BP, Pulse, SpO2, RR, O2 L/min), Due Timers, Vitals Round Interval, and Red-Flag Thresholds.
 */
@Composable
fun ClinicalIntSliderField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    unit: String = "",
    valueBadgeText: ((Int) -> String)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    allowDirectInput: Boolean = true,
    showClearButton: Boolean = false,
    onClear: (() -> Unit)? = null,
    isUnset: Boolean = false
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current
    var showDirectField by remember { mutableStateOf(false) }
    var textDraft by remember(value, isUnset) { mutableStateOf(if (isUnset) "" else value.toString()) }

    val clamped = value.coerceIn(range.first, range.last)
    val safeStep = step.coerceAtLeast(1)
    val totalSteps = ((range.last - range.first) / safeStep).coerceAtLeast(1)
    val sliderSteps = if (totalSteps in 2..60) totalSteps - 1 else 0
    val displayValue = if (isUnset) {
        if (ar) "غير محدد" else "Not set"
    } else {
        valueBadgeText?.invoke(value) ?: if (unit.isNotBlank()) "$value $unit" else "$value"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (isUnset) MaterialTheme.colorScheme.surfaceContainerHigh else accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        onClick = { if (allowDirectInput) showDirectField = !showDirectField }
                    ) {
                        Text(
                            text = displayValue,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isUnset) MaterialTheme.colorScheme.onSurfaceVariant else accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (allowDirectInput) {
                        IconButton(
                            onClick = { showDirectField = !showDirectField },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (showDirectField) Icons.Rounded.Tune else Icons.Rounded.Keyboard,
                                contentDescription = if (ar) "إدخال رقمي" else "Direct input",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (showClearButton && !isUnset && onClear != null) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (ar) "مسح" else "Clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (showDirectField) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        textDraft = digits
                        digits.toIntOrNull()?.let { parsed ->
                            onValueChange(parsed.coerceIn(0, maxOf(range.last, 500)))
                        }
                    },
                    label = { Text(label) },
                    suffix = if (unit.isNotBlank()) ({ Text(unit) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)
                )
            } else {
                Slider(
                    value = clamped.toFloat(),
                    onValueChange = { rawFloat ->
                        val snapped = (range.first + (((rawFloat - range.first) / safeStep).roundToInt() * safeStep))
                            .coerceIn(range.first, range.last)
                        if (snapped != value || isUnset) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(snapped)
                        }
                    },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    steps = sliderSteps,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = accentColor.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (unit.isNotBlank()) "${range.first} $unit" else "${range.first}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (unit.isNotBlank()) "${range.last} $unit" else "${range.last}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Tactile Clinical Float Slider (e.g., Temperature 35.0–41.5 °C in 0.1° steps) with live badge + tap-to-type toggle.
 */
@Composable
fun ClinicalFloatSliderField(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    minValue: Float,
    maxValue: Float,
    modifier: Modifier = Modifier,
    step: Float = 0.1f,
    unit: String = "°C",
    accentColor: Color = MaterialTheme.colorScheme.primary,
    allowDirectInput: Boolean = true,
    isUnset: Boolean = false
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current
    var showDirectField by remember { mutableStateOf(false) }
    var textDraft by remember(value, isUnset) {
        mutableStateOf(if (isUnset) "" else String.format(Locale.US, "%.1f", value))
    }

    val clamped = value.coerceIn(minValue, maxValue)
    val displayValue = if (isUnset) {
        if (ar) "غير محدد" else "Not set"
    } else {
        "${String.format(Locale.US, "%.1f", value)}$unit"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (isUnset) MaterialTheme.colorScheme.surfaceContainerHigh else accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        onClick = { if (allowDirectInput) showDirectField = !showDirectField }
                    ) {
                        Text(
                            text = displayValue,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isUnset) MaterialTheme.colorScheme.onSurfaceVariant else accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (allowDirectInput) {
                        IconButton(
                            onClick = { showDirectField = !showDirectField },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (showDirectField) Icons.Rounded.Tune else Icons.Rounded.Keyboard,
                                contentDescription = if (ar) "إدخال رقمي" else "Direct input",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (showDirectField) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }.take(5)
                        textDraft = cleaned
                        cleaned.toFloatOrNull()?.let { parsed ->
                            onValueChange(parsed.coerceIn(30f, 45f))
                        }
                    },
                    label = { Text(label) },
                    suffix = { Text(unit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)
                )
            } else {
                Slider(
                    value = clamped,
                    onValueChange = { rawFloat ->
                        val snapped = (minValue + (((rawFloat - minValue) / step).roundToInt() * step))
                            .coerceIn(minValue, maxValue)
                        val rounded = (snapped * 10f).roundToInt() / 10f
                        if (rounded != value || isUnset) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(rounded)
                        }
                    },
                    valueRange = minValue..maxValue,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = accentColor.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${String.format(Locale.US, "%.1f", minValue)}$unit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.US, "%.1f", maxValue)}$unit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Color-coded 0–10 Pain Score Slider (Emerald 0-3, Amber 4-6, Crimson 7-10) with clinical severity label.
 */
@Composable
fun ClinicalPainSlider(
    painScore: Int,
    onPainScoreChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val color = when {
        painScore >= 7 -> ClinicalPalette.criticalFg
        painScore >= 4 -> ClinicalPalette.watchFg
        else -> ClinicalPalette.stableFg
    }
    val severity = when {
        painScore == 0 -> if (ar) "بدون ألم" else "No Pain"
        painScore <= 3 -> if (ar) "خفيف" else "Mild"
        painScore <= 6 -> if (ar) "متوسط" else "Moderate"
        else -> if (ar) "شديد" else "Severe"
    }
    ClinicalIntSliderField(
        label = if (ar) "درجة الألم (Pain Score)" else "Pain Score (0–10)",
        value = painScore.coerceIn(0, 10),
        onValueChange = onPainScoreChange,
        range = 0..10,
        step = 1,
        valueBadgeText = { "$it / 10 • $severity" },
        accentColor = color,
        allowDirectInput = false,
        modifier = modifier
    )
}
