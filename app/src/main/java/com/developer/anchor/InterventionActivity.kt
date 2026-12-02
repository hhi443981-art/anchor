package com.developer.anchor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.developer.anchor.browser.BrowserBridge
import com.developer.anchor.locale.AppLocale
import com.developer.anchor.ui.AnchorCopy
import com.developer.anchor.ui.AnchorScreen
import com.developer.anchor.ui.intervention.InterventionScreen
import com.developer.anchor.ui.theme.AnchorTheme
import com.developer.anchor.vpn.AnchorNotifications
import com.developer.anchor.vpn.InterventionSignals
import kotlinx.coroutines.launch

class InterventionActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private var sessionId by mutableIntStateOf(0)
    private var host by mutableStateOf("")
    private var practice by mutableStateOf(false)
    private var recordedYes: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sessionId = savedInstanceState?.getInt(STATE_SESSION) ?: 0
        host = intent.getStringExtra(EXTRA_HOST).orEmpty()
        practice = intent.getBooleanExtra(EXTRA_PRACTICE, false)
        recordedYes = savedInstanceState?.getBoolean(STATE_YES) ?: false
        if (!practice && savedInstanceState == null) {
            lifecycleScope.launch { (application as AnchorApp).store.incrementPauses() }
        }
        lifecycleScope.launch { (application as AnchorApp).store.noteCalendarDay() }
        val store = (application as AnchorApp).store
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle(initialValue = null)
            val stored = if (settings != null) settings?.languageTag else AppLocale.peek(this@InterventionActivity)
            val language = AppLocale.resolve(this@InterventionActivity, stored)
            AnchorTheme {
                AnchorCopy(language) {
                val current = settings
                val session = sessionId
                val sessionHost = host
                val sessionPractice = practice
                if (current == null || !current.onboardingComplete) {
                    AnchorScreen { }
                } else {
                    key(session) {
                        InterventionScreen(
                            settings = current,
                            practice = sessionPractice,
                            host = sessionHost,
                            onClose = { finishPause() },
                            onBackToAnchor = {
                                startActivity(
                                    Intent(this, MainActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                                )
                                finishPause()
                            },
                            onLetPass = { recordYes() },
                        )
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sessionId += 1
        host = intent.getStringExtra(EXTRA_HOST).orEmpty()
        practice = intent.getBooleanExtra(EXTRA_PRACTICE, false)
        recordedYes = false
        if (!practice) {
            lifecycleScope.launch { (application as AnchorApp).store.incrementPauses() }
        }
        lifecycleScope.launch { (application as AnchorApp).store.noteCalendarDay() }
    }

    override fun onStart() {
        super.onStart()
        if (!practice) {
            InterventionSignals.gate.markVisible()
            AnchorNotifications.cancelIntervention(this)
        }
    }

    override fun onStop() {
        if (!practice) InterventionSignals.gate.onHidden()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_YES, recordedYes)
        outState.putInt(STATE_SESSION, sessionId)
        super.onSaveInstanceState(outState)
    }

    private fun recordYes() {
        if (practice || recordedYes) return
        recordedYes = true
        lifecycleScope.launch { (application as AnchorApp).store.incrementLetPass() }
    }

    private fun finishPause() {
        val leave = !practice
        finish()
        if (leave) {
            Handler(Looper.getMainLooper()).post {
                BrowserBridge.leaveListedPage()
            }
        }
    }

    companion object {
        const val EXTRA_HOST = "host"
        const val EXTRA_PRACTICE = "practice"
        private const val STATE_YES = "recorded_yes"
        private const val STATE_SESSION = "session"
    }
}
