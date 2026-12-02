package com.jimmyyung.anchor

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jimmyyung.anchor.ui.DeviceStatus
import com.jimmyyung.anchor.ui.MainViewModel
import com.jimmyyung.anchor.ui.MainViewModelFactory
import com.jimmyyung.anchor.ui.home.HomeScreen
import com.jimmyyung.anchor.ui.onboarding.OnboardingScreen
import com.jimmyyung.anchor.ui.openAccessibilitySettings
import com.jimmyyung.anchor.ui.openAppDetails
import com.jimmyyung.anchor.ui.openFullScreenIntentSettings
import com.jimmyyung.anchor.ui.openOverlaySettings
import com.jimmyyung.anchor.ui.openPrivateDnsSettings
import com.jimmyyung.anchor.ui.readDeviceStatus
import com.jimmyyung.anchor.ui.settings.SettingsScreen
import com.jimmyyung.anchor.ui.sites.SitesScreen
import com.jimmyyung.anchor.ui.theme.AnchorTheme
import com.jimmyyung.anchor.vpn.AnchorVpnService
import com.jimmyyung.anchor.vpn.VpnRuntime
import com.jimmyyung.anchor.vpn.shouldRestoreProtection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = (application as AnchorApp).store
        setContent {
            AnchorTheme {
                val viewModel: MainViewModel = viewModel(factory = MainViewModelFactory(store))
                AnchorRoot(viewModel)
            }
        }
    }

    @Composable
    private fun AnchorRoot(viewModel: MainViewModel) {
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val vpnRunning by VpnRuntime.running.collectAsStateWithLifecycle()
        val vpnError by VpnRuntime.error.collectAsStateWithLifecycle()
        var route by rememberSaveable { mutableStateOf(ROUTE_HOME) }
        var sitesReturn by rememberSaveable { mutableStateOf(ROUTE_HOME) }
        var resumeTick by rememberSaveable { mutableIntStateOf(0) }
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
            com.jimmyyung.anchor.ui.AnchorScreen {
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
                androidx.compose.material3.Text("Anchor", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
            }
            return
        }

        if (!current.onboardingComplete) {
            OnboardingScreen(onBegin = viewModel::begin)
            return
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
                onStartProtection = {
                    val prepare = VpnService.prepare(this)
                    if (prepare != null) vpnConsent.launch(prepare) else startVpn()
                },
                onStopProtection = { stopVpn() },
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
        private const val ROUTE_HOME = "home"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_SITES = "sites"
    }
}
