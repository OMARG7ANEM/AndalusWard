package com.andalushospital.warddoctor.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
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
import com.andalushospital.warddoctor.ui.components.ClinicalDoctorSelectField
import com.andalushospital.warddoctor.ui.components.ClinicalFloatSliderField
import com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField
import com.andalushospital.warddoctor.ui.components.ClinicalPainSlider
import com.andalushospital.warddoctor.ui.components.ClinicalSelectDropdown
import com.andalushospital.warddoctor.ui.components.ClinicalSpecialtySelectField
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.ObGynClerkingCard
import com.andalushospital.warddoctor.ui.components.ObGynDraftState
import com.andalushospital.warddoctor.ui.components.WardGcsSelector
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import java.util.Locale
import kotlin.math.roundToInt

private val BLOOD_GROUP_OPTIONS = listOf("", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")

/**
 * 1-Tap Comprehensive Manual Patient Editor:
 * Lets the doctor freely edit EVERY patient detail (Room, Name, Age Slider, Gender, Specialty Select Menu,
 * Attending Consultant + Phone, Resident Doctor with Today's On-Call 1-tap option + Phone, Diagnosis,
 * Care Status Select Menu, Acuity, Blood Group/Rh Select Menu, Allergies, Comorbidities, Lines/Drains & Safety Flags).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPatientProfileDialog(
    patient: PatientEntity,
    floor: FloorConfigEntity,
    availableRoomsForTransfer: List<Int>,
    doctors: List<DoctorEntity>,
    customSpecialties: List<String>,
    onAddCustomSpecialty: (String) -> Unit,
    onDismiss: () -> Unit,
    onSavePatient: (PatientEntity) -> Unit,
    onTransferRoom: (Int) -> Unit
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current

    val roomOptions = remember(patient.roomNumber, availableRoomsForTransfer) {
        (listOf(patient.roomNumber) + availableRoomsForTransfer).distinct().sorted()
    }
    var selectedRoom by remember(patient.id) { mutableIntStateOf(patient.roomNumber) }
    var fullName by remember(patient.id) { mutableStateOf(patient.fullName) }
    var age by remember(patient.id) { mutableStateOf(patient.age.takeIf { it > 0 }) }
    var gender by remember(patient.id) { mutableStateOf(patient.gender) }
    var mrn by remember(patient.id) { mutableStateOf(patient.mrn) }
    var specialty by remember(patient.id) { mutableStateOf(patient.specialty) }
    var customSpec by remember(patient.id) { mutableStateOf(patient.customSpecialtyLabel) }
    var attendingName by remember(patient.id) { mutableStateOf(patient.attendingDoctorName) }
    var attendingPhone by remember(patient.id) { mutableStateOf(patient.attendingDoctorPhone) }
    var residentName by remember(patient.id) { mutableStateOf(patient.residentName) }
    var residentPhone by remember(patient.id) { mutableStateOf(patient.residentPhone) }
    var diagnosis by remember(patient.id) { mutableStateOf(patient.primaryDiagnosis) }
    var careStatus by remember(patient.id) { mutableStateOf(patient.careStatus) }
    var acuity by remember(patient.id) { mutableStateOf(patient.acuity) }
    var bloodGroupRh by remember(patient.id) { mutableStateOf(patient.bloodGroupRh) }
    var allergies by remember(patient.id) { mutableStateOf(patient.allergies) }
    var comorbidities by remember(patient.id) { mutableStateOf(patient.comorbidities) }
    var ivAccess by remember(patient.id) { mutableStateOf(patient.ivAccess) }
    var foleyCatheter by remember(patient.id) { mutableStateOf(patient.foleyCatheter) }
    var drainsNotes by remember(patient.id) { mutableStateOf(patient.drainsNotes) }
    var isNpo by remember(patient.id) { mutableStateOf(patient.isNpo) }
    var isPostIcu by remember(patient.id) { mutableStateOf(patient.isPostIcu) }
    var isOnAnticoag by remember(patient.id) { mutableStateOf(patient.isOnAnticoagulant) }
    var isFallRisk by remember(patient.id) { mutableStateOf(patient.isFallRisk) }
    var isIsolation by remember(patient.id) { mutableStateOf(patient.isIsolation) }
    var showMoreClinical by remember(patient.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (ar) "تعديل بيانات المريض — غرفة ${patient.roomNumber}"
                    else "Edit Patient Details — Room ${patient.roomNumber}",
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    if (ar) "عدّل أي تفصيلة بحرية: الاستشاري، النائب، التشخيص، التخصص، أو العلامات"
                    else "Freely edit any detail: Consultant, Resident, Diagnosis, Specialty, or flags",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Room Select Menu + MRN
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ClinicalSelectDropdown(
                        label = if (ar) "الغرفة" else "Room",
                        options = roomOptions,
                        selected = selectedRoom,
                        onSelect = { selectedRoom = it },
                        optionLabel = { rm ->
                            if (rm == patient.roomNumber) "$rm (${if (ar) "الحالية" else "Current"})" else "$rm"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrn,
                        onValueChange = { mrn = it },
                        label = { Text("MRN") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Full Name
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (ar) "اسم المريض الكامل*" else "Patient Full Name*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Age Slider (with tap-to-type override!) + Gender Segmented Toggle
                ClinicalIntSliderField(
                    label = if (ar) "السن" else "Age",
                    value = age ?: 45,
                    onValueChange = { age = it },
                    range = 0..100,
                    step = 1,
                    unit = if (ar) "سنة" else "yrs",
                    isUnset = age == null,
                    showClearButton = true,
                    onClear = { age = null }
                )

                ExpressiveConnectedToggleRow(
                    labels = Gender.entries.map { L10n.t(it.label) },
                    selectedIndex = Gender.entries.indexOf(gender).coerceAtLeast(0),
                    onSelect = { gender = Gender.entries[it] }
                )

                // Specialty Select Menu (+ saved custom specialties chips if any)
                ClinicalSpecialtySelectField(
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSpecialtyChange = { sp ->
                        specialty = sp
                        if (sp != Specialty.OTHER) customSpec = ""
                        if (sp == Specialty.POST_ICU) isPostIcu = true
                    },
                    onCustomLabelChange = { customSpec = it }
                )
                if (customSpecialties.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customSpecialties.forEach { lbl ->
                            FilterChip(
                                selected = specialty == Specialty.OTHER && customSpec == lbl,
                                onClick = {
                                    specialty = Specialty.OTHER
                                    customSpec = lbl
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Attending Consultant Smart Select Menu + Phone
                ClinicalDoctorSelectField(
                    label = if (ar) "الاستشاري / الطبيب المعالج" else "Attending Consultant",
                    value = attendingName,
                    onValueChange = { attendingName = it },
                    doctors = doctors,
                    role = DoctorRole.CONSULTANT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSelectDoctorWithPhone = { name, phone ->
                        attendingName = name
                        if (phone.isNotBlank()) attendingPhone = phone
                    },
                    placeholder = if (ar) "أ.د/ ... أو اختر من القائمة" else "Dr. ... or pick from roster"
                )

                // Resident Smart Select Menu (with Today's On-Call Resident vs Paper Resident 1-tap choice!)
                ClinicalDoctorSelectField(
                    label = if (ar) "النائب المسؤول (Resident)" else "Resident Doctor",
                    value = residentName,
                    onValueChange = { residentName = it },
                    doctors = doctors,
                    role = DoctorRole.RESIDENT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    paperSignedResidentName = patient.residentName.takeIf { it.isNotBlank() },
                    onSelectDoctorWithPhone = { name, phone ->
                        residentName = name
                        if (phone.isNotBlank()) residentPhone = phone
                    },
                    placeholder = if (ar) "د/ ... أو اختر نائب اليوم" else "Dr. ... or pick today's resident"
                )

                // Primary Diagnosis
                OutlinedTextField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it },
                    label = { Text(if (ar) "التشخيص الرئيسي" else "Working Diagnosis") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Care Status Select Menu + Acuity Segmented Control
                ClinicalSelectDropdown(
                    label = if (ar) "حالة ومكان المريض" else "Care Status / Pathway",
                    options = CareStatus.entries.filter { it != CareStatus.DISCHARGED },
                    selected = careStatus.takeIf { it != CareStatus.DISCHARGED } ?: CareStatus.ADMITTED,
                    onSelect = { st ->
                        careStatus = st
                        if (st == CareStatus.POST_ICU) isPostIcu = true
                    },
                    optionLabel = { L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )

                ExpressiveConnectedToggleRow(
                    labels = AcuityLevel.entries.map { L10n.t(it.label) },
                    selectedIndex = AcuityLevel.entries.indexOf(acuity).coerceAtLeast(0),
                    onSelect = { acuity = AcuityLevel.entries[it] }
                )

                // Safety Flags
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = isNpo, onClick = { isNpo = !isNpo }, label = { Text("NPO") })
                    FilterChip(selected = isPostIcu, onClick = { isPostIcu = !isPostIcu }, label = { Text("Post-ICU") })
                    FilterChip(selected = isOnAnticoag, onClick = { isOnAnticoag = !isOnAnticoag }, label = { Text(if (ar) "مضاد تجلط" else "Anticoag") })
                    FilterChip(selected = isFallRisk, onClick = { isFallRisk = !isFallRisk }, label = { Text(if (ar) "خطر سقوط" else "Fall Risk") })
                    FilterChip(selected = isIsolation, onClick = { isIsolation = !isIsolation }, label = { Text(if (ar) "عزل" else "Isolation") })
                }

                // Expandable Extra Clinical Details (Phones, Blood/Rh, Allergies, Comorbidities, Lines)
                TextButton(onClick = { showMoreClinical = !showMoreClinical }) {
                    Icon(if (showMoreClinical) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (showMoreClinical) (if (ar) "إخفاء التفاصيل الإضافية" else "Hide Extra Details")
                        else (if (ar) "أرقام التليفون • الفصيلة • الحساسية • الوصلات" else "Phones • Blood/Rh • Allergies • Lines")
                    )
                }

                AnimatedVisibility(visible = showMoreClinical) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attendingPhone,
                                onValueChange = { attendingPhone = it },
                                label = { Text(if (ar) "تليفون الاستشاري" else "Consultant Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = residentPhone,
                                onValueChange = { residentPhone = it },
                                label = { Text(if (ar) "تليفون النائب" else "Resident Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ClinicalSelectDropdown(
                            label = if (ar) "فصيلة الدم و Rh" else "Blood Group / Rh",
                            options = BLOOD_GROUP_OPTIONS,
                            selected = if (bloodGroupRh in BLOOD_GROUP_OPTIONS) bloodGroupRh else "",
                            onSelect = { bloodGroupRh = it },
                            optionLabel = { it.ifBlank { if (ar) "غير محددة" else "Not recorded" } },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = allergies,
                            onValueChange = { allergies = it },
                            label = { Text(if (ar) "الحساسية (Allergies)" else "Allergies") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = comorbidities,
                            onValueChange = { comorbidities = it },
                            label = { Text(if (ar) "الأمراض المزمنة (HTN, DM...)" else "Comorbidities") },
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ivAccess,
                                onValueChange = { ivAccess = it },
                                label = { Text(if (ar) "كانيولا / IV" else "IV Access") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = foleyCatheter,
                                onValueChange = { foleyCatheter = it },
                                label = { Text(if (ar) "قسطرة بول" else "Foley / U.C") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = drainsNotes,
                            onValueChange = { drainsNotes = it },
                            label = { Text(if (ar) "الدرنقات / Ryle / ملاحظات" else "Drains / Ryle / Tubes") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = fullName.isNotBlank(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (specialty == Specialty.OTHER && customSpec.isNotBlank() && customSpec !in customSpecialties) {
                        onAddCustomSpecialty(customSpec.trim())
                    }
                    val updated = patient.copy(
                        fullName = fullName.trim(),
                        age = age ?: 0,
                        gender = gender,
                        mrn = mrn.trim(),
                        specialty = specialty,
                        customSpecialtyLabel = if (specialty == Specialty.OTHER) customSpec.trim() else "",
                        attendingDoctorName = attendingName.trim(),
                        attendingDoctorPhone = attendingPhone.trim(),
                        residentName = residentName.trim(),
                        residentPhone = residentPhone.trim(),
                        primaryDiagnosis = diagnosis.trim(),
                        careStatus = careStatus,
                        acuity = acuity,
                        bloodGroupRh = bloodGroupRh.trim(),
                        allergies = allergies.trim(),
                        comorbidities = comorbidities.trim(),
                        ivAccess = ivAccess.trim(),
                        foleyCatheter = foleyCatheter.trim(),
                        drainsNotes = drainsNotes.trim(),
                        isNpo = isNpo,
                        isPostIcu = isPostIcu,
                        isOnAnticoagulant = isOnAnticoag,
                        isFallRisk = isFallRisk,
                        isIsolation = isIsolation
                    )
                    onSavePatient(updated)
                    if (selectedRoom != patient.roomNumber) {
                        onTransferRoom(selectedRoom)
                    }
                }
            ) { Text(if (ar) "حفظ التعديلات" else "Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Clean, progressive-disclosure Admit Patient Dialog upgraded with Material 3 Select Menus,
 * Age Slider, Smart Consultant/Resident pickers (with Today's On-Call 1-tap choice), and zero chip clutter.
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
    val ar = L10n.isArabic
    var selectedRoom by remember { mutableStateOf(preselectedRoom ?: availableRooms.firstOrNull()) }
    var fullName by remember { mutableStateOf("") }
    var age by remember { mutableStateOf<Int?>(null) }
    var gender by remember { mutableStateOf(Gender.MALE) }
    var specialty by remember { mutableStateOf(Specialty.INTERNAL_MEDICINE) }
    var customSpec by remember { mutableStateOf("") }
    var isPostIcu by remember { mutableStateOf(false) }
    var careStatus by remember { mutableStateOf(CareStatus.ADMITTED) }
    var acuity by remember { mutableStateOf(AcuityLevel.STABLE) }
    var attendingName by remember { mutableStateOf("") }
    var attendingPhone by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var residentPhone by remember { mutableStateOf("") }
    var diagnosis by remember { mutableStateOf("") }
    var allergies by remember { mutableStateOf("") }
    var isNpo by remember { mutableStateOf(false) }
    var admittedTimeText by remember { mutableStateOf(ClinicalTimeUtils.formatTime24(System.currentTimeMillis())) }
    var chiefComplaint by remember { mutableStateOf("") }
    var selectedCustomTags by remember { mutableStateOf(setOf<String>()) }
    var showMoreDetails by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }
    var showNewTag by remember { mutableStateOf(false) }
    var obDraft by remember { mutableStateOf(ObGynDraftState()) }
    var showObForFemale by remember { mutableStateOf(false) }
    val isObCase = specialty == Specialty.OB_GYN ||
        customSpec.contains("ob", ignoreCase = true) ||
        customSpec.contains("gyn", ignoreCase = true) ||
        customSpec.contains("نسا", ignoreCase = true) ||
        (gender == Gender.FEMALE && showObForFemale)

    val suggestedResident = remember(doctors, specialty, customSpec) {
        doctors.firstOrNull {
            it.role == DoctorRole.RESIDENT && it.isOnDutyToday &&
                (if (customSpec.isNotBlank()) it.displaySpecialty.equals(customSpec, true) else it.specialty == specialty)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Admit Patient — ${floor.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availableRooms.isEmpty()) {
                    Text(
                        "All ${floor.roomCount} rooms on ${floor.title} are currently occupied. Discharge a room first.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    ClinicalSelectDropdown(
                        label = if (ar) "رقم الغرفة المتاحة" else "Room Number",
                        options = availableRooms,
                        selected = selectedRoom ?: availableRooms.first(),
                        onSelect = { selectedRoom = it },
                        optionLabel = { rm -> if (ar) "غرفة $rm" else "Room $rm" },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Patient Full Name (Arabic or English)*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Age Slider (tap badge or keyboard icon to type exact age!)
                ClinicalIntSliderField(
                    label = if (ar) "السن" else "Age",
                    value = age ?: 45,
                    onValueChange = { age = it },
                    range = 0..100,
                    step = 1,
                    unit = if (ar) "سنة" else "yrs",
                    isUnset = age == null,
                    showClearButton = true,
                    onClear = { age = null }
                )

                ExpressiveConnectedToggleRow(
                    labels = Gender.entries.map { L10n.t(it.label) },
                    selectedIndex = Gender.entries.indexOf(gender).coerceAtLeast(0),
                    onSelect = { gender = Gender.entries[it] }
                )

                // Specialty Select Menu (+ custom specialties quick chips)
                ClinicalSpecialtySelectField(
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSpecialtyChange = { sp ->
                        specialty = sp
                        if (sp != Specialty.OTHER) customSpec = ""
                        if (sp == Specialty.POST_ICU) isPostIcu = true
                        if (sp == Specialty.OB_GYN) gender = Gender.FEMALE
                    },
                    onCustomLabelChange = { customSpec = it }
                )
                if (customSpecialties.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customSpecialties.forEach { lbl ->
                            FilterChip(
                                selected = specialty == Specialty.OTHER && customSpec == lbl,
                                onClick = {
                                    specialty = Specialty.OTHER
                                    customSpec = lbl
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // OB / GYN Dedicated Clerking Card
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Smart Attending Consultant Select Menu + Free Typing
                ClinicalDoctorSelectField(
                    label = if (ar) "الاستشاري / الطبيب المعالج (د.)" else "Attending Consultant (Dr.)",
                    value = attendingName,
                    onValueChange = { attendingName = it },
                    doctors = doctors,
                    role = DoctorRole.CONSULTANT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSelectDoctorWithPhone = { name, phone ->
                        attendingName = name
                        attendingPhone = phone
                    },
                    placeholder = if (ar) "أ.د/ ... أو اختر من القائمة" else "Select or type consultant"
                )

                // Smart Resident Select Menu with 1-tap Today's On-Call Resident chip!
                ClinicalDoctorSelectField(
                    label = if (ar) "النائب المسؤول (Resident)" else "Resident / Sign-Under",
                    value = residentName,
                    onValueChange = { residentName = it },
                    doctors = doctors,
                    role = DoctorRole.RESIDENT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSelectDoctorWithPhone = { name, phone ->
                        residentName = name
                        residentPhone = phone
                    },
                    placeholder = suggestedResident?.let {
                        if (ar) "نائب اليوم: ${it.name}" else "Today's on-call: ${it.name}"
                    } ?: (if (ar) "اسم النائب" else "Resident name")
                )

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

                // Care Status Select Menu + Acuity Segmented Control
                ClinicalSelectDropdown(
                    label = if (ar) "حالة ومكان المريض" else "Status / Location",
                    options = listOf(CareStatus.ADMITTED, CareStatus.FROM_ER, CareStatus.POST_ICU, CareStatus.PRE_OP, CareStatus.POST_OP),
                    selected = careStatus,
                    onSelect = { st ->
                        careStatus = st
                        if (st == CareStatus.POST_ICU) isPostIcu = true
                    },
                    optionLabel = { L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )

                ExpressiveConnectedToggleRow(
                    labels = AcuityLevel.entries.map { L10n.t(it.label) },
                    selectedIndex = AcuityLevel.entries.indexOf(acuity).coerceAtLeast(0),
                    onSelect = { acuity = AcuityLevel.entries[it] }
                )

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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = chiefComplaint,
                            onValueChange = { chiefComplaint = it },
                            label = { Text("Chief Complaint / Brief History") },
                            minLines = 2,
                            shape = RoundedCornerShape(14.dp),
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
                                    shape = RoundedCornerShape(14.dp),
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
                    if (specialty == Specialty.OTHER && customSpec.isNotBlank() && customSpec !in customSpecialties) {
                        onAddCustomSpecialty(customSpec.trim())
                    }
                    val finalRes = residentName.trim().ifBlank { suggestedResident?.name.orEmpty() }
                    val finalResPhone = residentPhone.trim().ifBlank {
                        suggestedResident?.takeIf { it.name == finalRes }?.phone.orEmpty()
                    }
                    onAdmit(
                        PatientEntity(
                            floorNumber = floor.floorNumber,
                            roomNumber = selectedRoom!!,
                            fullName = fullName.trim(),
                            age = age ?: 0,
                            gender = gender,
                            specialty = specialty,
                            customSpecialtyLabel = if (specialty == Specialty.OTHER) customSpec.trim() else "",
                            isPostIcu = isPostIcu,
                            attendingDoctorName = attendingName.trim(),
                            attendingDoctorPhone = attendingPhone.trim(),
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
 * Ultra-fast Al-Andalus Ward Vitals Entry & Edit Dialog:
 * - Supports BOTH new recording and editing an existing vital reading (`existingVital != null`).
 * - Instant segmented toggle between Fast Numeric Keypad and Interactive Tactile Sliders for BP, Pulse & SpO2.
 * - O2 Support Select Menu + O2 Flow Rate Slider (1–15 L/min), Ward GCS quick pills, and optional Sliders for Temp, RR & Pain (0–10).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickVitalsDialog(
    chart: PatientFullChart,
    onDismiss: () -> Unit,
    onSave: (VitalSignEntity) -> Unit,
    nextRoomButtonLabel: String? = null,
    onSaveAndNext: ((VitalSignEntity) -> Unit)? = null,
    existingVital: VitalSignEntity? = null
) {
    val ar = L10n.isArabic
    val isEditing = existingVital != null
    val last = chart.latestVital
    val initKey = existingVital?.id ?: -chart.patient.id

    var inputMode by remember(initKey) { mutableIntStateOf(0) } // 0 = Fast Keypad, 1 = Sliders
    var sbp by remember(initKey) { mutableStateOf(existingVital?.bpSystolic?.toString().orEmpty()) }
    var dbp by remember(initKey) { mutableStateOf(existingVital?.bpDiastolic?.toString().orEmpty()) }
    var hr by remember(initKey) { mutableStateOf(existingVital?.heartRate?.toString().orEmpty()) }
    var spo2 by remember(initKey) { mutableStateOf(existingVital?.spo2?.toString().orEmpty()) }
    var o2Support by remember(initKey) { mutableStateOf(existingVital?.oxygenSupport ?: last?.oxygenSupport ?: OxygenSupport.ROOM_AIR) }
    var o2Liters by remember(initKey) { mutableStateOf(existingVital?.oxygenLiters ?: last?.oxygenLiters) }
    var gcs by remember(initKey) { mutableStateOf(existingVital?.gcs ?: last?.gcs ?: 15) }
    var temp by remember(initKey) { mutableStateOf(existingVital?.temperature?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()) }
    var rbs by remember(initKey) { mutableStateOf(existingVital?.rbs?.toString().orEmpty()) }
    var rr by remember(initKey) { mutableStateOf(existingVital?.respiratoryRate?.toString().orEmpty()) }
    var pain by remember(initKey) { mutableStateOf(existingVital?.painScore) }
    var notes by remember(initKey) { mutableStateOf(existingVital?.notes.orEmpty()) }
    var timeText by remember(initKey) {
        mutableStateOf(ClinicalTimeUtils.formatTime24(existingVital?.recordedAt ?: System.currentTimeMillis()))
    }
    var paperCharted by remember(initKey) { mutableStateOf(existingVital?.isPaperCharted ?: false) }
    var showOptional by remember(initKey) {
        mutableStateOf(
            existingVital != null && (
                existingVital.temperature != null ||
                    existingVital.rbs != null ||
                    existingVital.respiratoryRate != null ||
                    existingVital.painScore != null ||
                    existingVital.notes.isNotBlank()
                )
        )
    }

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
        val recAt = ClinicalTimeUtils.parseClinicalTime(timeText, existingVital?.recordedAt ?: now)
            ?: existingVital?.recordedAt ?: now
        return VitalSignEntity(
            id = existingVital?.id ?: 0L,
            patientId = chart.patient.id,
            recordedAt = recAt,
            bpSystolic = sbp.toIntOrNull(),
            bpDiastolic = dbp.toIntOrNull(),
            heartRate = hr.toIntOrNull(),
            spo2 = spo2.toIntOrNull(),
            oxygenSupport = o2Support,
            oxygenLiters = if (o2Support == OxygenSupport.ROOM_AIR) null else o2Liters,
            temperature = temp.toFloatOrNull(),
            respiratoryRate = rr.toIntOrNull(),
            rbs = rbs.toIntOrNull(),
            gcs = gcs,
            painScore = pain?.coerceIn(0, 10),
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

    fun moveTo(target: FocusRequester): KeyboardActions = KeyboardActions(
        onNext = { runCatching { target.requestFocus() } },
        onDone = { runCatching { target.requestFocus() } }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (isEditing) {
                        if (ar) "غرفة ${chart.patient.roomNumber} — تعديل العلامات" else "Room ${chart.patient.roomNumber} — Edit Vitals"
                    } else {
                        "Room ${chart.patient.roomNumber} — Vitals"
                    },
                    fontWeight = FontWeight.Bold
                )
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
                    .heightIn(max = 530.dp)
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

                // Segmented Mode Toggle: Fast Numeric Keypad vs Tactile Sliders!
                ExpressiveConnectedToggleRow(
                    labels = listOf(
                        if (ar) "أرقام سريعة" else "Fast Keypad",
                        if (ar) "منزلقات (Sliders)" else "Sliders"
                    ),
                    selectedIndex = inputMode,
                    onSelect = { inputMode = it }
                )

                if (inputMode == 0) {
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
                            shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).focusRequester(hrFocus)
                        )
                        OutlinedTextField(
                            value = spo2,
                            onValueChange = { spo2 = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("SpO2 %") },
                            placeholder = { Text(last?.spo2?.toString() ?: "98") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.clearFocus() },
                                onDone = { focusManager.clearFocus() }
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).focusRequester(spo2Focus)
                        )
                    }
                } else {
                    // Interactive Clinical Sliders for BP Sys, BP Dia, Pulse & SpO2
                    val sbpNum = sbp.toIntOrNull()
                    ClinicalIntSliderField(
                        label = L10n.t("BP Sys"),
                        value = sbpNum ?: (last?.bpSystolic ?: 120),
                        onValueChange = { sbp = it.toString() },
                        range = 70..230,
                        step = 5,
                        unit = "mmHg",
                        isUnset = sbpNum == null,
                        accentColor = when {
                            sbpNum != null && (sbpNum >= 160 || sbpNum <= 90) -> ClinicalPalette.criticalFg
                            sbpNum != null && sbpNum >= 140 -> ClinicalPalette.watchFg
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    val dbpNum = dbp.toIntOrNull()
                    ClinicalIntSliderField(
                        label = L10n.t("BP Dia"),
                        value = dbpNum ?: (last?.bpDiastolic ?: 80),
                        onValueChange = { dbp = it.toString() },
                        range = 40..130,
                        step = 5,
                        unit = "mmHg",
                        isUnset = dbpNum == null,
                        accentColor = if (dbpNum != null && dbpNum >= 100) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                    )
                    val hrNum = hr.toIntOrNull()
                    ClinicalIntSliderField(
                        label = L10n.t("Pulse (HR)"),
                        value = hrNum ?: (last?.heartRate ?: 80),
                        onValueChange = { hr = it.toString() },
                        range = 40..170,
                        step = 2,
                        unit = "bpm",
                        isUnset = hrNum == null,
                        accentColor = if (hrNum != null && (hrNum >= 120 || hrNum <= 50)) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                    )
                    val spo2Num = spo2.toIntOrNull()
                    ClinicalIntSliderField(
                        label = L10n.t("SpO2 %"),
                        value = spo2Num ?: (last?.spo2 ?: 98),
                        onValueChange = { spo2 = it.toString() },
                        range = 75..100,
                        step = 1,
                        unit = "%",
                        isUnset = spo2Num == null,
                        accentColor = when {
                            spo2Num != null && spo2Num < 92 -> ClinicalPalette.criticalFg
                            spo2Num != null && spo2Num < 95 -> ClinicalPalette.watchFg
                            else -> ClinicalPalette.stableFg
                        }
                    )
                }

                // O2 Support Select Menu + O2 Flow Rate Slider when supplemental O2 is chosen!
                ClinicalSelectDropdown(
                    label = if (ar) "مصدر الأكسجين" else "Oxygen Support",
                    options = OxygenSupport.entries,
                    selected = o2Support,
                    onSelect = { next ->
                        o2Support = next
                        if (next != OxygenSupport.ROOM_AIR && o2Liters == null) {
                            o2Liters = if (next == OxygenSupport.NASAL_CANNULA) 2f else 5f
                        }
                    },
                    optionLabel = { L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )
                AnimatedVisibility(visible = o2Support != OxygenSupport.ROOM_AIR) {
                    ClinicalIntSliderField(
                        label = if (ar) "معدل الأكسجين (L/min)" else "O₂ Flow Rate",
                        value = (o2Liters ?: 2f).roundToInt().coerceIn(1, 15),
                        onValueChange = { o2Liters = it.toFloat() },
                        range = 1..15,
                        step = 1,
                        unit = "L/min",
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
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

                // Expandable Optional Vitals (Temp Slider, RR Slider, RBS, Pain 0-10 Slider, Time, Notes)
                TextButton(onClick = { showOptional = !showOptional }) {
                    Icon(if (showOptional) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showOptional) "Hide Extra Vitals" else "Optional: Temp • RBS • RR • Pain • Time")
                }

                AnimatedVisibility(visible = showOptional) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tempVal = temp.toFloatOrNull()
                        ClinicalFloatSliderField(
                            label = if (ar) "الحرارة (Temp)" else "Temperature",
                            value = tempVal ?: 37.0f,
                            onValueChange = { temp = String.format(Locale.US, "%.1f", it) },
                            minValue = 35.0f,
                            maxValue = 41.5f,
                            step = 0.1f,
                            unit = "°C",
                            isUnset = tempVal == null,
                            accentColor = if (tempVal != null && tempVal >= 38.0f) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                        )

                        val rrVal = rr.toIntOrNull()
                        ClinicalIntSliderField(
                            label = if (ar) "معدل التنفس (RR)" else "Respiratory Rate",
                            value = rrVal ?: 18,
                            onValueChange = { rr = it.toString() },
                            range = 8..40,
                            step = 1,
                            unit = "/min",
                            isUnset = rrVal == null,
                            accentColor = if (rrVal != null && (rrVal >= 24 || rrVal <= 10)) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = rbs,
                            onValueChange = { rbs = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("RBS (mg/dL)") },
                            placeholder = { Text("120") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        ClinicalPainSlider(
                            painScore = pain ?: 0,
                            onPainScoreChange = { pain = it }
                        )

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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            val haptic = LocalHapticFeedback.current
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val hasAny = sbp.isNotBlank() || hr.isNotBlank() || spo2.isNotBlank() || temp.isNotBlank() || rbs.isNotBlank() || gcs < 15 || pain != null
                if (!isEditing && nextRoomButtonLabel != null && onSaveAndNext != null) {
                    TextButton(
                        enabled = hasAny,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSaveAndNext(buildVital())
                        }
                    ) { Text(nextRoomButtonLabel) }
                }
                TextButton(
                    enabled = hasAny,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(buildVital())
                    }
                ) { Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update") else "Save") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Quick Complaint / Clinical Event Dialog — supports BOTH Logging new events and Editing existing ones,
 * with Event Type Select Menu, Severity Segmented Control, and optional Contacted Doctor Picker.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickEventDialog(
    patient: PatientEntity,
    customEventPresets: List<String>,
    onAddCustomPreset: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ClinicalEventEntity) -> Unit,
    existingEvent: ClinicalEventEntity? = null,
    doctors: List<DoctorEntity> = emptyList()
) {
    val ar = L10n.isArabic
    val isEditing = existingEvent != null
    val key = existingEvent?.id ?: -patient.id

    var title by remember(key) { mutableStateOf(existingEvent?.title.orEmpty()) }
    var details by remember(key) { mutableStateOf(existingEvent?.details.orEmpty()) }
    var eventType by remember(key) { mutableStateOf(existingEvent?.eventType ?: EventType.COMPLAINT) }
    var severity by remember(key) { mutableStateOf(existingEvent?.severity ?: EventSeverity.INFO) }
    var contactedPerson by remember(key) { mutableStateOf(existingEvent?.contactedPerson.orEmpty()) }
    var doctorResponse by remember(key) { mutableStateOf(existingEvent?.doctorResponse.orEmpty()) }
    var startTime by remember(key) {
        mutableStateOf(ClinicalTimeUtils.formatTime24(existingEvent?.createdAt ?: System.currentTimeMillis()))
    }
    var endTime by remember(key) {
        mutableStateOf(existingEvent?.endAt?.let { ClinicalTimeUtils.formatTime24(it) }.orEmpty())
    }
    var showAddPreset by remember(key) { mutableStateOf(false) }
    var newPreset by remember(key) { mutableStateOf("") }

    val builtInPresets = listOf(
        "Chest Pain", "Dyspnea", "BP Spike", "Hypotension", "Fever",
        "Hypoglycemia", "Post-Op Pain", "Vomiting", "Bleeding", "Oliguria", "DCL / Confusion"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Text(
                if (isEditing) {
                    if (ar) "غرفة ${patient.roomNumber} — تعديل الحدث" else "Room ${patient.roomNumber} — Edit Event"
                } else {
                    "Room ${patient.roomNumber} — Log Event"
                }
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
                ClinicalSelectDropdown(
                    label = if (ar) "نوع الحدث" else "Event Type",
                    options = EventType.entries,
                    selected = eventType,
                    onSelect = { eventType = it },
                    optionLabel = { L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isEditing) {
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
                                shape = RoundedCornerShape(14.dp),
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
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event / Complaint Title*") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Details / Assessment / Action Taken") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                ExpressiveConnectedToggleRow(
                    labels = EventSeverity.entries.map { L10n.t(it.label) },
                    selectedIndex = EventSeverity.entries.indexOf(severity).coerceAtLeast(0),
                    onSelect = { severity = EventSeverity.entries[it] }
                )

                if (eventType in listOf(EventType.DOCTOR_CALL, EventType.DOCTOR_VISIT) || contactedPerson.isNotBlank() || doctorResponse.isNotBlank()) {
                    ClinicalDoctorSelectField(
                        label = if (ar) "الطبيب المتواصل معه" else "Contacted Doctor",
                        value = contactedPerson,
                        onValueChange = { contactedPerson = it },
                        doctors = doctors,
                        role = DoctorRole.CONSULTANT,
                        specialty = patient.specialty,
                        customSpecialtyLabel = patient.customSpecialtyLabel
                    )
                    OutlinedTextField(
                        value = doctorResponse,
                        onValueChange = { doctorResponse = it },
                        label = { Text(if (ar) "رد الطبيب / التعليمات" else "Doctor's Response") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val base = existingEvent?.createdAt ?: now
                    val st = ClinicalTimeUtils.parseClinicalTime(startTime, base) ?: base
                    val en = ClinicalTimeUtils.parseEndTimeAfter(endTime, st, now)
                    onSave(
                        (existingEvent ?: ClinicalEventEntity(patientId = patient.id, eventType = eventType, title = title.trim())).copy(
                            eventType = eventType,
                            severity = severity,
                            title = title.trim(),
                            details = details.trim(),
                            contactedPerson = contactedPerson.trim(),
                            doctorResponse = doctorResponse.trim(),
                            createdAt = st,
                            endAt = en
                        )
                    )
                }
            ) { Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update Event") else "Save Event") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Doctor Call & Round Visit Order Dispatcher upgraded with Select Menus, Doctor Roster Picker, and Reminder Slider.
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
    val ar = L10n.isArabic
    var eventType by remember { mutableStateOf(EventType.DOCTOR_CALL) }
    var contactedPerson by remember {
        mutableStateOf(patient.attendingDoctorName.ifBlank { patient.residentName })
    }
    var contactMode by remember { mutableStateOf("Phone Call") }
    var severity by remember { mutableStateOf(EventSeverity.WARNING) }
    var reason by remember { mutableStateOf("") }
    var response by remember { mutableStateOf("") }

    val queuedOrders = remember { mutableStateListOf<DispatchedOrderDraft>() }
    val orderKinds = remember {
        listOf(
            "DRUG" to "Drug Sheet",
            "ONCE" to "Once Sheet",
            "LAB" to "Lab",
            "RAD" to "Radiology",
            "BLOOD" to "Blood",
            "CONSULT" to "Consult",
            "TASK" to "Follow-Up"
        )
    }
    var orderKind by remember { mutableStateOf("DRUG") }
    var orderPrimary by remember { mutableStateOf("") }
    var orderDose by remember { mutableStateOf("") }
    var orderFreq by remember { mutableStateOf("q12h") }
    var orderDueMin by remember { mutableIntStateOf(60) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = { Text("Room ${patient.roomNumber} — Doctor Contact") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveConnectedToggleRow(
                    labels = listOf(if (ar) "مكالمة تليفون" else "Phone / Call", if (ar) "مرور دكتور" else "Doctor Round Visit"),
                    selectedIndex = if (eventType == EventType.DOCTOR_CALL) 0 else 1,
                    onSelect = { idx ->
                        if (idx == 0) {
                            eventType = EventType.DOCTOR_CALL
                            contactMode = "Phone Call"
                        } else {
                            eventType = EventType.DOCTOR_VISIT
                            contactMode = "In-Person Round"
                        }
                    }
                )

                // Quick pick Attending, Resident, or Administrative Resident Escalation (Dr. Shadad Protocol!)
                val adminRes = remember(doctors) {
                    com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findAdministrativeResident(doctors)
                }
                val responsibleRes = remember(doctors, patient.specialty, patient.customSpecialtyLabel, patient.primaryDiagnosis) {
                    com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
                        doctors = doctors,
                        specialty = patient.specialty,
                        customSpecialtyLabel = patient.customSpecialtyLabel,
                        diagnosis = patient.primaryDiagnosis
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (patient.attendingDoctorName.isNotBlank()) {
                        FilterChip(
                            selected = contactedPerson == patient.attendingDoctorName,
                            onClick = { contactedPerson = patient.attendingDoctorName },
                            label = { Text("Attending: ${patient.attendingDoctorName}") }
                        )
                    }
                    val resCandidate = patient.residentName.ifBlank { responsibleRes?.name.orEmpty() }
                    if (resCandidate.isNotBlank()) {
                        FilterChip(
                            selected = contactedPerson == resCandidate,
                            onClick = { contactedPerson = resCandidate },
                            label = { Text("Resident: $resCandidate") }
                        )
                    }
                    if (adminRes != null) {
                        FilterChip(
                            selected = contactedPerson == adminRes.name,
                            onClick = {
                                contactedPerson = adminRes.name
                                if (reason.isBlank()) {
                                    reason = if (ar) "تصعيد للنائب الإداري (عدم رد نائب التخصص)"
                                    else "Escalation to Administrative Resident (specialty resident no answer)"
                                }
                            },
                            label = {
                                Text(
                                    if (ar) "تصعيد: النائب الإداري (${adminRes.name})"
                                    else "Escalate: Admin Res (${adminRes.name})",
                                    color = ClinicalPalette.criticalFg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }

                ClinicalDoctorSelectField(
                    label = if (ar) "اسم الدكتور / النائب*" else "Doctor / Resident Name*",
                    value = contactedPerson,
                    onValueChange = { contactedPerson = it },
                    doctors = doctors,
                    role = DoctorRole.CONSULTANT,
                    specialty = patient.specialty,
                    customSpecialtyLabel = patient.customSpecialtyLabel,
                    diagnosis = patient.primaryDiagnosis
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Complication Reported") },
                    placeholder = { Text("e.g. BP 170/100 + chest tightness") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = response,
                    onValueChange = { response = it },
                    label = { Text("Doctor's Response / Verbal Orders") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text(
                    "Instant Order Dispatcher (routes straight to sheets!)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                ClinicalSelectDropdown(
                    label = if (ar) "نوع الأمر الطبي" else "Order Destination",
                    options = orderKinds,
                    selected = orderKinds.firstOrNull { it.first == orderKind } ?: orderKinds.first(),
                    onSelect = { orderKind = it.first },
                    optionLabel = { L10n.t(it.second) },
                    modifier = Modifier.fillMaxWidth()
                )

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
                    shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (orderKind == "DRUG") {
                            ClinicalSelectDropdown(
                                label = if (ar) "التكرار" else "Freq",
                                options = listOf("OD", "BD", "TDS", "QID", "q6h", "q8h", "q12h", "PRN"),
                                selected = orderFreq,
                                onSelect = { orderFreq = it },
                                optionLabel = { it },
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                } else if (orderKind == "TASK") {
                    ClinicalIntSliderField(
                        label = if (ar) "التنبيه بعد" else "Remind After",
                        value = orderDueMin,
                        onValueChange = { orderDueMin = it },
                        range = 15..240,
                        step = 15,
                        unit = if (ar) "دقيقة" else "min"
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
                                dueInMinutes = orderDueMin,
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
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                                    IconButton(onClick = { queuedOrders.removeAt(i) }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp))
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
