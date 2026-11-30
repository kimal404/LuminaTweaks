package com.luminatweaks.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState

val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalAppSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

class AppOverlayRegistry {
    val entries = mutableStateMapOf<String, @Composable () -> Unit>()
}

val LocalAppOverlayRegistry = compositionLocalOf<AppOverlayRegistry?> { null }

@Composable
fun AppOverlayHost(
    registry: AppOverlayRegistry,
    modifier: Modifier = Modifier
) {
    if (registry.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        registry.entries.values.forEach { entryContent ->
            entryContent()
        }
    }
}

@Composable
fun RootAppDialog(
    key: String,
    content: @Composable () -> Unit
) {
    val registry = LocalAppOverlayRegistry.current
    if (registry != null) {
        val currentContent = rememberUpdatedState(content)
        DisposableEffect(registry, key) {
            registry.entries[key] = { currentContent.value() }
            onDispose {
                registry.entries.remove(key)
            }
        }
    } else {
        content()
    }
}

@Composable
fun AppWindowOverlay(
    visible: Boolean,
    key: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val registry = LocalAppOverlayRegistry.current
    if (registry != null) {
        if (visible) {
            BackHandler(enabled = true, onBack = onDismiss)
            SideEffect {
                registry.entries[key] = content
            }
            DisposableEffect(registry, key) {
                onDispose {
                    registry.entries.remove(key)
                }
            }
        } else {
            DisposableEffect(registry, key) {
                registry.entries.remove(key)
                onDispose { }
            }
        }
    } else if (visible) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            content()
        }
    }
}
