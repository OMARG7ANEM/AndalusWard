package com.andalushospital.warddoctor.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.EventSeverity
import com.andalushospital.warddoctor.data.model.EventType
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.OrderUrgency
import com.andalushospital.warddoctor.data.model.OxygenSupport
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.data.repo.DispatchedOrderDraft
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.News2Calculator
import com.andalushospital.warddoctor.domain.ObstetricCalculator
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.ObGynClerkingCard
import com.andalushospital.warddoctor.ui.components.ObGynDraftState
import com.andalushospital.warddoctor.ui.components.WardGcsSelector
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Clean, progressive-disclosure Admit Patient Dialog:
 * Fast essential fields on top + auto-suggests today's On-Call Resident by specialty!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdmitPatientDialog(
    floor: FloorConfigEntity,
    availableRooms: List<Int>,
    preselectedRoom: Int?,
    doctors: List<DoctorEntity>,
    customSpecialties: List<String>,
    customTags: List<String>,
    onAddCustomSpecialty: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onDismiss: () -> Unit,
    onAdmit: (PatientEntity) -> Unit
) {
    var selectedRoom by remember { mutableStateOf(preselectedRoom ?: availableRooms.firstOrNull()) }
    var fullName by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf(Gender.MALE) }
    var specialty by remember { mutableStateOf(Specialty.INTERNAL_MEDICINE) }
    var customSpec by remember { mutableStateOf("") }
    var isPostIcu by remember { mutableStateOf(false) }
    var careStatus by remember { mutableStateOf(CareStatus.ADMITTED) }
    var acuity by remember { mutableStateOf(AcuityLevel.STABLE) }
    var attendingName by remember { mutableStateOf("") }
    var attendingPhone by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var diagnosis by remember { mutableStateOf("") }
    var allergies by remember { mutableStateOf("") }
    var isNpo by remember { mutableStateOf(false) }
    var admittedTimeText by remember { mutableStateOf(ClinicalTimeUtils.formatTime24(System.currentTimeMillis())) }
    var chiefComplaint by remember { mutableStateOf("") }
    var selectedCustomTags by remember { mutableStateOf(setOf<String>()) }
    var showMoreDetails by remember { mutableStateOf(false) }
    var newSpecText by remember { mutableStateOf("") }
    var showNewSpec by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }
    var showNewTag by remember { mutableStateOf(false) }
    var obDraft by remember { mutableStateOf(ObGynDraftState()) }
    var showObForFemale by remember { mutableStateOf(false) }
    val isObCase = specialty == Specialty.OB_GYN ||
        customSpec.contains("ob", ignoreCase = true) ||
        customSpec.contains("gyn", ignoreCase = true) ||
        customSpec.contains("نسا", ignoreCase = true) ||
        (gender == Gender.FEMALE && showObForFemale)

    // Auto-suggest today's on-call resident matching the selected specialty
    val suggestedResident = remember(doctors, specialty, customSpec) {
        doctors.firstOrNull {
            it.role == DoctorRole.RESIDENT && it.isOnDutyToday &&
                (if (customSpec.isNotBlank()) it.displaySpecialty.equals(customSpec, true) else it.specialty == specialty)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Admit Patient — ${floor.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availableRooms.isEmpty()) {
                    Text(
                        "All ${floor.roomCount} rooms on ${floor.title} are currently occupied. Discharge a room first.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("Room Number", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableRooms.forEach { rm ->
                            FilterChip(
                                selected = selectedRoom == rm,
                                onClick = { selectedRoom = rm },
                                label = { Text(rm.toString()) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Patient Full Name (Arabic or English)*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Age") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Gender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g.label) }
                        )
                    }
                }

                Text("Specialty / Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Specialty.INTERNAL_MEDICINE,
                        Specialty.GENERAL_SURGERY,
                        Specialty.POST_ICU,
                        Specialty.UROLOGY,
                        Specialty.OB_GYN,
                        Specialty.ORTHOPEDICS,
                        Specialty.CARDIOLOGY,
                        Specialty.NEUROLOGY,
                        Specialty.PULMONOLOGY,
                        Specialty.NEPHROLOGY
                    ).forEach { sp ->
                        FilterChip(
                            selected = customSpec.isBlank() && specialty == sp,
                            onClick = {
                                specialty = sp
                                customSpec = ""
                                if (sp == Specialty.POST_ICU) isPostIcu = true
                                if (sp == Specialty.OB_GYN) gender = Gender.FEMALE
                            },
                            label = { Text(sp.label) }
                        )
                    }
                    customSpecialties.forEach { lbl ->
                        FilterChip(
                            selected = customSpec == lbl,
                            onClick = {
                                specialty = Specialty.OTHER
                                customSpec = lbl
                            },
                            label = { Text(lbl) }
                        )
                    }
                    FilterChip(
                        selected = showNewSpec,
                        onClick = { showNewSpec = !showNewSpec },
                        label = { Text("+ Add Category") }
                    )
                }

                if (showNewSpec) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newSpecText,
                            onValueChange = { newSpecText = it },
                            label = { Text("New Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (newSpecText.isNotBlank()) {
                                onAddCustomSpecialty(newSpecText.trim())
                                customSpec = newSpecText.trim()
                                specialty = Specialty.OTHER
                                newSpecText = ""
                                showNewSpec = false
                            }
                        }) { Text("Add") }
                    }
                }

                // OB / GYN Dedicated Clerking Card (auto-shown for OB/GYN, optional toggle for any female patient)
                if (gender == Gender.FEMALE && specialty != Specialty.OB_GYN) {
                    FilterChip(
                        selected = showObForFemale,
                        onClick = { showObForFemale = !showObForFemale },
                        label = { Text(if (showObForFemale) "OB / GYN Sheet Active ✓" else "+ Add OB / GYN (Rh, LMP, Gravida)") }
                    )
                }
                AnimatedVisibility(visible = isObCase) {
                    ObGynClerkingCard(
                        state = obDraft,
                        onStateChange = { obDraft = it },
                        compactMode = true
                    )
                }

                OutlinedTextField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it },
                    label = { Text("Working Diagnosis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = attendingName,
                    onValueChange = { attendingName = it },
                    label = { Text("Attending Consultant (Dr.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick pick consultant from directory
                val matchingConsultants = doctors.filter {
                    it.role == DoctorRole.CONSULTANT && (it.specialty == specialty || attendingName.isBlank())
                }.take(4)
                if (matchingConsultants.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingConsultants.forEach { doc ->
                            FilterChip(
                                selected = attendingName == doc.name,
                                onClick = {
                                    attendingName = doc.name
                                    attendingPhone = doc.phone
                                },
                                label = { Text(doc.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Auto-suggested Sign-Under Resident!
                OutlinedTextField(
                    value = residentName,
                    onValueChange = { residentName = it },
                    label = { Text("Resident / Sign-Under") },
                    placeholder = {
                        Text(suggestedResident?.let { "Today's on-call: ${it.name}" } ?: "Resident name")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (suggestedResident != null && residentName.isBlank()) {
                    TextButton(onClick = { residentName = suggestedResident.name }) {
                        Text("Use Today's On-Call Resident: ${suggestedResident.name}")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = isPostIcu,
                        onClick = { isPostIcu = !isPostIcu },
                        label = { Text("Post-ICU") }
                    )
                    FilterChip(
                        selected = isNpo,
                        onClick = { isNpo = !isNpo },
                        label = { Text("NPO") }
                    )
                }

                Text("Status / Location & Acuity", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CareStatus.ADMITTED, CareStatus.FROM_ER, CareStatus.POST_ICU, CareStatus.PRE_OP, CareStatus.POST_OP).forEach { st ->
                        FilterChip(
                            selected = careStatus == st,
                            onClick = {
                                careStatus = st
                                if (st == CareStatus.POST_ICU) isPostIcu = true
                            },
                            label = { Text(st.label) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AcuityLevel.entries.forEach { ac ->
                        FilterChip(
                            selected = acuity == ac,
                            onClick = { acuity = ac },
                            label = { Text(ac.label) }
                        )
                    }
                }

                // Progressive Disclosure: Optional Admission Time, Allergies, History, Tags
                TextButton(onClick = { showMoreDetails = !showMoreDetails }) {
                    Icon(if (showMoreDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showMoreDetails) "Hide Optional Details" else "Admission Time, Allergies & History (Optional)")
                }

                AnimatedVisibility(visible = showMoreDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClinicalTimeInputRow(
                            label = "Ward Entry / Admission Time",
                            timeText = admittedTimeText,
                            onTimeChange = { admittedTimeText = it }
                        )
                        OutlinedTextField(
                            value = allergies,
                            onValueChange = { allergies = it },
                            label = { Text("Allergies (leave empty if NKDA)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = chiefComplaint,
                            onValueChange = { chiefComplaint = it },
                            label = { Text("Chief Complaint / Brief History") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (customTags.isNotEmpty() || showNewTag) {
                            Text("Custom Tags", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                customTags.forEach { tag ->
                                    FilterChip(
                                        selected = tag in selectedCustomTags,
                                        onClick = {
                                            selectedCustomTags = if (tag in selectedCustomTags) {
                                                selectedCustomTags - tag
                                            } else selectedCustomTags + tag
                                        },
                                        label = { Text(tag) }
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { showNewTag = !showNewTag }) {
                            Text("+ Add Custom Alert Tag")
                        }
                        if (showNewTag) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = newTagText,
                                    onValueChange = { newTagText = it },
                                    label = { Text("Tag (e.g. Dialysis, VIP)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    if (newTagText.isNotBlank()) {
                                        onAddCustomTag(newTagText.trim())
                                        selectedCustomTags = selectedCustomTags + newTagText.trim()
                                        newTagText = ""
                                        showNewTag = false
                                    }
                                }) { Text("Add") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedRoom != null && fullName.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val admTs = ClinicalTimeUtils.parseClinicalTime(admittedTimeText, now) ?: now
                    val finalRes = residentName.trim().ifBlank { suggestedResident?.name.orEmpty() }
                    val finalResPhone = suggestedResident?.takeIf { it.name == finalRes }?.phone.orEmpty()
                    onAdmit(
                        PatientEntity(
                            floorNumber = floor.floorNumber,
                            roomNumber = selectedRoom!!,
                            fullName = fullName.trim(),
                            age = ageText.toIntOrNull() ?: 0,
                            gender = gender,
                            specialty = specialty,
                            customSpecialtyLabel = customSpec,
                            isPostIcu = isPostIcu,
                            attendingDoctorName = attendingName.trim(),
                            attendingDoctorPhone = attendingPhone,
                            residentName = finalRes,
                            residentPhone = finalResPhone,
                            primaryDiagnosis = diagnosis.trim(),
                            acuity = acuity,
                            careStatus = careStatus,
                            allergies = allergies.trim(),
                            customTags = selectedCustomTags.joinToString(", "),
                            isNpo = isNpo,
                            bloodGroupRh = obDraft.bloodGroupRh.trim(),
                            lmpDateIso = ObstetricCalculator.normalizeToIso(obDraft.lmpInput),
                            obstetricSummary = obDraft.formattedFormula,
                            obGravida = obDraft.gravida,
                            obNvdCount = obDraft.nvdCount,
                            obCsCount = obDraft.csCount,
                            obAbortionCount = obDraft.abortionCount,
                            obLiquorLeak = obDraft.liquorLeak,
                            obVaginalBleeding = obDraft.vaginalBleeding,
                            obAbdominalPain = obDraft.abdominalPain,
                            obFetalMovement = obDraft.fetalMovement,
                            obNotes = obDraft.obNotes.trim(),
                            chiefComplaint = chiefComplaint.trim(),
                            isSurgicalCase = careStatus in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP) ||
                                specialty in listOf(Specialty.GENERAL_SURGERY, Specialty.ORTHOPEDICS, Specialty.UROLOGY, Specialty.OB_GYN),
                            admittedAt = admTs
                        )
                    )
                }
            ) { Text("Admit to Room") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Ultra-fast Al-Andalus Ward Vitals Entry Dialog:
 * Primary visible fields: BP (Sys/Dia), Pulse, SpO2 + O2, Ward GCS (15/14/13/12/10 DCL).
 * Secondary expandable fields: Temp, RBS, RR, Pain, UOP, Exact Time.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickVitalsDialog(
    chart: PatientFullChart,
    onDismiss: () -> Unit,
    onSave: (VitalSignEntity) -> Unit,
    nextRoomButtonLabel: String? = null,
    onSaveAndNext: ((VitalSignEntity) -> Unit)? = null
) {
    val last = chart.latestVital
    var sbp by remember(chart.patient.id) { mutableStateOf("") }
    var dbp by remember(chart.patient.id) { mutableStateOf("") }
    var hr by remember(chart.patient.id) { mutableStateOf("") }
    var spo2 by remember(chart.patient.id) { mutableStateOf("") }
    var o2Support by remember(chart.patient.id) { mutableStateOf(last?.oxygenSupport ?: OxygenSupport.ROOM_AIR) }
    var gcs by remember(chart.patient.id) { mutableStateOf(last?.gcs ?: 15) }
    var temp by remember(chart.patient.id) { mutableStateOf("") }
    var rbs by remember(chart.patient.id) { mutableStateOf("") }
    var rr by remember(chart.patient.id) { mutableStateOf("") }
    var pain by remember(chart.patient.id) { mutableStateOf("") }
    var notes by remember(chart.patient.id) { mutableStateOf("") }
    var timeText by remember(chart.patient.id) { mutableStateOf(ClinicalTimeUtils.formatTime24(System.currentTimeMillis())) }
    var paperCharted by remember(chart.patient.id) { mutableStateOf(false) }
    var showOptional by remember(chart.patient.id) { mutableStateOf(false) }

    val previewAssessment = News2Calculator.evaluate(
        bpSystolic = sbp.toIntOrNull(),
        bpDiastolic = dbp.toIntOrNull(),
        heartRate = hr.toIntOrNull(),
        spo2 = spo2.toIntOrNull(),
        oxygenSupport = o2Support,
        temperature = temp.toFloatOrNull(),
        respiratoryRate = rr.toIntOrNull(),
        rbs = rbs.toIntOrNull(),
        gcs = gcs
    )

    fun buildVital(): VitalSignEntity {
        val now = System.currentTimeMillis()
        val recAt = ClinicalTimeUtils.parseClinicalTime(timeText, now) ?: now
        return VitalSignEntity(
            patientId = chart.patient.id,
            recordedAt = recAt,
            bpSystolic = sbp.toIntOrNull(),
            bpDiastolic = dbp.toIntOrNull(),
            heartRate = hr.toIntOrNull(),
            spo2 = spo2.toIntOrNull(),
            oxygenSupport = o2Support,
            temperature = temp.toFloatOrNull(),
            respiratoryRate = rr.toIntOrNull(),
            rbs = rbs.toIntOrNull(),
            gcs = gcs,
            painScore = pain.toIntOrNull()?.coerceIn(0, 10),
            notes = notes.trim(),
            news2Score = previewAssessment.totalScore,
            isPaperCharted = paperCharted
        )
    }

    val focusManager = LocalFocusManager.current
    val sbpFocus = remember { FocusRequester() }
    val dbpFocus = remember { FocusRequester() }
    val hrFocus = remember { FocusRequester() }
    val spo2Focus = remember { FocusRequester() }
    val tempFocus = remember { FocusRequester() }
    val rbsFocus = remember { FocusRequester() }
    val rrFocus = remember { FocusRequester() }
    val painFocus = remember { FocusRequester() }
    val notesFocus = remember { FocusRequester() }

    fun moveTo(target: FocusRequester): KeyboardActions = KeyboardActions(
        onNext = { runCatching { target.requestFocus() } },
        onDone = { runCatching { target.requestFocus() } }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Room ${chart.patient.roomNumber} — Vitals", fontWeight = FontWeight.Bold)
                Text(
                    "${chart.patient.fullName} • ${chart.displaySpecialty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (chart.patient.attendingDoctorName.isNotBlank()) {
                    Text(
                        chart.patient.attendingDoctorName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live NEWS2 + Clinical Flags Preview
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    News2Badge(previewAssessment.totalScore, gcs)
                    if (previewAssessment.flags.isNotEmpty()) {
                        Text(
                            previewAssessment.flags.first(),
                            style = MaterialTheme.typography.labelMedium,
                            color = ClinicalPalette.criticalFg
                        )
                    }
                }

                // Primary Ward Vitals Row 1: BP Systolic / Diastolic
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sbp,
                        onValueChange = { sbp = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("BP Sys") },
                        placeholder = { Text(last?.bpSystolic?.toString() ?: "120") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = moveTo(dbpFocus),
                        singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(sbpFocus)
                    )
                    OutlinedTextField(
                        value = dbp,
                        onValueChange = { dbp = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("BP Dia") },
                        placeholder = { Text(last?.bpDiastolic?.toString() ?: "80") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = moveTo(hrFocus),
                        singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(dbpFocus)
                    )
                }

                // Primary Ward Vitals Row 2: Pulse & SpO2
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hr,
                        onValueChange = { hr = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Pulse (HR)") },
                        placeholder = { Text(last?.heartRate?.toString() ?: "80") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = moveTo(spo2Focus),
                        singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(hrFocus)
                    )
                    OutlinedTextField(
                        value = spo2,
                        onValueChange = { spo2 = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("SpO2 %") },
                        placeholder = { Text(last?.spo2?.toString() ?: "98") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = if (showOptional) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = if (showOptional) {
                            moveTo(tempFocus)
                        } else {
                            KeyboardActions(
                                onNext = { focusManager.clearFocus() },
                                onDone = { focusManager.clearFocus() }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(spo2Focus)
                    )
                }

                // O2 Support quick chips
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(OxygenSupport.ROOM_AIR, OxygenSupport.NASAL_CANNULA, OxygenSupport.FACE_MASK, OxygenSupport.NON_REBREATHER).forEach { o2 ->
                        FilterChip(
                            selected = o2Support == o2,
                            onClick = { o2Support = o2 },
                            label = {
                                Text(
                                    when (o2) {
                                        OxygenSupport.ROOM_AIR -> "Room Air"
                                        OxygenSupport.NASAL_CANNULA -> "Nasal Cannula"
                                        OxygenSupport.FACE_MASK -> "Mask"
                                        else -> "NRB"
                                    }
                                )
                            }
                        )
                    }
                }

                // Ward GCS Quick Selector (15 / 14 / 13 / 12 / 10 DCL / Custom)
                WardGcsSelector(selectedGcs = gcs, onSelectGcs = { gcs = it })

                // Paper Charted Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Copied to Paper Vitals Sheet", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = paperCharted, onCheckedChange = { paperCharted = it })
                }

                // Expandable Optional Vitals (Temp, RBS, RR, Pain, Time, Notes)
                TextButton(onClick = { showOptional = !showOptional }) {
                    Icon(if (showOptional) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showOptional) "Hide Extra Vitals" else "Optional: Temp • RBS • RR • Time")
                }

                AnimatedVisibility(visible = showOptional) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = temp,
                                onValueChange = { temp = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                label = { Text("Temp °C") },
                                placeholder = { Text("36.8") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                keyboardActions = moveTo(rbsFocus),
                                singleLine = true,
                                modifier = Modifier.weight(1f).focusRequester(tempFocus)
                            )
                            OutlinedTextField(
                                value = rbs,
                                onValueChange = { rbs = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("RBS") },
                                placeholder = { Text("mg/dL") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                keyboardActions = moveTo(rrFocus),
                                singleLine = true,
                                modifier = Modifier.weight(1f).focusRequester(rbsFocus)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rr,
                                onValueChange = { rr = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("RR /min") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                keyboardActions = moveTo(painFocus),
                                singleLine = true,
                                modifier = Modifier.weight(1f).focusRequester(rrFocus)
                            )
                            OutlinedTextField(
                                value = pain,
                                onValueChange = { pain = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("Pain 0–10") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                keyboardActions = moveTo(notesFocus),
                                singleLine = true,
                                modifier = Modifier.weight(1f).focusRequester(painFocus)
                            )
                        }
                        ClinicalTimeInputRow(
                            label = "Reading Time",
                            timeText = timeText,
                            onTimeChange = { timeText = it }
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Note (e.g. UOP, drain, symptom)") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(notesFocus)
                        )
                    }
                }
            }
        },
        confirmButton = {
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val hasAny = sbp.isNotBlank() || hr.isNotBlank() || spo2.isNotBlank() || temp.isNotBlank() || rbs.isNotBlank() || gcs < 15
                if (nextRoomButtonLabel != null && onSaveAndNext != null) {
                    TextButton(
                        enabled = hasAny,
                        onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onSaveAndNext(buildVital())
                        }
                    ) { Text(nextRoomButtonLabel) }
                }
                TextButton(
                    enabled = hasAny,
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onSave(buildVital())
                    }
                ) { Text("Save") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Quick Complaint / Clinical Event Dialog with Start/End Time and customizable quick-symptom presets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickEventDialog(
    patient: PatientEntity,
    customEventPresets: List<String>,
    onAddCustomPreset: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ClinicalEventEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf(EventType.COMPLAINT) }
    var severity by remember { mutableStateOf(EventSeverity.INFO) }
    var startTime by remember { mutableStateOf(ClinicalTimeUtils.formatTime24(System.currentTimeMillis())) }
    var endTime by remember { mutableStateOf("") }
    var showAddPreset by remember { mutableStateOf(false) }
    var newPreset by remember { mutableStateOf("") }

    val builtInPresets = listOf(
        "Chest Pain", "Dyspnea", "BP Spike", "Hypotension", "Fever",
        "Hypoglycemia", "Post-Op Pain", "Vomiting", "Bleeding", "Oliguria", "DCL / Confusion"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Room ${patient.roomNumber} — Log Event") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Quick Symptoms / Events", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (builtInPresets + customEventPresets).distinct().forEach { preset ->
                        FilterChip(
                            selected = title == preset,
                            onClick = { title = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = showAddPreset,
                        onClick = { showAddPreset = !showAddPreset },
                        label = { Text("+ Custom") }
                    )
                }

                if (showAddPreset) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newPreset,
                            onValueChange = { newPreset = it },
                            label = { Text("New Quick Event") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (newPreset.isNotBlank()) {
                                onAddCustomPreset(newPreset.trim())
                                title = newPreset.trim()
                                newPreset = ""
                                showAddPreset = false
                            }
                        }) { Text("Add") }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event / Complaint Title*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Details / Assessment / Action Taken") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.label) }
                        )
                    }
                }

                ClinicalTimeInputRow(
                    label = "Event Start Time",
                    timeText = startTime,
                    onTimeChange = { startTime = it }
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = { Text("End Time (optional, e.g. 16:30)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val st = ClinicalTimeUtils.parseClinicalTime(startTime, now) ?: now
                    val en = ClinicalTimeUtils.parseEndTimeAfter(endTime, st, now)
                    onSave(
                        ClinicalEventEntity(
                            patientId = patient.id,
                            eventType = eventType,
                            severity = severity,
                            title = title.trim(),
                            details = details.trim(),
                            createdAt = st,
                            endAt = en
                        )
                    )
                }
            ) { Text("Save Event") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Doctor Call & Round Visit Order Dispatcher:
 * Log WHO you called (Consultant / Resident), WHEN, WHAT they said, AND instantly dispatch
 * multiple resulting orders straight into Drug Sheet, Once Sheet, Lab/Rad/Blood/Consult, and Tasks!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoctorCallDispatcherDialog(
    patient: PatientEntity,
    doctors: List<DoctorEntity>,
    onDismiss: () -> Unit,
    onSave: (
        eventType: EventType,
        severity: EventSeverity,
        title: String,
        details: String,
        contactedPerson: String,
        contactMode: String,
        doctorResponse: String,
        orders: List<DispatchedOrderDraft>
    ) -> Unit
) {
    var eventType by remember { mutableStateOf(EventType.DOCTOR_CALL) }
    var contactedPerson by remember {
        mutableStateOf(patient.attendingDoctorName.ifBlank { patient.residentName })
    }
    var contactMode by remember { mutableStateOf("Phone Call") }
    var severity by remember { mutableStateOf(EventSeverity.WARNING) }
    var reason by remember { mutableStateOf("") }
    var response by remember { mutableStateOf("") }

    val queuedOrders = remember { mutableStateListOf<DispatchedOrderDraft>() }
    var orderKind by remember { mutableStateOf("DRUG") } // DRUG, ONCE, LAB, RAD, BLOOD, CONSULT, TASK
    var orderPrimary by remember { mutableStateOf("") }
    var orderDose by remember { mutableStateOf("") }
    var orderFreq by remember { mutableStateOf("q12h") }
    var orderDueMin by remember { mutableStateOf("60") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Room ${patient.roomNumber} — Doctor Contact") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = eventType == EventType.DOCTOR_CALL,
                        onClick = {
                            eventType = EventType.DOCTOR_CALL
                            contactMode = "Phone Call"
                        },
                        label = { Text("Phone / Call") }
                    )
                    FilterChip(
                        selected = eventType == EventType.DOCTOR_VISIT,
                        onClick = {
                            eventType = EventType.DOCTOR_VISIT
                            contactMode = "In-Person Round"
                        },
                        label = { Text("Doctor Round Visit") }
                    )
                }

                // Quick pick Attending or Resident
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (patient.attendingDoctorName.isNotBlank()) {
                        FilterChip(
                            selected = contactedPerson == patient.attendingDoctorName,
                            onClick = { contactedPerson = patient.attendingDoctorName },
                            label = { Text("Attending: ${patient.attendingDoctorName}") }
                        )
                    }
                    if (patient.residentName.isNotBlank()) {
                        FilterChip(
                            selected = contactedPerson == patient.residentName,
                            onClick = { contactedPerson = patient.residentName },
                            label = { Text("Resident: ${patient.residentName}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = contactedPerson,
                    onValueChange = { contactedPerson = it },
                    label = { Text("Doctor / Resident Name*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Complication Reported") },
                    placeholder = { Text("e.g. BP 170/100 + chest tightness") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = response,
                    onValueChange = { response = it },
                    label = { Text("Doctor's Response / Verbal Orders") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text(
                    "Instant Order Dispatcher (routes straight to sheets!)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        "DRUG" to "Drug Sheet",
                        "ONCE" to "Once Sheet",
                        "LAB" to "Lab",
                        "RAD" to "Radiology",
                        "BLOOD" to "Blood",
                        "CONSULT" to "Consult",
                        "TASK" to "Follow-Up"
                    ).forEach { (k, lbl) ->
                        FilterChip(
                            selected = orderKind == k,
                            onClick = { orderKind = k },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = orderPrimary,
                    onValueChange = { orderPrimary = it },
                    label = {
                        Text(
                            when (orderKind) {
                                "DRUG" -> "Drug Name (e.g. Ceftriaxone)"
                                "ONCE" -> "Once Drug (e.g. Lasix)"
                                "LAB" -> "Lab Test (e.g. CBC + Troponin)"
                                "RAD" -> "Imaging (e.g. Portable CXR / ECG)"
                                "BLOOD" -> "Blood Request (e.g. 2 Units PRBCs)"
                                "CONSULT" -> "Consult Specialty (e.g. Cardiology Consult)"
                                else -> "Reminder (e.g. Recheck BP in 1h)"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (orderKind == "DRUG" || orderKind == "ONCE") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = orderDose,
                            onValueChange = { orderDose = it },
                            label = { Text("Dose + Route") },
                            placeholder = { Text("40mg IV") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (orderKind == "DRUG") {
                            OutlinedTextField(
                                value = orderFreq,
                                onValueChange = { orderFreq = it },
                                label = { Text("Freq") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                } else if (orderKind == "TASK") {
                    OutlinedTextField(
                        value = orderDueMin,
                        onValueChange = { orderDueMin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Remind after (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedButton(
                    enabled = orderPrimary.isNotBlank(),
                    onClick = {
                        val draft = when (orderKind) {
                            "DRUG" -> DispatchedOrderDraft.DrugSheet(orderPrimary.trim(), orderDose.trim(), "IV", orderFreq.trim())
                            "ONCE" -> DispatchedOrderDraft.OnceSheet(orderPrimary.trim(), orderDose.trim(), "IV")
                            "LAB" -> DispatchedOrderDraft.ClinicalRequest(OrderCategory.LAB, orderPrimary.trim(), urgency = OrderUrgency.URGENT)
                            "RAD" -> DispatchedOrderDraft.ClinicalRequest(OrderCategory.RADIOLOGY, orderPrimary.trim(), urgency = OrderUrgency.URGENT)
                            "BLOOD" -> DispatchedOrderDraft.ClinicalRequest(OrderCategory.BLOOD, orderPrimary.trim(), urgency = OrderUrgency.URGENT)
                            "CONSULT" -> DispatchedOrderDraft.ClinicalRequest(OrderCategory.CONSULT, orderPrimary.trim(), urgency = OrderUrgency.URGENT)
                            else -> DispatchedOrderDraft.MonitoringTask(
                                title = orderPrimary.trim(),
                                category = TaskCategory.VITALS_FOLLOWUP,
                                dueInMinutes = orderDueMin.toIntOrNull() ?: 60,
                                isUrgent = true
                            )
                        }
                        queuedOrders.add(draft)
                        orderPrimary = ""
                        orderDose = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Queue Order (${queuedOrders.size})")
                }

                if (queuedOrders.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        queuedOrders.forEachIndexed { i, item ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        when (item) {
                                            is DispatchedOrderDraft.DrugSheet -> "Drug Sheet: ${item.drugName} ${item.dose} ${item.frequency}"
                                            is DispatchedOrderDraft.OnceSheet -> "Once Sheet: ${item.drugName} ${item.dose}"
                                            is DispatchedOrderDraft.ClinicalRequest -> "${item.category.shortLabel}: ${item.title}"
                                            is DispatchedOrderDraft.MonitoringTask -> "Follow-Up: ${item.title}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { queuedOrders.removeAt(i) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = contactedPerson.isNotBlank(),
                onClick = {
                    val autoTitle = reason.trim().ifBlank {
                        if (eventType == EventType.DOCTOR_VISIT) "Doctor Round — $contactedPerson"
                        else "Called $contactedPerson"
                    }
                    onSave(
                        eventType,
                        severity,
                        autoTitle,
                        reason.trim(),
                        contactedPerson.trim(),
                        contactMode,
                        response.trim(),
                        queuedOrders.toList()
                    )
                }
            ) { Text("Save & Dispatch") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
