package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.andalushospital.warddoctor.ai.AiScannedResident
import com.andalushospital.warddoctor.ai.ImagePrepHelper
import com.andalushospital.warddoctor.ai.SafeTakePictureContract
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ClinicalSpecialtySelectField
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Quick-access On-Call Team Reference Drawer (1 tap from top bar anywhere in the app):
 * - Tab 1: On-Call Residents (Sign-Under Reference — اسم النائب اللي بتمضي باسمه)
 * - Tab 2: On-Call Consultants (Consults / طلب عرض — multiple specialists per specialty with backup numbers!)
 * - AI Schedule Review uses a dedicated full-height scrollable list with PINNED top & bottom Confirm buttons
 *   so 17–50+ extracted doctors scroll smoothly and Save is ALWAYS reachable in 1 tap!
 * - Supports 1-tap Edit on every scanned AND saved doctor!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnCallResidentsSheet(
    viewModel: WardViewModel,
    initialRole: DoctorRole = DoctorRole.RESIDENT,
    onDismiss: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    val doctors by viewModel.doctors.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()
    val aiState by viewModel.aiState.collectAsState()
    val prefs by viewModel.sessionPrefs.collectAsState()
    val savedConsultantSchedule by viewModel.savedConsultantSchedule.collectAsState()

    var activeRole by remember { mutableStateOf(initialRole) }
    var query by remember { mutableStateOf("") }
    var showOnlyOnDuty by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingDoctor by remember { mutableStateOf<DoctorEntity?>(null) }
    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    var previewDayCode by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(SafeTakePictureContract()) { ok ->
        val uri = pendingCameraUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (ok && uri != null) {
            viewModel.scanDoctorsScheduleUris(listOf(uri), activeRole)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.scanDoctorsScheduleUris(uris, activeRole)
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.scanDoctorsScheduleUris(listOf(uri), activeRole)
        }
    }

    val filteredList = remember(doctors, activeRole, query, showOnlyOnDuty) {
        doctors
            .filter {
                if (activeRole == DoctorRole.CONSULTANT) {
                    it.role == DoctorRole.CONSULTANT || it.role == DoctorRole.ANESTHESIA
                } else {
                    it.role == DoctorRole.RESIDENT
                }
            }
            .filter { !showOnlyOnDuty || it.isOnDutyToday }
            .filter {
                query.isBlank() ||
                    it.name.contains(query, ignoreCase = true) ||
                    it.displaySpecialty.contains(query, ignoreCase = true) ||
                    it.phone.contains(query, ignoreCase = true) ||
                    it.notes.contains(query, ignoreCase = true)
            }
            .sortedWith(compareBy<DoctorEntity> { it.displaySpecialty }.thenByDescending { it.isOnDutyToday })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Today's On-Call Team",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (activeRole == DoctorRole.RESIDENT) {
                            "Sign-under residents by specialty • Copy name or dial in 1 tap"
                        } else {
                            "Monthly & Daily Consultants (import PDF once — auto-updates every day!)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Clean Expressive 2-way toggle: Residents vs Consultants
            ExpressiveConnectedToggleRow(
                labels = listOf("Residents (Sign-Under)", "Consultants (Consults)"),
                selectedIndex = if (activeRole == DoctorRole.RESIDENT) 0 else 1,
                onSelect = { idx ->
                    activeRole = if (idx == 0) DoctorRole.RESIDENT else DoctorRole.CONSULTANT
                    previewDayCode = null
                }
            )

            Spacer(Modifier.height(8.dp))

            // AI Scan Today's Schedule Photo / Monthly PDF + Manual Add
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        if (!prefs.hasAiConfigured) {
                            onDismiss()
                            onOpenAiSettings()
                        } else {
                            runCatching {
                                val uri = ImagePrepHelper.createCameraCaptureUri(context)
                                pendingCameraUriStr = uri.toString()
                                cameraLauncher.launch(uri)
                            }.onFailure { err ->
                                viewModel.showMessage(
                                    if (ar) "تعذر فتح الكاميرا — جرب الاختيار من المعرض (${err.localizedMessage ?: "Camera"})"
                                    else "Could not open camera — try Gallery (${err.localizedMessage ?: "Camera"})"
                                )
                            }
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Scan List", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        if (!prefs.hasAiConfigured) {
                            onDismiss()
                            onOpenAiSettings()
                        } else {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(0.95f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gallery", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        if (!prefs.hasAiConfigured) {
                            onDismiss()
                            onOpenAiSettings()
                        } else {
                            pdfLauncher.launch(arrayOf("application/pdf"))
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(0.72f)
                ) {
                    Text("PDF", fontWeight = FontWeight.ExtraBold, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (aiState.isLoading || (aiState.stepLog.isNotEmpty() && !aiState.isTestingConnection)) {
                Spacer(Modifier.height(8.dp))
                com.andalushospital.warddoctor.ui.components.ModelThinkingExpandableCard(
                    aiState = aiState,
                    onCancel = { viewModel.cancelAiRequest() },
                    defaultExpandedWhenIdle = !aiState.error.isNullOrBlank()
                )
            }

            aiState.error?.let { err ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            val scannedSchedule = aiState.residentScheduleResult
            if (scannedSchedule != null) {
                // Dedicated full-height scrollable review pane with PINNED Confirm & Cancel bars!
                Spacer(Modifier.height(10.dp))
                ScannedDoctorsReviewCard(
                    roleLabel = if (activeRole == DoctorRole.CONSULTANT) "Consultant(s)" else "Resident(s)",
                    shiftDateDetected = scannedSchedule.schedulePeriodLabel.ifBlank { scannedSchedule.shiftDateDetected },
                    isRecurringSchedule = scannedSchedule.isRecurringMonthlyOrWeekly || scannedSchedule.residents.any { it.hasScheduleRule },
                    scannedList = scannedSchedule.residents,
                    onConfirm = { selected, replace ->
                        viewModel.applyScannedDoctors(selected, activeRole, replace)
                    },
                    onCancel = { viewModel.clearAiReview() },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.height(8.dp))

                // Official Al-Andalus Resident Routing Quick Reference Pill (Dr. Shadad Protocol)
                if (activeRole == DoctorRole.RESIDENT) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (ar) "📌 نظام الأندلس: نائب الباطنة والأورام = (طبيب الطوارئ) وليس عناية الباطنة • العظام + Spine = نائب العظام • التصعيد عند عدم الرد = النائب الإداري"
                            else "📌 Al-Andalus Protocol: Internal Med/Oncology = ER/Ward Resident (NOT Medical ICU) • Spine = Ortho • Escalation = Admin Resident",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // Monthly Consultant Schedule Active Banner + Weekday Preview Chips!
                if (activeRole == DoctorRole.CONSULTANT && savedConsultantSchedule.entries.isNotEmpty()) {
                    val todayCode = remember { com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.dayCodeForCalendar() }
                    Surface(
                        color = ClinicalPalette.stableBg.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ClinicalPalette.stableFg.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ar) "📅 جدول الاستشاريين الشهري مفعّل تلقائياً" else "📅 Monthly Consultant Schedule Active",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ClinicalPalette.stableFg
                                    )
                                    Text(
                                        text = "${savedConsultantSchedule.periodLabel.ifBlank { if (ar) "شهري/أسبوعي" else "Monthly/Weekly" }} • ${savedConsultantSchedule.distinctSpecialtiesCount} ${if (ar) "تخصص" else "specialties"} • ${if (ar) "اليوم: ${com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.arabicDayLabel(todayCode)}" else "Today: $todayCode"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    TextButton(onClick = { viewModel.syncTodaysConsultantsNow() }) {
                                        Text(if (ar) "تحديث اليوم" else "Sync", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = {
                                        previewDayCode = null
                                        viewModel.clearMonthlyConsultantSchedule()
                                    }) {
                                        Text(if (ar) "مسح" else "Clear", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                item {
                                    FilterChip(
                                        selected = previewDayCode == null,
                                        onClick = { previewDayCode = null },
                                        label = { Text(if (ar) "اليوم (${com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.arabicDayLabel(todayCode)})" else "Today", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                items(com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.WEEKDAY_CODES) { code ->
                                    FilterChip(
                                        selected = previewDayCode == code,
                                        onClick = { previewDayCode = if (previewDayCode == code) null else code },
                                        label = {
                                            Text(
                                                if (ar) com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.arabicDayLabel(code)
                                                else com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.englishDayLabel(code),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Filter by specialty or doctor...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(24.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = { showOnlyOnDuty = !showOnlyOnDuty },
                        shape = RoundedCornerShape(24.dp),
                        color = if (showOnlyOnDuty) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (showOnlyOnDuty) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.height(50.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = if (showOnlyOnDuty) "Today" else "All",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // If doctor tapped a specific weekday chip to preview another day from the monthly PDF!
                val previewEntries = remember(previewDayCode, savedConsultantSchedule, query) {
                    val code = previewDayCode ?: return@remember emptyList()
                    com.andalushospital.warddoctor.domain.ConsultantScheduleEngine
                        .resolveConsultantsForDate(savedConsultantSchedule, "", code)
                        .filter {
                            query.isBlank() ||
                                it.name.contains(query, ignoreCase = true) ||
                                it.specialty.contains(query, ignoreCase = true) ||
                                it.phone.contains(query, ignoreCase = true)
                        }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (previewDayCode != null) {
                        if (previewEntries.isEmpty()) {
                            item {
                                Text(
                                    if (ar) "لا يوجد استشاريون مسجلون لهذا اليوم في الجدول الشهري."
                                    else "No consultants scheduled for this weekday.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            itemsIndexed(previewEntries, key = { i, item -> "prev_${i}_${item.name}_${item.specialty}" }) { _, item ->
                                val sp = Specialty.fromFlexible(item.specialty)
                                val (specBg, specFg) = ClinicalPalette.specialtyColors(sp)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                ClinicalPill(item.specialty.ifBlank { sp.label }, specBg, specFg)
                                                ClinicalPill("#${item.callOrder.coerceAtLeast(1)}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                            Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            val tag = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.formatScheduleTag(item, ar)
                                            if (tag.isNotBlank()) {
                                                Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (item.phone.isNotBlank()) {
                                                Text(item.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (item.phone.isNotBlank()) {
                                            IconButton(onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${item.phone}"))) }
                                            }, modifier = Modifier.size(44.dp)) {
                                                Icon(Icons.Default.Phone, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (filteredList.isEmpty()) {
                        item {
                            Text(
                                "No doctors listed yet. Tap 'Scan List' / 'PDF' with your hospital schedule or '+ Add' manually.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(filteredList, key = { it.id }) { doc ->
                            val (specBg, specFg) = ClinicalPalette.specialtyColors(doc.specialty)
                            Card(
                                onClick = { editingDoctor = doc },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (doc.isOnDutyToday) {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ClinicalPill(doc.displaySpecialty, specBg, specFg)
                                            if (doc.isOnDutyToday) {
                                                ClinicalPill("TODAY", ClinicalPalette.stableBg, ClinicalPalette.stableFg)
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(doc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (doc.phone.isNotBlank()) {
                                            Text(doc.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (doc.notes.isNotBlank()) {
                                            Text(doc.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }

                                    IconButton(onClick = { editingDoctor = doc }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }

                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Doctor Name", doc.name))
                                        viewModel.showMessage("Copied ${doc.name}")
                                    }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy name", modifier = Modifier.size(18.dp))
                                    }

                                    if (doc.phone.isNotBlank()) {
                                        IconButton(onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}")))
                                            }
                                        }, modifier = Modifier.size(44.dp)) {
                                            Icon(Icons.Default.Phone, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Switch(
                                            checked = doc.isOnDutyToday,
                                            onCheckedChange = { viewModel.toggleDoctorOnDuty(doc) }
                                        )
                                        Text(
                                            text = if (ar) "نوبتجي" else "On Duty",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showAddDialog || editingDoctor != null) {
        val editDoc = editingDoctor
        AddDoctorQuickDialog(
            defaultRole = editDoc?.role ?: activeRole,
            customSpecialties = customOptions.filter { it.optionType == CustomOptionType.SPECIALTY }.map { it.label },
            existingDoctor = editDoc,
            onDismiss = {
                showAddDialog = false
                editingDoctor = null
            },
            onAddCustomSpecialty = { viewModel.addCustomOption(CustomOptionType.SPECIALTY, it) },
            onSave = { doc ->
                viewModel.saveDoctor(doc)
                showAddDialog = false
                editingDoctor = null
            }
        )
    }
}

/**
 * Scrollable AI-Scanned Doctors Review Card with PINNED Top & Bottom Confirm Actions,
 * Monthly Schedule recurrence tags, and inline Edit support on every doctor row!
 */
@Composable
private fun ScannedDoctorsReviewCard(
    roleLabel: String,
    shiftDateDetected: String,
    isRecurringSchedule: Boolean,
    scannedList: List<AiScannedResident>,
    onConfirm: (List<AiScannedResident>, Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val editable = remember(scannedList) { mutableStateListOf(*scannedList.toTypedArray()) }
    val selectedFlags = remember(scannedList) { mutableStateListOf(*Array(scannedList.size) { true }) }
    var replaceToday by remember { mutableStateOf(true) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    val selectedCount = editable.indices.count { selectedFlags.getOrElse(it) { true } }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // PINNED HEADER: count + recurring badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (ar) "تم استخراج ${editable.size} من الجدول" + if (shiftDateDetected.isNotBlank()) " • $shiftDateDetected" else ""
                        else "AI Extracted ${editable.size} $roleLabel" + if (shiftDateDetected.isNotBlank()) " • $shiftDateDetected" else "",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isRecurringSchedule) {
                        ClinicalPill(
                            text = if (ar) "📅 جدول شهري/أسبوعي — يتحدث تلقائياً كل يوم!" else "📅 Monthly/Weekly — Auto-updates daily!",
                            containerColor = ClinicalPalette.stableBg,
                            contentColor = ClinicalPalette.stableFg
                        )
                    } else {
                        Text(
                            if (ar) "مرّر لمراجعة الأسماء أو اضغط ✎ لتعديل أي طبيب قبل الحفظ"
                            else "Scroll to review or tap ✎ to edit any doctor before saving",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // SCROLLABLE LIST OF ALL EXTRACTED DOCTORS (never overflows!)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(editable, key = { idx, item -> "${idx}_${item.name}_${item.phone}" }) { idx, item ->
                    val checked = selectedFlags.getOrElse(idx) { true }
                    val isEditingRow = editingIndex == idx
                    val schedTag = com.andalushospital.warddoctor.domain.ConsultantScheduleEngine.formatScheduleTag(item, ar)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { if (idx < selectedFlags.size) selectedFlags[idx] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.name} (${item.specialty})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (item.phone.isNotBlank()) {
                                        Text(item.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (schedTag.isNotBlank()) {
                                        Text(schedTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (item.confidence.equals("LOW_VERIFY", ignoreCase = true)) {
                                        Text(
                                            if (ar) "راجع الاسم/الرقم على الورقة الأصلية" else "Verify phone/name on original schedule",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ClinicalPalette.criticalFg
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { editingIndex = if (isEditingRow) null else idx },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (editingIndex == idx) editingIndex = null
                                        editable.removeAt(idx)
                                        selectedFlags.removeAt(idx)
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                            AnimatedVisibility(visible = isEditingRow) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = item.name,
                                        onValueChange = { editable[idx] = item.copy(name = it) },
                                        label = { Text(if (ar) "الاسم" else "Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = item.specialty,
                                            onValueChange = { editable[idx] = item.copy(specialty = it) },
                                            label = { Text(if (ar) "التخصص" else "Specialty") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = item.phone,
                                            onValueChange = { editable[idx] = item.copy(phone = it) },
                                            label = { Text(if (ar) "التليفون" else "Phone") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // PINNED FOOTER: ALWAYS VISIBLE & REACHABLE IN 1 TAP!
            if (!isRecurringSchedule) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = replaceToday, onCheckedChange = { replaceToday = it })
                    Text(
                        if (ar) "استبدال علامة نوبتجي الشيفت السابق" else "Replace previous shift's On-Duty flags",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(0.9f)) {
                    Text(if (ar) "إلغاء" else "Cancel")
                }
                Button(
                    enabled = selectedCount > 0,
                    onClick = {
                        val chosen = editable.filterIndexed { i, _ -> selectedFlags.getOrElse(i) { true } }
                        onConfirm(chosen, replaceToday)
                    },
                    modifier = Modifier.weight(1.5f)
                ) {
                    Text(
                        if (isRecurringSchedule) {
                            if (ar) "حفظ الجدول الشهري ($selectedCount)" else "Save Monthly Schedule ($selectedCount)"
                        } else {
                            if (ar) "حفظ واعتماد ($selectedCount)" else "Save Roster ($selectedCount)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDoctorQuickDialog(
    defaultRole: DoctorRole,
    customSpecialties: List<String>,
    onDismiss: () -> Unit,
    onAddCustomSpecialty: (String) -> Unit,
    onSave: (DoctorEntity) -> Unit,
    existingDoctor: DoctorEntity? = null
) {
    val ar = L10n.isArabic
    val isEditing = existingDoctor != null
    val key = existingDoctor?.id ?: -1L

    var name by remember(key) { mutableStateOf(existingDoctor?.name.orEmpty()) }
    var phone by remember(key) { mutableStateOf(existingDoctor?.phone.orEmpty()) }
    var notes by remember(key) { mutableStateOf(existingDoctor?.notes.orEmpty()) }
    var role by remember(key) { mutableStateOf(existingDoctor?.role ?: defaultRole) }
    var selectedSpecialty by remember(key) { mutableStateOf(existingDoctor?.specialty ?: Specialty.INTERNAL_MEDICINE) }
    var customSpec by remember(key) { mutableStateOf(existingDoctor?.customSpecialtyLabel.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Text(
                when {
                    isEditing -> if (ar) "تعديل بيانات الطبيب" else "Edit Doctor"
                    role == DoctorRole.CONSULTANT -> "Add Consultant"
                    else -> "Add On-Call Resident"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveConnectedToggleRow(
                    labels = DoctorRole.entries.map { r ->
                        when (r) {
                            DoctorRole.RESIDENT -> if (ar) "نائب" else "Resident"
                            DoctorRole.CONSULTANT -> if (ar) "استشاري" else "Consultant"
                            DoctorRole.ANESTHESIA -> if (ar) "تخدير" else "Anesthesia"
                        }
                    },
                    selectedIndex = DoctorRole.entries.indexOf(role).coerceAtLeast(0),
                    onSelect = { role = DoctorRole.entries[it] }
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Doctor Name (e.g. Dr. Ahmed Hassan)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (e.g. 1st Call / 2nd Call)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                ClinicalSpecialtySelectField(
                    specialty = selectedSpecialty,
                    customSpecialtyLabel = customSpec,
                    onSpecialtyChange = { sp ->
                        selectedSpecialty = sp
                        if (sp != Specialty.OTHER) customSpec = ""
                    },
                    onCustomLabelChange = { customSpec = it }
                )
                if (customSpecialties.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customSpecialties.forEach { label ->
                            FilterChip(
                                selected = selectedSpecialty == Specialty.OTHER && customSpec == label,
                                onClick = {
                                    selectedSpecialty = Specialty.OTHER
                                    customSpec = label
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    if (selectedSpecialty == Specialty.OTHER && customSpec.isNotBlank() && customSpec !in customSpecialties) {
                        onAddCustomSpecialty(customSpec.trim())
                    }
                    onSave(
                        (existingDoctor ?: DoctorEntity(name = name.trim(), isOnDutyToday = true)).copy(
                            name = name.trim(),
                            role = role,
                            specialty = selectedSpecialty,
                            customSpecialtyLabel = if (selectedSpecialty == Specialty.OTHER) customSpec.trim() else "",
                            phone = phone.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text(if (isEditing) (if (ar) "حفظ التعديل" else "Update") else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
