package com.developer.anchor.vpn

import com.developer.anchor.domain.InterventionGate
import kotlinx.coroutines.flow.MutableStateFlow

object VpnRuntime {
    val running = MutableStateFlow(false)
    val starting = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    /** One automatic restore per process, so opening Anchor does not undo an off switch. */
    @Volatile var restoreAttempted: Boolean = false
}

object InterventionSignals {
    val gate = InterventionGate(nowMs = { android.os.SystemClock.elapsedRealtime() })
}
