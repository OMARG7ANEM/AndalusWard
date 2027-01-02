package com.andalushospital.warddoctor.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Switch
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiProvider
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.ColorPalettePref
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.ThemeModePref
import com.andalushospital.warddoctor.data.prefs.WardSessionPrefs
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.AddCustomOptionDialog
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.ModelThinkingExpandableCard
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Complete Hospital & Clinical Customization + Multi-Provider Free Clinical AI Setup + Theme + Demo Data Controls.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsAndCustomizationScreen(
    viewModel: WardViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val floors by viewModel.floors.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    var hospitalName by remember(prefs.hospitalName) { mutableStateOf(prefs.hospitalName) }
    var doctorName by remember(prefs.doctorName) { mutableStateOf(prefs.doctorName) }

    var editingProvider by remember(prefs.effectiveActiveProvider) { mutableStateOf(prefs.effectiveActiveProvider) }
    val activeProviderSlot = prefs.slotFor(editingProvider)
    var apiKey by remember(editingProvider, activeProviderSlot.apiKey) { mutableStateOf(activeProviderSlot.apiKey) }
    var selectedModel by remember(editingProvider, activeProviderSlot.model) { mutableStateOf(activeProviderSlot.effectiveModel) }
    var customBaseUrl by remember(editingProvider, activeProviderSlot.baseUrl) { mutableStateOf(activeProviderSlot.baseUrl) }
    var showApiKeyPlain by remember { mutableStateOf(false) }
    var showAllFetchedModels by remember(editingProvider) { mutableStateOf(false) }

    var editingFloor by remember { mutableStateOf<FloorConfigEntity?>(null) }
    var showAddFloor by remember { mutableStateOf(false) }
    var selectedOptionType by remember { mutableStateOf(CustomOptionType.SPECIALTY) }
    var showAddOptionDialog by remember { mutableStateOf(false) }
    var showClearDemoConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // PixelPlayer Expressive Header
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
                onClick = onBack,
                circular = true
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "AI Key • Theme • Hospital Floors • Alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // ==================== 0. LANGUAGE & MIXED ARABIC/ENGLISH TEXT ====================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = CardExpressiveShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "App Language • لغة التطبيق",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (prefs.appLanguage == "ar")
                            "واجهة عربية بالكامل مع بقاء المصطلحات الطبية والأدوية بالإنجليزي. الكتابة المختلطة (عربي + إنجليزي) مدعومة تلقائياً في كل الخانات."
                        else
                            "Switch between Arabic (with English medical terms) and English anytime. Mixed Arabic + English text input is supported automatically everywhere.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpressiveConnectedToggleRow(
                        labels = listOf("العربية (مصطلحات إنجليزي)", "English"),
                        selectedIndex = if (prefs.appLanguage == "ar") 0 else 1,
                        onSelect = { idx -> viewModel.setAppLanguage(if (idx == 0) "ar" else "en") }
                    )
                }
            }

            // ==================== 1. MULTI-PROVIDER FREE CLINICAL AI SETUP ====================
            val ar = L10n.isArabic
            val configuredSlots = prefs.configuredProviderSlots()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = CardExpressiveShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                if (ar) "الذكاء الاصطناعي المجاني (متعدد المزوّدين)"
                                else "Free Clinical AI (Multi-Provider)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (configuredSlots.isNotEmpty()) {
                            ClinicalPill(
                                text = if (ar) "${configuredSlots.size} مفعّل ✓" else "${configuredSlots.size} Active ✓",
                                containerColor = ClinicalPalette.stableBg,
                                contentColor = ClinicalPalette.stableFg
                            )
                        }
                    }

                    Text(
                        if (ar) "أضف Groq (أسرع 1–2 ثانية ومجاني) مع Gemini أو OpenRouter أو Mistral — لو مزوّد بطّأ أو عليه ضغط، التطبيق يحوّل للبديل تلقائياً!"
                        else "Add Groq (fastest 1–2s, free) alongside Gemini, OpenRouter, or Mistral — if any server is busy (503), the app fails over automatically!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Horizontal Provider Selector Pills (zero clutter, green checkmark for configured providers)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProvider.entries.forEach { prov ->
                            val isConfigured = prefs.slotFor(prov).isConfigured
                            val isSelected = editingProvider == prov
                            val isPrimary = prefs.effectiveActiveProvider == prov && isConfigured
                            FilterChip(
                                selected = isSelected,
                                onClick = { editingProvider = prov },
                                leadingIcon = if (isConfigured) {
                                    {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isPrimary) ClinicalPalette.stableFg else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = if (ar) prov.labelAr else prov.labelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            )
                        }
                    }

                    // Selected Provider Benefit + 1-Tap Free Key Signup Link
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (ar) editingProvider.benefitAr else editingProvider.benefitEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (editingProvider.keySignupUrl.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(editingProvider.keySignupUrl))
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (ar) "احصل على مفتاح ${editingProvider.shortName} المجاني في 30 ثانية"
                                        else "Get Free ${editingProvider.shortName} API Key (30s)"
                                    )
                                }
                            }
                        }
                    }

                    if (editingProvider == AiProvider.CUSTOM) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                Triple("NVIDIA NIM (مجاني ~40/د)", "https://integrate.api.nvidia.com/v1", "qwen/qwen4-35b-a3b"),
                                Triple("GitHub Models (مجاني)", "https://models.github.ai/inference", "openai/gpt-4.1"),
                                Triple("Ollama محلي (بلا حدود)", "http://192.168.1.10:11434/v1", "qwen2.5vl:7b")
                            ).forEach { (chipLabel, baseUrlPreset, modelPreset) ->
                                FilterChip(
                                    selected = customBaseUrl.equals(baseUrlPreset, ignoreCase = true),
                                    onClick = {
                                        customBaseUrl = baseUrlPreset
                                        selectedModel = modelPreset
                                    },
                                    label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customBaseUrl,
                            onValueChange = { customBaseUrl = it.trim() },
                            label = { Text(if (ar) "رابط API الأساسي (OpenAI Compatible)" else "OpenAI-Compatible Base URL") },
                            placeholder = { Text("https://integrate.api.nvidia.com/v1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(if (ar) "مفتاح ${editingProvider.shortName} API" else "${editingProvider.shortName} API Key") },
                        placeholder = { Text(editingProvider.keyPlaceholder) },
                        visualTransformation = if (showApiKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showApiKeyPlain = !showApiKeyPlain }) {
                                Text(if (showApiKeyPlain) "Hide" else "Show")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (ar) "الموديل السريع الموصى به" else "Recommended Fast Model", style = MaterialTheme.typography.labelLarge)
                        TextButton(
                            enabled = apiKey.isNotBlank() && !aiState.isLoading,
                            onClick = { viewModel.fetchProviderModels(editingProvider, apiKey, customBaseUrl) }
                        ) { Text(if (ar) "جلب موديلات حسابي" else "Fetch My Models") }
                    }

                    // Clean 3-4 curated preset chips (no 10-chip sprawl!) + optional expandable extra fetched models
                    if (editingProvider.presetModels.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            editingProvider.presetModels.forEach { preset ->
                                FilterChip(
                                    selected = selectedModel == preset.id,
                                    onClick = { selectedModel = preset.id },
                                    label = {
                                        Text(
                                            if (ar) preset.labelAr else preset.labelEn,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }

                    val fetchedForProvider = aiState.availableModelsByProvider[editingProvider].orEmpty()
                        .filter { id -> editingProvider.presetModels.none { it.id == id } }
                    if (fetchedForProvider.isNotEmpty()) {
                        TextButton(onClick = { showAllFetchedModels = !showAllFetchedModels }) {
                            Text(
                                if (showAllFetchedModels) {
                                    if (ar) "إخفاء الموديلات الإضافية ▴" else "Hide Extra Models ▴"
                                } else {
                                    if (ar) "عرض باقي الموديلات المتاحة (${fetchedForProvider.size}) ▾"
                                    else "Show ${fetchedForProvider.size} More Account Models ▾"
                                }
                            )
                        }
                        if (showAllFetchedModels) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                fetchedForProvider.take(10).forEach { id ->
                                    FilterChip(
                                        selected = selectedModel == id,
                                        onClick = { selectedModel = id },
                                        label = { Text(id, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = selectedModel,
                        onValueChange = { selectedModel = it.trim() },
                        label = { Text(if (ar) "اسم الموديل النشط" else "Active Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (editingProvider == AiProvider.GEMINI) {
                        com.andalushospital.warddoctor.ui.components.AiThinkingDepthBar(
                            selectedDepth = prefs.aiThinkingDepth,
                            onSelectDepth = { viewModel.setAiThinkingDepth(it) }
                        )
                        GeminiMultiAccountAndQuotaCard(
                            prefs = prefs,
                            discoveredModels = aiState.availableModels,
                            quotaRefreshTick = aiState.quotaRefreshTick,
                            showApiKeyPlain = showApiKeyPlain,
                            onAddAccount = { label, key -> viewModel.addGeminiKeyProfile(label, key) },
                            onPromoteAccount = { id -> viewModel.promoteGeminiKeyProfile(id) },
                            onRemoveAccount = { id -> viewModel.removeGeminiKeyProfile(id) },
                            onSelectPolicy = { pol -> viewModel.setGeminiQuotaFallbackPolicy(pol) },
                            onResetQuotaCounters = { viewModel.resetLocalQuotaCounters() }
                        )
                    }

                    val isTestingThis = aiState.isLoading && aiState.isTestingConnection
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                viewModel.saveProviderConfig(
                                    provider = editingProvider,
                                    apiKey = apiKey,
                                    model = selectedModel,
                                    baseUrl = customBaseUrl,
                                    makeActive = true
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (ar) "حفظ وتفعيل" else "Save & Use") }

                        if (isTestingThis) {
                            OutlinedButton(
                                onClick = { viewModel.cancelAiRequest() },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        } else {
                            FilledTonalButton(
                                enabled = apiKey.isNotBlank() && !aiState.isLoading,
                                onClick = {
                                    viewModel.saveProviderConfig(editingProvider, apiKey, selectedModel, customBaseUrl, makeActive = true)
                                    viewModel.testProviderConnection(editingProvider, apiKey, selectedModel, customBaseUrl)
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (ar) "اختبار سريع" else "Quick Test")
                            }
                        }
                    }

                    // Live expandable test trace so doctor sees every step during test (never blind waiting!)
                    if (aiState.isTestingConnection || (aiState.stepLog.isNotEmpty() && aiState.activeProvider == editingProvider)) {
                        ModelThinkingExpandableCard(
                            aiState = aiState,
                            onCancel = { viewModel.cancelAiRequest() },
                            defaultExpandedWhenIdle = false
                        )
                    }

                    aiState.providerTestStatus[editingProvider]?.let { ok ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ClinicalPalette.stableFg, modifier = Modifier.size(18.dp))
                            Text(ok, style = MaterialTheme.typography.bodySmall, color = ClinicalPalette.stableFg, fontWeight = FontWeight.Bold)
                        }
                    }
                    aiState.error?.takeIf { aiState.activeProvider == editingProvider }?.let { err ->
                        val rawDetail = aiState.technicalErrorLog?.takeIf { it.isNotBlank() } ?: err
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ClinicalPalette.criticalFg.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Surface(
                                        onClick = {
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            cm.setPrimaryClip(android.content.ClipData.newPlainText("AndalusWard AI Error", rawDetail))
                                            viewModel.showMessage(if (ar) "تم نسخ تفاصيل الخطأ — يمكنك إرسالها الآن ✓" else "Error diagnostic copied ✓")
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            if (ar) "نسخ تفاصيل الخطأ" else "Copy Full Error",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Auto-Failover Switch & Active Chain Summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (ar) "التبديل التلقائي بين المزوّدين (Auto-Failover)"
                                else "Automatic Provider Failover",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val chainText = if (configuredSlots.size >= 2) {
                                configuredSlots.joinToString(" ← ") { it.provider.shortName }
                            } else if (ar) {
                                "أضف مزوّدين (مثلاً Groq + Gemini) ليعمل البديل تلقائياً عند أي ضغط"
                            } else {
                                "Add 2+ free keys (e.g. Groq + Gemini) for automatic backup on overload"
                            }
                            Text(
                                text = chainText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoFailoverEnabled,
                            onCheckedChange = { viewModel.setAutoFailoverEnabled(it) }
                        )
                    }
                }
            }

            // ==================== 2. HOSPITAL & FLOORS TOPOLOGY ====================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocalHospital, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Hospital & Floors Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Default layout matches Al-Andalus Hospital (Floors 5, 6, 7 with 16 rooms & Floor 10 with 11 rooms). Customize for any hospital or add new floors anytime!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = hospitalName,
                            onValueChange = { hospitalName = it },
                            label = { Text("Hospital Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { viewModel.updateHospitalName(hospitalName) }) { Text("Save") }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = doctorName,
                            onValueChange = { doctorName = it },
                            label = { Text("Ward Doctor Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { viewModel.setDoctorName(doctorName) }) { Text("Save") }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Configured Floors (${floors.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row {
                            TextButton(onClick = { showAddFloor = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Floor")
                            }
                            TextButton(onClick = { viewModel.resetFloorsToAlAndalus() }) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Al-Andalus Default")
                            }
                        }
                    }

                    floors.forEach { fl ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${fl.roomCount} rooms (${fl.roomRangeLabel})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingFloor = fl }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Floor", modifier = Modifier.size(18.dp))
                                }
                                if (floors.size > 1) {
                                    IconButton(onClick = { viewModel.deleteFloorConfig(fl) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Floor", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==================== 3. CUSTOMIZABLE CLINICAL OPTIONS ====================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Clinical Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { showAddOptionDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Option")
                        }
                    }
                    Text(
                        "Extend any dropdown or quick-chip list in the app (Specialties, Shift Types, Drug Sheet, Once Sheet, Labs, Radiology, Blood, Events, Alert Tags) so any doctor at any hospital can tailor it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CustomOptionType.entries.forEach { t ->
                            FilterChip(
                                selected = selectedOptionType == t,
                                onClick = { selectedOptionType = t },
                                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    val optionsOfType = customOptions.filter { it.optionType == selectedOptionType }
                    if (optionsOfType.isEmpty()) {
                        Text(
                            "No custom ${selectedOptionType.label.lowercase()} added yet (built-in hospital defaults are active). Tap '+ Add Option' above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            optionsOfType.forEach { opt ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (opt.secondaryValue.isNotBlank()) "${opt.label} (${opt.secondaryValue})" else opt.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        IconButton(onClick = { viewModel.deleteCustomOption(opt) }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==================== 3.2. 4-SOUND CUSTOMIZABLE PHONE NOTIFICATIONS ====================
            NotificationSoundsSettingsCard(
                prefs = prefs,
                onSetMasterEnabled = { viewModel.setNotificationMasterEnabled(it) },
                onSetVibrationEnabled = { viewModel.setNotificationVibrationEnabled(it) },
                onSetCategoryEnabled = { cat, en -> viewModel.setCategoryNotificationEnabled(cat, en) },
                onSetCategorySound = { cat, spec -> viewModel.setCategorySoundSpec(cat, spec) },
                onPreviewSound = { spec -> viewModel.previewNotificationSound(spec) },
                onSendTestNotification = { cat -> viewModel.sendTestNotification(cat) },
                onScheduleVitalsRoundNow = { viewModel.scheduleVitalsRoundNow() },
                onResetSounds = { viewModel.resetNotificationSoundsToDefaults() }
            )

            // ==================== 3.5. VITALS ROUND INTERVAL & RED-FLAG THRESHOLDS (SLIDERS!) ====================
            VitalsThresholdsEditorCard(
                current = prefs.vitalThresholds,
                vitalsIntervalHours = prefs.vitalsIntervalHours,
                onSaveIntervalHours = { viewModel.setVitalsIntervalHours(it) },
                onSave = { viewModel.saveVitalThresholds(it) },
                onResetDefaults = {
                    viewModel.setVitalsIntervalHours(4)
                    viewModel.saveVitalThresholds(com.andalushospital.warddoctor.domain.VitalAlertThresholds())
                }
            )

            // ==================== 4. APPEARANCE & COLOR PALETTE (PIXELPLAYER STYLE) ====================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = CardExpressiveShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance & Color Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Color Palette (Material You matches your phone wallpaper just like PixelPlayer!)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val palettes = ColorPalettePref.entries
                    ExpressiveConnectedToggleRow(
                        labels = palettes.map { it.label },
                        selectedIndex = palettes.indexOf(prefs.colorPalette).coerceAtLeast(0),
                        onSelect = { idx -> viewModel.setColorPalette(palettes[idx]) }
                    )
                    Text(
                        "Display Mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val modes = ThemeModePref.entries
                    ExpressiveConnectedToggleRow(
                        labels = listOf("System", "Light", "Dark"),
                        selectedIndex = modes.indexOf(prefs.themeMode).coerceAtLeast(0),
                        onSelect = { idx -> viewModel.setThemeMode(modes[idx]) }
                    )
                }
            }

            // ==================== 5. DEMO DATA CONTROLS ====================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = CardExpressiveShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Al-Andalus Demo Dataset", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Demo patients & rosters are preloaded so you can try every workflow. Clear them with 1 tap when you start your real hospital shift.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showClearDemoConfirm = true },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("Clear Demo Data") }
                        FilledTonalButton(
                            onClick = { viewModel.restoreDemoData() },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Demo") }
                    }
                }
            }
            }
        }
    }

    if (showAddFloor || editingFloor != null) {
        AddOrEditFloorDialog(
            initial = editingFloor,
            onDismiss = {
                showAddFloor = false
                editingFloor = null
            },
            onSave = { fl ->
                viewModel.saveFloorConfig(fl)
                showAddFloor = false
                editingFloor = null
            }
        )
    }

    if (showAddOptionDialog) {
        AddCustomOptionDialog(
            title = "Add ${selectedOptionType.label}",
            primaryLabel = "Option Name*",
            secondaryLabel = if (selectedOptionType == CustomOptionType.SHIFT_TYPE) "Hours (optional)" else null,
            onDismiss = { showAddOptionDialog = false },
            onSave = { label, sec ->
                viewModel.addCustomOption(selectedOptionType, label, sec)
            }
        )
    }

    if (showClearDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDemoConfirm = false },
            title = { Text("Clear All Demo Cases?") },
            text = { Text("This deletes only preloaded demo patients and demo doctors. Any real patients or doctors you added will remain untouched.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearDemoData()
                    showClearDemoConfirm = false
                }) { Text("Clear Demo", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearDemoConfirm = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VitalsThresholdsEditorCard(
    current: com.andalushospital.warddoctor.domain.VitalAlertThresholds,
    vitalsIntervalHours: Int,
    onSaveIntervalHours: (Int) -> Unit,
    onSave: (com.andalushospital.warddoctor.domain.VitalAlertThresholds) -> Unit,
    onResetDefaults: () -> Unit
) {
    val ar = com.andalushospital.warddoctor.ui.i18n.L10n.isArabic
    var intervalHrs by remember(vitalsIntervalHours) { mutableStateOf(vitalsIntervalHours.coerceIn(1, 12)) }
    var highSbp by remember(current) { mutableStateOf(current.highSbp.coerceIn(130, 220)) }
    var highDbp by remember(current) { mutableStateOf(current.highDbp.coerceIn(80, 140)) }
    var lowSbp by remember(current) { mutableStateOf(current.lowSbp.coerceIn(60, 115)) }
    var lowSpo2 by remember(current) { mutableStateOf(current.lowSpo2.coerceIn(80, 98)) }
    var highHr by remember(current) { mutableStateOf(current.highHr.coerceIn(95, 180)) }
    var lowHr by remember(current) { mutableStateOf(current.lowHr.coerceIn(30, 70)) }
    var lowGcs by remember(current) { mutableStateOf(current.lowGcs.coerceIn(3, 15)) }
    var highTemp by remember(current) { mutableStateOf(current.highTemp.coerceIn(37.0f, 40.5f)) }
    var highRbs by remember(current) { mutableStateOf(current.highRbs.coerceIn(180, 450)) }
    var lowRbs by remember(current) { mutableStateOf(current.lowRbs.coerceIn(40, 100)) }

    Card(
        colors = CardDefaults.cardColors(containerColor = ClinicalPalette.criticalBg.copy(alpha = 0.22f)),
        border = BorderStroke(1.dp, ClinicalPalette.criticalFg.copy(alpha = 0.4f)),
        shape = CardExpressiveShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Vitals Red-Flag Alert Thresholds",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ClinicalPalette.criticalFg
                )
                TextButton(onClick = onResetDefaults) { Text("Reset") }
            }

            // Vitals Round Interval Slider (1..12h)
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "فترة لفة الفيتله (الافتراضي 4 ساعات)" else "Vitals Round Interval",
                value = intervalHrs,
                range = 1..12,
                unit = if (ar) "ساعة" else "h",
                step = 1,
                onValueChange = {
                    intervalHrs = it
                    onSaveIntervalHours(it)
                }
            )

            Text(
                if (ar) "حرّك المؤشرات لضبط حدود الإنذار الأحمر على كروت الغرف وصوت تنبيه الحالات الحرجة:"
                else "Slide to set exact limits that highlight cards RED and trigger Critical Vitals alerts:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "ضغط مرتفع (High SBP ≥)" else "High SBP ≥",
                value = highSbp, range = 130..220, unit = "mmHg", step = 5,
                onValueChange = { highSbp = it },
                accentColor = ClinicalPalette.criticalFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "ضغط انبساطي مرتفع (High DBP ≥)" else "High DBP ≥",
                value = highDbp, range = 80..140, unit = "mmHg", step = 5,
                onValueChange = { highDbp = it },
                accentColor = ClinicalPalette.criticalFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "هبوط ضغط (Low SBP ≤)" else "Low SBP ≤",
                value = lowSbp, range = 60..115, unit = "mmHg", step = 5,
                onValueChange = { lowSbp = it },
                accentColor = ClinicalPalette.criticalFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "انخفاض أكسجين (Low SpO2 ≤)" else "Low SpO2 ≤",
                value = lowSpo2, range = 80..98, unit = "%", step = 1,
                onValueChange = { lowSpo2 = it },
                accentColor = ClinicalPalette.criticalFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "نبض سريع (High HR ≥)" else "High HR ≥",
                value = highHr, range = 95..180, unit = "bpm", step = 5,
                onValueChange = { highHr = it },
                accentColor = ClinicalPalette.watchFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "نبض بطيء (Low HR ≤)" else "Low HR ≤",
                value = lowHr, range = 30..70, unit = "bpm", step = 5,
                onValueChange = { lowHr = it },
                accentColor = ClinicalPalette.watchFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "تنبيه وعي (Alert GCS ≤)" else "Alert GCS ≤",
                value = lowGcs, range = 3..15, unit = "/15", step = 1,
                onValueChange = { lowGcs = it },
                accentColor = ClinicalPalette.criticalFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalFloatSliderField(
                label = if (ar) "سخونية (Fever ≥)" else "Fever ≥",
                value = highTemp, minValue = 37.0f, maxValue = 40.5f, unit = "°C", step = 0.1f,
                onValueChange = { highTemp = it },
                accentColor = ClinicalPalette.watchFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "سكر مرتفع (High RBS ≥)" else "High RBS ≥",
                value = highRbs, range = 180..450, unit = "mg/dL", step = 10,
                onValueChange = { highRbs = it },
                accentColor = ClinicalPalette.watchFg
            )
            com.andalushospital.warddoctor.ui.components.ClinicalIntSliderField(
                label = if (ar) "هبوط سكر (Low RBS ≤)" else "Low RBS ≤",
                value = lowRbs, range = 40..100, unit = "mg/dL", step = 5,
                onValueChange = { lowRbs = it },
                accentColor = ClinicalPalette.criticalFg
            )

            Button(
                onClick = {
                    onSave(
                        com.andalushospital.warddoctor.domain.VitalAlertThresholds(
                            highSbp = highSbp,
                            highDbp = highDbp,
                            lowSbp = lowSbp,
                            lowSpo2 = lowSpo2,
                            highHr = highHr,
                            lowHr = lowHr,
                            lowGcs = lowGcs.coerceIn(3, 15),
                            highTemp = highTemp,
                            highRbs = highRbs,
                            lowRbs = lowRbs
                        )
                    )
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Alert Thresholds", fontWeight = FontWeight.Bold)
            }
        }
    }
}

