package com.jimmyyung.anchor

import android.app.Application
import com.jimmyyung.anchor.data.AnchorStore
import com.jimmyyung.anchor.vpn.AnchorNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AnchorApp : Application() {
    lateinit var store: AnchorStore
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        store = AnchorStore(this)
        AnchorNotifications.ensure(this)
        scope.launch {
            store.settings.collect { settings ->
                store.mirrorProtectionIfAbsent(settings.protectionEnabled)
            }
        }
    }
}
