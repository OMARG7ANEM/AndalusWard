package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.ClinicalEventEntity
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.ClinicalTimelineBuilder
import com.andalushospital.warddoctor.domain.ObstetricCalculator
import com.andalushospital.warddoctor.domain.SbarHandoverGenerator
import com.andalushospital.warddoctor.domain.TimelineCategory
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalDoctorSelectField
import com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ClinicalSelectDropdown
import com.andalushospital.warddoctor.ui.components.ClinicalSpecialtySelectField
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressivePillTab
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.ObGynClerkingCard
import com.andalushospital.warddoctor.ui.components.ObGynDraftState
import com.andalushospital.warddoctor.ui.components.QuickActionChip
import com.andalushospital.warddoctor.ui.components.SectionHeader
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.components.VitalsTrendChart
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PatientChartScreen(
    patientId: Long,
    viewModel: WardViewModel,
    onBack: () -> Unit,
    onOpenAiForRoom: (Int) -> Unit,
    onOpenResidentsSheet: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val chart by remember(patientId) { viewModel.observePatientChart(patientId) }.collectAsState(initial = null)
    val activeFloor by viewModel.activeFloor.collectAsState()
    val activeFloorCharts by viewModel.activeFloorCharts.collectAsState()
    val floors by viewModel.floors.collectAsState()
    val doctors by viewModel.doctors.collectAsState()
    val savedConsultantSchedule by viewModel.savedConsultantSchedule.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=To-Do, 1=Meds & Orders, 2=Vitals & Log, 3=Chart / OR
    var medsOrdersSubTab by remember { mutableIntStateOf(0) } // 0=Drug, 1=Once, 2=Orders
    var vitalsLogSubTab by remember { mutableIntStateOf(0) } // 0=Vitals, 1=Timeline
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDischargeConfirm by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showEditPatientDialog by remember { mutableStateOf(false) }
    var showConsultWhatsAppSheet by remember { mutableStateOf(false) }
    var consultSheetInitialSpec by remember { mutableStateOf("باطنة") }
    var consultSheetInitialReason by remember { mutableStateOf("") }

    var showVitalsDialog by remember { mutableStateOf(false) }
    var editingVital by remember { mutableStateOf<VitalSignEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<ClinicalEventEntity?>(null) }
    var showCallDialog by remember { mutableStateOf(false) }
    var showAddMedSheet by remember { mutableStateOf<MedicationSheetType?>(null) }
    var editingMed by remember { mutableStateOf<MedicationEntity?>(null) }
    var showAddOrderCat by remember { mutableStateOf<OrderCategory?>(null) }
    var editingOrder by remember { mutableStateOf<ClinicalOrderEntity?>(null) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<WardTaskEntity?>(null) }

    val currentChart = chart
    if (currentChart == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = { Text("Patient Chart") }
                )
            }
        ) { pad ->
            Box(modifier = Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text("Loading patient chart...")
            }
        }
        return
    }

    val p = currentChart.patient
    val patientFloorTitle = floors.firstOrNull { it.floorNumber == p.floorNumber }?.title ?: activeFloor.title

    fun sharePatientWhatsAppSbar() {
        val msg = SbarHandoverGenerator.generateSinglePatientWhatsAppUpdate(
            hospitalName = prefs.hospitalName,
            floorTitle = patientFloorTitle,
            chart = currentChart,
            thresholds = prefs.vitalThresholds
        )
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Patient SBAR", msg))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, msg)
        }
        context.startActivity(Intent.createChooser(intent, "Send Case Update via WhatsApp"))
    }

    // Auto-lookup today's responsible On-Call Resident per Al-Andalus Hospital protocol (Dr. Shadad):
    // Internal Med & Oncology -> طبيب الطوارئ (NEVER عناية الباطنة); Spine -> Orthopedics; Brain/Vascular/etc -> Gen Surgery!
    val signUnderResident = remember(doctors, p.specialty, p.customSpecialtyLabel, p.primaryDiagnosis) {
        com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.findResponsibleResidentForPatient(
            doctors = doctors,
            specialty = p.specialty,
            customSpecialtyLabel = p.customSpecialtyLabel,
            diagnosis = p.primaryDiagnosis
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. EXPRESSIVE TOP BAR ON TONAL CANVAS (UN-TRUNCATED ROOM + FULL PATIENT NAME)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveTonalIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                circular = true
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClinicalPill(
                        text = "${p.roomNumber}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = p.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(
                    text = "${currentChart.displaySpecialty} • ${p.age}${p.gender.shortLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ExpressiveTonalIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Edit Patient",
                onClick = { showEditPatientDialog = true },
                circular = true,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
            ExpressiveTonalIconButton(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "AI Voice / Scan for Room",
                onClick = { onOpenAiForRoom(p.roomNumber) },
                circular = true,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Box {
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    onClick = { showMoreMenu = true },
                    circular = true
                )
                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit Patient Details") },
                        onClick = {
                            showMoreMenu = false
                            showEditPatientDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("On-Call Team") },
                        onClick = {
                            showMoreMenu = false
                            onOpenResidentsSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Send WhatsApp SBAR Update") },
                        onClick = {
                            showMoreMenu = false
                            sharePatientWhatsAppSbar()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Transfer to Another Room") },
                        onClick = {
                            showMoreMenu = false
                            showTransferDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Discharge & Clear Room", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMoreMenu = false
                            showDischargeConfirm = true
                        }
                    )
                }
            }
        }

        // 2. CLINICAL CONTEXT & FULL ATTENDING / RESIDENT DOCTOR STRIP (TAP TO EDIT ANY DETAIL!)
        val arHeader = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (p.primaryDiagnosis.isNotBlank()) {
                Text(
                    text = p.primaryDiagnosis,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEditPatientDialog = true }
                )
            }

            // CRITICAL FIX: Always prioritize the patient's own saved `p.residentName` BEFORE default specialty on-call resident!
            val explicitResident = p.residentName.trim()
            val todayOnCallName = signUnderResident?.name?.trim().orEmpty()
            val residentMatchesToday = explicitResident.isNotBlank() && todayOnCallName.isNotBlank() && (
                explicitResident.equals(todayOnCallName, ignoreCase = true) ||
                    explicitResident.contains(todayOnCallName, ignoreCase = true) ||
                    todayOnCallName.contains(explicitResident, ignoreCase = true)
                )
            val residentDisplayLine = when {
                explicitResident.isNotBlank() && residentMatchesToday ->
                    if (arHeader) "النائب: $explicitResident • نبطشي اليوم" else "Resident: $explicitResident • On-Call Today"
                explicitResident.isNotBlank() ->
                    if (arHeader) "النائب: $explicitResident" else "Resident: $explicitResident"
                todayOnCallName.isNotBlank() ->
                    if (arHeader) "نايب القسم اليوم: $todayOnCallName" else "On-Call Res: $todayOnCallName"
                else ->
                    if (arHeader) "اضغط لإضافة / تعديل النائب" else "Tap to set Resident"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showEditPatientDialog = true }
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = p.attendingDoctorName.ifBlank { if (arHeader) "اضغط لإضافة الاستشاري" else "Tap to set Attending" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                    }
                    Text(
                        text = residentDisplayLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { sharePatientWhatsAppSbar() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp Dr", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    val matchedExplicitResPhone = if (explicitResident.isNotBlank()) {
                        doctors.firstOrNull { it.name.equals(explicitResident, ignoreCase = true) }?.phone.orEmpty()
                    } else ""
                    val phone = p.residentPhone
                        .ifBlank { matchedExplicitResPhone }
                        .ifBlank { if (explicitResident.isBlank()) signUnderResident?.phone.orEmpty() else "" }
                        .ifBlank { p.attendingDoctorPhone }
                    if (phone.isNotBlank()) {
                        Surface(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (p.residentPhone.isNotBlank() || matchedExplicitResPhone.isNotBlank() || (explicitResident.isBlank() && signUnderResident?.phone?.isNotBlank() == true)) "Call Res" else "Call Dr",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val (acBg, acFg) = ClinicalPalette.acuityColors(p.acuity)
                var showAcuityDialog by remember { mutableStateOf(false) }
                ClinicalPill(
                    text = "${p.acuity.label} ▾",
                    containerColor = acBg,
                    contentColor = acFg,
                    modifier = Modifier.clickable { showAcuityDialog = true }
                )
                if (showAcuityDialog) {
                    val arDialog = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
                    AlertDialog(
                        onDismissRequest = { showAcuityDialog = false },
                        title = {
                            Text(
                                if (arDialog) "درجة خطورة الحالة" else "Patient Acuity Level",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple(
                                        AcuityLevel.STABLE,
                                        if (arDialog) "مستقر (Stable)" else "Stable",
                                        if (arDialog) "علامات حيوية طبيعية (NEWS2: 0–2) • مرور عادي كل ${prefs.vitalsIntervalHours} ساعات."
                                        else "NEWS2: 0–2 • Normal vitals, routine every-${prefs.vitalsIntervalHours}h rounds."
                                    ),
                                    Triple(
                                        AcuityLevel.WATCH,
                                        if (arDialog) "تحت الملاحظة (Watch)" else "Watch (Close Observation)",
                                        if (arDialog) "مش حرج دلوقتي بس محتاج عينك عليه ومتابعة أقرب (NEWS2: 3–4) — مثل: طالع من العناية Post-ICU، أول 24 ساعة بعد عملية Post-Op، سخونية أو ضغط/سكر حدودي، أو مستني تحليل أو استشارة مهمة."
                                        else "NEWS2: 3–4 • Not critical yet, needs closer eye & shorter interval (e.g., Post-ICU step-down, first 24h Post-Op, borderline BP/RBS/fever, or awaiting key lab/consult)."
                                    ),
                                    Triple(
                                        AcuityLevel.CRITICAL,
                                        if (arDialog) "حرج (Critical)" else "Critical",
                                        if (arDialog) "حالة غير مستقرة أو علامة حيوية خطرة (NEWS2 ≥ 5 أو نقص ضغط/أكسجين/وعي) • بلّغ النائب والاستشاري فوراً."
                                        else "NEWS2 ≥ 5 or red-flag vitals (BP/SpO2/GCS) • Notify Resident & Consultant immediately."
                                    )
                                ).forEach { (lvl, heading, desc) ->
                                    val (bg, fg) = ClinicalPalette.acuityColors(lvl)
                                    val selected = p.acuity == lvl
                                    Surface(
                                        onClick = {
                                            viewModel.updatePatient(p.copy(acuity = lvl))
                                            showAcuityDialog = false
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) bg else MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) fg else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (selected) "✓ $heading" else heading,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
                                            )
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) fg.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showAcuityDialog = false }) { Text("Done") }
                        }
                    )
                }
                val (stBg, stFg) = ClinicalPalette.statusColors(p.careStatus)
                var showStatusMenu by remember { mutableStateOf(false) }
                Box {
                    ClinicalPill(
                        text = "${p.careStatus.label} ▾",
                        containerColor = stBg,
                        contentColor = stFg,
                        modifier = Modifier.clickable { showStatusMenu = true }
                    )
                    DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                        listOf(
                            CareStatus.ADMITTED,
                            CareStatus.FROM_ER,
                            CareStatus.PRE_OP,
                            CareStatus.IN_OR,
                            CareStatus.POST_OP,
                            CareStatus.POST_ICU,
                            CareStatus.IN_ICU,
                            CareStatus.DISCHARGE_PLANNED
                        ).forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    showStatusMenu = false
                                    val now = System.currentTimeMillis()
                                    val updated = p.copy(
                                        careStatus = st,
                                        isPostIcu = p.isPostIcu || st == CareStatus.POST_ICU,
                                        isSurgicalCase = p.isSurgicalCase || st in listOf(CareStatus.PRE_OP, CareStatus.IN_OR, CareStatus.POST_OP),
                                        sentToOrAt = if (st == CareStatus.IN_OR) now else p.sentToOrAt,
                                        returnedFromOrAt = if (st == CareStatus.POST_OP) now else p.returnedFromOrAt
                                    )
                                    viewModel.updatePatient(updated)
                                    val timeStr = ClinicalTimeUtils.formatTime24(now)
                                    val stAr = com.andalushospital.warddoctor.ui.i18n.L10n.t(st.label)
                                    val prevStAr = com.andalushospital.warddoctor.ui.i18n.L10n.t(p.careStatus.label)
                                    viewModel.logEvent(
                                        com.andalushospital.warddoctor.data.entity.ClinicalEventEntity(
                                            patientId = p.id,
                                            eventType = if (st == CareStatus.POST_OP) com.andalushospital.warddoctor.data.model.EventType.POST_OP_RETURN
                                            else com.andalushospital.warddoctor.data.model.EventType.HANDOVER_NOTE,
                                            title = if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic) "تغيير الحالة ← $stAr @ $timeStr"
                                            else "Status changed → ${st.label} @ $timeStr",
                                            details = if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic) "غرفة ${p.roomNumber}: تغيرت الحالة من $prevStAr إلى $stAr"
                                            else "Room ${p.roomNumber} moved from ${p.careStatus.label} to ${st.label}.",
                                            createdAt = now
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                if (p.isPostIcu) ClinicalPill("POST-ICU", ClinicalPalette.postIcuBg, ClinicalPalette.postIcuFg)
                if (p.isNpo) ClinicalPill("NPO", ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                if (ObstetricCalculator.isRhNegative(p.bloodGroupRh)) {
                    ClinicalPill("Rh- (${p.bloodGroupRh}) • Anti-D", ClinicalPalette.allergyBg, ClinicalPalette.allergyFg, icon = Icons.Rounded.Warning)
                } else if (p.bloodGroupRh.isNotBlank()) {
                    ClinicalPill("Blood: ${p.bloodGroupRh}", ClinicalPalette.bloodBg, ClinicalPalette.bloodFg)
                }
                ObstetricCalculator.compactSummaryPill(p.lmpDateIso)?.let { obPill ->
                    ClinicalPill(obPill, ClinicalPalette.postIcuBg, ClinicalPalette.postIcuFg)
                }
                if (p.allergies.isNotBlank()) {
                    ClinicalPill("Allergy: ${p.allergies}", ClinicalPalette.allergyBg, ClinicalPalette.allergyFg, icon = Icons.Rounded.Warning)
                }
            }
        }

        // 3. FITTED FULL-WIDTH 4-TAB BAR (ZERO CLIPPING ON 360dp+ PHONES IN ARABIC & ENGLISH!)
        val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
        val todoCount = currentChart.openTasks.size + currentChart.totalUnchartedPaperItems
        val drugCount = currentChart.activeDrugSheet.size
        val onceCount = currentChart.onceSheetMeds.size
        val medsCount = drugCount + onceCount
        val ordersCount = currentChart.pendingOrders.size
        val tabs = listOf(
            if (ar) (if (todoCount > 0) "المطلوب ($todoCount)" else "المطلوب")
            else (if (todoCount > 0) "To-Do ($todoCount)" else "To-Do"),
            if (ar) "العلاج (${medsCount + ordersCount})" else "Meds (${medsCount + ordersCount})",
            if (ar) "العلامات (${currentChart.vitals.size})" else "Vitals (${currentChart.vitals.size})",
            if (ar) "الملف / OR" else "Chart/OR"
        )
        ExpressiveConnectedToggleRow(
            labels = tabs,
            selectedIndex = selectedTab.coerceIn(0, 3),
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
        )

        // 4. PIXELPLAYER ROUNDED WORKSPACE SHEET (SMOOTH ANIMATED TAB TRANSITIONS)
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            androidx.compose.animation.AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(170)) togetherWith
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110))
                },
                label = "patient_chart_tabs",
                modifier = Modifier.fillMaxSize()
            ) { tabIdx ->
                when (tabIdx) {
                    0 -> PatientTodoTab(
                        chart = currentChart,
                        onAddTask = { viewModel.addTask(it) },
                        onToggleTask = { viewModel.toggleTask(it) },
                        onEditTask = { editingTask = it },
                        onSnoozeTask = { task, mins -> viewModel.snoozeTask(task, mins) },
                        onDeleteTask = { viewModel.deleteTask(it) },
                        onToggleMedPaper = { viewModel.toggleMedicationPaper(it) },
                        onToggleOrderPaper = { viewModel.toggleOrderPaper(it) },
                        onMarkAdmissionWritten = { viewModel.updatePatient(p.copy(admissionSheetWritten = true)) },
                        onMarkPostOpSheetWritten = { viewModel.updatePatient(p.copy(postOpDrugSheetDone = true)) },
                        onOpenObGynSection = { selectedTab = 3 },
                        onQuickVitals = { showVitalsDialog = true },
                        onQuickEvent = { showEventDialog = true },
                        onQuickCall = { showCallDialog = true },
                        onOpenCustomTask = { showAddTaskDialog = true }
                    )

                    1 -> Column(modifier = Modifier.fillMaxSize()) {
                        // Single crisp 3-way toggle (Drug Sheet | Once | Orders) — ZERO double-stacked toggle bars!
                        ExpressiveConnectedToggleRow(
                            labels = listOf(
                                if (ar) "الأدوية ($drugCount)" else "Drug ($drugCount)",
                                "Once ($onceCount)",
                                if (ar) "الطلبات ($ordersCount)" else "Orders ($ordersCount)"
                            ),
                            selectedIndex = medsOrdersSubTab.coerceIn(0, 2),
                            onSelect = { medsOrdersSubTab = it },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                        )
                        when (medsOrdersSubTab) {
                            0 -> MedicationSheetsTab(
                                chart = currentChart,
                                activeSheet = MedicationSheetType.DRUG_SHEET,
                                onAddDrug = { showAddMedSheet = it },
                                onEditMed = { editingMed = it },
                                onTogglePaper = { viewModel.toggleMedicationPaper(it) },
                                onToggleAdministered = { viewModel.toggleMedicationAdministered(it) },
                                onToggleActive = { viewModel.toggleMedicationActive(it) },
                                onDelete = { viewModel.deleteMedication(it) }
                            )
                            1 -> MedicationSheetsTab(
                                chart = currentChart,
                                activeSheet = MedicationSheetType.ONCE_SHEET,
                                onAddDrug = { showAddMedSheet = it },
                                onEditMed = { editingMed = it },
                                onTogglePaper = { viewModel.toggleMedicationPaper(it) },
                                onToggleAdministered = { viewModel.toggleMedicationAdministered(it) },
                                onToggleActive = { viewModel.toggleMedicationActive(it) },
                                onDelete = { viewModel.deleteMedication(it) }
                            )
                            else -> OrdersAndConsultsTab(
                                chart = currentChart,
                                floorTitle = patientFloorTitle,
                                onAddOrder = { showAddOrderCat = it },
                                onOpenConsultLadder = { spec, reason ->
                                    consultSheetInitialSpec = spec.ifBlank { "باطنة" }
                                    consultSheetInitialReason = reason
                                    showConsultWhatsAppSheet = true
                                },
                                onTogglePaper = { viewModel.toggleOrderPaper(it) },
                                onEditOrder = { editingOrder = it },
                                onDeleteOrder = { viewModel.deleteClinicalOrder(it) },
                                onCopyConsultMsg = { msg ->
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Consult Update", msg))
                                    viewModel.showMessage("Copied Consult update for Ward WhatsApp Group")
                                },
                                onShareConsultMsg = { msg ->
                                    com.andalushospital.warddoctor.domain.AlAndalusDutyRoutingEngine.shareToWhatsApp(context, msg)
                                }
                            )
                        }
                    }

                    2 -> Column(modifier = Modifier.fillMaxSize()) {
                        ExpressiveConnectedToggleRow(
                            labels = listOf(
                                if (ar) "العلامات (${currentChart.vitals.size})" else "Vitals (${currentChart.vitals.size})",
                                if (ar) "السجل والأحداث" else "Timeline"
                            ),
                            selectedIndex = vitalsLogSubTab,
                            onSelect = { vitalsLogSubTab = it },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                        )
                        if (vitalsLogSubTab == 0) {
                            VitalsTab(
                                chart = currentChart,
                                onAddVitals = { showVitalsDialog = true },
                                onEditVital = { editingVital = it },
                                onTogglePaper = { viewModel.toggleVitalPaperCharted(it) },
                                onDelete = { viewModel.deleteVital(it) }
                            )
                        } else {
                            TimelineAndEventsTab(
                                chart = currentChart,
                                onQuickEvent = { showEventDialog = true },
                                onQuickCall = { showCallDialog = true },
                                onQuickTask = { showAddTaskDialog = true },
                                onEditEvent = { editingEvent = it },
                                onDeleteEvent = { viewModel.deleteEvent(it) }
                            )
                        }
                    }

                    else -> HistoryAndOrTab(
                        chart = currentChart,
                        doctors = doctors,
                        onUpdatePatient = { viewModel.updatePatient(it) },
                        onLogOrEvent = { title, details ->
                            viewModel.logEvent(
                                ClinicalEventEntity(
                                    patientId = p.id,
                                    eventType = com.andalushospital.warddoctor.data.model.EventType.POST_OP_RETURN,
                                    title = title,
                                    details = details
                                )
                            )
                        },
                        onQuickPostOpMeds = {
                            selectedTab = 1
                            medsOrdersSubTab = 0
                            showAddMedSheet = MedicationSheetType.DRUG_SHEET
                        },
                        onSavedToast = { viewModel.showMessage("Patient chart saved") }
                    )
                }
            }
        }
    }

    // ==================== DIALOGS ====================
    if (showConsultWhatsAppSheet) {
        com.andalushospital.warddoctor.ui.components.PatientConsultWhatsAppSheet(
            chart = currentChart,
            initialConsultSpecialty = consultSheetInitialSpec,
            initialReason = consultSheetInitialReason,
            savedConsultantSchedule = savedConsultantSchedule,
            doctors = doctors,
            onToast = { viewModel.showMessage(it) },
            onSaveConsultOrder = { spec, contactedDoc, reply, whatsappMsg ->
                viewModel.addClinicalOrder(
                    ClinicalOrderEntity(
                        patientId = p.id,
                        category = OrderCategory.CONSULT,
                        title = "عرض $spec",
                        details = whatsappMsg,
                        urgency = com.andalushospital.warddoctor.data.model.OrderUrgency.URGENT,
                        consultDoctorName = contactedDoc,
                        consultCallOutcome = if (contactedDoc.isNotBlank()) "Answered — Will Visit" else "Not Called",
                        consultAnsweredAt = if (contactedDoc.isNotBlank()) System.currentTimeMillis() else null,
                        consultExpectedVisit = reply
                    )
                )
            },
            onDismiss = { showConsultWhatsAppSheet = false }
        )
    }

    if (showEditPatientDialog) {
        val patientFloor = floors.firstOrNull { it.floorNumber == p.floorNumber } ?: activeFloor
        val occupiedOnFloor = activeFloorCharts.filter { it.patient.floorNumber == patientFloor.floorNumber }
            .map { it.patient.roomNumber }.toSet()
        val availableTransferRooms = patientFloor.roomNumbers.filter { it !in occupiedOnFloor }
        EditPatientProfileDialog(
            patient = p,
            floor = patientFloor,
            availableRoomsForTransfer = availableTransferRooms,
            doctors = doctors,
            customSpecialties = customOptions.filter { it.optionType == CustomOptionType.SPECIALTY }.map { it.label },
            onAddCustomSpecialty = { viewModel.addCustomOption(CustomOptionType.SPECIALTY, it) },
            onDismiss = { showEditPatientDialog = false },
            onSavePatient = { updated ->
                viewModel.updatePatient(updated, showToast = true)
                showEditPatientDialog = false
            },
            onTransferRoom = { targetRoom ->
                viewModel.transferPatient(p, targetRoom)
            }
        )
    }

    if (showVitalsDialog || editingVital != null) {
        val editV = editingVital
        QuickVitalsDialog(
            chart = currentChart,
            existingVital = editV,
            onDismiss = {
                showVitalsDialog = false
                editingVital = null
            },
            onSave = { v ->
                if (editV != null) viewModel.updateVital(v) else viewModel.recordVital(v)
                showVitalsDialog = false
                editingVital = null
            }
        )
    }

    if (showEventDialog || editingEvent != null) {
        val editE = editingEvent
        QuickEventDialog(
            patient = p,
            customEventPresets = customOptions.filter { it.optionType == CustomOptionType.EVENT_PRESET }.map { it.label },
            onAddCustomPreset = { viewModel.addCustomOption(CustomOptionType.EVENT_PRESET, it) },
            existingEvent = editE,
            doctors = doctors,
            onDismiss = {
                showEventDialog = false
                editingEvent = null
            },
            onSave = { ev ->
                if (editE != null) viewModel.updateEvent(ev) else viewModel.logEvent(ev)
                showEventDialog = false
                editingEvent = null
            }
        )
    }

    if (showCallDialog) {
        DoctorCallDispatcherDialog(
            patient = p,
            doctors = doctors,
            onDismiss = { showCallDialog = false },
            onSave = { evType, severity, title, details, contacted, mode, response, orders ->
                viewModel.logDoctorCallWithOrders(p, evType, severity, title, details, contacted, mode, response, orders)
                showCallDialog = false
            }
        )
    }

    if (showAddMedSheet != null || editingMed != null) {
        val editM = editingMed
        val sheet = editM?.sheetType ?: showAddMedSheet ?: MedicationSheetType.DRUG_SHEET
        val optType = if (sheet == MedicationSheetType.ONCE_SHEET) CustomOptionType.ONCE_PRESET else CustomOptionType.DRUG_PRESET
        AddMedicationDialog(
            patient = p,
            initialSheetType = sheet,
            customPresets = customOptions.filter { it.optionType == optType }.map { it.label },
            onAddCustomPreset = { st, lbl ->
                val t = if (st == MedicationSheetType.ONCE_SHEET) CustomOptionType.ONCE_PRESET else CustomOptionType.DRUG_PRESET
                viewModel.addCustomOption(t, lbl)
            },
            existingMed = editM,
            doctors = doctors,
            onDismiss = {
                showAddMedSheet = null
                editingMed = null
            },
            onSave = { med ->
                if (editM != null) viewModel.updateMedication(med) else viewModel.addMedication(med)
                showAddMedSheet = null
                editingMed = null
            }
        )
    }

    showAddOrderCat?.let { cat ->
        val optType = when (cat) {
            OrderCategory.LAB -> CustomOptionType.LAB_PRESET
            OrderCategory.RADIOLOGY -> CustomOptionType.RADIOLOGY_PRESET
            OrderCategory.BLOOD -> CustomOptionType.BLOOD_PRESET
            OrderCategory.CONSULT -> CustomOptionType.SPECIALTY
        }
        AddClinicalOrderDialog(
            patient = p,
            floorTitle = patientFloorTitle,
            initialCategory = cat,
            doctors = doctors,
            customPresets = customOptions.filter { it.optionType == optType }.map { it.label },
            onAddCustomPreset = { c, lbl ->
                val t = when (c) {
                    OrderCategory.LAB -> CustomOptionType.LAB_PRESET
                    OrderCategory.RADIOLOGY -> CustomOptionType.RADIOLOGY_PRESET
                    OrderCategory.BLOOD -> CustomOptionType.BLOOD_PRESET
                    OrderCategory.CONSULT -> CustomOptionType.SPECIALTY
                }
                viewModel.addCustomOption(t, lbl)
            },
            onDismiss = { showAddOrderCat = null },
            onSave = { order ->
                viewModel.addClinicalOrder(order)
                showAddOrderCat = null
            }
        )
    }

    editingOrder?.let { ord ->
        UpdateOrderDetailsDialog(
            patient = p,
            floorTitle = patientFloorTitle,
            order = ord,
            doctors = doctors,
            onDismiss = { editingOrder = null },
            onUpdate = { updated -> viewModel.updateClinicalOrder(updated) },
            onNotifyCopied = { viewModel.showMessage(it) }
        )
    }

    if (showAddTaskDialog || editingTask != null) {
        val editT = editingTask
        AddWardTaskDialog(
            floorNumber = p.floorNumber,
            patientId = p.id,
            roomNumber = p.roomNumber,
            existingTask = editT,
            onDismiss = {
                showAddTaskDialog = false
                editingTask = null
            },
            onSave = { task ->
                if (editT != null) viewModel.updateTask(task) else viewModel.addTask(task)
                showAddTaskDialog = false
                editingTask = null
            }
        )
    }

    if (showDischargeConfirm) {
        AlertDialog(
            onDismissRequest = { showDischargeConfirm = false },
            title = { Text("Discharge Room ${p.roomNumber}?") },
            text = { Text("${p.fullName} will be moved to the discharged archive and Room ${p.roomNumber} will become empty.") },
            confirmButton = {
                TextButton(onClick = {
                    showDischargeConfirm = false
                    viewModel.dischargePatient(p) { onBack() }
                }) { Text("Discharge", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDischargeConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showTransferDialog) {
        var targetRoomText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text("Transfer ${p.fullName}") },
            text = {
                OutlinedTextField(
                    value = targetRoomText,
                    onValueChange = { targetRoomText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Target Room Number (e.g. 512, 603, 1002)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = targetRoomText.toIntOrNull() != null,
                    onClick = {
                        viewModel.transferPatient(p, targetRoomText.toInt())
                        showTransferDialog = false
                    }
                ) { Text("Transfer") }
            },
            dismissButton = { TextButton(onClick = { showTransferDialog = false }) { Text("Cancel") } }
        )
    }
}

// ==================== TAB 1: CHRONOLOGICAL TIMELINE TABLE & EVENTS ====================

@Composable
private fun TimelineAndEventsTab(
    chart: PatientFullChart,
    onQuickEvent: () -> Unit,
    onQuickCall: () -> Unit,
    onQuickTask: () -> Unit,
    onEditEvent: (ClinicalEventEntity) -> Unit,
    onDeleteEvent: (ClinicalEventEntity) -> Unit
) {
    var tableMode by remember { mutableStateOf(true) }
    val timelineRows = remember(chart) { ClinicalTimelineBuilder.build(chart) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionChip("+ Event", Icons.AutoMirrored.Filled.NoteAdd, onQuickEvent, Modifier.weight(1f), emphasized = true)
                QuickActionChip("Call / Round", Icons.Default.Phone, onQuickCall, Modifier.weight(1.1f), emphasized = true)
                QuickActionChip("+ Reminder", Icons.AutoMirrored.Filled.EventNote, onQuickTask, Modifier.weight(1f))
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (tableMode) "Master Clinical Time Table (${timelineRows.size})" else "Events & Doctor Calls (${chart.events.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExpressiveConnectedToggleRow(
                    labels = listOf("Time Table (${timelineRows.size})", "Events Only (${chart.events.size})"),
                    selectedIndex = if (tableMode) 0 else 1,
                    onSelect = { tableMode = it == 0 }
                )
            }
        }

        if (tableMode) {
            // Structured Hospital Chronological Time Table Header
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            "TIME",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.width(96.dp)
                        )
                        Text(
                            "CLINICAL MILESTONE & DETAILS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            items(timelineRows, key = { it.id }) { row ->
                val catBg = when (row.category) {
                    TimelineCategory.OR_PATHWAY -> ClinicalPalette.inOrBg
                    TimelineCategory.BLOOD -> ClinicalPalette.bloodBg
                    TimelineCategory.DOCTOR -> MaterialTheme.colorScheme.primaryContainer
                    TimelineCategory.VITALS -> if (row.isAlert) ClinicalPalette.criticalBg else ClinicalPalette.stableBg
                    TimelineCategory.MEDICATION -> ClinicalPalette.watchBg
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val catFg = when (row.category) {
                    TimelineCategory.OR_PATHWAY -> ClinicalPalette.inOrFg
                    TimelineCategory.BLOOD -> ClinicalPalette.bloodFg
                    TimelineCategory.DOCTOR -> MaterialTheme.colorScheme.onPrimaryContainer
                    TimelineCategory.VITALS -> if (row.isAlert) ClinicalPalette.criticalFg else ClinicalPalette.stableFg
                    TimelineCategory.MEDICATION -> ClinicalPalette.watchFg
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val shortCatLabel = when (row.category) {
                    TimelineCategory.ADMISSION -> "Admit"
                    TimelineCategory.OR_PATHWAY -> "OR"
                    TimelineCategory.DOCTOR -> "Dr Round"
                    TimelineCategory.VITALS -> "Vitals"
                    TimelineCategory.MEDICATION -> "Drug/Once"
                    TimelineCategory.BLOOD -> "Blood"
                    TimelineCategory.ORDER -> "Order"
                    TimelineCategory.EVENT -> "Event"
                }
                Surface(
                    color = if (row.isAlert) ClinicalPalette.criticalSurface else MaterialTheme.colorScheme.surfaceContainer,
                    border = if (row.isAlert) BorderStroke(1.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.45f)) else null,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.width(96.dp).padding(end = 8.dp)) {
                            Text(
                                text = row.timeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            ClinicalPill(shortCatLabel, catBg, catFg)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (row.subtitle.isNotBlank()) {
                                Text(
                                    row.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val sortedEvents = chart.events.sortedByDescending { it.createdAt }
            items(sortedEvents, key = { it.id }) { ev ->
                Card(
                    onClick = { onEditEvent(ev) },
                    shape = CardExpressiveShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                ClinicalTimeUtils.formatTimeRange(ev.createdAt, ev.endAt),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onEditEvent(ev) }, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteEvent(ev) }, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (ev.details.isNotBlank()) {
                            Text(ev.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (ev.contactedPerson.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        "${ev.contactedPerson} (${ev.contactMode.ifBlank { "Contact" }})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (ev.doctorResponse.isNotBlank()) {
                                        Text(ev.doctorResponse, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 2: VITALS & TREND ====================

@Composable
private fun VitalsTab(
    chart: PatientFullChart,
    onAddVitals: () -> Unit,
    onEditVital: (VitalSignEntity) -> Unit,
    onTogglePaper: (VitalSignEntity) -> Unit,
    onDelete: (VitalSignEntity) -> Unit
) {
    val sorted = remember(chart.vitals) { chart.vitals.sortedByDescending { it.recordedAt } }
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = onAddVitals,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record Vitals (BP • Pulse • SpO2 • GCS)")
            }
        }
        item { VitalsTrendChart(vitals = sorted) }
        items(sorted, key = { it.id }) { v ->
            Card(
                onClick = { onEditVital(v) },
                shape = CardExpressiveShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                ClinicalTimeUtils.formatDateTime(v.recordedAt),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            News2Badge(v.news2Score, v.gcs)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onEditVital(v) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(v) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        VitalMetricCell("BP", if (v.bpSystolic != null && v.bpDiastolic != null) "${v.bpSystolic}/${v.bpDiastolic}" else "—", (v.bpSystolic != null && (v.bpSystolic >= 160 || v.bpSystolic <= 95)), Modifier.weight(1.1f))
                        VitalMetricCell("Pulse", v.heartRate?.toString() ?: "—", v.heartRate != null && (v.heartRate > 110 || v.heartRate < 50), Modifier.weight(0.85f))
                        VitalMetricCell("SpO2", v.spo2?.let { "$it%" } ?: "—", v.spo2 != null && v.spo2 < 94, Modifier.weight(0.85f))
                        VitalMetricCell("GCS", "${v.gcs ?: 15}/15", (v.gcs ?: 15) < 15, Modifier.weight(0.85f))
                    }
                    val extras = buildList {
                        if (v.oxygenSupport.isSupplemental) {
                            val lpm = v.oxygenLiters?.let { " ${it.toInt()}L/m" }.orEmpty()
                            add("O2: ${v.oxygenSupport.label}$lpm")
                        }
                        if (v.temperature != null) add("Temp: ${"%.1f".format(v.temperature)}°C")
                        if (v.rbs != null) add("RBS: ${v.rbs}")
                        if (v.respiratoryRate != null) add("RR: ${v.respiratoryRate}")
                        if (v.painScore != null && v.painScore > 0) add("Pain: ${v.painScore}/10")
                        if (v.notes.isNotBlank()) add(v.notes)
                    }
                    if (extras.isNotEmpty()) {
                        Text(extras.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = v.isPaperCharted, onCheckedChange = { onTogglePaper(v) })
                        Text(
                            if (v.isPaperCharted) "Written on Paper Vitals Sheet" else "Pending Paper Vitals Sheet",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (v.isPaperCharted) ClinicalPalette.stableFg else ClinicalPalette.watchFg
                        )
                    }
                }
            }
        }
    }
}

// ==================== TAB 3: DRUG SHEET vs ONCE SHEET ====================

@Composable
private fun MedicationSheetsTab(
    chart: PatientFullChart,
    activeSheet: MedicationSheetType,
    onAddDrug: (MedicationSheetType) -> Unit,
    onEditMed: (MedicationEntity) -> Unit,
    onTogglePaper: (MedicationEntity) -> Unit,
    onToggleAdministered: (MedicationEntity) -> Unit,
    onToggleActive: (MedicationEntity) -> Unit,
    onDelete: (MedicationEntity) -> Unit
) {
    val list = remember(chart.medications, activeSheet) {
        if (activeSheet == MedicationSheetType.DRUG_SHEET) {
            chart.medications.filter { it.sheetType == MedicationSheetType.DRUG_SHEET }
                .sortedByDescending { it.isActive }
        } else {
            chart.onceSheetMeds.sortedByDescending { it.createdAt }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "add_med_btn", contentType = "action") {
            Button(
                onClick = { onAddDrug(activeSheet) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add to ${activeSheet.label}")
            }
        }

        items(list, key = { it.id }) { med ->
            Card(
                onClick = { onEditMed(med) },
                shape = CardExpressiveShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = if (!med.isWrittenOnPaperSheet && med.isActive) {
                    BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.55f))
                } else null
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${med.drugName} ${med.dose}".trim(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (!med.isActive) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = "${med.route} • ${med.frequency} • ${med.orderedBy.ifBlank { med.sourceLabel }} • @${ClinicalTimeUtils.formatTime24(med.administeredAt ?: med.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onEditMed(med) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(med) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (med.indication.isNotBlank()) {
                        Text("Note: ${med.indication}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = med.isWrittenOnPaperSheet,
                            onClick = { onTogglePaper(med) },
                            shape = CircleShape,
                            leadingIcon = {
                                Icon(
                                    if (med.isWrittenOnPaperSheet) Icons.Default.CheckCircle else Icons.Default.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (med.isWrittenOnPaperSheet) "On Paper ✓" else "Write on Paper!",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )

                        if (med.sheetType == MedicationSheetType.ONCE_SHEET) {
                            FilterChip(
                                selected = med.isAdministered,
                                onClick = { onToggleAdministered(med) },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        if (med.isAdministered) {
                                            "Given ${med.administeredAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "✓"}"
                                        } else "Mark Given",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        } else {
                            FilterChip(
                                selected = !med.isActive,
                                onClick = { onToggleActive(med) },
                                shape = CircleShape,
                                label = { Text(if (med.isActive) "Stop" else "Stopped", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 4: LAB, RADIOLOGY, BLOOD & CONSULT (طلب عرض) ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrdersAndConsultsTab(
    chart: PatientFullChart,
    floorTitle: String,
    onAddOrder: (OrderCategory) -> Unit,
    onOpenConsultLadder: (consultSpec: String, reason: String) -> Unit,
    onTogglePaper: (ClinicalOrderEntity) -> Unit,
    onEditOrder: (ClinicalOrderEntity) -> Unit,
    onDeleteOrder: (ClinicalOrderEntity) -> Unit,
    onCopyConsultMsg: (String) -> Unit,
    onShareConsultMsg: (String) -> Unit
) {
    val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
    var catFilter by remember { mutableStateOf<OrderCategory?>(null) }
    val filtered = remember(chart.orders, catFilter) {
        chart.orders
            .filter { catFilter == null || it.category == catFilter }
            .sortedByDescending { it.createdAt }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickActionChip("+ Lab", Icons.Default.Science, { onAddOrder(OrderCategory.LAB) }, emphasized = true)
                QuickActionChip("+ Radiology", Icons.Default.LocalHospital, { onAddOrder(OrderCategory.RADIOLOGY) }, emphasized = true)
                QuickActionChip("+ Blood", Icons.Default.Bloodtype, { onAddOrder(OrderCategory.BLOOD) }, emphasized = true)
                QuickActionChip("+ Consult", Icons.Default.Phone, { onAddOrder(OrderCategory.CONSULT) }, emphasized = true)
                QuickActionChip(
                    label = if (ar) "طلب عرض (استشاري اليوم + واتساب)" else "Consult Call Ladder + WhatsApp",
                    icon = Icons.Default.Share,
                    onClick = { onOpenConsultLadder("باطنة", "") },
                    emphasized = true
                )
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = catFilter == null, onClick = { catFilter = null }, label = { Text("All (${chart.orders.size})") })
                OrderCategory.entries.forEach { c ->
                    val cnt = chart.orders.count { it.category == c }
                    FilterChip(
                        selected = catFilter == c,
                        onClick = { catFilter = if (catFilter == c) null else c },
                        label = { Text("${c.shortLabel} ($cnt)") }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { ord ->
            Card(
                onClick = { onEditOrder(ord) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(
                    1.dp,
                    when {
                        ord.isCriticalResult -> ClinicalPalette.criticalFg
                        ord.consultCallOutcome == "No Answer" -> ClinicalPalette.criticalFg
                        !ord.isWrittenOnPaperForm && ord.status.isPending -> ClinicalPalette.watchFg.copy(alpha = 0.6f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ClinicalPill(
                                ord.category.shortLabel,
                                if (ord.category == OrderCategory.BLOOD) ClinicalPalette.bloodBg else MaterialTheme.colorScheme.secondaryContainer,
                                if (ord.category == OrderCategory.BLOOD) ClinicalPalette.bloodFg else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            ClinicalPill(
                                ord.status.label,
                                if (ord.status.isPending) ClinicalPalette.watchBg else ClinicalPalette.stableBg,
                                if (ord.status.isPending) ClinicalPalette.watchFg else ClinicalPalette.stableFg
                            )
                        }
                        IconButton(onClick = { onDeleteOrder(ord) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }

                    Text(ord.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    if (ord.details.isNotBlank()) {
                        Text(ord.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // Blood Transfusion Start -> End display
                    if (ord.startedAt != null) {
                        Text(
                            "Transfusion Time: ${ClinicalTimeUtils.formatTimeRange(ord.startedAt, ord.completedAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClinicalPalette.bloodFg,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Consult (طلب عرض) Live Status + 1-tap Ordered Call Ladder & WhatsApp Ward Group Copy/Share
                    if (ord.category == OrderCategory.CONSULT) {
                        Surface(
                            color = if (ord.consultCallOutcome == "No Answer") ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = buildString {
                                        append("Consultant: ${ord.consultDoctorName.ifBlank { "Tap to pick & call" }}")
                                        if (ord.consultCallOutcome.isNotBlank()) append(" • ${ord.consultCallOutcome}")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (ord.consultAnsweredAt != null || ord.consultExpectedVisit.isNotBlank()) {
                                    Text(
                                        text = buildString {
                                            ord.consultAnsweredAt?.let { append("Answered @ ${ClinicalTimeUtils.formatTime24(it)}  •  ") }
                                            if (ord.consultExpectedVisit.isNotBlank()) append("ETA: ${ord.consultExpectedVisit}")
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val cleanSpec = ord.title
                                                .removePrefix("عرض ")
                                                .removePrefix("Consult ")
                                                .trim()
                                                .ifBlank { "باطنة" }
                                            onOpenConsultLadder(cleanSpec, ord.details)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (ar) "استشاري اليوم بالترتيب" else "Call Ladder", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onCopyConsultMsg(buildConsultWhatsAppMessage(floorTitle, chart.patient, ord)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy Group Msg", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onShareConsultMsg(buildConsultWhatsAppMessage(floorTitle, chart.patient, ord)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    if (ord.resultSummary.isNotBlank()) {
                        Surface(
                            color = if (ord.isCriticalResult) ClinicalPalette.criticalBg else ClinicalPalette.stableBg.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Result: ${ord.resultSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ord.isCriticalResult) ClinicalPalette.criticalFg else ClinicalPalette.stableFg,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = ord.isWrittenOnPaperForm,
                            onClick = { onTogglePaper(ord) },
                            label = { Text(if (ord.isWrittenOnPaperForm) "Form Written ✓" else "Write Form!", style = MaterialTheme.typography.labelSmall) }
                        )
                        TextButton(onClick = { onEditOrder(ord) }) {
                            Text(if (ord.category == OrderCategory.CONSULT) "Update Call / ETA" else "Update / Result", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 5: ADMISSION SHEET, PAPER CHECKLIST & SURGICAL / OR PATHWAY ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryAndOrTab(
    chart: PatientFullChart,
    doctors: List<DoctorEntity>,
    onUpdatePatient: (com.andalushospital.warddoctor.data.entity.PatientEntity) -> Unit,
    onLogOrEvent: (String, String) -> Unit,
    onQuickPostOpMeds: () -> Unit,
    onSavedToast: () -> Unit
) {
    val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
    val p = chart.patient
    var fullName by remember(p.id, p.fullName) { mutableStateOf(p.fullName) }
    var age by remember(p.id, p.age) { mutableStateOf(p.age.takeIf { it > 0 }) }
    var gender by remember(p.id, p.gender) { mutableStateOf(p.gender) }
    var specialty by remember(p.id, p.specialty) { mutableStateOf(p.specialty) }
    var customSpec by remember(p.id, p.customSpecialtyLabel) { mutableStateOf(p.customSpecialtyLabel) }
    var attendingName by remember(p.id, p.attendingDoctorName) { mutableStateOf(p.attendingDoctorName) }
    var attendingPhone by remember(p.id, p.attendingDoctorPhone) { mutableStateOf(p.attendingDoctorPhone) }
    var residentName by remember(p.id, p.residentName) { mutableStateOf(p.residentName) }
    var residentPhone by remember(p.id, p.residentPhone) { mutableStateOf(p.residentPhone) }

    var obDraft by remember(p.id) {
        mutableStateOf(
            ObGynDraftState(
                bloodGroupRh = p.bloodGroupRh,
                lmpInput = p.lmpDateIso,
                gravida = p.obGravida,
                nvdCount = p.obNvdCount,
                csCount = p.obCsCount,
                abortionCount = p.obAbortionCount,
                liquorLeak = p.obLiquorLeak,
                vaginalBleeding = p.obVaginalBleeding,
                abdominalPain = p.obAbdominalPain,
                fetalMovement = p.obFetalMovement,
                obNotes = p.obNotes
            )
        )
    }
    val hasExistingObData = p.specialty == Specialty.OB_GYN ||
        p.customSpecialtyLabel.contains("ob", ignoreCase = true) ||
        p.customSpecialtyLabel.contains("gyn", ignoreCase = true) ||
        p.customSpecialtyLabel.contains("نسا", ignoreCase = true) ||
        p.lmpDateIso.isNotBlank() ||
        p.obGravida > 0 || p.obNvdCount > 0 || p.obCsCount > 0 || p.obAbortionCount > 0 ||
        p.obLiquorLeak || p.obVaginalBleeding || p.obAbdominalPain || p.obFetalMovement.isNotBlank()
    var showObCard by remember(p.id, hasExistingObData) { mutableStateOf(hasExistingObData) }

    var diagnosis by remember(p.id, p.primaryDiagnosis) { mutableStateOf(p.primaryDiagnosis) }
    var chiefComplaint by remember(p.id, p.chiefComplaint) { mutableStateOf(p.chiefComplaint) }
    var hpi by remember(p.id, p.hpi) { mutableStateOf(p.hpi) }
    var pmh by remember(p.id, p.pastMedicalHistory) { mutableStateOf(p.pastMedicalHistory) }
    var homeMeds by remember(p.id, p.homeMedications) { mutableStateOf(p.homeMedications) }
    var exam by remember(p.id, p.physicalExam) { mutableStateOf(p.physicalExam) }
    var plan by remember(p.id, p.initialPlan) { mutableStateOf(p.initialPlan) }
    var allergies by remember(p.id, p.allergies) { mutableStateOf(p.allergies) }
    var ivAccess by remember(p.id, p.ivAccess) { mutableStateOf(p.ivAccess) }
    var foley by remember(p.id, p.foleyCatheter) { mutableStateOf(p.foleyCatheter) }
    var drains by remember(p.id, p.drainsNotes) { mutableStateOf(p.drainsNotes) }

    var procedure by remember(p.id, p.procedureName) { mutableStateOf(p.procedureName) }
    var postOpNote by remember(p.id, p.postOpSummary) { mutableStateOf(p.postOpSummary) }
    var admittedTimeText by remember(p.id, p.admittedAt) { mutableStateOf(ClinicalTimeUtils.formatTime24(p.admittedAt)) }
    var sentOrText by remember(p.id, p.sentToOrAt) { mutableStateOf(p.sentToOrAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }
    var retOrText by remember(p.id, p.returnedFromOrAt) { mutableStateOf(p.returnedFromOrAt?.let { ClinicalTimeUtils.formatTime24(it) } ?: "") }

    fun saveAllChanges() {
        val now = System.currentTimeMillis()
        val admTs = ClinicalTimeUtils.parseClinicalTime(admittedTimeText, now)
        val sentTs = ClinicalTimeUtils.parseClinicalTime(sentOrText, now)
        val retTs = if (sentTs != null) ClinicalTimeUtils.parseEndTimeAfter(retOrText, sentTs, now)
        else ClinicalTimeUtils.parseClinicalTime(retOrText, now)
        onUpdatePatient(
            p.copy(
                fullName = fullName.trim().ifBlank { p.fullName },
                age = age ?: 0,
                gender = gender,
                specialty = specialty,
                customSpecialtyLabel = if (specialty == Specialty.OTHER) customSpec.trim() else "",
                attendingDoctorName = attendingName.trim(),
                attendingDoctorPhone = attendingPhone.trim(),
                residentName = residentName.trim(),
                residentPhone = residentPhone.trim(),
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
                primaryDiagnosis = diagnosis.trim(),
                chiefComplaint = chiefComplaint.trim(),
                hpi = hpi.trim(),
                pastMedicalHistory = pmh.trim(),
                homeMedications = homeMeds.trim(),
                physicalExam = exam.trim(),
                initialPlan = plan.trim(),
                allergies = allergies.trim(),
                ivAccess = ivAccess.trim(),
                foleyCatheter = foley.trim(),
                drainsNotes = drains.trim(),
                procedureName = procedure.trim(),
                postOpSummary = postOpNote.trim(),
                admittedAt = admTs ?: p.admittedAt,
                sentToOrAt = sentTs ?: p.sentToOrAt,
                returnedFromOrAt = retTs ?: p.returnedFromOrAt
            )
        )
        onSavedToast()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Dedicated OB / GYN Card (auto-visible for OB/GYN & cases with OB data; 1-tap toggle for other female cases)
        if (!showObCard && gender == Gender.FEMALE) {
            FilledTonalButton(
                onClick = { showObCard = true },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Open OB / GYN Sheet (Rh, LMP → GA/EDD, Gravida & History)")
            }
        }
        AnimatedVisibility(visible = showObCard) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ObGynClerkingCard(
                    state = obDraft,
                    onStateChange = { obDraft = it }
                )
                FilledTonalButton(
                    onClick = { saveAllChanges() },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save OB / GYN & Chart Updates")
                }
            }
        }

        // Hospital Paper File Completion Checklist
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = CardExpressiveShape
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Hospital Paper Chart Checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                CheckRow("Admission History Sheet Written", p.admissionSheetWritten) { onUpdatePatient(p.copy(admissionSheetWritten = it)) }
                CheckRow("Consent Signed", p.consentSigned) { onUpdatePatient(p.copy(consentSigned = it)) }
                CheckRow("Initial Drug Sheet Transcribed", p.initialDrugSheetWritten) { onUpdatePatient(p.copy(initialDrugSheetWritten = it)) }
                CheckRow("Vitals Chart Updated", p.vitalsChartUpdated) { onUpdatePatient(p.copy(vitalsChartUpdated = it)) }
                CheckRow("Discharge Summary Ready", p.dischargeSummaryReady) { onUpdatePatient(p.copy(dischargeSummaryReady = it)) }
            }
        }

        // Clinical Alert Flags & Blood Group Select Menu
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = CardExpressiveShape
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Clinical Flags & Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = p.isPostIcu, onClick = { onUpdatePatient(p.copy(isPostIcu = !p.isPostIcu)) }, shape = CircleShape, label = { Text("Post-ICU") })
                    FilterChip(selected = p.isNpo, onClick = { onUpdatePatient(p.copy(isNpo = !p.isNpo)) }, shape = CircleShape, label = { Text("NPO") })
                    FilterChip(selected = p.isOnAnticoagulant, onClick = { onUpdatePatient(p.copy(isOnAnticoagulant = !p.isOnAnticoagulant)) }, shape = CircleShape, label = { Text("Anticoag") })
                    FilterChip(selected = p.isFallRisk, onClick = { onUpdatePatient(p.copy(isFallRisk = !p.isFallRisk)) }, shape = CircleShape, label = { Text("Fall Risk") })
                }
                if (!showObCard) {
                    val bloodOptions = listOf("", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")
                    ClinicalSelectDropdown(
                        label = if (ar) "فصيلة الدم و Rh" else "Blood Group & Rh",
                        options = bloodOptions,
                        selected = if (obDraft.bloodGroupRh in bloodOptions) obDraft.bloodGroupRh else "",
                        onSelect = { obDraft = obDraft.copy(bloodGroupRh = it) },
                        optionLabel = { it.ifBlank { if (ar) "غير محددة" else "Not recorded" } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text("Drug Allergies (Red Banner)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Editable Patient Identity & Medical Team (with Select Menus, Age Slider & Smart Doctor Pickers!)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = CardExpressiveShape
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Patient Identity & Medical Team", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Patient Full Name") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    labels = Gender.entries.map { com.andalushospital.warddoctor.ui.i18n.L10n.t(it.label) },
                    selectedIndex = Gender.entries.indexOf(gender).coerceAtLeast(0),
                    onSelect = { gender = Gender.entries[it] }
                )
                ClinicalSpecialtySelectField(
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSpecialtyChange = { sp ->
                        specialty = sp
                        if (sp != Specialty.OTHER) customSpec = ""
                    },
                    onCustomLabelChange = { customSpec = it }
                )
                ClinicalDoctorSelectField(
                    label = if (ar) "الاستشاري / الطبيب المعالج" else "Attending Dr.",
                    value = attendingName,
                    onValueChange = { attendingName = it },
                    doctors = doctors,
                    role = DoctorRole.CONSULTANT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    onSelectDoctorWithPhone = { name, phone ->
                        attendingName = name
                        if (phone.isNotBlank()) attendingPhone = phone
                    }
                )
                OutlinedTextField(
                    value = attendingPhone,
                    onValueChange = { attendingPhone = it },
                    label = { Text("Dr. Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ClinicalDoctorSelectField(
                    label = if (ar) "النائب المسؤول (Resident)" else "Resident / Sign-Under",
                    value = residentName,
                    onValueChange = { residentName = it },
                    doctors = doctors,
                    role = DoctorRole.RESIDENT,
                    specialty = specialty,
                    customSpecialtyLabel = customSpec,
                    paperSignedResidentName = p.residentName.takeIf { it.isNotBlank() },
                    onSelectDoctorWithPhone = { name, phone ->
                        residentName = name
                        if (phone.isNotBlank()) residentPhone = phone
                    }
                )
                OutlinedTextField(
                    value = residentPhone,
                    onValueChange = { residentPhone = it },
                    label = { Text("Res. Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = { saveAllChanges() },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (ar) "حفظ بيانات المريض والفريق ✓" else "Save Identity & Team ✓")
                }
            }
        }

        // Surgical / OR Pathway Card (with Exact Sent to OR -> Returned from OR Timestamps!)
        Card(
            colors = CardDefaults.cardColors(containerColor = ClinicalPalette.inOrBg.copy(alpha = 0.45f)),
            shape = CardExpressiveShape,
            border = BorderStroke(1.dp, ClinicalPalette.inOrFg.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Surgical / OR Pathway", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ClinicalPalette.inOrFg)
                    Switch(checked = p.isSurgicalCase, onCheckedChange = { onUpdatePatient(p.copy(isSurgicalCase = it)) })
                }
                if (p.isSurgicalCase) {
                    OutlinedTextField(
                        value = procedure,
                        onValueChange = { procedure = it },
                        label = { Text("Operation / Procedure Name") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 1-Tap OR Departure / Return Timestamp Buttons!
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                val now = System.currentTimeMillis()
                                sentOrText = ClinicalTimeUtils.formatTime24(now)
                                onUpdatePatient(p.copy(careStatus = CareStatus.IN_OR, sentToOrAt = now))
                                onLogOrEvent(
                                    if (ar) "دخول العمليات (OR) @ $sentOrText" else "Sent to OR @ $sentOrText",
                                    if (ar) "العملية: ${procedure.ifBlank { "جراحة" }}" else "Procedure: ${procedure.ifBlank { "Surgery" }}"
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("Send to OR Now") }
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                retOrText = ClinicalTimeUtils.formatTime24(now)
                                onUpdatePatient(p.copy(careStatus = CareStatus.POST_OP, returnedFromOrAt = now))
                                onLogOrEvent(
                                    if (ar) "خروج من العمليات (Post-Op) @ $retOrText" else "Returned from OR @ $retOrText",
                                    if (ar) "ما بعد العملية: كتابة شيت العلاج (Drug Sheet) وعلاج مرة واحدة (Once Sheet)."
                                    else "Post-Op: transcribe Drug Sheet & Once Sheet orders."
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("Returned from OR") }
                    }

                    if (p.sentToOrAt != null) {
                        Text(
                            "OR Stay: ${ClinicalTimeUtils.formatTimeRange(p.sentToOrAt, p.returnedFromOrAt)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ClinicalPalette.inOrFg,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    ClinicalTimeInputRow("Time Sent to OR (HH:mm)", sentOrText, { sentOrText = it }, allowEmpty = true)
                    ClinicalTimeInputRow("Time Returned from OR (HH:mm)", retOrText, { retOrText = it }, allowEmpty = true)

                    HorizontalDivider()
                    Text("Pre-Op Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    CheckRow("NPO / Fasting Confirmed", p.preOpNpoChecked) { onUpdatePatient(p.copy(preOpNpoChecked = it)) }
                    CheckRow("Surgical & Anesthesia Consent", p.preOpConsentChecked) { onUpdatePatient(p.copy(preOpConsentChecked = it)) }
                    CheckRow("Pre-Op Labs & ECG Reviewed", p.preOpLabsEcgChecked) { onUpdatePatient(p.copy(preOpLabsEcgChecked = it)) }
                    CheckRow("Blood Reserved (if needed)", p.preOpBloodReserved) { onUpdatePatient(p.copy(preOpBloodReserved = it)) }
                    CheckRow("IV Line & Pre-Op Meds Given", p.preOpIvMedsChecked) { onUpdatePatient(p.copy(preOpIvMedsChecked = it)) }
                    CheckRow("File Ready for OR", p.preOpFileReady) { onUpdatePatient(p.copy(preOpFileReady = it)) }

                    HorizontalDivider()
                    Text("Post-Op Return Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    CheckRow("Initial Post-Op Vitals Taken", p.postOpVitalsDone) { onUpdatePatient(p.copy(postOpVitalsDone = it)) }
                    CheckRow("Post-Op Drug Sheet Transcribed", p.postOpDrugSheetDone) { onUpdatePatient(p.copy(postOpDrugSheetDone = it)) }
                    CheckRow("Post-Op Once / Analgesia Sheet Written", p.postOpOnceSheetDone) { onUpdatePatient(p.copy(postOpOnceSheetDone = it)) }
                    CheckRow("IV Fluids & Diet / NPO Plan Set", p.postOpFluidsPlanDone) { onUpdatePatient(p.copy(postOpFluidsPlanDone = it)) }
                    CheckRow("Post-Op Labs / Hb Ordered", p.postOpLabsOrdered) { onUpdatePatient(p.copy(postOpLabsOrdered = it)) }

                    OutlinedTextField(
                        value = postOpNote,
                        onValueChange = { postOpNote = it },
                        label = { Text("Surgeon's Post-Op Orders Summary") },
                        shape = RoundedCornerShape(16.dp),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = onQuickPostOpMeds, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                        Text("Open Drug / Once Sheet to Transcribe Post-Op Meds →")
                    }
                }
            }
        }

        // Admission Clerking & Lines / Drains
        SectionHeader("Admission History & Exam Sheet")
        ClinicalTimeInputRow(
            label = "Ward / ER Entry Time (editable)",
            timeText = admittedTimeText,
            onTimeChange = { admittedTimeText = it }
        )
        OutlinedTextField(value = diagnosis, onValueChange = { diagnosis = it }, label = { Text("Primary Diagnosis") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = chiefComplaint, onValueChange = { chiefComplaint = it }, label = { Text("Chief Complaint (C/O)") }, shape = RoundedCornerShape(16.dp), minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = hpi, onValueChange = { hpi = it }, label = { Text("History of Present Illness (HPI)") }, shape = RoundedCornerShape(16.dp), minLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pmh, onValueChange = { pmh = it }, label = { Text("Past Medical & Surgical History") }, shape = RoundedCornerShape(16.dp), minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = homeMeds, onValueChange = { homeMeds = it }, label = { Text("Home Medications") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = exam, onValueChange = { exam = it }, label = { Text("Clinical Examination (O/E)") }, shape = RoundedCornerShape(16.dp), minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = plan, onValueChange = { plan = it }, label = { Text("Initial Management Plan") }, shape = RoundedCornerShape(16.dp), minLines = 2, modifier = Modifier.fillMaxWidth())

        SectionHeader("Lines, Catheters & Drains")
        OutlinedTextField(value = ivAccess, onValueChange = { ivAccess = it }, label = { Text("IV Access (e.g. 20G Rt Forearm)") }, shape = RoundedCornerShape(16.dp), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = foley, onValueChange = { foley = it }, label = { Text("Foley Catheter & Urine Output") }, shape = RoundedCornerShape(16.dp), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = drains, onValueChange = { drains = it }, label = { Text("Surgical Drains / NG Tube / Wounds") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())

        Button(
            onClick = { saveAllChanges() },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
        ) {
            Text("Save Chart Changes")
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddWardTaskDialog(
    floorNumber: Int,
    patientId: Long?,
    roomNumber: Int?,
    onDismiss: () -> Unit,
    onSave: (WardTaskEntity) -> Unit,
    existingTask: WardTaskEntity? = null
) {
    val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
    val isEditing = existingTask != null
    val key = existingTask?.id ?: -(roomNumber?.toLong() ?: 0L)

    var title by remember(key) { mutableStateOf(existingTask?.title.orEmpty()) }
    var details by remember(key) { mutableStateOf(existingTask?.details.orEmpty()) }
    var category by remember(key) { mutableStateOf(existingTask?.category ?: TaskCategory.VITALS_FOLLOWUP) }
    val initialDueMins = remember(key) {
        val d = existingTask?.dueAt
        if (d == null) {
            if (isEditing) null else 60
        } else {
            val diff = ((d - System.currentTimeMillis()) / 60_000L).toInt()
            diff.coerceIn(5, 480)
        }
    }
    var dueMinutes by remember(key) { mutableStateOf(initialDueMins) }
    var isUrgent by remember(key) { mutableStateOf(existingTask?.isUrgent ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Text(
                when {
                    isEditing -> if (ar) "تعديل المهمة / الميعاد" else "Edit Reminder / Task"
                    roomNumber != null -> "Reminder — Room $roomNumber"
                    else -> "New Ward Reminder"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What to remember?*") },
                    placeholder = { Text("e.g. Recheck BP after Lasix / Follow up CBC") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                ClinicalSelectDropdown(
                    label = if (ar) "نوع المهمة (يحدد صوت التنبيه)" else "Task Category (sets alert sound)",
                    options = TaskCategory.entries,
                    selected = category,
                    onSelect = { category = it },
                    optionLabel = { com.andalushospital.warddoctor.ui.i18n.L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        "15m" to 15,
                        "30m" to 30,
                        "1h" to 60,
                        "2h" to 120,
                        "4h" to 240,
                        (if (ar) "بدون ميعاد" else "No time") to null
                    ).forEach { (lbl, mins) ->
                        FilterChip(
                            selected = dueMinutes == mins,
                            onClick = { dueMinutes = mins },
                            label = { Text(lbl) }
                        )
                    }
                }
                ClinicalIntSliderField(
                    label = if (ar) "التنبيه الصوتي بعد" else "Alert Due In",
                    value = dueMinutes ?: 60,
                    onValueChange = { dueMinutes = it },
                    range = 5..480,
                    step = 5,
                    isUnset = dueMinutes == null,
                    showClearButton = true,
                    onClear = { dueMinutes = null },
                    valueBadgeText = { mins ->
                        val h = mins / 60
                        val m = mins % 60
                        when {
                            h == 0 -> if (ar) "$m د" else "${m}m"
                            m == 0 -> if (ar) "$h س" else "${h}h"
                            else -> if (ar) "${h}س ${m}د" else "${h}h ${m}m"
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (ar) "أولوية عاجلة (صوت الحالات الخطيرة)" else "Urgent Priority (Critical alert tone)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = isUrgent, onCheckedChange = { isUrgent = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        (existingTask ?: WardTaskEntity(
                            patientId = patientId,
                            floorNumber = floorNumber,
                            roomNumber = roomNumber,
                            title = title.trim(),
                            createdAt = now
                        )).copy(
                            title = title.trim(),
                            details = details.trim(),
                            category = category,
                            isUrgent = isUrgent,
                            dueAt = dueMinutes?.let { now + it * 60_000L }
                        )
                    )
                }
            ) { Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update") else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
