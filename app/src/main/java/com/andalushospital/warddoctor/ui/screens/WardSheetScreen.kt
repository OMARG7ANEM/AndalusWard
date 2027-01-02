package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.OrderCategory
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.domain.VitalAlertEvaluator
import com.andalushospital.warddoctor.domain.VitalAlertThresholds
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlinx.coroutines.launch

private val DOCTOR_PREFIX_REGEX = Regex("^(?:أ\\.د\\s*/\\s*|أ\\.د\\.?\\s+|د\\s*/\\s*|د\\.?\\s+|Prof\\.?\\s*Dr\\.?\\s+|Dr\\.?\\s+)", RegexOption.IGNORE_CASE)

/** Strips duplicate "Dr." / "أ.د/" prefixes and formats cleanly for the active UI language. */
internal fun formatDoctorDisplayName(raw: String, isArabic: Boolean): String {
    val clean = raw.trim().replace(DOCTOR_PREFIX_REGEX, "").trim()
    if (clean.isBlank()) return ""
    return if (isArabic) "أ.د/ $clean" else "Dr. $clean"
}

/** Arabic short department bubble exactly like the paper ("باطنة", "جراحة" ...). */
private fun paperDepartment(chart: PatientFullChart, isArabic: Boolean = L10n.isArabic): String {
    val p = chart.patient
    if (p.customSpecialtyLabel.isNotBlank()) return p.customSpecialtyLabel
    if (!isArabic) return p.specialty.shortCode
    return when (p.specialty) {
        Specialty.INTERNAL_MEDICINE -> "باطنة"
        Specialty.GENERAL_SURGERY -> "جراحة"
        Specialty.OB_GYN -> "نسا"
        Specialty.ORTHOPEDICS -> "عظام"
        Specialty.UROLOGY -> "مسالك"
        Specialty.CARDIOLOGY -> "قلب"
        Specialty.NEUROLOGY -> "مخ وأعصاب"
        Specialty.PULMONOLOGY -> "صدر"
        Specialty.NEPHROLOGY -> "كلى"
        Specialty.PEDIATRICS -> "أطفال"
        Specialty.ONCOLOGY -> "أورام"
        Specialty.VASCULAR -> "أوعية"
        Specialty.POST_ICU -> "بعد العناية"
        else -> L10n.tr(p.specialty.label)
    }
}

private fun shortLine(raw: String, max: Int = 22): String {
    val t = raw.trim().replace('\n', ' ')
    return if (t.length <= max) t else t.take(max - 1) + "…"
}

private fun formatCompactVitalsLine(chart: PatientFullChart): String {
    val v = chart.latestVital ?: return ""
    return buildList {
        if (v.bpSystolic != null && v.bpDiastolic != null) add("BP ${v.bpSystolic}/${v.bpDiastolic}")
        v.heartRate?.let { add("HR $it") }
        v.spo2?.let { s ->
            val o2 = if (v.oxygenSupport.isSupplemental) {
                " (${v.oxygenLiters?.let { "${it.toInt()}L" } ?: v.oxygenSupport.label})"
            } else ""
            add("SpO2 $s%$o2")
        }
        v.temperature?.let { add("T ${"%.1f".format(it)}°") }
        v.rbs?.let { add("RBS $it") }
    }.joinToString(" • ")
}

/** Builds a plain-text copy of the full floor sheet (paper style) for WhatsApp / notes. */
internal fun buildPaperSheetText(
    title: String,
    charts: List<PatientFullChart>,
    isArabic: Boolean = L10n.isArabic
): String = buildString {
    appendLine(title)
    appendLine("────────────")
    charts.sortedBy { it.patient.roomNumber }.forEach { c ->
        val p = c.patient
        append("(${p.roomNumber}) ${paperDepartment(c, isArabic)} — ${p.fullName}")
        if (p.age > 0) append(if (isArabic) " (${p.age} سنة)" else " (${p.age}y)")
        appendLine()
        val doc = formatDoctorDisplayName(p.attendingDoctorName, isArabic)
        if (doc.isNotBlank()) appendLine("  $doc")
        val dx = p.primaryDiagnosis.ifBlank { p.chiefComplaint }
        if (dx.isNotBlank()) appendLine("  ★ $dx")
        val vitals = formatCompactVitalsLine(c)
        if (vitals.isNotBlank()) appendLine("  • $vitals")
        val lines = listOfNotNull(
            if (p.isNpo) "NPO" else null,
            p.ivAccess.takeIf { it.isNotBlank() },
            p.foleyCatheter.takeIf { it.isNotBlank() },
            p.drainsNotes.takeIf { it.isNotBlank() }
        )
        if (lines.isNotEmpty()) appendLine("  • ${lines.joinToString(" | ")}")
        c.pendingOrders.forEach { appendLine("  ⏳ ${it.title}") }
        c.openTasks.forEach { appendLine("  ☐ ${it.title}") }
        appendLine()
    }
}.trimEnd()

/** Builds a clean, ready-to-send doctor notification message for 1 or all cases of that doctor. */
internal fun buildDoctorReportText(
    charts: List<PatientFullChart>,
    doctorName: String,
    floorTitle: String,
    isArabic: Boolean = L10n.isArabic
): String = buildString {
    val formattedDoc = formatDoctorDisplayName(doctorName, isArabic)
    val floorLabel = if (isArabic) L10n.tr(floorTitle) else floorTitle
    if (isArabic) {
        appendLine("السلام عليكم ${formattedDoc.ifBlank { "دكتور" }} — تحديث حالات $floorLabel:")
    } else {
        appendLine("Hello ${formattedDoc.ifBlank { "Doctor" }} — $floorLabel update:")
    }
    appendLine()
    charts.sortedBy { it.patient.roomNumber }.forEach { c ->
        val p = c.patient
        append("• ${if (isArabic) "غرفة" else "Room"} ${p.roomNumber}: ${p.fullName}")
        if (p.age > 0) append(if (isArabic) " (${p.age} سنة)" else " (${p.age}y)")
        appendLine()
        val dx = p.primaryDiagnosis.ifBlank { p.chiefComplaint }
        if (dx.isNotBlank()) appendLine("  ${if (isArabic) "التشخيص" else "Dx"}: $dx")
        val vitals = formatCompactVitalsLine(c)
        if (vitals.isNotBlank()) appendLine("  ${if (isArabic) "العلامات" else "Vitals"}: $vitals")
        val lines = listOfNotNull(
            if (p.isNpo) "NPO" else null,
            p.ivAccess.takeIf { it.isNotBlank() },
            p.foleyCatheter.takeIf { it.isNotBlank() },
            p.drainsNotes.takeIf { it.isNotBlank() }
        )
        if (lines.isNotEmpty()) appendLine("  ${if (isArabic) "مركّب" else "Lines"}: ${lines.joinToString(" | ")}")
        c.pendingOrders.forEach { appendLine("  ⏳ ${it.title}") }
        c.openTasks.forEach { appendLine("  ☐ ${it.title}") }
        appendLine()
    }
}.trimEnd()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardSheetScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenAiHub: (Int?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenResidentsSheet: () -> Unit,
    onOpenDetailedBoard: () -> Unit,
    onOpenTaskRadar: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val floors by viewModel.floors.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val floorTasks by viewModel.activeFloorTasks.collectAsState()
    val statsMap by viewModel.floorStatsMap.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()
    val doctors by viewModel.doctors.collectAsState()
    val savedConsultantSchedule by viewModel.savedConsultantSchedule.collectAsState()
    val prefs by viewModel.sessionPrefs.collectAsState()
    val thresholds = prefs.vitalThresholds

    var showShiftSheet by remember { mutableStateOf(false) }
    var showAdmitDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var isCompactIndex by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var reportTargetChart by remember { mutableStateOf<PatientFullChart?>(null) }
    var consultTargetChart by remember { mutableStateOf<PatientFullChart?>(null) }
    var logCallChart by remember { mutableStateOf<PatientFullChart?>(null) }

    val sorted = remember(charts, query) {
        charts.filter {
            query.isBlank() ||
                it.patient.fullName.contains(query, true) ||
                it.patient.roomNumber.toString().contains(query) ||
                it.patient.attendingDoctorName.contains(query, true) ||
                it.patient.primaryDiagnosis.contains(query, true)
        }.sortedBy { it.patient.roomNumber }
    }
    val generalTasks = remember(floorTasks) { floorTasks.filter { it.patientId == null } }
    val openCount = remember(floorTasks) { floorTasks.count { !it.isCompleted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // ---------- Header: Floor title + clean tools ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showShiftSheet = true }
                    .padding(vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        activeFloor.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Rounded.ExpandMore, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    if (L10n.isArabic) "${charts.size} حالة • $openCount مطلوب"
                    else "${charts.size} cases • $openCount to do",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveTonalIconButton(
                icon = Icons.Rounded.Badge,
                contentDescription = "On-Call Residents & Consultants",
                onClick = onOpenResidentsSheet,
                circular = true
            )
            Spacer(Modifier.width(8.dp))
            Box {
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    onClick = { showMenu = true },
                    circular = true
                )
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Share sheet as text") },
                        leadingIcon = { Icon(Icons.Rounded.Share, null) },
                        onClick = {
                            showMenu = false
                            val body = buildPaperSheetText(
                                "${activeFloor.title} — ${prefs.shiftDateLabel}",
                                charts
                            )
                            sharePlainText(context, body)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Detailed case cards") },
                        leadingIcon = { Icon(Icons.Rounded.ViewAgenda, null) },
                        onClick = { showMenu = false; onOpenDetailedBoard() }
                    )
                    DropdownMenuItem(
                        text = { Text("All tasks radar") },
                        leadingIcon = { Icon(Icons.Rounded.Checklist, null) },
                        onClick = { showMenu = false; onOpenTaskRadar() }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                        onClick = { showMenu = false; onOpenSettings() }
                    )
                }
            }
        }

        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            // ---------- Primary actions ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { onOpenAiHub(null) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "AI Voice / Scan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                ExpressiveTonalIconButton(
                    icon = if (isCompactIndex) Icons.Rounded.ViewAgenda else Icons.AutoMirrored.Rounded.FormatListBulleted,
                    contentDescription = "Quick Index",
                    onClick = { isCompactIndex = !isCompactIndex },
                    circular = false,
                    active = isCompactIndex
                )
                ExpressiveTonalIconButton(
                    icon = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search Cases",
                    onClick = { showSearch = !showSearch; if (!showSearch) query = "" },
                    circular = false,
                    active = showSearch
                )
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Admit Patient",
                    onClick = { showAdmitDialog = true },
                    circular = false,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Room, patient name, doctor, or diagnosis...") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            // ---------- 1-Tap Circled Room Strip (jump straight to any room in 1 tap!) ----------
            if (sorted.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(sorted, key = { _, c -> "jump_${c.patient.id}" }) { index, chart ->
                        val alert = VitalAlertEvaluator.evaluate(chart.latestVital, thresholds).hasAlert ||
                            chart.patient.acuity == AcuityLevel.CRITICAL
                        val hasOpen = chart.openTasks.isNotEmpty()
                        val bg = when {
                            alert -> ClinicalPalette.criticalBg
                            hasOpen -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val fg = when {
                            alert -> ClinicalPalette.criticalFg
                            hasOpen -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            onClick = {
                                scope.launch { listState.animateScrollToItem(index) }
                            },
                            shape = CircleShape,
                            color = bg,
                            contentColor = fg,
                            border = if (alert) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    chart.patient.roomNumber.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (chart.openTasks.isNotEmpty()) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "•${chart.openTasks.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (charts.isEmpty()) {
                EmptyWardState(
                    icon = Icons.Rounded.Checklist,
                    title = "Your sheet is empty",
                    subtitle = "Admit a patient or tell the AI and the sheet fills itself.",
                    actionLabel = "Admit Patient",
                    onAction = { showAdmitDialog = true }
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactIndex) 8.dp else 10.dp)
                ) {
                    items(sorted, key = { it.patient.id }) { chart ->
                        if (isCompactIndex) {
                            CompactRoomRow(
                                chart = chart,
                                thresholds = thresholds,
                                onOpen = { onOpenPatient(chart.patient.id) },
                                onReportDoctor = { reportTargetChart = chart }
                            )
                        } else {
                            PaperCaseCard(
                                chart = chart,
                                thresholds = thresholds,
                                onOpen = { onOpenPatient(chart.patient.id) },
                                onToggleTask = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleTask(it)
                                },
                                onAddTask = { title ->
                                    viewModel.addTask(
                                        WardTaskEntity(
                                            patientId = chart.patient.id,
                                            floorNumber = chart.patient.floorNumber,
                                            roomNumber = chart.patient.roomNumber,
                                            title = title
                                        )
                                    )
                                },
                                onReportDoctor = { reportTargetChart = chart },
                                onCallDoctor = {
                                    val phone = chart.patient.attendingDoctorPhone
                                    if (phone.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                    } else {
                                        reportTargetChart = chart
                                    }
                                }
                            )
                        }
                    }
                    item(key = "general") {
                        GeneralNotesCard(
                            tasks = generalTasks,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleTask(it)
                            },
                            onAdd = { title ->
                                viewModel.addTask(
                                    WardTaskEntity(
                                        patientId = null,
                                        floorNumber = activeFloor.floorNumber,
                                        title = title
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // ---------- 1-Tap Doctor Report Sheet ("تبليغ الدكتور") ----------
    reportTargetChart?.let { target ->
        val sameDoctorCharts = remember(charts, target) {
            val key = formatDoctorDisplayName(target.patient.attendingDoctorName, false).lowercase()
            if (key.isBlank()) listOf(target)
            else charts.filter {
                formatDoctorDisplayName(it.patient.attendingDoctorName, false).lowercase() == key
            }
        }
        QuickDoctorReportSheet(
            chart = target,
            allDoctorCharts = sameDoctorCharts,
            floorTitle = activeFloor.title,
            onDismiss = { reportTargetChart = null },
            onDial = { phone ->
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
            },
            onShare = { text -> sharePlainText(context, text) },
            onCopy = { text -> copyToClipboard(context, text) },
            onLogCall = {
                reportTargetChart = null
                logCallChart = target
            },
            onRequestConsult = {
                reportTargetChart = null
                consultTargetChart = target
            },
            onOpenPatient = {
                reportTargetChart = null
                onOpenPatient(target.patient.id)
            }
        )
    }

    consultTargetChart?.let { target ->
        com.andalushospital.warddoctor.ui.components.PatientConsultWhatsAppSheet(
            chart = target,
            initialConsultSpecialty = "باطنة",
            savedConsultantSchedule = savedConsultantSchedule,
            doctors = doctors,
            onToast = { viewModel.showMessage(it) },
            onSaveConsultOrder = { spec, contactedDoc, reply, whatsappMsg ->
                viewModel.addClinicalOrder(
                    com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity(
                        patientId = target.patient.id,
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
            onDismiss = { consultTargetChart = null }
        )
    }

    logCallChart?.let { target ->
        DoctorCallDispatcherDialog(
            patient = target.patient,
            doctors = doctors,
            onDismiss = { logCallChart = null },
            onSave = { evType, severity, title, details, contacted, mode, response, orders ->
                viewModel.logDoctorCallWithOrders(
                    patient = target.patient,
                    eventType = evType,
                    severity = severity,
                    title = title,
                    details = details,
                    contactedPerson = contacted,
                    contactMode = mode,
                    doctorResponse = response,
                    orders = orders
                )
                logCallChart = null
            }
        )
    }

    if (showShiftSheet) {
        ShiftAndFloorSheet(
            viewModel = viewModel,
            floors = floors,
            statsMap = statsMap,
            onDismiss = { showShiftSheet = false }
        )
    }

    if (showAdmitDialog) {
        val occupied = remember(charts) { charts.map { it.patient.roomNumber }.toSet() }
        AdmitPatientDialog(
            floor = activeFloor,
            availableRooms = activeFloor.roomNumbers.filter { it !in occupied },
            preselectedRoom = null,
            doctors = doctors,
            customSpecialties = customOptions.filter { it.optionType == CustomOptionType.SPECIALTY }.map { it.label },
            customTags = customOptions.filter { it.optionType == CustomOptionType.CLINICAL_TAG }.map { it.label },
            onAddCustomSpecialty = { viewModel.addCustomOption(CustomOptionType.SPECIALTY, it) },
            onAddCustomTag = { viewModel.addCustomOption(CustomOptionType.CLINICAL_TAG, it) },
            onDismiss = { showAdmitDialog = false },
            onAdmit = { patient ->
                viewModel.admitPatient(patient) { id ->
                    showAdmitDialog = false
                    onOpenPatient(id)
                }
            }
        )
    }
}

/** Ultra-fast compact 1-glance index row (6-8 rooms visible on one screen). */
@Composable
private fun CompactRoomRow(
    chart: PatientFullChart,
    thresholds: VitalAlertThresholds,
    onOpen: () -> Unit,
    onReportDoctor: () -> Unit
) {
    val p = chart.patient
    val report = remember(chart.latestVital, thresholds) {
        VitalAlertEvaluator.evaluate(chart.latestVital, thresholds)
    }
    val critical = p.acuity == AcuityLevel.CRITICAL || report.hasAlert
    val doctorFormatted = formatDoctorDisplayName(p.attendingDoctorName, L10n.isArabic)
    val vitalSnippet = remember(chart.latestVital) {
        val v = chart.latestVital ?: return@remember ""
        buildList {
            if (v.bpSystolic != null && v.bpDiastolic != null) add("${v.bpSystolic}/${v.bpDiastolic}")
            v.spo2?.let { add("SpO2 $it%") }
        }.joinToString(" • ")
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (critical) 1.5.dp else 1.dp,
            if (critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (critical) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.primaryContainer)
                    .border(
                        1.5.dp,
                        if (critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    p.roomNumber.toString(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = if (critical) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        p.fullName,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start
                    )
                    if (chart.openTasks.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                "${chart.openTasks.size} ☐",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    buildList {
                        add(paperDepartment(chart))
                        if (doctorFormatted.isNotBlank()) add(doctorFormatted)
                        if (vitalSnippet.isNotBlank()) add(vitalSnippet)
                    }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = onReportDoctor, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Rounded.Phone,
                    contentDescription = "Report",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaperCaseCard(
    chart: PatientFullChart,
    thresholds: VitalAlertThresholds,
    onOpen: () -> Unit,
    onToggleTask: (WardTaskEntity) -> Unit,
    onAddTask: (String) -> Unit,
    onReportDoctor: () -> Unit,
    onCallDoctor: () -> Unit
) {
    val p = chart.patient
    val vital = chart.latestVital
    val vitalReport = remember(vital, thresholds) {
        VitalAlertEvaluator.evaluate(vital, thresholds)
    }
    val critical = p.acuity == AcuityLevel.CRITICAL || vitalReport.hasAlert
    val watch = p.acuity == AcuityLevel.WATCH
    val accent = when {
        critical -> MaterialTheme.colorScheme.error
        watch -> ClinicalPalette.watchFg
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    var showDone by remember { mutableStateOf(false) }
    val done = remember(chart.tasks) { chart.tasks.filter { it.isCompleted } }
    val doctorFormatted = formatDoctorDisplayName(p.attendingDoctorName, L10n.isArabic)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (critical) 1.75.dp else 1.dp, accent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(13.dp)) {
            // Row 1: circled room number + name + department bubble + chevron to open full chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (critical) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.primaryContainer)
                        .border(
                            2.dp,
                            if (critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        p.roomNumber.toString(),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = if (critical) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        p.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                paperDepartment(chart),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (p.age > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (L10n.isArabic) "${p.age} سنة" else "${p.age}y",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (p.careStatus != CareStatus.ADMITTED && p.careStatus != CareStatus.FROM_ER) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                p.careStatus.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Chart",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Row 2: attending doctor (always visible, 1 tap for Report Sheet or Call!)
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = onReportDoctor,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        doctorFormatted.ifBlank { if (L10n.isArabic) "أ.د/ اكتب اسم الدكتور" else "Dr. Add doctor" },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (doctorFormatted.isBlank()) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start
                    )
                    Surface(
                        onClick = onReportDoctor,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Report",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onCallDoctor,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Phone,
                            contentDescription = "Call",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Row 3: diagnosis (clickable to open full chart)
            val dx = p.primaryDiagnosis.ifBlank { p.chiefComplaint }
            if (dx.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    "★ $dx",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpen() }
                        .padding(vertical = 1.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }

            // Row 4: at-a-glance vitals & lines (BP, SpO2, abnormal vitals, O2, lines, NPO, allergy)
            val tags = buildList {
                if (vital != null) {
                    vital.spo2?.let { s ->
                        val o2 = vital.oxygenSupport
                        val suffix = if (o2.isSupplemental) {
                            " " + (vital.oxygenLiters?.let { "${it.toInt()}L" } ?: o2.label)
                        } else ""
                        add(Triple("SpO2 $s%$suffix", vitalReport.isSpo2Abnormal || s < 94, true))
                    }
                    if (vital.bpSystolic != null && vital.bpDiastolic != null) {
                        add(Triple("BP ${vital.bpSystolic}/${vital.bpDiastolic}", vitalReport.isBpAbnormal, vitalReport.isBpAbnormal))
                    }
                    if (vitalReport.isHrAbnormal && vital.heartRate != null) {
                        add(Triple("HR ${vital.heartRate}", true, true))
                    }
                    if (vitalReport.isTempAbnormal && vital.temperature != null) {
                        add(Triple("T ${"%.1f".format(vital.temperature)}°", true, true))
                    }
                    if (vitalReport.isRbsAbnormal && vital.rbs != null) {
                        add(Triple("RBS ${vital.rbs}", true, true))
                    }
                }
                if (p.isNpo) add(Triple("NPO", false, true))
                if (p.ivAccess.isNotBlank()) add(Triple(shortLine(p.ivAccess), false, false))
                if (p.foleyCatheter.isNotBlank()) add(Triple(shortLine(p.foleyCatheter), false, false))
                if (p.drainsNotes.isNotBlank()) add(Triple(shortLine(p.drainsNotes), false, false))
                if (p.isIsolation) add(Triple(if (L10n.isArabic) "عزل" else "Isolation", true, true))
                if (p.isFallRisk) add(Triple(if (L10n.isArabic) "خطر سقوط" else "Fall risk", false, true))
                if (p.isOnAnticoagulant) add(Triple(if (L10n.isArabic) "سيولة" else "Anticoag", false, true))
                if (p.allergies.isNotBlank()) {
                    add(Triple((if (L10n.isArabic) "حساسية: " else "Allergy: ") + shortLine(p.allergies, 16), true, true))
                }
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(7.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    tags.forEach { (label, danger, bold) ->
                        Surface(
                            shape = CircleShape,
                            color = if (danger) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (danger) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Pending orders / consults (compact — e.g. "عرض دكتور ألم" or pending ECG/CT)
            if (chart.pendingOrders.isNotEmpty()) {
                Spacer(Modifier.height(7.dp))
                val shown = chart.pendingOrders.take(2)
                val extra = chart.pendingOrders.size - shown.size
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpen() },
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    shown.forEach { ord ->
                        val prefix = if (ord.category == OrderCategory.CONSULT) {
                            if (L10n.isArabic) "عرض: " else "Consult: "
                        } else ""
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Schedule,
                                null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "$prefix${ord.title}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                    if (extra > 0) {
                        Text(
                            if (L10n.isArabic) "+$extra طلبات أخرى..." else "+$extra more pending...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            // Checklist: exactly like the ☐ lines on his paper
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ChecklistBlock(
                open = chart.openTasks,
                doneCount = done.size,
                showDone = showDone,
                done = done,
                onToggleShowDone = { showDone = !showDone },
                onToggle = onToggleTask,
                onAdd = onAddTask
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickDoctorReportSheet(
    chart: PatientFullChart,
    allDoctorCharts: List<PatientFullChart>,
    floorTitle: String,
    onDismiss: () -> Unit,
    onDial: (String) -> Unit,
    onShare: (String) -> Unit,
    onCopy: (String) -> Unit,
    onLogCall: () -> Unit,
    onRequestConsult: () -> Unit,
    onOpenPatient: () -> Unit
) {
    val p = chart.patient
    val isAr = L10n.isArabic
    val docName = formatDoctorDisplayName(p.attendingDoctorName, isAr)
    val singleReport = remember(chart, floorTitle, isAr) {
        buildDoctorReportText(listOf(chart), p.attendingDoctorName, floorTitle, isAr)
    }
    val allCasesReport = remember(allDoctorCharts, floorTitle, isAr) {
        buildDoctorReportText(allDoctorCharts, p.attendingDoctorName, floorTitle, isAr)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    docName.ifBlank { if (isAr) "تبليغ الدكتور" else "Report to Doctor" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            if (p.attendingDoctorPhone.isNotBlank()) {
                Text(
                    p.attendingDoctorPhone,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Preview card of the exact summary to read aloud or send on WhatsApp
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    singleReport,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Start
                )
            }

            // Primary actions: Call + Share/WhatsApp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (p.attendingDoctorPhone.isNotBlank()) {
                    Button(
                        onClick = { onDial(p.attendingDoctorPhone) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Phone, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call Doctor")
                    }
                }
                FilledTonalButton(
                    onClick = { onShare(singleReport) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp / Share")
                }
            }

            // 1-Tap Al-Andalus Ordered Consultant Call Ladder & WhatsApp Consult Composer!
            FilledTonalButton(
                onClick = onRequestConsult,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Badge, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isAr) "طلب عرض (استشاري اليوم بالترتيب + واتساب)"
                    else "Request Consult (Today's Call Ladder + WhatsApp)"
                )
            }

            // If this doctor has multiple patients on the floor, 1-tap combined report!
            if (allDoctorCharts.size > 1) {
                FilledTonalButton(
                    onClick = { onShare(allCasesReport) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isAr) "تبليغ بكل حالات الدكتور (${allDoctorCharts.size} حالات)"
                        else "Share all ${allDoctorCharts.size} cases for this doctor"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopy(singleReport) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = onLogCall,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.EditNote, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log Call")
                }
            }

            if (p.attendingDoctorPhone.isBlank()) {
                OutlinedButton(
                    onClick = onOpenPatient,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isAr) "فتح الملف لإضافة رقم الدكتور" else "Open chart to add doctor's phone")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun sharePlainText(context: Context, text: String) {
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            },
            null
        )
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("Andalus Ward", text))
    Toast.makeText(
        context,
        if (L10n.isArabic) "تم النسخ" else "Copied",
        Toast.LENGTH_SHORT
    ).show()
}

@Composable
private fun GeneralNotesCard(
    tasks: List<WardTaskEntity>,
    onToggle: (WardTaskEntity) -> Unit,
    onAdd: (String) -> Unit
) {
    var showDone by remember { mutableStateOf(false) }
    val open = tasks.filter { !it.isCompleted }
    val done = tasks.filter { it.isCompleted }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                if (L10n.isArabic) "ملاحظات عامة للدور" else "General floor notes",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            ChecklistBlock(
                open = open,
                doneCount = done.size,
                showDone = showDone,
                done = done,
                onToggleShowDone = { showDone = !showDone },
                onToggle = onToggle,
                onAdd = onAdd
            )
        }
    }
}

private val QUICK_TASKS = listOf(
    "Follow up labs", "Follow up oxygen", "Call the doctor", "Pharmacy meds", "Follow up X-ray / CT"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChecklistBlock(
    open: List<WardTaskEntity>,
    doneCount: Int,
    showDone: Boolean,
    done: List<WardTaskEntity>,
    onToggleShowDone: () -> Unit,
    onToggle: (WardTaskEntity) -> Unit,
    onAdd: (String) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()

    Column(Modifier.fillMaxWidth()) {
        open.forEach { t ->
            val overdue = t.dueAt != null && t.dueAt < now
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(t) }
                    .heightIn(min = 42.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = false, onCheckedChange = { onToggle(t) })
                Text(
                    t.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (t.isUrgent || overdue) FontWeight.Bold else FontWeight.Normal,
                    color = if (t.isUrgent || overdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start
                )
            }
        }
        if (doneCount > 0) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleShowDone() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (L10n.isArabic) "✓ تم $doneCount" else "✓ $doneCount done",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showDone) {
                done.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(t) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = true,
                            onCheckedChange = { onToggle(t) },
                            colors = CheckboxDefaults.colors()
                        )
                        Text(
                            t.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }
        }

        if (!adding) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { adding = true }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Add to-do",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            fun submit(text: String) {
                val t = text.trim()
                if (t.isNotEmpty()) onAdd(t)
                draft = ""
            }
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                placeholder = { Text("What is needed?") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit(draft) }),
                trailingIcon = {
                    Row {
                        IconButton(onClick = { submit(draft) }) {
                            Icon(Icons.AutoMirrored.Rounded.Send, "Add", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { adding = false; draft = "" }) {
                            Icon(Icons.Rounded.Close, "Close")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUICK_TASKS.forEach { q ->
                    Surface(
                        onClick = { onAdd(L10n.tr(q)) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            q,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
