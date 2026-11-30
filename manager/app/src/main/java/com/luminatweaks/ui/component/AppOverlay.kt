package com.luminatweaks.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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

@OptIn(ExperimentalSharedTransitionApi::class)
fun luminaDialogBoundsTransform(expanding: Boolean): BoundsTransform = BoundsTransform { _, _ ->
    if (expanding) {
        spring(
            dampingRatio = 0.84f,
            stiffness = 260f,
            visibilityThreshold = Rect.VisibilityThreshold
        )
    } else {
        spring(
            dampingRatio = 0.90f,
            stiffness = 320f,
            visibilityThreshold = Rect.VisibilityThreshold
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedBoundsAnchor(
    visible: Boolean,
    sharedKey: String,
    shape: Shape,
    containerColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    val sharedScope = LocalAppSharedTransitionScope.current
    AnimatedVisibility(
        visible = visible,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
        modifier = modifier
    ) {
        val sharedMod = if (sharedScope != null) {
            with(sharedScope) {
                Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = sharedKey),
                    animatedVisibilityScope = this@AnimatedVisibility,
                    boundsTransform = luminaDialogBoundsTransform(expanding = !visible),
                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis = 180,
                            delayMillis = 50,
                            easing = FastOutSlowInEasing
                        )
                    ),
                    exit = fadeOut(
                        animationSpec = tween(
                            durationMillis = 160,
                            easing = FastOutSlowInEasing
                        )
                    ),
                    zIndexInOverlay = 2f,
                    clipInOverlayDuringTransition = OverlayClip(shape)
                )
            }
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(sharedMod)
                .clip(shape)
                .background(containerColor)
        )
    }
}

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
