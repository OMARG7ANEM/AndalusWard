package com.andalushospital.warddoctor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.SectionHeader
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape

/**
 * Start-of-Shift & End-of-Shift Handover Center (PixelPlayer Material 3 Expressive style):
 * Features PixelPlayer-inspired 2-column vibrant action tiles (Scan Paper Sheet / Dictate Voice),
 * On-Call Roster card, Offline Bedside Ward Calculators, and SBAR shift handover exporter!
 */
@Composable
fun HandoverAndTeamScreen(
    viewModel: WardViewModel,
    onOpenAiHub: () -> Unit,
    onOpenAiPaperScan: () -> Unit = onOpenAiHub,
    onOpenResidentsSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCalculators: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    val rawSbar = remember(prefs, activeFloor, charts) {
        viewModel.buildCurrentSbarHandover()
    }
    val displayedHandover = aiState.polishedSbar ?: rawSbar

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // 1. EXPRESSIVE HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Handover",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${activeFloor.title} • ${prefs.shiftDateLabel} • ${prefs.activeShiftDisplayLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveTonalIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
                circular = true
            )
        }

        // 2. ROUNDED WORKSPACE SHEET
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // PixelPlayer-inspired 2-column Expressive Hero Tiles (Receive Handover)
                Text(
                    text = "Receive Shift Handover",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExpressiveFeatureTile(
                        title = "Scan Paper\nSheet",
                        subtitle = "Handwritten OCR",
                        icon = Icons.Rounded.CameraAlt,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onOpenAiPaperScan,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveFeatureTile(
                        title = "Dictate\nVoice Note",
                        subtitle = "Arabic + English",
                        icon = Icons.Rounded.Mic,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onOpenAiHub,
                        modifier = Modifier.weight(1f)
                    )
                }

                // On-Call Residents & Consultants Roster Card
                Card(
                    onClick = onOpenResidentsSheet,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = CardExpressiveShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Today's Residents & Consultants", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Sign-under residents & backup specialty consultants (AI photo scan supported)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Offline Bedside Clinical Calculators & Emergency Protocols Card
                Card(
                    onClick = onOpenCalculators,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = CardExpressiveShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ward Calculators & 3 AM Protocols", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "OB/EDD & Rh Anti-D • IV Drip • MAP • Corrected Ca/Na • CrCl • Blood & K+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Outgoing SBAR Shift Handover
                SectionHeader(
                    title = "Outgoing SBAR Handover (${charts.size} Rooms)",
                    subtitle = "Prioritizes Alerts, Critical, Post-ICU & OR patients automatically"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Shift Handover", displayedHandover))
                            viewModel.showMessage("SBAR Handover copied — ready for WhatsApp!")
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy SBAR")
                    }
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, displayedHandover)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Shift Handover"))
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        enabled = !aiState.isLoading,
                        onClick = {
                            if (prefs.hasAiConfigured) viewModel.polishHandoverWithAi()
                            else onOpenSettings()
                        },
                        shape = CircleShape
                    ) {
                        if (aiState.isLoading && aiState.loadingLabel.contains("SBAR", true)) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (prefs.hasAiConfigured) "Polish with Clinical AI" else "Setup Free AI to Polish")
                    }
                    if (aiState.polishedSbar != null) {
                        TextButton(onClick = { viewModel.clearPolishedSbar() }) {
                            Text("Use Standard")
                        }
                    }
                }

                // SBAR Preview Box
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = CardExpressiveShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Text(
                        text = displayedHandover,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * PixelPlayer Genre-Card style expressive feature tile (bold top-left title + subtle watermark icon bottom-right).
 */
@Composable
private fun ExpressiveFeatureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CardExpressiveShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.height(126.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.22f),
                modifier = Modifier
                    .size(58.dp)
                    .align(Alignment.BottomEnd)
            )
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}
