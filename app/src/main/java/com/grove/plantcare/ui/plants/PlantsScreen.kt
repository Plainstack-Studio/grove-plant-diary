package com.grove.plantcare.ui.plants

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
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.plants.PlantStatusFilter
import com.grove.plantcare.domain.plants.PlantTagFilter
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.PlantAvatar
import com.grove.plantcare.ui.formatEpochDay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantsScreen(
    viewModel: PlantsViewModel,
    onOpenPlant: (Long) -> Unit,
    onExportShowcase: () -> Unit,
    onOpenPestGuide: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("My plants", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onExportShowcase) {
                Text("Export Plant Showcase (PDF)")
            }
            OutlinedButton(onClick = onOpenPestGuide) {
                Text("Pest Guide")
            }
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
                selected = state.filter == PlantStatusFilter.ACTIVE,
                onClick = { viewModel.setFilter(PlantStatusFilter.ACTIVE) },
                label = { Text("Active") },
            )
            FilterChip(
                selected = state.filter == PlantStatusFilter.ARCHIVED,
                onClick = { viewModel.setFilter(PlantStatusFilter.ARCHIVED) },
                label = { Text("Given away or lost") },
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlantTagFilter.entries.forEach { tag ->
                FilterChip(
                    selected = state.tagFilter == tag,
                    onClick = { viewModel.setTagFilter(tag) },
                    label = {
                        Text(
                            when (tag) {
                                PlantTagFilter.ALL -> "All"
                                PlantTagFilter.INDOOR -> "Indoor"
                                PlantTagFilter.OUTDOOR -> "Outdoor"
                                PlantTagFilter.UNKNOWN -> "Unknown"
                                PlantTagFilter.DUE -> "Due"
                            },
                        )
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.plants.isEmpty()) {
                item {
                    Text(
                        if (state.filter == PlantStatusFilter.ACTIVE) {
                            "No plants match this view. Tap + to add one by photo, name, or as Unknown."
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
                            val unknown = UnknownPlant.isUnknown(plant.scientificName, plant.commonName)
                            val scientificLabel = if (unknown) "Unknown" else plant.scientificName
                            if (nick.isNotEmpty()) {
                                Text(nick, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    scientificLabel,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    if (unknown) UnknownPlant.COMMON_NAME else plant.commonName,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            } else {
                                Text(
                                    DisplayName.primary(null, plant.commonName, plant.scientificName),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    scientificLabel,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val status = PlantStatus.fromStorage(plant.status)
                            val placement = PlantPlacement.fromStorage(plant.placement)
                            if (!status.isActive) {
                                Text(
                                    status.name.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() } +
                                        plant.statusEpochDay?.let { " · ${formatEpochDay(it)}" }.orEmpty(),
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            } else {
                                Text(
                                    "${placement.label} · Water every ${plant.wateringIntervalDays} days",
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
