package com.developer.anchor.locale

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.developer.anchor.domain.AppLanguage
import java.util.Locale

object AppLocale {
    private const val PREFS = "anchor_language"
    private const val KEY = "language_tag"

    fun peek(context: Context): String? {
        val tag = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return tag?.takeIf { AppLanguage.fromTag(it) != null }
    }

    fun persist(context: Context, tag: String) {
        val language = AppLanguage.fromTag(tag) ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, language.tag)
            .commit()
    }

    fun resolve(context: Context, storedTag: String?): AppLanguage {
        val locale = Resources.getSystem().configuration.locales[0]
        return AppLanguage.resolve(
            storedTag = storedTag,
            language = locale.language,
            script = locale.script,
            country = locale.country,
        )
    }

    fun wrap(base: Context): Context {
        val language = AppLanguage.fromTag(peek(base)) ?: return base
        return withLocale(base, language.toLocale())
    }

    fun apply(context: Context, language: AppLanguage, explicit: Boolean) {
        val locale = language.toLocale()
        Locale.setDefault(locale)
        updateResources(context.applicationContext, locale)
        if (context.applicationContext !== context) updateResources(context, locale)
        if (!explicit || Build.VERSION.SDK_INT < 33) return
        try {
            val manager = context.getSystemService(android.app.LocaleManager::class.java) ?: return
            val current = manager.applicationLocales
            if (matches(current, language)) return
            manager.applicationLocales = LocaleList.forLanguageTags(language.tag)
        } catch (_: Exception) {
            // The saved choice still drives the words inside Anchor.
        }
    }

    private fun matches(current: LocaleList, language: AppLanguage): Boolean {
        if (current.isEmpty) return false
        val locale = current[0] ?: return false
        return AppLanguage.fromLocale(locale.language, locale.script, locale.country) == language &&
            locale.language.equals(language.toLocale().language, ignoreCase = true)
    }

    private fun withLocale(base: Context, locale: Locale): Context {
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    @Suppress("DEPRECATION")
    private fun updateResources(context: Context, locale: Locale) {
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }
}

fun AppLanguage.toLocale(): Locale = when (this) {
    AppLanguage.English -> Locale.forLanguageTag("en")
    AppLanguage.TraditionalChinese -> Locale.forLanguageTag("zh-Hant")
}
