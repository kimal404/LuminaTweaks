package com.luminatweaks.gamedeck

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.ui.component.pressScale
import java.util.UUID
import kotlin.math.roundToInt

/** Callbacks the Mapping & Macro subpage needs from the service. */
class MappingActions(
    val onConfigChange: (MappingConfig) -> Unit,
    val onEditLayout: () -> Unit,
    val onAddTapTrigger: () -> Unit,
    val onRecord: () -> Unit,
    val onPlayMacro: (String) -> Unit
) {
    companion object {
        val None = MappingActions({}, {}, {}, {}, {})
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object MappingPanelShapes {
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private fun mpTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

private fun mpGroupedShape(index: Int, count: Int, outer: Dp): Shape {
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeckMappingPanel(
    config: MappingConfig,
    rootReady: Boolean,
    errorNotice: String?,
    cornerRadiusDp: Int,
    compact: Boolean,
    actions: MappingActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.coerceIn(16, 24).dp
    val backSrc = remember { MutableInteractionSource() }

    val badgeBg by animateColorAsState(
        targetValue = if (config.enabled) scheme.primary else scheme.primaryContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "mpHeroBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (config.enabled) scheme.onPrimary else scheme.onPrimaryContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "mpHeroBadgeFg"
    )
    val morphProgress = remember { Animatable(if (config.enabled) 1f else 0f) }
    LaunchedEffect(config.enabled) {
        morphProgress.animateTo(
            targetValue = if (config.enabled) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec()
        )
    }
    val heroMorph = remember { Morph(MappingPanelShapes.Clover4, MappingPanelShapes.Cookie9) }
    val heroMorphPath = remember { Path() }
    val heroMorphMatrix = remember { Matrix() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Header matching DeckScreenRecordPanel & DeckCrosshairPanel
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .then(pressScale(backSrc, 0.90f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(interactionSource = backSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = deckLabel("Kembali", "Back"),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = deckLabel("Mapping & Makro", "Mapping & Macro"),
                style = mpTxt(13.5.sp, FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Switch(
                checked = config.enabled,
                onCheckedChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onConfigChange(config.copy(enabled = next))
                },
                thumbContent = {
                    Icon(
                        imageVector = if (config.enabled) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (config.enabled) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            val bannerText = errorNotice ?: if (!rootReady) {
                deckLabel(
                    "Root helper belum tersambung. Pastikan izin root aktif.",
                    "Root helper not connected. Make sure root access is granted."
                )
            } else {
                null
            }
            if (bannerText != null) {
                Surface(
                    shape = RoundedCornerShape(radius),
                    color = scheme.errorContainer,
                    contentColor = scheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = scheme.onErrorContainer,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = bannerText,
                            style = mpTxt(10.5.sp, FontWeight.Medium),
                            color = scheme.onErrorContainer
                        )
                    }
                }
            }

            // Expressive M3E Hero Card (matches DeckScreenRecordPanel hero aesthetic)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(radius),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = if (compact) 11.dp else 13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .drawBehind {
                                    if (size.width <= 0f || size.height <= 0f) return@drawBehind
                                    heroMorphPath.rewind()
                                    val outline = heroMorph.toPath(
                                        morphProgress.value.coerceIn(0f, 1f),
                                        heroMorphPath
                                    )
                                    heroMorphMatrix.reset()
                                    heroMorphMatrix.scale(size.width, size.height)
                                    outline.transform(heroMorphMatrix)
                                    drawPath(outline, badgeBg)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesomeMotion,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (config.enabled && config.buttons.isNotEmpty()) {
                                    deckLabel("Overlay Mapping Aktif", "Mapping Overlay Active")
                                } else {
                                    deckLabel("Otomasi & Sentuh", "Touch & Automation")
                                },
                                style = mpTxt(14.5.sp, FontWeight.ExtraBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${config.macros.size} ${deckLabel("makro", "macros")} · " +
                                    "${config.buttons.size} trigger · " +
                                    if (config.lockPositions) {
                                        deckLabel("Posisi dikunci", "Locked")
                                    } else {
                                        deckLabel("Bebas geser", "Draggable")
                                    },
                                style = mpTxt(10.sp, FontWeight.SemiBold, tnum = true),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val recSrc = remember { MutableInteractionSource() }
                    val addSrc = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1.15f)
                                .height(38.dp)
                                .then(pressScale(recSrc, 0.95f))
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .clickable(interactionSource = recSrc, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onRecord()
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = deckLabel("Rekam Makro", "Record Macro"),
                                style = mpTxt(11.5.sp, FontWeight.Bold),
                                color = scheme.onPrimary,
                                maxLines = 1
                            )
                        }

                        val canAdd = config.buttons.size < MAX_BUTTONS
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .then(pressScale(addSrc, 0.95f, canAdd))
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (canAdd) scheme.secondaryContainer
                                    else scheme.surfaceContainerHighest.copy(alpha = 0.5f)
                                )
                                .clickable(interactionSource = addSrc, indication = null, enabled = canAdd) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onAddTapTrigger()
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdsClick,
                                contentDescription = null,
                                tint = if (canAdd) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = deckLabel("Trigger Tap", "Tap Trigger"),
                                style = mpTxt(11.5.sp, FontWeight.Bold),
                                color = if (canAdd) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Expressive Grouped Overlay Controls (2 rows: Target Placement + Lock Positions)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val editEnabled = config.buttons.isNotEmpty()
                val editSrc = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(pressScale(editSrc, 0.98f, editEnabled))
                        .clip(mpGroupedShape(0, 2, radius))
                        .clickable(interactionSource = editSrc, indication = null, enabled = editEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onEditLayout()
                        },
                    shape = mpGroupedShape(0, 2, radius),
                    color = scheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (editEnabled) scheme.secondaryContainer
                                    else scheme.surfaceContainerHigh
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = null,
                                tint = if (editEnabled) scheme.onSecondaryContainer
                                else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = deckLabel("Atur Posisi & Titik Target", "Adjust Triggers & Targets"),
                                style = mpTxt(11.5.sp, FontWeight.Bold),
                                color = if (editEnabled) scheme.onSurface
                                else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = deckLabel(
                                    "Buka editor garis target di atas layar game",
                                    "Open visual target editor over the game"
                                ),
                                style = mpTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant.copy(alpha = if (editEnabled) 1f else 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = if (editEnabled) 0.7f else 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = mpGroupedShape(1, 2, radius),
                    color = scheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = deckLabel("Kunci Posisi Trigger", "Lock Trigger Positions"),
                                style = mpTxt(11.5.sp, FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = if (config.lockPositions) {
                                    deckLabel("Trigger tidak bergeser saat ditekan cepat", "Triggers stay fixed during combat")
                                } else {
                                    deckLabel("Trigger bisa langsung digeser di layar game", "Drag triggers directly on screen")
                                },
                                style = mpTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = config.lockPositions,
                            onCheckedChange = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onConfigChange(config.copy(lockPositions = next))
                            },
                            thumbContent = {
                                Icon(
                                    imageVector = if (config.lockPositions) Icons.Filled.Check else Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = if (config.lockPositions) scheme.primary else scheme.surfaceContainerHighest,
                                    modifier = Modifier.size(SwitchDefaults.IconSize)
                                )
                            }
                        )
                    }
                }
            }

            // Recorded Macros Section
            if (config.macros.isNotEmpty()) {
                Text(
                    text = deckLabel("Daftar Makro", "Saved Macros"),
                    style = mpTxt(11.sp, FontWeight.Bold),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    config.macros.forEachIndexed { idx, macro ->
                        val shape = mpGroupedShape(idx, config.macros.size, radius)
                        val acts = macro.steps.count { it.action == StepAction.DOWN }
                        val durationSec = "%.1f".format(macro.steps.sumOf { it.delayMs } / 1000f)
                        val boundIndex = config.buttons.indexOfFirst {
                            it.mode == ButtonMode.MACRO && it.macroId == macro.id
                        }
                        val boundCode = if (boundIndex >= 0) "M${boundIndex + 1}" else null
                        MacroGroupedCard(
                            macro = macro,
                            statsText = "$acts ${deckLabel("aksi", "acts")} · ${durationSec}s",
                            boundCode = boundCode,
                            canBindNew = boundCode == null && config.buttons.size < MAX_BUTTONS,
                            shape = shape,
                            onPlay = { actions.onPlayMacro(macro.id) },
                            onToggleRepeat = {
                                actions.onConfigChange(
                                    config.copy(macros = config.macros.map {
                                        if (it.id == macro.id) it.copy(repeat = !it.repeat) else it
                                    })
                                )
                            },
                            onToggleTrimIdle = {
                                actions.onConfigChange(
                                    config.copy(macros = config.macros.map {
                                        if (it.id == macro.id) it.copy(trimIdle = !it.trimIdle) else it
                                    })
                                )
                            },
                            onCycleSpeed = {
                                actions.onConfigChange(
                                    config.copy(macros = config.macros.map {
                                        if (it.id == macro.id) it.copy(speed = nextMacroSpeed(it.speed)) else it
                                    })
                                )
                            },
                            onBind = {
                                if (config.buttons.size < MAX_BUTTONS) {
                                    val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id)
                                    actions.onConfigChange(
                                        config.copy(enabled = true, buttons = config.buttons + btn)
                                    )
                                }
                            },
                            onDelete = {
                                actions.onConfigChange(
                                    config.copy(
                                        macros = config.macros.filter { it.id != macro.id },
                                        buttons = config.buttons.map {
                                            if (it.macroId == macro.id) it.copy(macroId = null) else it
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }

            // Trigger Configuration Section
            if (config.buttons.isNotEmpty()) {
                Text(
                    text = deckLabel("Trigger Overlay", "Overlay Triggers"),
                    style = mpTxt(11.sp, FontWeight.Bold),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    config.buttons.forEachIndexed { index, button ->
                        TriggerGroupedCard(
                            index = index,
                            button = button,
                            macros = config.macros,
                            shape = mpGroupedShape(index, config.buttons.size, radius),
                            onChange = { updated ->
                                actions.onConfigChange(
                                    config.copy(buttons = config.buttons.map {
                                        if (it.id == button.id) updated else it
                                    })
                                )
                            },
                            onDelete = {
                                actions.onConfigChange(
                                    config.copy(buttons = config.buttons.filter { it.id != button.id })
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MacroGroupedCard(
    macro: Macro,
    statsText: String,
    boundCode: String?,
    canBindNew: Boolean,
    shape: Shape,
    onPlay: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleTrimIdle: () -> Unit,
    onCycleSpeed: () -> Unit,
    onBind: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val cookieMorph = remember { Morph(MappingPanelShapes.Cookie9, MappingPanelShapes.Cookie9) }
    val cookiePath = remember { Path() }
    val cookieMatrix = remember { Matrix() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .drawBehind {
                            if (size.width <= 0f || size.height <= 0f) return@drawBehind
                            cookiePath.rewind()
                            val p = cookieMorph.toPath(1f, cookiePath)
                            cookieMatrix.reset()
                            cookieMatrix.scale(size.width, size.height)
                            p.transform(cookieMatrix)
                            drawPath(p, scheme.primaryContainer)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = macro.name,
                        style = mpTxt(12.sp, FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statsText,
                        style = mpTxt(10.sp, FontWeight.Medium, tnum = true),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (boundCode != null) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = scheme.secondaryContainer
                    ) {
                        Text(
                            text = boundCode,
                            style = mpTxt(9.5.sp, FontWeight.ExtraBold, tnum = true),
                            color = scheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactLabeledChip(
                    icon = Icons.Rounded.PlayArrow,
                    label = deckLabel("Tes", "Run"),
                    bg = scheme.primaryContainer,
                    fg = scheme.onPrimaryContainer,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlay()
                    },
                    modifier = Modifier.weight(1f)
                )
                CompactLabeledChip(
                    icon = Icons.Rounded.Repeat,
                    label = if (macro.repeat) "Loop" else "1x",
                    bg = if (macro.repeat) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                    fg = if (macro.repeat) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleRepeat()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (canBindNew) {
                    CompactLabeledChip(
                        icon = Icons.Rounded.Add,
                        label = deckLabel("Pasang", "Map"),
                        bg = scheme.secondaryContainer,
                        fg = scheme.onSecondaryContainer,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBind()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                CompactLabeledChip(
                    icon = Icons.Rounded.DeleteOutline,
                    label = deckLabel("Hapus", "Delete"),
                    bg = scheme.surfaceContainerHigh,
                    fg = scheme.error,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDelete()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactLabeledChip(
                    icon = Icons.Rounded.Bolt,
                    label = if (macro.trimIdle) "Turbo" else deckLabel("Asli", "Raw"),
                    bg = if (macro.trimIdle) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                    fg = if (macro.trimIdle) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTrimIdle()
                    },
                    modifier = Modifier.weight(1f)
                )
                CompactLabeledChip(
                    icon = Icons.Rounded.Speed,
                    label = formatMacroSpeed(macro.speed),
                    bg = if (macro.speed > 1f) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    fg = if (macro.speed > 1f) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleSpeed()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompactLabeledChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .height(30.dp)
            .then(pressScale(src, 0.94f))
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = mpTxt(10.5.sp, FontWeight.Bold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TriggerGroupedCard(
    index: Int,
    button: MapButton,
    macros: List<Macro>,
    shape: Shape,
    onChange: (MapButton) -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val codeLabel = triggerCodeLabel(button.mode, index + 1)
    val delSrc = remember { MutableInteractionSource() }
    val sizePct = (button.size * 100f).roundToInt().coerceIn(20, 100)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = codeLabel,
                        style = mpTxt(10.5.sp, FontWeight.ExtraBold, tnum = true),
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = when (button.mode) {
                        ButtonMode.TAP -> deckLabel("Sentuh Titik Target", "Target Tap")
                        ButtonMode.TURBO -> deckLabel("Auto-Tap Cepat (Turbo)", "Rapid Auto-Tap")
                        ButtonMode.MACRO -> {
                            val mName = macros.firstOrNull { it.id == button.macroId }?.name
                            mName ?: deckLabel("Jalankan Makro", "Run Macro")
                        }
                    },
                    style = mpTxt(11.5.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .then(pressScale(delSrc, 0.92f))
                        .clip(RoundedCornerShape(8.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable(interactionSource = delSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDelete()
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = deckLabel("Hapus", "Delete"),
                        tint = scheme.error,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = deckLabel("Hapus", "Delete"),
                        style = mpTxt(10.sp, FontWeight.Bold),
                        color = scheme.error
                    )
                }
            }

            MappingConnectedSelector(
                labels = listOf("Tap", "Turbo", deckLabel("Makro", "Macro")),
                selectedIndex = button.mode.ordinal,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newMode = ButtonMode.entries[idx]
                    val autoMacro = if (newMode == ButtonMode.MACRO && button.macroId == null) {
                        macros.firstOrNull()?.id
                    } else {
                        button.macroId
                    }
                    onChange(button.copy(mode = newMode, macroId = autoMacro))
                }
            )

            if (button.mode == ButtonMode.MACRO) {
                if (macros.isEmpty()) {
                    Text(
                        text = deckLabel(
                            "Belum ada makro. Tekan Rekam Makro di atas terlebih dahulu.",
                            "No macros yet. Tap Record Macro above first."
                        ),
                        style = mpTxt(10.sp, FontWeight.Medium),
                        color = scheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        macros.chunked(3).forEach { rowMacros ->
                            MappingConnectedSelector(
                                labels = rowMacros.map { it.name },
                                selectedIndex = rowMacros.indexOfFirst { it.id == button.macroId },
                                onSelect = { idx ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onChange(button.copy(macroId = rowMacros[idx].id))
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = deckLabel("Ukuran Trigger", "Trigger Size"),
                        style = mpTxt(10.5.sp, FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val next = when {
                                    button.size < 0.4f -> 0.5f
                                    button.size < 0.7f -> 0.8f
                                    else -> 0.3f
                                }
                                onChange(button.copy(size = next))
                            }
                    ) {
                        Text(
                            text = "$sizePct%",
                            style = mpTxt(9.5.sp, FontWeight.Bold, tnum = true),
                            color = scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Slider(
                    value = button.size,
                    onValueChange = { onChange(button.copy(size = it)) },
                    valueRange = 0.2f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingConnectedSelector(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        labels.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            val shapes = when {
                labels.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(index) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = mpTxt(10.5.sp, if (checked) FontWeight.Bold else FontWeight.SemiBold, tnum = true),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal const val MAX_BUTTONS = 8

internal fun newMapButton(
    count: Int,
    mode: ButtonMode = ButtonMode.TAP,
    macroId: String? = null
): MapButton {
    val offset = (count % 4) * 0.11f
    return MapButton(
        id = UUID.randomUUID().toString(),
        x = 0.86f,
        y = (0.28f + offset).coerceAtMost(0.86f),
        size = 0.45f,
        targetX = 0.62f,
        targetY = (0.28f + offset).coerceAtMost(0.86f),
        mode = mode,
        macroId = macroId
    )
}
