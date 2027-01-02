package com.andalushospital.warddoctor.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ai.AiProvider
import com.andalushospital.warddoctor.ai.AiQuotaTracker
import com.andalushospital.warddoctor.ai.GeminiKeyProfile
import com.andalushospital.warddoctor.ai.GeminiQuotaFallbackPolicy
import com.andalushospital.warddoctor.data.prefs.WardSessionPrefs
import com.andalushospital.warddoctor.notifications.WardBuiltInTone
import com.andalushospital.warddoctor.notifications.WardNotificationCategory
import com.andalushospital.warddoctor.notifications.WardNotificationManager
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.ClinicalSelectDropdown
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Multi-Account Gemini API Key Pool Manager + Live Quota Tracker + User-Configurable Fallback Strategy!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiMultiAccountAndQuotaCard(
    prefs: WardSessionPrefs,
    discoveredModels: List<String>,
    quotaRefreshTick: Int,
    showApiKeyPlain: Boolean,
    onAddAccount: (label: String, key: String) -> Unit,
    onPromoteAccount: (id: String) -> Unit,
    onRemoveAccount: (id: String) -> Unit,
    onSelectPolicy: (GeminiQuotaFallbackPolicy) -> Unit,
    onResetQuotaCounters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val profiles = remember(prefs.geminiApiKey, prefs.geminiBackupApiKeys, prefs.geminiKeyProfiles) {
        prefs.allGeminiKeyProfiles()
    }
    val snapshots = remember(profiles, quotaRefreshTick) {
        AiQuotaTracker.snapshotForAccounts(profiles)
    }
    val fallbackPreview = remember(profiles, prefs.geminiModel, prefs.geminiQuotaFallbackPolicy, discoveredModels, quotaRefreshTick) {
        AiQuotaTracker.buildAvailableFallbackPreview(
            profiles = profiles,
            primaryModel = prefs.geminiModel,
            policy = prefs.geminiQuotaFallbackPolicy,
            discoveredModels = discoveredModels
        )
    }

    var showAddForm by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (ar) "تعدد حسابات API وإدارة الـ Quota (${profiles.size})" else "Multi-Account API Pool & Quota (${profiles.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalButton(
                    onClick = { showAddForm = !showAddForm },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(if (ar) "حساب آخر" else "Add Account", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = if (ar) "أضف مفاتيح API من حسابات Google مختلفة — لو حصة حساب خلصت (429) ينتقل التطبيق فوراً للحساب التالي أو لموديلات Flash المجانية حسب اختيارك!"
                else "Add Gemini keys from multiple Google accounts — when one hits 429 quota, the app shifts automatically per your policy below!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Inline Add New Google Account Form
            AnimatedVisibility(visible = showAddForm) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newLabel,
                            onValueChange = { newLabel = it },
                            label = { Text(if (ar) "اسم الحساب (مثلاً: حساب عمر 2 / حساب المستشفى)" else "Account Label (e.g. Gmail #2)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newKey,
                            onValueChange = { newKey = it },
                            label = { Text(if (ar) "مفتاح Gemini API للحساب الإضافي" else "Gemini API Key") },
                            placeholder = { Text("AIzaSy... / AQ....") },
                            visualTransformation = if (showApiKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    showAddForm = false
                                    newLabel = ""
                                    newKey = ""
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) { Text(if (ar) "إلغاء" else "Cancel") }
                            Button(
                                enabled = newKey.trim().length >= 8,
                                onClick = {
                                    onAddAccount(newLabel, newKey)
                                    newLabel = ""
                                    newKey = ""
                                    showAddForm = false
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1.4f)
                            ) { Text(if (ar) "إضافة الحساب ✓" else "Add Account ✓", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            // Saved Multi-Account List + Per-Account Live Quota Bars
            if (profiles.isNotEmpty()) {
                profiles.forEachIndexed { idx, prof ->
                    val snap = snapshots.firstOrNull { it.fingerprint == prof.fingerprint }
                    val isPrimary = idx == 0
                    val proUsed = snap?.proUsedToday ?: 0
                    val proLim = snap?.proEstimatedLimit ?: 25
                    val flashUsed = snap?.flashUsedToday ?: 0
                    val flashLim = snap?.flashEstimatedLimit ?: 250
                    val proCooldownSec = snap?.proExhaustedRemainingSec ?: 0
                    val flashCooldownSec = snap?.flashExhaustedRemainingSec ?: 0

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            if (isPrimary) 1.2.dp else 0.8.dp,
                            if (isPrimary) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(prof.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        if (isPrimary) {
                                            ClinicalPill(
                                                if (ar) "أساسي" else "Primary",
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Text(prof.maskedPreview, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!isPrimary) {
                                    IconButton(onClick = { onPromoteAccount(prof.id) }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.Star, contentDescription = "Make Primary", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onRemoveAccount(prof.id) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }

                            // Pro/Helium Quota Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (ar) "حصة Pro/Helium اليوم (تقدير): $proUsed / ~$proLim" else "Pro/Helium Today (est): $proUsed / ~$proLim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ClinicalPill(
                                    text = if (proCooldownSec > 0) {
                                        val mins = (proCooldownSec / 60).coerceAtLeast(1)
                                        if (ar) "ممتلئ 429 (~${mins}د)" else "429 (~${mins}m)"
                                    } else {
                                        if (ar) "متاح ✓" else "Ready ✓"
                                    },
                                    containerColor = if (proCooldownSec > 0) ClinicalPalette.criticalBg else ClinicalPalette.stableBg,
                                    contentColor = if (proCooldownSec > 0) ClinicalPalette.criticalFg else ClinicalPalette.stableFg
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (proCooldownSec > 0) 1f else (proUsed.toFloat() / proLim.toFloat()).coerceIn(0f, 1f)
                                },
                                color = if (proCooldownSec > 0) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                            )

                            // Free Flash High-Quota Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (ar) "حصة Flash المجاني اليوم: $flashUsed / ~$flashLim" else "Free Flash Today: $flashUsed / ~$flashLim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ClinicalPill(
                                    text = if (flashCooldownSec > 0) {
                                        if (ar) "تهدئة 429" else "429 Wait"
                                    } else {
                                        if (ar) "متاح ✓" else "Ready ✓"
                                    },
                                    containerColor = if (flashCooldownSec > 0) ClinicalPalette.watchBg else ClinicalPalette.stableBg,
                                    contentColor = if (flashCooldownSec > 0) ClinicalPalette.watchFg else ClinicalPalette.stableFg
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Configurable Quota Exhaustion Strategy Selector!
            Text(
                text = if (ar) "عند انتهاء Quota الموديل (429) — اختر أسلوب التبديل:" else "When Quota Hits 429 — Auto-Shift Policy:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GeminiQuotaFallbackPolicy.entries.forEach { policy ->
                    FilterChip(
                        selected = prefs.geminiQuotaFallbackPolicy == policy,
                        onClick = { onSelectPolicy(policy) },
                        label = {
                            Text(
                                text = if (ar) policy.labelAr else policy.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (prefs.geminiQuotaFallbackPolicy == policy) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
            Text(
                text = if (ar) prefs.geminiQuotaFallbackPolicy.hintAr else prefs.geminiQuotaFallbackPolicy.hintEn,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live Available Fallback Models Ready Right Now!
            if (fallbackPreview.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ar) "مسار التحويل التلقائي الجاهز الآن:" else "Active Auto-Shift Fallback Chain:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = onResetQuotaCounters,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(if (ar) "تصفير" else "Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            fallbackPreview.take(6).forEach { slot ->
                                ClinicalPill(
                                    text = "${if (slot.isReadyNow) "✓" else "⏳"} ${slot.accountLabel.take(12)} • ${slot.model}",
                                    containerColor = if (slot.isReadyNow) ClinicalPalette.stableBg else ClinicalPalette.watchBg,
                                    contentColor = if (slot.isReadyNow) ClinicalPalette.stableFg else ClinicalPalette.watchFg
                                )
                            }
                            if (prefs.slotFor(AiProvider.GROQ).isConfigured) {
                                ClinicalPill(
                                    text = "✓ Groq (Llama 4)",
                                    containerColor = ClinicalPalette.stableBg,
                                    contentColor = ClinicalPalette.stableFg
                                )
                            }
                        }
                        Text(
                            text = if (ar) "ملاحظة: Google API لا يُرسل رقم الحصة المتبقية رسمياً؛ يتم الحساب من استخدامك اليومي الفعلي + حالة 429 المباشرة من السيرفر."
                            else "Note: Google API does not expose an exact remaining-quota endpoint; counts combine your local daily usage + live server 429 states.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * 4-Category Customizable Clinical Notification & Distinct Alert Sound Settings Card:
 * Distinct built-in chimes + phone ringtone picker + live audio preview + real test notification
 * for Vitals (الفيتله), Paperwork (التشييت), Critical Cases (الحالات الخطيرة), and Timed Tasks (المواعيد)!
 */
@Composable
fun NotificationSoundsSettingsCard(
    prefs: WardSessionPrefs,
    onSetMasterEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetCategoryEnabled: (WardNotificationCategory, Boolean) -> Unit,
    onSetCategorySound: (WardNotificationCategory, String) -> Unit,
    onPreviewSound: (String) -> Unit,
    onSendTestNotification: (WardNotificationCategory) -> Unit,
    onScheduleVitalsRoundNow: () -> Unit,
    onResetSounds: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = L10n.isArabic
    val context = LocalContext.current
    val notif = prefs.notifications

    var hasPermission by remember { mutableStateOf(WardNotificationManager.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted || WardNotificationManager.hasNotificationPermission(context)
    }

    var pickingRingtoneForCategory by remember { mutableStateOf<WardNotificationCategory?>(null) }
    val ringtonePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val targetCat = pickingRingtoneForCategory
        pickingRingtoneForCategory = null
        if (res.resultCode == Activity.RESULT_OK && targetCat != null) {
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri == null) {
                onSetCategorySound(targetCat, WardBuiltInTone.SILENT.spec)
            } else {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context).orEmpty()
                }.getOrDefault("")
                val spec = WardNotificationManager.buildCustomToneSpec(pickedUri, title.ifBlank { if (ar) "نغمة الهاتف" else "Phone Tone" })
                onSetCategorySound(targetCat, spec)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = CardExpressiveShape,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            if (ar) "تنبيهات وأصوات الإشعارات المميزة" else "Custom Clinical Notification Sounds",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (ar) "صوت مختلف لكل مهمة: الفيتله • التشييت • الحالات الخطيرة • المواعيد"
                            else "Distinct phone chimes for Vitals • Paperwork • Critical • Tasks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = notif.masterEnabled,
                    onCheckedChange = onSetMasterEnabled
                )
            }

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    color = ClinicalPalette.watchBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (ar) "يلزم السماح بإذن الإشعارات ليصلك صوت التنبيه على الهاتف"
                            else "Grant Notification permission so clinical alerts ring on your phone",
                            style = MaterialTheme.typography.bodySmall,
                            color = ClinicalPalette.watchFg,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (ar) "تفعيل الإذن" else "Grant", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = notif.masterEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Vibration + Quick Schedule Vitals Round Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (ar) "الاهتزاز المميز مع الإشعارات" else "Distinct Vibration Patterns",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = notif.vibrationEnabled,
                            onCheckedChange = onSetVibrationEnabled
                        )
                    }

                    FilledTonalButton(
                        onClick = onScheduleVitalsRoundNow,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (ar) "جدولة تنبيه لفة الفيتله القادمة بعد ${prefs.vitalsIntervalHours} ساعات"
                            else "Schedule Next Vitals Round Alert (+${prefs.vitalsIntervalHours}h)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // 4 Per-Category Customizable Sound Cards!
                    WardNotificationCategory.entries.forEach { cat ->
                        val enabled = when (cat) {
                            WardNotificationCategory.VITALS -> notif.vitalsEnabled
                            WardNotificationCategory.PAPERWORK -> notif.paperworkEnabled
                            WardNotificationCategory.CRITICAL -> notif.criticalEnabled
                            WardNotificationCategory.TASK -> notif.taskEnabled
                        }
                        val currentSpec = notif.soundSpecFor(cat)
                        val isCrit = cat == WardNotificationCategory.CRITICAL

                        val soundOptions = remember(currentSpec) {
                            val builtIns = WardBuiltInTone.entries.map { it.spec }
                            if (WardNotificationManager.isCustomPhoneTone(currentSpec) && currentSpec !in builtIns) {
                                listOf(currentSpec) + builtIns
                            } else {
                                builtIns
                            }
                        }

                        Surface(
                            color = if (isCrit && enabled) ClinicalPalette.criticalBg.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isCrit && enabled) ClinicalPalette.criticalFg.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (ar) cat.titleAr else cat.titleEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCrit) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (ar) cat.subtitleAr else cat.subtitleEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { onSetCategoryEnabled(cat, it) }
                                    )
                                }

                                AnimatedVisibility(visible = enabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ClinicalSelectDropdown(
                                            label = if (ar) "نغمة التنبيه" else "Alert Sound",
                                            options = soundOptions,
                                            selected = currentSpec,
                                            onSelect = { chosenSpec ->
                                                onSetCategorySound(cat, chosenSpec)
                                                if (chosenSpec != WardBuiltInTone.SILENT.spec) {
                                                    onPreviewSound(chosenSpec)
                                                }
                                            },
                                            optionLabel = { spec -> WardNotificationManager.soundDisplayLabel(spec, ar) },
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = { onPreviewSound(currentSpec) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(if (ar) "سماع" else "Play", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    pickingRingtoneForCategory = cat
                                                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, if (ar) "اختر نغمة ${cat.titleAr}" else "Pick ${cat.titleEn} Tone")
                                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                        val curUri = WardNotificationManager.resolveSoundUri(context, currentSpec)
                                                        if (curUri != null && curUri.scheme != "android.resource") {
                                                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, curUri)
                                                        }
                                                    }
                                                    runCatching { ringtonePickerLauncher.launch(intent) }
                                                },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1.25f)
                                            ) {
                                                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(if (ar) "من الهاتف" else "Phone Tone", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                            }
                                            FilledTonalButton(
                                                onClick = { onSendTestNotification(cat) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1.1f)
                                            ) {
                                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(if (ar) "اختبار" else "Test", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onResetSounds) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (ar) "استعادة الأصوات الافتراضية" else "Reset Default Sounds", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
