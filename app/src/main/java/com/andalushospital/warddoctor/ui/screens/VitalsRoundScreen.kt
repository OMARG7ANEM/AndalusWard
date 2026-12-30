package com.andalushospital.warddoctor.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

/**
 * Fast Room-to-Room Vitals Rounding Screen:
 * Shows progress across all occupied rooms on the active floor, prioritizes overdue/unvitaled rooms,
 * and lets the doctor walk room-by-room with "Save & Next Room ->" in 4 seconds per patient!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VitalsRoundScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenResidentsSheet: () -> Unit
) {
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Vitals Round Mode", fontWeight = FontWeight.Bold)
                        Text(
                            "${activeFloor.title} • BP, Pulse, SpO2 & Ward GCS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = onOpenResidentsSheet) {
                        Icon(Icons.Default.Badge, contentDescription = "On-Call Team")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (orderedCharts.isEmpty()) {
                EmptyWardState(
                    icon = Icons.Default.MonitorHeart,
                    title = "No Patients on ${activeFloor.title}",
                    subtitle = "Admit patients or switch floors to start your vitals round."
                )
            } else {
                // Progress Card + Start Round Button
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Round Progress (Last 4h)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "$checkedRecentlyCount of ${orderedCharts.size} rooms checked",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Button(onClick = { activeVitalIndex = 0 }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start Round")
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = sortDueFirst,
                                onClick = { sortDueFirst = true },
                                label = { Text("Due First") }
                            )
                            FilterChip(
                                selected = !sortDueFirst,
                                onClick = { sortDueFirst = false },
                                label = { Text("By Room #") }
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(orderedCharts, key = { _, c -> c.patient.id }) { idx, chart ->
                        val p = chart.patient
                        val v = chart.latestVital
                        val isFresh = v != null && (now - v.recordedAt) < fourHoursMs
                        Card(
                            onClick = { activeVitalIndex = idx },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(
                                1.dp,
                                if (!isFresh) ClinicalPalette.watchFg.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ClinicalPill(
                                            text = "Room ${p.roomNumber}",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Column {
                                            Text(p.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${chart.displaySpecialty} • ${p.primaryDiagnosis}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (isFresh) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Checked", tint = ClinicalPalette.stableFg)
                                    } else {
                                        Icon(Icons.Default.Schedule, contentDescription = "Due", tint = ClinicalPalette.watchFg)
                                    }
                                }

                                if (v != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        VitalMetricCell(
                                            "BP",
                                            if (v.bpSystolic != null && v.bpDiastolic != null) "${v.bpSystolic}/${v.bpDiastolic}" else "—",
                                            isAbnormal = (v.bpSystolic != null && (v.bpSystolic <= 95 || v.bpSystolic >= 160)),
                                            modifier = Modifier.weight(1.1f)
                                        )
                                        VitalMetricCell("Pulse", v.heartRate?.toString() ?: "—", isAbnormal = v.heartRate != null && (v.heartRate > 110 || v.heartRate < 50), modifier = Modifier.weight(0.85f))
                                        VitalMetricCell("SpO2", v.spo2?.let { "$it%" } ?: "—", isAbnormal = v.spo2 != null && v.spo2 < 94, modifier = Modifier.weight(0.85f))
                                        VitalMetricCell("GCS", "${v.gcs ?: 15}/15", isAbnormal = (v.gcs ?: 15) < 15, modifier = Modifier.weight(0.85f))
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
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Record Vitals")
                                    }
                                    Button(
                                        onClick = { onOpenPatient(p.id) },
                                        modifier = Modifier.weight(0.75f)
                                    ) { Text("Open Chart") }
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
