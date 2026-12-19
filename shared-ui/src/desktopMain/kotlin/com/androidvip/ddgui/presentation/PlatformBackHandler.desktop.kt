package com.androidvip.ddgui.presentation

import androidx.compose.runtime.Composable

@Composable
internal actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    // Desktop navigation uses toolbar actions, keyboard shortcuts, and window close handling.
}
