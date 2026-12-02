package com.developer.anchor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.developer.anchor.data.AnchorSettings
import com.developer.anchor.data.AnchorStore
import com.developer.anchor.data.SiteEditResult
import com.developer.anchor.domain.AppLanguage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val store: AnchorStore) : ViewModel() {
    val settings = store.settings
        .map<AnchorSettings, AnchorSettings?> { it }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            null,
        )

    fun begin(goalName: String) {
        viewModelScope.launch { store.completeOnboarding(goalName) }
    }

    fun saveGoal(goalName: String) {
        viewModelScope.launch { store.setGoalName(goalName) }
    }

    fun setPuzzle(enabled: Boolean) {
        viewModelScope.launch { store.setPuzzleEnabled(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { store.setLanguage(language.tag) }
    }

    fun beginAgain() {
        viewModelScope.launch { store.beginAgain() }
    }

    fun confirmProtectionOff() {
        viewModelScope.launch { store.confirmProtectionOff() }
    }

    fun noteToday() {
        viewModelScope.launch { store.noteCalendarDay() }
    }

    fun addSite(raw: String, done: (SiteEditResult) -> Unit) {
        viewModelScope.launch { done(store.addSite(raw)) }
    }

    fun replaceSite(previous: String, raw: String, done: (SiteEditResult) -> Unit) {
        viewModelScope.launch { done(store.replaceSite(previous, raw)) }
    }

    fun removeSite(host: String) {
        viewModelScope.launch { store.removeSite(host) }
    }
}

class MainViewModelFactory(private val store: AnchorStore) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(store) as T
    }
}
