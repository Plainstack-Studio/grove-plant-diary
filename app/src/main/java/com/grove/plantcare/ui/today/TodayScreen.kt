package com.grove.plantcare.ui.today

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
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.SectionLabel
import com.grove.plantcare.ui.formatTempF

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onOpenPlant: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading && state.plantCount == 0 && state.checklist.isEmpty) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Grove - Plant Diary", style = MaterialTheme.typography.displaySmall)
            Text("Today", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    state.settings.coldChecksReady ->
                        "${state.settings.locationName} · Zone ${state.settings.usdaZone}"
                    else -> "Set your city and USDA zone in Settings for cold alerts"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!state.settings.coldChecksReady) {
            item {
                GroveCard {
                    Text("Cold-weather checks are waiting", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Open Settings and enter your city plus USDA hardiness zone. Grove will not guess a location.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val forecast = state.forecast
        if (state.checklist.coldAlerts.isNotEmpty() && forecast != null) {
            item {
                GroveCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.padding(6.dp))
                        Text("Cold night ahead", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Overnight low near ${formatTempF(forecast.overnightLowF)} in ${state.settings.locationName}. Zone ${state.settings.usdaZone} plants below their safe temperature should come inside.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    state.checklist.coldAlerts.forEach { alert ->
                        Text("• ${alert.displayName} · safe above ${formatTempF(alert.minSafeTempF)}")
                    }
                }
            }
        } else if (forecast != null) {
            item {
                Text(
                    "Overnight low ${formatTempF(forecast.overnightLowF)}${if (forecast.fromCache) " · last saved forecast" else ""}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionLabel("Watering checklist") }
        if (state.checklist.watering.isEmpty()) {
            item {
                GroveCard {
                    Text("Nothing to water today.", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.plantCount == 0) "Add a plant to start a care schedule." else "Active plants are on track.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(state.checklist.watering, key = { it.plantId }) { item ->
                GroveCard(onClick = { onOpenPlant(item.plantId) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.padding(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (item.daysOverdue > 0) "${item.daysOverdue} day${if (item.daysOverdue == 1L) "" else "s"} overdue" else "Due today",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Button(onClick = { viewModel.markWatered(item.plantId) }) {
                                Text("Watered")
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = { viewModel.snoozeWatering(item.plantId) }) {
                                Text("Snooze 1 day")
                            }
                        }
                    }
                }
            }
        }

        if (state.checklist.repotting.isNotEmpty()) {
            item { SectionLabel("Repotting") }
            items(state.checklist.repotting, key = { "repot-${it.plantId}" }) { item ->
                GroveCard(onClick = { onOpenPlant(item.plantId) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(item.scientificName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { viewModel.markRepotted(item.plantId) }) {
                            Text("Mark repotted")
                        }
                    }
                }
            }
        }

        if (state.checklist.isEmpty && state.plantCount > 0 && state.checklist.coldAlerts.isEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.padding(6.dp))
                    Text("You're caught up.")
                }
            }
        }

        state.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
    }
}
