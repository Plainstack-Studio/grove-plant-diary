package com.grove.plantcare.ui.add

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.PlantAvatar
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlantScreen(
    viewModel: AddPlantViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaved: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCapture by remember { mutableStateOf<Pair<File, Uri>?>(null) }

    LaunchedEffect(state.savedPlantId) {
        state.savedPlantId?.let(onSaved)
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onGalleryUri(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCapture?.first
        if (success && file != null && file.exists()) {
            viewModel.onCameraFile(file)
        }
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
                title = { Text("Add a plant") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.step) {
                AddStep.CHOICE -> {
                    item {
                        Text("Identify from a photo, enter the species yourself, or save an unknown plant.", style = MaterialTheme.typography.bodyLarge)
                    }
                    item {
                        GroveCard(onClick = viewModel::startPhoto) {
                            Text("Photo identification", style = MaterialTheme.typography.titleLarge)
                            Text("Camera or gallery, using Pl@ntNet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        GroveCard(onClick = viewModel::startManual) {
                            Text("Enter species manually", style = MaterialTheme.typography.titleLarge)
                            Text("Autocomplete works offline with a built-in plant catalog.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        GroveCard(onClick = viewModel::startUnknown) {
                            Text("Save as unknown", style = MaterialTheme.typography.titleLarge)
                            Text("Keep a photo and/or nickname with default care. Identify the species later.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                AddStep.CAPTURE, AddStep.IDENTIFYING -> {
                    item {
                        Text("Take a clear photo of a leaf, flower, or the whole plant.")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = ::launchCamera) { Text("Camera") }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            ) { Text("Gallery") }
                        }
                    }
                    if (state.identifying) {
                        item {
                            CircularProgressIndicator()
                            Text("Identifying…")
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::startManual) { Text("Skip photo lookup") }
                            OutlinedButton(onClick = viewModel::startUnknown) { Text("Save as unknown") }
                        }
                    }
                }

                AddStep.MATCHES -> {
                    item {
                        state.photoPath?.let { path ->
                            PlantAvatar(path, revision = state.photoRevision)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = viewModel::rotatePhoto) { Text("Rotate 90°") }
                        }
                        if (state.missingApiKey) {
                            GroveCard {
                                Text("Add a Pl@ntNet API key to identify photos.", style = MaterialTheme.typography.titleMedium)
                                Text("You can still enter the species manually right now. A free key is available at my.plantnet.org.")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onOpenSettings) { Text("Open Settings") }
                                    OutlinedButton(onClick = viewModel::startManual) { Text("Enter manually") }
                                }
                            }
                        }
                        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (state.projectUsed != null) {
                            Text("Project: ${state.projectUsed}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(state.matches) { match ->
                        GroveCard(onClick = { viewModel.confirmMatch(match) }) {
                            Text(match.scientificName, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic)
                            if (match.commonNames.isNotEmpty()) {
                                Text(match.commonNames.joinToString())
                            }
                            Text(
                                "${(match.score * 100).toInt()}% confidence",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    item {
                        OutlinedButton(onClick = viewModel::startManual, modifier = Modifier.fillMaxWidth()) {
                            Text("None of these — enter manually")
                        }
                    }
                    item {
                        OutlinedButton(onClick = viewModel::startUnknown, modifier = Modifier.fillMaxWidth()) {
                            Text("Save as unknown plant")
                        }
                    }
                }

                AddStep.MANUAL -> {
                    item {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Search species or common name") },
                        )
                    }
                    items(state.suggestions) { suggestion ->
                        GroveCard(onClick = { viewModel.pickSuggestion(suggestion) }) {
                            Text(suggestion.scientificName, fontStyle = FontStyle.Italic)
                            if (suggestion.commonName.isNotBlank()) Text(suggestion.commonName)
                            Text(suggestion.source, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        Button(onClick = viewModel::applyManualTyped, enabled = state.query.isNotBlank()) {
                            Text("Use this name")
                        }
                    }
                    item {
                        OutlinedButton(onClick = viewModel::startUnknown, modifier = Modifier.fillMaxWidth()) {
                            Text("Save as unknown plant")
                        }
                    }
                }

                AddStep.CONFIRM -> {
                    item {
                        state.photoPath?.let { path ->
                            PlantAvatar(path, revision = state.photoRevision)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = viewModel::rotatePhoto) { Text("Rotate 90°") }
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = ::launchCamera) { Text("Camera") }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            ) { Text("Gallery") }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (state.unknown) {
                            Text("Unknown", style = MaterialTheme.typography.headlineSmall)
                            Text("Species not identified yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(state.scientificName, style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic)
                            Text(state.commonName)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.nickname,
                            onValueChange = viewModel::setNickname,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Nickname (optional)") },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Placement", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Indoor plants get a longer watering interval. You can edit it after saving.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlantPlacement.entries.forEach { placement ->
                                FilterChip(
                                    selected = state.placement == placement,
                                    onClick = { viewModel.setPlacement(placement) },
                                    label = { Text(placement.label) },
                                )
                            }
                        }
                    }
                    item {
                        CareEditor(guide = state.guide, onChange = viewModel::updateGuide)
                    }
                    item {
                        Button(
                            onClick = viewModel::save,
                            enabled = !state.saving,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (state.saving) "Saving…" else "Save plant") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareEditor(guide: CareGuide, onChange: (CareGuide) -> Unit) {
    GroveCard {
        Text("Care guide", style = MaterialTheme.typography.titleLarge)
        Text("Stored on this device after you save. You can edit any value.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = guide.sunlight,
            onValueChange = { onChange(guide.copy(sunlight = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Sunlight") },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = guide.wateringIntervalDays.toString(),
            onValueChange = { value ->
                value.toIntOrNull()?.let { onChange(guide.copy(wateringIntervalDays = it)) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Days between watering") },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = guide.fertilizerSchedule,
            onValueChange = { onChange(guide.copy(fertilizerSchedule = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Fertilizer schedule") },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = guide.minSafeTempF.toString(),
            onValueChange = { value ->
                value.toDoubleOrNull()?.let { onChange(guide.copy(minSafeTempF = it)) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Minimum safe overnight °F") },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = guide.minHardyZone,
            onValueChange = { onChange(guide.copy(minHardyZone = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Minimum hardy USDA zone") },
        )
    }
}
