package com.developer.anchor.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.developer.anchor.data.AnchorSettings
import com.developer.anchor.data.AnchorStore
import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.ui.AnchorScreen
import com.developer.anchor.ui.DeviceStatus
import com.developer.anchor.ui.Muted
import com.developer.anchor.ui.QuietTextButton
import com.developer.anchor.ui.uiText

@Composable
fun SettingsScreen(
    settings: AnchorSettings,
    status: DeviceStatus,
    vpnRunning: Boolean,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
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
    val text = uiText()
    var goal by rememberSaveable(settings.goalName) { mutableStateOf(settings.goalName) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val trimmed = goal.trim()
    val goalChanged = trimmed.isNotEmpty() && trimmed != settings.goalName && trimmed.length <= AnchorStore.MAX_GOAL

    AnchorScreen {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            QuietTextButton(text.back, onBack)
            Text(text.settings, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(text.languageTitle, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Muted(text.languageBody)
            Spacer(Modifier.height(8.dp))
            LanguageChoice(
                label = text.englishName,
                selected = language == AppLanguage.English,
                onClick = { onLanguage(AppLanguage.English) },
            )
            Spacer(Modifier.height(8.dp))
            LanguageChoice(
                label = text.traditionalChineseName,
                selected = language == AppLanguage.TraditionalChinese,
                onClick = { onLanguage(AppLanguage.TraditionalChinese) },
            )
            Spacer(Modifier.height(22.dp))
            Text(text.goal, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { if (it.length <= AnchorStore.MAX_GOAL) goal = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text.nameTheGoal) },
                supportingText = { Text(text.goalRenameNote(trimmed)) },
                singleLine = true,
            )
            if (goalChanged) {
                QuietTextButton(text.saveName, { onSaveGoal(trimmed) })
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
                        Text(text.puzzle, style = MaterialTheme.typography.titleMedium)
                        Muted(text.puzzleBody)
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
                        Text(text.sites, style = MaterialTheme.typography.titleMedium)
                        Muted(
                            if (settings.sites.isEmpty()) text.noneYet else settings.sites.joinToString(", "),
                        )
                    }
                    Text(text.edit, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(text.permissions, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Muted(text.permissionsBody)
            Spacer(Modifier.height(8.dp))
            PermissionRow(
                text.browserAccess,
                if (status.accessibilityOn) text.on else text.off,
                text.browserAccessSettingsBody,
                onAppDetails,
                text.openAccessibility,
                onAccessibility,
                text.open,
            )
            PermissionRow(
                text.appearOverApps,
                if (status.overlayOn) text.on else text.off,
                text.appearOverAppsBody,
                onOverlay,
                actionLabel = text.open,
            )
            PermissionRow(
                text.notifications,
                if (status.notificationsOn) text.on else text.off,
                text.notificationsSettingsBody,
                onNotifications,
                actionLabel = text.open,
            )
            PermissionRow(
                text.fullScreenNotification,
                if (status.fullScreenIntentOn) text.on else text.off,
                text.fullScreenBody,
                onFullScreen,
                actionLabel = text.open,
            )
            PermissionRow(
                text.dnsFilter,
                if (vpnRunning) text.on else text.off,
                text.dnsFilterBody,
                onPrivateDns,
                actionLabel = text.privateDns,
            )
            Spacer(Modifier.height(8.dp))
            QuietTextButton(text.appInfoAndBattery, onAppDetails)
            Muted(text.batteryBody)
            Spacer(Modifier.height(18.dp))
            Text(text.dayCount, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Muted(text.dayCountBody)
            QuietTextButton(text.startDay1FromToday, { confirmReset = true })
            Spacer(Modifier.height(24.dp))
            Muted(text.settingsDisclaimer)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(text.startDay1Question) },
            text = { Text(text.resetBody(settings.goalName)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onBeginAgain()
                }) { Text(text.startDay1) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(text.keepMyDays) }
            },
        )
    }
}

@Composable
private fun LanguageChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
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
    actionLabel: String,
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
