package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.andalushospital.warddoctor.ui.i18n.Text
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
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Add Regular Drug Sheet or Once / STAT Sheet medication with quick Egyptian ward presets
 * and user-extensible custom presets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMedicationDialog(
    patient: PatientEntity,
    initialSheetType: MedicationSheetType,
    customPresets: List<String>,
    onAddCustomPreset: (MedicationSheetType, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (MedicationEntity) -> Unit
) {
    var sheetType by remember { mutableStateOf(initialSheetType) }
    var drugName by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var route by remember { mutableStateOf("IV") }
    var frequency by remember { mutableStateOf(if (initialSheetType == MedicationSheetType.ONCE_SHEET) "ONCE" else "q12h") }
    var indication by remember { mutableStateOf("") }
    var orderedBy by remember { mutableStateOf(patient.attendingDoctorName) }
    var paperWritten by remember { mutableStateOf(false) }
    var givenNow by remember { mutableStateOf(false) }
    var givenTimeText by remember { mutableStateOf(ClinicalTimeUtils.formatTime24(System.currentTimeMillis())) }
    var saveAsPreset by remember { mutableStateOf(false) }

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
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Add to ${sheetType.label}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedicationSheetType.entries.forEach { st ->
                        FilterChip(
                            selected = sheetType == st,
                            onClick = {
                                sheetType = st
                                frequency = if (st == MedicationSheetType.ONCE_SHEET) "ONCE" else "q12h"
                            },
                            label = { Text(st.shortLabel) }
                        )
                    }
                }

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

                OutlinedTextField(
                    value = drugName,
                    onValueChange = { drugName = it },
                    label = { Text("Medication Name*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dose,
                        onValueChange = { dose = it },
                        label = { Text("Dose (e.g. 1 g, 40 mg)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = route,
                        onValueChange = { route = it },
                        label = { Text("Route") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("IV", "IM", "SC", "PO", "Neb", "Infusion").forEach { r ->
                        FilterChip(selected = route == r, onClick = { route = r }, label = { Text(r) })
                    }
                }

                if (sheetType == MedicationSheetType.DRUG_SHEET) {
                    OutlinedTextField(
                        value = frequency,
                        onValueChange = { frequency = it },
                        label = { Text("Frequency") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("OD", "BD", "TDS", "QID", "q6h", "q8h", "q12h", "PRN").forEach { f ->
                            FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f) })
                        }
                    }
                }

                OutlinedTextField(
                    value = indication,
                    onValueChange = { indication = it },
                    label = { Text("Indication / Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = orderedBy,
                    onValueChange = { orderedBy = it },
                    label = { Text("Ordered By (Doctor)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Save drug name to Quick Presets", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = drugName.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val givenTs = if (givenNow) (ClinicalTimeUtils.parseClinicalTime(givenTimeText, now) ?: now) else null
                    if (saveAsPreset) {
                        onAddCustomPreset(sheetType, "${drugName.trim()} ${dose.trim()}".trim())
                    }
                    onSave(
                        MedicationEntity(
                            patientId = patient.id,
                            sheetType = sheetType,
                            drugName = drugName.trim(),
                            dose = dose.trim(),
                            route = route.trim().ifBlank { "IV" },
                            frequency = if (sheetType == MedicationSheetType.ONCE_SHEET) "ONCE" else frequency.trim(),
                            indication = indication.trim(),
                            orderedBy = orderedBy.trim(),
                            sourceLabel = "Ward",
                            isWrittenOnPaperSheet = paperWritten,
                            isAdministered = givenNow,
                            administeredAt = givenTs,
                            createdAt = givenTs ?: now
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Add Lab, Radiology, Blood Bank (with Start->End transfusion time), or Specialty Consult (طلب عرض)
 * with live On-Call Consultants lookup per specialty and 1-tap Call / WhatsApp Group formatting!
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
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("New ${category.label}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OrderCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }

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
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Details / Clinical Indication") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrderUrgency.entries.forEach { u ->
                        FilterChip(selected = urgency == u, onClick = { urgency = u }, label = { Text(u.label) })
                    }
                }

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

                // CONSULT (طلب عرض) — LIVE SPECIALTY CONSULTANTS PICKER + CALL TRACKING!
                if (category == OrderCategory.CONSULT) {
                    HorizontalDivider()
                    Text(
                        "On-Call Consultants for ${consultSpecialty.label} (Call 1st, then 2nd if no answer)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            Specialty.CARDIOLOGY, Specialty.GENERAL_SURGERY, Specialty.INTERNAL_MEDICINE,
                            Specialty.UROLOGY, Specialty.OB_GYN, Specialty.ORTHOPEDICS,
                            Specialty.NEUROLOGY, Specialty.PULMONOLOGY, Specialty.NEPHROLOGY
                        ).forEach { sp ->
                            FilterChip(
                                selected = consultSpecialty == sp,
                                onClick = {
                                    consultSpecialty = sp
                                    if (title.isBlank()) title = "${sp.label} Consult"
                                },
                                label = { Text(sp.shortCode) }
                            )
                        }
                    }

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
                                shape = RoundedCornerShape(10.dp),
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
                                        }) {
                                            Icon(Icons.Default.Phone, contentDescription = "Call Consultant", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = consultDoctorName,
                        onValueChange = { consultDoctorName = it },
                        label = { Text("Consultant Called") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Call Status", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Not Called", "No Answer", "Answered — Will Visit", "Seen").forEach { st ->
                            FilterChip(
                                selected = consultCallOutcome == st,
                                onClick = {
                                    consultCallOutcome = st
                                    if (st.startsWith("Answered") && consultAnsweredTime.isBlank()) {
                                        consultAnsweredTime = ClinicalTimeUtils.formatTime24(System.currentTimeMillis())
                                    }
                                },
                                label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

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
 * Dedicated dialog to update an existing Consult (log No Answer -> call 2nd consultant, log Answered Time + ETA,
 * or share immediately to Ward Doctors WhatsApp Group!) OR update Blood Transfusion Start->End times / Lab Result.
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
    val context = LocalContext.current
    var status by remember { mutableStateOf(order.status) }
    var resultSummary by remember { mutableStateOf(order.resultSummary) }
    var isCritical by remember { mutableStateOf(order.isCriticalResult) }
    var startTime by remember { mutableStateOf(order.startedAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }
    var endTime by remember { mutableStateOf(order.completedAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }

    var consultDocName by remember { mutableStateOf(order.consultDoctorName) }
    var consultDocPhone by remember { mutableStateOf(order.consultDoctorPhone) }
    var consultOutcome by remember { mutableStateOf(order.consultCallOutcome.ifBlank { "Not Called" }) }
    var consultAnsTime by remember { mutableStateOf(order.consultAnsweredAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }
    var consultExpected by remember { mutableStateOf(order.consultExpectedVisit) }

    val spec = Specialty.fromFlexible(order.title)
    val backupConsultants = remember(doctors, spec) {
        doctors.filter { (it.role == DoctorRole.CONSULTANT || it.role == DoctorRole.ANESTHESIA) && it.specialty == spec }
            .ifEmpty { doctors.filter { it.role == DoctorRole.CONSULTANT } }
            .take(6)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("${order.category.shortLabel}: ${order.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OrderStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }

                if (order.category == OrderCategory.BLOOD) {
                    HorizontalDivider()
                    Text("Blood Transfusion Start → End Time", style = MaterialTheme.typography.labelLarge, color = ClinicalPalette.bloodFg)
                    ClinicalTimeInputRow("Start Time", startTime, { startTime = it }, allowEmpty = true)
                    ClinicalTimeInputRow("End Time", endTime, { endTime = it }, allowEmpty = true)
                }

                if (order.category == OrderCategory.CONSULT) {
                    HorizontalDivider()
                    Text("Switch / Call Backup Consultant", style = MaterialTheme.typography.labelLarge)
                    backupConsultants.forEach { doc ->
                        Surface(
                            onClick = {
                                consultDocName = doc.name
                                consultDocPhone = doc.phone
                            },
                            color = if (consultDocName == doc.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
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
                                    }) {
                                        Icon(Icons.Default.Phone, contentDescription = "Dial", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    Text("Call Outcome", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Not Called", "No Answer", "Answered — Will Visit", "Seen").forEach { oc ->
                            FilterChip(
                                selected = consultOutcome == oc,
                                onClick = {
                                    consultOutcome = oc
                                    if (oc.startsWith("Answered") && consultAnsTime.isBlank()) {
                                        consultAnsTime = ClinicalTimeUtils.formatTime24(System.currentTimeMillis())
                                    }
                                    if (oc == "Seen") status = OrderStatus.COMPLETED
                                },
                                label = { Text(oc, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    ClinicalTimeInputRow("Time Answered", consultAnsTime, { consultAnsTime = it }, allowEmpty = true)
                    OutlinedTextField(
                        value = consultExpected,
                        onValueChange = { consultExpected = it },
                        label = { Text("Expected Visit Time (e.g. 17:30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterChip(
                        selected = consultExpected == "Will pass by (no fixed time)",
                        onClick = { consultExpected = "Will pass by (no fixed time)" },
                        label = { Text("Will pass by (no fixed time)") }
                    )

                    // 1-Tap Copy / Share to Ward Doctors WhatsApp Group!
                    val previewOrder = order.copy(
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
            TextButton(onClick = {
                val now = System.currentTimeMillis()
                val stMs = ClinicalTimeUtils.parseClinicalTime(startTime, now)
                val endMs = if (stMs != null) ClinicalTimeUtils.parseEndTimeAfter(endTime, stMs, now) else null
                val ansMs = ClinicalTimeUtils.parseClinicalTime(consultAnsTime, now)
                onUpdate(
                    order.copy(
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
            }) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
