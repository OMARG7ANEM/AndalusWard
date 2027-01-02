package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderStatus
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.components.ClinicalDoctorSelectField
import com.andalushospital.warddoctor.ui.components.ClinicalSelectDropdown
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

private val ROUTE_OPTIONS = listOf("IV", "IM", "SC", "PO", "Neb", "Infusion", "SL", "Topical", "PR")
private val FREQ_OPTIONS = listOf("OD", "BD", "TDS", "QID", "q6h", "q8h", "q12h", "q4h", "PRN", "Infusion")
private val CONSULT_OUTCOME_OPTIONS = listOf("Not Called", "No Answer", "Answered — Will Visit", "Seen")

/**
 * Add or Edit Regular Drug Sheet / Once Sheet medication with Select Menus for Route & Frequency,
 * Doctor Roster Picker for Ordered By, and Egyptian ward presets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMedicationDialog(
    patient: PatientEntity,
    initialSheetType: MedicationSheetType,
    customPresets: List<String>,
    onAddCustomPreset: (MedicationSheetType, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (MedicationEntity) -> Unit,
    existingMed: MedicationEntity? = null,
    doctors: List<DoctorEntity> = emptyList()
) {
    val ar = L10n.isArabic
    val isEditing = existingMed != null
    val key = existingMed?.id ?: -patient.id

    var sheetType by remember(key) { mutableStateOf(existingMed?.sheetType ?: initialSheetType) }
    var drugName by remember(key) { mutableStateOf(existingMed?.drugName.orEmpty()) }
    var dose by remember(key) { mutableStateOf(existingMed?.dose.orEmpty()) }
    var route by remember(key) { mutableStateOf(existingMed?.route?.ifBlank { "IV" } ?: "IV") }
    var frequency by remember(key) {
        mutableStateOf(
            existingMed?.frequency?.ifBlank {
                if (sheetType == MedicationSheetType.ONCE_SHEET) "ONCE" else "q12h"
            } ?: if (initialSheetType == MedicationSheetType.ONCE_SHEET) "ONCE" else "q12h"
        )
    }
    var indication by remember(key) { mutableStateOf(existingMed?.indication.orEmpty()) }
    var orderedBy by remember(key) { mutableStateOf(existingMed?.orderedBy ?: patient.attendingDoctorName) }
    var paperWritten by remember(key) { mutableStateOf(existingMed?.isWrittenOnPaperSheet ?: false) }
    var givenNow by remember(key) { mutableStateOf(existingMed?.isAdministered ?: false) }
    var givenTimeText by remember(key) {
        mutableStateOf(ClinicalTimeUtils.formatTime24(existingMed?.administeredAt ?: existingMed?.createdAt ?: System.currentTimeMillis()))
    }
    var saveAsPreset by remember(key) { mutableStateOf(false) }

    val builtInDrugPresets = listOf(
        Triple("Ceftriaxone", "1 g", "IV|q12h"),
        Triple("Perfalgan", "1 g", "IV|q8h"),
        Triple("Controloc", "40 mg", "IV|OD"),
        Triple("Clexane", "40 mg", "SC|OD"),
        Triple("Unasyn", "1.5 g", "IV|q8h"),
        Triple("Zofran", "4 mg", "IV|q8h"),
        Triple("Normal Saline 0.9%", "500 ml", "IV|q8h"),
        Triple("Lasix", "40 mg", "IV|q12h")
    )
    val builtInOncePresets = listOf(
        Triple("Lasix", "40 mg", "IV|ONCE"),
        Triple("Ketolac", "30 mg", "IV|ONCE"),
        Triple("Perfalgan", "1 g", "IV|ONCE"),
        Triple("Zofran", "4 mg", "IV|ONCE"),
        Triple("Dexamethasone", "8 mg", "IV|ONCE"),
        Triple("Dextrose 25%", "50 ml", "IV|ONCE")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Text(
                if (isEditing) (if (ar) "تعديل الدواء — ${sheetType.shortLabel}" else "Edit Medication — ${sheetType.shortLabel}")
                else "Add to ${sheetType.label}"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveConnectedToggleRow(
                    labels = MedicationSheetType.entries.map { L10n.t(it.shortLabel) },
                    selectedIndex = MedicationSheetType.entries.indexOf(sheetType).coerceAtLeast(0),
                    onSelect = { idx ->
                        val st = MedicationSheetType.entries[idx]
                        sheetType = st
                        if (st == MedicationSheetType.ONCE_SHEET) {
                            frequency = "ONCE"
                        } else if (frequency == "ONCE") {
                            frequency = "q12h"
                        }
                    }
                )

                if (!isEditing) {
                    Text("Quick Presets", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val list = if (sheetType == MedicationSheetType.ONCE_SHEET) builtInOncePresets else builtInDrugPresets
                        list.forEach { (n, d, rf) ->
                            val parts = rf.split("|")
                            FilterChip(
                                selected = drugName == n,
                                onClick = {
                                    drugName = n
                                    dose = d
                                    route = parts.getOrElse(0) { "IV" }
                                    frequency = parts.getOrElse(1) { "q12h" }
                                },
                                label = { Text("$n $d", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        customPresets.forEach { custom ->
                            FilterChip(
                                selected = drugName == custom,
                                onClick = { drugName = custom },
                                label = { Text(custom, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = drugName,
                    onValueChange = { drugName = it },
                    label = { Text("Medication Name*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dose,
                        onValueChange = { dose = it },
                        label = { Text("Dose (e.g. 1 g, 40 mg)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.1f)
                    )
                    ClinicalSelectDropdown(
                        label = if (ar) "طريقة الإعطاء" else "Route",
                        options = (ROUTE_OPTIONS + route).distinct(),
                        selected = route,
                        onSelect = { route = it },
                        optionLabel = { it },
                        modifier = Modifier.weight(0.9f)
                    )
                }

                if (sheetType == MedicationSheetType.DRUG_SHEET) {
                    ClinicalSelectDropdown(
                        label = if (ar) "التكرار (Frequency)" else "Frequency",
                        options = (FREQ_OPTIONS + frequency).distinct(),
                        selected = frequency,
                        onSelect = { frequency = it },
                        optionLabel = { it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = indication,
                    onValueChange = { indication = it },
                    label = { Text("Indication / Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                ClinicalDoctorSelectField(
                    label = if (ar) "أمر الطبيب (Ordered By)" else "Ordered By (Doctor)",
                    value = orderedBy,
                    onValueChange = { orderedBy = it },
                    doctors = doctors,
                    role = DoctorRole.CONSULTANT,
                    specialty = patient.specialty,
                    customSpecialtyLabel = patient.customSpecialtyLabel
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Written on Paper ${sheetType.shortLabel}", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = paperWritten, onCheckedChange = { paperWritten = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Already Dispensed / Given", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = givenNow, onCheckedChange = { givenNow = it })
                }

                if (givenNow) {
                    ClinicalTimeInputRow(
                        label = "Exact Time Given / Dispensed",
                        timeText = givenTimeText,
                        onTimeChange = { givenTimeText = it }
                    )
                }

                if (!isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Save drug name to Quick Presets", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = drugName.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val givenTs = if (givenNow) (ClinicalTimeUtils.parseClinicalTime(givenTimeText, existingMed?.administeredAt ?: now) ?: now) else null
                    if (saveAsPreset && !isEditing) {
                        onAddCustomPreset(sheetType, "${drugName.trim()} ${dose.trim()}".trim())
                    }
                    onSave(
                        (existingMed ?: MedicationEntity(
                            patientId = patient.id,
                            sheetType = sheetType,
                            drugName = drugName.trim(),
                            sourceLabel = "Ward",
                            createdAt = givenTs ?: now
                        )).copy(
                            sheetType = sheetType,
                            drugName = drugName.trim(),
                            dose = dose.trim(),
                            route = route.trim().ifBlank { "IV" },
                            frequency = if (sheetType == MedicationSheetType.ONCE_SHEET) "ONCE" else frequency.trim(),
                            indication = indication.trim(),
                            orderedBy = orderedBy.trim(),
                            isWrittenOnPaperSheet = paperWritten,
                            isAdministered = givenNow,
                            administeredAt = givenTs
                        )
                    )
                }
            ) { Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update") else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Add Lab, Radiology, Blood Bank (with Start->End transfusion time), or Specialty Consult (طلب عرض)
 * upgraded with clean Select Menus for Consult Specialty & Call Outcome, Segmented toggles, and 1-tap dialing!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddClinicalOrderDialog(
    patient: PatientEntity,
    floorTitle: String,
    initialCategory: OrderCategory,
    doctors: List<DoctorEntity>,
    customPresets: List<String>,
    onAddCustomPreset: (OrderCategory, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ClinicalOrderEntity) -> Unit
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    var category by remember { mutableStateOf(initialCategory) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var urgency by remember { mutableStateOf(OrderUrgency.ROUTINE) }
    var orderedBy by remember { mutableStateOf(patient.attendingDoctorName) }
    var paperWritten by remember { mutableStateOf(false) }
    var saveAsPreset by remember { mutableStateOf(false) }

    // Blood Bank Transfusion timing fields
    var bloodStartTime by remember { mutableStateOf("") }
    var bloodEndTime by remember { mutableStateOf("") }

    // Specialty Consult (طلب عرض) fields
    var consultSpecialty by remember { mutableStateOf(Specialty.CARDIOLOGY) }
    var consultDoctorName by remember { mutableStateOf("") }
    var consultDoctorPhone by remember { mutableStateOf("") }
    var consultCallOutcome by remember { mutableStateOf("Not Called") }
    var consultAnsweredTime by remember { mutableStateOf("") }
    var consultExpectedVisit by remember { mutableStateOf("") }

    val availableConsultants = remember(doctors, consultSpecialty) {
        doctors.filter {
            (it.role == DoctorRole.CONSULTANT || it.role == DoctorRole.ANESTHESIA) &&
                it.specialty == consultSpecialty
        }.sortedByDescending { it.isOnDutyToday }
    }

    val presets = when (category) {
        OrderCategory.LAB -> listOf("CBC", "RFT / Creatinine", "LFT", "Electrolytes (Na/K)", "Coag (PT/INR)", "ABG", "Troponin I", "CRP / ESR", "HbA1c / RBS", "Blood Culture")
        OrderCategory.RADIOLOGY -> listOf("12-Lead ECG", "Portable CXR", "Abdominal US", "CT Brain", "CT Chest", "Echo", "Lower Limb Doppler")
        OrderCategory.BLOOD -> listOf("1 Unit Packed RBCs", "2 Units Packed RBCs (Cross-Match)", "2 Units FFP", "Platelets Pool", "Grouping & Cross-Match")
        OrderCategory.CONSULT -> listOf("Cardiology Consult", "General Surgery Consult", "Internal Medicine Consult", "Urology Consult", "Orthopedics Consult", "Neurology Consult", "Nephrology Consult", "ICU Evaluation", "Anesthesia Clearance")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("New ${category.label}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveConnectedToggleRow(
                    labels = OrderCategory.entries.map { L10n.t(it.shortLabel) },
                    selectedIndex = OrderCategory.entries.indexOf(category).coerceAtLeast(0),
                    onSelect = { category = OrderCategory.entries[it] }
                )

                // Quick Presets
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (presets + customPresets).distinct().forEach { p ->
                        FilterChip(
                            selected = title == p,
                            onClick = {
                                title = p
                                if (category == OrderCategory.CONSULT) {
                                    consultSpecialty = Specialty.fromFlexible(p)
                                }
                            },
                            label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("${category.shortLabel} Title*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Details / Clinical Indication") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                ExpressiveConnectedToggleRow(
                    labels = OrderUrgency.entries.map { L10n.t(it.label) },
                    selectedIndex = OrderUrgency.entries.indexOf(urgency).coerceAtLeast(0),
                    onSelect = { urgency = OrderUrgency.entries[it] }
                )

                // BLOOD BANK START -> END TIMING
                if (category == OrderCategory.BLOOD) {
                    HorizontalDivider()
                    Text("Blood Transfusion Timing (Optional if not started yet)", style = MaterialTheme.typography.labelLarge, color = ClinicalPalette.bloodFg)
                    ClinicalTimeInputRow(
                        label = "Transfusion Start Time",
                        timeText = bloodStartTime,
                        onTimeChange = { bloodStartTime = it },
                        allowEmpty = true
                    )
                    ClinicalTimeInputRow(
                        label = "Transfusion End Time",
                        timeText = bloodEndTime,
                        onTimeChange = { bloodEndTime = it },
                        allowEmpty = true
                    )
                }

                // CONSULT (طلب عرض) — SPECIALTY SELECT MENU + LIVE ON-CALL CONSULTANTS + CALL OUTCOME SELECT MENU
                if (category == OrderCategory.CONSULT) {
                    HorizontalDivider()
                    ClinicalSelectDropdown(
                        label = if (ar) "تخصص الاستشارة (طلب العرض)" else "Consult Specialty",
                        options = Specialty.entries.filter { it != Specialty.OTHER },
                        selected = consultSpecialty.takeIf { it != Specialty.OTHER } ?: Specialty.CARDIOLOGY,
                        onSelect = { sp ->
                            consultSpecialty = sp
                            if (title.isBlank()) title = "${sp.label} Consult"
                        },
                        optionLabel = { L10n.t(it.label) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (availableConsultants.isEmpty()) {
                        Text(
                            "No consultants saved for ${consultSpecialty.label} yet — add or scan them in On-Call Team (top bar)!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        availableConsultants.forEach { doc ->
                            Surface(
                                onClick = {
                                    consultDoctorName = doc.name
                                    consultDoctorPhone = doc.phone
                                },
                                color = if (consultDoctorName == doc.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${doc.phone.ifBlank { "No phone" }} • ${doc.notes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (doc.phone.isNotBlank()) {
                                        IconButton(onClick = {
                                            consultDoctorName = doc.name
                                            consultDoctorPhone = doc.phone
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}")))
                                            }
                                        }, modifier = Modifier.size(44.dp)) {
                                            Icon(Icons.Default.Phone, contentDescription = "Call Consultant", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ClinicalDoctorSelectField(
                        label = if (ar) "الاستشاري الذي تم التواصل معه" else "Consultant Called",
                        value = consultDoctorName,
                        onValueChange = { consultDoctorName = it },
                        doctors = doctors,
                        role = DoctorRole.CONSULTANT,
                        specialty = consultSpecialty,
                        onSelectDoctorWithPhone = { name, phone ->
                            consultDoctorName = name
                            consultDoctorPhone = phone
                        }
                    )

                    ClinicalSelectDropdown(
                        label = if (ar) "حالة المكالمة" else "Call Status",
                        options = CONSULT_OUTCOME_OPTIONS,
                        selected = consultCallOutcome,
                        onSelect = { st ->
                            consultCallOutcome = st
                            if (st.startsWith("Answered") && consultAnsweredTime.isBlank()) {
                                consultAnsweredTime = ClinicalTimeUtils.formatTime24(System.currentTimeMillis())
                            }
                        },
                        optionLabel = { L10n.t(it) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (consultCallOutcome.startsWith("Answered") || consultCallOutcome == "Seen") {
                        ClinicalTimeInputRow(
                            label = "Time Consultant Answered",
                            timeText = consultAnsweredTime,
                            onTimeChange = { consultAnsweredTime = it }
                        )
                        OutlinedTextField(
                            value = consultExpectedVisit,
                            onValueChange = { consultExpectedVisit = it },
                            label = { Text("Expected Visit Time (e.g. 18:00)") },
                            placeholder = { Text("Or tap 'No fixed time' below") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FilterChip(
                            selected = consultExpectedVisit == "Will pass by (no fixed time)",
                            onClick = { consultExpectedVisit = "Will pass by (no fixed time)" },
                            label = { Text("Will pass by (no fixed time)") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Request Form Written on Paper", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = paperWritten, onCheckedChange = { paperWritten = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Save to Quick Presets", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val stMs = ClinicalTimeUtils.parseClinicalTime(bloodStartTime, now)
                    val endMs = if (stMs != null) ClinicalTimeUtils.parseEndTimeAfter(bloodEndTime, stMs, now) else null
                    val ansMs = ClinicalTimeUtils.parseClinicalTime(consultAnsweredTime, now)
                    if (saveAsPreset) onAddCustomPreset(category, title.trim())

                    val computedStatus = when {
                        consultCallOutcome == "Seen" -> OrderStatus.COMPLETED
                        endMs != null -> OrderStatus.COMPLETED
                        stMs != null || consultCallOutcome.startsWith("Answered") -> OrderStatus.IN_PROGRESS
                        paperWritten -> OrderStatus.FORM_WRITTEN
                        else -> OrderStatus.ORDERED
                    }

                    onSave(
                        ClinicalOrderEntity(
                            patientId = patient.id,
                            category = category,
                            title = title.trim(),
                            details = details.trim(),
                            urgency = urgency,
                            status = computedStatus,
                            orderedBy = orderedBy.trim(),
                            isWrittenOnPaperForm = paperWritten,
                            startedAt = stMs,
                            completedAt = endMs,
                            consultDoctorName = consultDoctorName.trim(),
                            consultDoctorPhone = consultDoctorPhone.trim(),
                            consultCallOutcome = if (category == OrderCategory.CONSULT) consultCallOutcome else "",
                            consultAnsweredAt = ansMs,
                            consultExpectedVisit = consultExpectedVisit.trim(),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
            ) { Text("Save Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Formats a clean Ward Doctors WhatsApp Group message for a Specialty Consult ("طلب عرض")
 * and allows 1-tap Copy or Share straight to WhatsApp!
 */
fun buildConsultWhatsAppMessage(
    floorTitle: String,
    patient: PatientEntity,
    order: ClinicalOrderEntity
): String = buildString {
    appendLine("📋 *Consult Update — $floorTitle | Room ${patient.roomNumber}*")
    appendLine("👤 Patient: ${patient.fullName} (${patient.primaryDiagnosis.ifBlank { patient.specialty.label }})")
    appendLine("🩺 Request: ${order.title}")
    if (order.consultDoctorName.isNotBlank()) {
        val ansTime = order.consultAnsweredAt?.let { " @ ${ClinicalTimeUtils.formatTime24(it)}" } ?: ""
        appendLine("👨‍⚕️ Consultant: ${order.consultDoctorName}$ansTime")
    }
    if (order.consultCallOutcome.isNotBlank()) {
        appendLine("📞 Status: ${order.consultCallOutcome}")
    }
    val eta = order.consultExpectedVisit.ifBlank { "Will pass by (no specific time given)" }
    appendLine("⏰ Expected Visit: $eta")
}.trim()

/**
 * Full Edit & Update Dialog for any Clinical Order (Lab, Radiology, Blood, Consult):
 * Now allows editing Title, Details, Urgency, Status (Select Menu), Consultant (Roster Picker), Call Outcome (Select Menu),
 * Blood Transfusion Start->End times, and Results!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateOrderDetailsDialog(
    patient: PatientEntity,
    floorTitle: String,
    order: ClinicalOrderEntity,
    doctors: List<DoctorEntity>,
    onDismiss: () -> Unit,
    onUpdate: (ClinicalOrderEntity) -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    var title by remember(order.id) { mutableStateOf(order.title) }
    var details by remember(order.id) { mutableStateOf(order.details) }
    var urgency by remember(order.id) { mutableStateOf(order.urgency) }
    var status by remember(order.id) { mutableStateOf(order.status) }
    var resultSummary by remember(order.id) { mutableStateOf(order.resultSummary) }
    var isCritical by remember(order.id) { mutableStateOf(order.isCriticalResult) }
    var startTime by remember(order.id) { mutableStateOf(order.startedAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }
    var endTime by remember(order.id) { mutableStateOf(order.completedAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }

    var consultDocName by remember(order.id) { mutableStateOf(order.consultDoctorName) }
    var consultDocPhone by remember(order.id) { mutableStateOf(order.consultDoctorPhone) }
    var consultOutcome by remember(order.id) { mutableStateOf(order.consultCallOutcome.ifBlank { "Not Called" }) }
    var consultAnsTime by remember(order.id) { mutableStateOf(order.consultAnsweredAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }
    var consultExpected by remember(order.id) { mutableStateOf(order.consultExpectedVisit) }

    val spec = Specialty.fromFlexible(title)
    val backupConsultants = remember(doctors, spec) {
        doctors.filter { (it.role == DoctorRole.CONSULTANT || it.role == DoctorRole.ANESTHESIA) && it.specialty == spec }
            .ifEmpty { doctors.filter { it.role == DoctorRole.CONSULTANT } }
            .take(5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("${order.category.shortLabel}: ${order.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (ar) "عنوان الطلب*" else "Order Title*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(if (ar) "التفاصيل / الملاحظات" else "Details / Clinical Indication") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClinicalSelectDropdown(
                        label = if (ar) "حالة الطلب" else "Status",
                        options = OrderStatus.entries,
                        selected = status,
                        onSelect = { status = it },
                        optionLabel = { L10n.t(it.label) },
                        modifier = Modifier.weight(1.1f)
                    )
                    ClinicalSelectDropdown(
                        label = if (ar) "الأولوية" else "Urgency",
                        options = OrderUrgency.entries,
                        selected = urgency,
                        onSelect = { urgency = it },
                        optionLabel = { L10n.t(it.label) },
                        modifier = Modifier.weight(0.9f)
                    )
                }

                if (order.category == OrderCategory.BLOOD) {
                    HorizontalDivider()
                    Text("Blood Transfusion Start → End Time", style = MaterialTheme.typography.labelLarge, color = ClinicalPalette.bloodFg)
                    ClinicalTimeInputRow("Start Time", startTime, { startTime = it }, allowEmpty = true)
                    ClinicalTimeInputRow("End Time", endTime, { endTime = it }, allowEmpty = true)
                }

                if (order.category == OrderCategory.CONSULT) {
                    HorizontalDivider()
                    ClinicalDoctorSelectField(
                        label = if (ar) "الاستشاري المسؤول عن العرض" else "Consultant",
                        value = consultDocName,
                        onValueChange = { consultDocName = it },
                        doctors = doctors,
                        role = DoctorRole.CONSULTANT,
                        specialty = spec,
                        onSelectDoctorWithPhone = { name, phone ->
                            consultDocName = name
                            consultDocPhone = phone
                        }
                    )
                    backupConsultants.forEach { doc ->
                        Surface(
                            onClick = {
                                consultDocName = doc.name
                                consultDocPhone = doc.phone
                            },
                            color = if (consultDocName == doc.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    Text("${doc.displaySpecialty} • ${doc.phone}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (doc.phone.isNotBlank()) {
                                    IconButton(onClick = {
                                        consultDocName = doc.name
                                        consultDocPhone = doc.phone
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}")))
                                        }
                                    }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Phone, contentDescription = "Dial", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    ClinicalSelectDropdown(
                        label = if (ar) "نتيجة الاتصال" else "Call Outcome",
                        options = CONSULT_OUTCOME_OPTIONS,
                        selected = if (consultOutcome in CONSULT_OUTCOME_OPTIONS) consultOutcome else "Not Called",
                        onSelect = { oc ->
                            consultOutcome = oc
                            if (oc.startsWith("Answered") && consultAnsTime.isBlank()) {
                                consultAnsTime = ClinicalTimeUtils.formatTime24(System.currentTimeMillis())
                            }
                            if (oc == "Seen") status = OrderStatus.COMPLETED
                        },
                        optionLabel = { L10n.t(it) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    ClinicalTimeInputRow("Time Answered", consultAnsTime, { consultAnsTime = it }, allowEmpty = true)
                    OutlinedTextField(
                        value = consultExpected,
                        onValueChange = { consultExpected = it },
                        label = { Text("Expected Visit Time (e.g. 17:30)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterChip(
                        selected = consultExpected == "Will pass by (no fixed time)",
                        onClick = { consultExpected = "Will pass by (no fixed time)" },
                        label = { Text("Will pass by (no fixed time)") }
                    )

                    // 1-Tap Copy / Share to Ward Doctors WhatsApp Group!
                    val previewOrder = order.copy(
                        title = title.trim().ifBlank { order.title },
                        consultDoctorName = consultDocName,
                        consultCallOutcome = consultOutcome,
                        consultAnsweredAt = ClinicalTimeUtils.parseClinicalTime(consultAnsTime),
                        consultExpectedVisit = consultExpected
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val msg = buildConsultWhatsAppMessage(floorTitle, patient, previewOrder)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Consult Update", msg))
                                onNotifyCopied("Copied Consult update for Ward WhatsApp Group")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Group Msg", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = buildConsultWhatsAppMessage(floorTitle, patient, previewOrder)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share to Ward Doctors WhatsApp"))
                            },
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = resultSummary,
                    onValueChange = { resultSummary = it },
                    label = { Text(if (order.category == OrderCategory.CONSULT) "Consultant Recommendations / Note" else "Result / Report Summary") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Critical / Abnormal Result", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isCritical, onCheckedChange = { isCritical = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val stMs = ClinicalTimeUtils.parseClinicalTime(startTime, now)
                    val endMs = if (stMs != null) ClinicalTimeUtils.parseEndTimeAfter(endTime, stMs, now) else null
                    val ansMs = ClinicalTimeUtils.parseClinicalTime(consultAnsTime, now)
                    onUpdate(
                        order.copy(
                            title = title.trim(),
                            details = details.trim(),
                            urgency = urgency,
                            status = status,
                            resultSummary = resultSummary.trim(),
                            isCriticalResult = isCritical,
                            startedAt = stMs ?: order.startedAt,
                            completedAt = endMs ?: order.completedAt,
                            consultDoctorName = consultDocName.trim(),
                            consultDoctorPhone = consultDocPhone.trim(),
                            consultCallOutcome = consultOutcome,
                            consultAnsweredAt = ansMs ?: order.consultAnsweredAt,
                            consultExpectedVisit = consultExpected.trim()
                        )
                    )
                    onDismiss()
                }
            ) { Text(if (ar) "حفظ التعديل" else "Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
