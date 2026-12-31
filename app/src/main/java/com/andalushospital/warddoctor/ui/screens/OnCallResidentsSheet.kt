package com.andalushospital.warddoctor.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiScannedResident
import com.andalushospital.warddoctor.ai.ImagePrepHelper
import com.andalushospital.warddoctor.ai.SafeTakePictureContract
import com.andalushospital.warddoctor.data.entity.DoctorEntity
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.DoctorRole
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Quick-access On-Call Team Reference Drawer (1 tap from top bar anywhere in the app):
 * - Tab 1: On-Call Residents (Sign-Under Reference — اسم النائب اللي بتمضي باسمه)
 * - Tab 2: On-Call Consultants (Consults / طلب عرض — multiple specialists per specialty with backup numbers!)
 * Both tabs support 1-tap Gemini AI photo scanning of today's hospital schedule!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnCallResidentsSheet(
    viewModel: WardViewModel,
    initialRole: DoctorRole = DoctorRole.RESIDENT,
    onDismiss: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val doctors by viewModel.doctors.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()
    val aiState by viewModel.aiState.collectAsState()
    val prefs by viewModel.sessionPrefs.collectAsState()

    var activeRole by remember { mutableStateOf(initialRole) }
    var query by remember { mutableStateOf("") }
    var showOnlyOnDuty by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(SafeTakePictureContract()) { ok ->
        val uri = pendingCameraUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (ok && uri != null) {
            viewModel.scanDoctorsScheduleUris(listOf(uri), activeRole)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.scanDoctorsScheduleUris(uris, activeRole)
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
                    it.phone.contains(query, ignoreCase = true)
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
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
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
                            "Specialty consultants for Consult Requests (with 1st/2nd call backup)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clean Expressive 2-way toggle: Residents vs Consultants
            ExpressiveConnectedToggleRow(
                labels = listOf("Residents (Sign-Under)", "Consultants (Consults)"),
                selectedIndex = if (activeRole == DoctorRole.RESIDENT) 0 else 1,
                onSelect = { idx -> activeRole = if (idx == 0) DoctorRole.RESIDENT else DoctorRole.CONSULTANT }
            )

            Spacer(Modifier.height(10.dp))

            // AI Scan Today's Schedule Photo + Manual Add
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic)
                                        "تعذر فتح الكاميرا — جرب الاختيار من المعرض (${err.localizedMessage ?: "Camera"})"
                                    else "Could not open camera — try Gallery (${err.localizedMessage ?: "Camera"})"
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Scan List", maxLines = 1)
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Gallery", maxLines = 1)
                }
                OutlinedButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (aiState.isLoading || (aiState.stepLog.isNotEmpty() && !aiState.isTestingConnection)) {
                Spacer(Modifier.height(10.dp))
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

            aiState.residentScheduleResult?.let { scanned ->
                Spacer(Modifier.height(10.dp))
                ScannedDoctorsReviewCard(
                    roleLabel = if (activeRole == DoctorRole.CONSULTANT) "Consultant(s)" else "Resident(s)",
                    shiftDateDetected = scanned.shiftDateDetected,
                    scannedList = scanned.residents,
                    onConfirm = { selected, replace ->
                        viewModel.applyScannedDoctors(selected, activeRole, replace)
                    },
                    onCancel = { viewModel.clearAiReview() }
                )
            }

            Spacer(Modifier.height(10.dp))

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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredList.isEmpty()) {
                    item {
                        Text(
                            "No doctors listed yet. Tap 'Scan List' with a photo of today's hospital schedule or '+ Add' manually.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(filteredList, key = { it.id }) { doc ->
                        val (specBg, specFg) = ClinicalPalette.specialtyColors(doc.specialty)
                        Card(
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

                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Doctor Name", doc.name))
                                    viewModel.showMessage("Copied ${doc.name}")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy name", modifier = Modifier.size(19.dp))
                                }

                                if (doc.phone.isNotBlank()) {
                                    IconButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}")))
                                        }
                                    }) {
                                        Icon(Icons.Default.Phone, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Switch(
                                        checked = doc.isOnDutyToday,
                                        onCheckedChange = { viewModel.toggleDoctorOnDuty(doc) }
                                    )
                                    Text(
                                        text = if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic) "نوبتجي" else "On Duty",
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

    if (showAddDialog) {
        AddDoctorQuickDialog(
            defaultRole = activeRole,
            customSpecialties = customOptions.filter { it.optionType == CustomOptionType.SPECIALTY }.map { it.label },
            onDismiss = { showAddDialog = false },
            onAddCustomSpecialty = { viewModel.addCustomOption(CustomOptionType.SPECIALTY, it) },
            onSave = { doc ->
                viewModel.saveDoctor(doc)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ScannedDoctorsReviewCard(
    roleLabel: String,
    shiftDateDetected: String,
    scannedList: List<AiScannedResident>,
    onConfirm: (List<AiScannedResident>, Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val editable = remember(scannedList) { mutableStateListOf(*scannedList.toTypedArray()) }
    val selectedFlags = remember(scannedList) { mutableStateListOf(*Array(scannedList.size) { true }) }
    var replaceToday by remember { mutableStateOf(true) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "AI Extracted ${editable.size} $roleLabel" +
                        if (shiftDateDetected.isNotBlank()) " • $shiftDateDetected" else "",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Verify names, specialties, and phone numbers before saving:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            editable.forEachIndexed { idx, item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = selectedFlags.getOrElse(idx) { true },
                        onCheckedChange = { if (idx < selectedFlags.size) selectedFlags[idx] = it }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.name} (${item.specialty})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (item.phone.isNotBlank()) {
                            Text(item.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.confidence.equals("LOW_VERIFY", ignoreCase = true)) {
                            Text("Verify phone/name on original schedule", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg)
                        }
                    }
                    IconButton(onClick = {
                        editable.removeAt(idx)
                        selectedFlags.removeAt(idx)
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider()
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = replaceToday, onCheckedChange = { replaceToday = it })
                Text("Replace previous shift's On-Duty flags", style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val chosen = editable.filterIndexed { i, _ -> selectedFlags.getOrElse(i) { true } }
                        onConfirm(chosen, replaceToday)
                    },
                    modifier = Modifier.weight(1.4f)
                ) { Text("Save Roster") }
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
    onSave: (DoctorEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(defaultRole) }
    var selectedSpecialty by remember { mutableStateOf(Specialty.INTERNAL_MEDICINE) }
    var customSpec by remember { mutableStateOf("") }
    var newSpecText by remember { mutableStateOf("") }
    var showNewSpecField by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (role == DoctorRole.CONSULTANT) "Add Consultant" else "Add On-Call Resident") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DoctorRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(if (r == DoctorRole.RESIDENT) "Resident" else if (r == DoctorRole.CONSULTANT) "Consultant" else "Anesthesia") }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Doctor Name (e.g. Dr. Ahmed Hassan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (e.g. 1st Call / 2nd Call)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Specialty", style = MaterialTheme.typography.labelLarge)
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
                            selected = customSpec.isBlank() && selectedSpecialty == sp,
                            onClick = {
                                selectedSpecialty = sp
                                customSpec = ""
                            },
                            label = { Text(sp.shortCode) }
                        )
                    }
                    customSpecialties.forEach { label ->
                        FilterChip(
                            selected = customSpec == label,
                            onClick = {
                                selectedSpecialty = Specialty.OTHER
                                customSpec = label
                            },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = showNewSpecField,
                        onClick = { showNewSpecField = !showNewSpecField },
                        label = { Text("+ New") }
                    )
                }
                if (showNewSpecField) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newSpecText,
                            onValueChange = { newSpecText = it },
                            label = { Text("Custom Specialty") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (newSpecText.isNotBlank()) {
                                onAddCustomSpecialty(newSpecText.trim())
                                customSpec = newSpecText.trim()
                                selectedSpecialty = Specialty.OTHER
                                newSpecText = ""
                                showNewSpecField = false
                            }
                        }) { Text("Add") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        DoctorEntity(
                            name = name.trim(),
                            role = role,
                            specialty = selectedSpecialty,
                            customSpecialtyLabel = customSpec,
                            phone = phone.trim(),
                            notes = notes.trim(),
                            isOnDutyToday = true
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
