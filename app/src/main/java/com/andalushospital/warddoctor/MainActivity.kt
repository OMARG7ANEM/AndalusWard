package com.andalushospital.warddoctor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import com.andalushospital.warddoctor.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.andalushospital.warddoctor.ui.WardViewModel
import com.andalushospital.warddoctor.ui.i18n.L10n
import com.andalushospital.warddoctor.ui.screens.AiAssistantScreen
import com.andalushospital.warddoctor.ui.screens.FloorBoardScreen
import com.andalushospital.warddoctor.ui.screens.HandoverAndTeamScreen
import com.andalushospital.warddoctor.ui.screens.OnCallResidentsSheet
import com.andalushospital.warddoctor.ui.screens.PatientChartScreen
import com.andalushospital.warddoctor.ui.screens.SettingsAndCustomizationScreen
import com.andalushospital.warddoctor.ui.screens.ShiftTimelineScreen
import com.andalushospital.warddoctor.ui.screens.TasksAndRadarScreen
import com.andalushospital.warddoctor.ui.screens.WardSheetScreen
import com.andalushospital.warddoctor.ui.screens.VitalsRoundScreen
import com.andalushospital.warddoctor.ui.theme.AndalusWardTheme

private object Routes {
    const val SHEET = "sheet"
    const val FLOOR = "floor"
    const val TIMELINE = "timeline"
    const val VITALS = "vitals"
    const val TODO = "todo"
    const val HANDOVER = "handover"
    const val PATIENT = "patient/{patientId}"
    const val AI_HUB = "ai?room={roomNumber}&mode={mode}"
    const val SETTINGS = "settings"

    fun patient(id: Long) = "patient/$id"
    fun ai(roomNumber: Int? = null, mode: Int = 0) =
        "ai?room=${roomNumber ?: -1}&mode=$mode"
}

class MainActivity : ComponentActivity() {

    /** Request highest refresh rate at native panel resolution (120 Hz on modern Android screens). */
    private fun requestSmoothestDisplayMode() {
        runCatching {
            val d = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val current = d.mode
            val sameResModes = d.supportedModes.filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }
            val best = (sameResModes.ifEmpty { d.supportedModes.toList() })
                .maxByOrNull { it.refreshRate } ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = best.modeId
            lp.preferredRefreshRate = best.refreshRate
            window.attributes = lp
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestSmoothestDisplayMode()
        setContent {
            val viewModel: WardViewModel = viewModel()
            val prefs by viewModel.sessionPrefs.collectAsState()
            val arabic = prefs.appLanguage == "ar"
            L10n.isArabic = arabic
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides
                    if (arabic) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
            ) {
                AndalusWardTheme(
                    themeMode = prefs.themeMode,
                    colorPalette = prefs.colorPalette
                ) {
                    AndalusWardRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun AndalusWardRoot(viewModel: WardViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMsg by viewModel.snackbarMessage.collectAsState()

    var showOnCallTeamSheet by remember { mutableStateOf(false) }
    var showCalculatorsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(L10n.tr(msg))
            viewModel.consumeMessage()
        }
    }

    val topLevelRoutes = remember {
        setOf(Routes.SHEET, Routes.FLOOR, Routes.TIMELINE, Routes.VITALS, Routes.TODO, Routes.HANDOVER)
    }
    val showBottomBar = currentRoute in topLevelRoutes

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                // PixelPlayer-inspired rounded-top 4-tab expressive navigation bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    tonalElevation = 2.dp,
                    shadowElevation = 6.dp
                ) {
                    val ar = L10n.isArabic
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    ) {
                        NavigationBarItem(
                            selected = currentRoute == Routes.SHEET || currentRoute == Routes.FLOOR,
                            onClick = {
                                navController.navigate(Routes.SHEET) {
                                    popUpTo(Routes.SHEET) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.LocalHospital, contentDescription = "Floor") },
                            label = {
                                Text(
                                    "Floor",
                                    fontWeight = if (currentRoute == Routes.SHEET || currentRoute == Routes.FLOOR) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.TIMELINE || currentRoute == Routes.TODO,
                            onClick = {
                                navController.navigate(Routes.TIMELINE) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.Schedule, contentDescription = if (ar) "الجدول" else "Shift") },
                            label = {
                                Text(
                                    if (ar) "الجدول" else "Shift",
                                    fontWeight = if (currentRoute == Routes.TIMELINE || currentRoute == Routes.TODO) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.VITALS,
                            onClick = {
                                navController.navigate(Routes.VITALS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.MonitorHeart, contentDescription = "Vitals") },
                            label = {
                                Text(
                                    "Vitals",
                                    fontWeight = if (currentRoute == Routes.VITALS) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.HANDOVER,
                            onClick = {
                                navController.navigate(Routes.HANDOVER) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = "Handover") },
                            label = {
                                Text(
                                    "Handover",
                                    fontWeight = if (currentRoute == Routes.HANDOVER) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.SHEET,
                enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 20 } },
                exitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { -it / 24 } },
                popEnterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 20 } },
                popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 20 } }
            ) {
                composable(Routes.SHEET) {
                    WardSheetScreen(
                        viewModel = viewModel,
                        onOpenPatient = { id -> navController.navigate(Routes.patient(id)) },
                        onOpenAiHub = { rm -> navController.navigate(Routes.ai(rm)) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onOpenDetailedBoard = { navController.navigate(Routes.FLOOR) },
                        onOpenTaskRadar = { navController.navigate(Routes.TODO) }
                    )
                }

                composable(Routes.FLOOR) {
                    FloorBoardScreen(
                        viewModel = viewModel,
                        onOpenPatient = { id -> navController.navigate(Routes.patient(id)) },
                        onOpenAiHub = { rm -> navController.navigate(Routes.ai(rm)) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onBackToSheet = {
                            if (!navController.popBackStack(Routes.SHEET, inclusive = false)) {
                                navController.navigate(Routes.SHEET) {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }

                composable(Routes.TIMELINE) {
                    ShiftTimelineScreen(
                        viewModel = viewModel,
                        onOpenPatient = { id -> navController.navigate(Routes.patient(id)) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onOpenTaskRadar = { navController.navigate(Routes.TODO) }
                    )
                }

                composable(Routes.VITALS) {
                    VitalsRoundScreen(
                        viewModel = viewModel,
                        onOpenPatient = { id -> navController.navigate(Routes.patient(id)) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onOpenCalculators = { showCalculatorsSheet = true }
                    )
                }

                composable(Routes.TODO) {
                    TasksAndRadarScreen(
                        viewModel = viewModel,
                        onOpenPatient = { id -> navController.navigate(Routes.patient(id)) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onBackToSheet = {
                            if (!navController.popBackStack(Routes.SHEET, inclusive = false)) {
                                navController.navigate(Routes.SHEET) {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }

                composable(Routes.HANDOVER) {
                    HandoverAndTeamScreen(
                        viewModel = viewModel,
                        onOpenAiHub = { navController.navigate(Routes.ai(null, mode = 0)) },
                        onOpenAiPaperScan = { navController.navigate(Routes.ai(null, mode = 1)) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenCalculators = { showCalculatorsSheet = true }
                    )
                }

                composable(
                    route = Routes.PATIENT,
                    arguments = listOf(navArgument("patientId") { type = NavType.LongType })
                ) { entry ->
                    val patientId = entry.arguments?.getLong("patientId") ?: -1L
                    PatientChartScreen(
                        patientId = patientId,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenAiForRoom = { rm -> navController.navigate(Routes.ai(rm)) },
                        onOpenResidentsSheet = { showOnCallTeamSheet = true }
                    )
                }

                composable(
                    route = Routes.AI_HUB,
                    arguments = listOf(
                        navArgument("roomNumber") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                        navArgument("mode") {
                            type = NavType.IntType
                            defaultValue = 0
                        }
                    )
                ) { entry ->
                    val rawRoom = entry.arguments?.getInt("roomNumber") ?: -1
                    val initialMode = entry.arguments?.getInt("mode") ?: 0
                    AiAssistantScreen(
                        viewModel = viewModel,
                        focusRoomNumber = rawRoom.takeIf { it > 0 },
                        initialMode = initialMode,
                        onBack = { navController.popBackStack() },
                        onOpenAiSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsAndCustomizationScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }

    if (showOnCallTeamSheet) {
        OnCallResidentsSheet(
            viewModel = viewModel,
            onDismiss = { showOnCallTeamSheet = false },
            onOpenAiSettings = { navController.navigate(Routes.SETTINGS) }
        )
    }

    if (showCalculatorsSheet) {
        com.andalushospital.warddoctor.ui.screens.WardCalculatorsSheet(
            onDismiss = { showCalculatorsSheet = false }
        )
    }
}
