package com.andalushospital.warddoctor.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.andalushospital.warddoctor.ai.AiExtractionResult
import com.andalushospital.warddoctor.ai.AiRoomUpdate
import com.andalushospital.warddoctor.ai.ImagePrepHelper
import com.andalushospital.warddoctor.ai.SafeTakePictureContract
import com.andalushospital.warddoctor.ai.VoiceRecorderHelper
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlinx.coroutines.delay

/**
 * Gemini Multimodal Clinical AI Hub (PixelPlayer Material 3 Expressive layout).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    viewModel: WardViewModel,
    focusRoomNumber: Int?,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    var activeMode by remember { mutableIntStateOf(0) } // 0 = Voice, 1 = Paper Scanner, 2 = Text
    val scannedUris = remember { mutableStateListOf<Uri>() }
    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    var paperNote by rememberSaveable { mutableStateOf("") }
    var manualText by remember { mutableStateOf("") }

    // Voice recorder state
    val recorder = remember { VoiceRecorderHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    val waveBars = remember { mutableStateListOf(0.2f, 0.35f, 0.5f, 0.3f, 0.6f, 0.4f, 0.25f, 0.45f, 0.3f) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { recorder.cancelRecording() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            var ticks = 0
            while (isRecording) {
                delay(150)
                ticks++
                if (ticks % 7 == 0) recordSeconds++
                val amp = recorder.getNormalizedAmplitude()
                waveBars.removeAt(0)
                waveBars.add(amp)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            recorder.startRecording().fold(
                onSuccess = {
                    isRecording = true
                    voiceError = null
                },
                onFailure = { voiceError = it.message ?: "Failed to start microphone." }
            )
        } else {
            voiceError = "Microphone permission is required for voice dictation."
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(SafeTakePictureContract()) { ok ->
        val uri = pendingCameraUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (ok && uri != null) {
            voiceError = null
            scannedUris.add(uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        scannedUris.addAll(uris)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. EXPRESSIVE HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveTonalIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = {
                    recorder.cancelRecording()
                    onBack()
                },
                circular = true
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Clinical AI",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (focusRoomNumber != null) "Focused on Room $focusRoomNumber • ${activeFloor.title}"
                    else "${activeFloor.title} (${activeFloor.roomRangeLabel}) • Arabic + English",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveTonalIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "AI Setup",
                onClick = onOpenAiSettings,
                circular = true
            )
        }

        // Mode switcher on top canvas when not reviewing extraction
        val extraction = aiState.extractionResult
        if (extraction == null) {
            ExpressiveConnectedToggleRow(
                labels = listOf("Voice", "Paper Scan", "Paste Text"),
                selectedIndex = activeMode,
                onSelect = { activeMode = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            )
        }

        // 2. ROUNDED WORKSPACE SHEET
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Setup Prompt if API Key not added yet
                if (!prefs.hasAiConfigured) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ClinicalPalette.watchBg),
                        shape = CardExpressiveShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ClinicalPalette.watchFg)
                                Text("Free Gemini AI Setup Required", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ClinicalPalette.watchFg)
                            }
                            Text(
                                "Add your free Google AI Studio Gemini API key in Settings to unlock handwritten paper handover OCR and bilingual Arabic/English voice dictation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ClinicalPalette.watchFg
                            )
                            Button(onClick = onOpenAiSettings, shape = CircleShape) {
                                Text("Open Free AI Setup")
                            }
                        }
                    }
                }

                // If we have an AI Extraction awaiting Physician Verification, display the Verification Screen!
                if (extraction != null) {
                    AiClinicalVerificationPanel(
                        extraction = extraction,
                        activeFloorCharts = charts,
                        onConfirmApply = { verifiedUpdates ->
                            viewModel.applyVerifiedAiUpdates(verifiedUpdates, extraction.sourceMode)
                            onBack()
                        },
                        onDiscard = { viewModel.clearAiReview() }
                    )
                } else {

                // Loading Card with live elapsed seconds & Cancel button
                if (aiState.isLoading) {
                    var elapsedSec by remember { mutableIntStateOf(0) }
                    LaunchedEffect(aiState.isLoading) {
                        elapsedSec = 0
                        while (true) {
                            delay(1000)
                            elapsedSec++
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Analyzing with ${prefs.geminiModel}... (${elapsedSec}s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(aiState.loadingLabel, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { viewModel.cancelAiRequest() }) {
                                Text("Cancel", color = ClinicalPalette.criticalFg, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Error Display
                (aiState.error ?: voiceError)?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                when (activeMode) {
                    0 -> {
                        // ==================== BILINGUAL VOICE DICTATION ====================
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    "Arabic + English Ward Voice Command",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Speak naturally in Egyptian Arabic with English medical terms. Mention the room number or patient name and exact times — you can even dictate multiple rooms in one recording!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Live Audio Waveform Visualizer
                                Row(
                                    modifier = Modifier.height(48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    waveBars.forEach { level ->
                                        val barH = if (isRecording) (10 + level * 36).dp else 8.dp
                                        Box(
                                            modifier = Modifier
                                                .width(6.dp)
                                                .height(barH)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    if (isRecording) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                        )
                                    }
                                }

                                if (isRecording) {
                                    val mins = recordSeconds / 60
                                    val secs = recordSeconds % 60
                                    Text(
                                        text = "Recording %02d:%02d — Tap Stop to Extract".format(mins, secs),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ClinicalPalette.criticalFg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Big Record / Stop Mic Button
                                Surface(
                                    onClick = {
                                        if (!isRecording) {
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPerm) {
                                                recorder.startRecording().fold(
                                                    onSuccess = {
                                                        isRecording = true
                                                        voiceError = null
                                                    },
                                                    onFailure = { voiceError = it.message }
                                                )
                                            } else {
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        } else {
                                            isRecording = false
                                            recorder.stopRecordingAndReadBytes().fold(
                                                onSuccess = { bytes ->
                                                    if (bytes.isNotEmpty()) {
                                                        viewModel.processVoiceDictation(bytes, focusRoomNumber)
                                                    } else {
                                                        voiceError = "Recording was empty — try holding slightly longer."
                                                    }
                                                },
                                                onFailure = { voiceError = it.message }
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (isRecording) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                            contentDescription = if (isRecording) "Stop Recording" else "Start Recording",
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                }

                                if (isRecording) {
                                    TextButton(onClick = {
                                        isRecording = false
                                        recorder.cancelRecording()
                                    }) { Text("Cancel Recording") }
                                }
                            }
                        }

                        // Practical Examples Box
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Examples you can say naturally:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "• \"غرفة 501 عم أحمد ضغطه 160 على 95 والـ SpO2 أربعة وتسعين والجلاسكو 15، كلمت دكتور خالد الساعة 3 قال ندي Lasix 40mg IV once ونعمل Troponin ونتابع الضغط بعد ساعة\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "• \"غرفة 504 طارق طلع من العمليات الساعة اتنين ونص الضهر، والدكتور كتب Ceftriaxone 1g IV q12h و Perfalgan q8h في الـ Drug Sheet\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "• \"غرفة 506 أخد كيس دم من الساعة 4 لحد الساعة 6 ونص من غير أي complications\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    1 -> {
                        // ==================== HANDWRITTEN PAPER HANDOVER / ORDER SCANNER ====================
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "Handwritten Paper Handover & Sheet Scanner",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Snap 1 or multiple pages of the previous doctor's handover sheet, surgeon Post-Op orders, or messy handwritten notes. AI reads every detail and flags any unclear handwriting for your confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilledTonalButton(
                                        onClick = {
                                            runCatching {
                                                val uri = ImagePrepHelper.createCameraCaptureUri(context)
                                                pendingCameraUriStr = uri.toString()
                                                cameraLauncher.launch(uri)
                                            }.onFailure { err ->
                                                voiceError = if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic)
                                                    "تعذر فتح الكاميرا — جرب الاختيار من المعرض (${err.localizedMessage ?: "Camera"})"
                                                else "Could not open camera — try Gallery (${err.localizedMessage ?: "Camera"})"
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Capture Page")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("From Gallery")
                                    }
                                }

                                // Optional context note for the AI (e.g. "ورقة دخول غرفة 615" or leave empty)
                                val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
                                OutlinedTextField(
                                    value = paperNote,
                                    onValueChange = { paperNote = it },
                                    label = {
                                        Text(
                                            if (ar) "ملاحظة اختيارية للـ AI عن الورقة (اختياري)"
                                            else "Optional note about this sheet (optional)"
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            if (ar) "مثال: ورقة دخول غرفة 615 / تحاليل د. خالد / أوامر بعد العملية..."
                                            else "e.g. Room 615 admission / Dr. Khaled labs / Post-Op orders..."
                                        )
                                    },
                                    minLines = 1,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val formHints = if (ar) {
                                        listOf("ورقة تسليم SBAR", "تعليمات الطبيب", "ورقة دخول", "تحاليل / أشعة", "طلب دم / تذكرة مخدر")
                                    } else {
                                        listOf("SBAR Handover", "Doctor's Orders", "Admission Sheet", "Labs / Radiology", "Blood / Narcotic")
                                    }
                                    formHints.forEach { hint ->
                                        FilterChip(
                                            selected = paperNote.contains(hint, ignoreCase = true),
                                            onClick = {
                                                paperNote = if (paperNote.isBlank()) hint
                                                else if (paperNote.contains(hint, ignoreCase = true)) {
                                                    paperNote.replace(hint, "").trim(' ', '•', '-')
                                                } else "$paperNote • $hint"
                                            },
                                            label = { Text(hint, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                if (scannedUris.isNotEmpty()) {
                                    Text(
                                        "${scannedUris.size} page(s) ready for precision OCR:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    scannedUris.forEachIndexed { idx, uri ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Page ${idx + 1} (${uri.lastPathSegment?.takeLast(22) ?: "Image"})", style = MaterialTheme.typography.bodySmall)
                                                IconButton(onClick = { scannedUris.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                    Button(
                                        enabled = !aiState.isLoading,
                                        onClick = {
                                            viewModel.scanHandwrittenSheetUris(
                                                uris = scannedUris.toList(),
                                                focusRoomNumber = focusRoomNumber,
                                                doctorNote = paperNote.trim()
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Analyze ${scannedUris.size} Sheet(s) with High-Precision AI")
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // ==================== PASTE / TYPE CLINICAL HANDOVER TEXT ====================
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Paste WhatsApp Handover or Quick Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = manualText,
                                    onValueChange = { manualText = it },
                                    label = { Text("Arabic / English clinical notes...") },
                                    placeholder = { Text("e.g. Room 501 BP 150/90 GCS 15, gave Perfalgan 1g IV once @14:15, pending CBC...") },
                                    minLines = 5,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    enabled = manualText.isNotBlank() && !aiState.isLoading,
                                    onClick = { viewModel.processClinicalTextNote(manualText, focusRoomNumber) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract Structured Orders & Events")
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

/**
 * Mandatory Physician Verification UI ("حياة بني آدمين"):
 * Shows verbatim transcript / OCR text, highlights LOW_VERIFY handwriting warnings in red/amber,
 * lets the doctor fix room numbers or uncheck any room before committing into Room DB!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiClinicalVerificationPanel(
    extraction: AiExtractionResult,
    activeFloorCharts: List<com.andalushospital.warddoctor.data.model.PatientFullChart>,
    onConfirmApply: (List<AiRoomUpdate>) -> Unit,
    onDiscard: () -> Unit
) {
    val editableUpdates = remember(extraction) { mutableStateListOf(*extraction.roomUpdates.toTypedArray()) }
    val selectedRoomFlags = remember(extraction) { mutableStateListOf(*Array(extraction.roomUpdates.size) { true }) }
    val activeByRoom = remember(activeFloorCharts) { activeFloorCharts.associateBy { it.patient.roomNumber } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Patient Safety Banner
        Surface(
            color = ClinicalPalette.watchBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = ClinicalPalette.watchFg)
                Column {
                    Text(
                        "Doctor Verification Required Before Saving",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ClinicalPalette.watchFg
                    )
                    Text(
                        "Review every room number, drug dose, lab order, and timestamp carefully. Items flagged in RED/AMBER had unclear handwriting or audio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ClinicalPalette.watchFg
                    )
                }
            }
        }

        // Transcript / Verbatim Sheet Readback
        if (extraction.transcriptOrOcrSummary.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (extraction.sourceMode == "VOICE_DICTATION") "Verbatim Voice Transcript" else "Verbatim Paper Sheet Readback",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(extraction.transcriptOrOcrSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Global Warnings
        if (extraction.globalWarnings.isNotEmpty()) {
            Surface(
                color = ClinicalPalette.criticalBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Handwriting / Audio Alerts:", style = MaterialTheme.typography.labelLarge, color = ClinicalPalette.criticalFg, fontWeight = FontWeight.Bold)
                    extraction.globalWarnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.criticalFg)
                    }
                }
            }
        }

        if (editableUpdates.isEmpty()) {
            Text(
                "No structured room updates were extracted. Check the transcript above or try a clearer photo/recording.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Extracted Room Cards
        editableUpdates.forEachIndexed { idx, update ->
            val matchedChart = update.roomNumber?.let { activeByRoom[it] }
            val needsCheck = update.needsVerification
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(
                    if (needsCheck) 1.6.dp else 1.dp,
                    if (needsCheck) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = selectedRoomFlags.getOrElse(idx) { true },
                            onCheckedChange = { if (idx < selectedRoomFlags.size) selectedRoomFlags[idx] = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Room ${update.roomNumber ?: "???"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                ClinicalPill(
                                    text = if (matchedChart != null) "MATCHED: ${matchedChart.patient.fullName}" else "NEW ADMISSION",
                                    containerColor = if (matchedChart != null) ClinicalPalette.stableBg else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (matchedChart != null) ClinicalPalette.stableFg else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (needsCheck) {
                                Text(
                                    update.warningNote ?: "Verify unclear detail(s) below before saving",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ClinicalPalette.criticalFg
                                )
                            }
                        }
                        // Inline editable room number box!
                        OutlinedTextField(
                            value = update.roomNumber?.toString() ?: "",
                            onValueChange = { raw ->
                                val num = raw.filter { it.isDigit() }.take(4).toIntOrNull()
                                editableUpdates[idx] = update.copy(roomNumber = num)
                            },
                            label = { Text("Room") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(86.dp)
                        )
                    }

                    // Demographics / Diagnosis / Timestamps summary
                    val metaParts = buildList {
                        update.patientName?.takeIf { it.isNotBlank() }?.let { add("Name: $it") }
                        update.specialty?.takeIf { it.isNotBlank() }?.let { add("Cat: $it") }
                        if (update.isPostIcu == true) add("POST-ICU")
                        update.attendingDoctor?.takeIf { it.isNotBlank() }?.let { add("Dr: $it") }
                        update.diagnosis?.takeIf { it.isNotBlank() }?.let { add("Dx: $it") }
                        update.admittedTime?.takeIf { it.isNotBlank() }?.let { add("Admitted @$it") }
                        update.sentToOrTime?.takeIf { it.isNotBlank() }?.let { add("To OR @$it") }
                        update.returnedFromOrTime?.takeIf { it.isNotBlank() }?.let { add("From OR @$it") }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(metaParts.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    }

                    // Vitals
                    update.vitals?.let { v ->
                        val vText = v.summaryLine()
                        if (vText.isNotBlank()) {
                            Surface(
                                color = if (v.needsVerification) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Vitals: $vText", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    v.warningNote?.let { Text("⚠️ $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg) }
                                }
                            }
                        }
                    }

                    // Medications
                    if (update.medications.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Medications (${update.medications.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        update.medications.forEach { m ->
                            val isOnce = m.sheetType.contains("ONCE", true)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (m.needsVerification) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(8.dp)
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ClinicalPill(
                                        if (isOnce) "ONCE SHEET" else "DRUG SHEET",
                                        if (isOnce) ClinicalPalette.watchBg else MaterialTheme.colorScheme.primaryContainer,
                                        if (isOnce) ClinicalPalette.watchFg else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        "${m.drugName} ${m.dose} ${m.route} ${m.frequency}" +
                                            (m.givenTime?.let { " @$it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (m.verbatimText.isNotBlank()) {
                                    Text("Paper text: \"${m.verbatimText}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                m.warningNote?.let {
                                    Text("⚠️ VERIFY: $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Orders (Lab / Rad / Blood / Consult)
                    if (update.orders.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Orders (${update.orders.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        update.orders.forEach { o ->
                            val timeSpan = buildString {
                                if (!o.startedTime.isNullOrBlank()) {
                                    append(" [${o.startedTime}")
                                    if (!o.endedTime.isNullOrBlank()) append(" → ${o.endedTime}")
                                    append("]")
                                } else if (!o.orderedTime.isNullOrBlank()) {
                                    append(" @${o.orderedTime}")
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (o.needsVerification) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    "[${o.category}] ${o.title}$timeSpan",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (o.resultSummary.isNotBlank()) {
                                    Text("Result: ${o.resultSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                o.warningNote?.let {
                                    Text("⚠️ VERIFY: $it", style = MaterialTheme.typography.labelSmall, color = ClinicalPalette.criticalFg)
                                }
                            }
                        }
                    }

                    // Events & Doctor Calls
                    if (update.events.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Events & Doctor Contacts (${update.events.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        update.events.forEach { ev ->
                            val t = buildString {
                                if (!ev.eventTime.isNullOrBlank()) {
                                    append("[${ev.eventTime}")
                                    if (!ev.endTime.isNullOrBlank()) append("→${ev.endTime}")
                                    append("] ")
                                }
                            }
                            Text(
                                "• $t${ev.title}" +
                                    (if (ev.contactedPerson.isNotBlank()) " — ${ev.contactedPerson}" else "") +
                                    (if (ev.doctorResponse.isNotBlank()) ": ${ev.doctorResponse}" else ""),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    // Safe Edits / Stops / Order Updates preview (clearly highlighted!)
                    if (update.overwriteExistingFields) {
                        ClinicalPill("✏️ EDIT EXISTING CHART FIELDS", ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                    }
                    if (update.medicationsToStop.isNotEmpty()) {
                        Surface(color = ClinicalPalette.criticalBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("🛑 STOP MEDICATION(S):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ClinicalPalette.criticalFg)
                                update.medicationsToStop.forEach { s ->
                                    Text("• Stop: $s", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.criticalFg)
                                }
                            }
                        }
                    }
                    if (update.medicationEdits.isNotEmpty()) {
                        Surface(color = ClinicalPalette.watchBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("✏️ MODIFY MEDICATION(S):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ClinicalPalette.watchFg)
                                update.medicationEdits.forEach { e ->
                                    val changes = listOfNotNull(e.newDose, e.newRoute, e.newFrequency).joinToString(" ")
                                    Text("• ${e.drugNameMatch} → $changes", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.watchFg)
                                }
                            }
                        }
                    }
                    if (update.orderUpdates.isNotEmpty()) {
                        Surface(color = ClinicalPalette.stableBg.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("✅ UPDATE EXISTING ORDER(S):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ClinicalPalette.stableFg)
                                update.orderUpdates.forEach { ou ->
                                    val detail = listOfNotNull(
                                        ou.resultSummary?.takeIf { it.isNotBlank() }?.let { "Result: $it" },
                                        ou.consultCallOutcome?.takeIf { it.isNotBlank() },
                                        ou.consultExpectedVisit?.takeIf { it.isNotBlank() }?.let { "ETA $it" },
                                        ou.endedTime?.takeIf { it.isNotBlank() }?.let { "Ended @$it" }
                                    ).joinToString(" • ")
                                    Text("• ${ou.orderTitleMatch}: $detail", style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.stableFg)
                                }
                            }
                        }
                    }
                    if (update.completeTasksMatching.isNotEmpty()) {
                        Text(
                            "✓ Mark task(s) done: ${update.completeTasksMatching.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClinicalPalette.stableFg
                        )
                    }

                    // Tasks / Follow-Ups
                    if (update.tasks.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Follow-Up Reminders (${update.tasks.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        update.tasks.forEach { t ->
                            Text(
                                "• ${t.title}" + (t.dueInMinutes?.let { " (in ${it}m)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Confirm & Apply Bar
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                Text("Discard")
            }
            val validSelected = editableUpdates.filterIndexed { i, u ->
                selectedRoomFlags.getOrElse(i) { true } && u.roomNumber != null
            }
            Button(
                enabled = validSelected.isNotEmpty(),
                onClick = { onConfirmApply(validSelected) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1.7f)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Confirm & Apply (${validSelected.size})")
            }
        }
    }
}
