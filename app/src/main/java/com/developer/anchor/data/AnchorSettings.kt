package com.developer.anchor.data

import com.developer.anchor.domain.HostReject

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
    /** Empty until the user chooses. Then "en" or "zh-Hant". */
    val languageTag: String = "",
)

sealed class SiteEditResult {
    data object Saved : SiteEditResult()
    data object Duplicate : SiteEditResult()
    data class Invalid(val reason: HostReject) : SiteEditResult()
}
