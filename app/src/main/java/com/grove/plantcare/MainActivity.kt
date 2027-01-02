package com.grove.plantcare

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.grove.plantcare.work.WateringReminderController
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.grove.plantcare.data.alerts.ApiLimitAlert
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.notify.GroveNotifications
import com.grove.plantcare.ui.GroveViewModelFactory
import com.grove.plantcare.BuildConfig
import com.grove.plantcare.ui.add.AddPlantScreen
import com.grove.plantcare.ui.add.AddPlantViewModel
import com.grove.plantcare.ui.detail.PlantDetailScreen
import com.grove.plantcare.ui.detail.PlantDetailViewModel
import com.grove.plantcare.ui.identify.IdentifyPlantScreen
import com.grove.plantcare.ui.identify.IdentifyPlantViewModel
import com.grove.plantcare.ui.plants.PlantsScreen
import com.grove.plantcare.ui.plants.PlantsViewModel
import com.grove.plantcare.ui.changelog.ChangelogScreen
import com.grove.plantcare.ui.pests.ImageCreditsScreen
import com.grove.plantcare.ui.pests.PestGuideScreen
import com.grove.plantcare.ui.settings.SettingsScreen
import com.grove.plantcare.ui.settings.SettingsViewModel
import com.grove.plantcare.ui.theme.GroveTheme
import com.grove.plantcare.ui.today.TodayScreen
import com.grove.plantcare.ui.today.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GroveApp
        handleWaterIntent(intent)
        openPlantsRequests.intValue += if (intent.getBooleanExtra(GroveNotifications.EXTRA_OPEN_PLANTS, false)) 1 else 0
        setContent {
            val settings by app.container.settingsStore.settings.collectAsStateWithLifecycle(AppSettings())
            GroveTheme(themeMode = settings.themeMode) {
                GroveRoot(
                    app = app,
                    openToday = intent.getBooleanExtra(GroveNotifications.EXTRA_OPEN_TODAY, false),
                    openPlantsRequests = openPlantsRequests.intValue,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWaterIntent(intent)
        if (intent.getBooleanExtra(GroveNotifications.EXTRA_OPEN_PLANTS, false)) {
            openPlantsRequests.intValue += 1
        }
    }

    /** Incremented each time a notification asks to open My Plants. */
    private val openPlantsRequests = androidx.compose.runtime.mutableIntStateOf(0)

    private fun handleWaterIntent(intent: Intent?) {
        val plantId = intent?.getLongExtra(GroveNotifications.EXTRA_WATER_PLANT_ID, -1L) ?: -1L
        if (plantId > 0L) {
            val app = application as GroveApp
            CoroutineScope(Dispatchers.IO).launch {
                app.container.plantRepository.markWatered(plantId, source = "deeplink")
            }
        }
    }
}

@Composable
private fun GroveRoot(app: GroveApp, openToday: Boolean, openPlantsRequests: Int = 0) {
    val navController = rememberNavController()
    val factory = GroveViewModelFactory(app.container)
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val showChrome = route in setOf("today", "plants", "settings")

    val alert by app.container.alerts.alert.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }

    // One shared notification permission request for the watering reminder,
    // the morning checklist, and cold-weather alerts.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        CoroutineScope(Dispatchers.IO).launch {
            WateringReminderController.onPermissionResult(app)
        }
    }

    LaunchedEffect(Unit) {
        val store = app.container.settingsStore
        val current = store.settings.first()
        if (!current.notificationPromptDone) {
            if (com.grove.plantcare.domain.reminder.WateringReminderPolicy.shouldAskInitialPermission(
                    sdkInt = Build.VERSION.SDK_INT,
                    promptDone = current.notificationPromptDone,
                    notificationsAllowed = WateringReminderController.notificationsAllowed(app),
                    reminderWanted = true,
                )) {
                showNotificationRationale = true
            } else {
                store.markNotificationPromptDone()
                WateringReminderController.refresh(app, onlyIfChanged = true)
            }
        }
        if (openToday) {
            navController.navigate("today")
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    WateringReminderController.refresh(app, onlyIfChanged = true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showNotificationRationale) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Allow notifications?") },
            text = {
                Text("Grove - Plant Diary can send a daily reminder listing the plants that need water, along with your morning checklist and cold-weather alerts. You can change the watering reminder or turn it off in Settings.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationRationale = false
                    scope.launch {
                        app.container.settingsStore.markNotificationPromptDone()
                        if (Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNotificationRationale = false
                    scope.launch {
                        app.container.settingsStore.markNotificationPromptDone()
                        WateringReminderController.refresh(app)
                    }
                }) { Text("Not now") }
            },
        )
    }

    LaunchedEffect(openPlantsRequests) {
        if (openPlantsRequests > 0) {
            navController.navigate("plants") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            if (showChrome && route != "settings") {
                FloatingActionButton(onClick = { navController.navigate("add") }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add plant")
                }
            }
        },
        bottomBar = {
            if (showChrome) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "today",
                        onClick = {
                            navController.navigate("today") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Today, contentDescription = null) },
                        label = { Text("Today") },
                    )
                    NavigationBarItem(
                        selected = route == "plants",
                        onClick = {
                            navController.navigate("plants") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Yard, contentDescription = null) },
                        label = { Text("My Plants") },
                    )
                    NavigationBarItem(
                        selected = route == "settings",
                        onClick = {
                            navController.navigate("settings") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(padding),
        ) {
            composable("today") {
                val vm: TodayViewModel = viewModel(factory = factory)
                TodayScreen(vm, onOpenPlant = { navController.navigate("plant/$it") })
            }
            composable("plants") {
                val vm: PlantsViewModel = viewModel(factory = factory)
                PlantsScreen(
                    viewModel = vm,
                    onOpenPlant = { navController.navigate("plant/$it") },
                    onOpenPestGuide = { navController.navigate("pests") },
                    onExportShowcase = {
                        scope.launch(Dispatchers.IO) {
                            val plants = app.container.plantRepository.getAllPlants()
                            val photos = app.container.database.plantDao().getAllPhotos()
                            app.container.showcasePdfExporter.exportAndShare(plants, photos)
                        }
                    },
                )
            }
            composable("settings") {
                val vm: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(
                    vm,
                    onOpenChangelog = { navController.navigate("changelog") },
                    onOpenPestGuide = { navController.navigate("pests") },
                    onOpenImageCredits = { navController.navigate("pest-credits") },
                )
            }
            composable("changelog") {
                val entries = remember(app) { app.container.changelogCatalog.all() }
                ChangelogScreen(
                    entries = entries,
                    currentVersion = BuildConfig.VERSION_NAME,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("pests") {
                val guides = remember(app) { app.container.pestGuideCatalog.all() }
                PestGuideScreen(
                    guides = guides,
                    images = app.container.pestImageCatalog,
                    onBack = { navController.popBackStack() },
                    onOpenCredits = { navController.navigate("pest-credits") },
                )
            }
            composable("pest-credits") {
                val guides = remember(app) { app.container.pestGuideCatalog.all() }
                val credits = remember(app) { app.container.pestImageCatalog.creditsFor(guides.map { it.id }) }
                ImageCreditsScreen(
                    guides = guides,
                    credits = credits,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("add") {
                val vm: AddPlantViewModel = viewModel(factory = factory)
                AddPlantScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                    onSaved = { id ->
                        navController.navigate("plant/$id") {
                            popUpTo("today")
                        }
                    },
                )
            }
            composable(
                route = "plant/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: return@composable
                val vm: PlantDetailViewModel = viewModel(
                    factory = GroveViewModelFactory(app.container, plantId = id),
                    key = "plant-$id",
                )
                PlantDetailScreen(
                    vm,
                    onBack = { navController.popBackStack() },
                    onIdentify = { navController.navigate("plant/$id/identify") },
                )
            }
            composable(
                route = "plant/{id}/identify",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: return@composable
                val vm: IdentifyPlantViewModel = viewModel(
                    factory = GroveViewModelFactory(app.container, plantId = id),
                    key = "identify-$id",
                )
                IdentifyPlantScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                    onIdentified = { navController.popBackStack() },
                )
            }
        }
    }

    alert?.let { current ->
        val title: String
        val body: String
        when (current) {
            is ApiLimitAlert.PlantNetRemaining -> {
                title = "Pl@ntNet daily limit"
                body = "You have ${current.remaining} Pl@ntNet identification${if (current.remaining == 1) "" else "s"} remaining today."
            }
            ApiLimitAlert.PlantNetQuotaExceeded -> {
                title = "Pl@ntNet daily limit reached"
                body = "Today's Pl@ntNet identification limit was reached. You can still enter the species manually."
            }
            ApiLimitAlert.WeatherRateLimited -> {
                title = "Weather API limit"
                body = "The weather or geocoding service hit a rate limit. Grove will keep using the last saved forecast when available."
            }
        }
        AlertDialog(
            onDismissRequest = { app.container.alerts.dismiss() },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { app.container.alerts.dismiss() }) { Text("OK") }
            },
        )
    }
}
