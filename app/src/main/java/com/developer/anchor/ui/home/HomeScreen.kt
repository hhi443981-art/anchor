package com.developer.anchor.ui.home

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
import com.developer.anchor.data.AnchorSettings
import com.developer.anchor.domain.dayNumber
import com.developer.anchor.ui.AnchorScreen
import com.developer.anchor.ui.DeviceStatus
import com.developer.anchor.ui.Muted
import com.developer.anchor.ui.QuietTextButton
import com.developer.anchor.ui.SecondaryButton
import com.developer.anchor.ui.uiText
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
    pauseWillNotAppear: Boolean,
    onStartProtection: () -> Unit,
    onRequestProtectionOff: () -> Unit,
    onAccessibility: () -> Unit,
    onOverlay: () -> Unit,
    onAppDetails: () -> Unit,
    onPrivateDns: () -> Unit,
    onNotifications: () -> Unit,
) {
    val text = uiText()
    val today = LocalDate.now().toEpochDay()
    val day = dayNumber(settings.goalStartEpochDay, today, settings.seenEpochDay)
    val sentence = text.dayOf(day, settings.goalName)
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
                Text(text.appName, style = MaterialTheme.typography.headlineMedium)
                QuietTextButton(text.settings, onOpenSettings)
            }
            Spacer(Modifier.height(28.dp))
            Text(
                sentence,
                style = MaterialTheme.typography.headlineLarge,
            )
            if (settings.pauses > 0) {
                Spacer(Modifier.height(12.dp))
                Muted(text.pauses(settings.pauses))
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
                            Text(text.protection, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Muted(
                                if (protectionOn) text.protectionOnBody else text.protectionOffBody,
                            )
                        }
                        Switch(
                            checked = protectionOn,
                            onCheckedChange = { want ->
                                if (want) onStartProtection() else onRequestProtectionOff()
                            },
                        )
                    }
                    if (!vpnError.isNullOrBlank() && !vpnRunning) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text.vpnNotice(vpnError),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (pauseWillNotAppear) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(text.pauseWillNotAppearTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(text.pauseWillNotAppearBody, style = MaterialTheme.typography.bodyMedium)
                        QuietTextButton(text.allow, onOverlay)
                    }
                }
            }
            if (!status.accessibilityOn || !status.notificationsOn || !status.privateDnsOff) {
                Spacer(Modifier.height(16.dp))
                Text(text.soPauseCanAppear, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
            }
            if (!status.accessibilityOn) {
                SetupNote(
                    title = text.browserAccess,
                    body = text.browserAccessHomeBody,
                    action = text.appInfo,
                    onAction = onAppDetails,
                    second = text.accessibility,
                    onSecond = onAccessibility,
                )
            }
            if (!status.notificationsOn) {
                SetupNote(
                    title = text.notifications,
                    body = text.notificationsHomeBody,
                    action = text.allow,
                    onAction = onNotifications,
                )
            }
            if (!status.privateDnsOff) {
                SetupNote(
                    title = text.privateDnsOnTitle,
                    body = text.privateDnsHomeBody,
                    action = text.privateDns,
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
                        if (settings.sites.isEmpty()) text.noSitesYet else text.siteCount(settings.sites.size),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Muted(
                        if (settings.sites.isEmpty()) {
                            text.addSitesPrompt
                        } else {
                            settings.sites.take(3).joinToString(", ") +
                                if (settings.sites.size > 3) ", +${settings.sites.size - 3}" else ""
                        },
                    )
                    QuietTextButton(text.editSites, onOpenSites)
                }
            }
            Spacer(Modifier.height(16.dp))
            SecondaryButton(text.practiceThePause, onPractice)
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
