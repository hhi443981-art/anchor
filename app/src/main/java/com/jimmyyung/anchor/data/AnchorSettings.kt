package com.jimmyyung.anchor.data

data class AnchorSettings(
    val onboardingComplete: Boolean = false,
    val goalName: String = "",
    val goalStartEpochDay: Long = 0L,
    val seenEpochDay: Long = 0L,
    val puzzleEnabled: Boolean = true,
    val protectionEnabled: Boolean = false,
    val sites: List<String> = emptyList(),
    val pauses: Int = 0,
    val letPass: Int = 0,
)

sealed class SiteEditResult {
    data object Saved : SiteEditResult()
    data object Duplicate : SiteEditResult()
    data class Invalid(val reason: String) : SiteEditResult()
}
