package com.grove.plantcare.ui.pests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.grove.plantcare.domain.pests.PestGuide
import com.grove.plantcare.domain.pests.PestImageCredit
import com.grove.plantcare.ui.components.GroveCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageCreditsScreen(
    guides: List<PestGuide>,
    credits: List<PestImageCredit>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val names = guides.associate { it.id to it.name }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image credits") },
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
                Text(
                    "Reference pictures in the Pest Guide are bundled with the app and work offline. Credits for each picture are listed below. Tap a link to open the source or license when you are online.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (credits.isEmpty()) {
                item {
                    Text(
                        "No image credits are bundled yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(credits, key = { it.id }) { credit ->
                GroveCard {
                    Text(names[credit.id] ?: credit.id, style = MaterialTheme.typography.titleMedium)
                    if (credit.title.isNotBlank()) {
                        Text("Title: ${credit.title}")
                    }
                    if (credit.author.isNotBlank()) {
                        Text("Author: ${credit.author}")
                    }
                    CreditLink("Source", credit.sourceUrl) { openLink(context, it) }
                    if (credit.license.isNotBlank()) {
                        if (credit.licenseUrl.isNotBlank()) {
                            CreditLink("License", credit.license, credit.licenseUrl) { openLink(context, it) }
                        } else {
                            Text("License: ${credit.license}")
                        }
                    }
                    credit.modifiedNote?.let { note ->
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditLink(label: String, url: String, onOpen: (String) -> Unit) =
    CreditLink(label, url, url, onOpen)

@Composable
private fun CreditLink(label: String, text: String, url: String, onOpen: (String) -> Unit) {
    if (url.isBlank()) return
    Text(
        "$label: $text",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clickable(role = Role.Button, onClickLabel = "Open $label") { onOpen(url) }
            .padding(vertical = 6.dp),
    )
}
