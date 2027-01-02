package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Anti-Forget Ward Radar (PixelPlayer Material 3 Expressive layout — zero overlapping FABs!):
 * 1) Follow-Ups & Timed Reminders
 * 2) Paperwork Radar (uncharted Drug/Once/Lab/Admission Sheets)
 * 3) Pending Investigations & Consults
 */
@Composable
fun TasksAndRadarScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenResidentsSheet: () -> Unit,
    onBackToSheet: (() -> Unit)? = null
) {
    val activeFloor by viewModel.activeFloor.collectAsState()
    val tasks by viewModel.activeFloorTasks.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()

    var section by remember { mutableIntStateOf(0) } // 0 = Follow-Ups, 1 = Paper Radar, 2 = Pending Orders/Consults
    var showNewTaskDialog by remember { mutableStateOf(false) }
    var urgentOnly by remember { mutableStateOf(false) }
    val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic

    val openTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }
    val patientById = remember(charts) { charts.associate { it.patient.id to it.patient } }

    val unchartedPaperMeds = remember(charts) {
        charts.flatMap { c ->
            c.medications
                .filter { !it.isWrittenOnPaperSheet && (it.isActive || it.sheetType.name == "ONCE_SHEET") }
                .map { c.patient to it }
        }
    }
    val unchartedPaperOrders = remember(charts) {
        charts.flatMap { c ->
            c.orders
                .filter { !it.isWrittenOnPaperForm && it.status.isPending }
                .map { c.patient to it }
        }
    }
    val missingAdmissionPatients = remember(charts) {
        charts.map { it.patient }.filter { !it.admissionSheetWritten }
    }
    val missingPostOpSheetPatients = remember(charts) {
        charts.map { it.patient }.filter { it.careStatus == CareStatus.POST_OP && !it.postOpDrugSheetDone }
    }
    val totalPaperCount = unchartedPaperMeds.size + unchartedPaperOrders.size +
        missingAdmissionPatients.size + missingPostOpSheetPatients.size

    val pendingOrdersAll = remember(charts) {
        charts.flatMap { c -> c.pendingOrders.map { c.patient to it } }
            .sortedWith(
                compareByDescending<Pair<PatientEntity, ClinicalOrderEntity>> {
                    it.second.consultCallOutcome == "No Answer" || it.second.isCriticalResult
                }.thenBy { it.first.roomNumber }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // 1. TOP NAVIGATION BAR (Clear 1-tap return to Ward Sheet — Trunk Test Q4 PASS)
        if (onBackToSheet != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onBackToSheet,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (ar) "العودة لورقة الدور" else "Back to Ward Sheet",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (ar) "ورقة الدور" else "Ward Sheet",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.Badge,
                    contentDescription = "On-Call Team",
                    onClick = onOpenResidentsSheet,
                    circular = true
                )
            }
        }

        // 1b. EXPRESSIVE HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = if (onBackToSheet != null) 4.dp else 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ward Radar",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${activeFloor.title} • Follow-ups, paperwork & pending orders",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onBackToSheet == null) {
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.Badge,
                    contentDescription = "On-Call Team",
                    onClick = onOpenResidentsSheet,
                    circular = true
                )
            }
        }

        // 2. PIXELPLAYER CONNECTED TOGGLE TABS
        ExpressiveConnectedToggleRow(
            labels = listOf(
                "Tasks (${openTasks.size})",
                "Paper ($totalPaperCount)",
                "Orders (${pendingOrdersAll.size})"
            ),
            selectedIndex = section,
            onSelect = { section = it },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        )

        // 3. ROUNDED WORKSPACE SHEET
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            if (section == 0) {
                // Balanced toolbar: New Reminder + 1-Tap Urgent Filter / Clear Done
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showNewTaskDialog = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Reminder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { urgentOnly = !urgentOnly },
                            shape = CircleShape,
                            color = if (urgentOnly) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (urgentOnly) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = if (urgentOnly) {
                                        if (ar) "العاجل فقط ✓" else "Urgent Only ✓"
                                    } else {
                                        if (ar) "عاجل فقط" else "Urgent Only"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (completedTasks.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearCompletedTasks() }) {
                                Text("Clear Done (${completedTasks.size})")
                            }
                        }
                    }
                }
            }

            when (section) {
                0 -> {
                    val now = System.currentTimeMillis()
                    val orderedTasks = remember(openTasks, completedTasks, urgentOnly) {
                        val all = openTasks + completedTasks
                        if (urgentOnly) all.filter { !it.isCompleted && (it.isUrgent || (it.dueAt != null && it.dueAt < now)) }
                        else all
                    }
                    if (orderedTasks.isEmpty()) {
                        EmptyWardState(
                            icon = Icons.Rounded.CheckCircle,
                            title = if (urgentOnly) (if (ar) "لا توجد مهام عاجلة الآن" else "No Urgent Tasks Right Now")
                            else "All Clear on ${activeFloor.title}",
                            subtitle = if (urgentOnly) (if (ar) "اضغط «العاجل فقط» لعرض كل المهام." else "Tap Urgent Only to show all tasks.")
                            else "Tap New Reminder to schedule a BP/RBS recheck, OR return, or doctor callback."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(orderedTasks, key = { it.id }, contentType = { "task_row" }) { task ->
                                val isOverdue = !task.isCompleted && task.dueAt != null && task.dueAt < now
                                Card(
                                    onClick = { task.patientId?.let(onOpenPatient) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isOverdue) ClinicalPalette.criticalSurface
                                        else MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    border = when {
                                        isOverdue -> BorderStroke(1.2.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.55f))
                                        task.isUrgent && !task.isCompleted -> BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.45f))
                                        else -> null
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = task.isCompleted,
                                            onCheckedChange = { viewModel.toggleTask(task) }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                task.roomNumber?.let { rm ->
                                                    ClinicalPill(
                                                        "Room $rm",
                                                        MaterialTheme.colorScheme.primaryContainer,
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                                ClinicalPill(
                                                    task.category.label,
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (isOverdue) {
                                                    ClinicalPill("OVERDUE", ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                                                }
                                            }
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            patientById[task.patientId]?.let { tp ->
                                                if (tp.attendingDoctorName.isNotBlank()) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                                        Text(
                                                            "${tp.fullName} • ${tp.attendingDoctorName}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                            if (task.details.isNotBlank()) {
                                                Text(task.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (task.dueAt != null && !task.isCompleted) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (isOverdue) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary)
                                                    Text(
                                                        "Due ${ClinicalTimeUtils.formatTime24(task.dueAt)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isOverdue) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                                                    )
                                                    TextButton(
                                                        onClick = { viewModel.snoozeTask(task, 30) },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) { Text("+30m", style = MaterialTheme.typography.labelSmall) }
                                                    TextButton(
                                                        onClick = { viewModel.snoozeTask(task, 60) },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) { Text("+1h", style = MaterialTheme.typography.labelSmall) }
                                                }
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteTask(task) }, modifier = Modifier.size(44.dp)) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (totalPaperCount == 0) {
                        EmptyWardState(
                            icon = Icons.Rounded.Description,
                            title = "100% Paperwork Caught Up!",
                            subtitle = "Every Admission Sheet, Drug Sheet, Once Sheet, and Lab/Radiology form on ${activeFloor.title} is written on paper."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(unchartedPaperMeds, key = { "med_${it.second.id}" }, contentType = { "paper_med" }) { (patient, med) ->
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = false, onCheckedChange = { viewModel.toggleMedicationPaper(med) })
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "Room ${patient.roomNumber} • Write on ${med.sheetType.shortLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text("${med.drugName} ${med.dose} ${med.route} ${med.frequency}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                if (patient.attendingDoctorName.isNotBlank()) "${patient.fullName} • ${patient.attendingDoctorName}" else patient.fullName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            items(unchartedPaperOrders, key = { "ord_${it.second.id}" }, contentType = { "paper_ord" }) { (patient, ord) ->
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = false, onCheckedChange = { viewModel.toggleOrderPaper(ord) })
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "Room ${patient.roomNumber} • Write ${ord.category.label} Form",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(ord.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                if (patient.attendingDoctorName.isNotBlank()) "${patient.fullName} • ${patient.attendingDoctorName}" else patient.fullName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            items(missingAdmissionPatients, key = { "adm_${it.id}" }, contentType = { "paper_adm" }) { p ->
                                Card(
                                    onClick = { onOpenPatient(p.id) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = false,
                                            onCheckedChange = { viewModel.updatePatient(p.copy(admissionSheetWritten = true)) }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                if (ar) "غرفة ${p.roomNumber} • ورقة الدخول (Admission Sheet)"
                                                else "Room ${p.roomNumber} • Admission History Sheet",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                if (p.attendingDoctorName.isNotBlank()) "${p.fullName} • ${p.attendingDoctorName}" else p.fullName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            items(missingPostOpSheetPatients, key = { "postop_${it.id}" }, contentType = { "paper_postop" }) { p ->
                                Card(
                                    onClick = { onOpenPatient(p.id) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = false,
                                            onCheckedChange = { viewModel.updatePatient(p.copy(postOpDrugSheetDone = true)) }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                if (ar) "غرفة ${p.roomNumber} • ورقة علاج ما بعد العملية (Post-Op)"
                                                else "Room ${p.roomNumber} • Post-Op Drug Sheet",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                if (p.attendingDoctorName.isNotBlank()) "${p.fullName} • ${p.attendingDoctorName}" else p.fullName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (pendingOrdersAll.isEmpty()) {
                        EmptyWardState(
                            icon = Icons.Rounded.Science,
                            title = "No Pending Orders or Consults",
                            subtitle = "All Labs, Radiology, Blood requests, and Specialty Consults on ${activeFloor.title} are reviewed."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(pendingOrdersAll, key = { it.second.id }, contentType = { "order_card" }) { (patient, ord) ->
                                val isUrgentOrder = ord.consultCallOutcome == "No Answer" || ord.isCriticalResult
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = CardExpressiveShape,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isUrgentOrder) ClinicalPalette.criticalSurface
                                        else MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    border = if (isUrgentOrder) BorderStroke(1.2.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.55f)) else null
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ClinicalPill("Room ${patient.roomNumber}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                            ClinicalPill(
                                                ord.category.shortLabel,
                                                if (ord.category == OrderCategory.BLOOD) ClinicalPalette.bloodBg else MaterialTheme.colorScheme.secondaryContainer,
                                                if (ord.category == OrderCategory.BLOOD) ClinicalPalette.bloodFg else MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            ClinicalPill(ord.status.label, ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                                        }
                                        Text("${ord.title} — ${patient.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (patient.attendingDoctorName.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                                Text(patient.attendingDoctorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (ord.category == OrderCategory.CONSULT) {
                                            Text(
                                                buildString {
                                                    append("Consultant: ${ord.consultDoctorName.ifBlank { "Not called yet" }}")
                                                    if (ord.consultCallOutcome.isNotBlank()) append(" • ${ord.consultCallOutcome}")
                                                    if (ord.consultExpectedVisit.isNotBlank()) append(" • ETA: ${ord.consultExpectedVisit}")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (ord.consultCallOutcome == "No Answer") ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else if (ord.resultSummary.isNotBlank()) {
                                            Text("Result: ${ord.resultSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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

    if (showNewTaskDialog) {
        AddWardTaskDialog(
            floorNumber = activeFloor.floorNumber,
            patientId = null,
            roomNumber = null,
            onDismiss = { showNewTaskDialog = false },
            onSave = { task ->
                viewModel.addTask(task)
                showNewTaskDialog = false
            }
        )
    }
}
