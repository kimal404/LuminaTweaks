package com.luminatweaks.ui.theme

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
internal fun rememberLuminaBouncyOverscrollFactory(): OverscrollFactory {
    val density = LocalDensity.current
    val maxOverscrollPx = with(density) { 128.dp.toPx() }
    return remember(maxOverscrollPx) {
        LuminaBouncyOverscrollFactory(maxOverscrollPx = maxOverscrollPx)
    }
}

private data class LuminaBouncyOverscrollFactory(
    val maxOverscrollPx: Float
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect {
        return LuminaBouncyOverscrollEffect(maxOverscrollPx = maxOverscrollPx)
    }
}

private class LuminaBouncyOverscrollEffect(
    private val maxOverscrollPx: Float
) : OverscrollEffect {

    private val visualOffset = mutableStateOf(Offset.Zero)

    @Volatile
    private var animToken = 0

    @Volatile
    private var hitEdgeDuringFling = false

    private val drawNode = object : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() {
            val offset = visualOffset.value
            if (offset.x != 0f || offset.y != 0f) {
                translate(left = offset.x, top = offset.y) {
                    this@draw.drawContent()
                }
            } else {
                drawContent()
            }
        }
    }

    override val node: DelegatableNode = drawNode

    override val isInProgress: Boolean
        get() = abs(visualOffset.value.x) > 2f || abs(visualOffset.value.y) > 2f

    private fun updateOffset(next: Offset) {
        val clampedX = next.x.coerceIn(-maxOverscrollPx, maxOverscrollPx)
        val clampedY = next.y.coerceIn(-maxOverscrollPx, maxOverscrollPx)
        val clean = Offset(
            x = if (abs(clampedX) < 0.1f) 0f else clampedX,
            y = if (abs(clampedY) < 0.1f) 0f else clampedY
        )
        visualOffset.value = clean
        if (drawNode.isAttached) {
            drawNode.invalidateDraw()
        }
    }

    private fun consumeAxisBackToZero(current: Float, delta: Float): Float {
        return when {
            current > 0f && delta < 0f -> maxOf(delta, -current)
            current < 0f && delta > 0f -> minOf(delta, -current)
            else -> 0f
        }
    }

    private fun applyResistance(current: Float, delta: Float): Float {
        if (delta == 0f || maxOverscrollPx <= 0f) return current
        val ratio = (abs(current) / maxOverscrollPx).coerceIn(0f, 1f)
        val resistance = 0.65f * (1f - ratio * 0.85f)
        return (current + delta * resistance).coerceIn(-maxOverscrollPx, maxOverscrollPx)
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset
    ): Offset {
        if (source == NestedScrollSource.UserInput) {
            animToken += 1
        }

        val current = visualOffset.value
        val preConsumed = Offset(
            x = consumeAxisBackToZero(current.x, delta.x),
            y = consumeAxisBackToZero(current.y, delta.y)
        )
        if (preConsumed != Offset.Zero) {
            updateOffset(current + preConsumed)
        }

        val remainingForScroll = delta - preConsumed
        val consumedByScroll = performScroll(remainingForScroll)
        val leftover = remainingForScroll - consumedByScroll

        if (consumedByScroll != Offset.Zero) {
            val latest = visualOffset.value
            val clearedX = if (abs(consumedByScroll.x) > 0.1f) 0f else latest.x
            val clearedY = if (abs(consumedByScroll.y) > 0.1f) 0f else latest.y
            if (clearedX != latest.x || clearedY != latest.y) {
                updateOffset(Offset(clearedX, clearedY))
            }
        }

        if (source == NestedScrollSource.SideEffect) {
            if (abs(leftover.x) > 0.5f || abs(leftover.y) > 0.5f) {
                hitEdgeDuringFling = true
            }
        } else if (source == NestedScrollSource.UserInput && leftover != Offset.Zero) {
            val latest = visualOffset.value
            updateOffset(
                Offset(
                    x = applyResistance(latest.x, leftover.x),
                    y = applyResistance(latest.y, leftover.y)
                )
            )
        }

        return preConsumed + consumedByScroll
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity
    ) {
        val current = visualOffset.value
        val maxVel = maxOverscrollPx * 14f

        val hasOverscrollX = abs(current.x) > 0.5f
        val hasOverscrollY = abs(current.y) > 0.5f

        val flingingInwardX = hasOverscrollX && (current.x * velocity.x < 0f) && abs(velocity.x) > 250f
        val flingingInwardY = hasOverscrollY && (current.y * velocity.y < 0f) && abs(velocity.y) > 250f

        if ((hasOverscrollX || hasOverscrollY) && !flingingInwardX && !flingingInwardY) {
            performFling(Velocity.Zero)
            val initVel = Offset(
                x = (velocity.x * 0.30f).coerceIn(-maxVel, maxVel),
                y = (velocity.y * 0.30f).coerceIn(-maxVel, maxVel)
            )
            animateBackToZero(
                initialVelocity = initVel,
                dampingRatio = 0.62f,
                stiffness = 320f
            )
            return
        }

        hitEdgeDuringFling = false
        val consumed = performFling(velocity)
        val remaining = velocity - consumed

        if (hitEdgeDuringFling && (abs(remaining.x) > 120f || abs(remaining.y) > 120f)) {
            val initVel = Offset(
                x = (remaining.x * 0.55f).coerceIn(-maxVel, maxVel),
                y = (remaining.y * 0.55f).coerceIn(-maxVel, maxVel)
            )
            animateBackToZero(
                initialVelocity = initVel,
                dampingRatio = 0.60f,
                stiffness = 260f
            )
        } else if (abs(visualOffset.value.x) > 0.5f || abs(visualOffset.value.y) > 0.5f) {
            animateBackToZero(
                initialVelocity = Offset.Zero,
                dampingRatio = 0.70f,
                stiffness = 360f
            )
        }
    }

    private suspend fun animateBackToZero(
        initialVelocity: Offset,
        dampingRatio: Float,
        stiffness: Float
    ) {
        val myToken = ++animToken
        val state = AnimationState(
            typeConverter = Offset.VectorConverter,
            initialValue = visualOffset.value,
            initialVelocity = initialVelocity
        )
        try {
            state.animateTo(
                targetValue = Offset.Zero,
                animationSpec = spring(
                    dampingRatio = dampingRatio,
                    stiffness = stiffness
                )
            ) {
                if (myToken != animToken) {
                    cancelAnimation()
                    return@animateTo
                }
                updateOffset(value)
            }
        } finally {
            if (myToken == animToken) {
                updateOffset(Offset.Zero)
            }
        }
    }
}
