package com.andalushospital.warddoctor.ui.components

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.domain.ObstetricCalculator
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Opens Android's native Calendar DatePicker bounded to valid LMP dates (past ~46 weeks up to today)
 * and formats the chosen date cleanly as DD/MM/YYYY for instant GA & EDD calculation.
 */
fun openLmpDatePicker(
    context: Context,
    currentInput: String,
    onDatePicked: (String) -> Unit
) {
    val today = LocalDate.now()
    val initial = ObstetricCalculator.parseDate(currentInput) ?: today.minusWeeks(28)
    val dialog = DatePickerDialog(
        context,
        { _, year, monthZeroBased, dayOfMonth ->
            onDatePicked(String.format(Locale.US, "%02d/%02d/%04d", dayOfMonth, monthZeroBased + 1, year))
        },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    )
    val zone = ZoneId.systemDefault()
    dialog.datePicker.maxDate = today.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
    dialog.datePicker.minDate = today.minusDays(330).atStartOfDay(zone).toInstant().toEpochMilli()
    dialog.show()
}

data class ObGynDraftState(
    val bloodGroupRh: String = "",
    val lmpInput: String = "",
    val gravida: Int = 0,
    val nvdCount: Int = 0,
    val csCount: Int = 0,
    val abortionCount: Int = 0,
    val liquorLeak: Boolean = false,
    val vaginalBleeding: Boolean = false,
    val abdominalPain: Boolean = false,
    val fetalMovement: String = "",
    val obNotes: String = ""
) {
    val formattedFormula: String
        get() = ObstetricCalculator.formatObstetricFormula(gravida, nvdCount, csCount, abortionCount)
}

/**
 * Reusable Material 3 Expressive OB/GYN Clinical Clerking & Calculator Card:
 * - Blood Group & Rh (1-tap chips with high-visibility Rh Negative Anti-D alert)
 * - LMP (أول يوم في آخر دورة) -> Auto-calculated Gestational Age (GA) & EDD (Naegele's Rule)
 * - Structured Obstetric History: Gravida, NVD (طبيعي), C/S (قيصري), Abortion (إجهاض)
 * - 1-Tap Red-Flag OB Questions: Liquor Leak (ميه نزلت), PV Bleeding (دم نزل),
 *   Abdominal Pain/Labor (وجع بطن), Fetal Movement (حركة الجنين: Good / Reduced / Absent)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObGynClerkingCard(
    state: ObGynDraftState,
    onStateChange: (ObGynDraftState) -> Unit,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false
) {
    val context = LocalContext.current
    val isRhNeg = ObstetricCalculator.isRhNegative(state.bloodGroupRh)
    val obCalc = remember(state.lmpInput) { ObstetricCalculator.calculate(state.lmpInput) }
    val formula = state.formattedFormula

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isRhNeg) ClinicalPalette.criticalSurface else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = if (isRhNeg) BorderStroke(1.2.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.6f)) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compactMode) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.Bloodtype,
                        contentDescription = null,
                        tint = if (isRhNeg) ClinicalPalette.criticalAccent else ClinicalPalette.postIcuFg,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "OB / GYN — Rh, GA/EDD & History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (formula.isNotBlank()) {
                    ClinicalPill(
                        text = formula,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // 1. BLOOD GROUP & Rh FACTOR (CRITICAL!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Blood Group & Rh Factor (مهم جداً)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("O-", "A-", "B-", "AB-", "O+", "A+", "B+", "AB+").forEach { grp ->
                        val neg = grp.endsWith("-")
                        val sel = state.bloodGroupRh.equals(grp, ignoreCase = true)
                        FilterChip(
                            selected = sel,
                            onClick = {
                                onStateChange(state.copy(bloodGroupRh = if (sel) "" else grp))
                            },
                            shape = CircleShape,
                            colors = if (neg) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ClinicalPalette.allergyBg,
                                    selectedLabelColor = ClinicalPalette.allergyFg,
                                    containerColor = ClinicalPalette.bloodBg.copy(alpha = 0.55f),
                                    labelColor = ClinicalPalette.bloodFg
                                )
                            } else FilterChipDefaults.filterChipColors(),
                            label = {
                                Text(
                                    if (neg) "$grp (Rh-)" else grp,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (sel || neg) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
                if (isRhNeg) {
                    Surface(
                        color = ClinicalPalette.allergyBg,
                        contentColor = ClinicalPalette.allergyFg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                "Rh NEGATIVE (${state.bloodGroupRh}) — Check Anti-D (300 mcg IM) & Baby Blood Group!",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. LMP -> LIVE GESTATIONAL AGE (GA) & EDD (WITH CALENDAR PICKER)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.lmpInput,
                    onValueChange = { onStateChange(state.copy(lmpInput = it)) },
                    label = { Text("LMP — أول يوم في آخر دورة (DD/MM/YYYY)") },
                    placeholder = { Text("e.g. 15/04/2026 or 2026-04-15") },
                    trailingIcon = {
                        IconButton(onClick = {
                            openLmpDatePicker(context, state.lmpInput) { picked ->
                                onStateChange(state.copy(lmpInput = picked))
                            }
                        }) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick from Calendar",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (obCalc != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Gestational Age (GA)", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${obCalc.weeks}w + ${obCalc.days}d",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(obCalc.trimesterAndTermLabel, style = MaterialTheme.typography.labelSmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("EDD (Naegele)", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    obCalc.eddFormatted,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text("LMP: ${obCalc.lmpFormatted}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 3. GRAVIDA / NVD / C-SECTION / ABORTION COUNTERS
            val arOb = L10n.isArabic
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (arOb) "التاريخ التوليدي (الحمل • طبيعي • قيصري • إجهاض)"
                    else "Obstetric History (Gravida • NVD • C/S • Abort)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ObCounterPill("Gravida", "الحمل", state.gravida, { v -> onStateChange(state.copy(gravida = v)) }, Modifier.weight(1f))
                    ObCounterPill("NVD", "طبيعي", state.nvdCount, { v -> onStateChange(state.copy(nvdCount = v)) }, Modifier.weight(1f))
                    ObCounterPill("C/S", "قيصري", state.csCount, { v -> onStateChange(state.copy(csCount = v)) }, Modifier.weight(1f))
                    ObCounterPill("Abort", "إجهاض", state.abortionCount, { v -> onStateChange(state.copy(abortionCount = v)) }, Modifier.weight(1f))
                }
            }

            // 4. OB RED-FLAG SYMPTOMS (ميه نزلت / دم نزل / وجع بطن)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (arOb) "أعراض الحمل المهمة" else "Current OB Symptoms",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.liquorLeak,
                        onClick = { onStateChange(state.copy(liquorLeak = !state.liquorLeak)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ClinicalPalette.inOrBg,
                            selectedLabelColor = ClinicalPalette.inOrFg
                        ),
                        label = { Text(if (state.liquorLeak) "Liquor Leak (ميه نزلت) ✓" else "Liquor Leak / ميه") }
                    )
                    FilterChip(
                        selected = state.vaginalBleeding,
                        onClick = { onStateChange(state.copy(vaginalBleeding = !state.vaginalBleeding)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ClinicalPalette.criticalBg,
                            selectedLabelColor = ClinicalPalette.criticalFg
                        ),
                        label = { Text(if (state.vaginalBleeding) "PV Bleeding (دم نزل) ✓" else "PV Bleeding / دم") }
                    )
                    FilterChip(
                        selected = state.abdominalPain,
                        onClick = { onStateChange(state.copy(abdominalPain = !state.abdominalPain)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ClinicalPalette.watchBg,
                            selectedLabelColor = ClinicalPalette.watchFg
                        ),
                        label = { Text(if (state.abdominalPain) "Abd Pain / Labor (وجع) ✓" else "Abd Pain / وجع بطن") }
                    )
                }
            }

            // 5. FETAL MOVEMENT (حركة الجنين)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Fetal Movement (حاسة بحركة الجنين؟)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val fmOptions = listOf("Good", "Reduced", "Absent")
                val fmLabels = listOf("Good (جيدة)", "Reduced ⚠️", "Absent 🚨")
                val fmIdx = fmOptions.indexOfFirst { it.equals(state.fetalMovement, ignoreCase = true) }
                ExpressiveConnectedToggleRow(
                    labels = fmLabels,
                    selectedIndex = fmIdx,
                    onSelect = { idx ->
                        val chosen = fmOptions[idx]
                        onStateChange(
                            state.copy(
                                fetalMovement = if (state.fetalMovement.equals(chosen, true)) "" else chosen
                            )
                        )
                    }
                )
            }

            if (!compactMode) {
                OutlinedTextField(
                    value = state.obNotes,
                    onValueChange = { onStateChange(state.copy(obNotes = it)) },
                    label = { Text("OB Notes (FHS / Cervix / Anti-D / US)") },
                    shape = RoundedCornerShape(16.dp),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ObCounterPill(
    title: String,
    arabicSub: String,
    count: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(arabicSub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = { onChange((count - 1).coerceAtLeast(0)) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.padding(4.dp))
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    onClick = { onChange((count + 1).coerceAtMost(20)) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase", modifier = Modifier.padding(4.dp))
                }
            }
        }
    }
}
