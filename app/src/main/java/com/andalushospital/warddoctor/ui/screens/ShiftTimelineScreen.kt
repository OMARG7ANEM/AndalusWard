package com.andalushospital.warddoctor.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.ShiftBlockKind
import com.andalushospital.warddoctor.domain.ShiftHourBucket
import com.andalushospital.warddoctor.domain.ShiftTimeBlockCodec
import com.andalushospital.warddoctor.domain.ShiftTimelineEngine
import com.andalushospital.warddoctor.domain.ShiftTimelineItem
import com.andalushospital.warddoctor.domain.WardShiftWindow
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ClinicalSelectDropdown
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import java.util.Calendar

private data class ShiftBlockTemplate(
    val labelAr: String,
    val labelEn: String,
    val category: TaskCategory,
    val defaultMinutes: Int
)

private val SHIFT_BLOCK_TEMPLATES = listOf(
    ShiftBlockTemplate("لفة العلامات الحيوية", "Vitals Round", TaskCategory.VITALS_FOLLOWUP, 30),
    ShiftBlockTemplate("كتابة شيتات العلاج والدخول", "Chart Paper Sheets", TaskCategory.PAPERWORK, 30),
    ShiftBlockTemplate("متابعة نتائج المعمل", "Follow up Lab Results", TaskCategory.LAB_FOLLOWUP, 20),
    ShiftBlockTemplate("تشييك حالات ما بعد العملية", "Post-Op Ward Check", TaskCategory.POST_OP_CHECK, 30),
    ShiftBlockTemplate("تبليغ الاستشاريين والعروض", "Call Consultants / Consults", TaskCategory.DOCTOR_CALLBACK, 20),
    ShiftBlockTemplate("تجهيز تسليم الشيفت", "Prepare Shift Handover", TaskCategory.PAPERWORK, 45)
)

/**
 * 12-Hour Interactive Shift Timeline & Time-Blocking Screen (8:00 AM–8:00 PM Day / 8:00 PM–8:00 AM Night).
 *
 * - Projects ALL floor reminders, patient To-Dos, vitals rounds, OR times, and consult ETAs onto 12 hourly slots.
 * - Supports BOTH visual Time-Blocking (tap any hour -> set duration, room, sound category) AND free quick typing
 *   ("10:30 إعادة ضغط غرفة 501" or plain note).
 * - Syncs bidirectionally in real time across Ward Sheet, Patient Chart, Ward Radar, and Phone Sound Notifications!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftTimelineScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenResidentsSheet: () -> Unit,
    onOpenTaskRadar: () -> Unit
) {
    val ar = L10n.isArabic
    val haptic = LocalHapticFeedback.current
    val activeFloor by viewModel.activeFloor.collectAsState()
    val tasks by viewModel.activeFloorTasks.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val prefs by viewModel.sessionPrefs.collectAsState()

    var selectedShift by remember { mutableStateOf(WardShiftWindow.detectCurrent()) }
    var includeVitalsAndOr by remember { mutableStateOf(true) }
    var includeLoggedEvents by remember { mutableStateOf(false) }
    var quickNoteText by remember { mutableStateOf("") }

    var showTimeBlockDialog by remember { mutableStateOf(false) }
    var dialogInitialHour by remember { mutableIntStateOf(selectedShift.hoursOrder.first()) }
    var editingTaskForBlock by remember { mutableStateOf<WardTaskEntity?>(null) }

    val nowMs = System.currentTimeMillis()
    val snapshot = remember(selectedShift, tasks, charts, prefs.vitalsIntervalHours, includeVitalsAndOr, includeLoggedEvents) {
        ShiftTimelineEngine.buildShiftSnapshot(
            shift = selectedShift,
            tasks = tasks,
            charts = charts,
            vitalsIntervalHours = prefs.vitalsIntervalHours,
            includeVitalsAndOr = includeVitalsAndOr,
            includeLoggedEvents = includeLoggedEvents,
            nowMs = System.currentTimeMillis()
        )
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedShift) {
        val curIdx = snapshot.buckets.indexOfFirst { it.isCurrentHour }
        if (curIdx > 1) {
            listState.animateScrollToItem((curIdx - 1).coerceAtLeast(0))
        }
    }

    fun submitQuickFreeNote() {
        val text = quickNoteText.trim()
        if (text.isBlank()) return
        val knownRooms = charts.map { it.patient.roomNumber }.toSet()
        val parsed = ShiftTimelineEngine.parseQuickTypedEntry(
            rawInput = text,
            shift = selectedShift,
            knownRoomNumbers = knownRooms,
            nowMs = System.currentTimeMillis()
        )
        val linkedPatient = parsed.roomNumber?.let { rm ->
            charts.firstOrNull { it.patient.roomNumber == rm }?.patient
        }
        val details = if (parsed.dueAtMs != null) {
            ShiftTimeBlockCodec.attachDurationTag("", parsed.durationMinutes)
        } else ""
        viewModel.addTask(
            WardTaskEntity(
                patientId = linkedPatient?.id,
                floorNumber = activeFloor.floorNumber,
                roomNumber = linkedPatient?.roomNumber ?: parsed.roomNumber,
                title = parsed.cleanTitle,
                details = details,
                category = parsed.category,
                isUrgent = parsed.isUrgent,
                dueAt = parsed.dueAtMs,
                createdAt = System.currentTimeMillis()
            )
        )
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        quickNoteText = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // 1. EXPRESSIVE HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ar) "الجدول الزمني للشيفت" else "12h Shift Schedule",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (ar) "${L10n.tr(activeFloor.title)} • 12 ساعة (8 ← 8) • متزامن مع كل الدور"
                    else "${activeFloor.title} • 12h (8 to 8) • Synced app-wide",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onOpenTaskRadar,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            if (ar) "الرادار" else "Radar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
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

        // 2. DAY (8 AM – 8 PM) vs NIGHT (8 PM – 8 AM) 12-HOUR SHIFT SWITCH
        ExpressiveConnectedToggleRow(
            labels = listOf(
                if (ar) "☀ صباحي (8 ص – 8 م)" else "☀ Day (8 AM – 8 PM)",
                if (ar) "🌙 مسائي (8 م – 8 ص)" else "🌙 Night (8 PM – 8 AM)"
            ),
            selectedIndex = if (selectedShift == WardShiftWindow.DAY) 0 else 1,
            onSelect = { idx ->
                selectedShift = if (idx == 0) WardShiftWindow.DAY else WardShiftWindow.NIGHT
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
        )

        // 3. ROUNDED PIXELPLAYER WORKSPACE SHEET
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Shift Live Progress + Stats Strip + Quick Free-Text / Time-Block Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Shift Progress Pill Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        if (selectedShift == WardShiftWindow.DAY) Icons.Rounded.WbSunny else Icons.Rounded.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val remH = snapshot.remainingMinutes / 60
                                    val remM = snapshot.remainingMinutes % 60
                                    Text(
                                        text = if (snapshot.isViewingActiveShift) {
                                            if (ar) "الآن ${ShiftTimelineEngine.formatTimeShort(nowMs, true)} • متبقي ${remH}س ${remM}د"
                                            else "Now ${ShiftTimelineEngine.formatTimeShort(nowMs, false)} • ${remH}h ${remM}m left"
                                        } else {
                                            if (ar) "${selectedShift.labelAr} (${selectedShift.shortRangeAr})"
                                            else "${selectedShift.labelEn} (${selectedShift.shortRangeEn})"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ClinicalPill(
                                        text = if (ar) "${snapshot.totalScheduledTasks} مجدول" else "${snapshot.totalScheduledTasks} set",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (snapshot.overdueCount > 0) {
                                        ClinicalPill(
                                            text = if (ar) "${snapshot.overdueCount} متأخر" else "${snapshot.overdueCount} late",
                                            containerColor = ClinicalPalette.criticalBg,
                                            contentColor = ClinicalPalette.criticalFg
                                        )
                                    }
                                }
                            }
                            if (snapshot.isViewingActiveShift) {
                                LinearProgressIndicator(
                                    progress = { snapshot.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            }
                        }
                    }

                    // Dual Input Bar: Free-Text Quick Entry + 1-Tap Visual Time Block Button!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = quickNoteText,
                            onValueChange = { quickNoteText = it },
                            placeholder = {
                                Text(
                                    if (ar) "اكتب عادي أو بوقت (مثل: 10:30 ضغط غرفة 501)"
                                    else "Type freely or timed (e.g. 10:30 BP Room 501)",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = CircleShape,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitQuickFreeNote() }),
                            trailingIcon = {
                                if (quickNoteText.isNotBlank()) {
                                    IconButton(onClick = { submitQuickFreeNote() }) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = if (ar) "إضافة" else "Add",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = {
                                val curH = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                                dialogInitialHour = if (curH in selectedShift.hoursOrder) curH else selectedShift.hoursOrder.first()
                                editingTaskForBlock = null
                                showTimeBlockDialog = true
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.height(52.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    if (ar) "حجز وقت" else "Block",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Clean Layer Toggles (Auto Vitals/OR + Logged Events)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = includeVitalsAndOr,
                            onClick = { includeVitalsAndOr = !includeVitalsAndOr },
                            shape = CircleShape,
                            leadingIcon = {
                                Icon(Icons.Rounded.MonitorHeart, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    if (ar) "مواعيد الفيتلة والعمليات" else "Auto Vitals & OR",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                        FilterChip(
                            selected = includeLoggedEvents,
                            onClick = { includeLoggedEvents = !includeLoggedEvents },
                            shape = CircleShape,
                            leadingIcon = {
                                Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    if (ar) "أحداث مسجلة" else "Logged Events",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                // 12-HOUR SCROLLABLE TIME-BLOCKING TIMELINE
                AnimatedContent(
                    targetState = snapshot,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "shift_timeline_content",
                    modifier = Modifier.weight(1f)
                ) { snap ->
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(snap.buckets, key = { "${snap.shift.id}_${it.hourOfDay}" }) { bucket ->
                            ShiftHourSlotRow(
                                bucket = bucket,
                                isArabic = ar,
                                onAddAtHour = {
                                    dialogInitialHour = bucket.hourOfDay
                                    editingTaskForBlock = null
                                    showTimeBlockDialog = true
                                },
                                onOpenPatient = onOpenPatient,
                                onToggleTask = { t ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleTask(t)
                                },
                                onEditTask = { t ->
                                    val c = Calendar.getInstance().apply {
                                        timeInMillis = t.dueAt ?: bucket.slotStartMs
                                    }
                                    dialogInitialHour = c.get(Calendar.HOUR_OF_DAY)
                                    editingTaskForBlock = t
                                    showTimeBlockDialog = true
                                },
                                onSnoozeTask = { t, mins -> viewModel.snoozeTask(t, mins) },
                                onDeleteTask = { t -> viewModel.deleteTask(t) }
                            )
                        }

                        // UNSCHEDULED INBOX TRAY (1-Tap Drop onto Shift Timeline!)
                        if (snap.unscheduledTasks.isNotEmpty()) {
                            item(key = "unscheduled_header") {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                if (ar) "مهام بدون ساعة محددة (${snap.unscheduledTasks.size}) — اضغط لجدولتها"
                                                else "Unscheduled Tasks (${snap.unscheduledTasks.size}) — Tap to Time-Block",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        snap.unscheduledTasks.forEach { task ->
                                            Surface(
                                                onClick = {
                                                    val curH = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                                                    dialogInitialHour = if (curH in selectedShift.hoursOrder) curH else selectedShift.hoursOrder.first()
                                                    editingTaskForBlock = task
                                                    showTimeBlockDialog = true
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = task.isCompleted,
                                                        onCheckedChange = { viewModel.toggleTask(task) }
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            task.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (task.roomNumber != null) {
                                                            Text(
                                                                if (ar) "غرفة ${task.roomNumber}" else "Room ${task.roomNumber}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    ) {
                                                        Text(
                                                            if (ar) "+ ساعة" else "+ Time",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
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
            }
        }
    }

    if (showTimeBlockDialog) {
        ShiftTimeBlockDialog(
            shift = selectedShift,
            initialHour = dialogInitialHour,
            floorNumber = activeFloor.floorNumber,
            charts = charts,
            existingTask = editingTaskForBlock,
            onDismiss = {
                showTimeBlockDialog = false
                editingTaskForBlock = null
            },
            onSave = { taskEntity, isUpdate ->
                if (isUpdate) viewModel.updateTask(taskEntity) else viewModel.addTask(taskEntity)
                showTimeBlockDialog = false
                editingTaskForBlock = null
            }
        )
    }
}

@Composable
private fun ShiftHourSlotRow(
    bucket: ShiftHourBucket,
    isArabic: Boolean,
    onAddAtHour: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onToggleTask: (WardTaskEntity) -> Unit,
    onEditTask: (WardTaskEntity) -> Unit,
    onSnoozeTask: (WardTaskEntity, Int) -> Unit,
    onDeleteTask: (WardTaskEntity) -> Unit
) {
    val containerColor = if (bucket.isCurrentHour) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderStroke = if (bucket.isCurrentHour) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Hour Header Rail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    bucket.isCurrentHour -> MaterialTheme.colorScheme.primary
                                    bucket.items.any { it.isOverdue } -> ClinicalPalette.criticalAccent
                                    bucket.items.isNotEmpty() -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                    )
                    Text(
                        text = ShiftTimelineEngine.formatHourLabel(bucket.hourOfDay, isArabic),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (bucket.isCurrentHour) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    if (bucket.isCurrentHour) {
                        ClinicalPill(
                            text = if (isArabic) "الساعة الحالية ●" else "NOW ●",
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else if (bucket.items.isNotEmpty()) {
                        Text(
                            text = if (isArabic) "(${bucket.items.size})" else "(${bucket.items.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1-Tap "+ حجز وقت" right on every single hour row!
                Surface(
                    onClick = onAddAtHour,
                    shape = CircleShape,
                    color = if (bucket.isCurrentHour) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 34.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isArabic) "حجز وقت" else "Block",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Scheduled Blocks in this Hour
            if (bucket.items.isEmpty()) {
                Text(
                    text = if (isArabic) "متاح — اضغط «+ حجز وقت» لإضافة تذكير أو مهمة"
                    else "Open slot — tap + Block to schedule",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAddAtHour() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bucket.items.forEach { item ->
                        ShiftTimeBlockCard(
                            item = item,
                            isArabic = isArabic,
                            onOpenPatient = onOpenPatient,
                            onToggleTask = onToggleTask,
                            onEditTask = onEditTask,
                            onSnoozeTask = onSnoozeTask,
                            onDeleteTask = onDeleteTask
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftTimeBlockCard(
    item: ShiftTimelineItem,
    isArabic: Boolean,
    onOpenPatient: (Long) -> Unit,
    onToggleTask: (WardTaskEntity) -> Unit,
    onEditTask: (WardTaskEntity) -> Unit,
    onSnoozeTask: (WardTaskEntity, Int) -> Unit,
    onDeleteTask: (WardTaskEntity) -> Unit
) {
    val accentColor: Color = when {
        item.isCompleted -> MaterialTheme.colorScheme.outline
        item.isOverdue || item.isUrgent -> ClinicalPalette.criticalAccent
        item.kind == ShiftBlockKind.OR_EVENT -> ClinicalPalette.inOrFg
        item.kind == ShiftBlockKind.VITALS_DUE || item.category == TaskCategory.VITALS_FOLLOWUP -> MaterialTheme.colorScheme.primary
        item.category == TaskCategory.PAPERWORK -> ClinicalPalette.watchFg
        item.kind == ShiftBlockKind.CONSULT_OR_BLOOD -> ClinicalPalette.bloodFg
        else -> MaterialTheme.colorScheme.tertiary
    }
    val cardBg = when {
        item.isCompleted -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f)
        item.isOverdue -> ClinicalPalette.criticalSurface
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        onClick = {
            when {
                item.sourceTask != null -> onEditTask(item.sourceTask)
                item.patientId != null -> onOpenPatient(item.patientId)
            }
        },
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (item.isCompleted) 0.25f else 0.50f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Colored Time-Block Strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )

            // Checkbox for real editable/checkable Tasks & Time Blocks
            val srcTask = item.sourceTask
            if (srcTask != null) {
                Checkbox(
                    checked = srcTask.isCompleted,
                    onCheckedChange = { onToggleTask(srcTask) },
                    modifier = Modifier.size(36.dp)
                )
            } else {
                Icon(
                    imageVector = when (item.kind) {
                        ShiftBlockKind.VITALS_DUE -> Icons.Rounded.MonitorHeart
                        ShiftBlockKind.OR_EVENT -> Icons.Rounded.LocalHospital
                        ShiftBlockKind.CONSULT_OR_BLOOD -> Icons.Rounded.NotificationsActive
                        else -> Icons.Rounded.EventNote
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Time Range + Room + Status Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClinicalPill(
                        text = ShiftTimelineEngine.formatTimeBlockRange(item.startAtMs, item.durationMinutes, isArabic),
                        containerColor = accentColor.copy(alpha = 0.14f),
                        contentColor = accentColor
                    )
                    if (item.roomNumber != null) {
                        ClinicalPill(
                            text = if (isArabic) "غرفة ${item.roomNumber}" else "Rm ${item.roomNumber}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = if (item.patientId != null) Modifier.clickable { onOpenPatient(item.patientId) } else Modifier
                        )
                    }
                    if (item.isOverdue && !item.isCompleted) {
                        ClinicalPill(
                            text = if (isArabic) "متأخر" else "LATE",
                            containerColor = ClinicalPalette.criticalBg,
                            contentColor = ClinicalPalette.criticalFg
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )

                if (item.patientName.isNotBlank() || item.doctorName.isNotBlank()) {
                    val info = buildList {
                        if (item.patientName.isNotBlank()) add(item.patientName)
                        if (item.doctorName.isNotBlank()) add(item.doctorName)
                    }.joinToString(" • ")
                    Text(
                        text = info,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Inline Quick Actions for Task Time-Blocks
                if (srcTask != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!srcTask.isCompleted) {
                            TextButton(
                                onClick = { onSnoozeTask(srcTask, 30) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text(if (isArabic) "+30د" else "+30m", style = MaterialTheme.typography.labelSmall) }
                            TextButton(
                                onClick = { onSnoozeTask(srcTask, 60) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text(if (isArabic) "+1س" else "+1h", style = MaterialTheme.typography.labelSmall) }
                        }
                        if (item.patientId != null) {
                            TextButton(
                                onClick = { onOpenPatient(item.patientId) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Bed, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(if (isArabic) "فتح الملف" else "Chart", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onEditTask(srcTask) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteTask(srcTask) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Time-Blocking Composer & Editor Dialog:
 * Creates or updates a real `WardTaskEntity` so every block syncs live to Ward Sheet, Patient Chart,
 * Ward Radar, and Android AlarmManager notification sounds!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShiftTimeBlockDialog(
    shift: WardShiftWindow,
    initialHour: Int,
    floorNumber: Int,
    charts: List<PatientFullChart>,
    existingTask: WardTaskEntity?,
    onDismiss: () -> Unit,
    onSave: (task: WardTaskEntity, isUpdate: Boolean) -> Unit
) {
    val ar = L10n.isArabic
    val isEditing = existingTask != null
    val key = existingTask?.id ?: -initialHour.toLong()

    val existingCal = remember(existingTask?.dueAt) {
        existingTask?.dueAt?.let { Calendar.getInstance().apply { timeInMillis = it } }
    }
    var title by remember(key) { mutableStateOf(existingTask?.title.orEmpty()) }
    var details by remember(key) {
        mutableStateOf(ShiftTimeBlockCodec.stripDurationTag(existingTask?.details.orEmpty()))
    }
    var selectedHour by remember(key) {
        val h = existingCal?.get(Calendar.HOUR_OF_DAY) ?: initialHour
        mutableIntStateOf(if (h in shift.hoursOrder) h else shift.hoursOrder.first())
    }
    var selectedMinute by remember(key) {
        mutableIntStateOf(existingCal?.get(Calendar.MINUTE)?.let { (it / 5) * 5 } ?: 0)
    }
    var durationMin by remember(key) {
        mutableIntStateOf(ShiftTimeBlockCodec.parseDurationMinutes(existingTask?.details.orEmpty(), 30))
    }
    var category by remember(key) { mutableStateOf(existingTask?.category ?: TaskCategory.VITALS_FOLLOWUP) }
    var isUrgent by remember(key) { mutableStateOf(existingTask?.isUrgent ?: false) }

    // Linked patient option: null = Floor-wide general block
    val patientOptions = remember(charts) {
        listOf<PatientFullChart?>(null) + charts.sortedBy { it.patient.roomNumber }
    }
    var selectedChart by remember(key, charts) {
        mutableStateOf(
            existingTask?.patientId?.let { pid -> charts.firstOrNull { it.patient.id == pid } }
                ?: existingTask?.roomNumber?.let { rm -> charts.firstOrNull { it.patient.roomNumber == rm } }
        )
    }

    val previewStartMs = remember(shift, selectedHour, selectedMinute) {
        ShiftTimelineEngine.timestampForSlot(shift, selectedHour, selectedMinute)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEditing) {
                        if (ar) "تعديل Time Block / الميعاد" else "Edit Time Block"
                    } else {
                        if (ar) "حجز وقت في الشيفت (Time Block)" else "Add Shift Time Block"
                    },
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = ShiftTimelineEngine.formatTimeBlockRange(previewStartMs, durationMin, ar) +
                        " • ${if (ar) "$durationMin دقيقة" else "$durationMin min"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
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
                // Quick Clinical Time-Block Templates
                if (!isEditing) {
                    Text(
                        if (ar) "قوالب سريعة بضغطة واحدة:" else "1-Tap Shift Templates:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SHIFT_BLOCK_TEMPLATES.forEach { tpl ->
                            FilterChip(
                                selected = title == (if (ar) tpl.labelAr else tpl.labelEn),
                                onClick = {
                                    title = if (ar) tpl.labelAr else tpl.labelEn
                                    category = tpl.category
                                    durationMin = tpl.defaultMinutes
                                },
                                label = {
                                    Text(if (ar) tpl.labelAr else tpl.labelEn, style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (ar) "اسم المهمة / الـ Time Block*" else "Block / Reminder Title*") },
                    placeholder = { Text(if (ar) "مثال: لفة الفيتلة / إعادة ضغط غرفة 501" else "e.g. Vitals Round / Recheck BP") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Hour Selector + Minute Chips
                ClinicalSelectDropdown(
                    label = if (ar) "الساعة (${shift.shortRangeAr})" else "Shift Hour (${shift.shortRangeEn})",
                    options = shift.hoursOrder,
                    selected = selectedHour,
                    onSelect = { selectedHour = it },
                    optionLabel = { h -> ShiftTimelineEngine.formatHourLabel(h, ar) },
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 45).forEach { min ->
                        FilterChip(
                            selected = selectedMinute == min,
                            onClick = { selectedMinute = min },
                            label = { Text(":${min.toString().padStart(2, '0')}") }
                        )
                    }
                }

                // Duration Slider + Quick Chips
                ClinicalIntSliderField(
                    label = if (ar) "مدة الـ Time Block" else "Block Duration",
                    value = durationMin,
                    onValueChange = { durationMin = it },
                    range = 15..180,
                    step = 15,
                    unit = if (ar) "دقيقة" else "min"
                )

                // Link to Patient Room (syncs straight to that room's To-Do & Ward Sheet!)
                ClinicalSelectDropdown(
                    label = if (ar) "ربط بغرفة مريض (يسمّع في ملفه وورقة الدور)" else "Link to Patient (syncs to chart & sheet)",
                    options = patientOptions,
                    selected = selectedChart,
                    onSelect = { selectedChart = it },
                    optionLabel = { c ->
                        if (c == null) {
                            if (ar) "عام للدور كله (بدون غرفة محددة)" else "Floor-wide (no specific room)"
                        } else {
                            if (ar) "غرفة ${c.patient.roomNumber} — ${c.patient.fullName}"
                            else "Room ${c.patient.roomNumber} — ${c.patient.fullName}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Category (Determines Phone Notification Sound!)
                ClinicalSelectDropdown(
                    label = if (ar) "التصنيف (يحدد صوت تنبيه الموبايل)" else "Category (sets phone alert tone)",
                    options = TaskCategory.entries,
                    selected = category,
                    onSelect = { category = it },
                    optionLabel = { L10n.t(it.label) },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(if (ar) "ملاحظات إضافية (اختياري)" else "Notes (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (ar) "أولوية عاجلة (صوت الحالات الخطيرة)" else "Urgent Priority (Critical alert sound)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (ar) "يرن بصوت تنبيه فوري ويظهر بالأحمر في كل التطبيق"
                            else "Triggers urgent chime & red highlight everywhere",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isUrgent, onCheckedChange = { isUrgent = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val dueAt = ShiftTimelineEngine.timestampForSlot(shift, selectedHour, selectedMinute, now)
                    val encodedDetails = ShiftTimeBlockCodec.attachDurationTag(details, durationMin)
                    val entity = (existingTask ?: WardTaskEntity(
                        patientId = selectedChart?.patient?.id,
                        floorNumber = floorNumber,
                        roomNumber = selectedChart?.patient?.roomNumber,
                        title = title.trim(),
                        createdAt = now
                    )).copy(
                        patientId = selectedChart?.patient?.id,
                        roomNumber = selectedChart?.patient?.roomNumber,
                        title = title.trim(),
                        details = encodedDetails,
                        category = category,
                        isUrgent = isUrgent,
                        dueAt = dueAt
                    )
                    onSave(entity, isEditing)
                },
                shape = CircleShape
            ) {
                Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update") else (if (ar) "حفظ وجدولة التنبيه" else "Save & Schedule"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
