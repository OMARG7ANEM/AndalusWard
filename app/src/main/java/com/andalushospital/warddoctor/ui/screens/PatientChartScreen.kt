package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.NoteAdd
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.MedicationSheetType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.ClinicalTimelineBuilder
import com.andalushospital.warddoctor.domain.TimelineCategory
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ClinicalTimeInputRow
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.QuickActionChip
import com.andalushospital.warddoctor.ui.components.SectionHeader
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.components.VitalsTrendChart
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
    val chart by remember(patientId) { viewModel.observePatientChart(patientId) }.collectAsState(initial = null)
    val activeFloor by viewModel.activeFloor.collectAsState()
    val floors by viewModel.floors.collectAsState()
    val doctors by viewModel.doctors.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDischargeConfirm by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    var showVitalsDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showCallDialog by remember { mutableStateOf(false) }
    var showAddMedSheet by remember { mutableStateOf<MedicationSheetType?>(null) }
    var showAddOrderCat by remember { mutableStateOf<OrderCategory?>(null) }
    var editingOrder by remember { mutableStateOf<ClinicalOrderEntity?>(null) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    val currentChart = chart
    if (currentChart == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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

    // Auto-lookup today's On-Call Resident for this patient's specialty (Sign-Under helper!)
    val signUnderResident = remember(doctors, p.specialty, p.customSpecialtyLabel, p.residentName) {
        doctors.firstOrNull {
            it.role == DoctorRole.RESIDENT && it.isOnDutyToday &&
                (if (p.customSpecialtyLabel.isNotBlank()) it.displaySpecialty.equals(p.customSpecialtyLabel, true)
                else it.specialty == p.specialty)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Room ${p.roomNumber} — ${p.fullName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentChart.displaySpecialty} • ${p.age}${p.gender.shortLabel} • ${p.attendingDoctorName.ifBlank { "No Attending" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = { onOpenAiForRoom(p.roomNumber) }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Voice / Scan for Room")
                    }
                    IconButton(onClick = onOpenResidentsSheet) {
                        Icon(Icons.Default.Badge, contentDescription = "On-Call Team")
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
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
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact Sticky Clinical Context Header
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (p.primaryDiagnosis.isNotBlank()) {
                        Text(
                            text = p.primaryDiagnosis,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val (acBg, acFg) = ClinicalPalette.acuityColors(p.acuity)
                        ClinicalPill(
                            text = p.acuity.label,
                            containerColor = acBg,
                            contentColor = acFg,
                            modifier = Modifier.clickable {
                                val next = when (p.acuity) {
                                    AcuityLevel.STABLE -> AcuityLevel.WATCH
                                    AcuityLevel.WATCH -> AcuityLevel.CRITICAL
                                    AcuityLevel.CRITICAL -> AcuityLevel.STABLE
                                }
                                viewModel.updatePatient(p.copy(acuity = next))
                            }
                        )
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
                                            viewModel.logEvent(
                                                com.andalushospital.warddoctor.data.entity.ClinicalEventEntity(
                                                    patientId = p.id,
                                                    eventType = if (st == CareStatus.POST_OP) com.andalushospital.warddoctor.data.model.EventType.POST_OP_RETURN
                                                    else com.andalushospital.warddoctor.data.model.EventType.HANDOVER_NOTE,
                                                    title = "Status changed → ${st.label} @ ${ClinicalTimeUtils.formatTime24(now)}",
                                                    details = "Room ${p.roomNumber} moved from ${p.careStatus.label} to ${st.label}.",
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
                        if (p.allergies.isNotBlank()) {
                            ClinicalPill("ALLERGY: ${p.allergies}", ClinicalPalette.allergyBg, ClinicalPalette.allergyFg, icon = Icons.Default.Warning)
                        }
                    }

                    // Auto Sign-Under Resident Reminder Bar
                    val signName = signUnderResident?.name ?: p.residentName
                    if (signName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Sign under Resident: $signName",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            val phone = signUnderResident?.phone?.ifBlank { p.residentPhone } ?: p.residentPhone
                            if (phone.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call Res", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // 5 Clean Material 3 Tabs
            val tabs = listOf(
                "Timeline",
                "Vitals (${currentChart.vitals.size})",
                "Sheets (${currentChart.activeDrugSheet.size + currentChart.onceSheetMeds.size})",
                "Orders (${currentChart.pendingOrders.size})",
                "Chart / OR"
            )
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) }
                    )
                }
            }

            // Tab Contents
            when (selectedTab) {
                0 -> TimelineAndEventsTab(
                    chart = currentChart,
                    onQuickEvent = { showEventDialog = true },
                    onQuickCall = { showCallDialog = true },
                    onQuickTask = { showAddTaskDialog = true },
                    onDeleteEvent = { viewModel.deleteEvent(it) }
                )

                1 -> VitalsTab(
                    chart = currentChart,
                    onAddVitals = { showVitalsDialog = true },
                    onTogglePaper = { viewModel.toggleVitalPaperCharted(it) },
                    onDelete = { viewModel.deleteVital(it) }
                )

                2 -> MedicationSheetsTab(
                    chart = currentChart,
                    onAddDrug = { showAddMedSheet = it },
                    onTogglePaper = { viewModel.toggleMedicationPaper(it) },
                    onToggleAdministered = { viewModel.toggleMedicationAdministered(it) },
                    onToggleActive = { viewModel.toggleMedicationActive(it) },
                    onDelete = { viewModel.deleteMedication(it) }
                )

                3 -> OrdersAndConsultsTab(
                    chart = currentChart,
                    floorTitle = patientFloorTitle,
                    onAddOrder = { showAddOrderCat = it },
                    onTogglePaper = { viewModel.toggleOrderPaper(it) },
                    onEditOrder = { editingOrder = it },
                    onDeleteOrder = { viewModel.deleteClinicalOrder(it) },
                    onCopyConsultMsg = { msg ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Consult Update", msg))
                        viewModel.showMessage("Copied Consult update for Ward WhatsApp Group")
                    },
                    onShareConsultMsg = { msg ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share to Ward Doctors WhatsApp"))
                    }
                )

                4 -> HistoryAndOrTab(
                    chart = currentChart,
                    onUpdatePatient = { viewModel.updatePatient(it) },
                    onLogOrEvent = { title, details ->
                        viewModel.logEvent(
                            com.andalushospital.warddoctor.data.entity.ClinicalEventEntity(
                                patientId = p.id,
                                eventType = com.andalushospital.warddoctor.data.model.EventType.POST_OP_RETURN,
                                title = title,
                                details = details
                            )
                        )
                    },
                    onQuickPostOpMeds = {
                        selectedTab = 2
                        showAddMedSheet = MedicationSheetType.DRUG_SHEET
                    },
                    onSavedToast = { viewModel.showMessage("Patient chart saved") }
                )
            }
        }
    }

    // ==================== DIALOGS ====================
    if (showVitalsDialog) {
        QuickVitalsDialog(
            chart = currentChart,
            onDismiss = { showVitalsDialog = false },
            onSave = { v ->
                viewModel.recordVital(v)
                showVitalsDialog = false
            }
        )
    }

    if (showEventDialog) {
        QuickEventDialog(
            patient = p,
            customEventPresets = customOptions.filter { it.optionType == CustomOptionType.EVENT_PRESET }.map { it.label },
            onAddCustomPreset = { viewModel.addCustomOption(CustomOptionType.EVENT_PRESET, it) },
            onDismiss = { showEventDialog = false },
            onSave = { ev ->
                viewModel.logEvent(ev)
                showEventDialog = false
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

    showAddMedSheet?.let { sheet ->
        val optType = if (sheet == MedicationSheetType.ONCE_SHEET) CustomOptionType.ONCE_PRESET else CustomOptionType.DRUG_PRESET
        AddMedicationDialog(
            patient = p,
            initialSheetType = sheet,
            customPresets = customOptions.filter { it.optionType == optType }.map { it.label },
            onAddCustomPreset = { st, lbl ->
                val t = if (st == MedicationSheetType.ONCE_SHEET) CustomOptionType.ONCE_PRESET else CustomOptionType.DRUG_PRESET
                viewModel.addCustomOption(t, lbl)
            },
            onDismiss = { showAddMedSheet = null },
            onSave = { med ->
                viewModel.addMedication(med)
                showAddMedSheet = null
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

    if (showAddTaskDialog) {
        AddWardTaskDialog(
            floorNumber = p.floorNumber,
            patientId = p.id,
            roomNumber = p.roomNumber,
            onDismiss = { showAddTaskDialog = false },
            onSave = { task ->
                viewModel.addTask(task)
                showAddTaskDialog = false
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
    onDeleteEvent: (com.andalushospital.warddoctor.data.entity.ClinicalEventEntity) -> Unit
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (tableMode) "Master Clinical Time Table (${timelineRows.size})" else "Events & Doctor Calls (${chart.events.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = tableMode,
                        onClick = { tableMode = true },
                        leadingIcon = { Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Time Table") }
                    )
                    FilterChip(
                        selected = !tableMode,
                        onClick = { tableMode = false },
                        leadingIcon = { Icon(Icons.Default.ViewAgenda, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Events") }
                    )
                }
            }
        }

        if (tableMode) {
            // Structured Hospital Chronological Time Table Header
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            "TIME / DURATION",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.width(104.dp)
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
                Surface(
                    color = if (row.isAlert) ClinicalPalette.criticalBg.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.width(104.dp).padding(end = 6.dp)) {
                            Text(
                                text = row.timeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(3.dp))
                            ClinicalPill(row.category.label, catBg, catFg)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                            IconButton(onClick = { onDeleteEvent(ev) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (ev.details.isNotBlank()) {
                            Text(ev.details, style = MaterialTheme.typography.bodySmall)
                        }
                        if (ev.contactedPerson.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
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
    onTogglePaper: (com.andalushospital.warddoctor.data.entity.VitalSignEntity) -> Unit,
    onDelete: (com.andalushospital.warddoctor.data.entity.VitalSignEntity) -> Unit
) {
    val sorted = remember(chart.vitals) { chart.vitals.sortedByDescending { it.recordedAt } }
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(onClick = onAddVitals, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record Vitals (BP • Pulse • SpO2 • GCS)")
            }
        }
        item { VitalsTrendChart(vitals = sorted) }
        items(sorted, key = { it.id }) { v ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        IconButton(onClick = { onDelete(v) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        VitalMetricCell("BP", if (v.bpSystolic != null && v.bpDiastolic != null) "${v.bpSystolic}/${v.bpDiastolic}" else "—", (v.bpSystolic != null && (v.bpSystolic >= 160 || v.bpSystolic <= 95)), Modifier.weight(1.1f))
                        VitalMetricCell("Pulse", v.heartRate?.toString() ?: "—", v.heartRate != null && (v.heartRate > 110 || v.heartRate < 50), Modifier.weight(0.85f))
                        VitalMetricCell("SpO2", v.spo2?.let { "$it%" } ?: "—", v.spo2 != null && v.spo2 < 94, Modifier.weight(0.85f))
                        VitalMetricCell("GCS", "${v.gcs ?: 15}/15", (v.gcs ?: 15) < 15, Modifier.weight(0.85f))
                    }
                    val extras = buildList {
                        if (v.oxygenSupport.isSupplemental) add("O2: ${v.oxygenSupport.label}")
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
    onAddDrug: (MedicationSheetType) -> Unit,
    onTogglePaper: (MedicationEntity) -> Unit,
    onToggleAdministered: (MedicationEntity) -> Unit,
    onToggleActive: (MedicationEntity) -> Unit,
    onDelete: (MedicationEntity) -> Unit
) {
    var activeSheet by remember { mutableStateOf(MedicationSheetType.DRUG_SHEET) }
    val list = if (activeSheet == MedicationSheetType.DRUG_SHEET) {
        chart.medications.filter { it.sheetType == MedicationSheetType.DRUG_SHEET }
            .sortedByDescending { it.isActive }
    } else {
        chart.onceSheetMeds.sortedByDescending { it.createdAt }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeSheet == MedicationSheetType.DRUG_SHEET,
                    onClick = { activeSheet = MedicationSheetType.DRUG_SHEET },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Drug Sheet (${chart.activeDrugSheet.size})") }
                SegmentedButton(
                    selected = activeSheet == MedicationSheetType.ONCE_SHEET,
                    onClick = { activeSheet = MedicationSheetType.ONCE_SHEET },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Once Sheet (${chart.onceSheetMeds.size})") }
            }
        }

        item {
            Button(onClick = { onAddDrug(activeSheet) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add to ${activeSheet.label}")
            }
        }

        items(list, key = { it.id }) { med ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(
                    1.dp,
                    if (!med.isWrittenOnPaperSheet && med.isActive) ClinicalPalette.watchFg.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        IconButton(onClick = { onDelete(med) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(17.dp))
                        }
                    }

                    if (med.indication.isNotBlank()) {
                        Text("Note: ${med.indication}", style = MaterialTheme.typography.bodySmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = med.isWrittenOnPaperSheet,
                            onClick = { onTogglePaper(med) },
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
    onTogglePaper: (ClinicalOrderEntity) -> Unit,
    onEditOrder: (ClinicalOrderEntity) -> Unit,
    onDeleteOrder: (ClinicalOrderEntity) -> Unit,
    onCopyConsultMsg: (String) -> Unit,
    onShareConsultMsg: (String) -> Unit
) {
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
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
                        IconButton(onClick = { onDeleteOrder(ord) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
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

                    // Consult (طلب عرض) Live Status + 1-tap WhatsApp Ward Group Copy/Share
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
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

@Composable
private fun HistoryAndOrTab(
    chart: PatientFullChart,
    onUpdatePatient: (com.andalushospital.warddoctor.data.entity.PatientEntity) -> Unit,
    onLogOrEvent: (String, String) -> Unit,
    onQuickPostOpMeds: () -> Unit,
    onSavedToast: () -> Unit
) {
    val p = chart.patient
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hospital Paper File Completion Checklist
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Hospital Paper Chart Checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                CheckRow("Admission History Sheet Written", p.admissionSheetWritten) { onUpdatePatient(p.copy(admissionSheetWritten = it)) }
                CheckRow("Consent Signed", p.consentSigned) { onUpdatePatient(p.copy(consentSigned = it)) }
                CheckRow("Initial Drug Sheet Transcribed", p.initialDrugSheetWritten) { onUpdatePatient(p.copy(initialDrugSheetWritten = it)) }
                CheckRow("Vitals Chart Updated", p.vitalsChartUpdated) { onUpdatePatient(p.copy(vitalsChartUpdated = it)) }
                CheckRow("Discharge Summary Ready", p.dischargeSummaryReady) { onUpdatePatient(p.copy(dischargeSummaryReady = it)) }
            }
        }

        // Clinical Alert Flags
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Clinical Flags & Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = p.isPostIcu, onClick = { onUpdatePatient(p.copy(isPostIcu = !p.isPostIcu)) }, label = { Text("Post-ICU") })
                    FilterChip(selected = p.isNpo, onClick = { onUpdatePatient(p.copy(isNpo = !p.isNpo)) }, label = { Text("NPO") })
                    FilterChip(selected = p.isOnAnticoagulant, onClick = { onUpdatePatient(p.copy(isOnAnticoagulant = !p.isOnAnticoagulant)) }, label = { Text("Anticoag") })
                    FilterChip(selected = p.isFallRisk, onClick = { onUpdatePatient(p.copy(isFallRisk = !p.isFallRisk)) }, label = { Text("Fall Risk") })
                }
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text("Drug Allergies (Red Banner)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Surgical / OR Pathway Card (with Exact Sent to OR -> Returned from OR Timestamps!)
        Card(
            colors = CardDefaults.cardColors(containerColor = ClinicalPalette.inOrBg.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ClinicalPalette.inOrFg.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                onLogOrEvent("Sent to OR @ $sentOrText", "Procedure: ${procedure.ifBlank { "Surgery" }}")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Send to OR Now") }
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                retOrText = ClinicalTimeUtils.formatTime24(now)
                                onUpdatePatient(p.copy(careStatus = CareStatus.POST_OP, returnedFromOrAt = now))
                                onLogOrEvent("Returned from OR @ $retOrText", "Post-Op: transcribe Drug Sheet & Once Sheet orders.")
                            },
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
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = onQuickPostOpMeds, modifier = Modifier.fillMaxWidth()) {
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
        OutlinedTextField(value = diagnosis, onValueChange = { diagnosis = it }, label = { Text("Primary Diagnosis") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = chiefComplaint, onValueChange = { chiefComplaint = it }, label = { Text("Chief Complaint (C/O)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = hpi, onValueChange = { hpi = it }, label = { Text("History of Present Illness (HPI)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pmh, onValueChange = { pmh = it }, label = { Text("Past Medical & Surgical History") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = homeMeds, onValueChange = { homeMeds = it }, label = { Text("Home Medications") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = exam, onValueChange = { exam = it }, label = { Text("Clinical Examination (O/E)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = plan, onValueChange = { plan = it }, label = { Text("Initial Management Plan") }, minLines = 2, modifier = Modifier.fillMaxWidth())

        SectionHeader("Lines, Catheters & Drains")
        OutlinedTextField(value = ivAccess, onValueChange = { ivAccess = it }, label = { Text("IV Access (e.g. 20G Rt Forearm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = foley, onValueChange = { foley = it }, label = { Text("Foley Catheter & Urine Output") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = drains, onValueChange = { drains = it }, label = { Text("Surgical Drains / NG Tube / Wounds") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                val now = System.currentTimeMillis()
                val admTs = ClinicalTimeUtils.parseClinicalTime(admittedTimeText, now)
                val sentTs = ClinicalTimeUtils.parseClinicalTime(sentOrText, now)
                val retTs = if (sentTs != null) ClinicalTimeUtils.parseEndTimeAfter(retOrText, sentTs, now)
                else ClinicalTimeUtils.parseClinicalTime(retOrText, now)
                onUpdatePatient(
                    p.copy(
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
            },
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
    onSave: (WardTaskEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TaskCategory.VITALS_FOLLOWUP) }
    var dueMinutes by remember { mutableStateOf<Int?>(60) }
    var isUrgent by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (roomNumber != null) "Reminder — Room $roomNumber" else "New Ward Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What to remember?*") },
                    placeholder = { Text("e.g. Recheck BP after Lasix / Follow up CBC") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Due In", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        "15m" to 15,
                        "30m" to 30,
                        "1h" to 60,
                        "2h" to 120,
                        "4h" to 240,
                        "No time" to null
                    ).forEach { (lbl, mins) ->
                        FilterChip(
                            selected = dueMinutes == mins,
                            onClick = { dueMinutes = mins },
                            label = { Text(lbl) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        TaskCategory.VITALS_FOLLOWUP,
                        TaskCategory.POST_OP_CHECK,
                        TaskCategory.LAB_FOLLOWUP,
                        TaskCategory.BLOOD_FOLLOWUP,
                        TaskCategory.DOCTOR_CALLBACK
                    ).forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Urgent Priority", style = MaterialTheme.typography.bodyMedium)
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
                        WardTaskEntity(
                            patientId = patientId,
                            floorNumber = floorNumber,
                            roomNumber = roomNumber,
                            title = title.trim(),
                            details = details.trim(),
                            category = category,
                            isUrgent = isUrgent,
                            dueAt = dueMinutes?.let { now + it * 60_000L },
                            createdAt = now
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
