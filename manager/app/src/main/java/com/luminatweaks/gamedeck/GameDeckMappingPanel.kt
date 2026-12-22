package com.luminatweaks.gamedeck

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.luminatweaks.ui.component.pressScale
import java.util.UUID

/** Callbacks the Mapping & Macro subpage needs from the service. */
class MappingActions(
    val onConfigChange: (MappingConfig) -> Unit,
    val onEditLayout: () -> Unit,
    val onRecord: () -> Unit,
    val onPlayMacro: (String) -> Unit
) {
    companion object {
        val None = MappingActions({}, {}, {}, {})
    }
}

private fun mapPanelTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeckMappingPanel(
    config: MappingConfig,
    rootReady: Boolean,
    errorNotice: String?,
    cornerRadiusDp: Int,
    compact: Boolean,
    actions: MappingActions,
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val radius = cornerRadiusDp.coerceIn(16, 24).dp
    val innerRadius = 6.dp
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 6.dp else 8.dp
    val backSrc = remember { MutableInteractionSource() }
    val recSrc = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Expressive header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = deckLabel("Kembali", "Back"),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = deckLabel("Mapping & Makro", "Mapping & Macro"),
                    style = mapPanelTxt(14.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${config.buttons.size} ${deckLabel("tombol", "buttons")} · ${config.macros.size} ${deckLabel("makro", "macros")}",
                    style = mapPanelTxt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (config.enabled) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer
                ) {
                    Text(
                        text = "ON",
                        style = mapPanelTxt(10.sp, FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        val bannerText = errorNotice ?: if (!rootReady) {
            deckLabel(
                "Root helper belum tersambung. Pastikan akses root aktif.",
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
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bannerText,
                        style = mapPanelTxt(11.sp, FontWeight.Medium),
                        color = scheme.onErrorContainer
                    )
                }
            }
        }

        // Hero passive record card
        Surface(
            shape = RoundedCornerShape(radius),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .then(pressScale(recSrc, 0.97f))
                .clickable(interactionSource = recSrc, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onRecord()
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(scheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = scheme.onError,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = deckLabel("Rekam Aksi Game", "Record Game Action"),
                        style = mapPanelTxt(13.sp, FontWeight.Bold),
                        color = scheme.onPrimaryContainer
                    )
                    Text(
                        text = deckLabel(
                            "Main seperti biasa, lalu simpan jadi tombol mapping",
                            "Play normally, then save as a mapping button"
                        ),
                        style = mapPanelTxt(10.5.sp, FontWeight.Medium),
                        color = scheme.onPrimaryContainer.copy(alpha = 0.82f)
                    )
                }
            }
        }

        // Master toggle + quick action pair
        val toggleBg by animateColorAsState(
            targetValue = if (config.enabled) scheme.secondaryContainer else scheme.surfaceContainerHigh,
            animationSpec = motion.fastEffectsSpec(),
            label = "mapMasterBg"
        )
        val toggleFg by animateColorAsState(
            targetValue = if (config.enabled) scheme.onSecondaryContainer else scheme.onSurface,
            animationSpec = motion.fastEffectsSpec(),
            label = "mapMasterFg"
        )
        Surface(
            shape = RoundedCornerShape(radius),
            color = toggleBg,
            contentColor = toggleFg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = deckLabel("Tampilkan Tombol Mapping", "Show Mapping Buttons"),
                        style = mapPanelTxt(12.5.sp, FontWeight.Bold),
                        color = toggleFg
                    )
                    Text(
                        text = if (config.enabled) {
                            deckLabel("Overlay tombol aktif di layar", "Floating buttons active on screen")
                        } else {
                            deckLabel("Mati", "Off")
                        },
                        style = mapPanelTxt(10.5.sp, FontWeight.Medium),
                        color = toggleFg.copy(alpha = 0.78f)
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onConfigChange(config.copy(enabled = it))
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            MappingCompactActionTile(
                icon = Icons.Rounded.OpenWith,
                label = deckLabel("Atur Posisi", "Edit Layout"),
                enabled = config.buttons.isNotEmpty(),
                shape = RoundedCornerShape(radius),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onEditLayout()
                },
                modifier = Modifier.weight(1f)
            )
            MappingCompactActionTile(
                icon = Icons.Rounded.Add,
                label = deckLabel("Tambah Tombol", "Add Button"),
                enabled = config.buttons.size < MAX_BUTTONS,
                shape = RoundedCornerShape(radius),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (config.buttons.size < MAX_BUTTONS) {
                        actions.onConfigChange(
                            config.copy(buttons = config.buttons + newMapButton(config.buttons.size))
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Recorded Macros section
        Text(
            text = deckLabel("Rekaman Makro", "Recorded Macros"),
            style = mapPanelTxt(11.5.sp, FontWeight.Bold),
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
        )
        if (config.macros.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(radius),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = deckLabel(
                        "Belum ada rekaman. Tekan Rekam Aksi Game, lakukan aksi di dalam game, lalu tekan tombol ceklis di pil mengambang.",
                        "No recordings yet. Tap Record Game Action, play normally in-game, then tap check on the floating pill."
                    ),
                    style = mapPanelTxt(11.sp, FontWeight.Medium),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                config.macros.forEachIndexed { idx, macro ->
                    val itemShape = groupedCardShape(idx, config.macros.size, radius, innerRadius)
                    val tapCount = macro.steps.count { it.action == StepAction.DOWN }
                    val totalMs = macro.steps.sumOf { it.delayMs }
                    val secStr = "%.1f".format(totalMs / 1000f)
                    val boundCount = config.buttons.count { it.mode == ButtonMode.MACRO && it.macroId == macro.id }
                    MacroRowCard(
                        macro = macro,
                        subtitle = "$tapCount ${deckLabel("aksi", "acts")} · ${secStr}s" +
                            if (boundCount > 0) " · ${deckLabel("Terpasang", "Mapped")}" else "",
                        shape = itemShape,
                        canAddButton = config.buttons.size < MAX_BUTTONS,
                        onPlay = { actions.onPlayMacro(macro.id) },
                        onToggleRepeat = {
                            actions.onConfigChange(
                                config.copy(macros = config.macros.map {
                                    if (it.id == macro.id) it.copy(repeat = !it.repeat) else it
                                })
                            )
                        },
                        onBindNewButton = {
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

        // Virtual Buttons section
        if (config.buttons.isNotEmpty()) {
            Text(
                text = deckLabel("Tombol Mapping", "Mapping Buttons"),
                style = mapPanelTxt(11.5.sp, FontWeight.Bold),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                config.buttons.forEachIndexed { index, button ->
                    MappingButtonCard(
                        index = index,
                        button = button,
                        macros = config.macros,
                        radius = radius,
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

private fun groupedCardShape(index: Int, total: Int, outer: Dp, inner: Dp): Shape = when {
    total <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
    index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    else -> RoundedCornerShape(inner)
}

@Composable
private fun MappingCompactActionTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = shape,
        color = if (enabled) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
        contentColor = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
            .height(46.dp)
            .then(pressScale(src, 0.96f, enabled))
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = mapPanelTxt(12.sp, FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MacroRowCard(
    macro: Macro,
    subtitle: String,
    shape: Shape,
    canAddButton: Boolean,
    onPlay: () -> Unit,
    onToggleRepeat: () -> Unit,
    onBindNewButton: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    Surface(
        shape = shape,
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = macro.name,
                    style = mapPanelTxt(12.5.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = mapPanelTxt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SmallRoundIconAction(
                icon = Icons.Rounded.PlayArrow,
                bg = scheme.primaryContainer,
                fg = scheme.onPrimaryContainer,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlay()
                }
            )
            SmallRoundIconAction(
                icon = Icons.Rounded.Repeat,
                bg = if (macro.repeat) scheme.tertiaryContainer else scheme.surfaceContainerHighest,
                fg = if (macro.repeat) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRepeat()
                }
            )
            if (canAddButton) {
                SmallRoundIconAction(
                    icon = Icons.Rounded.AddCircleOutline,
                    bg = scheme.secondaryContainer,
                    fg = scheme.onSecondaryContainer,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBindNewButton()
                    }
                )
            }
            SmallRoundIconAction(
                icon = Icons.Rounded.DeleteOutline,
                bg = scheme.surfaceContainerHighest,
                fg = scheme.error,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun SmallRoundIconAction(
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(30.dp)
            .then(pressScale(src, 0.88f))
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingButtonCard(
    index: Int,
    button: MapButton,
    macros: List<Macro>,
    radius: Dp,
    onChange: (MapButton) -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val modeIcon = when (button.mode) {
        ButtonMode.TAP -> Icons.Rounded.TouchApp
        ButtonMode.TURBO -> Icons.Rounded.Bolt
        ButtonMode.MACRO -> Icons.Rounded.PlayArrow
    }

    Surface(
        shape = RoundedCornerShape(radius),
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        style = mapPanelTxt(12.sp, FontWeight.Bold, tnum = true),
                        color = scheme.onPrimary
                    )
                }
                Icon(
                    imageVector = modeIcon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${deckLabel("Tombol", "Button")} ${index + 1}",
                    style = mapPanelTxt(12.5.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SmallRoundIconAction(
                    icon = Icons.Rounded.DeleteOutline,
                    bg = scheme.surfaceContainerHighest,
                    fg = scheme.error,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDelete()
                    }
                )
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
                        text = deckLabel("Rekam aksi dulu untuk memilih makro.", "Record an action first to assign a macro."),
                        style = mapPanelTxt(10.5.sp, FontWeight.Medium),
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = deckLabel("Ukuran", "Size"),
                    style = mapPanelTxt(11.sp, FontWeight.Medium),
                    color = scheme.onSurfaceVariant
                )
                Slider(
                    value = button.size,
                    onValueChange = { onChange(button.copy(size = it)) },
                    valueRange = 0.2f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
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
                    containerColor = scheme.surfaceContainerHighest,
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
                    style = mapPanelTxt(11.sp, if (checked) FontWeight.Bold else FontWeight.SemiBold),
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
    val offset = (count % 4) * 0.12f
    return MapButton(
        id = UUID.randomUUID().toString(),
        x = 0.86f,
        y = (0.26f + offset).coerceAtMost(0.88f),
        size = 0.45f,
        targetX = 0.68f,
        targetY = (0.26f + offset).coerceAtMost(0.88f),
        mode = mode,
        macroId = macroId
    )
}
