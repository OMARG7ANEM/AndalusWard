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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.andalushospital.warddoctor.ui.components.ActiveAiProviderBar
import com.andalushospital.warddoctor.ui.components.AiActionableErrorCard
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.ModelThinkingExpandableCard
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlinx.coroutines.delay

/**
 * Multi-Provider Clinical AI Hub (Groq, Gemini, OpenRouter, Mistral, Custom)
 * with Real-Time Expandable Model Thinking & Automatic Failover.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    viewModel: WardViewModel,
    focusRoomNumber: Int?,
    initialMode: Int = 0,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    var activeMode by rememberSaveable(initialMode) { mutableIntStateOf(initialMode.coerceIn(0, 2)) } // 0 = Voice, 1 = Paper Scanner, 2 = Text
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
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                // 1-Tap Active AI Provider Bar (or compact 30s Free Setup CTA if unconfigured)
                ActiveAiProviderBar(
                    prefs = prefs,
                    onSelectProvider = { prov ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setActiveAiProvider(prov)
                    },
                    onOpenAiSettings = onOpenAiSettings
                )

                // If we have an AI Extraction awaiting Physician Verification, display Thinking Accordion + Ultra-Organized Confirmation Box!
                if (extraction != null) {
                    ModelThinkingExpandableCard(
                        aiState = aiState,
                        onCancel = { viewModel.cancelAiRequest() },
                        defaultExpandedWhenIdle = false
                    )
                    com.andalushospital.warddoctor.ui.components.OrganizedAiConfirmationPanel(
                        extraction = extraction,
                        activeFloorCharts = charts,
                        onConfirmApply = { verifiedUpdates ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.applyVerifiedAiUpdates(verifiedUpdates, extraction.sourceMode)
                            onBack()
                        },
                        onDiscard = { viewModel.clearAiReview() }
                    )
                } else {

                // Compact Gemini 4 Thinking Depth Control (LOW / MEDIUM / HIGH) so Helium & Hydrogen stay fast without stalling!
                if (prefs.hasAiConfigured && prefs.effectiveActiveProvider == com.andalushospital.warddoctor.ai.AiProvider.GEMINI) {
                    com.andalushospital.warddoctor.ui.components.AiThinkingDepthBar(
                        selectedDepth = prefs.aiThinkingDepth,
                        onSelectDepth = { depth ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setAiThinkingDepth(depth)
                        }
                    )
                }

                // Live Expandable Model Thinking & Step Trace Card (always visible while running or after a trace/error!)
                ModelThinkingExpandableCard(
                    aiState = aiState,
                    onCancel = { viewModel.cancelAiRequest() },
                    defaultExpandedWhenIdle = !aiState.error.isNullOrBlank()
                )

                // Actionable Error Card with expandable raw technical details, 1-tap Copy Error, Retry Fast (LOW), and Try Next Provider!
                (aiState.error ?: voiceError)?.let { err ->
                    AiActionableErrorCard(
                        errorText = err,
                        technicalErrorLog = if (aiState.error != null) aiState.technicalErrorLog else null,
                        prefs = prefs,
                        canRetry = aiState.canRetryLastRequest && aiState.error != null,
                        onRetryNextProvider = { nextProv ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.retryLastAiWithProvider(nextProv)
                        },
                        onRetryLowDepth = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.retryLastAiWithLowDepth()
                        },
                        onOpenSettings = onOpenAiSettings
                    )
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
                        val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
                        var selectedPaperSkillId by rememberSaveable {
                            mutableStateOf(com.andalushospital.warddoctor.ai.HospitalPaperSkill.AUTO_DETECT.id)
                        }
                        val selectedPaperSkill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.fromId(selectedPaperSkillId)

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
                                    if (ar) "اختر نوع الورقة (أو اتركه كشف تلقائي) — مهارات مستشفى الأندلس المدمجة تمنع الخلط بين الاستشاري والنائب والطبيب المُسلِّم."
                                    else "Pick a Paper Skill (or leave Auto-Detect) — built-in Al-Andalus form rules prevent mixing up Consultant, Resident & Shift Handover doctors.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // 1-Tap Al-Andalus Hospital Paper Skill Selector Chips
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (ar) "مهارة قراءة الورقة (Paper Skill):" else "Hospital Paper Skill:",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    androidx.compose.foundation.lazy.LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(com.andalushospital.warddoctor.ai.HospitalPaperSkill.entries.size) { idx ->
                                            val skill = com.andalushospital.warddoctor.ai.HospitalPaperSkill.entries[idx]
                                            FilterChip(
                                                selected = selectedPaperSkill == skill,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedPaperSkillId = skill.id
                                                },
                                                label = {
                                                    Text(
                                                        text = if (ar) skill.labelAr else skill.labelEn,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (selectedPaperSkill == skill) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (ar) selectedPaperSkill.shortHintAr else selectedPaperSkill.shortHintEn,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilledTonalButton(
                                        onClick = {
                                            runCatching {
                                                val uri = ImagePrepHelper.createCameraCaptureUri(context)
                                                pendingCameraUriStr = uri.toString()
                                                cameraLauncher.launch(uri)
                                            }.onFailure { err ->
                                                voiceError = if (ar)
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
                                OutlinedTextField(
                                    value = paperNote,
                                    onValueChange = { paperNote = it },
                                    label = {
                                        Text(
                                            if (ar) "ملاحظة للذكاء الاصطناعي عن الورقة (اختياري)"
                                            else "Note for AI about this sheet (optional)"
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            if (ar) "مثال: غرفة 615 / حالة أ.د هاني الصادق / أوامر بعد العملية..."
                                            else "e.g. Room 615 / Dr. Hany case / Post-Op orders..."
                                        )
                                    },
                                    minLines = 1,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )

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
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Page ${idx + 1} (${uri.lastPathSegment?.takeLast(22) ?: "Image"})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(onClick = { scannedUris.removeAt(idx) }, modifier = Modifier.size(48.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(20.dp))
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
                                                doctorNote = paperNote.trim(),
                                                paperSkill = selectedPaperSkill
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

