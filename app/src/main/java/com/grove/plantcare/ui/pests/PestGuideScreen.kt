package com.grove.plantcare.ui.pests

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ImageNotSupported
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.grove.plantcare.data.pests.PestImageCatalog
import com.grove.plantcare.domain.pests.PestGuide
import com.grove.plantcare.domain.pests.PestGuideSearch
import com.grove.plantcare.ui.components.GroveCard
import com.grove.plantcare.ui.components.SectionLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PestGuideScreen(
    guides: List<PestGuide>,
    images: PestImageCatalog,
    onBack: () -> Unit,
    onOpenCredits: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(guides, query) { PestGuideSearch.filter(guides, query) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pest Guide") },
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
                    "Common plant pests and problems, with symptoms, organic and home treatments, and prevention. Works offline.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search pests, symptoms, or plants") },
                    singleLine = true,
                )
                Text(
                    "Image credits",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenCredits)
                        .padding(vertical = 10.dp),
                )
            }
            if (visible.isEmpty()) {
                item {
                    Text(
                        "No pests match this search.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(visible, key = { it.id }) { guide ->
                PestCard(guide, images)
            }
        }
    }
}

@Composable
private fun PestCard(guide: PestGuide, images: PestImageCatalog) {
    var expanded by rememberSaveable(guide.id) { mutableStateOf(false) }
    GroveCard(onClick = { expanded = !expanded }) {
        Column(Modifier.animateContentSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(guide.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    if (expanded) "Hide" else "Details",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (guide.aliases.isNotEmpty()) {
                Text(
                    "Also called: " + guide.aliases.joinToString(", "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (guide.setting.isNotBlank()) {
                Text(guide.setting, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
            }
            if (guide.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(guide.summary)
            }
            if (expanded) {
                Spacer(Modifier.height(12.dp))
                PestReferencePicture(guide, images)
                BulletSection("Symptoms", guide.symptoms)
                if (guide.howToSpot.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    SectionLabel("How to spot them")
                    Text(guide.howToSpot)
                }
                if (guide.hosts.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    SectionLabel("Common hosts and conditions")
                    Text(guide.hosts)
                }
                BulletSection("Treatment", guide.treatments)
                BulletSection("Prevention", guide.prevention)
            }
        }
    }
}

@Composable
private fun BulletSection(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    SectionLabel(title)
    lines.forEach { line ->
        Row(Modifier.padding(vertical = 2.dp)) {
            Text("•  ")
            Text(line)
        }
    }
}

@Composable
private fun PestReferencePicture(guide: PestGuide, images: PestImageCatalog) {
    val model = images.imageModel(guide.id)
    val credit = images.creditFor(guide.id)
    val context = LocalContext.current
    var failed by remember(guide.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    if (model != null && !failed) {
        AsyncImage(
            model = model,
            contentDescription = "Reference picture of ${guide.name}",
            contentScale = ContentScale.Fit,
            onError = { failed = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .clip(shape)
                // Light neutral backing keeps photos with a white background visible in dark theme.
                .background(Color(0xFFF3F1EA))
                .padding(6.dp),
        )
        if (credit != null) {
            val link = credit.linkUrl
            Text(
                credit.attributionLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (link != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .then(
                        if (link != null) {
                            Modifier.clickable(role = Role.Button, onClickLabel = "Open photo source") {
                                openLink(context, link)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 6.dp),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.ImageNotSupported,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "No reference picture",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun openLink(context: android.content.Context, url: String) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
