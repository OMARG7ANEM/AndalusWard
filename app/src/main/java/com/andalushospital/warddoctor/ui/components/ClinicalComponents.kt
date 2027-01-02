package com.andalushospital.warddoctor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.VitalSignEntity
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette
import com.andalushospital.warddoctor.ui.theme.SheetTopShape

/**
 * PixelPlayer / Material 3 Expressive pill badge (fully rounded CircleShape, calm padding).
 */
@Composable
fun ClinicalPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * PixelPlayer-style Expressive Filled Pill Tab (exact 40.dp uniform height, smooth tonal transition).
 * Unselected pills sit deeply recessed (`surfaceContainerLowest`) on the `surfaceContainer` header canvas!
 */
@Composable
fun ExpressivePillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primary,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val bg by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        label = "pillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        label = "pillFg"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        modifier = modifier.height(40.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * PixelPlayer Connected Toggle Button Row:
 * Outer ends are 24.dp rounded, inner adjacent corners stay tight (8.dp), and the selected option
 * smoothly morphs into a full pill (24.dp all around) with zero cramped checkmarks!
 */
@Composable
fun ExpressiveConnectedToggleRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val outer = 24.dp
            val inner = 8.dp
            val startCorner by animateDpAsState(
                targetValue = if (selected || index == 0) outer else inner,
                label = "toggleStart"
            )
            val endCorner by animateDpAsState(
                targetValue = if (selected || index == labels.lastIndex) outer else inner,
                label = "toggleEnd"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                label = "toggleBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                label = "toggleFg"
            )
            Surface(
                onClick = { onSelect(index) },
                color = bg,
                contentColor = fg,
                shape = RoundedCornerShape(
                    topStart = startCorner,
                    bottomStart = startCorner,
                    topEnd = endCorner,
                    bottomEnd = endCorner
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = if (labels.size >= 4) 4.dp else 8.dp)
                ) {
                    Text(
                        text = label,
                        style = if (labels.size >= 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean PixelPlayer circular or rounded-square tonal icon button (42.dp touch target).
 */
@Composable
fun ExpressiveTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circular: Boolean = true,
    active: Boolean = false,
    badgeCount: Int = 0,
    containerColor: Color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        shape = if (circular) CircleShape else RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(badgeCount.coerceAtMost(9).toString())
                        }
                    }
                ) {
                    Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
                }
            } else {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * PixelPlayer signature rounded-top workspace container sheet over the `surfaceContainer` header canvas.
 */
@Composable
fun ExpressiveWorkspaceSheet(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = containerColor,
        shape = SheetTopShape,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun News2Badge(score: Int, gcs: Int? = 15) {
    val alteredGcs = gcs != null && gcs < 15
    val (bg, fg) = when {
        score >= 7 -> ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
        score >= 5 || alteredGcs -> ClinicalPalette.watchBg to ClinicalPalette.watchFg
        else -> ClinicalPalette.stableBg to ClinicalPalette.stableFg
    }
    ClinicalPill(
        text = if (alteredGcs) "NEWS2 $score • GCS $gcs" else "NEWS2 $score",
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
fun VitalMetricCell(
    label: String,
    value: String,
    isAbnormal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = if (isAbnormal) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (isAbnormal) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onSurface
    val labelFg = if (isAbnormal) fg.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelFg,
            maxLines = 1
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(actionLabel)
            }
        }
    }
}

/**
 * Reusable quick-entry time selector (defaults to Now, allows typing HH:mm or picking quick offsets
 * like -15m, -30m, -1h, -2h for fast shift logging of doctor visits, blood transfusions, and OR times).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClinicalTimeInputRow(
    label: String,
    timeText: String,
    onTimeChange: (String) -> Unit,
    allowEmpty: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = timeText,
            onValueChange = onTimeChange,
            label = { Text(label) },
            placeholder = { Text("HH:mm (e.g. 14:30)") },
            leadingIcon = { Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val now = System.currentTimeMillis()
            listOf(
                "Now" to 0,
                "-15m" to 15,
                "-30m" to 30,
                "-1h" to 60,
                "-2h" to 120
            ).forEach { (chipLabel, minusMin) ->
                val computed = ClinicalTimeUtils.formatTime24(now - minusMin * 60_000L)
                FilterChip(
                    selected = timeText == computed,
                    onClick = { onTimeChange(computed) },
                    shape = CircleShape,
                    label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) }
                )
            }
            if (allowEmpty && timeText.isNotBlank()) {
                FilterChip(
                    selected = false,
                    onClick = { onTimeChange("") },
                    shape = CircleShape,
                    label = { Text("Clear", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

/**
 * Fast Ward GCS Selector tailored to hospital ward rounds:
 * 15 (Alert) • 14 (Drowsy) • 13 (Confused) • 12 (Lethargic) • 10 (DCL) • Custom
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WardGcsSelector(
    selectedGcs: Int,
    onSelectGcs: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    val presets = listOf(
        15 to "15 Alert",
        14 to "14 Drowsy",
        13 to "13 Confused",
        12 to "12 Lethargic",
        10 to "10 DCL"
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Consciousness (Ward GCS)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (selectedGcs < 15) {
                ClinicalPill(
                    text = if (selectedGcs <= 10) "DCL ALERT" else "DROP FROM 15",
                    containerColor = ClinicalPalette.criticalBg,
                    contentColor = ClinicalPalette.criticalFg,
                    icon = Icons.Rounded.Warning
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            presets.forEach { (value, label) ->
                FilterChip(
                    selected = selectedGcs == value,
                    onClick = { onSelectGcs(value) },
                    shape = CircleShape,
                    label = { Text(label) }
                )
            }
            val isCustom = presets.none { it.first == selectedGcs }
            FilterChip(
                selected = isCustom,
                onClick = { showCustomDialog = true },
                shape = CircleShape,
                label = { Text(if (isCustom) "GCS $selectedGcs" else "Other (3–15)") }
            )
        }
    }

    if (showCustomDialog) {
        var customText by remember { mutableStateOf(selectedGcs.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Custom GCS (3–15)") },
            text = {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("GCS Score (3–15)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = customText.toIntOrNull()?.coerceIn(3, 15) ?: 15
                    onSelectGcs(v)
                    showCustomDialog = false
                }) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Clean inline dialog to add a new custom option (Specialty, Shift Type, Drug, Lab, Event, Tag)
 * right from any selector screen.
 */
@Composable
fun AddCustomOptionDialog(
    title: String,
    primaryLabel: String,
    secondaryLabel: String? = null,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var secondary by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(primaryLabel) },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (secondaryLabel != null) {
                    OutlinedTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = { Text(secondaryLabel) },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank(),
                onClick = {
                    onSave(label.trim(), secondary.trim())
                    onDismiss()
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Theme-aware Material 3 Expressive Canvas trend chart plotting BP Systolic, Heart Rate, and SpO2.
 */
@Composable
fun VitalsTrendChart(
    vitals: List<VitalSignEntity>,
    modifier: Modifier = Modifier
) {
    val chronological = remember(vitals) { vitals.sortedBy { it.recordedAt }.takeLast(8) }
    if (chronological.size < 2) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "Record at least 2 vital readings to view BP / HR / SpO2 trends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val isDark = ClinicalPalette.isDark
    val sbpColor = if (isDark) Color(0xFFFF8A80) else Color(0xFFD92D20)
    val hrColor = MaterialTheme.colorScheme.primary
    val spo2Color = if (isDark) Color(0xFF7CC8FF) else Color(0xFF2563EB)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Vitals Trend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                LegendDot("SBP", sbpColor)
                LegendDot("HR", hrColor)
                LegendDot("SpO₂", spo2Color)
            }
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                val padX = 18f
                val padY = 14f
                val w = size.width - padX * 2
                val h = size.height - padY * 2
                val minVal = 40f
                val maxVal = 200f

                listOf(60f, 100f, 140f, 180f).forEach { ref ->
                    val y = padY + h * (1f - (ref - minVal) / (maxVal - minVal))
                    drawLine(gridColor, Offset(padX, y), Offset(padX + w, y), strokeWidth = 1.2f)
                }

                fun drawSeries(values: List<Float?>, color: Color) {
                    val path = Path()
                    var started = false
                    values.forEachIndexed { idx, v ->
                        if (v != null) {
                            val x = padX + (idx.toFloat() / (chronological.size - 1).coerceAtLeast(1)) * w
                            val clamped = v.coerceIn(minVal, maxVal)
                            val y = padY + h * (1f - (clamped - minVal) / (maxVal - minVal))
                            if (!started) {
                                path.moveTo(x, y)
                                started = true
                            } else {
                                path.lineTo(x, y)
                            }
                            drawCircle(color, radius = 5.5f, center = Offset(x, y))
                        }
                    }
                    if (started) {
                        drawPath(
                            path,
                            color = color,
                            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                drawSeries(chronological.map { it.bpSystolic?.toFloat() }, sbpColor)
                drawSeries(chronological.map { it.heartRate?.toFloat() }, hrColor)
                drawSeries(chronological.map { it.spo2?.toFloat() }, spo2Color)
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    ClinicalTimeUtils.formatTime24(chronological.first().recordedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${chronological.size} readings",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    ClinicalTimeUtils.formatTime24(chronological.last().recordedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val bg = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        color = bg,
        contentColor = fg,
        shape = CircleShape,
        modifier = modifier.height(36.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun EmptyWardState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = onAction, shape = CircleShape) {
                Text(actionLabel)
            }
        }
    }
}
