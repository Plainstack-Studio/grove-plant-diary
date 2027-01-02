package com.grove.plantcare.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grove.plantcare.data.prefs.ThemeMode
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.SectionLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenChangelog: () -> Unit,
    onOpenPestGuide: () -> Unit,
    onOpenImageCredits: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var locationName by remember(settings.locationName) { mutableStateOf(settings.locationName) }
    var latitude by remember(settings.latitude) { mutableStateOf(settings.latitude?.toString().orEmpty()) }
    var longitude by remember(settings.longitude) { mutableStateOf(settings.longitude?.toString().orEmpty()) }
    var hourText by remember(settings.morningHour, settings.morningMinute) {
        mutableStateOf("%02d:%02d".format(settings.morningHour, settings.morningMinute))
    }
    var reminderTimeText by remember(settings.wateringReminderHour, settings.wateringReminderMinute) {
        mutableStateOf("%02d:%02d".format(settings.wateringReminderHour, settings.wateringReminderMinute))
    }
    var reminderTimeError by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderPermissionDenied by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun notificationsAllowed(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    val reminderPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && notificationsAllowed()) {
            reminderPermissionDenied = false
            viewModel.setWateringReminderEnabled(true)
        } else {
            reminderPermissionDenied = true
            viewModel.setWateringReminderEnabled(false)
        }
    }

    fun enableWateringReminder() {
        if (notificationsAllowed()) {
            reminderPermissionDenied = false
            viewModel.setWateringReminderEnabled(true)
        } else if (Build.VERSION.SDK_INT >= 33) {
            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Notifications were turned off for the app in system settings.
            reminderPermissionDenied = true
        }
    }

    // If notifications are turned off later, switch the reminder off so the toggle stays truthful.
    DisposableEffect(lifecycleOwner, settings.wateringReminderEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && settings.wateringReminderEnabled && !notificationsAllowed()) {
                viewModel.setWateringReminderEnabled(false)
                reminderPermissionDenied = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.requestImport(uri) }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Grove - Plant Diary", style = MaterialTheme.typography.displaySmall)
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            Text(
                "Everything stays on this device. No account required.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            GroveCard {
                SectionLabel("Backup and showcase")
                Text(
                    "Export a zip of plants, notes, history, settings, and photos. Import restores that collection on this device.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBackupLauncher.launch("grove-plant-diary-backup.zip") },
                        enabled = !ui.busy,
                    ) { Text("Export Backup") }
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        enabled = !ui.busy,
                    ) { Text("Import Backup") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = viewModel::exportShowcasePdf, enabled = !ui.busy) {
                    Text("Export Plant Showcase (PDF)")
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("App version")
                Text(viewModel.installedVersionLabel, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = viewModel::checkForUpdates, enabled = !ui.busy) {
                        Text(if (ui.busy) "Working…" else "Check for Updates")
                    }
                    OutlinedButton(onClick = onOpenChangelog) {
                        Text("Changelog")
                    }
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("Pest Guide")
                Text(
                    "Identify common indoor and outdoor plant pests and see organic and home treatments. Works offline.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenPestGuide) {
                        Text("Open Pest Guide")
                    }
                    OutlinedButton(onClick = onOpenImageCredits) {
                        Text("Image credits")
                    }
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("Appearance")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setTheme(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("Location")
                Text(
                    "Cold alerts stay off until you enter your city and USDA hardiness zone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                if (settings.hasLocation) {
                    Text("Current: ${settings.locationName}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${settings.latitude}, ${settings.longitude}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("No city set yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Search for your city or ZIP, or enter coordinates below.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.locationQuery,
                    onValueChange = viewModel::setLocationQuery,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search city or ZIP") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = viewModel::searchLocation, enabled = !ui.searching) {
                    Text(if (ui.searching) "Searching…" else "Search")
                }
            }
        }

        items(ui.locationResults, key = { it.id }) { place ->
            GroveCard(onClick = { viewModel.applyPlace(place) }) {
                Text(place.displayName(), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${place.latitude}, ${place.longitude}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            GroveCard {
                SectionLabel("Edit location manually")
                OutlinedTextField(
                    value = locationName,
                    onValueChange = { locationName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Location name") },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Latitude") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Longitude") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { viewModel.saveManualLocation(locationName, latitude, longitude) }) {
                    Text("Save coordinates")
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("USDA growing zone")
                Text(
                    "Choose your USDA hardiness zone so cold alerts match your climate. No zone is selected until you pick one.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (settings.hasZone) "Current zone: ${settings.usdaZone}" else "No USDA zone set yet",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UsdaZone.ALL.forEach { zone ->
                        FilterChip(
                            selected = settings.usdaZone.equals(zone.label, ignoreCase = true),
                            onClick = { viewModel.setZone(zone.label) },
                            label = { Text(zone.label) },
                        )
                    }
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("Pl@ntNet API key")
                Text(
                    "Get a free key with 500 identifications per day at my.plantnet.org. The key is stored only on this device.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.apiKey,
                    onValueChange = viewModel::setApiKeyDraft,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = viewModel::saveApiKey) { Text("Save API key") }
                if (ui.apiKeySaved) {
                    Text("A key is saved.", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            GroveCard {
                SectionLabel("Daily watering reminder")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Remind me which plants need water", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "One notification a day listing every plant that needs water. Nothing is sent on days when no plant is due.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.wateringReminderEnabled,
                        onCheckedChange = { checked ->
                            if (checked) {
                                enableWateringReminder()
                            } else {
                                reminderPermissionDenied = false
                                viewModel.setWateringReminderEnabled(false)
                            }
                        },
                    )
                }
                if (reminderPermissionDenied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Notifications are turned off for Grove - Plant Diary, so the watering reminder stays off. Allow notifications to turn it on.",
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            runCatching { context.startActivity(intent) }
                        },
                    ) { Text("Open notification settings") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reminderTimeText,
                    onValueChange = {
                        reminderTimeText = it
                        reminderTimeError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Time (HH:MM, 24-hour)") },
                    singleLine = true,
                    isError = reminderTimeError != null,
                    supportingText = reminderTimeError?.let { error -> { Text(error) } },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val parsed = parseReminderTime(reminderTimeText)
                        if (parsed == null) {
                            reminderTimeError = "Enter a time as HH:MM, for example 09:00."
                        } else {
                            reminderTimeError = null
                            viewModel.setWateringReminderTime(parsed.first, parsed.second)
                        }
                    },
                ) { Text("Save reminder time") }
                Text(
                    "Defaults to 09:00 local time. The reminder may arrive a few minutes after the set time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            GroveCard {
                SectionLabel("Morning checklist")
                Text("Daily notification defaults to 7:30 AM local time.")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hourText,
                    onValueChange = { hourText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Time (HH:MM)") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val parts = hourText.split(":")
                        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
                        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30
                        viewModel.setMorningTime(hour, minute)
                    },
                ) { Text("Save morning time") }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Evening cold alerts", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Notify at 6:00 PM when tender plants need to come inside.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.eveningColdAlertsEnabled,
                        onCheckedChange = viewModel::setEveningAlerts,
                    )
                }
            }
        }

        ui.message?.let { message ->
            item {
                Text(
                    message,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { viewModel.consumeMessage() },
                )
            }
        }
    }

    ui.confirmImportUri?.let {
        AlertDialog(
            onDismissRequest = viewModel::cancelImport,
            title = { Text("Restore backup?") },
            text = { Text("Importing replaces the plants, photos, history, and settings currently on this device.") },
            confirmButton = { TextButton(onClick = viewModel::confirmImport) { Text("Import") } },
            dismissButton = { TextButton(onClick = viewModel::cancelImport) { Text("Cancel") } },
        )
    }

    ui.updateResult?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::dismissUpdate,
            title = { Text("Update available") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text("Grove - Plant Diary ${result.latestVersion}")
                    Spacer(Modifier.height(8.dp))
                    Text(result.releaseNotes.ifBlank { "No release notes were provided." })
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::installUpdate, enabled = !result.apkUrl.isNullOrBlank()) {
                    Text("Update")
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissUpdate) { Text("Later") } },
        )
    }
}

/** Parses "H:MM" or "HH:MM" in 24-hour time. Returns null when invalid. */
internal fun parseReminderTime(text: String): Pair<Int, Int>? {
    val match = Regex("^\\s*(\\d{1,2}):(\\d{2})\\s*$").find(text) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour to minute
}
