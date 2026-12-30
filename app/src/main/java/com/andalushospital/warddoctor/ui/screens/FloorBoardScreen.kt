package com.andalushospital.warddoctor.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.andalushospital.warddoctor.data.entity.PatientEntity
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.CustomOptionType
import com.andalushospital.warddoctor.data.model.Gender
import com.andalushospital.warddoctor.data.model.HospitalTopology
import com.andalushospital.warddoctor.data.model.PatientFullChart
import com.andalushospital.warddoctor.data.model.ShiftType
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.domain.ClinicalTimeUtils
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.components.ClinicalPill
import com.andalushospital.warddoctor.ui.components.EmptyWardState
import com.andalushospital.warddoctor.ui.components.News2Badge
import com.andalushospital.warddoctor.ui.components.QuickActionChip
import com.andalushospital.warddoctor.ui.components.VitalMetricCell
import com.andalushospital.warddoctor.ui.theme.ClinicalPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloorBoardScreen(
    viewModel: WardViewModel,
    onOpenPatient: (Long) -> Unit,
    onOpenAiHub: (Int?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenResidentsSheet: () -> Unit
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
    var isGridView by remember { mutableStateOf(false) }
    var selectedJourneyTab by remember { mutableStateOf("ALL") } // ALL, WARD_ER, PRE_OP, IN_OR, POST_OP, ICU, DISCHARGE
    var selectedCategory by remember { mutableStateOf<String?>(null) } // Specialty name or "POST_ICU" or custom label
    var selectedDoctor by remember { mutableStateOf<String?>(null) }
    var onlyVitalsAlerts by remember { mutableStateOf(false) }

    val thresholds = prefs.vitalThresholds
    val alertChartsCount = remember(charts, thresholds) {
        charts.count { com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(it.latestVital, thresholds).hasAlert }
    }

    var showShiftSheet by remember { mutableStateOf(false) }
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

    val filteredCharts = remember(charts, searchQuery, selectedJourneyTab, selectedCategory, selectedDoctor, onlyVitalsAlerts, thresholds) {
        charts.filter { chart ->
            val p = chart.patient
            val matchesQuery = searchQuery.isBlank() ||
                p.fullName.contains(searchQuery, ignoreCase = true) ||
                p.roomNumber.toString().contains(searchQuery) ||
                p.primaryDiagnosis.contains(searchQuery, ignoreCase = true) ||
                p.attendingDoctorName.contains(searchQuery, ignoreCase = true) ||
                chart.displaySpecialty.contains(searchQuery, ignoreCase = true)

            val matchesJourney = when (selectedJourneyTab) {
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

            val matchesAlert = !onlyVitalsAlerts ||
                com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(chart.latestVital, thresholds).hasAlert

            matchesQuery && matchesJourney && matchesCat && matchesDoc && matchesAlert
        }.sortedWith(
            compareByDescending<PatientFullChart> {
                com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(it.latestVital, thresholds).hasAlert
            }.thenBy { it.patient.roomNumber }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column(modifier = Modifier.clickable { showShiftSheet = true }) {
                        Text(
                            text = prefs.hospitalName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${activeFloor.title} • ${prefs.activeShiftDisplayLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "Switch Floor or Shift",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                actions = {
                    // Quick On-Call Residents (Sign-Under Reference) button!
                    FilledTonalIconButton(onClick = onOpenResidentsSheet) {
                        Icon(Icons.Default.Badge, contentDescription = "On-Call Residents")
                    }
                    Spacer(Modifier.width(2.dp))
                    // AI Voice & Paper Scanner Hub button
                    FilledTonalIconButton(onClick = { onOpenAiHub(null) }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Voice & Paper Scanner")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Voice Command Mini-FAB
                Surface(
                    onClick = { onOpenAiHub(null) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice / Scan", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Voice / Scan", style = MaterialTheme.typography.labelLarge)
                    }
                }
                FloatingActionButton(
                    onClick = {
                        admitPreselectedRoom = null
                        showAdmitDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Admit Patient")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact KPI Strip (with 1-Tap Red Vitals Alert Filter!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiChip(
                    label = "Rooms",
                    value = "${charts.size}/${activeFloor.roomCount}",
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (alertChartsCount > 0) {
                    Surface(
                        onClick = { onlyVitalsAlerts = !onlyVitalsAlerts },
                        color = if (onlyVitalsAlerts) ClinicalPalette.allergyBg else ClinicalPalette.criticalBg,
                        contentColor = if (onlyVitalsAlerts) ClinicalPalette.allergyFg else ClinicalPalette.criticalFg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Vitals Alert", style = MaterialTheme.typography.labelSmall)
                            Text("$alertChartsCount", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                val crit = activeFloorStats?.criticalCount ?: 0
                val watch = activeFloorStats?.watchCount ?: 0
                if (crit > 0 || watch > 0) {
                    KpiChip(
                        label = "Crit / Watch",
                        value = "$crit / $watch",
                        bg = if (crit > 0) ClinicalPalette.criticalBg else ClinicalPalette.watchBg,
                        fg = if (crit > 0) ClinicalPalette.criticalFg else ClinicalPalette.watchFg
                    )
                }
                val orCount = activeFloorStats?.orAndPostOpCount ?: 0
                if (orCount > 0) {
                    KpiChip(
                        label = "OR / Post-Op",
                        value = "$orCount",
                        bg = ClinicalPalette.inOrBg,
                        fg = ClinicalPalette.inOrFg
                    )
                }
                val paperCount = activeFloorStats?.unchartedPaperCount ?: 0
                if (paperCount > 0) {
                    KpiChip(
                        label = "Paper Pending",
                        value = "$paperCount",
                        bg = ClinicalPalette.watchBg,
                        fg = ClinicalPalette.watchFg
                    )
                }
                val pendingOrders = activeFloorStats?.pendingOrdersCount ?: 0
                KpiChip(
                    label = "Pending Orders",
                    value = "$pendingOrders",
                    bg = MaterialTheme.colorScheme.secondaryContainer,
                    fg = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            // Search + Cards/Room-Map Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Room, patient, doctor, or dx...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        if (isGridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                        contentDescription = "Toggle Room Grid"
                    )
                }
            }

            // Patient Location / Journey Tabs (All • Ward/ER • Pre-Op • In OR • Post-Op • Post-ICU/ICU • Discharge)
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
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("ALL", "All (${charts.size})", MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer),
                    Triple("IN_OR", "In OR ($inOrCnt)", ClinicalPalette.inOrBg to ClinicalPalette.inOrFg),
                    Triple("POST_OP", "Post-Op ($postOpCnt)", ClinicalPalette.postOpBg to ClinicalPalette.postOpFg),
                    Triple("PRE_OP", "Pre-Op ($preOpCnt)", ClinicalPalette.watchBg to ClinicalPalette.watchFg),
                    Triple("ICU", "Post-ICU / ICU ($icuCnt)", ClinicalPalette.postIcuBg to ClinicalPalette.postIcuFg),
                    Triple("WARD_ER", "Ward / ER", MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer),
                    Triple("DISCHARGE", "Discharge ($disCnt)", ClinicalPalette.dischargeBg to ClinicalPalette.dischargeFg)
                ).forEach { (key, label, colorsPair) ->
                    FilterChip(
                        selected = selectedJourneyTab == key && !onlyVitalsAlerts,
                        onClick = {
                            selectedJourneyTab = key
                            onlyVitalsAlerts = false
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colorsPair.first,
                            selectedLabelColor = colorsPair.second
                        )
                    )
                }
            }

            // Specialty / Category Filter Row (including Post-ICU, IM, Surgery, Urology, OB/GYN...)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null && !onlyVitalsAlerts,
                    onClick = {
                        selectedCategory = null
                        onlyVitalsAlerts = false
                    },
                    label = { Text("All Specialties") }
                )
                if (alertChartsCount > 0) {
                    FilterChip(
                        selected = onlyVitalsAlerts,
                        onClick = { onlyVitalsAlerts = !onlyVitalsAlerts },
                        label = { Text("Red Alerts ($alertChartsCount)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ClinicalPalette.allergyBg,
                            selectedLabelColor = ClinicalPalette.allergyFg
                        )
                    )
                }
                categoriesOnFloor.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat) },
                        colors = if (cat == "Post-ICU") {
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ClinicalPalette.postIcuBg,
                                selectedLabelColor = ClinicalPalette.postIcuFg
                            )
                        } else FilterChipDefaults.filterChipColors()
                    )
                }
            }

            // Consultant Rounds Filter Strip ("When Dr. X arrives on the floor — 1 tap!")
            if (doctorsOnFloor.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Doctor:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    doctorsOnFloor.forEach { (docName, count) ->
                        FilterChip(
                            selected = selectedDoctor == docName,
                            onClick = { selectedDoctor = if (selectedDoctor == docName) null else docName },
                            label = { Text("$docName ($count)") }
                        )
                    }
                }
            }

            // Active Consultant Round Banner
            if (selectedDoctor != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Consultant Round Mode: $selectedDoctor",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "${filteredCharts.size} patient(s) on ${activeFloor.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        TextButton(onClick = { selectedDoctor = null }) {
                            Text("Exit Filter")
                        }
                    }
                }
            }

            // Main Content: Room Map Grid OR Scannable Patient Cards
            if (isGridView) {
                val roomChartMap = remember(charts) { charts.associateBy { it.patient.roomNumber } }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeFloor.roomNumbers, key = { it }) { roomNum ->
                        val chart = roomChartMap[roomNum]
                        val hasAlert = chart != null &&
                            com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(chart.latestVital, thresholds).hasAlert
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
                        icon = Icons.Default.LocalHospital,
                        title = if (charts.isEmpty()) "${activeFloor.title} is Empty" else "No Matching Cases",
                        subtitle = if (charts.isEmpty()) {
                            "Tap + to admit a patient or use AI Paper Scanner to import the previous shift's handover sheet."
                        } else {
                            "Try clearing your search or specialty/doctor filters."
                        },
                        actionLabel = if (charts.isEmpty()) "Admit First Case" else "Clear Filters",
                        onAction = {
                            if (charts.isEmpty()) {
                                admitPreselectedRoom = null
                                showAdmitDialog = true
                            } else {
                                searchQuery = ""
                                selectedCategory = null
                                selectedDoctor = null
                                onlyVitalsAlerts = false
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredCharts, key = { it.patient.id }) { chart ->
                            val alertReport = com.andalushospital.warddoctor.domain.VitalAlertEvaluator.evaluate(chart.latestVital, thresholds)
                            PatientFloorCard(
                                chart = chart,
                                alertReport = alertReport,
                                onOpenChart = { onOpenPatient(chart.patient.id) },
                                onQuickVitals = { quickVitalChart = chart },
                                onQuickEvent = { quickEventChart = chart },
                                onQuickCallDoctor = { quickCallChart = chart },
                                onQuickVoice = { onOpenAiHub(chart.patient.roomNumber) },
                                onDialDoctor = { phone ->
                                    if (phone.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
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

@Composable
private fun KpiChip(label: String, value: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(10.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatientFloorCard(
    chart: PatientFullChart,
    alertReport: com.andalushospital.warddoctor.domain.VitalThresholdReport,
    onOpenChart: () -> Unit,
    onQuickVitals: () -> Unit,
    onQuickEvent: () -> Unit,
    onQuickCallDoctor: () -> Unit,
    onQuickVoice: () -> Unit,
    onDialDoctor: (String) -> Unit
) {
    val p = chart.patient
    val isVitalRedAlert = alertReport.hasAlert
    val (acBg, acFg) = if (isVitalRedAlert) {
        ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
    } else {
        ClinicalPalette.acuityColors(p.acuity)
    }
    val (spBg, spFg) = ClinicalPalette.specialtyColors(p.specialty)
    val cardContainerColor = if (isVitalRedAlert) {
        ClinicalPalette.criticalBg.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val borderColor = when {
        isVitalRedAlert -> ClinicalPalette.allergyBg
        p.acuity == AcuityLevel.CRITICAL -> ClinicalPalette.criticalFg.copy(alpha = 0.5f)
        p.acuity == AcuityLevel.WATCH -> ClinicalPalette.watchFg.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    Card(
        onClick = onOpenChart,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(if (isVitalRedAlert) 2.dp else if (p.acuity == AcuityLevel.CRITICAL) 1.5.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isVitalRedAlert) 2.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Unmistakable Crimson Vitals Red-Flag Banner (auto-triggered by doctor's custom thresholds!)
            if (isVitalRedAlert) {
                Surface(
                    color = ClinicalPalette.allergyBg,
                    contentColor = ClinicalPalette.allergyFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "VITALS ALERT — NOTIFY DR: ${alertReport.triggeredFlags.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Top Row: Bold Room Badge + Specialty + Post-ICU + Care Status + Acuity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Big Instant-Read Room Badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(acBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = p.roomNumber.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = acFg
                        )
                        Text(
                            text = if (isVitalRedAlert) "ALERT" else p.acuity.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = acFg
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ClinicalPill(chart.displaySpecialty, spBg, spFg)
                        if (p.isPostIcu && !chart.displaySpecialty.contains("ICU", ignoreCase = true)) {
                            ClinicalPill("POST-ICU", ClinicalPalette.postIcuBg, ClinicalPalette.postIcuFg)
                        }
                        val (stBg, stFg) = ClinicalPalette.statusColors(p.careStatus)
                        ClinicalPill(p.careStatus.label, stBg, stFg)
                    }

                    // Patient Name + Age/Sex
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = p.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (p.age > 0) {
                            Text(
                                text = "${p.age}${p.gender.shortLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Primary Diagnosis
                    if (p.primaryDiagnosis.isNotBlank()) {
                        Text(
                            text = p.primaryDiagnosis,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Attending & Resident Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append("Dr: ${p.attendingDoctorName.ifBlank { "Unassigned" }}")
                        if (p.residentName.isNotBlank()) append("  •  Res: ${p.residentName}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (p.attendingDoctorPhone.isNotBlank()) {
                    IconButton(
                        onClick = { onDialDoctor(p.attendingDoctorPhone) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Phone,
                            contentDescription = "Call Doctor",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Clinical Alert Flags Strip (Allergy, NPO, Anticoag, Paper Pending, Custom Tags)
            val hasFlags = p.allergies.isNotBlank() || p.isNpo || p.isOnAnticoagulant ||
                p.isFallRisk || chart.customTagList.isNotEmpty() || chart.totalUnchartedPaperItems > 0
            if (hasFlags) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (p.allergies.isNotBlank()) {
                        ClinicalPill(
                            "ALLERGY: ${p.allergies}",
                            ClinicalPalette.allergyBg,
                            ClinicalPalette.allergyFg,
                            icon = Icons.Default.Warning
                        )
                    }
                    if (p.isNpo) {
                        ClinicalPill("NPO", ClinicalPalette.watchBg, ClinicalPalette.watchFg)
                    }
                    if (p.isOnAnticoagulant) {
                        ClinicalPill("Anticoag", ClinicalPalette.bloodBg, ClinicalPalette.bloodFg)
                    }
                    if (p.isFallRisk) {
                        ClinicalPill("Fall Risk", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    chart.customTagList.forEach { tag ->
                        ClinicalPill(tag, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    if (chart.totalUnchartedPaperItems > 0) {
                        ClinicalPill(
                            "${chart.totalUnchartedPaperItems} Paper Pending",
                            ClinicalPalette.watchBg,
                            ClinicalPalette.watchFg,
                            icon = Icons.Default.Description
                        )
                    }
                }
            }

            // Latest Vitals Bar using the Doctor's Custom Thresholds!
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
                        modifier = Modifier.weight(1.1f)
                    )
                    VitalMetricCell(
                        label = "Pulse",
                        value = v.heartRate?.toString() ?: "—",
                        isAbnormal = alertReport.isHrAbnormal,
                        modifier = Modifier.weight(0.85f)
                    )
                    VitalMetricCell(
                        label = "SpO2",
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
                            append(" (${ClinicalTimeUtils.formatRelativeAgo(v.recordedAt)})")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Recent Event / Complaint / Doctor Response Callout
            val ev = chart.latestEvent
            if (ev != null) {
                val evBg = when (ev.severity.name) {
                    "CRITICAL" -> ClinicalPalette.criticalBg.copy(alpha = 0.7f)
                    "WARNING" -> ClinicalPalette.watchBg.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                Surface(
                    color = evBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(
                            text = "${ClinicalTimeUtils.formatTimeRange(ev.createdAt, ev.endAt)} — ${ev.title}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detailLine = ev.doctorResponse.ifBlank { ev.details }
                        if (detailLine.isNotBlank()) {
                            Text(
                                text = detailLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // One-Tap Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickActionChip("Vitals", Icons.Default.MonitorHeart, onQuickVitals, Modifier.weight(1f), emphasized = true)
                QuickActionChip("Event", Icons.AutoMirrored.Filled.NoteAdd, onQuickEvent, Modifier.weight(1f))
                QuickActionChip("Call Dr", Icons.Default.Phone, onQuickCallDoctor, Modifier.weight(1f), emphasized = isVitalRedAlert)
                QuickActionChip("Voice", Icons.Default.Mic, onQuickVoice, Modifier.weight(0.95f))
            }
        }
    }
}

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
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.height(104.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    roomNumber.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Empty • Admit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    } else {
        val p = chart.patient
        val (acBg, acFg) = if (hasVitalAlert) {
            ClinicalPalette.criticalBg to ClinicalPalette.criticalFg
        } else {
            ClinicalPalette.acuityColors(p.acuity)
        }
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = if (hasVitalAlert) ClinicalPalette.criticalBg else acBg.copy(alpha = 0.55f),
            border = BorderStroke(if (hasVitalAlert) 2.dp else 1.2.dp, if (hasVitalAlert) ClinicalPalette.allergyBg else acFg.copy(alpha = 0.45f)),
            modifier = Modifier.height(104.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        roomNumber.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = acFg
                    )
                    Text(
                        if (hasVitalAlert) "⚠ ALERT" else if (p.isPostIcu) "P-ICU" else p.specialty.shortCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = acFg
                    )
                }
                Text(
                    p.fullName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val v = chart.latestVital
                Text(
                    text = when {
                        p.careStatus == CareStatus.IN_OR -> "IN OR"
                        v != null && v.bpSystolic != null -> "${v.bpSystolic}/${v.bpDiastolic ?: "-"} • ${v.spo2 ?: "-"}%"
                        else -> p.careStatus.label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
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
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Select Today's Shift & Assigned Floor",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Pick the single floor you are covering this shift at ${prefs.hospitalName}. You can also add new floors or shift types.",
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
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Floor")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                floors.forEach { fl ->
                    val stats = statsMap[fl.floorNumber]
                    val isSel = fl.floorNumber == selectedFloorNum
                    Surface(
                        onClick = { selectedFloorNum = fl.floorNumber },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (isSel) 2.dp else 1.dp,
                            if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.width(156.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(fl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Rooms ${fl.roomRangeLabel} (${fl.roomCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${stats?.occupiedCount ?: 0} occupied • ${stats?.criticalCount ?: 0} crit",
                                style = MaterialTheme.typography.labelMedium,
                                color = if ((stats?.criticalCount ?: 0) > 0) ClinicalPalette.criticalFg else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Shift Type Chips + Custom Shift Option
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Shift Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAddShiftDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom Shift")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShiftType.entries.forEach { st ->
                    FilterChip(
                        selected = customShiftLabel.isBlank() && selectedShiftType == st,
                        onClick = {
                            selectedShiftType = st
                            customShiftLabel = ""
                        },
                        label = { Text(st.label) }
                    )
                }
                customShifts.forEach { opt ->
                    FilterChip(
                        selected = customShiftLabel == opt.label,
                        onClick = { customShiftLabel = opt.label },
                        label = { Text(opt.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Shift Date") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = doctorName,
                    onValueChange = { doctorName = it },
                    label = { Text("Your Name") },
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start / Switch to Selected Floor")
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
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Floor Name (e.g. 8th Floor / VIP Wing)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roomCountText,
                        onValueChange = { roomCountText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Room Count") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = roomBaseText,
                        onValueChange = { roomBaseText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Room Prefix (e.g. 800)") },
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
