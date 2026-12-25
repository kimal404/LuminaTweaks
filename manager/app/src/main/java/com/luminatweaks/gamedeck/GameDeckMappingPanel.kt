@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MappingActions(
    val onConfigChange: (MappingConfig) -> Unit,
    val onEditLayout: () -> Unit,
    val onEditButton: (String) -> Unit = { onEditLayout() },
    val onEditMacro: (String) -> Unit = { onEditLayout() },
    val onAddTapTrigger: () -> Unit,
    val onRecord: () -> Unit,
    val onPlayMacro: (String) -> Unit,
    val onImportPreset: () -> Unit = {},
    val onInputFocusChange: (Boolean) -> Unit = {}
) {
    companion object {
        val None = MappingActions(
            onConfigChange = {},
            onEditLayout = {},
            onAddTapTrigger = {},
            onRecord = {},
            onPlayMacro = {}
        )
    }
}

private sealed interface RenameTarget {
    data class MacroItem(val id: String, val currentName: String) : RenameTarget
    data class TriggerItem(val id: String, val currentName: String, val fallbackTitle: String) : RenameTarget
}

internal val TRIGGER_SLOT_LABELS = listOf("R1", "A", "B", "C", "M1")
internal const val SPEED_STEP_COUNT = 9

private const val DEFAULT_TRIGGER_SIZE = 0.45f
private const val DEFAULT_TRIGGER_OPACITY = 0.85f
private const val DEFAULT_MACRO_SPEED = 1f
private const val MAX_MACRO_NAME_LEN = 40
private const val MAX_TRIGGER_NAME_LEN = 40

private val noFontPadding = PlatformTextStyle(includeFontPadding = false)

private val VideocamOutlinedIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "VideocamOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            moveTo(4f, 20f)
            arcTo(2f, 2f, 0f, false, true, 2f, 18f)
            verticalLineTo(6f)
            arcTo(2f, 2f, 0f, false, true, 4f, 4f)
            horizontalLineTo(16f)
            arcTo(2f, 2f, 0f, false, true, 18f, 6f)
            verticalLineTo(10.5f)
            lineTo(22f, 6.5f)
            verticalLineTo(17.5f)
            lineTo(18f, 13.5f)
            verticalLineTo(18f)
            arcTo(2f, 2f, 0f, false, true, 16f, 20f)
            close()
            moveTo(4f, 18f)
            horizontalLineTo(16f)
            verticalLineTo(6f)
            horizontalLineTo(4f)
            close()
        }
    }.build()
}

private fun mpGroupedShape(index: Int, count: Int, outer: Dp, inner: Dp): Shape =
    deckGroupedShape(index = index, count = count, outer = outer, inner = inner)

internal fun formatSpeed2(speed: Float): String =
    String.format(Locale.US, "%.2fx", speed.coerceIn(1f, 5f))

private fun formatDurationSec(ms: Long): String =
    String.format(Locale.US, "%.1fs", ms / 1000f)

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
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val outerCorner = cornerRadiusDp.coerceIn(12, 28).dp
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val scrollState = rememberScrollState()
    val msgSavedFmt = deckLabel(
        "Tersimpan: Download/LuminaTweaks/%s",
        "Saved: Download/LuminaTweaks/%s"
    )
    val msgSaveErr = deckLabel("Gagal menyimpan preset", "Failed to save preset")
    val existingMacroIds = remember(config.macros) { config.macros.map { it.id }.toSet() }
    val standaloneTriggers = remember(config.buttons, existingMacroIds) {
        config.buttons.mapIndexedNotNull { idx, btn ->
            val boundToMacro = btn.mode == ButtonMode.MACRO && btn.macroId != null && btn.macroId in existingMacroIds
            if (boundToMacro) null else idx to btn
        }
    }
    var expandedItemId by remember {
        mutableStateOf<String?>(
            when {
                config.macros.size == 1 -> "macro:${config.macros.first().id}"
                config.macros.isEmpty() && standaloneTriggers.size == 1 -> "btn:${standaloneTriggers.first().second.id}"
                else -> null
            }
        )
    }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }

    val canAdd = config.buttons.size < MAX_BUTTONS
    val editEnabled = config.buttons.isNotEmpty()
    val addSrc = remember { MutableInteractionSource() }
    val importSrc = remember { MutableInteractionSource() }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            DeckSubpageHeader(
                title = deckLabel("Mapping & Makro", "Mapping & Macro"),
                onBack = {
                    renameTarget = null
                    onBack()
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .deckFadingEdges(scrollState)
                    .verticalScroll(scrollState),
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
                        shape = RoundedCornerShape(outerCorner),
                        color = scheme.errorContainer,
                        contentColor = scheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = scheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    platformStyle = noFontPadding
                                ),
                                color = scheme.onErrorContainer
                            )
                        }
                    }
                }

                UniformActionRow(
                    icon = VideocamOutlinedIcon,
                    badgeContainer = scheme.primaryContainer,
                    badgeContent = scheme.onPrimaryContainer,
                    badgeSize = 40.dp,
                    title = deckLabel("Rekam makro", "Record macro"),
                    subtitle = deckLabel("Siap rekam sentuhan", "Ready for first tap"),
                    shape = RoundedCornerShape(outerCorner),
                    compact = compact,
                    enabled = true,
                    onClick = actions.onRecord
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(scheme.primary)
                        )
                        Text(
                            text = deckLabel("Rekam", "Record"),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = noFontPadding
                            ),
                            color = scheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    UniformActionRow(
                        icon = Icons.Rounded.Add,
                        badgeContainer = scheme.surfaceContainerHigh,
                        badgeContent = if (canAdd) scheme.onSurface else scheme.onSurfaceVariant,
                        badgeSize = 38.dp,
                        title = deckLabel("Trigger tap", "Tap trigger"),
                        subtitle = deckLabel(
                            "${config.buttons.size}/$MAX_BUTTONS slot terpakai",
                            "${config.buttons.size}/$MAX_BUTTONS slots used"
                        ),
                        shape = mpGroupedShape(0, 2, outerCorner, innerCorner),
                        compact = compact,
                        enabled = true,
                        tnumSubtitle = true,
                        onClick = null
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .graphicsLayer { alpha = if (canAdd) 1f else 0.55f }
                                    .then(pressScale(addSrc, 0.94f, canAdd))
                                    .clip(CircleShape)
                                    .background(
                                        if (canAdd) scheme.secondaryContainer else scheme.surfaceContainerHigh
                                    )
                                    .semantics { role = Role.Button }
                                    .clickable(interactionSource = addSrc, indication = null, enabled = canAdd) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onAddTapTrigger()
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ Tap",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = noFontPadding
                                    ),
                                    color = if (canAdd) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .then(pressScale(importSrc, 0.92f))
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHigh)
                                    .semantics { role = Role.Button }
                                    .clickable(interactionSource = importSrc, indication = null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onImportPreset()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = deckLabel("Impor preset", "Import preset"),
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    UniformActionRow(
                        icon = Icons.Rounded.OpenWith,
                        badgeContainer = scheme.surfaceContainerHigh,
                        badgeContent = if (editEnabled) scheme.onSurface else scheme.onSurfaceVariant,
                        badgeSize = 38.dp,
                        title = deckLabel("Atur di layar", "Adjust on screen"),
                        subtitle = if (editEnabled) {
                            deckLabel("Geser tombol & target", "Move triggers & targets")
                        } else {
                            deckLabel("Tambah trigger dulu", "Add a trigger first")
                        },
                        shape = mpGroupedShape(1, 2, outerCorner, innerCorner),
                        compact = compact,
                        enabled = editEnabled,
                        onClick = actions.onEditLayout
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = if (editEnabled) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (config.macros.isEmpty() && standaloneTriggers.isEmpty()) {
                    MappingEmptyState(outerCorner = outerCorner)
                }

                if (config.macros.isNotEmpty()) {
                    MappingGroupHeader(
                        icon = VideocamOutlinedIcon,
                        title = deckLabel("Makro tersimpan", "Saved macros"),
                        countText = "${config.macros.size}"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        config.macros.forEachIndexed { idx, macro ->
                            val boundIndex = config.buttons.indexOfFirst {
                                it.mode == ButtonMode.MACRO && it.macroId == macro.id
                            }
                            val boundButton = boundIndex.takeIf { it >= 0 }?.let { config.buttons[it] }
                            val code = if (boundButton != null) {
                                resolvedTriggerLabel(boundButton, boundIndex + 1)
                            } else {
                                "M${idx + 1}"
                            }
                            val active = boundButton?.enabled == true
                            val canToggleOn = boundButton != null || config.buttons.size < MAX_BUTTONS
                            val modeWord = if (macro.repeat) "Loop" else deckLabel("Sekali", "Once")
                            val turboPart = if (macro.trimIdle) " · Turbo" else ""
                            val subtitle = "${formatDurationSec(estimatedMacroDurationMs(macro))} · ${formatSpeed2(macro.speed)} · $modeWord$turboPart"
                            val itemKey = "macro:${macro.id}"
                            val isExpanded = expandedItemId == itemKey

                            MacroItemCard(
                                macro = macro,
                                boundButton = boundButton,
                                badgeLabel = code,
                                badgeActive = active,
                                subtitle = subtitle,
                                checked = active,
                                switchEnabled = canToggleOn,
                                expanded = isExpanded,
                                canBindNewSlot = config.buttons.size < MAX_BUTTONS,
                                compact = compact,
                                innerCorner = innerCorner,
                                shape = mpGroupedShape(idx, config.macros.size, outerCorner, innerCorner),
                                onToggleExpand = {
                                    expandedItemId = if (isExpanded) null else itemKey
                                },
                                onToggle = { next ->
                                    if (boundButton != null) {
                                        val nextButtons = config.buttons.map {
                                            if (it.id == boundButton.id) it.copy(enabled = next) else it
                                        }
                                        actions.onConfigChange(
                                            config.copy(
                                                enabled = nextButtons.any { it.enabled },
                                                lockPositions = true,
                                                buttons = nextButtons
                                            )
                                        )
                                    } else if (next && config.buttons.size < MAX_BUTTONS) {
                                        val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id)
                                        actions.onConfigChange(
                                            config.copy(
                                                enabled = true,
                                                lockPositions = true,
                                                buttons = config.buttons + btn
                                            )
                                        )
                                    }
                                },
                                onSelectSlot = { slot ->
                                    if (boundButton != null) {
                                        val nextButtons = config.buttons.map {
                                            if (it.id == boundButton.id) it.copy(label = slot) else it
                                        }
                                        actions.onConfigChange(
                                            config.copy(
                                                enabled = nextButtons.any { it.enabled },
                                                lockPositions = true,
                                                buttons = nextButtons
                                            )
                                        )
                                    } else if (config.buttons.size < MAX_BUTTONS) {
                                        val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id)
                                            .copy(label = slot)
                                        actions.onConfigChange(
                                            config.copy(
                                                enabled = true,
                                                lockPositions = true,
                                                buttons = config.buttons + btn
                                            )
                                        )
                                    }
                                },
                                onUpdateMacro = { updated ->
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            macros = config.macros.map {
                                                if (it.id == macro.id) updated else it
                                            }
                                        )
                                    )
                                },
                                onUpdateButton = { updated ->
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            buttons = config.buttons.map {
                                                if (it.id == updated.id) updated else it
                                            }
                                        )
                                    )
                                },
                                onResetQuick = {
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            macros = config.macros.map {
                                                if (it.id == macro.id) {
                                                    it.copy(
                                                        speed = DEFAULT_MACRO_SPEED,
                                                        repeat = false,
                                                        trimIdle = true
                                                    )
                                                } else {
                                                    it
                                                }
                                            },
                                            buttons = if (boundButton != null) {
                                                config.buttons.map {
                                                    if (it.id == boundButton.id) {
                                                        it.copy(
                                                            size = DEFAULT_TRIGGER_SIZE,
                                                            opacity = DEFAULT_TRIGGER_OPACITY
                                                        )
                                                    } else {
                                                        it
                                                    }
                                                }
                                            } else {
                                                config.buttons
                                            }
                                        )
                                    )
                                },
                                onRename = {
                                    renameTarget = RenameTarget.MacroItem(macro.id, macro.name)
                                },
                                onEdit = {
                                    if (boundButton != null) {
                                        actions.onEditButton(boundButton.id)
                                    } else {
                                        actions.onEditMacro(macro.id)
                                    }
                                },
                                onSave = {
                                    PresetFileIO.saveMacroToDownloads(context, macro, boundButton)
                                        .onSuccess { savedName ->
                                            Toast.makeText(
                                                context,
                                                String.format(Locale.US, msgSavedFmt, savedName),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(
                                                context,
                                                err.message ?: msgSaveErr,
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                },
                                onDelete = {
                                    if (expandedItemId == itemKey) expandedItemId = null
                                    if ((renameTarget as? RenameTarget.MacroItem)?.id == macro.id) {
                                        renameTarget = null
                                    }
                                    val nextButtons = config.buttons.filterNot {
                                        it.mode == ButtonMode.MACRO && it.macroId == macro.id
                                    }
                                    actions.onConfigChange(
                                        config.copy(
                                            enabled = nextButtons.any { it.enabled },
                                            lockPositions = true,
                                            macros = config.macros.filter { it.id != macro.id },
                                            buttons = nextButtons
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                if (standaloneTriggers.isNotEmpty()) {
                    MappingGroupHeader(
                        icon = Icons.Rounded.TouchApp,
                        title = deckLabel("Trigger overlay", "Overlay triggers"),
                        countText = "${standaloneTriggers.size}/$MAX_BUTTONS"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        standaloneTriggers.forEachIndexed { listIdx, (btnIdx, button) ->
                            val code = resolvedTriggerLabel(button, btnIdx + 1)
                            val defaultTitle = when (button.mode) {
                                ButtonMode.TAP -> deckLabel("Sentuh target", "Target tap")
                                ButtonMode.TURBO -> "Repeat tap"
                                ButtonMode.MACRO -> deckLabel("Slot makro", "Macro slot")
                            }
                            val title = button.name?.takeIf { it.isNotBlank() } ?: defaultTitle
                            val subtitle = if (button.mode == ButtonMode.TURBO) {
                                "${button.repeatIntervalMs}ms · ${button.repeatHoldMs}ms · ${button.repeatRadiusPct}%"
                            } else {
                                "${triggerChipHeightDp(button.size)}dp · ${(button.opacity * 100f).roundToInt()}%"
                            }
                            val itemKey = "btn:${button.id}"
                            val isExpanded = expandedItemId == itemKey

                            TriggerItemCard(
                                button = button,
                                badgeLabel = code,
                                badgeActive = button.enabled,
                                title = title,
                                subtitle = subtitle,
                                checked = button.enabled,
                                expanded = isExpanded,
                                compact = compact,
                                innerCorner = innerCorner,
                                shape = mpGroupedShape(listIdx, standaloneTriggers.size, outerCorner, innerCorner),
                                onToggleExpand = {
                                    expandedItemId = if (isExpanded) null else itemKey
                                },
                                onToggle = { next ->
                                    val nextButtons = config.buttons.map {
                                        if (it.id == button.id) it.copy(enabled = next) else it
                                    }
                                    actions.onConfigChange(
                                        config.copy(
                                            enabled = nextButtons.any { it.enabled },
                                            lockPositions = true,
                                            buttons = nextButtons
                                        )
                                    )
                                },
                                onUpdateButton = { updated ->
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            buttons = config.buttons.map {
                                                if (it.id == updated.id) updated else it
                                            }
                                        )
                                    )
                                },
                                onResetQuick = {
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            buttons = config.buttons.map {
                                                if (it.id == button.id) {
                                                    it.copy(
                                                        size = DEFAULT_TRIGGER_SIZE,
                                                        opacity = DEFAULT_TRIGGER_OPACITY
                                                    )
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    )
                                },
                                onRename = {
                                    renameTarget = RenameTarget.TriggerItem(
                                        id = button.id,
                                        currentName = button.name.orEmpty(),
                                        fallbackTitle = defaultTitle
                                    )
                                },
                                onEdit = { actions.onEditButton(button.id) },
                                onDelete = {
                                    if (expandedItemId == itemKey) expandedItemId = null
                                    if ((renameTarget as? RenameTarget.TriggerItem)?.id == button.id) {
                                        renameTarget = null
                                    }
                                    val nextButtons = config.buttons.filter { it.id != button.id }
                                    actions.onConfigChange(
                                        config.copy(
                                            enabled = nextButtons.any { it.enabled },
                                            lockPositions = true,
                                            buttons = nextButtons
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = renameTarget != null,
            enter = fadeIn(tween(160, easing = DeckMotion.EmphasizedDecelerate)) +
                scaleIn(initialScale = 0.94f, animationSpec = tween(180, easing = DeckMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(130, easing = DeckMotion.EmphasizedAccelerate)) +
                scaleOut(targetScale = 0.94f, animationSpec = tween(130, easing = DeckMotion.EmphasizedAccelerate)),
            modifier = Modifier.fillMaxSize()
        ) {
            val activeTarget = renameTarget
            if (activeTarget != null) {
                MappingRenameOverlay(
                    target = activeTarget,
                    outerCorner = outerCorner,
                    onFocusActive = actions.onInputFocusChange,
                    onDismiss = { renameTarget = null },
                    onSave = { nextText ->
                        when (activeTarget) {
                            is RenameTarget.MacroItem -> {
                                val cleaned = nextText.trim().take(MAX_MACRO_NAME_LEN)
                                if (cleaned.isNotEmpty()) {
                                    actions.onConfigChange(
                                        config.copy(
                                            lockPositions = true,
                                            macros = config.macros.map {
                                                if (it.id == activeTarget.id) it.copy(name = cleaned) else it
                                            }
                                        )
                                    )
                                }
                            }
                            is RenameTarget.TriggerItem -> {
                                val cleaned = nextText.trim().take(MAX_TRIGGER_NAME_LEN)
                                actions.onConfigChange(
                                    config.copy(
                                        lockPositions = true,
                                        buttons = config.buttons.map {
                                            if (it.id == activeTarget.id) {
                                                it.copy(name = cleaned.ifEmpty { null })
                                            } else {
                                                it
                                            }
                                        }
                                    )
                                )
                            }
                        }
                        renameTarget = null
                    }
                )
            }
        }
    }
}

@Composable
private fun MappingRenameOverlay(
    target: RenameTarget,
    outerCorner: Dp,
    onFocusActive: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val scrimSrc = remember { MutableInteractionSource() }
    val cardSrc = remember { MutableInteractionSource() }

    val isMacro = target is RenameTarget.MacroItem
    val maxLen = if (isMacro) MAX_MACRO_NAME_LEN else MAX_TRIGGER_NAME_LEN
    val initialText = when (target) {
        is RenameTarget.MacroItem -> target.currentName
        is RenameTarget.TriggerItem -> target.currentName
    }
    var fieldValue by remember(target) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length)
            )
        )
    }

    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrimColor = if (isAmoled) Color.Black.copy(alpha = 0.50f) else scheme.scrim.copy(alpha = 0.32f)
    val title = if (isMacro) {
        deckLabel("Ganti nama makro", "Rename macro")
    } else {
        deckLabel("Ganti nama trigger", "Rename trigger")
    }
    val placeholder = when (target) {
        is RenameTarget.MacroItem -> deckLabel("Misal: Combo skill 1", "e.g. Skill combo 1")
        is RenameTarget.TriggerItem -> deckLabel(
            "Default (${target.fallbackTitle})",
            "Default (${target.fallbackTitle})"
        )
    }
    val inputDesc = title
    val cleaned = fieldValue.text.trim().take(maxLen)
    val canSave = if (isMacro) {
        cleaned.isNotEmpty() && cleaned != initialText.trim()
    } else {
        cleaned != initialText.trim()
    }

    DisposableEffect(Unit) {
        onFocusActive(true)
        onDispose {
            keyboard?.hide()
            focusManager.clearFocus()
            onFocusActive(false)
        }
    }

    LaunchedEffect(target) {
        delay(80L)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    val commit: () -> Unit = {
        if (canSave) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSave(cleaned)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(interactionSource = scrimSrc, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            }
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(interactionSource = cardSrc, indication = null, onClick = {}),
            shape = RoundedCornerShape(outerCorner),
            color = scheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${fieldValue.text.length}/$maxLen",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceContainerHighest)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (fieldValue.text.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium.copy(platformStyle = noFontPadding),
                                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { next ->
                                if (next.text.length <= maxLen) {
                                    fieldValue = next
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = scheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = noFontPadding
                            ),
                            cursorBrush = SolidColor(scheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .semantics { contentDescription = inputDesc }
                        )
                    }
                    if (fieldValue.text.isNotEmpty()) {
                        val clearSrc = remember { MutableInteractionSource() }
                        val clearDesc = deckLabel("Kosongkan teks", "Clear text")
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                                .semantics { role = Role.Button }
                                .clickable(interactionSource = clearSrc, indication = null) {
                                    fieldValue = TextFieldValue("")
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = clearDesc,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (!isMacro) {
                    Text(
                        text = deckLabel(
                            "Kosongkan untuk kembali ke nama bawaan. Nama tombol overlay tetap.",
                            "Leave empty to restore the default name. The overlay label stays unchanged."
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = noFontPadding),
                        color = scheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = deckLabel("Batal", "Cancel"),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = noFontPadding
                            ),
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = commit,
                        enabled = canSave,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = deckLabel("Simpan", "Save"),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = noFontPadding
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MappingGroupHeader(
    icon: ImageVector,
    title: String,
    countText: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 6.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = noFontPadding
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (countText != null) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = noFontPadding
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MappingEmptyState(outerCorner: Dp) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(outerCorner),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = deckLabel("Belum ada makro atau trigger", "No macros or triggers yet"),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = noFontPadding
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = deckLabel(
                    "Rekam urutan sentuhan atau tambah trigger tap di atas.",
                    "Record a tap sequence or add a tap trigger above."
                ),
                style = MaterialTheme.typography.bodySmall.copy(platformStyle = noFontPadding),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UniformActionRow(
    icon: ImageVector,
    badgeContainer: Color,
    badgeContent: Color,
    badgeSize: Dp,
    title: String,
    subtitle: String,
    shape: Shape,
    compact: Boolean,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    tnumSubtitle: Boolean = false,
    trailing: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val scaleMod = if (onClick != null) pressScale(src, 0.97f, enabled) else Modifier
    val clickMod = if (onClick != null) {
        Modifier
            .semantics { role = Role.Button }
            .clickable(interactionSource = src, indication = null, enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    } else {
        Modifier
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleMod)
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
                .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(badgeContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeContent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = noFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = if (tnumSubtitle) "tnum" else null,
                        platformStyle = noFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailing()
        }
    }
}

@Composable
private fun MacroItemCard(
    macro: Macro,
    boundButton: MapButton?,
    badgeLabel: String,
    badgeActive: Boolean,
    subtitle: String,
    checked: Boolean,
    switchEnabled: Boolean,
    expanded: Boolean,
    canBindNewSlot: Boolean,
    compact: Boolean,
    innerCorner: Dp,
    shape: Shape,
    onToggleExpand: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSelectSlot: (String) -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onUpdateButton: (MapButton) -> Unit,
    onResetQuick: () -> Unit,
    onRename: () -> Unit,
    onEdit: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val headSrc = remember { MutableInteractionSource() }
    val editSrc = remember { MutableInteractionSource() }
    val renameSrc = remember { MutableInteractionSource() }
    val saveSrc = remember { MutableInteractionSource() }
    val delSrc = remember { MutableInteractionSource() }
    var confirmDelete by remember(macro.id) { mutableStateOf(false) }

    val chevronAngle = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = DeckMotion.Standard),
        label = "macroChevron"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (badgeActive) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "macroBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (badgeActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "macroBadgeFg"
    )

    var draftSpeed by remember(macro.id, macro.speed) {
        mutableFloatStateOf(macro.speed.coerceIn(1f, 5f))
    }
    var draftSize by remember(boundButton?.id, boundButton?.size) {
        mutableFloatStateOf(boundButton?.size ?: DEFAULT_TRIGGER_SIZE)
    }
    var draftOpacity by remember(boundButton?.id, boundButton?.opacity) {
        mutableFloatStateOf(boundButton?.opacity ?: DEFAULT_TRIGGER_OPACITY)
    }

    val toggleDesc = deckLabel("Aktifkan ${macro.name}", "Enable ${macro.name}")
    val chevronDesc = if (expanded) {
        deckLabel("Tutup kontrol", "Collapse controls")
    } else {
        deckLabel("Buka kontrol", "Expand controls")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(interactionSource = headSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        confirmDelete = false
                        onToggleExpand()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = badgeFg,
                        maxLines = 1
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = macro.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = chevronDesc,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronAngle.value }
                    )
                }
                Switch(
                    checked = checked,
                    enabled = switchEnabled,
                    modifier = Modifier.semantics { contentDescription = toggleDesc },
                    onCheckedChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle(next)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(240, easing = DeckMotion.EmphasizedDecelerate)
                ) + fadeIn(
                    animationSpec = tween(180, easing = DeckMotion.EmphasizedDecelerate)
                ),
                exit = shrinkVertically(
                    animationSpec = tween(180, easing = DeckMotion.EmphasizedAccelerate)
                ) + fadeOut(
                    animationSpec = tween(130, easing = DeckMotion.EmphasizedAccelerate)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SlotSelectorRow(
                        selectedLabel = if (boundButton != null) badgeLabel else null,
                        enabled = boundButton != null || canBindNewSlot,
                        onSelect = onSelectSlot,
                        onReset = {
                            draftSpeed = DEFAULT_MACRO_SPEED
                            draftSize = DEFAULT_TRIGGER_SIZE
                            draftOpacity = DEFAULT_TRIGGER_OPACITY
                            onResetQuick()
                        }
                    )

                    MacroPlaybackRow(
                        repeat = macro.repeat,
                        trimIdle = macro.trimIdle,
                        innerCorner = innerCorner,
                        onSelectRepeat = { isLoop ->
                            if (macro.repeat != isLoop) {
                                onUpdateMacro(macro.copy(repeat = isLoop))
                            }
                        },
                        onToggleTurbo = {
                            onUpdateMacro(macro.copy(trimIdle = !macro.trimIdle))
                        }
                    )

                    if (boundButton != null) {
                        ExpressiveCapsuleSlider(
                            label = deckLabel("Ukuran $badgeLabel", "$badgeLabel size"),
                            valueText = "${triggerChipHeightDp(draftSize)}dp",
                            value = draftSize,
                            valueRange = 0.2f..1f,
                            stepCount = 0,
                            minLabel = null,
                            maxLabel = null,
                            leadingIcon = Icons.Rounded.OpenInFull,
                            compact = compact,
                            onValueChange = { draftSize = it },
                            onValueChangeFinished = {
                                onUpdateButton(boundButton.copy(size = it))
                            }
                        )
                        ExpressiveCapsuleSlider(
                            label = deckLabel("Opasitas", "Opacity"),
                            valueText = "${(draftOpacity * 100f).roundToInt()}%",
                            value = draftOpacity,
                            valueRange = 0.2f..1f,
                            stepCount = 0,
                            minLabel = null,
                            maxLabel = null,
                            leadingIcon = Icons.Rounded.Opacity,
                            compact = compact,
                            onValueChange = { draftOpacity = it },
                            onValueChangeFinished = {
                                onUpdateButton(boundButton.copy(opacity = it))
                            }
                        )
                    }

                    ExpressiveCapsuleSlider(
                        label = deckLabel("Kecepatan", "Speed"),
                        valueText = formatSpeed2(draftSpeed),
                        value = draftSpeed,
                        valueRange = 1f..5f,
                        stepCount = SPEED_STEP_COUNT,
                        minLabel = null,
                        maxLabel = null,
                        leadingIcon = Icons.Rounded.Speed,
                        compact = compact,
                        onValueChange = { draftSpeed = it },
                        onValueChangeFinished = {
                            onUpdateMacro(macro.copy(speed = it))
                        }
                    )
                }
            }

            ItemActionRow(
                confirmDelete = confirmDelete,
                confirmLabel = deckLabel("Hapus makro ini?", "Delete this macro?"),
                renameDesc = deckLabel("Ganti nama makro", "Rename macro"),
                editSrc = editSrc,
                renameSrc = renameSrc,
                saveSrc = saveSrc,
                delSrc = delSrc,
                onEdit = onEdit,
                onRename = onRename,
                onSave = onSave,
                onRequestDelete = { confirmDelete = true },
                onCancelDelete = { confirmDelete = false },
                onConfirmDelete = {
                    confirmDelete = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun TriggerItemCard(
    button: MapButton,
    badgeLabel: String,
    badgeActive: Boolean,
    title: String,
    subtitle: String,
    checked: Boolean,
    expanded: Boolean,
    compact: Boolean,
    innerCorner: Dp,
    shape: Shape,
    onToggleExpand: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUpdateButton: (MapButton) -> Unit,
    onResetQuick: () -> Unit,
    onRename: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val headSrc = remember { MutableInteractionSource() }
    val editSrc = remember { MutableInteractionSource() }
    val renameSrc = remember { MutableInteractionSource() }
    val delSrc = remember { MutableInteractionSource() }
    var confirmDelete by remember(button.id) { mutableStateOf(false) }

    val chevronAngle = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = DeckMotion.Standard),
        label = "triggerChevron"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (badgeActive) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "triggerBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (badgeActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "triggerBadgeFg"
    )

    var draftSize by remember(button.id, button.size) {
        mutableFloatStateOf(button.size)
    }
    var draftOpacity by remember(button.id, button.opacity) {
        mutableFloatStateOf(button.opacity)
    }

    val toggleDesc = deckLabel("Aktifkan $badgeLabel", "Enable $badgeLabel")
    val chevronDesc = if (expanded) {
        deckLabel("Tutup kontrol", "Collapse controls")
    } else {
        deckLabel("Buka kontrol", "Expand controls")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(interactionSource = headSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        confirmDelete = false
                        onToggleExpand()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = badgeFg,
                        maxLines = 1
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = chevronDesc,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronAngle.value }
                    )
                }
                Switch(
                    checked = checked,
                    modifier = Modifier.semantics { contentDescription = toggleDesc },
                    onCheckedChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle(next)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(240, easing = DeckMotion.EmphasizedDecelerate)
                ) + fadeIn(
                    animationSpec = tween(180, easing = DeckMotion.EmphasizedDecelerate)
                ),
                exit = shrinkVertically(
                    animationSpec = tween(180, easing = DeckMotion.EmphasizedAccelerate)
                ) + fadeOut(
                    animationSpec = tween(130, easing = DeckMotion.EmphasizedAccelerate)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SlotSelectorRow(
                        selectedLabel = badgeLabel,
                        enabled = true,
                        onSelect = { slot ->
                            onUpdateButton(button.copy(label = slot))
                        },
                        onReset = {
                            draftSize = DEFAULT_TRIGGER_SIZE
                            draftOpacity = DEFAULT_TRIGGER_OPACITY
                            onResetQuick()
                        }
                    )

                    ExpressiveCapsuleSlider(
                        label = deckLabel("Ukuran $badgeLabel", "$badgeLabel size"),
                        valueText = "${triggerChipHeightDp(draftSize)}dp",
                        value = draftSize,
                        valueRange = 0.2f..1f,
                        stepCount = 0,
                        minLabel = null,
                        maxLabel = null,
                        leadingIcon = Icons.Rounded.OpenInFull,
                        compact = compact,
                        onValueChange = { draftSize = it },
                        onValueChangeFinished = {
                            onUpdateButton(button.copy(size = it))
                        }
                    )

                    ExpressiveCapsuleSlider(
                        label = deckLabel("Opasitas", "Opacity"),
                        valueText = "${(draftOpacity * 100f).roundToInt()}%",
                        value = draftOpacity,
                        valueRange = 0.2f..1f,
                        stepCount = 0,
                        minLabel = null,
                        maxLabel = null,
                        leadingIcon = Icons.Rounded.Opacity,
                        compact = compact,
                        onValueChange = { draftOpacity = it },
                        onValueChangeFinished = {
                            onUpdateButton(button.copy(opacity = it))
                        }
                    )
                }
            }

            ItemActionRow(
                confirmDelete = confirmDelete,
                confirmLabel = deckLabel("Hapus trigger ini?", "Delete this trigger?"),
                renameDesc = deckLabel("Ganti nama trigger", "Rename trigger"),
                editSrc = editSrc,
                renameSrc = renameSrc,
                saveSrc = null,
                delSrc = delSrc,
                onEdit = onEdit,
                onRename = onRename,
                onSave = null,
                onRequestDelete = { confirmDelete = true },
                onCancelDelete = { confirmDelete = false },
                onConfirmDelete = {
                    confirmDelete = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun ItemActionRow(
    confirmDelete: Boolean,
    confirmLabel: String,
    renameDesc: String,
    editSrc: MutableInteractionSource,
    renameSrc: MutableInteractionSource,
    saveSrc: MutableInteractionSource?,
    delSrc: MutableInteractionSource,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onSave: (() -> Unit)?,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val saveDesc = deckLabel("Simpan preset", "Save preset")
    val deleteDesc = deckLabel("Hapus", "Delete")

    AnimatedContent(
        targetState = confirmDelete,
        transitionSpec = {
            fadeIn(tween(150, easing = DeckMotion.EmphasizedDecelerate)) togetherWith
                fadeOut(tween(110, easing = DeckMotion.EmphasizedAccelerate))
        },
        label = "itemActionRow"
    ) { confirming ->
        if (confirming) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = noFontPadding
                    ),
                    color = scheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancelDelete()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        text = deckLabel("Batal", "Cancel"),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = noFontPadding
                        ),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirmDelete()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        text = deckLabel("Hapus", "Delete"),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noFontPadding
                        ),
                        maxLines = 1
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .then(pressScale(editSrc, 0.96f))
                        .clip(CircleShape)
                        .background(scheme.secondaryContainer)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = editSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onEdit()
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = deckLabel("Edit", "Edit"),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noFontPadding
                        ),
                        color = scheme.onSecondaryContainer,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(40.dp)
                        .then(pressScale(renameSrc, 0.92f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = renameSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRename()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = renameDesc,
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (onSave != null && saveSrc != null) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(40.dp)
                            .then(pressScale(saveSrc, 0.92f))
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHigh)
                            .semantics { role = Role.Button }
                            .clickable(interactionSource = saveSrc, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSave()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = saveDesc,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(40.dp)
                        .then(pressScale(delSrc, 0.92f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.errorContainer)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = delSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRequestDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = deleteDesc,
                        tint = scheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotSelectorRow(
    selectedLabel: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    onReset: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val resetSrc = remember { MutableInteractionSource() }
    val resetDesc = deckLabel("Reset kontrol", "Reset controls")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TRIGGER_SLOT_LABELS.forEach { slot ->
                val selected = selectedLabel == slot
                val src = remember { MutableInteractionSource() }
                val bg by animateColorAsState(
                    targetValue = if (selected) scheme.primary else Color.Transparent,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "slotPillBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "slotPillFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .then(pressScale(src, 0.92f, enabled))
                        .clip(CircleShape)
                        .background(bg)
                        .semantics { role = Role.RadioButton }
                        .clickable(interactionSource = src, indication = null, enabled = enabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(slot)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = slot,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = noFontPadding
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .then(pressScale(resetSrc, 0.90f))
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .semantics { role = Role.Button }
                .clickable(interactionSource = resetSrc, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReset()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = resetDesc,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MacroPlaybackRow(
    repeat: Boolean,
    trimIdle: Boolean,
    innerCorner: Dp,
    onSelectRepeat: (Boolean) -> Unit,
    onToggleTurbo: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val turboSrc = remember { MutableInteractionSource() }
    val turboDesc = deckLabel("Mode turbo", "Turbo mode")
    val turboBg by animateColorAsState(
        targetValue = if (trimIdle) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "turboBg"
    )
    val turboFg by animateColorAsState(
        targetValue = if (trimIdle) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "turboFg"
    )
    val turboCorner by animateDpAsState(
        targetValue = if (trimIdle) 18.dp else 10.dp,
        animationSpec = tween(200, easing = DeckMotion.Standard),
        label = "turboCorner"
    )
    val options = listOf(
        false to deckLabel("Sekali", "Once"),
        true to "Loop"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.weight(1.85f),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEachIndexed { idx, (isLoop, label) ->
                val selected = repeat == isLoop
                val src = remember { MutableInteractionSource() }
                val segShape = if (idx == 0) {
                    RoundedCornerShape(
                        topStart = 18.dp,
                        bottomStart = 18.dp,
                        topEnd = innerCorner,
                        bottomEnd = innerCorner
                    )
                } else {
                    RoundedCornerShape(
                        topStart = innerCorner,
                        bottomStart = innerCorner,
                        topEnd = 18.dp,
                        bottomEnd = 18.dp
                    )
                }
                val bg by animateColorAsState(
                    targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "loopBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "loopFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .then(pressScale(src, 0.95f))
                        .clip(segShape)
                        .background(bg)
                        .semantics { role = Role.RadioButton }
                        .clickable(interactionSource = src, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectRepeat(isLoop)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            platformStyle = noFontPadding
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .then(pressScale(turboSrc, 0.94f))
                .clip(RoundedCornerShape(turboCorner))
                .background(turboBg)
                .semantics {
                    role = Role.Switch
                    contentDescription = turboDesc
                }
                .clickable(interactionSource = turboSrc, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleTurbo()
                }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = turboFg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Turbo",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (trimIdle) FontWeight.Bold else FontWeight.SemiBold,
                    platformStyle = noFontPadding
                ),
                color = turboFg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun DeckStepperRow(
    label: String,
    valueText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Boolean,
    onIncrement: () -> Boolean,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val descDec = deckLabel("Kurangi", "Decrease")
    val descInc = deckLabel("Tambah", "Increase")

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = noFontPadding
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StepperIconButton(
                icon = Icons.Rounded.Remove,
                contentDescription = descDec,
                enabled = canDecrement,
                onStep = onDecrement,
                onCommit = onCommit
            )
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = noFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )
            }
            StepperIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = descInc,
                enabled = canIncrement,
                onStep = onIncrement,
                onCommit = onCommit
            )
        }
    }
}

@Composable
private fun StepperIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onStep: () -> Boolean,
    onCommit: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val src = remember { MutableInteractionSource() }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnStep by rememberUpdatedState(onStep)
    val latestOnCommit by rememberUpdatedState(onCommit)

    Box(
        modifier = Modifier
            .size(34.dp)
            .then(pressScale(src, 0.9f, enabled))
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) scheme.secondaryContainer else scheme.surfaceContainerHigh)
            .semantics { role = Role.Button }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        if (!latestEnabled) return@detectTapGestures
                        val press = PressInteraction.Press(offset)
                        src.tryEmit(press)
                        var changed = false
                        var repeated = false
                        val repeatJob = scope.launch {
                            delay(350L)
                            repeated = true
                            while (latestEnabled) {
                                if (!latestOnStep()) break
                                changed = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                delay(45L)
                            }
                        }
                        var released = false
                        try {
                            released = tryAwaitRelease()
                        } finally {
                            repeatJob.cancel()
                            src.tryEmit(
                                if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                            )
                        }
                        if (released && !repeated && latestEnabled) {
                            if (latestOnStep()) {
                                changed = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        if (changed) {
                            latestOnCommit()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) scheme.onSecondaryContainer else scheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun DeckContinuousSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    ExpressiveCapsuleSlider(
        label = label,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        stepCount = 0,
        minLabel = null,
        maxLabel = null,
        leadingIcon = leadingIcon,
        compact = false,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier
    )
}

@Composable
internal fun DeckSteppedSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepCount: Int,
    minLabel: String,
    maxLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    ExpressiveCapsuleSlider(
        label = label,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        stepCount = stepCount,
        minLabel = minLabel,
        maxLabel = maxLabel,
        leadingIcon = leadingIcon,
        compact = false,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier
    )
}

/**
 * Thick rounded-pill M3E slider matching the dashboard brightness/volume style,
 * with dual-layer clipped foreground rendering so icon, label, and tabular value
 * stay high-contrast across every fill position.
 */
@Composable
private fun ExpressiveCapsuleSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepCount: Int,
    minLabel: String?,
    maxLabel: String?,
    leadingIcon: ImageVector?,
    compact: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val targetFraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)

    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val interacting = pressed || dragging

    val animFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (interacting) snap() else tween(200, easing = DeckMotion.EmphasizedDecelerate),
        label = "capSliderFrac"
    )
    val pressScaleVal by animateFloatAsState(
        targetValue = if (interacting) 0.985f else 1f,
        animationSpec = tween(130, easing = DeckMotion.Standard),
        label = "capSliderScale"
    )

    val latestRange by rememberUpdatedState(valueRange)
    val latestSteps by rememberUpdatedState(stepCount)
    val latestChange by rememberUpdatedState(onValueChange)
    val latestFinish by rememberUpdatedState(onValueChangeFinished)
    val latestValue by rememberUpdatedState(clamped)

    fun mapX(x: Float, widthPx: Float): Float {
        val f = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val r = latestRange
        val steps = latestSteps
        return if (steps >= 2) {
            val idx = round(f * (steps - 1))
            (r.start + (idx / (steps - 1)) * (r.endInclusive - r.start))
                .coerceIn(r.start, r.endInclusive)
        } else {
            (r.start + f * (r.endInclusive - r.start)).coerceIn(r.start, r.endInclusive)
        }
    }

    val barHeight = if (compact) 40.dp else 44.dp
    val fillPath = remember { Path() }
    val trackBg = scheme.surfaceContainerHighest
    val activeFill = scheme.primary
    val activeTickColor = scheme.onPrimary.copy(alpha = 0.35f)
    val inactiveTickColor = scheme.onSurfaceVariant.copy(alpha = 0.28f)
    val semDesc = "$label $valueText"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .graphicsLayer {
                    scaleX = pressScaleVal
                    scaleY = pressScaleVal
                }
                .semantics { contentDescription = semDesc }
                .clip(CircleShape)
                .background(trackBg)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { offset ->
                            pressed = true
                            val next = mapX(offset.x, size.width.toFloat())
                            if (latestSteps >= 2 && abs(next - latestValue) > 0.001f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestChange(next)
                            val released = tryAwaitRelease()
                            pressed = false
                            if (released) {
                                latestFinish(next)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    var lastEmitted = latestValue
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            lastEmitted = mapX(offset.x, size.width.toFloat())
                            latestChange(lastEmitted)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val next = mapX(change.position.x, size.width.toFloat())
                            if (latestSteps >= 2 && abs(next - lastEmitted) > 0.001f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastEmitted = next
                            latestChange(next)
                        },
                        onDragEnd = {
                            dragging = false
                            latestFinish(lastEmitted)
                        },
                        onDragCancel = {
                            dragging = false
                            latestFinish(lastEmitted)
                        }
                    )
                }
        ) {
            CapsuleSliderContentRow(
                leadingIcon = leadingIcon,
                label = label,
                valueText = valueText,
                iconColor = scheme.onSurfaceVariant,
                labelColor = scheme.onSurface,
                valueColor = scheme.onSurfaceVariant
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        val fillW = size.width * animFraction.coerceIn(0f, 1f)
                        if (fillW > 1f) {
                            val r = minOf(size.height / 2f, fillW / 2f)
                            fillPath.reset()
                            fillPath.addRoundRect(
                                RoundRect(
                                    left = 0f,
                                    top = 0f,
                                    right = fillW,
                                    bottom = size.height,
                                    cornerRadius = CornerRadius(r, r)
                                )
                            )
                            clipPath(fillPath) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    .background(activeFill)
            ) {
                CapsuleSliderContentRow(
                    leadingIcon = leadingIcon,
                    label = label,
                    valueText = valueText,
                    iconColor = scheme.onPrimary,
                    labelColor = scheme.onPrimary,
                    valueColor = scheme.onPrimary
                )
            }

            if (stepCount >= 3) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val inset = size.height / 2f
                    val tickSpan = (size.width - inset * 2f).coerceAtLeast(1f)
                    val fillW = size.width * animFraction.coerceIn(0f, 1f)
                    val tickY = size.height - 4.5.dp.toPx()
                    val r = 1.6.dp.toPx()
                    for (i in 1 until stepCount - 1) {
                        val sx = inset + tickSpan * (i.toFloat() / (stepCount - 1))
                        drawCircle(
                            color = if (sx <= fillW) activeTickColor else inactiveTickColor,
                            radius = r,
                            center = Offset(sx, tickY)
                        )
                    }
                }
            }
        }

        if (minLabel != null && maxLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = minLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = noFontPadding
                    ),
                    color = scheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = maxLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = noFontPadding
                    ),
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CapsuleSliderContentRow(
    leadingIcon: ImageVector?,
    label: String,
    valueText: String,
    iconColor: Color,
    labelColor: Color,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = noFontPadding
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
                platformStyle = noFontPadding
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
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
        size = DEFAULT_TRIGGER_SIZE,
        targetX = 0.62f,
        targetY = (0.28f + offset).coerceAtMost(0.86f),
        mode = mode,
        macroId = macroId,
        opacity = DEFAULT_TRIGGER_OPACITY,
        label = null,
        enabled = true
    )
}
