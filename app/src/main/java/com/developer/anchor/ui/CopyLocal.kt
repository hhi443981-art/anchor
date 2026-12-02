package com.developer.anchor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.domain.UiText

val LocalUiText = staticCompositionLocalOf { UiText(AppLanguage.English) }

@Composable
fun uiText(): UiText = LocalUiText.current

@Composable
fun AnchorCopy(language: AppLanguage, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalUiText provides UiText(language), content = content)
}
