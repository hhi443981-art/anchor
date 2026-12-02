package com.jimmyyung.anchor.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jimmyyung.anchor.data.AnchorSettings
import com.jimmyyung.anchor.domain.Copy
import com.jimmyyung.anchor.domain.dayNumber
import com.jimmyyung.anchor.ui.AnchorScreen
import com.jimmyyung.anchor.ui.DeviceStatus
import com.jimmyyung.anchor.ui.Muted
import com.jimmyyung.anchor.ui.QuietTextButton
import com.jimmyyung.anchor.ui.SecondaryButton
import java.time.LocalDate

@Composable
fun HomeScreen(
    settings: AnchorSettings,
    status: DeviceStatus,
    vpnRunning: Boolean,
    vpnError: String?,
    onOpenSettings: () -> Unit,
    onOpenSites: () -> Unit,
    onPractice: () -> Unit,
    onStartProtection: () -> Unit,
    onStopProtection: () -> Unit,
    onAccessibility: () -> Unit,
    onOverlay: () -> Unit,
    onAppDetails: () -> Unit,
    onPrivateDns: () -> Unit,
    onNotifications: () -> Unit,
) {
    val today = LocalDate.now().toEpochDay()
    val day = dayNumber(settings.goalStartEpochDay, today, settings.seenEpochDay)
    val sentence = Copy.dayOf(day, settings.goalName)
    val protectionOn = vpnRunning

    AnchorScreen {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Anchor", style = MaterialTheme.typography.headlineMedium)
                QuietTextButton("Settings", onOpenSettings)
            }
            Spacer(Modifier.height(28.dp))
            Text(
                sentence,
                style = MaterialTheme.typography.headlineLarge,
            )
            if (settings.pauses > 0) {
                Spacer(Modifier.height(12.dp))
                Muted(
                    if (settings.pauses == 1) "Anchor has paused with you once."
                    else "Anchor has paused with you ${settings.pauses} times.",
                )
            }
            Spacer(Modifier.height(28.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Protection", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Muted(
                                if (protectionOn) {
                                    "Anchor can step in, and listed names do not resolve through the phone's DNS."
                                } else {
                                    "Protection is off. Listed sites open as usual. The day count stays as it is."
                                },
                            )
                        }
                        Switch(
                            checked = protectionOn,
                            onCheckedChange = { want ->
                                if (want) onStartProtection() else onStopProtection()
                            },
                        )
                    }
                    if (!vpnError.isNullOrBlank() && !vpnRunning) {
                        Spacer(Modifier.height(10.dp))
                        Text(vpnError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (!status.accessibilityOn || !status.overlayOn || !status.notificationsOn || !status.privateDnsOff) {
                Spacer(Modifier.height(16.dp))
                Text("So the pause can appear", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
            }
            if (!status.accessibilityOn) {
                SetupNote(
                    title = "Browser access",
                    body = "On Android 13 and newer, open Anchor's app info, use the menu, and allow restricted settings. Then turn Anchor on under Accessibility. Anchor reads only the address bar.",
                    action = "App info",
                    onAction = onAppDetails,
                    second = "Accessibility",
                    onSecond = onAccessibility,
                )
            }
            if (!status.overlayOn) {
                SetupNote(
                    title = "Appear over other apps",
                    body = "This lets the pause open on top of the browser. Android allows that only after you grant it.",
                    action = "Allow",
                    onAction = onOverlay,
                )
            }
            if (!status.notificationsOn) {
                SetupNote(
                    title = "Notifications",
                    body = "If the pause screen cannot open, Anchor can still reach you with a notification.",
                    action = "Allow",
                    onAction = onNotifications,
                )
            }
            if (!status.privateDnsOff) {
                SetupNote(
                    title = "Private DNS is on",
                    body = "Android may hide site names from the DNS filter. The browser pause still works. Set Private DNS to Off for the filter to see ordinary lookups.",
                    action = "Private DNS",
                    onAction = onPrivateDns,
                )
            }
            Spacer(Modifier.height(20.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        if (settings.sites.isEmpty()) "No sites yet" else "${settings.sites.size} ${if (settings.sites.size == 1) "site" else "sites"}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Muted(
                        if (settings.sites.isEmpty()) {
                            "Add the sites that tend to pull you in."
                        } else {
                            settings.sites.take(3).joinToString(", ") +
                                if (settings.sites.size > 3) ", +${settings.sites.size - 3}" else ""
                        },
                    )
                    QuietTextButton("Edit sites", onOpenSites)
                }
            }
            Spacer(Modifier.height(16.dp))
            SecondaryButton("Practice the pause", onPractice)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SetupNote(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    second: String? = null,
    onSecond: (() -> Unit)? = null,
) {
    Spacer(Modifier.height(8.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row {
                QuietTextButton(action, onAction)
                if (second != null && onSecond != null) {
                    QuietTextButton(second, onSecond)
                }
            }
        }
    }
}
