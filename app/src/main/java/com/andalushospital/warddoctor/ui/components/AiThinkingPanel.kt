package com.andalushospital.warddoctor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andalushospital.warddoctor.ai.AiProvider
import com.andalushospital.warddoctor.data.prefs.WardSessionPrefs
import com.andalushospital.warddoctor.ui.AiUiState
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Compact 1-tap Active AI Provider bar shown at the top of Clinical AI Hub.
 * Shows the active provider + model + backup failover status, and expands cleanly to switch providers in 1 tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveAiProviderBar(
    prefs: WardSessionPrefs,
    onSelectProvider: (AiProvider) -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    if (!prefs.hasAiConfigured) {
        Surface(
            onClick = onOpenAiSettings,
            color = ClinicalPalette.watchBg,
            contentColor = ClinicalPalette.watchFg,
            shape = RoundedCornerShape(18.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (ar) "تفعيل الذكاء الاصطناعي المجاني (30 ثانية)" else "Setup Free Clinical AI (30s)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (ar) "أضف مفتاح Groq المجاني (أسرع 1–2 ث) أو Gemini أو OpenRouter"
                        else "Add a free Groq (fastest 1–2s), Gemini, or OpenRouter key",
                        style = MaterialTheme.typography.labelSmall,
                        color = ClinicalPalette.watchFg.copy(alpha = 0.88f)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        if (ar) "إعداد" else "Setup",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        return
    }

    var switcherExpanded by remember { mutableStateOf(false) }
    val activeSlot = prefs.activeSlot
    val configuredSlots = prefs.configuredProviderSlots()
    val chevronDeg by animateFloatAsState(targetValue = if (switcherExpanded) 180f else 0f, label = "prov_chev")

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { switcherExpanded = !switcherExpanded }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (activeSlot.provider == AiProvider.GROQ) Icons.Default.Bolt else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activeSlot.provider.shortName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (configuredSlots.size > 1 && prefs.autoFailoverEnabled) {
                            ClinicalPill(
                                text = if (ar) "تبديل تلقائي (${configuredSlots.size})" else "Auto-Failover (${configuredSlots.size})",
                                containerColor = ClinicalPalette.stableBg,
                                contentColor = ClinicalPalette.stableFg
                            )
                        }
                    }
                    Text(
                        text = activeSlot.effectiveModel.substringAfterLast('/'),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (ar) "تغيير" else "Switch",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp).rotate(chevronDeg)
                )
            }

            AnimatedVisibility(
                visible = switcherExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        configuredSlots.forEach { slot ->
                            val isSel = slot.provider == activeSlot.provider
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    onSelectProvider(slot.provider)
                                    switcherExpanded = false
                                },
                                label = {
                                    Text(
                                        "${slot.provider.shortName} • ${slot.effectiveModel.substringAfterLast('/').take(18)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = {
                                switcherExpanded = false
                                onOpenAiSettings()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = {
                                Text(
                                    if (ar) "+ إضافة بديل مجاني" else "+ Add Free Backup",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact 3-pill selector for Gemini 4 / Gemini 3 `thinkingLevel` (`LOW` / `MEDIUM` / `HIGH`).
 * Prevents Helium & Hydrogen from stalling at default `HIGH` reasoning while keeping clinical OCR crisp.
 */
@Composable
fun AiThinkingDepthBar(
    selectedDepth: com.andalushospital.warddoctor.ai.AiThinkingDepth,
    onSelectDepth: (com.andalushospital.warddoctor.ai.AiThinkingDepth) -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (ar) "عمق تفكير Gemini 4 (Helium / Hydrogen):" else "Gemini 4 Thinking Depth:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.andalushospital.warddoctor.ai.AiThinkingDepth.entries.forEach { depth ->
                    val isSel = selectedDepth == depth
                    FilterChip(
                        selected = isSel,
                        onClick = { onSelectDepth(depth) },
                        label = {
                            Text(
                                text = if (ar) depth.labelAr else depth.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                text = if (ar) selectedDepth.hintAr else selectedDepth.hintEn,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Expandable Live Model Thinking & Step Execution Panel:
 * Lets the doctor watch the AI think in real time (Gemini thought tokens, Groq/OpenRouter reasoning,
 * Whisper transcripts, and automatic failover switches) so it's NEVER a silent black box!
 */
@Composable
fun ModelThinkingExpandableCard(
    aiState: AiUiState,
    onCancel: () -> Unit,
    defaultExpandedWhenIdle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasTrace = aiState.isLoading || aiState.thinkingText.isNotBlank() || aiState.stepLog.isNotEmpty()
    if (!hasTrace) return

    val ar = L10n.isArabic
    var expanded by remember(aiState.isLoading, defaultExpandedWhenIdle) {
        mutableStateOf(aiState.isLoading || defaultExpandedWhenIdle)
    }
    var elapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(aiState.isLoading) {
        if (aiState.isLoading) {
            elapsedSec = 0
            while (true) {
                delay(1000)
                elapsedSec++
            }
        }
    }

    val chevronDeg by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "think_chev")
    val isError = !aiState.isLoading && !aiState.error.isNullOrBlank()
    val containerColor = when {
        aiState.isLoading -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        aiState.isLoading -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        isError -> ClinicalPalette.criticalFg.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Clickable Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    aiState.isLoading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.6.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    isError -> {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = ClinicalPalette.criticalFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    else -> {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ClinicalPalette.stableFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val providerName = (aiState.lastUsedProvider ?: aiState.activeProvider).shortName
                    val title = when {
                        aiState.isLoading -> if (ar) {
                            "جاري التحليل عبر $providerName (${elapsedSec}ث)"
                        } else {
                            "Analyzing via $providerName (${elapsedSec}s)"
                        }
                        isError -> if (ar) {
                            "تفاصيل وتفكير الموديل (توقفت المحاولة)"
                        } else {
                            "Model Thinking & Trace (Stopped)"
                        }
                        else -> {
                            val secStr = aiState.lastDurationSec?.let { String.format(Locale.US, "%.1f", it) }
                            if (ar) {
                                "اكتمل عبر $providerName${secStr?.let { " خلال ${it}ث" } ?: ""}"
                            } else {
                                "Completed via $providerName${secStr?.let { " in ${it}s" } ?: ""}"
                            }
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val subtitle = when {
                        aiState.loadingLabel.isNotBlank() && aiState.isLoading -> aiState.loadingLabel
                        aiState.stepLog.isNotEmpty() -> aiState.stepLog.last()
                        else -> aiState.activeModelLabel
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (aiState.isLoading) {
                    TextButton(onClick = onCancel) {
                        Text(
                            if (ar) "إلغاء" else "Cancel",
                            color = ClinicalPalette.criticalFg,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(
                            if (expanded) (if (ar) "إخفاء" else "Hide") else (if (ar) "التفكير" else "Thinking"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp).rotate(chevronDeg)
                        )
                    }
                }
            }

            if (aiState.isLoading) {
                ExpressiveWavyLoadingBar(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
            }

            // Expandable Live Thinking & Step Trace Body
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // HIG 3-Stage Live Progress Indicator (Prepare -> Think -> Organize)
                    if (aiState.isLoading) {
                        val activeStage = when {
                            aiState.outputChars > 0 -> 2
                            aiState.thinkingText.isNotBlank() -> 1
                            else -> 0
                        }
                        val stages = if (ar) {
                            listOf("1. اتصال ورفع", "2. تفكير الموديل", "3. تنظيم الحالات")
                        } else {
                            listOf("1. Connect", "2. Thinking", "3. Organizing")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stages.forEachIndexed { idx, label ->
                                val reached = idx <= activeStage
                                val isCurrent = idx == activeStage
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        reached -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                    },
                                    contentColor = when {
                                        isCurrent -> MaterialTheme.colorScheme.onPrimary
                                        reached -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Live Model & Streaming Stats Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val modelDisplay = (
                            if (aiState.isLoading) aiState.activeModelLabel
                            else aiState.lastUsedModel.ifBlank { aiState.activeModelLabel }
                        ).substringAfterLast('/')
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = modelDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (aiState.outputChars > 0) {
                            ClinicalPill(
                                text = if (ar) "تم استلام ${aiState.outputChars} حرف" else "${aiState.outputChars} chars received",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Live Step Execution Trace
                    if (aiState.stepLog.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    if (ar) "خطوات التنفيذ المباشرة:" else "Live Execution Steps:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                aiState.stepLog.forEach { step ->
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Live Streaming Model Thinking Text Box (Auto-scrolls to newest thought)
                    val thinkScroll = rememberScrollState()
                    LaunchedEffect(aiState.thinkingText.length) {
                        if (aiState.thinkingText.isNotBlank()) {
                            thinkScroll.animateScrollTo(thinkScroll.maxValue)
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    if (ar) "تفكير الموديل المباشر • Model Thinking" else "Live Model Thinking",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp, max = 180.dp)
                                    .verticalScroll(thinkScroll)
                            ) {
                                val displayThought = when {
                                    aiState.thinkingText.isNotBlank() -> aiState.thinkingText
                                    aiState.isLoading && aiState.outputChars > 0 -> {
                                        if (ar) "الموديل يكتب البيانات المستخرجة مباشرة الآن (${aiState.outputChars} حرف)..."
                                        else "Model is streaming structured output directly (${aiState.outputChars} chars)..."
                                    }
                                    aiState.isLoading -> {
                                        if (ar) "في انتظار أول استجابة من السيرفر... (سيُفتح اتصال جديد تلقائياً أو يتحول للبديل لو تأخر)"
                                        else "Waiting for first token from server... (auto-recovers socket or fails over if stalled)"
                                    }
                                    else -> {
                                        if (ar) "هذا الموديل أخرج النتيجة مباشرة بدون نص تفكير إضافي — الخطوات موضحة بالأعلى."
                                        else "This model streamed the direct answer without separate thought tokens — see steps above."
                                    }
                                }
                                Text(
                                    text = displayThought,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 18.sp
                                    ),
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

/**
 * Actionable error banner with:
 * - Clear plain-language Arabic/English summary (HIG Writing rule)
 * - Expandable raw technical diagnostic log (HTTP codes, exact server error, tried models — ZERO API keys!)
 * - 1-tap Copy Error button so the doctor can send exact diagnostics immediately
 * - 1-tap "Retry", "Retry Fast (LOW)", "Try Next Provider", and "Add Free Backup" actions (>=44dp touch targets)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiActionableErrorCard(
    errorText: String,
    technicalErrorLog: String? = null,
    prefs: WardSessionPrefs,
    canRetry: Boolean,
    onRetryNextProvider: (AiProvider?) -> Unit,
    onRetryLowDepth: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val context = androidx.compose.ui.platform.LocalContext.current
    var showRawError by remember(errorText) { mutableStateOf(false) }
    var copiedFeedback by remember(errorText) { mutableStateOf(false) }
    val otherProviders = prefs.configuredProviderSlots().filter { it.provider != prefs.effectiveActiveProvider }
    val rawDetail = technicalErrorLog?.takeIf { it.isNotBlank() } ?: errorText
    val showLowDepthRetry = canRetry &&
        onRetryLowDepth != null &&
        prefs.effectiveActiveProvider == AiProvider.GEMINI &&
        prefs.aiThinkingDepth != com.andalushospital.warddoctor.ai.AiThinkingDepth.LOW

    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ClinicalPalette.criticalFg.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable raw technical error box so the doctor ALWAYS knows exact HTTP/API error & can share it!
            Surface(
                onClick = { showRawError = !showRawError },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (showRawError) {
                                if (ar) "إخفاء التفاصيل التقنية" else "Hide Technical Details"
                            } else {
                                if (ar) "عرض التفاصيل التقنية (للإرسال)" else "Show Technical Details"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("AndalusWard AI Error", rawDetail))
                                copiedFeedback = true
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (copiedFeedback) {
                                        if (ar) "تم النسخ ✓" else "Copied ✓"
                                    } else {
                                        if (ar) "نسخ الخطأ" else "Copy Error"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = showRawError) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = rawDetail,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (canRetry && otherProviders.isNotEmpty()) {
                    val nextProv = otherProviders.first().provider
                    Surface(
                        onClick = { onRetryNextProvider(nextProv) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                if (ar) "جرّب ${nextProv.shortName} الآن" else "Try ${nextProv.shortName} Now",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (canRetry) {
                    Surface(
                        onClick = { onRetryNextProvider(null) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                if (ar) "إعادة المحاولة" else "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (showLowDepthRetry) {
                    Surface(
                        onClick = { onRetryLowDepth?.invoke() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                if (ar) "إعادة بعمق سريع (LOW)" else "Retry Fast (LOW)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            if (ar) "مفتاح احتياطي / بديل مجاني" else "Backup Key / Free Provider",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

