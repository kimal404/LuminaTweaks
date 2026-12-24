package com.luminatweaks.gamedeck

import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val onImportPreset: () -> Unit = {}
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

internal val TRIGGER_SLOT_LABELS = listOf("R1", "A", "B", "C", "M1")
internal const val SPEED_STEP_COUNT = 9

private fun mpTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = deckText(size = size, weight = weight, tnum = tnum)

private fun mpGroupedShape(index: Int, count: Int, outer: Dp): Shape =
    deckGroupedShape(index = index, count = count, outer = outer)

internal fun formatSpeed2(speed: Float): String =
    String.format(Locale.US, "%.2fx", speed.coerceIn(1f, 5f))

private fun formatDurationSec(ms: Long): String =
    String.format(Locale.US, "%.1fs", ms / 1000f)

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
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.coerceIn(16, 24).dp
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = deckLabel("Mapping & Makro", "Mapping & Macro"),
            onBack = onBack,
            trailing = {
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
                            style = mpTxt(11.sp, FontWeight.Medium),
                            color = scheme.onErrorContainer
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ActionPillRow(
                    icon = Icons.Rounded.FiberManualRecord,
                    iconBg = scheme.primaryContainer,
                    iconFg = scheme.onPrimaryContainer,
                    title = deckLabel("Rekam Makro", "Touch Record"),
                    subtitle = deckLabel("Siap menunggu sentuhan pertama", "Standby waits for first touch"),
                    pillIcon = Icons.Rounded.FiberManualRecord,
                    pillLabel = deckLabel("Rekam", "Record"),
                    pillBg = scheme.primary,
                    pillFg = scheme.onPrimary,
                    enabled = true,
                    shape = mpGroupedShape(0, 3, radius),
                    onClick = actions.onRecord
                )

                val canAdd = config.buttons.size < MAX_BUTTONS
                ActionPillRow(
                    icon = Icons.Rounded.AdsClick,
                    iconBg = if (canAdd) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                    iconFg = if (canAdd) scheme.onSecondaryContainer else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                    title = deckLabel("Trigger Tap", "Tap Trigger"),
                    subtitle = "${config.buttons.size}/$MAX_BUTTONS ${deckLabel("slot terpakai", "slots used")}",
                    pillIcon = null,
                    pillLabel = deckLabel("+ Tap", "+ Tap"),
                    pillBg = if (canAdd) scheme.secondaryContainer else scheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    pillFg = if (canAdd) scheme.onSecondaryContainer else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                    enabled = canAdd,
                    shape = mpGroupedShape(1, 3, radius),
                    onClick = actions.onAddTapTrigger
                )

                ActionPillRow(
                    icon = Icons.Rounded.FileUpload,
                    iconBg = scheme.tertiaryContainer,
                    iconFg = scheme.onTertiaryContainer,
                    title = deckLabel("Impor Preset", "Import Preset"),
                    subtitle = deckLabel("Pilih file .json dari penyimpanan", "Pick a .json file from storage"),
                    pillIcon = Icons.Rounded.FileUpload,
                    pillLabel = deckLabel("Pilih File", "Pick File"),
                    pillBg = scheme.tertiaryContainer,
                    pillFg = scheme.onTertiaryContainer,
                    enabled = true,
                    shape = mpGroupedShape(2, 3, radius),
                    onClick = actions.onImportPreset
                )
            }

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
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (editEnabled) scheme.secondaryContainer else scheme.surfaceContainerHigh
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = null,
                                tint = if (editEnabled) scheme.onSecondaryContainer
                                else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = deckLabel("Atur Posisi & Target", "Adjust Triggers & Targets"),
                                style = mpTxt(13.sp, FontWeight.Bold),
                                color = if (editEnabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = deckLabel("Geser tombol & titik target di layar game", "Drag triggers & reticles over game"),
                                style = mpTxt(10.5.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant.copy(alpha = if (editEnabled) 1f else 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = if (editEnabled) 0.7f else 0.3f),
                            modifier = Modifier.size(20.dp)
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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = deckLabel("Kunci Posisi Trigger", "Lock Trigger Positions"),
                                style = mpTxt(13.sp, FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = if (config.lockPositions) {
                                    deckLabel("Trigger tidak bergeser saat ditekan cepat", "Triggers stay fixed during combat")
                                } else {
                                    deckLabel("Trigger bisa langsung digeser di layar game", "Drag triggers directly on screen")
                                },
                                style = mpTxt(10.5.sp, FontWeight.Medium),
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

            if (config.macros.isNotEmpty()) {
                DeckSectionLabel(title = deckLabel("Daftar Makro", "Saved Macros"))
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

                        MappingItemCard(
                            badgeLabel = code,
                            badgeActive = active,
                            title = macro.name,
                            subtitle = subtitle,
                            checked = active,
                            switchEnabled = canToggleOn,
                            shape = mpGroupedShape(idx, config.macros.size, radius),
                            onToggle = { next ->
                                if (boundButton != null) {
                                    actions.onConfigChange(
                                        config.copy(
                                            enabled = if (next) true else config.enabled,
                                            buttons = config.buttons.map {
                                                if (it.id == boundButton.id) it.copy(enabled = next) else it
                                            }
                                        )
                                    )
                                } else if (next && config.buttons.size < MAX_BUTTONS) {
                                    val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id)
                                    actions.onConfigChange(
                                        config.copy(enabled = true, buttons = config.buttons + btn)
                                    )
                                }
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
                                actions.onConfigChange(
                                    config.copy(
                                        macros = config.macros.filter { it.id != macro.id },
                                        buttons = config.buttons.filterNot {
                                            it.mode == ButtonMode.MACRO && it.macroId == macro.id
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }

            if (standaloneTriggers.isNotEmpty()) {
                DeckSectionLabel(title = deckLabel("Trigger Overlay", "Overlay Triggers"))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    standaloneTriggers.forEachIndexed { listIdx, (btnIdx, button) ->
                        val code = resolvedTriggerLabel(button, btnIdx + 1)
                        val title = when (button.mode) {
                            ButtonMode.TAP -> deckLabel("Sentuh Target", "Target Tap")
                            ButtonMode.TURBO -> deckLabel("Repeat Tap", "Repeat Tap")
                            ButtonMode.MACRO -> deckLabel("Slot Makro", "Macro Slot")
                        }
                        val subtitle = if (button.mode == ButtonMode.TURBO) {
                            "${if (button.repeatTriggerMode == RepeatTriggerMode.TOGGLE) "Toggle" else deckLabel("Tahan", "Hold")} · ${button.repeatIntervalMs}ms · ${button.repeatHoldMs}ms · ${triggerChipHeightDp(button.size)}dp · ${(button.opacity * 100f).roundToInt()}%"
                        } else {
                            "${triggerChipHeightDp(button.size)}dp · ${(button.opacity * 100f).roundToInt()}%"
                        }

                        MappingItemCard(
                            badgeLabel = code,
                            badgeActive = button.enabled,
                            title = title,
                            subtitle = subtitle,
                            checked = button.enabled,
                            switchEnabled = true,
                            shape = mpGroupedShape(listIdx, standaloneTriggers.size, radius),
                            onToggle = { next ->
                                actions.onConfigChange(
                                    config.copy(
                                        enabled = if (next) true else config.enabled,
                                        buttons = config.buttons.map {
                                            if (it.id == button.id) it.copy(enabled = next) else it
                                        }
                                    )
                                )
                            },
                            onEdit = { actions.onEditButton(button.id) },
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

@Composable
private fun ActionPillRow(
    icon: ImageVector,
    iconBg: Color,
    iconFg: Color,
    title: String,
    subtitle: String,
    pillIcon: ImageVector?,
    pillLabel: String,
    pillBg: Color,
    pillFg: Color,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconFg,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = mpTxt(13.sp, FontWeight.Bold),
                    color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = mpTxt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .then(pressScale(src, 0.94f, enabled))
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(interactionSource = src, indication = null, enabled = enabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (pillIcon != null) {
                    Icon(
                        imageVector = pillIcon,
                        contentDescription = null,
                        tint = pillFg,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = pillLabel,
                    style = mpTxt(11.5.sp, FontWeight.Bold),
                    color = pillFg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MappingItemCard(
    badgeLabel: String,
    badgeActive: Boolean,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchEnabled: Boolean,
    shape: Shape,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSave: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val editSrc = remember { MutableInteractionSource() }
    val saveSrc = remember { MutableInteractionSource() }
    val delSrc = remember { MutableInteractionSource() }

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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (badgeActive) scheme.primaryContainer else scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        style = mpTxt(12.sp, FontWeight.ExtraBold, tnum = true),
                        color = if (badgeActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = mpTxt(13.sp, FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = mpTxt(10.5.sp, FontWeight.Medium, tnum = true),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = checked,
                    enabled = switchEnabled,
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
                        .clickable(interactionSource = editSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onEdit()
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = deckLabel("Edit", "Edit"),
                        style = mpTxt(12.sp, FontWeight.Bold),
                        color = scheme.onSecondaryContainer,
                        maxLines = 1
                    )
                }

                if (onSave != null) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(40.dp)
                            .then(pressScale(saveSrc, 0.92f))
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.primaryContainer)
                            .clickable(interactionSource = saveSrc, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSave()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = deckLabel("Simpan Preset", "Save Preset"),
                            tint = scheme.onPrimaryContainer,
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
                        .background(scheme.errorContainer.copy(alpha = 0.72f))
                        .clickable(interactionSource = delSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = deckLabel("Hapus", "Delete"),
                        tint = scheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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
            style = mpTxt(12.sp, FontWeight.SemiBold),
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
                    style = mpTxt(11.sp, FontWeight.Bold, tnum = true),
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
    modifier: Modifier = Modifier
) {
    ExpressiveTrackSlider(
        label = label,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        stepCount = 0,
        minLabel = null,
        maxLabel = null,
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
    modifier: Modifier = Modifier
) {
    ExpressiveTrackSlider(
        label = label,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        stepCount = stepCount,
        minLabel = minLabel,
        maxLabel = maxLabel,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier
    )
}

@Composable
private fun ExpressiveTrackSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepCount: Int,
    minLabel: String?,
    maxLabel: String?,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)
    val activeColor = scheme.primary
    val activeDotColor = scheme.onPrimary
    val inactiveColor = scheme.secondaryContainer
    val inactiveDotColor = scheme.primary

    val latestRange by rememberUpdatedState(valueRange)
    val latestSteps by rememberUpdatedState(stepCount)
    val latestChange by rememberUpdatedState(onValueChange)
    val latestFinish by rememberUpdatedState(onValueChangeFinished)
    val latestValue by rememberUpdatedState(clamped)

    fun mapX(x: Float, widthPx: Float, thumbPx: Float): Float {
        val usable = (widthPx - thumbPx).coerceAtLeast(1f)
        val f = ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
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

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = mpTxt(12.sp, FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer
            ) {
                Text(
                    text = valueText,
                    style = mpTxt(11.sp, FontWeight.Bold, tnum = true),
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        val trackPath = remember { Path() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(Unit) {
                    val thumbPx = 4.dp.toPx()
                    detectTapGestures { offset ->
                        val next = mapX(offset.x, size.width.toFloat(), thumbPx)
                        if (latestSteps >= 2 && abs(next - latestValue) > 0.001f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestChange(next)
                        latestFinish(next)
                    }
                }
                .pointerInput(Unit) {
                    val thumbPx = 4.dp.toPx()
                    var lastEmitted = latestValue
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            lastEmitted = mapX(offset.x, size.width.toFloat(), thumbPx)
                            latestChange(lastEmitted)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val next = mapX(change.position.x, size.width.toFloat(), thumbPx)
                            if (latestSteps >= 2 && abs(next - lastEmitted) > 0.001f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastEmitted = next
                            latestChange(next)
                        },
                        onDragEnd = { latestFinish(lastEmitted) },
                        onDragCancel = { latestFinish(lastEmitted) }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val trackH = 16.dp.toPx()
            val trackTop = (h - trackH) / 2f
            val trackBottom = trackTop + trackH
            val outerR = trackH / 2f
            val innerR = 3.dp.toPx()
            val thumbW = 4.dp.toPx()
            val thumbH = 34.dp.toPx()
            val gapPx = 4.dp.toPx()
            val dotR = 2.dp.toPx()
            val usableW = (w - thumbW).coerceAtLeast(1f)
            val thumbX = thumbW / 2f + usableW * fraction
            val halfCut = thumbW / 2f + gapPx

            val activeEnd = (thumbX - halfCut).coerceAtMost(w)
            if (activeEnd > 2.dp.toPx()) {
                val aw = activeEnd
                val oR = CornerRadius(minOf(outerR, aw / 2f))
                val iR = CornerRadius(minOf(innerR, aw / 2f))
                trackPath.reset()
                trackPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = trackTop,
                        right = activeEnd,
                        bottom = trackBottom,
                        topLeftCornerRadius = oR,
                        bottomLeftCornerRadius = oR,
                        topRightCornerRadius = iR,
                        bottomRightCornerRadius = iR
                    )
                )
                drawPath(trackPath, color = activeColor)
            }

            val inactiveStart = (thumbX + halfCut).coerceAtLeast(0f)
            if (w - inactiveStart > 2.dp.toPx()) {
                val iw = w - inactiveStart
                val oR = CornerRadius(minOf(outerR, iw / 2f))
                val iR = CornerRadius(minOf(innerR, iw / 2f))
                trackPath.reset()
                trackPath.addRoundRect(
                    RoundRect(
                        left = inactiveStart,
                        top = trackTop,
                        right = w,
                        bottom = trackBottom,
                        topLeftCornerRadius = iR,
                        bottomLeftCornerRadius = iR,
                        topRightCornerRadius = oR,
                        bottomRightCornerRadius = oR
                    )
                )
                drawPath(trackPath, color = inactiveColor)
            }

            val centerY = h / 2f
            if (stepCount >= 2) {
                val dotInset = outerR
                val dotSpan = (w - dotInset * 2f).coerceAtLeast(1f)
                for (i in 0 until stepCount) {
                    val stopX = dotInset + dotSpan * (i.toFloat() / (stepCount - 1))
                    if (stopX < activeEnd - dotR) {
                        drawCircle(color = activeDotColor, radius = dotR, center = Offset(stopX, centerY))
                    } else if (stopX > inactiveStart + dotR) {
                        drawCircle(color = inactiveDotColor, radius = dotR, center = Offset(stopX, centerY))
                    }
                }
            } else {
                val endDotX = w - outerR
                if (endDotX > inactiveStart + dotR) {
                    drawCircle(color = inactiveDotColor, radius = dotR, center = Offset(endDotX, centerY))
                }
            }

            drawRoundRect(
                color = activeColor,
                topLeft = Offset(thumbX - thumbW / 2f, (h - thumbH) / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
            )
        }

        if (minLabel != null && maxLabel != null) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = minLabel,
                    style = mpTxt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = scheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = maxLabel,
                    style = mpTxt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = scheme.onSurfaceVariant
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
        macroId = macroId,
        opacity = 0.85f,
        label = null,
        enabled = true
    )
}
