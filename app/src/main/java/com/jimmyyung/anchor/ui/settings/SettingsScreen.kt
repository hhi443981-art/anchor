package com.jimmyyung.anchor.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.jimmyyung.anchor.data.AnchorSettings
import com.jimmyyung.anchor.data.AnchorStore
import com.jimmyyung.anchor.domain.Copy
import com.jimmyyung.anchor.ui.AnchorScreen
import com.jimmyyung.anchor.ui.DeviceStatus
import com.jimmyyung.anchor.ui.Muted
import com.jimmyyung.anchor.ui.QuietTextButton

@Composable
fun SettingsScreen(
    settings: AnchorSettings,
    status: DeviceStatus,
    vpnRunning: Boolean,
    onBack: () -> Unit,
    onSaveGoal: (String) -> Unit,
    onPuzzle: (Boolean) -> Unit,
    onSites: () -> Unit,
    onBeginAgain: () -> Unit,
    onAccessibility: () -> Unit,
    onOverlay: () -> Unit,
    onAppDetails: () -> Unit,
    onPrivateDns: () -> Unit,
    onNotifications: () -> Unit,
    onFullScreen: () -> Unit,
) {
    var goal by rememberSaveable(settings.goalName) { mutableStateOf(settings.goalName) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val trimmed = goal.trim()
    val goalChanged = trimmed.isNotEmpty() && trimmed != settings.goalName && trimmed.length <= AnchorStore.MAX_GOAL

    AnchorScreen {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            QuietTextButton("Back", onBack)
            Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("Goal", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { if (it.length <= AnchorStore.MAX_GOAL) goal = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name the goal") },
                supportingText = {
                    Text("The day count stays. This only changes the name in “${Copy.dayOf(1, trimmed.ifBlank { "…" })}”")
                },
                singleLine = true,
            )
            if (goalChanged) {
                QuietTextButton("Save name", { onSaveGoal(trimmed) })
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text("Puzzle", style = MaterialTheme.typography.titleMedium)
                        Muted("A short number puzzle sits between the suggestions and the choice. On by default.")
                    }
                    Switch(checked = settings.puzzleEnabled, onCheckedChange = onPuzzle)
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                onClick = onSites,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text("Sites", style = MaterialTheme.typography.titleMedium)
                        Muted(
                            if (settings.sites.isEmpty()) "None yet" else settings.sites.joinToString(", "),
                        )
                    }
                    Text("Edit", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(22.dp))
            Text("Permissions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Muted("Anchor stays on this phone. The address bar is read only to notice sites you listed.")
            Spacer(Modifier.height(8.dp))
            PermissionRow(
                "Browser access",
                if (status.accessibilityOn) "On" else "Off",
                "Restricted settings, then Accessibility",
                onAppDetails,
                "Open Accessibility",
                onAccessibility,
            )
            PermissionRow(
                "Appear over apps",
                if (status.overlayOn) "On" else "Off",
                "Needed so the pause can cover the browser",
                onOverlay,
            )
            PermissionRow(
                "Notifications",
                if (status.notificationsOn) "On" else "Off",
                "A tap still opens the pause if the screen cannot",
                onNotifications,
            )
            PermissionRow(
                "Full-screen notification",
                if (status.fullScreenIntentOn) "On" else "Off",
                "Optional backup on Android 14 and newer",
                onFullScreen,
            )
            PermissionRow(
                "DNS filter",
                if (vpnRunning) "On" else "Off",
                "Turn it on from the home screen. Private DNS must be Off, and a browser's own secure DNS can bypass it.",
                onPrivateDns,
                actionLabel = "Private DNS",
            )
            Spacer(Modifier.height(8.dp))
            QuietTextButton("App info and battery", onAppDetails)
            Muted("If the phone stops Anchor, set Battery to Unrestricted.")
            Spacer(Modifier.height(18.dp))
            Text("Day count", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Muted("The count moves forward with the calendar. A pause does not change it. Starting day 1 from today is the only reset, and you confirm it here.")
            QuietTextButton("Start day 1 from today", { confirmReset = true })
            Spacer(Modifier.height(24.dp))
            Muted("Made for Jimmy Yung. Anchor is not a medical device, and it is not treatment.")
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Start day 1 from today?") },
            text = {
                Text("Today becomes day 1 of ${settings.goalName}. The days already counted stay in the past. This is not tied to a pause.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onBeginAgain()
                }) { Text("Start day 1") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Keep my days") }
            },
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    state: String,
    body: String,
    onAction: () -> Unit,
    secondLabel: String? = null,
    onSecond: (() -> Unit)? = null,
    actionLabel: String = "Open",
) {
    Spacer(Modifier.height(8.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(state, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(4.dp))
            Muted(body)
            Row {
                QuietTextButton(actionLabel, onAction)
                if (secondLabel != null && onSecond != null) {
                    QuietTextButton(secondLabel, onSecond)
                }
            }
        }
    }
}
