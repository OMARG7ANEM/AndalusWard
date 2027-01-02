package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.ClinicalOrderEntity
import com.andalushospital.warddoctor.data.entity.MedicationEntity
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.TaskCategory
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.QuickActionChip
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

private data class TodoPreset(
    val titleAr: String,
    val titleEn: String,
    val category: TaskCategory,
    val urgent: Boolean = false
)

/**
 * Per-patient "المطلوب / To-Do" command center:
 * Brings together everything needed RIGHT NOW for this patient so the ward doctor never feels lost:
 * 1) Quick 1-glance Vitals + Bedside Actions (+ Vitals, + Event, + Call Dr)
 * 2) Auto-detected hospital paper items not yet written (1-tap "On Paper ✓")
 * 3) Patient's open To-Do list (synced 1:1 with global Ward Radar, 1-tap Edit on every item!)
 * 4) Compact 4-category 1-tap quick-add (Sheet / Order / Follow-Up / Report) + Custom Reminder
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatientTodoTab(
    chart: PatientFullChart,
    onAddTask: (WardTaskEntity) -> Unit,
    onToggleTask: (WardTaskEntity) -> Unit,
    onEditTask: (WardTaskEntity) -> Unit,
    onSnoozeTask: (WardTaskEntity, Int) -> Unit,
    onDeleteTask: (WardTaskEntity) -> Unit,
    onToggleMedPaper: (MedicationEntity) -> Unit,
    onToggleOrderPaper: (ClinicalOrderEntity) -> Unit,
    onMarkAdmissionWritten: () -> Unit,
    onMarkPostOpSheetWritten: () -> Unit,
    onOpenObGynSection: () -> Unit,
    onQuickVitals: () -> Unit,
    onQuickEvent: () -> Unit,
    onQuickCall: () -> Unit,
    onOpenCustomTask: () -> Unit
) {
    val ar = L10n.isArabic
    val p = chart.patient
    val now = System.currentTimeMillis()
    var quickCatIdx by remember { mutableIntStateOf(0) } // 0=Sheet, 1=Order, 2=Follow-Up, 3=Report

    val openTasks = remember(chart.tasks) {
        chart.tasks.filter { !it.isCompleted }
            .sortedWith(compareByDescending<WardTaskEntity> { it.isUrgent }.thenBy { it.dueAt ?: Long.MAX_VALUE })
    }
    val doneTasks = remember(chart.tasks) {
        chart.tasks.filter { it.isCompleted }.sortedByDescending { it.completedAt ?: 0L }
    }
    val unchartedMeds = remember(chart.medications) {
        chart.medications.filter { !it.isWrittenOnPaperSheet && (it.isActive || it.sheetType.name == "ONCE_SHEET") }
    }
    val unchartedOrders = remember(chart.orders) {
        chart.orders.filter { !it.isWrittenOnPaperForm && it.status.isPending }
    }
    val needsPostOpSheet = p.careStatus == com.andalushospital.warddoctor.data.model.CareStatus.POST_OP && !p.postOpDrugSheetDone
    val isObGynMissingRh = p.bloodGroupRh.isBlank() && (
        p.specialty == com.andalushospital.warddoctor.data.model.Specialty.OB_GYN ||
            p.customSpecialtyLabel.contains("ob", ignoreCase = true) ||
            p.customSpecialtyLabel.contains("gyn", ignoreCase = true) ||
            p.customSpecialtyLabel.contains("نسا", ignoreCase = true)
        )

    val doctorLabel = p.attendingDoctorName.ifBlank { if (ar) "الدكتور المعالج" else "Attending Dr" }
    val residentLabel = p.residentName.ifBlank { if (ar) "النائب" else "Resident" }

    fun addPreset(preset: TodoPreset) {
        onAddTask(
            WardTaskEntity(
                patientId = p.id,
                floorNumber = p.floorNumber,
                roomNumber = p.roomNumber,
                title = if (ar) preset.titleAr else preset.titleEn,
                category = preset.category,
                isUrgent = preset.urgent
            )
        )
    }

    val presetGroups: List<List<TodoPreset>> = remember(doctorLabel, residentLabel, ar) {
        listOf(
            // 0: Sheet / Paperwork
            listOf(
                TodoPreset("شيّت الأدوية (Drug Sheet)", "Transcribe Drug Sheet", TaskCategory.PAPERWORK),
                TodoPreset("اكتب ورقة Once / STAT", "Write Once / STAT Sheet", TaskCategory.PAPERWORK),
                TodoPreset("شيّت العلامات الحيوية", "Chart Vitals on paper", TaskCategory.PAPERWORK),
                TodoPreset("اكتب ورقة الدخول (Admission)", "Write Admission Sheet", TaskCategory.PAPERWORK),
                TodoPreset("اكتب تذكرة مخدر (Narcotic)", "Write Narcotic Dispensing Ticket", TaskCategory.PAPERWORK, urgent = true),
                TodoPreset("جهّز التقرير الطبي / الخروج", "Prepare Medical / Discharge Report", TaskCategory.PAPERWORK)
            ),
            // 1: Order / Request
            listOf(
                TodoPreset("اطلب تحاليل (Lab Request)", "Order Labs (Lab Request)", TaskCategory.LAB_FOLLOWUP),
                TodoPreset("اطلب أشعة (Radiology Order)", "Order Radiology / PAUS / Echo", TaskCategory.RAD_FOLLOWUP),
                TodoPreset("اطلب دم (Blood Transfusion)", "Order Blood / Cross-Match", TaskCategory.BLOOD_FOLLOWUP, urgent = true),
                TodoPreset("اطلب استشارة (Consult)", "Request Specialty Consult", TaskCategory.DOCTOR_CALLBACK),
                TodoPreset("اطلب ECG / رسم قلب", "Order 12-Lead ECG", TaskCategory.RAD_FOLLOWUP)
            ),
            // 2: Follow-Up
            listOf(
                TodoPreset("اعد قياس الضغط بعد ساعة", "Recheck BP in 1h", TaskCategory.VITALS_FOLLOWUP),
                TodoPreset("اعد قياس السكر (RBS)", "Recheck RBS", TaskCategory.VITALS_FOLLOWUP),
                TodoPreset("تابع نتيجة التحاليل", "Follow up Lab Results", TaskCategory.LAB_FOLLOWUP),
                TodoPreset("تابع نتيجة الأشعة / Echo", "Follow up Radiology / Echo", TaskCategory.RAD_FOLLOWUP),
                TodoPreset("تابع بعد العملية (Post-Op)", "Post-Op Return Check", TaskCategory.POST_OP_CHECK),
                TodoPreset("تابع البول والدرينات (UOP)", "Follow up UOP & Drains", TaskCategory.VITALS_FOLLOWUP)
            ),
            // 3: Report / Notify
            listOf(
                TodoPreset("بلّغ $doctorLabel", "Notify $doctorLabel", TaskCategory.DOCTOR_CALLBACK),
                TodoPreset("بلّغ $doctorLabel — حالة عاجلة", "URGENT: Notify $doctorLabel", TaskCategory.DOCTOR_CALLBACK, urgent = true),
                TodoPreset("بلّغ النائب ($residentLabel)", "Report to Resident ($residentLabel)", TaskCategory.DOCTOR_CALLBACK),
                TodoPreset("بلّغ الاستشاري (Consult)", "Call Consultant for Consult", TaskCategory.DOCTOR_CALLBACK),
                TodoPreset("بلّغ التمريض بالأوامر الجديدة", "Inform Nursing of new orders", TaskCategory.GENERAL)
            )
        )
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. COMPACT BEDSIDE SNAPSHOT + 1-TAP ACTIONS
        item(key = "snapshot", contentType = "snapshot") {
            val v = chart.latestVital
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = CardExpressiveShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (v != null) {
                                    "BP ${v.bpSystolic ?: "-"}/${v.bpDiastolic ?: "-"} • HR ${v.heartRate ?: "-"} • SpO₂ ${v.spo2 ?: "-"}% • GCS ${v.gcs}"
                                } else {
                                    if (ar) "لسه ماتسجلش علامات حيوية النهارده" else "No vitals recorded yet today"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (v != null) {
                                Text(
                                    if (ar) "آخر قياس: ${ClinicalTimeUtils.formatTime24(v.recordedAt)}"
                                    else "Last vitals: ${ClinicalTimeUtils.formatTime24(v.recordedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (openTasks.isNotEmpty() || chart.totalUnchartedPaperItems > 0) {
                            ClinicalPill(
                                text = if (ar) "${openTasks.size + chart.totalUnchartedPaperItems} مطلوب"
                                else "${openTasks.size + chart.totalUnchartedPaperItems} Due",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionChip(
                            label = if (ar) "قياس علامات" else "Vitals",
                            icon = Icons.Rounded.MonitorHeart,
                            onClick = onQuickVitals,
                            modifier = Modifier.weight(1f),
                            emphasized = true
                        )
                        QuickActionChip(
                            label = if (ar) "حدث / شكوى" else "Event",
                            icon = Icons.AutoMirrored.Rounded.NoteAdd,
                            onClick = onQuickEvent,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionChip(
                            label = if (ar) "تبليغ دكتور" else "Call Dr",
                            icon = Icons.Rounded.Phone,
                            onClick = onQuickCall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 1.5. OB/GYN SAFETY REMINDER IF BLOOD GROUP & Rh NOT RECORDED YET
        if (isObGynMissingRh) {
            item(key = "ob-rh-missing", contentType = "ob_rh") {
                Surface(
                    onClick = onOpenObGynSection,
                    shape = RoundedCornerShape(16.dp),
                    color = ClinicalPalette.allergyBg,
                    contentColor = ClinicalPalette.allergyFg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (ar) "فصيلة الدم و Rh غير مسجّلة!" else "Blood Group & Rh Not Recorded!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (ar) "اضغط هنا لتسجيل فصيلة الأم (O-/A-/B-/AB- • Anti-D) في ملف النساء"
                                else "Tap to record Maternal Blood Group & Rh (Anti-D check) in OB/GYN sheet",
                                style = MaterialTheme.typography.bodySmall,
                                color = ClinicalPalette.allergyFg.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        // 2. AUTO-DETECTED PAPERWORK ITEMS FOR THIS PATIENT (MATCHES FLOOR CARD COUNT 100%!)
        val pendingPaperTotal = unchartedMeds.size + unchartedOrders.size +
            (if (!p.admissionSheetWritten) 1 else 0) +
            (if (needsPostOpSheet) 1 else 0)
        if (pendingPaperTotal > 0) {
            item(key = "paper-hdr", contentType = "section_hdr") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = ClinicalPalette.watchFg)
                    Text(
                        if (ar) "محتاج يتشيّت على الورق ($pendingPaperTotal)"
                        else "Pending Paper Charting ($pendingPaperTotal)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ClinicalPalette.watchFg
                    )
                }
            }
            if (!p.admissionSheetWritten) {
                item(key = "paper-adm", contentType = "paper_row") {
                    PaperCheckRow(
                        label = if (ar) "ورقة الدخول والكشف (Admission Sheet)" else "Admission History & Exam Sheet",
                        subtitle = if (ar) "اضغط بعد كتابتها في ملف المريض" else "Tap once written in paper chart",
                        onCheck = onMarkAdmissionWritten
                    )
                }
            }
            if (needsPostOpSheet) {
                item(key = "paper-postop", contentType = "paper_row") {
                    PaperCheckRow(
                        label = if (ar) "ورقة علاج ما بعد العملية (Post-Op Drug Sheet)" else "Post-Op Paper Drug Sheet",
                        subtitle = if (ar) "اضغط بعد كتابة أوامر ما بعد العملية في ورق المستشفى" else "Tap once post-op orders are written on paper sheet",
                        onCheck = onMarkPostOpSheetWritten
                    )
                }
            }
            items(unchartedMeds, key = { "pm_${it.id}" }, contentType = { "paper_row" }) { med ->
                PaperCheckRow(
                    label = "${med.drugName} ${med.dose} ${med.route} ${med.frequency}".trim(),
                    subtitle = if (ar) "اكتبه في ${L10n.tr(med.sheetType.shortLabel)}" else "Write on ${med.sheetType.shortLabel}",
                    onCheck = { onToggleMedPaper(med) }
                )
            }
            items(unchartedOrders, key = { "po_${it.id}" }, contentType = { "paper_row" }) { ord ->
                PaperCheckRow(
                    label = ord.title,
                    subtitle = if (ar) "اكتب استمارة ${L10n.tr(ord.category.label)}" else "Write ${ord.category.label} paper form",
                    onCheck = { onToggleOrderPaper(ord) }
                )
            }
        }

        // 3. PATIENT'S OPEN TO-DO LIST
        item(key = "open-hdr", contentType = "section_hdr") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (ar) "قائمة المطلوب لهذا المريض (${openTasks.size})"
                    else "Patient To-Do List (${openTasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    onClick = onOpenCustomTask,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (ar) "مهمة بميعاد" else "Custom",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (openTasks.isEmpty()) {
            item(key = "empty-open", contentType = "empty") {
                Surface(
                    color = ClinicalPalette.stableBg.copy(alpha = 0.65f),
                    shape = CardExpressiveShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ClinicalPalette.stableFg, modifier = Modifier.size(18.dp))
                        Text(
                            if (ar) "مفيش مهام مفتوحة حالياً — تقدر تضيف بضغطة واحدة تحت."
                            else "All caught up! Add a quick to-do below in 1 tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ClinicalPalette.stableFg
                        )
                    }
                }
            }
        }

        items(openTasks, key = { "t_${it.id}" }, contentType = { "todo_row" }) { task ->
            val overdue = task.dueAt != null && task.dueAt < now
            PatientTodoRow(
                task = task,
                overdue = overdue,
                onToggle = onToggleTask,
                onEdit = onEditTask,
                onSnooze = onSnoozeTask,
                onDelete = onDeleteTask
            )
        }

        // 4. COMPACT 4-CATEGORY 1-TAP QUICK-ADD (AUTO-SCROLLS PRESETS INTO FULL VIEW ON TAP!)
        item(key = "quick-add-box", contentType = "quick_add") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = CardExpressiveShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (ar) "إضافة سريعة بضغطة واحدة" else "1-Tap Quick Add",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveConnectedToggleRow(
                        labels = if (ar) listOf("شيّت", "اطلب", "تابع", "بلّغ")
                        else listOf("Sheet", "Order", "Follow", "Report"),
                        selectedIndex = quickCatIdx,
                        onSelect = {
                            quickCatIdx = it
                            scope.launch {
                                val total = listState.layoutInfo.totalItemsCount
                                if (total > 0) listState.animateScrollToItem((total - 1).coerceAtLeast(0))
                            }
                        }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presetGroups[quickCatIdx].forEach { preset ->
                            AssistChip(
                                onClick = { addPreset(preset) },
                                label = {
                                    Text(
                                        if (ar) preset.titleAr else preset.titleEn,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // 5. COMPLETED ITEMS
        if (doneTasks.isNotEmpty()) {
            item(key = "done-hdr", contentType = "section_hdr") {
                Text(
                    if (ar) "تم تنفيذها (${doneTasks.size})" else "Completed (${doneTasks.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(doneTasks, key = { "d_${it.id}" }, contentType = { "todo_row" }) { task ->
                PatientTodoRow(
                    task = task,
                    overdue = false,
                    onToggle = onToggleTask,
                    onEdit = onEditTask,
                    onSnooze = onSnoozeTask,
                    onDelete = onDeleteTask
                )
            }
        }
    }
}

@Composable
private fun PaperCheckRow(
    label: String,
    subtitle: String,
    onCheck: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Card(
        onClick = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onCheck()
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = false,
                onCheckedChange = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onCheck()
                }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.watchFg, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PatientTodoRow(
    task: WardTaskEntity,
    overdue: Boolean,
    onToggle: (WardTaskEntity) -> Unit,
    onEdit: (WardTaskEntity) -> Unit,
    onSnooze: (WardTaskEntity, Int) -> Unit,
    onDelete: (WardTaskEntity) -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Card(
        onClick = { onEdit(task) },
        colors = CardDefaults.cardColors(
            containerColor = when {
                task.isCompleted -> MaterialTheme.colorScheme.surfaceContainerLow
                overdue || task.isUrgent -> ClinicalPalette.criticalSurface
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        shape = CardExpressiveShape,
        border = if (!task.isCompleted && (overdue || task.isUrgent)) {
            BorderStroke(1.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.45f))
        } else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onToggle(task)
                }
            )
            Column(modifier = Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClinicalPill(
                        text = task.category.label,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (overdue && !task.isCompleted) {
                        ClinicalPill("OVERDUE", ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                    } else if (task.isUrgent && !task.isCompleted) {
                        ClinicalPill("Urgent", ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                    }
                }
                if (task.details.isNotBlank()) {
                    Text(task.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (task.dueAt != null && !task.isCompleted) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (overdue) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Due ${ClinicalTimeUtils.formatTime24(task.dueAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overdue) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { onSnooze(task, 30) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) { Text("+30m", style = MaterialTheme.typography.labelSmall) }
                        TextButton(
                            onClick = { onSnooze(task, 60) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) { Text("+1h", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { onEdit(task) }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit Task",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onDelete(task) }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
