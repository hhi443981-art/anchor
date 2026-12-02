package com.developer.anchor.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.domain.DayRecord
import com.developer.anchor.domain.DayTouch
import com.developer.anchor.domain.HostParse
import com.developer.anchor.domain.applyDayTouch
import com.developer.anchor.domain.decodeSites
import com.developer.anchor.domain.encodeSites
import com.developer.anchor.domain.normalizeHost
import com.developer.anchor.locale.AppLocale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.anchorDataStore by preferencesDataStore(
    name = "anchor",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class AnchorStore(private val context: Context) {
    private val bootPrefs = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)

    val settings: Flow<AnchorSettings> = context.anchorDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it.toSettings() }

    suspend fun completeOnboarding(goalName: String) {
        val name = goalName.trim().take(MAX_GOAL)
        if (name.isEmpty()) return
        val today = LocalDate.now().toEpochDay()
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.goal] = name
            prefs[Keys.start] = today
            prefs[Keys.seen] = today
            prefs[Keys.onboarding] = true
        }
    }

    suspend fun setGoalName(goalName: String) {
        val name = goalName.trim().take(MAX_GOAL)
        if (name.isEmpty()) return
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.goal] = name
        }
    }

    suspend fun beginAgain() {
        context.anchorDataStore.edit { prefs ->
            val today = LocalDate.now().toEpochDay()
            val next = applyDayTouch(prefs.toDayRecord(), today, DayTouch.ConfirmReset)
            prefs[Keys.start] = next.startEpochDay
            prefs[Keys.seen] = next.seenEpochDay
        }
    }

    /**
     * The user confirmed turning protection off. Today becomes day 1, the same
     * reset as [beginAgain], and the filter is marked off so it does not return
     * after a reboot. Cancelling never calls this.
     */
    suspend fun confirmProtectionOff(today: Long = LocalDate.now().toEpochDay()) {
        bootPrefs.edit().putBoolean(BOOT_PROTECTION, false).commit()
        context.anchorDataStore.edit { prefs ->
            val next = applyDayTouch(prefs.toDayRecord(), today, DayTouch.ConfirmReset)
            prefs[Keys.start] = next.startEpochDay
            prefs[Keys.seen] = next.seenEpochDay
            prefs[Keys.protection] = false
        }
    }

    /**
     * Records today when it is the start day or a later one.
     * A clock set backward does not move the start date and does not erase a day
     * that was already counted. Yes, No, and protection do not call this.
     */
    suspend fun noteCalendarDay(today: Long = LocalDate.now().toEpochDay()) {
        context.anchorDataStore.edit { prefs ->
            val next = applyDayTouch(prefs.toDayRecord(), today, DayTouch.Observe)
            if (next.seenEpochDay != (prefs[Keys.seen] ?: 0L)) {
                prefs[Keys.seen] = next.seenEpochDay
            }
        }
    }

    suspend fun setPuzzleEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.puzzle] = enabled
        }
    }

    suspend fun setLanguage(tag: String) {
        val language = AppLanguage.fromTag(tag) ?: return
        AppLocale.persist(context, language.tag)
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.language] = language.tag
        }
        AppLocale.apply(context, language, explicit = true)
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        // Synchronous, so a reboot can read it without waiting on DataStore.
        // This does not touch the day count.
        bootPrefs.edit().putBoolean(BOOT_PROTECTION, enabled).commit()
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.protection] = enabled
        }
    }

    /** Null until protection has been turned on or off at least once. */
    fun protectionEnabledForBoot(): Boolean? {
        if (!bootPrefs.contains(BOOT_PROTECTION)) return null
        return bootPrefs.getBoolean(BOOT_PROTECTION, false)
    }

    fun mirrorProtectionIfAbsent(enabled: Boolean) {
        if (bootPrefs.contains(BOOT_PROTECTION)) return
        bootPrefs.edit().putBoolean(BOOT_PROTECTION, enabled).commit()
    }

    suspend fun addSite(raw: String): SiteEditResult {
        val host = when (val parsed = normalizeHost(raw)) {
            is HostParse.Ok -> parsed.host
            is HostParse.Rejected -> return SiteEditResult.Invalid(parsed.reason)
        }
        var result: SiteEditResult = SiteEditResult.Saved
        context.anchorDataStore.edit { prefs ->
            val sites = decodeSites(prefs[Keys.sites].orEmpty())
            if (sites.any { it.equals(host, ignoreCase = true) }) {
                result = SiteEditResult.Duplicate
                return@edit
            }
            prefs[Keys.sites] = encodeSites(sites + host)
            result = SiteEditResult.Saved
        }
        return result
    }

    suspend fun replaceSite(previous: String, raw: String): SiteEditResult {
        val host = when (val parsed = normalizeHost(raw)) {
            is HostParse.Ok -> parsed.host
            is HostParse.Rejected -> return SiteEditResult.Invalid(parsed.reason)
        }
        var result: SiteEditResult = SiteEditResult.Saved
        context.anchorDataStore.edit { prefs ->
            val sites = decodeSites(prefs[Keys.sites].orEmpty())
            val clash = sites.any { existing ->
                existing.equals(host, ignoreCase = true) &&
                    !existing.equals(previous, ignoreCase = true)
            }
            if (clash) {
                result = SiteEditResult.Duplicate
                return@edit
            }
            val updated = sites.map { if (it.equals(previous, ignoreCase = true)) host else it }
            prefs[Keys.sites] = encodeSites(updated.distinct())
            result = SiteEditResult.Saved
        }
        return result
    }

    suspend fun removeSite(host: String) {
        context.anchorDataStore.edit { prefs ->
            val sites = decodeSites(prefs[Keys.sites].orEmpty())
                .filterNot { it.equals(host, ignoreCase = true) }
            prefs[Keys.sites] = encodeSites(sites)
        }
    }

    suspend fun incrementPauses() = increment(Keys.pauses)

    suspend fun incrementLetPass() = increment(Keys.letPass)

    private suspend fun increment(key: Preferences.Key<Int>) {
        context.anchorDataStore.edit { prefs ->
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    private fun Preferences.toSettings(): AnchorSettings {
        return AnchorSettings(
            onboardingComplete = this[Keys.onboarding] ?: false,
            goalName = this[Keys.goal].orEmpty(),
            goalStartEpochDay = this[Keys.start] ?: 0L,
            seenEpochDay = this[Keys.seen] ?: 0L,
            puzzleEnabled = this[Keys.puzzle] ?: true,
            protectionEnabled = this[Keys.protection] ?: false,
            sites = decodeSites(this[Keys.sites].orEmpty()),
            pauses = this[Keys.pauses] ?: 0,
            letPass = this[Keys.letPass] ?: 0,
            languageTag = this[Keys.language].orEmpty(),
        )
    }

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_complete")
        val goal = stringPreferencesKey("goal_name")
        val start = longPreferencesKey("goal_start_epoch_day")
        val seen = longPreferencesKey("goal_seen_epoch_day")
        val puzzle = booleanPreferencesKey("puzzle_enabled")
        val protection = booleanPreferencesKey("protection_enabled")
        val sites = stringPreferencesKey("sites")
        val pauses = intPreferencesKey("pauses")
        val letPass = intPreferencesKey("let_pass")
        val language = stringPreferencesKey("language_tag")
    }

    private fun Preferences.toDayRecord(): DayRecord {
        return DayRecord(
            startEpochDay = this[Keys.start] ?: 0L,
            seenEpochDay = this[Keys.seen] ?: 0L,
        )
    }

    companion object {
        const val MAX_GOAL = 80
        const val BOOT_PREFS = "anchor_boot"
        const val BOOT_PROTECTION = "protection_enabled"
    }
}
