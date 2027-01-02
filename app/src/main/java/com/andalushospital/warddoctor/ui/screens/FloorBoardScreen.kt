package com.andalushospital.warddoctor.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andalushospital.warddoctor.data.entity.FloorConfigEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.domain.VitalAlertEvaluator
import com.andalushospital.warddoctor.domain.VitalThresholdReport
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.ExpressivePillTab
import com.andalushospital.warddoctor.ui.components.ExpressiveTonalIconButton
import com.andalushospital.warddoctor.ui.components.ExpressiveWorkspaceSheet
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.QuickActionChip
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.theme.CardExpressiveShape
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloorBoardScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenAiHub: (Int?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenResidentsSheet: () -> Unit,
    onBackToSheet: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val prefs by viewModel.sessionPrefs.collectAsState()
    val floors by viewModel.floors.collectAsState()
    val activeFloor by viewModel.activeFloor.collectAsState()
    val charts by viewModel.activeFloorCharts.collectAsState()
    val statsMap by viewModel.floorStatsMap.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()
    val doctors by viewModel.doctors.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var selectedJourneyTab by remember { mutableStateOf("ALL") } // ALL, ALERTS, IN_OR, POST_OP, PRE_OP, ICU, WARD_ER, DISCHARGE
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedDoctor by remember { mutableStateOf<String?>(null) }

    val thresholds = prefs.vitalThresholds
    val alertChartsCount = remember(charts, thresholds) {
        charts.count { VitalAlertEvaluator.evaluate(it.latestVital, thresholds).hasAlert }
    }

    var showShiftSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var admitPreselectedRoom by remember { mutableStateOf<Int?>(null) }
    var showAdmitDialog by remember { mutableStateOf(false) }
    var quickVitalChart by remember { mutableStateOf<PatientFullChart?>(null) }
    var quickEventChart by remember { mutableStateOf<PatientFullChart?>(null) }
    var quickCallChart by remember { mutableStateOf<PatientFullChart?>(null) }

    val activeFloorStats = statsMap[activeFloor.floorNumber]
    val doctorsOnFloor = remember(charts) {
        charts.mapNotNull { it.patient.attendingDoctorName.takeIf { n -> n.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }

    val categoriesOnFloor = remember(charts) {
        buildList {
            if (charts.any { it.patient.isPostIcu || it.patient.specialty == Specialty.POST_ICU }) {
                add("Post-ICU")
            }
            charts.map { it.displaySpecialty }
                .distinct()
                .filter { it != "Post-ICU" }
                .sorted()
                .forEach { add(it) }
        }
    }

    val activeExtraFilterCount = (if (selectedCategory != null) 1 else 0) + (if (selectedDoctor != null) 1 else 0)

    val filteredCharts = remember(charts, searchQuery, selectedJourneyTab, selectedCategory, selectedDoctor, thresholds) {
        charts.filter { chart ->
            val p = chart.patient
            val matchesQuery = searchQuery.isBlank() ||
                p.fullName.contains(searchQuery, ignoreCase = true) ||
                p.roomNumber.toString().contains(searchQuery) ||
                p.primaryDiagnosis.contains(searchQuery, ignoreCase = true) ||
                p.attendingDoctorName.contains(searchQuery, ignoreCase = true) ||
                chart.displaySpecialty.contains(searchQuery, ignoreCase = true)

            val matchesJourney = when (selectedJourneyTab) {
                "ALERTS" -> VitalAlertEvaluator.evaluate(chart.latestVital, thresholds).hasAlert
                "WARD_ER" -> p.careStatus == CareStatus.ADMITTED || p.careStatus == CareStatus.FROM_ER
                "PRE_OP" -> p.careStatus == CareStatus.PRE_OP
                "IN_OR" -> p.careStatus == CareStatus.IN_OR
                "POST_OP" -> p.careStatus == CareStatus.POST_OP
                "ICU" -> p.isPostIcu || p.careStatus == CareStatus.POST_ICU || p.careStatus == CareStatus.IN_ICU || p.specialty == Specialty.POST_ICU
                "DISCHARGE" -> p.careStatus == CareStatus.DISCHARGE_PLANNED
                else -> true
            }

            val matchesCat = when (selectedCategory) {
                null -> true
                "Post-ICU" -> p.isPostIcu || p.specialty == Specialty.POST_ICU
                else -> chart.displaySpecialty.equals(selectedCategory, ignoreCase = true)
            }

            val matchesDoc = selectedDoctor == null ||
                p.attendingDoctorName.equals(selectedDoctor, ignoreCase = true)

            matchesQuery && matchesJourney && matchesCat && matchesDoc
        }.sortedWith(
            compareByDescending<PatientFullChart> {
                VitalAlertEvaluator.evaluate(it.latestVital, thresholds).hasAlert
            }.thenBy { it.patient.roomNumber }
        )
    }

    // ==================== PIXELPLAYER-STYLE EXPRESSIVE CANVAS + ROUNDED SHEET ====================
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
    ) {
        // 1. TOP NAVIGATION BAR (Unmistakable 1-tap return to Ward Sheet — Trunk Test Q4 PASS)
        val ar = L10n.isArabic
        if (onBackToSheet != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onBackToSheet,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (ar) "العودة لورقة الدور" else "Back to Ward Sheet",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (ar) "ورقة الدور" else "Ward Sheet",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Badge,
                        contentDescription = "On-Call Residents & Consultants",
                        onClick = onOpenResidentsSheet,
                        circular = true
                    )
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings & Customization",
                        onClick = onOpenSettings,
                        circular = true
                    )
                }
            }
        }

        // 1b. BOLD EXPRESSIVE FLOOR TITLE HEADER (Full width, clear view badge, zero clutter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = if (onBackToSheet != null) 4.dp else 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showShiftSheet = true }
                    .padding(vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = activeFloor.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Switch Floor or Shift",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    ClinicalPill(
                        text = if (ar) "كروت الحالات" else "Cards",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                val paperPending = activeFloorStats?.unchartedPaperCount ?: 0
                Text(
                    text = buildString {
                        append(prefs.hospitalName)
                        append(" • ")
                        append("${charts.size}/${activeFloor.roomCount} rooms")
                        if (paperPending > 0) append(" • $paperPending paper")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onBackToSheet == null) {
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Badge,
                        contentDescription = "On-Call Residents & Consultants",
                        onClick = onOpenResidentsSheet,
                        circular = true
                    )
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings & Customization",
                        onClick = onOpenSettings,
                        circular = true
                    )
                }
            }
        }

        // 2. SINGLE CRISP PIXELPLAYER PILL TAB ROW (Exact 40.dp uniform height, 100% aligned!)
        val inOrCnt = charts.count { it.patient.careStatus == CareStatus.IN_OR }
        val postOpCnt = charts.count { it.patient.careStatus == CareStatus.POST_OP }
        val preOpCnt = charts.count { it.patient.careStatus == CareStatus.PRE_OP }
        val icuCnt = charts.count {
            it.patient.isPostIcu || it.patient.careStatus == CareStatus.POST_ICU ||
                it.patient.careStatus == CareStatus.IN_ICU || it.patient.specialty == Specialty.POST_ICU
        }
        val disCnt = charts.count { it.patient.careStatus == CareStatus.DISCHARGE_PLANNED }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressivePillTab(
                label = "All (${charts.size})",
                selected = selectedJourneyTab == "ALL",
                onClick = { selectedJourneyTab = "ALL" }
            )
            if (alertChartsCount > 0) {
                ExpressivePillTab(
                    label = "Alerts ($alertChartsCount)",
                    selected = selectedJourneyTab == "ALERTS",
                    onClick = {
                        selectedJourneyTab = if (selectedJourneyTab == "ALERTS") "ALL" else "ALERTS"
                    },
                    icon = Icons.Rounded.Warning,
                    selectedContainerColor = ClinicalPalette.allergyBg,
                    selectedContentColor = ClinicalPalette.allergyFg,
                    unselectedContainerColor = ClinicalPalette.criticalBg,
                    unselectedContentColor = ClinicalPalette.criticalFg
                )
            }
            if (inOrCnt > 0 || selectedJourneyTab == "IN_OR") {
                ExpressivePillTab(
                    label = "In OR ($inOrCnt)",
                    selected = selectedJourneyTab == "IN_OR",
                    onClick = { selectedJourneyTab = "IN_OR" },
                    selectedContainerColor = ClinicalPalette.inOrBg,
                    selectedContentColor = ClinicalPalette.inOrFg
                )
            }
            if (postOpCnt > 0 || selectedJourneyTab == "POST_OP") {
                ExpressivePillTab(
                    label = "Post-Op ($postOpCnt)",
                    selected = selectedJourneyTab == "POST_OP",
                    onClick = { selectedJourneyTab = "POST_OP" },
                    selectedContainerColor = ClinicalPalette.postOpBg,
                    selectedContentColor = ClinicalPalette.postOpFg
                )
            }
            if (preOpCnt > 0 || selectedJourneyTab == "PRE_OP") {
                ExpressivePillTab(
                    label = "Pre-Op ($preOpCnt)",
                    selected = selectedJourneyTab == "PRE_OP",
                    onClick = { selectedJourneyTab = "PRE_OP" },
                    selectedContainerColor = ClinicalPalette.watchBg,
                    selectedContentColor = ClinicalPalette.watchFg
                )
            }
            if (icuCnt > 0 || selectedJourneyTab == "ICU") {
                ExpressivePillTab(
                    label = "Post-ICU ($icuCnt)",
                    selected = selectedJourneyTab == "ICU",
                    onClick = { selectedJourneyTab = "ICU" },
                    selectedContainerColor = ClinicalPalette.postIcuBg,
                    selectedContentColor = ClinicalPalette.postIcuFg
                )
            }
            ExpressivePillTab(
                label = "Ward / ER",
                selected = selectedJourneyTab == "WARD_ER",
                onClick = { selectedJourneyTab = "WARD_ER" }
            )
            if (disCnt > 0 || selectedJourneyTab == "DISCHARGE") {
                ExpressivePillTab(
                    label = "Discharge ($disCnt)",
                    selected = selectedJourneyTab == "DISCHARGE",
                    onClick = { selectedJourneyTab = "DISCHARGE" },
                    selectedContainerColor = ClinicalPalette.dischargeBg,
                    selectedContentColor = ClinicalPalette.dischargeFg
                )
            }
        }

        // 3. PIXELPLAYER ROUNDED WORKSPACE SHEET (Clean Toolbar + Patients / Room Map — ZERO overlapping FABs!)
        ExpressiveWorkspaceSheet(modifier = Modifier.weight(1f)) {
            // Sheet Action Header (Left: Primary Pill Action | Right: Aligned Rounded-Square Tonal Tools)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Iconic Expressive Pill Action (Voice / Scan — 1 tap, never covers patient data!)
                Surface(
                    onClick = { onOpenAiHub(null) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.height(44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "AI Voice / Scan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Perfectly Aligned Action Tools (Admit +, Search, Filter Specialty/Dr, Grid/List)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Admit Patient",
                        onClick = {
                            admitPreselectedRoom = null
                            showAdmitDialog = true
                        },
                        circular = false,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                    ExpressiveTonalIconButton(
                        icon = if (showSearchBar && searchQuery.isBlank()) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search Cases",
                        onClick = {
                            if (showSearchBar && searchQuery.isNotBlank()) {
                                searchQuery = ""
                            } else {
                                showSearchBar = !showSearchBar
                            }
                        },
                        circular = false,
                        active = showSearchBar || searchQuery.isNotBlank()
                    )
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Filter by Specialty or Doctor",
                        onClick = { showFilterSheet = true },
                        circular = false,
                        active = activeExtraFilterCount > 0,
                        badgeCount = activeExtraFilterCount
                    )
                    ExpressiveTonalIconButton(
                        icon = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                        contentDescription = "Switch List / Room Map",
                        onClick = { isGridView = !isGridView },
                        circular = false,
                        active = isGridView
                    )
                }
            }

            // Collapsible Pill Search Bar (PixelPlayer Search style)
            AnimatedVisibility(
                visible = showSearchBar || searchQuery.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Room, patient name, doctor, or diagnosis...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Active Filter Pills (Only visible when Specialty or Consultant Rounds is active!)
            if (selectedDoctor != null || selectedCategory != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    selectedDoctor?.let { doc ->
                        Surface(
                            onClick = { selectedDoctor = null },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Round: $doc", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.Close, contentDescription = "Clear Doctor", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    selectedCategory?.let { cat ->
                        Surface(
                            onClick = { selectedCategory = null },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(cat, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.Close, contentDescription = "Clear Specialty", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // MAIN CONTENT: Expressive Visual Room Map OR Clean Scannable Patient Cards
            val dialDoctor = remember(context) {
                { phone: String ->
                    if (phone.isNotBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        }
                    }
                }
            }
            if (isGridView) {
                val roomChartMap = remember(charts) { charts.associateBy { it.patient.roomNumber } }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeFloor.roomNumbers, key = { it }, contentType = { "room_tile" }) { roomNum ->
                        val chart = roomChartMap[roomNum]
                        val hasAlert = remember(chart?.latestVital, thresholds) {
                            chart != null && VitalAlertEvaluator.evaluate(chart.latestVital, thresholds).hasAlert
                        }
                        RoomGridTile(
                            roomNumber = roomNum,
                            chart = chart,
                            hasVitalAlert = hasAlert,
                            onClick = {
                                if (chart != null) {
                                    onOpenPatient(chart.patient.id)
                                } else {
                                    admitPreselectedRoom = roomNum
                                    showAdmitDialog = true
                                }
                            }
                        )
                    }
                }
            } else {
                if (filteredCharts.isEmpty()) {
                    EmptyWardState(
                        icon = Icons.Rounded.LocalHospital,
                        title = if (charts.isEmpty()) "${activeFloor.title} is Empty" else "No Matching Cases",
                        subtitle = if (charts.isEmpty()) {
                            "Tap + to admit a patient or use AI Voice / Scan to import the shift handover sheet."
                        } else {
                            "Try clearing your active filters or switching tabs."
                        },
                        actionLabel = if (charts.isEmpty()) "Admit First Case" else "Clear Filters",
                        onAction = {
                            if (charts.isEmpty()) {
                                admitPreselectedRoom = null
                                showAdmitDialog = true
                            } else {
                                searchQuery = ""
                                selectedJourneyTab = "ALL"
                                selectedCategory = null
                                selectedDoctor = null
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredCharts, key = { it.patient.id }, contentType = { "patient_card" }) { chart ->
                            val alertReport = remember(chart.latestVital, thresholds) {
                                VitalAlertEvaluator.evaluate(chart.latestVital, thresholds)
                            }
                            PatientFloorCard(
                                chart = chart,
                                alertReport = alertReport,
                                onOpenChart = { onOpenPatient(chart.patient.id) },
                                onQuickVitals = { quickVitalChart = chart },
                                onQuickEvent = { quickEventChart = chart },
                                onQuickCallDoctor = { quickCallChart = chart },
                                onQuickVoice = { onOpenAiHub(chart.patient.roomNumber) },
                                onDialDoctor = dialDoctor
                            )
                        }
                    }
                }
            }
        }
    }

    // Filter Bottom Sheet (Doctor Rounds + Specialties — clean 1-tap selection!)
    if (showFilterSheet) {
        FloorFilterBottomSheet(
            doctorsOnFloor = doctorsOnFloor,
            categoriesOnFloor = categoriesOnFloor,
            selectedDoctor = selectedDoctor,
            selectedCategory = selectedCategory,
            onSelectDoctor = { selectedDoctor = it },
            onSelectCategory = { selectedCategory = it },
            onClearAll = {
                selectedDoctor = null
                selectedCategory = null
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    // Shift & Floor Selector Bottom Sheet
    if (showShiftSheet) {
        ShiftAndFloorSheet(
            viewModel = viewModel,
            floors = floors,
            statsMap = statsMap,
            onDismiss = { showShiftSheet = false }
        )
    }

    // Admit New Patient Dialog
    if (showAdmitDialog) {
        val occupiedRooms = remember(charts) { charts.map { it.patient.roomNumber }.toSet() }
        val availableRooms = activeFloor.roomNumbers.filter { it !in occupiedRooms }
        AdmitPatientDialog(
            floor = activeFloor,
            availableRooms = availableRooms,
            preselectedRoom = admitPreselectedRoom,
            doctors = doctors,
            customSpecialties = customOptions.filter { it.optionType == CustomOptionType.SPECIALTY }.map { it.label },
            customTags = customOptions.filter { it.optionType == CustomOptionType.CLINICAL_TAG }.map { it.label },
            onAddCustomSpecialty = { viewModel.addCustomOption(CustomOptionType.SPECIALTY, it) },
            onAddCustomTag = { viewModel.addCustomOption(CustomOptionType.CLINICAL_TAG, it) },
            onDismiss = { showAdmitDialog = false },
            onAdmit = { patient ->
                viewModel.admitPatient(patient) { id ->
                    showAdmitDialog = false
                    onOpenPatient(id)
                }
            }
        )
    }

    // Quick Vitals Sheet right from card
    quickVitalChart?.let { target ->
        QuickVitalsDialog(
            chart = target,
            onDismiss = { quickVitalChart = null },
            onSave = { vital ->
                viewModel.recordVital(vital)
                quickVitalChart = null
            }
        )
    }

    // Quick Event Dialog right from card
    quickEventChart?.let { target ->
        QuickEventDialog(
            patient = target.patient,
            customEventPresets = customOptions.filter { it.optionType == CustomOptionType.EVENT_PRESET }.map { it.label },
            onAddCustomPreset = { viewModel.addCustomOption(CustomOptionType.EVENT_PRESET, it) },
            onDismiss = { quickEventChart = null },
            onSave = { ev ->
                viewModel.logEvent(ev)
                quickEventChart = null
            }
        )
    }

    // Quick Doctor Call & Order Dispatcher right from card
    quickCallChart?.let { target ->
        DoctorCallDispatcherDialog(
            patient = target.patient,
            doctors = doctors,
            onDismiss = { quickCallChart = null },
            onSave = { evType, severity, title, details, contacted, mode, response, orders ->
                viewModel.logDoctorCallWithOrders(
                    patient = target.patient,
                    eventType = evType,
                    severity = severity,
                    title = title,
                    details = details,
                    contactedPerson = contacted,
                    contactMode = mode,
                    doctorResponse = response,
                    orders = orders
                )
                quickCallChart = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FloorFilterBottomSheet(
    doctorsOnFloor: List<Map.Entry<String, Int>>,
    categoriesOnFloor: List<String>,
    selectedDoctor: String?,
    selectedCategory: String?,
    onSelectDoctor: (String?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter & Consultant Rounds", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (selectedDoctor != null || selectedCategory != null) {
                    TextButton(onClick = onClearAll) { Text("Reset") }
                }
            }

            if (doctorsOnFloor.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Consultant Rounds (1-tap when Dr arrives)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressivePillTab(
                            label = "All Doctors",
                            selected = selectedDoctor == null,
                            onClick = { onSelectDoctor(null) }
                        )
                        doctorsOnFloor.forEach { (doc, count) ->
                            ExpressivePillTab(
                                label = "$doc ($count)",
                                selected = selectedDoctor == doc,
                                onClick = { onSelectDoctor(if (selectedDoctor == doc) null else doc) }
                            )
                        }
                    }
                }
            }

            if (categoriesOnFloor.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Specialty / Clinical Unit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressivePillTab(
                            label = "All Specialties",
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) }
                        )
                        categoriesOnFloor.forEach { cat ->
                            ExpressivePillTab(
                                label = cat,
                                selected = selectedCategory == cat,
                                onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Show Matching Patients", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatientFloorCard(
    chart: PatientFullChart,
    alertReport: VitalThresholdReport,
    onOpenChart: () -> Unit,
    onQuickVitals: () -> Unit,
    onQuickEvent: () -> Unit,
    onQuickCallDoctor: () -> Unit,
    onQuickVoice: () -> Unit,
    onDialDoctor: (String) -> Unit
) {
    val p = chart.patient
    val isVitalRedAlert = alertReport.hasAlert
    val (acBg, acFg) = when {
        isVitalRedAlert -> ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
        p.careStatus == CareStatus.IN_OR -> ClinicalPalette.inOrBg to ClinicalPalette.inOrFg
        else -> ClinicalPalette.acuityColors(p.acuity)
    }

    val cardBg = if (isVitalRedAlert) {
        ClinicalPalette.criticalSurface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val cardBorder = if (isVitalRedAlert) {
        BorderStroke(1.2.dp, ClinicalPalette.criticalAccent.copy(alpha = 0.55f))
    } else null

    Card(
        onClick = onOpenChart,
        shape = CardExpressiveShape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. SLEEK SEMANTIC ALERT CALLOUT (Calm dark/light harmonized crimson — ZERO garish neon box!)
            if (isVitalRedAlert) {
                Surface(
                    color = ClinicalPalette.criticalBg,
                    contentColor = ClinicalPalette.criticalFg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(ClinicalPalette.criticalAccent)
                        )
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(
                            text = "${alertReport.triggeredFlags.joinToString(" • ")} — Notify Dr",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. CORE CLINICAL IDENTITY ROW (Room Tile + Name + Diagnosis + Specialty/Dr + Direct Call)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Expressive Rounded Room Anchor Tile
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 56.dp, height = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(acBg)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = p.roomNumber.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = acFg
                        )
                        Text(
                            text = when {
                                isVitalRedAlert -> "ALERT"
                                p.careStatus == CareStatus.IN_OR -> "IN OR"
                                else -> p.acuity.label.uppercase()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = acFg.copy(alpha = 0.9f),
                            maxLines = 1
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Patient Name + Age/Sex
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = p.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (p.age > 0) {
                            Text(
                                text = "${p.age}${p.gender.shortLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Diagnosis (consistently aligned with card reading edge even when English inside RTL!)
                    if (p.primaryDiagnosis.isNotBlank()) {
                        Text(
                            text = p.primaryDiagnosis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Clean 1-line Doctor & Specialty Metadata
                    Text(
                        text = buildString {
                            append(chart.displaySpecialty)
                            if (p.isPostIcu && !chart.displaySpecialty.contains("ICU", true)) append(" • Post-ICU")
                            if (p.careStatus != CareStatus.ADMITTED) append(" • ${p.careStatus.label}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (p.attendingDoctorName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Badge,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = p.attendingDoctorName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2
                            )
                        }
                    }
                }

                if (p.attendingDoctorPhone.isNotBlank()) {
                    ExpressiveTonalIconButton(
                        icon = Icons.Rounded.Phone,
                        contentDescription = "Call Attending",
                        onClick = { onDialDoctor(p.attendingDoctorPhone) },
                        circular = true,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            // 3. COMPACT SAFETY, OB/GYN (Rh/GA/EDD) & PAPERWORK PILLS
            val obSummaryPill = remember(p.lmpDateIso) {
                com.andalushospital.warddoctor.domain.ObstetricCalculator.compactSummaryPill(p.lmpDateIso)
            }
            val isRhNeg = com.andalushospital.warddoctor.domain.ObstetricCalculator.isRhNegative(p.bloodGroupRh)
            val isObMissingRh = p.bloodGroupRh.isBlank() && (
                p.specialty == Specialty.OB_GYN ||
                    p.customSpecialtyLabel.contains("ob", ignoreCase = true) ||
                    p.customSpecialtyLabel.contains("gyn", ignoreCase = true) ||
                    p.customSpecialtyLabel.contains("نسا", ignoreCase = true)
                )
            val hasObAlert = isRhNeg || isObMissingRh || p.obVaginalBleeding || p.obLiquorLeak || p.obAbdominalPain ||
                p.obFetalMovement.equals("Reduced", true) || p.obFetalMovement.equals("Absent", true)
            val hasFlags = p.allergies.isNotBlank() || p.isNpo || p.isOnAnticoagulant ||
                p.isFallRisk || chart.customTagList.isNotEmpty() || chart.totalUnchartedPaperItems > 0 ||
                p.bloodGroupRh.isNotBlank() || obSummaryPill != null || hasObAlert
            if (hasFlags) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isRhNeg) {
                        ClinicalPill(
                            "Rh- (${p.bloodGroupRh}) • Anti-D",
                            ClinicalPalette.allergyBg,
                            ClinicalPalette.allergyFg,
                            icon = Icons.Rounded.Warning
                        )
                    } else if (p.bloodGroupRh.isNotBlank()) {
                        ClinicalPill("Blood: ${p.bloodGroupRh}", ClinicalPalette.bloodBg, ClinicalPalette.bloodFg)
                    } else if (isObMissingRh) {
                        ClinicalPill(
                            if (com.andalushospital.warddoctor.ui.i18n.L10n.isArabic) "فصيلة / Rh غير مسجّل" else "Rh Missing",
                            ClinicalPalette.watchBg,
                            ClinicalPalette.watchFg,
                            icon = Icons.Rounded.Warning
                        )
                    }
                    if (obSummaryPill != null) {
                        val obFormula = com.andalushospital.warddoctor.domain.ObstetricCalculator.formatObstetricFormula(
                            p.obGravida, p.obNvdCount, p.obCsCount, p.obAbortionCount, p.obstetricSummary
                        )
                        val label = if (obFormula.isNotBlank()) "$obFormula • $obSummaryPill" else obSummaryPill
                        ClinicalPill(label, ClinicalPalette.postIcuBg, ClinicalPalette.postIcuFg)
                    }
                    if (p.obFetalMovement.equals("Absent", true) || p.obFetalMovement.equals("Reduced", true)) {
                        ClinicalPill(
                            "Fetal Mvmt: ${p.obFetalMovement}",
                            ClinicalPalette.criticalBg,
                            ClinicalPalette.criticalFg,
                            icon = Icons.Rounded.Warning
                        )
                    }
                    if (p.obVaginalBleeding) {
                        ClinicalPill("PV Bleeding", ClinicalPalette.criticalBg, ClinicalPalette.criticalFg)
                    }
                    if (p.obLiquorLeak) {
                        ClinicalPill("Liquor Leak", ClinicalPalette.inOrBg, ClinicalPalette.inOrFg)
                    }
                    if (p.obAbdominalPain) {
                        ClinicalPill("Abd Pain", ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                    }
                    if (p.allergies.isNotBlank()) {
                        ClinicalPill(
                            "Allergy: ${p.allergies}",
                            ClinicalPalette.allergyBg,
                            ClinicalPalette.allergyFg,
                            icon = Icons.Rounded.Warning
                        )
                    }
                    if (p.isNpo) {
                        ClinicalPill("NPO", ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                    }
                    if (p.isOnAnticoagulant) {
                        ClinicalPill("Anticoag", ClinicalPalette.bloodBg, ClinicalPalette.bloodFg)
                    }
                    if (p.isFallRisk) {
                        ClinicalPill("Fall Risk", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (chart.totalUnchartedPaperItems > 0) {
                        ClinicalPill(
                            "${chart.totalUnchartedPaperItems} Paper Pending",
                            ClinicalPalette.watchBg,
                            ClinicalPalette.watchFg,
                            icon = Icons.Rounded.Description
                        )
                    }
                    chart.customTagList.forEach { tag ->
                        ClinicalPill(tag, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            // 4. HARMONIOUS 4-COLUMN VITALS STRIP (Theme-aware! Only abnormal values glow crimson!)
            val v = chart.latestVital
            if (v != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VitalMetricCell(
                        label = "BP",
                        value = if (v.bpSystolic != null && v.bpDiastolic != null) "${v.bpSystolic}/${v.bpDiastolic}" else "—",
                        isAbnormal = alertReport.isBpAbnormal,
                        modifier = Modifier.weight(1.15f)
                    )
                    VitalMetricCell(
                        label = "Pulse",
                        value = v.heartRate?.toString() ?: "—",
                        isAbnormal = alertReport.isHrAbnormal,
                        modifier = Modifier.weight(0.85f)
                    )
                    VitalMetricCell(
                        label = "SpO₂",
                        value = v.spo2?.let { "$it%" } ?: "—",
                        isAbnormal = alertReport.isSpo2Abnormal,
                        modifier = Modifier.weight(0.85f)
                    )
                    VitalMetricCell(
                        label = "GCS",
                        value = "${v.gcs ?: 15}/15",
                        isAbnormal = alertReport.isGcsAbnormal,
                        modifier = Modifier.weight(0.85f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    News2Badge(v.news2Score, v.gcs)
                    Text(
                        text = buildString {
                            if (v.rbs != null) append("RBS ${v.rbs}  •  ")
                            if (v.temperature != null) append("${"%.1f".format(v.temperature)}°C  •  ")
                            append(ClinicalTimeUtils.formatTime24(v.recordedAt))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 5. SLEEK 1-LINE LATEST EVENT PREVIEW (Keeps 2+ patient cards visible without truncation clutter!)
            val ev = chart.latestEvent
            if (ev != null) {
                val dotColor = when (ev.severity.name) {
                    "CRITICAL" -> ClinicalPalette.criticalAccent
                    "WARNING" -> ClinicalPalette.watchFg
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ClinicalTimeUtils.formatTimeRange(ev.createdAt, ev.endAt)} • ${ev.title}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val detailLine = ev.doctorResponse.ifBlank { ev.details }
                            if (detailLine.isNotBlank()) {
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // 6. CLEAN 1-TAP QUICK ACTION PILLS (Exact equal alignment, ZERO FAB overlap!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickActionChip("Vitals", Icons.Rounded.MonitorHeart, onQuickVitals, Modifier.weight(1f), emphasized = true)
                QuickActionChip("Event", Icons.AutoMirrored.Rounded.NoteAdd, onQuickEvent, Modifier.weight(1f))
                QuickActionChip("Call Dr", Icons.Rounded.Phone, onQuickCallDoctor, Modifier.weight(1f), emphasized = isVitalRedAlert)
                QuickActionChip("Voice", Icons.Rounded.Mic, onQuickVoice, Modifier.weight(0.95f))
            }
        }
    }
}

/**
 * PixelPlayer-inspired Expressive Room Grid Tile (2-column spacious rounded-22dp tonal cards!).
 */
@Composable
private fun RoomGridTile(
    roomNumber: Int,
    chart: PatientFullChart?,
    hasVitalAlert: Boolean,
    onClick: () -> Unit
) {
    if (chart == null) {
        Surface(
            onClick = onClick,
            shape = CardExpressiveShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.height(132.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    roomNumber.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Empty • Admit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    } else {
        val p = chart.patient
        val (acBg, acFg) = when {
            hasVitalAlert -> ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
            p.careStatus == CareStatus.IN_OR -> ClinicalPalette.inOrBg to ClinicalPalette.inOrFg
            else -> ClinicalPalette.acuityColors(p.acuity)
        }
        Surface(
            onClick = onClick,
            shape = CardExpressiveShape,
            color = acBg,
            contentColor = acFg,
            border = if (hasVitalAlert) BorderStroke(1.5.dp, ClinicalPalette.criticalAccent) else null,
            modifier = Modifier.height(132.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        roomNumber.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = acFg
                    )
                    Surface(
                        shape = CircleShape,
                        color = acFg.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = when {
                                hasVitalAlert -> "ALERT"
                                p.careStatus == CareStatus.IN_OR -> "IN OR"
                                p.isPostIcu -> "POST-ICU"
                                else -> p.specialty.shortCode
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = acFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        p.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = acFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (p.attendingDoctorName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Badge,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = acFg
                            )
                            Text(
                                p.attendingDoctorName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = acFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    val v = chart.latestVital
                    Text(
                        text = when {
                            p.careStatus == CareStatus.IN_OR -> "In Operating Room"
                            v != null && v.bpSystolic != null -> "BP ${v.bpSystolic}/${v.bpDiastolic ?: "-"} • SpO₂ ${v.spo2 ?: "-"}%"
                            else -> p.careStatus.label
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = acFg.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftAndFloorSheet(
    viewModel: WardViewModel,
    floors: List<FloorConfigEntity>,
    statsMap: Map<Int, com.andalushospital.warddoctor.data.model.FloorStats>,
    onDismiss: () -> Unit
) {
    val prefs by viewModel.sessionPrefs.collectAsState()
    val customOptions by viewModel.customOptions.collectAsState()

    var selectedFloorNum by remember { mutableStateOf(prefs.activeFloorNumber) }
    var selectedShiftType by remember { mutableStateOf(prefs.shiftType) }
    var customShiftLabel by remember { mutableStateOf(prefs.customShiftLabel) }
    var dateLabel by remember { mutableStateOf(prefs.shiftDateLabel) }
    var doctorName by remember { mutableStateOf(prefs.doctorName) }

    var showAddFloorDialog by remember { mutableStateOf(false) }
    var showAddShiftDialog by remember { mutableStateOf(false) }

    val customShifts = customOptions.filter { it.optionType == CustomOptionType.SHIFT_TYPE }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Select Shift & Assigned Floor",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Pick the floor you are covering this shift at ${prefs.hospitalName}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Floor Picker Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Assigned Floor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAddFloorDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Floor")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                floors.forEach { fl ->
                    val stats = statsMap[fl.floorNumber]
                    val isSel = fl.floorNumber == selectedFloorNum
                    Surface(
                        onClick = { selectedFloorNum = fl.floorNumber },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (isSel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.width(154.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                fl.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Rooms ${fl.roomRangeLabel} (${fl.roomCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${stats?.occupiedCount ?: 0} occupied • ${stats?.criticalCount ?: 0} crit",
                                style = MaterialTheme.typography.labelMedium,
                                color = if ((stats?.criticalCount ?: 0) > 0) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Shift Type Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Shift Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAddShiftDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom Shift")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShiftType.entries.forEach { st ->
                    FilterChip(
                        selected = customShiftLabel.isBlank() && selectedShiftType == st,
                        onClick = {
                            selectedShiftType = st
                            customShiftLabel = ""
                        },
                        shape = CircleShape,
                        label = { Text(st.label) }
                    )
                }
                customShifts.forEach { opt ->
                    FilterChip(
                        selected = customShiftLabel == opt.label,
                        onClick = { customShiftLabel = opt.label },
                        shape = CircleShape,
                        label = { Text(opt.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Shift Date") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = doctorName,
                    onValueChange = { doctorName = it },
                    label = { Text("Your Name") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    viewModel.startOrSwitchShift(
                        floorNumber = selectedFloorNum,
                        shiftType = selectedShiftType,
                        customShiftLabel = customShiftLabel,
                        dateLabel = dateLabel,
                        doctorName = doctorName
                    )
                    onDismiss()
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Start / Switch to Selected Floor", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddFloorDialog) {
        AddOrEditFloorDialog(
            initial = null,
            onDismiss = { showAddFloorDialog = false },
            onSave = { fl ->
                viewModel.saveFloorConfig(fl)
                selectedFloorNum = fl.floorNumber
                showAddFloorDialog = false
            }
        )
    }

    if (showAddShiftDialog) {
        com.andalushospital.warddoctor.ui.components.AddCustomOptionDialog(
            title = "Add Custom Shift Type",
            primaryLabel = "Shift Label (e.g. 16h Night Duty)",
            secondaryLabel = "Hours (e.g. 16:00–08:00)",
            onDismiss = { showAddShiftDialog = false },
            onSave = { label, hours ->
                viewModel.addCustomOption(CustomOptionType.SHIFT_TYPE, label, hours)
                customShiftLabel = label
            }
        )
    }
}

@Composable
fun AddOrEditFloorDialog(
    initial: FloorConfigEntity?,
    onDismiss: () -> Unit,
    onSave: (FloorConfigEntity) -> Unit
) {
    var floorNumText by remember { mutableStateOf(initial?.floorNumber?.toString() ?: "") }
    var titleText by remember { mutableStateOf(initial?.title ?: "") }
    var roomCountText by remember { mutableStateOf(initial?.roomCount?.toString() ?: "16") }
    var roomBaseText by remember { mutableStateOf(initial?.roomBase?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add New Floor" else "Edit ${initial.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = floorNumText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        floorNumText = digits
                        val num = digits.toIntOrNull()
                        if (initial == null && num != null) {
                            titleText = HospitalTopology.ordinalFloorTitle(num)
                            roomBaseText = (num * 100).toString()
                        }
                    },
                    enabled = initial == null,
                    label = { Text("Floor Number (e.g. 4, 8, 11)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Floor Name (e.g. 8th Floor / VIP Wing)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roomCountText,
                        onValueChange = { roomCountText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Room Count") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = roomBaseText,
                        onValueChange = { roomBaseText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Room Prefix (e.g. 800)") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                val base = roomBaseText.toIntOrNull() ?: 0
                val count = roomCountText.toIntOrNull()?.coerceIn(1, 50) ?: 1
                Text(
                    "Preview rooms: ${base + 1} – ${base + count}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            val fNum = floorNumText.toIntOrNull()
            val cnt = roomCountText.toIntOrNull()?.coerceIn(1, 50)
            TextButton(
                enabled = fNum != null && cnt != null && titleText.isNotBlank(),
                onClick = {
                    val num = fNum!!
                    val base = roomBaseText.toIntOrNull() ?: (num * 100)
                    onSave(
                        FloorConfigEntity(
                            floorNumber = num,
                            title = titleText.trim(),
                            shortTitle = "Floor $num",
                            roomCount = cnt!!,
                            roomBase = base,
                            sortOrder = initial?.sortOrder ?: num,
                            isDefault = initial?.isDefault ?: false
                        )
                    )
                }
            ) { Text("Save Floor") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
