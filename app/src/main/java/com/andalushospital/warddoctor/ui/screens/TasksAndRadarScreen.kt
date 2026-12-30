package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Anti-Forget Ward Radar ("عشان ما تنساش أي حاجة في الشيفت"):
 * 1) Follow-Ups & Timed Reminders (recheck BP, OR return, RBS, callbacks — with Snooze +30m/+1h!)
 * 2) Paperwork Radar (EVERY drug not written on paper Drug/Once Sheet, unsubmitted request forms, missing Admission Sheets!)
 * 3) Pending Investigations & Consults (Labs, Radiology, Blood Cross-Match, Consult No-Answers!)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksAndRadarScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenResidentsSheet: () -> Unit
) {
    val activeFloor by viewModel.activeFloor.collectAsState()
    val tasks by viewModel.activeFloorTasks.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()

    var section by remember { mutableIntStateOf(0) } // 0 = Follow-Ups, 1 = Paper Radar, 2 = Pending Orders/Consults
    var showNewTaskDialog by remember { mutableStateOf(false) }

    val openTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }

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
    val missingAdmissionSheets = remember(charts) {
        charts.filter { !it.patient.admissionSheetWritten || (it.patient.careStatus == CareStatus.POST_OP && !it.patient.postOpDrugSheetDone) }
    }
    val totalPaperCount = unchartedPaperMeds.size + unchartedPaperOrders.size + missingAdmissionSheets.size

    val pendingOrdersAll = remember(charts) {
        charts.flatMap { c -> c.pendingOrders.map { c.patient to it } }
            .sortedWith(
                compareByDescending<Pair<com.andalushospital.warddoctor.data.entity.PatientEntity, com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity>> {
                    it.second.consultCallOutcome == "No Answer" || it.second.isCriticalResult
                }.thenBy { it.first.roomNumber }
            )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Ward To-Do & Radar", fontWeight = FontWeight.Bold)
                        Text(
                            "${activeFloor.title} • Never miss a follow-up, paper sheet, or consult",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (section == 0 && completedTasks.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearCompletedTasks() }) { Text("Clear Done") }
                    }
                    FilledTonalIconButton(onClick = onOpenResidentsSheet) {
                        Icon(Icons.Default.Badge, contentDescription = "On-Call Team")
                    }
                }
            )
        },
        floatingActionButton = {
            if (section == 0) {
                FloatingActionButton(
                    onClick = { showNewTaskDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New Reminder")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                SegmentedButton(
                    selected = section == 0,
                    onClick = { section = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text("Tasks (${openTasks.size})", maxLines = 1) }
                SegmentedButton(
                    selected = section == 1,
                    onClick = { section = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text("Paper ($totalPaperCount)", maxLines = 1) }
                SegmentedButton(
                    selected = section == 2,
                    onClick = { section = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text("Orders (${pendingOrdersAll.size})", maxLines = 1) }
            }

            when (section) {
                0 -> {
                    if (tasks.isEmpty()) {
                        EmptyWardState(
                            icon = Icons.Default.CheckCircle,
                            title = "All Clear on ${activeFloor.title}",
                            subtitle = "Tap + to add a timed BP/RBS follow-up, OR return check, or doctor callback reminder."
                        )
                    } else {
                        val now = System.currentTimeMillis()
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(openTasks + completedTasks, key = { it.id }) { task ->
                                val isOverdue = !task.isCompleted && task.dueAt != null && task.dueAt < now
                                Card(
                                    onClick = { task.patientId?.let(onOpenPatient) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isOverdue -> ClinicalPalette.criticalFg
                                            task.isUrgent && !task.isCompleted -> ClinicalPalette.watchFg.copy(alpha = 0.6f)
                                            else -> MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = task.isCompleted,
                                            onCheckedChange = { viewModel.toggleTask(task) }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                                    MaterialTheme.colorScheme.surfaceVariant,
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
                                            if (task.details.isNotBlank()) {
                                                Text(task.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (task.dueAt != null && !task.isCompleted) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (isOverdue) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary)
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
                                        IconButton(onClick = { viewModel.deleteTask(task) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(17.dp))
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
                            icon = Icons.Default.Description,
                            title = "100% Paperwork Caught Up!",
                            subtitle = "Every Admission Sheet, Drug Sheet, Once Sheet, and Lab/Radiology form on ${activeFloor.title} is written on paper."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(unchartedPaperMeds, key = { "med_${it.second.id}" }) { (patient, med) ->
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = false, onCheckedChange = { viewModel.toggleMedicationPaper(med) })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Room ${patient.roomNumber} • Write on ${med.sheetType.shortLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text("${med.drugName} ${med.dose} ${med.route} ${med.frequency}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(patient.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            items(unchartedPaperOrders, key = { "ord_${it.second.id}" }) { (patient, ord) ->
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = false, onCheckedChange = { viewModel.toggleOrderPaper(ord) })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Room ${patient.roomNumber} • Write ${ord.category.label} Form",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ClinicalPalette.watchFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(ord.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(patient.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            items(missingAdmissionSheets, key = { "chart_${it.patient.id}" }) { chart ->
                                val p = chart.patient
                                Card(
                                    onClick = { onOpenPatient(p.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Description, contentDescription = null, tint = ClinicalPalette.watchFg)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Room ${p.roomNumber} — ${p.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (!p.admissionSheetWritten) "Admission History Sheet not marked written"
                                                else "Post-Op Drug Sheet not marked transcribed",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ClinicalPalette.watchFg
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
                            icon = Icons.Default.Science,
                            title = "No Pending Orders or Consults",
                            subtitle = "All Labs, Radiology, Blood requests, and Specialty Consults on ${activeFloor.title} are reviewed."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(pendingOrdersAll, key = { it.second.id }) { (patient, ord) ->
                                Card(
                                    onClick = { onOpenPatient(patient.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(
                                        1.dp,
                                        if (ord.consultCallOutcome == "No Answer" || ord.isCriticalResult) ClinicalPalette.criticalFg
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
