package com.grove.plantcare.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.PlantAvatar
import com.grove.plantcare.ui.formatEpochDay

@Composable
fun PlantsScreen(
    viewModel: PlantsViewModel,
    onOpenPlant: (Long) -> Unit,
    onExportShowcase: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("My plants", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onExportShowcase) {
            Text("Export Plant Showcase (PDF)")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search nickname or species") },
            singleLine = true,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.filter == PlantFilter.ACTIVE,
                onClick = { viewModel.setFilter(PlantFilter.ACTIVE) },
                label = { Text("Active") },
            )
            FilterChip(
                selected = state.filter == PlantFilter.ARCHIVED,
                onClick = { viewModel.setFilter(PlantFilter.ARCHIVED) },
                label = { Text("Given away or lost") },
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.plants.isEmpty()) {
                item {
                    Text(
                        if (state.filter == PlantFilter.ACTIVE) {
                            "No active plants yet. Tap + to add one by photo or name."
                        } else {
                            "No plants marked given away or lost."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.plants, key = { it.id }) { plant ->
                GroveCard(onClick = { onOpenPlant(plant.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlantAvatar(plant.coverPhotoPath)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            val nick = plant.nickname?.trim().orEmpty()
                            if (nick.isNotEmpty()) {
                                Text(nick, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    plant.scientificName,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(plant.commonName, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text(
                                    DisplayName.primary(null, plant.commonName, plant.scientificName),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    plant.scientificName,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val status = PlantStatus.fromStorage(plant.status)
                            if (!status.isActive) {
                                Text(
                                    status.name.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() } +
                                        plant.statusEpochDay?.let { " · ${formatEpochDay(it)}" }.orEmpty(),
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            } else {
                                Text(
                                    "Water every ${plant.wateringIntervalDays} days",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
