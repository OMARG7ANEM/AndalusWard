package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.VitalAlertEvaluator
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.ExpressiveConnectedToggleRow
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Fast Room-to-Room Vitals Rounding Screen (PixelPlayer Material 3 Expressive layout):
 * Harmonious top canvas + rounded workspace sheet + custom threshold alert awareness + Save & Next Room.
 */
@Composable
fun VitalsRoundScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenResidentsSheet: () -> Unit,
    onOpenCalculators: () -> Unit = {}
) {
    val prefs by viewModel.sessionPrefs.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val thresholds = prefs.vitalThresholds

    var sortDueFirst by remember { mutableStateOf(true) }
    var activeVitalIndex by remember { mutableStateOf<Int?>(null) }

    val now = System.currentTimeMillis()
    val fourHoursMs = 4 * 3_600_000L

    val orderedCharts = remember(charts, sortDueFirst) {
        if (sortDueFirst) {
            charts.sortedWith(
                compareBy<PatientFullChart> { it.patient.careStatus == CareStatus.IN_OR }
                    .thenBy { it.latestVital?.recordedAt ?: 0L }
                    .thenBy { it.patient.roomNumber }
            )
        } else {
            charts.sortedBy { it.patient.roomNumber }
        }
    }

    val checkedRecentlyCount = orderedCharts.count {
        val last = it.latestVital?.recordedAt ?: 0L
        (now - last) < fourHoursMs
    }
    val progress = if (orderedCharts.isEmpty()) 0f else checkedRecentlyCount.toFloat() / orderedCharts.size.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // 1. EXPRESSIVE HEADER (Matches FloorBoardScreen & Bottom Bar symmetry!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Vitals Round",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${activeFloor.title} • $checkedRecentlyCount/${orderedCharts.size} checked (last 4h)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.Calculate,
                    contentDescription = "Ward Calculators",
                    onClick = onOpenCalculators,
                    circular = true
                )
                ExpressiveTonalIconButton(
                    icon = Icons.Rounded.Badge,
                    contentDescription = "On-Call Team",
                    onClick = onOpenResidentsSheet,
                    circular = true
                )
            }
        }

        // Progress Bar + Connected Toggle right on top canvas
        if (orderedCharts.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    strokeCap = StrokeCap.Round,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
                ExpressiveConnectedToggleRow(
                    labels = listOf("Due First", "By Room #"),
                    selectedIndex = if (sortDueFirst) 0 else 1,
                    onSelect = { sortDueFirst = (it == 0) }
                )
            }
        }

        // 2. ROUNDED WORKSPACE SHEET
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            if (orderedCharts.isEmpty()) {
                EmptyWardState(
                    icon = Icons.Rounded.MonitorHeart,
                    title = "No Patients on ${activeFloor.title}",
                    subtitle = "Admit patients or switch floors to start your vitals round."
                )
            } else {
                // Sheet Toolbar: Start Round Expressive Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = { activeVitalIndex = 0 },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Room-by-Room Round", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "${orderedCharts.size} rooms",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(orderedCharts, key = { _, c -> c.patient.id }) { idx, chart ->
                        val p = chart.patient
                        val v = chart.latestVital
                        val alertReport = VitalAlertEvaluator.evaluate(v, thresholds)
                        val isFresh = v != null && (now - v.recordedAt) < fourHoursMs

                        Card(
                            onClick = { activeVitalIndex = idx },
                            shape = CardExpressiveShape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (alertReport.hasAlert) ClinicalPalette.criticalSurface
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = when {
                                alertReport.hasAlert -> BorderStroke(1.2.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.55f))
                                !isFresh -> BorderStroke(1.dp, ClinicalPalette.watchFg.copy(alpha = 0.35f))
                                else -> null
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        ClinicalPill(
                                            text = "Room ${p.roomNumber}",
                                            containerColor = if (alertReport.hasAlert) ClinicalPalette.criticalBg else MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = if (alertReport.hasAlert) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                p.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${chart.displaySpecialty} • ${p.primaryDiagnosis}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (isFresh) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Checked", tint = ClinicalPalette.stableFg)
                                    } else {
                                        Icon(Icons.Rounded.Schedule, contentDescription = "Due", tint = ClinicalPalette.watchFg)
                                    }
                                }

                                if (v != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        VitalMetricCell(
                                            "BP",
                                            if (v.bpSystolic != null && v.bpDiastolic != null) "${v.bpSystolic}/${v.bpDiastolic}" else "—",
                                            isAbnormal = alertReport.isBpAbnormal,
                                            modifier = Modifier.weight(1.15f)
                                        )
                                        VitalMetricCell("Pulse", v.heartRate?.toString() ?: "—", isAbnormal = alertReport.isHrAbnormal, modifier = Modifier.weight(0.85f))
                                        VitalMetricCell("SpO₂", v.spo2?.let { "$it%" } ?: "—", isAbnormal = alertReport.isSpo2Abnormal, modifier = Modifier.weight(0.85f))
                                        VitalMetricCell("GCS", "${v.gcs ?: 15}/15", isAbnormal = alertReport.isGcsAbnormal, modifier = Modifier.weight(0.85f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        News2Badge(v.news2Score, v.gcs)
                                        Text(
                                            "Last: ${ClinicalTimeUtils.formatTime24(v.recordedAt)} (${ClinicalTimeUtils.formatRelativeAgo(v.recordedAt)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        "No vitals recorded yet today.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ClinicalPalette.watchFg
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilledTonalButton(
                                        onClick = { activeVitalIndex = idx },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Record Vitals")
                                    }
                                    Button(
                                        onClick = { onOpenPatient(p.id) },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(0.75f)
                                    ) { Text("Chart") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentIdx = activeVitalIndex
    if (currentIdx != null && currentIdx in orderedCharts.indices) {
        val currentChart = orderedCharts[currentIdx]
        val nextChart = orderedCharts.getOrNull(currentIdx + 1)
        QuickVitalsDialog(
            chart = currentChart,
            onDismiss = { activeVitalIndex = null },
            onSave = { vital ->
                viewModel.recordVital(vital)
                activeVitalIndex = null
            },
            nextRoomButtonLabel = nextChart?.let { "Save & Next (${it.patient.roomNumber}) →" },
            onSaveAndNext = if (nextChart != null) { vital ->
                viewModel.recordVital(vital, showToast = false)
                activeVitalIndex = currentIdx + 1
            } else null
        )
    }
}
