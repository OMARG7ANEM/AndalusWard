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
import androidx.compose.foundation.layout.PaddingValues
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
    val doctors by viewModel.doctors.collectAsState()
    val savedConsultantSchedule by viewModel.savedConsultantSchedule.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    var isOnline by remember { mutableStateOf(com.andalushospital.warddoctor.ai.AiNetworkStack.isNetworkAvailable(context)) }
    LaunchedEffect(Unit) {
        isOnline = com.andalushospital.warddoctor.ai.AiNetworkStack.isNetworkAvailable(context)
        if (isOnline) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.andalushospital.warddoctor.ai.ResilientAiDns.prefetchAiHosts()
            }
        }
    }

    var activeMode by rememberSaveable(initialMode) { mutableIntStateOf(initialMode.coerceIn(0, 2)) } // 0 = Voice, 1 = Paper Scanner, 2 = Text
    var consultFocusMode by rememberSaveable { mutableStateOf(false) }
    val scannedUris = remember { mutableStateListOf<Uri>() }
    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    var paperNote by rememberSaveable { mutableStateOf("") }
    var manualText by remember { mutableStateOf("") }

    // Voice recorder state with smooth 24-bar amplitude history
    val recorder = remember { VoiceRecorderHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    val waveBars = remember { mutableStateListOf(*Array(24) { 0.22f }) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { recorder.cancelRecording() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            var ticks = 0
            while (isRecording) {
                delay(75)
                ticks++
                if (ticks % 13 == 0) recordSeconds++
                val amp = recorder.getNormalizedAmplitude()
                if (waveBars.isNotEmpty()) waveBars.removeAt(0)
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

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        scannedUris.addAll(uris)
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            scannedUris.add(uri)
        }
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
                if (!isOnline) {
                    val arNet = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
                    Surface(
                        onClick = { isOnline = com.andalushospital.warddoctor.ai.AiNetworkStack.isNetworkAvailable(context) },
                        color = ClinicalPalette.watchBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ClinicalPalette.watchFg, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (arNet) "لا يوجد اتصال بالإنترنت حالياً — تأكد من الشبكة ثم اضغط للتحديث"
                                else "Device appears offline — check Wi-Fi/cellular data, then tap to recheck",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ClinicalPalette.watchFg
                            )
                        }
                    }
                }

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
                    // Keep thumbnail previews visible during verification so doctor can zoom original paper side-by-side!
                    if (scannedUris.isNotEmpty()) {
                        com.andalushospital.warddoctor.ui.components.ImageThumbnailPreviewRow(
                            uris = scannedUris,
                            onRemoveAt = null
                        )
                    }
                    com.andalushospital.warddoctor.ui.components.OrganizedAiConfirmationPanel(
                        extraction = extraction,
                        activeFloorCharts = charts,
                        doctors = doctors,
                        savedConsultantSchedule = savedConsultantSchedule,
                        chatTurns = aiState.chatTurns,
                        isRefiningOrAuditing = aiState.isRefiningOrAuditing || aiState.isLoading,
                        onAudit120 = { currentDraft ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.reVerifyCurrentExtraction(currentDraft)
                        },
                        onSendChatRefinement = { instruction, currentDraft ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.chatRefineCurrentExtraction(instruction, currentDraft)
                        },
                        onToast = { viewModel.showMessage(it) },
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

                androidx.compose.animation.AnimatedContent(
                    targetState = activeMode,
                    label = "ai_mode_transition"
                ) { modeTab ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (modeTab) {
                            0 -> {
                                // ==================== PIXELPLAYER EXPRESSIVE VOICE STUDIO ====================
                                com.andalushospital.warddoctor.ui.components.ExpressiveVoiceStudioCard(
                                    isRecording = isRecording,
                                    recordSeconds = recordSeconds,
                                    waveBars = waveBars,
                                    consultFocusMode = consultFocusMode,
                                    onConsultFocusChange = { consultFocusMode = it },
                                    onToggleRecord = {
                                        if (!isRecording) {
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPerm) {
                                                recorder.startRecording().fold(
                                                    onSuccess = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            recorder.stopRecordingAndReadBytes().fold(
                                                onSuccess = { bytes ->
                                                    if (bytes.isNotEmpty()) {
                                                        viewModel.processVoiceDictation(
                                                            audioBytes = bytes,
                                                            focusRoomNumber = focusRoomNumber,
                                                            consultFocusMode = consultFocusMode
                                                        )
                                                    } else {
                                                        voiceError = "Recording was empty — try holding slightly longer."
                                                    }
                                                },
                                                onFailure = { voiceError = it.message }
                                            )
                                        }
                                    },
                                    onCancelRecord = {
                                        isRecording = false
                                        recorder.cancelRecording()
                                    }
                                )

                                // Practical Examples Box
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            if (consultFocusMode) "أمثلة تسجيل طلب عرض للواتساب:" else "Examples you can say naturally:",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (consultFocusMode) {
                                            Text(
                                                "• \"محتاج عرض باطنة لغرفة 612\" ← يفتحلك استشاريي الباطنة اليوم بالترتيب بأرقامهم ويجهزلك صيغة الجروب!",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "• \"مطلوب عرض قلب وعمل إيكو قبل العملية لغرفة 604 هدى مصطفى وكلمت دكتور أمجد لبيب وقال هيمر خلال ساعة\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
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
                                        }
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
                                    shape = RoundedCornerShape(24.dp),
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
                                            if (ar) "اختر نوع الورقة (أو اتركه كشف تلقائي) — مهارات مستشفى الأندلس المدمجة تمنع الخلط بين الاستشاري والنائب وتفهم الخط الصعب."
                                            else "Pick a Paper Skill (or leave Auto-Detect) — built-in Al-Andalus form rules prevent mixing up Consultant, Resident & messy cursive handwriting.",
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
                                                shape = RoundedCornerShape(14.dp),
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

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1.22f)
                                            ) {
                                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Capture Page", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1.0f)
                                            ) {
                                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Gallery", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(0.65f)
                                            ) {
                                                Text("PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }

                                        // Optional context note for the AI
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
                                            shape = RoundedCornerShape(14.dp),
                                            minLines = 1,
                                            maxLines = 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        // REAL CROPPED IMAGE / PDF THUMBNAIL PREVIEW GALLERY + PINCH-TO-ZOOM!
                                        if (scannedUris.isNotEmpty()) {
                                            com.andalushospital.warddoctor.ui.components.ImageThumbnailPreviewRow(
                                                uris = scannedUris,
                                                onRemoveAt = { idx ->
                                                    if (idx in scannedUris.indices) scannedUris.removeAt(idx)
                                                }
                                            )
                                            Button(
                                                enabled = !aiState.isLoading,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    viewModel.scanHandwrittenSheetUris(
                                                        uris = scannedUris.toList(),
                                                        focusRoomNumber = focusRoomNumber,
                                                        doctorNote = paperNote.trim(),
                                                        paperSkill = selectedPaperSkill
                                                    )
                                                },
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(50.dp)
                                            ) {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Analyze ${scannedUris.size} Sheet(s) with High-Precision AI", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            2 -> {
                                // ==================== PASTE / TYPE CLINICAL HANDOVER TEXT ====================
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Paste WhatsApp Handover or Quick Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        OutlinedTextField(
                                            value = manualText,
                                            onValueChange = { manualText = it },
                                            label = { Text("Arabic / English clinical notes...") },
                                            placeholder = { Text("e.g. Room 501 BP 150/90 GCS 15, gave Perfalgan 1g IV once @14:15, pending CBC...") },
                                            shape = RoundedCornerShape(16.dp),
                                            minLines = 5,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            enabled = manualText.isNotBlank() && !aiState.isLoading,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.processClinicalTextNote(manualText, focusRoomNumber)
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Extract Structured Orders & Events", fontWeight = FontWeight.Bold)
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

