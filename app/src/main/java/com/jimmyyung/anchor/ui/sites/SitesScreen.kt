package com.jimmyyung.anchor.ui.sites

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jimmyyung.anchor.data.SiteEditResult
import com.jimmyyung.anchor.ui.AnchorScreen
import com.jimmyyung.anchor.ui.Muted
import com.jimmyyung.anchor.ui.PrimaryButton
import com.jimmyyung.anchor.ui.QuietTextButton

@Composable
fun SitesScreen(
    sites: List<String>,
    onBack: () -> Unit,
    onAdd: (String, (SiteEditResult) -> Unit) -> Unit,
    onReplace: (String, String, (SiteEditResult) -> Unit) -> Unit,
    onRemove: (String) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }

    AnchorScreen {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            QuietTextButton("Back", onBack)
            Text("Sites", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Muted("A domain, or a link you paste. Anchor keeps the domain. example.com also covers www.example.com.")
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            if (sites.isEmpty()) {
                Text(
                    "No sites yet. Add one you want Anchor to notice.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            sites.forEach { host ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    onClick = { editing = host },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            host,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 16.dp),
                        )
                        IconButton(onClick = { removing = host }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove $host")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PrimaryButton("Add a site", { adding = true })
        Spacer(Modifier.height(12.dp))
    }

    val dialogHost = when {
        adding -> ""
        editing != null -> editing
        else -> null
    }
    if (dialogHost != null) {
        SiteDialog(
            initial = dialogHost,
            title = if (adding) "Add a site" else "Edit site",
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { raw, done ->
                if (adding) {
                    onAdd(raw) { result ->
                        if (result is SiteEditResult.Saved) adding = false
                        done(result)
                    }
                } else {
                    val previous = editing ?: return@SiteDialog
                    onReplace(previous, raw) { result ->
                        if (result is SiteEditResult.Saved) editing = null
                        done(result)
                    }
                }
            },
        )
    }

    removing?.let { host ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove $host?") },
            text = { Text("Anchor will stop watching it.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemove(host)
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text("Keep") }
            },
        )
    }
}

@Composable
private fun SiteDialog(
    initial: String,
    title: String,
    onDismiss: () -> Unit,
    onSave: (String, (SiteEditResult) -> Unit) -> Unit,
) {
    var text by rememberSaveable(initial) { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Domain") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        Text(error ?: "reddit.com also matches www.reddit.com.")
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(text) { result ->
                        error = when (result) {
                            SiteEditResult.Saved -> null
                            SiteEditResult.Duplicate -> "That's already on the list."
                            is SiteEditResult.Invalid -> result.reason
                        }
                    }
                },
                enabled = text.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
