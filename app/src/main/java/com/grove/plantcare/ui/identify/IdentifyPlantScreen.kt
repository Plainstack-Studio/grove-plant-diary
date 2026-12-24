package com.grove.plantcare.ui.identify

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.PlantAvatar
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentifyPlantScreen(
    viewModel: IdentifyPlantViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onIdentified: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCapture by remember { mutableStateOf<Pair<File, Uri>?>(null) }

    LaunchedEffect(state.identified) {
        if (state.identified) onIdentified()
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
                title = { Text("Identify plant") },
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
                IdentifyStep.CHOICE -> {
                    item {
                        Text(
                            "Identify this unknown plant with Pl@ntNet or by entering the species yourself.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    if (!state.coverPhotoPath.isNullOrBlank()) {
                        item {
                            GroveCard(onClick = viewModel::identifyCoverPhoto) {
                                Text("Identify current photo", style = MaterialTheme.typography.titleLarge)
                                Text("Uses the plant's cover photo with Pl@ntNet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        GroveCard(onClick = viewModel::startPhoto) {
                            Text("New photo identification", style = MaterialTheme.typography.titleLarge)
                            Text("Camera or gallery, using Pl@ntNet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        GroveCard(onClick = viewModel::startManual) {
                            Text("Enter species manually", style = MaterialTheme.typography.titleLarge)
                            Text("Autocomplete works offline with a built-in plant catalog.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                IdentifyStep.CAPTURE, IdentifyStep.IDENTIFYING -> {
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
                        OutlinedButton(onClick = viewModel::startManual) { Text("Enter manually") }
                    }
                }

                IdentifyStep.MATCHES -> {
                    item {
                        state.photoPath?.let { PlantAvatar(it) }
                        if (state.missingApiKey) {
                            GroveCard {
                                Text("Add a Pl@ntNet API key to identify photos.", style = MaterialTheme.typography.titleMedium)
                                Text("You can still enter the species manually right now.")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onOpenSettings) { Text("Open Settings") }
                                    OutlinedButton(onClick = viewModel::startManual) { Text("Enter manually") }
                                }
                            }
                        }
                        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                }

                IdentifyStep.MANUAL -> {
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
                }
            }
        }
    }
}
