package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.openLmpDatePicker
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlin.math.roundToInt

/**
 * 100% Offline Bedside Ward Doctor Clinical Calculators & 3 AM Quick Reference:
 * 1) OB/GYN Gestational Age (GA) & EDD with native Calendar Picker
 * 2) IV Drip & Infusion Rate (mL/hr, Macro 20 gtt/min, Micro 60 gtt/min, Blood 15 gtt/min)
 * 3) MAP, Corrected Calcium, Corrected Sodium (DKA/Hyperglycemia), & Anion Gap
 * 4) Renal CrCl (Cockcroft-Gault) with dosing safety cues
 * 5) Ward Emergency & Transfusion Quick Reference
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardCalculatorsSheet(
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val ar = L10n.isArabic

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Ward Doctor Tools",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "100% offline bedside calculators & clinical reference",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            ExpressiveConnectedToggleRow(
                labels = if (ar) listOf("حمل", "محاليل", "معامل", "كلى", "دليل")
                else listOf("OB/EDD", "IV Drip", "Labs", "CrCl", "Guide"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> ObGynCalculatorSection()
                    1 -> IvDripCalculatorSection()
                    2 -> LabsAndMapCalculatorSection()
                    3 -> CrClCalculatorSection()
                    4 -> WardQuickGuideSection()
                }
            }
        }
    }
}

@Composable
private fun ObGynCalculatorSection() {
    val context = LocalContext.current
    val ar = L10n.isArabic
    var lmpInput by remember { mutableStateOf(com.andalushospital.warddoctor.domain.ObstetricCalculator.defaultLmpWeeksAgo(36, 3)) }
    val calc = remember(lmpInput) { com.andalushospital.warddoctor.domain.ObstetricCalculator.calculate(lmpInput) }

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "OB / GYN — Gestational Age (GA) & EDD",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (ar) "أدخل أول يوم في آخر دورة شهرية (LMP) لحساب عمر الحمل وموعد الولادة المتوقع بقاعدة Naegele (+280 يوم)."
                else "Enter First Day of Last Menstrual Period (LMP) — Naegele's Rule (+280 days).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = lmpInput,
                onValueChange = { lmpInput = it },
                label = { Text("LMP Date (DD/MM/YYYY or YYYY-MM-DD)") },
                placeholder = { Text("e.g. 15/04/2026 or 2026-04-15") },
                trailingIcon = {
                    IconButton(onClick = { openLmpDatePicker(context, lmpInput) { lmpInput = it } }) {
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
            FilledTonalButton(
                onClick = { openLmpDatePicker(context, lmpInput) { lmpInput = it } },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.height(0.dp).padding(horizontal = 4.dp))
                Text(
                    if (ar) "اختيار تاريخ آخر دورة من التقويم" else "Pick LMP Date from Calendar",
                    fontWeight = FontWeight.Bold
                )
            }
            if (calc != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Gestational Age (GA)", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (ar) "${calc.weeks} أسبوع + ${calc.days} يوم"
                                    else "${calc.weeks} Weeks + ${calc.days} Days",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            ClinicalPill(
                                text = calc.gaShortLabel,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Expected Date of Delivery (EDD)", style = MaterialTheme.typography.labelSmall)
                                Text(calc.eddFormatted, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                Text(calc.trimesterAndTermLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            } else {
                Text(
                    if (ar) "أدخل تاريخ LMP صحيح خلال آخر 46 أسبوع (مثال: 15/04/2026) أو اختره من التقويم."
                    else "Enter a valid LMP date within the last 46 weeks (e.g. 15/04/2026).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ClinicalPalette.watchFg
                )
            }
        }
    }

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = ClinicalPalette.bloodBg)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Rh-Negative Maternal Safety Reminder (Anti-D)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ClinicalPalette.bloodFg
            )
            Text(
                if (ar) "في كل حالة نساء وتوليد تأكد دائماً من فصيلة الدم و Rh: لو الأم سالبة (O-، A-، B-، AB-) لازم فحص فصيلة الطفل بعد الولادة و Indirect Coombs عند اللزوم، وإعطاء حقنة Anti-D (300 mcg IM) خلال 72 ساعة من الولادة أو الإجهاض أو النزيف."
                else "For every OB/GYN case: ALWAYS confirm Blood Group & Rh! If Mother is Rh Negative (O-, A-, B-, AB-): check Baby's blood group post-delivery, Indirect Coombs if indicated, and ensure Anti-D (300 mcg IM) is given within 72 hours post-delivery / abortion / bleeding / procedures.",
                style = MaterialTheme.typography.bodySmall,
                color = ClinicalPalette.bloodFg.copy(alpha = 0.92f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IvDripCalculatorSection() {
    var volumeMlText by remember { mutableStateOf("500") }
    var hoursText by remember { mutableStateOf("6") }

    val vol = volumeMlText.toDoubleOrNull() ?: 0.0
    val hrs = hoursText.toDoubleOrNull() ?: 0.0
    val mlPerHr = if (vol > 0 && hrs > 0) vol / hrs else 0.0
    val macroGttMin = if (mlPerHr > 0) (mlPerHr * 20.0) / 60.0 else 0.0
    val microGttMin = if (mlPerHr > 0) (mlPerHr * 60.0) / 60.0 else 0.0
    val bloodGttMin = if (mlPerHr > 0) (mlPerHr * 15.0) / 60.0 else 0.0

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("IV Fluid / Infusion Rate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("500 mL / 6h" to ("500" to "6"), "500 mL / 8h" to ("500" to "8"), "1000 mL / 8h" to ("1000" to "8"), "1000 mL / 12h" to ("1000" to "12"), "PRBC 350 / 3h" to ("350" to "3")).forEach { (label, pair) ->
                    FilterChip(
                        selected = volumeMlText == pair.first && hoursText == pair.second,
                        onClick = {
                            volumeMlText = pair.first
                            hoursText = pair.second
                        },
                        shape = CircleShape,
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = volumeMlText,
                    onValueChange = { volumeMlText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                    label = { Text("Volume (mL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                    label = { Text("Duration (Hours)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pump Rate", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (mlPerHr > 0) "${"%.1f".format(mlPerHr)} mL / hr" else "—",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CalcMiniResult("Macro (20)", "${macroGttMin.roundToInt()} gtt/m", Modifier.weight(1f))
                        CalcMiniResult("Micro (60)", "${microGttMin.roundToInt()} gtt/m", Modifier.weight(1f))
                        CalcMiniResult("Blood (15)", "${bloodGttMin.roundToInt()} gtt/m", Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LabsAndMapCalculatorSection() {
    // 1. MAP
    var sbpText by remember { mutableStateOf("120") }
    var dbpText by remember { mutableStateOf("80") }
    val sbp = sbpText.toDoubleOrNull()
    val dbp = dbpText.toDoubleOrNull()
    val mapVal = if (sbp != null && dbp != null) (sbp + 2.0 * dbp) / 3.0 else null

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mean Arterial Pressure (MAP)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (mapVal != null) {
                    val isLow = mapVal < 65.0
                    ClinicalPill(
                        text = "MAP ${mapVal.roundToInt()} mmHg",
                        containerColor = if (isLow) ClinicalPalette.criticalBg else ClinicalPalette.stableBg,
                        contentColor = if (isLow) ClinicalPalette.criticalFg else ClinicalPalette.stableFg
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sbpText,
                    onValueChange = { sbpText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("SBP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dbpText,
                    onValueChange = { dbpText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("DBP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // 2. Corrected Calcium
    var caText by remember { mutableStateOf("8.0") }
    var albText by remember { mutableStateOf("3.0") }
    val ca = caText.toDoubleOrNull()
    val alb = albText.toDoubleOrNull()
    val corrCa = if (ca != null && alb != null) ca + 0.8 * (4.0 - alb) else null

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Corrected Calcium", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (corrCa != null) {
                    val abnormal = corrCa < 8.5 || corrCa > 10.5
                    ClinicalPill(
                        text = "${"%.2f".format(corrCa)} mg/dL",
                        containerColor = if (abnormal) ClinicalPalette.watchBg else ClinicalPalette.stableBg,
                        contentColor = if (abnormal) ClinicalPalette.watchFg else ClinicalPalette.stableFg
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = caText,
                    onValueChange = { caText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                    label = { Text("Total Ca") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = albText,
                    onValueChange = { albText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                    label = { Text("Albumin (g/dL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // 3. Corrected Sodium & Anion Gap
    var naText by remember { mutableStateOf("132") }
    var rbsText by remember { mutableStateOf("350") }
    var clText by remember { mutableStateOf("100") }
    var hco3Text by remember { mutableStateOf("18") }
    val na = naText.toDoubleOrNull()
    val rbs = rbsText.toDoubleOrNull()
    val cl = clText.toDoubleOrNull()
    val hco3 = hco3Text.toDoubleOrNull()
    val corrNa = if (na != null && rbs != null) na + 1.6 * ((rbs - 100.0).coerceAtLeast(0.0) / 100.0) else null
    val ag = if (na != null && cl != null && hco3 != null) na - (cl + hco3) else null

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Corrected Na (Hyperglycemia) & Anion Gap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = naText,
                    onValueChange = { naText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                    label = { Text("Na+") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rbsText,
                    onValueChange = { rbsText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("RBS") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = clText,
                    onValueChange = { clText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                    label = { Text("Cl-") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hco3Text,
                    onValueChange = { hco3Text = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                    label = { Text("HCO3") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (corrNa != null) {
                    ClinicalPill(
                        text = "Corr Na: ${"%.1f".format(corrNa)} mEq/L",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (ag != null) {
                    val highAg = ag > 12.0
                    ClinicalPill(
                        text = "Anion Gap: ${"%.1f".format(ag)}",
                        containerColor = if (highAg) ClinicalPalette.criticalBg else ClinicalPalette.stableBg,
                        contentColor = if (highAg) ClinicalPalette.criticalFg else ClinicalPalette.stableFg
                    )
                }
            }
        }
    }
}

@Composable
private fun CrClCalculatorSection() {
    var ageText by remember { mutableStateOf("65") }
    var weightText by remember { mutableStateOf("75") }
    var creatText by remember { mutableStateOf("1.6") }
    var isFemale by remember { mutableStateOf(false) }

    val age = ageText.toDoubleOrNull()
    val wt = weightText.toDoubleOrNull()
    val cr = creatText.toDoubleOrNull()
    val crCl = if (age != null && wt != null && cr != null && cr > 0.0) {
        val base = ((140.0 - age) * wt) / (72.0 * cr)
        if (isFemale) base * 0.85 else base
    } else null

    Card(
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Cockcroft-Gault CrCl (Renal Drug Dosing)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            ExpressiveConnectedToggleRow(
                labels = listOf("Male", "Female (×0.85)"),
                selectedIndex = if (isFemale) 1 else 0,
                onSelect = { isFemale = (it == 1) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Age (yr)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                    label = { Text("Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = creatText,
                    onValueChange = { creatText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                    label = { Text("Creat (mg/dL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (crCl != null) {
                val (bg, fg, note) = when {
                    crCl < 30.0 -> Triple(
                        ClinicalPalette.criticalBg,
                        ClinicalPalette.criticalFg,
                        "Severe Renal Impairment — Adjust antibiotics & avoid/reduce Clexane (LMWH)!"
                    )
                    crCl < 60.0 -> Triple(
                        ClinicalPalette.watchBg,
                        ClinicalPalette.watchFg,
                        "Moderate Renal Impairment — Check renal dose for antibiotics & anticoagulants."
                    )
                    else -> Triple(
                        ClinicalPalette.stableBg,
                        ClinicalPalette.stableFg,
                        "Adequate renal clearance for standard adult dosing."
                    )
                }
                Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Estimated CrCl", style = MaterialTheme.typography.labelMedium)
                        Text("${crCl.roundToInt()} mL/min", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text(note, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun WardQuickGuideSection() {
    val guides = listOf(
        Triple(
            "Blood Transfusion Ward Protocol",
            "Verify patient ID, blood group, cross-match & expiry with nurse. Record baseline vitals -> start slow for first 15 min -> recheck vitals at 15 min, then hourly -> complete PRBC unit within 4 hours max. Stop immediately if fever, chills, urticaria, dyspnea, or hypotension & notify consultant.",
            ClinicalPalette.bloodBg to ClinicalPalette.bloodFg
        ),
        Triple(
            "Severe Hyperkalemia (K+ ≥ 6.0 / ECG changes)",
            "1) Immediate 12-lead ECG (peaked T, wide QRS). 2) Call Consultant/ICU. 3) Stabilize myocardium: Ca Gluconate 10% 10 mL IV slow over 3–5 min. 4) Shift K+: Regular Insulin 10U + D50W / D25W + Salbutamol neb. 5) Eliminate: Lasix / Kayexalate / Dialysis per senior order.",
            ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
        ),
        Triple(
            "Acute Hypoglycemia (RBS < 70 mg/dL)",
            "If conscious & able to swallow: oral fast sugar + recheck RBS in 15 min. If DCL / NPO / unable to swallow: Dextrose 25%–50% IV bolus per protocol -> recheck RBS in 15 min -> start maintenance dextrose & notify consultant.",
            ClinicalPalette.watchBg to ClinicalPalette.watchFg
        ),
        Triple(
            "Acute BP Spike (≥ 180/120 mmHg)",
            "Always assess for end-organ damage FIRST (chest pain, dyspnea, neuro deficit/GCS drop, visual changes, oliguria -> Hypertensive Emergency = call Senior/ICU immediately). Confirm with repeat manual BP after 5 min rest + check pain/urinary retention before calling consultant.",
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        )
    )
    guides.forEach { (title, body, colors) ->
        Card(
            shape = CardExpressiveShape,
            colors = CardDefaults.cardColors(containerColor = colors.first)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.second)
                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.second.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
private fun CalcMiniResult(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
    }
}
