package com.developer.anchor

import android.app.Application
import android.content.Context
import com.developer.anchor.data.AnchorStore
import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.locale.AppLocale
import com.developer.anchor.vpn.AnchorNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AnchorApp : Application() {
    lateinit var store: AnchorStore
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        store = AnchorStore(this)
        AppLocale.peek(this)?.let { tag ->
            AppLanguage.fromTag(tag)?.let { language ->
                AppLocale.apply(this, language, explicit = true)
            }
        }
        AnchorNotifications.ensure(this)
        scope.launch {
            store.settings.collect { settings ->
                store.mirrorProtectionIfAbsent(settings.protectionEnabled)
                val saved = settings.languageTag
                if (saved.isNotEmpty() && AppLocale.peek(this@AnchorApp) != saved) {
                    AppLanguage.fromTag(saved)?.let { language ->
                        AppLocale.persist(this@AnchorApp, language.tag)
                        AppLocale.apply(this@AnchorApp, language, explicit = true)
                        AnchorNotifications.ensure(this@AnchorApp, language)
                    }
                }
            }
        }
    }
}
