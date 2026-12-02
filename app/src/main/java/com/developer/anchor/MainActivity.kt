package com.developer.anchor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.developer.anchor.domain.UpdateStatus
import com.developer.anchor.domain.overlayGuidance
import com.developer.anchor.update.UpdateClient
import com.developer.anchor.update.UpdateUi
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.developer.anchor.locale.AppLocale
import com.developer.anchor.ui.AnchorCopy
import com.developer.anchor.ui.DeviceStatus
import com.developer.anchor.ui.MainViewModel
import com.developer.anchor.ui.MainViewModelFactory
import com.developer.anchor.ui.home.HomeScreen
import com.developer.anchor.ui.onboarding.OnboardingScreen
import com.developer.anchor.ui.openAccessibilitySettings
import com.developer.anchor.ui.openAppDetails
import com.developer.anchor.ui.openFullScreenIntentSettings
import com.developer.anchor.ui.openOverlaySettings
import com.developer.anchor.ui.openPrivateDnsSettings
import com.developer.anchor.ui.readDeviceStatus
import com.developer.anchor.ui.settings.SettingsScreen
import com.developer.anchor.ui.sites.SitesScreen
import com.developer.anchor.ui.theme.AnchorTheme
import com.developer.anchor.ui.uiText
import com.developer.anchor.vpn.AnchorVpnService
import com.developer.anchor.vpn.VpnRuntime
import com.developer.anchor.vpn.shouldRestoreProtection

class MainActivity : ComponentActivity() {
    private val confirmProtectionOff = mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean(STATE_CONFIRM_PROTECTION_OFF) == true ||
            intent.getBooleanExtra(EXTRA_CONFIRM_PROTECTION_OFF, false)
        ) {
            intent.removeExtra(EXTRA_CONFIRM_PROTECTION_OFF)
            confirmProtectionOff.value = true
        }
        enableEdgeToEdge()
        val store = (application as AnchorApp).store
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModelFactory(store))
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val stored = if (settings != null) settings?.languageTag else AppLocale.peek(this@MainActivity)
            val language = AppLocale.resolve(this@MainActivity, stored)
            AnchorTheme {
                AnchorCopy(language) {
                    AnchorRoot(viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_CONFIRM_PROTECTION_OFF, false)) {
            intent.removeExtra(EXTRA_CONFIRM_PROTECTION_OFF)
            confirmProtectionOff.value = true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_CONFIRM_PROTECTION_OFF, confirmProtectionOff.value)
    }

    @Composable
    private fun AnchorRoot(viewModel: MainViewModel) {
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val vpnRunning by VpnRuntime.running.collectAsStateWithLifecycle()
        val vpnError by VpnRuntime.error.collectAsStateWithLifecycle()
        var route by rememberSaveable { mutableStateOf(ROUTE_HOME) }
        var sitesReturn by rememberSaveable { mutableStateOf(ROUTE_HOME) }
        var resumeTick by rememberSaveable { mutableIntStateOf(0) }
        val showJourneyEnd = confirmProtectionOff.value
        val status = androidx.compose.runtime.remember(resumeTick) { readDeviceStatus(this) }

        androidx.compose.runtime.DisposableEffect(Unit) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick += 1
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }

        val notificationPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { resumeTick += 1 }

        val vpnConsent = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) startVpn()
            resumeTick += 1
        }

        val current = settings
        if (current == null) {
            com.developer.anchor.ui.AnchorScreen {
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
                androidx.compose.material3.Text(uiText().appName, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
            }
            return
        }

        if (!current.onboardingComplete) {
            OnboardingScreen(onBegin = viewModel::begin)
            return
        }

        var overlayPrompted by rememberSaveable { mutableStateOf(false) }
        val overlay = overlayGuidance(
            granted = status.overlayOn,
            promptedThisVisit = overlayPrompted,
        )
        val updateClient = remember { UpdateClient(applicationContext) }
        var updateUi by remember { mutableStateOf(UpdateUi()) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(status.overlayOn, overlayPrompted, showJourneyEnd) {
            if (showJourneyEnd) return@LaunchedEffect
            if (overlay.openSystemScreen) {
                overlayPrompted = true
                try {
                    openOverlaySettings(this@MainActivity)
                } catch (_: Exception) {
                    // The notice stays, and Allow opens the same screen.
                }
            }
        }

        LaunchedEffect(route) {
            if (route == ROUTE_SETTINGS && updateUi.status == UpdateStatus.Idle) {
                updateUi = UpdateUi(status = UpdateStatus.Checking)
                updateUi = updateClient.check()
            }
        }

        LaunchedEffect(Unit) {
            viewModel.noteToday()
            if (shouldRestoreProtection(
                    protectionEnabled = current.protectionEnabled,
                    running = VpnRuntime.running.value,
                    starting = VpnRuntime.starting.value,
                    alreadyTried = VpnRuntime.restoreAttempted,
                )
            ) {
                VpnRuntime.restoreAttempted = true
                startVpn()
            } else {
                VpnRuntime.restoreAttempted = true
            }
        }

        when (route) {
            ROUTE_SETTINGS -> SettingsScreen(
                settings = current,
                status = status,
                vpnRunning = vpnRunning,
                language = AppLocale.resolve(this, current.languageTag),
                onLanguage = viewModel::setLanguage,
                onBack = { route = ROUTE_HOME },
                onSaveGoal = viewModel::saveGoal,
                onPuzzle = viewModel::setPuzzle,
                onSites = {
                    sitesReturn = ROUTE_SETTINGS
                    route = ROUTE_SITES
                },
                onBeginAgain = viewModel::beginAgain,
                onAccessibility = { openAccessibilitySettings(this) },
                onOverlay = { openOverlaySettings(this) },
                onAppDetails = { openAppDetails(this) },
                onPrivateDns = { openPrivateDnsSettings(this) },
                onNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onFullScreen = { openFullScreenIntentSettings(this) },
                pauseWillNotAppear = overlay.pauseWillNotAppear,
                updateStatus = updateUi.status,
                updateVersion = updateUi.versionLabel,
                onCheckUpdate = {
                    val busy = updateUi.status == UpdateStatus.Checking ||
                        updateUi.status == UpdateStatus.Downloading
                    if (!busy) {
                        updateUi = UpdateUi(status = UpdateStatus.Checking)
                        scope.launch { updateUi = updateClient.check() }
                    }
                },
                onDownloadUpdate = {
                    if (updateUi.status != UpdateStatus.Downloading) {
                        val offer = updateUi
                        updateUi = offer.copy(status = UpdateStatus.Downloading)
                        scope.launch {
                            val result = updateClient.download(offer)
                            updateUi = if (result.status == UpdateStatus.ReadyToInstall) {
                                updateClient.launchInstaller(this@MainActivity, result)
                            } else {
                                result
                            }
                            if (updateUi.status == UpdateStatus.NeedsInstallPermission) {
                                updateClient.openUnknownSources(this@MainActivity)
                            }
                        }
                    }
                },
                onInstallUpdate = {
                    updateUi = updateClient.launchInstaller(this@MainActivity, updateUi)
                    if (updateUi.status == UpdateStatus.NeedsInstallPermission) {
                        updateClient.openUnknownSources(this@MainActivity)
                    }
                },
                onAllowInstalls = { updateClient.openUnknownSources(this) },
            )
            ROUTE_SITES -> SitesScreen(
                sites = current.sites,
                onBack = { route = sitesReturn },
                onAdd = viewModel::addSite,
                onReplace = viewModel::replaceSite,
                onRemove = viewModel::removeSite,
            )
            else -> HomeScreen(
                settings = current,
                status = status,
                vpnRunning = vpnRunning,
                vpnError = vpnError,
                onOpenSettings = { route = ROUTE_SETTINGS },
                onOpenSites = {
                    sitesReturn = ROUTE_HOME
                    route = ROUTE_SITES
                },
                onPractice = { startPractice(current.sites.firstOrNull().orEmpty()) },
                pauseWillNotAppear = overlay.pauseWillNotAppear,
                onStartProtection = {
                    val prepare = VpnService.prepare(this)
                    if (prepare != null) vpnConsent.launch(prepare) else startVpn()
                },
                onRequestProtectionOff = { confirmProtectionOff.value = true },
                onAccessibility = { openAccessibilitySettings(this) },
                onOverlay = { openOverlaySettings(this) },
                onAppDetails = { openAppDetails(this) },
                onPrivateDns = { openPrivateDnsSettings(this) },
                onNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }

        if (showJourneyEnd) {
            val text = uiText()
            AlertDialog(
                onDismissRequest = { confirmProtectionOff.value = false },
                title = { Text(text.endJourneyTitle) },
                text = { Text(text.endJourneyBody(current.goalName)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmProtectionOff.value = false
                            viewModel.confirmProtectionOff()
                            stopVpn()
                        },
                    ) { Text(text.endJourneyConfirm) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmProtectionOff.value = false }) {
                        Text(text.endJourneyKeep)
                    }
                },
            )
        }
    }

    private fun startVpn() {
        VpnRuntime.error.value = null
        ContextCompat.startForegroundService(this, Intent(this, AnchorVpnService::class.java))
    }

    private fun stopVpn() {
        startService(Intent(this, AnchorVpnService::class.java).setAction(AnchorVpnService.ACTION_STOP))
    }

    private fun startPractice(host: String) {
        startActivity(
            Intent(this, InterventionActivity::class.java)
                .putExtra(InterventionActivity.EXTRA_HOST, host)
                .putExtra(InterventionActivity.EXTRA_PRACTICE, true),
        )
    }

    companion object {
        const val EXTRA_CONFIRM_PROTECTION_OFF = "com.developer.anchor.CONFIRM_PROTECTION_OFF"
        private const val STATE_CONFIRM_PROTECTION_OFF = "confirm_protection_off"
        private const val ROUTE_HOME = "home"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_SITES = "sites"
    }
}
