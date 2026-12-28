package com.grove.plantcare.ui.detail

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.schedule.RepottingSchedule
import com.grove.plantcare.ui.components.AddChip
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.PlantPhoto
import com.grove.plantcare.ui.components.PlantTitleBlock
import com.grove.plantcare.ui.components.SectionLabel
import com.grove.plantcare.ui.formatEpochDay
import com.grove.plantcare.ui.formatTempF
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlantDetailScreen(
    viewModel: PlantDetailViewModel,
    onBack: () -> Unit,
    onIdentify: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val plant = state.plant
    val context = LocalContext.current
    var nicknameDialog by remember { mutableStateOf(false) }
    var notesDialog by remember { mutableStateOf(false) }
    var careDialog by remember { mutableStateOf(false) }
    var statusDialog by remember { mutableStateOf(false) }
    var pendingCapture by remember { mutableStateOf<Pair<File, Uri>?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addPhotoFromUri(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCapture?.first
        if (success && file != null && file.exists()) viewModel.addPhotoFromFile(file)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val target = viewModel.createCaptureTarget()
            pendingCapture = target
            cameraLauncher.launch(target.second)
        }
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            val target = viewModel.createCaptureTarget()
            pendingCapture = target
            cameraLauncher.launch(target.second)
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plant") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        if (plant == null) {
            Text("Plant not found", modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                plant.coverPhotoPath?.takeIf { File(it).exists() }?.let { path ->
                    PlantPhoto(
                        path = path,
                        revision = state.photoRevision,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.rotatePhoto(path) }) { Text("Rotate 90°") }
                    Spacer(Modifier.height(16.dp))
                }
                PlantTitleBlock(
                    nickname = plant.nickname,
                    commonName = plant.commonName,
                    scientificName = plant.scientificName,
                    onAddNickname = { nicknameDialog = true },
                )
                if (!plant.nickname.isNullOrBlank()) {
                    TextButton(onClick = { nicknameDialog = true }) { Text("Edit nickname") }
                }
                if (UnknownPlant.isUnknown(plant.scientificName, plant.commonName)) {
                    Spacer(Modifier.height(8.dp))
                    GroveCard {
                        Text("Unknown plant", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "This plant is saved without a species. Identify it with Pl@ntNet or enter the name yourself.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onIdentify) { Text("Identify this plant") }
                    }
                }
            }

            item {
                GroveCard {
                    SectionLabel("Placement")
                    Text(
                        "Switching Indoor or Outdoor rewrites the watering interval. You can still edit watering afterwards.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    val placement = PlantPlacement.fromStorage(plant.placement)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlantPlacement.entries.forEach { option ->
                            FilterChip(
                                selected = placement == option,
                                onClick = { viewModel.setPlacement(option) },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
            }

            item {
                GroveCard {
                    SectionLabel("Care guide")
                    Text("Sunlight: ${plant.sunlight}")
                    Text("Water every ${plant.wateringIntervalDays} days")
                    Text("Next watering: ${formatEpochDay(plant.nextWateringEpochDay)}")
                    Text("Fertilizer: ${plant.fertilizerSchedule}")
                    Text("Cold-safe overnight: ${formatTempF(plant.minSafeTempF)}")
                    Text(
                        if (plant.minHardyZone.isBlank()) "Hardy zone not set" else "Hardy to zone ${plant.minHardyZone}",
                    )
                    if (plant.careNotes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(plant.careNotes, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::markWatered) { Text("Log watering") }
                        OutlinedButton(onClick = { careDialog = true }) { Text("Edit care") }
                    }
                }
            }

            state.propagation?.let { propagation ->
                item {
                    GroveCard {
                        SectionLabel("Propagation")
                        Text("Method: ${propagation.method}")
                        Text("Best season: ${propagation.bestSeason}")
                        if (propagation.steps.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            propagation.steps.forEachIndexed { index, step ->
                                Row(Modifier.padding(vertical = 2.dp)) {
                                    Text("${index + 1}.  ")
                                    Text(step)
                                }
                            }
                        }
                        if (propagation.expectations.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "What to expect: ${propagation.expectations}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!propagation.speciesSpecific) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "General guidance, because this plant has no species-specific propagation entry.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                GroveCard {
                    SectionLabel("Repotting reminder")
                    var enabled by remember(plant.repotReminderEnabled) { mutableStateOf(plant.repotReminderEnabled) }
                    var months by remember(plant.repotIntervalMonths) { mutableIntStateOf(plant.repotIntervalMonths) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Remind me to repot", modifier = Modifier.weight(1f))
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                viewModel.saveRepot(it, months, plant.lastRepottedEpochDay?.let(LocalDate::ofEpochDay))
                            },
                        )
                    }
                    if (enabled) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RepottingSchedule.PRESET_MONTHS.forEach { preset ->
                                FilterChip(
                                    selected = months == preset,
                                    onClick = {
                                        months = preset
                                        viewModel.saveRepot(true, preset, plant.lastRepottedEpochDay?.let(LocalDate::ofEpochDay))
                                    },
                                    label = { Text("$preset mo") },
                                )
                            }
                        }
                        Text("Last repotted: ${formatEpochDay(plant.lastRepottedEpochDay ?: plant.addedEpochDay)}")
                        OutlinedButton(onClick = viewModel::markRepotted) { Text("Mark repotted") }
                    } else {
                        Text("Off by default. Turn on for a 12–18 month cycle.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (state.sections.showWateringHistory) {
                item {
                    GroveCard {
                        SectionLabel("Watering history")
                        state.watering.forEach { event ->
                            val date = Instant.ofEpochMilli(event.wateredAtMillis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                            Text("• $date")
                        }
                    }
                }
            }

            if (state.sections.showNotes) {
                item {
                    GroveCard {
                        SectionLabel("Notes")
                        Text(plant.notes)
                        TextButton(onClick = { notesDialog = true }) { Text("Edit notes") }
                    }
                }
            }

            if (state.sections.showPhotoTimeline) {
                item {
                    GroveCard {
                        SectionLabel("Photo timeline")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.photos, key = { it.id }) { photo ->
                                Column {
                                    PlantPhoto(
                                        path = photo.filePath,
                                        revision = state.photoRevision,
                                        modifier = Modifier
                                            .size(108.dp)
                                            .clip(RoundedCornerShape(16.dp)),
                                    )
                                    val date = Instant.ofEpochMilli(photo.takenAtMillis)
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    Text(date.format(DateTimeFormatter.ofPattern("MMM d")), style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = { viewModel.rotatePhoto(photo.filePath) }) {
                                        Text("Rotate")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.sections.showStatus) {
                item {
                    GroveCard {
                        SectionLabel("Status")
                        val status = PlantStatus.fromStorage(plant.status)
                        Text(status.name.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() })
                        Text("Date: ${formatEpochDay(plant.statusEpochDay)}")
                        if (!plant.statusNote.isNullOrBlank()) Text(plant.statusNote!!)
                        TextButton(onClick = { statusDialog = true }) { Text("Update status") }
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.sections.showNotes) AddChip("+ Add notes") { notesDialog = true }
                    if (!state.sections.showPhotoTimeline) {
                        AddChip("+ Add photo") {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    } else {
                        AddChip("+ Add photo") {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                    AddChip("Take photo") { launchCamera() }
                    if (!state.sections.showStatus) AddChip("+ Mark given away or lost") { statusDialog = true }
                    if (PlantStatus.fromStorage(plant.status) != PlantStatus.ACTIVE) {
                        AddChip("Return to active") {
                            viewModel.markStatus(PlantStatus.ACTIVE, null, null)
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.deletePlant(onBack) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Delete plant") }
            }
        }
    }

    if (nicknameDialog && plant != null) {
        var value by remember { mutableStateOf(plant.nickname.orEmpty()) }
        AlertDialog(
            onDismissRequest = { nicknameDialog = false },
            title = { Text("Nickname") },
            text = {
                OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Optional nickname") })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveNickname(value)
                    nicknameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { nicknameDialog = false }) { Text("Cancel") } },
        )
    }

    if (notesDialog && plant != null) {
        var value by remember { mutableStateOf(plant.notes) }
        AlertDialog(
            onDismissRequest = { notesDialog = false },
            title = { Text("Notes") },
            text = {
                OutlinedTextField(value = value, onValueChange = { value = it }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveNotes(value)
                    notesDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { notesDialog = false }) { Text("Cancel") } },
        )
    }

    if (careDialog && plant != null) {
        var sunlight by remember { mutableStateOf(plant.sunlight) }
        var interval by remember { mutableStateOf(plant.wateringIntervalDays.toString()) }
        var fertilizer by remember { mutableStateOf(plant.fertilizerSchedule) }
        var minTemp by remember { mutableStateOf(plant.minSafeTempF.toString()) }
        var zone by remember { mutableStateOf(plant.minHardyZone) }
        var notes by remember { mutableStateOf(plant.careNotes) }
        AlertDialog(
            onDismissRequest = { careDialog = false },
            title = { Text("Edit care guide") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sunlight, { sunlight = it }, label = { Text("Sunlight") })
                    OutlinedTextField(interval, { interval = it }, label = { Text("Days between watering") })
                    OutlinedTextField(fertilizer, { fertilizer = it }, label = { Text("Fertilizer") })
                    OutlinedTextField(minTemp, { minTemp = it }, label = { Text("Min safe °F") })
                    OutlinedTextField(zone, { zone = it }, label = { Text("Min hardy zone") })
                    OutlinedTextField(notes, { notes = it }, label = { Text("Care notes") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveCare(
                        sunlight,
                        interval.toIntOrNull() ?: plant.wateringIntervalDays,
                        fertilizer,
                        minTemp.toDoubleOrNull() ?: plant.minSafeTempF,
                        zone,
                        notes,
                    )
                    careDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { careDialog = false }) { Text("Cancel") } },
        )
    }

    if (statusDialog && plant != null) {
        var note by remember { mutableStateOf(plant.statusNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { statusDialog = false },
            title = { Text("Plant status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Given away or lost plants leave watering reminders.")
                    OutlinedTextField(note, { note = it }, label = { Text("Optional note") })
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.markStatus(PlantStatus.GIVEN_AWAY, LocalDate.now(), note)
                        statusDialog = false
                    }) { Text("Given away") }
                    TextButton(onClick = {
                        viewModel.markStatus(PlantStatus.LOST, LocalDate.now(), note)
                        statusDialog = false
                    }) { Text("Lost") }
                }
            },
            dismissButton = { TextButton(onClick = { statusDialog = false }) { Text("Cancel") } },
        )
    }
}
