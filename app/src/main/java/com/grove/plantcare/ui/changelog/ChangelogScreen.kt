package com.grove.plantcare.ui.changelog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grove.plantcare.domain.changelog.ChangelogEntry
import com.grove.plantcare.ui.components.GroveCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogScreen(
    entries: List<ChangelogEntry>,
    currentVersion: String,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Changelog") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Grove - Plant Diary", style = MaterialTheme.typography.displaySmall)
                Text(
                    "What's new in each release, newest first. Available offline.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entries.isEmpty()) {
                item {
                    Text("No changelog entries are available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(entries, key = { it.version }) { entry ->
                GroveCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.versionLabel, style = MaterialTheme.typography.titleLarge)
                        if (sameVersion(entry.version, currentVersion)) {
                            Text(
                                "  · Installed",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    val date = formatChangelogDate(entry.date)
                    if (date.isNotBlank()) {
                        Text(date, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    entry.highlights.forEach { highlight ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text("•  ")
                            Text(highlight)
                        }
                    }
                }
            }
        }
    }
}

private fun sameVersion(a: String, b: String): Boolean =
    a.trim().removePrefix("v").removeSuffix("-debug") == b.trim().removePrefix("v").removeSuffix("-debug")

internal fun formatChangelogDate(raw: String): String =
    runCatching {
        LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    }.getOrDefault(raw)
