package com.luminatweaks.gamedeck

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
internal fun DeckMappingPanel(
    config: MappingConfig,
    rootReady: Boolean,
    cornerRadiusDp: Int,
    compact: Boolean,
    actions: MappingActions,
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val radius = cornerRadiusDp.coerceIn(16, 24).dp
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 6.dp else 8.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                deckLabel("Mapping & Makro", "Mapping & Macro"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!rootReady) {
            Surface(
                shape = RoundedCornerShape(radius),
                color = scheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    deckLabel(
                        "Root tidak tersedia, tombol tidak bisa mengirim sentuhan.",
                        "Root unavailable, buttons cannot send touches."
                    ),
                    color = scheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(radius),
            color = if (config.enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        deckLabel("Tombol virtual", "Virtual buttons"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (config.enabled) {
                            deckLabel("Tampil di atas game", "Shown over the game")
                        } else {
                            deckLabel("Mati", "Off")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { actions.onConfigChange(config.copy(enabled = it)) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = actions.onEditLayout,
                enabled = config.buttons.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.OpenWith, null, Modifier.padding(end = 6.dp))
                Text(deckLabel("Atur posisi", "Edit layout"), fontSize = 13.sp)
            }
            FilledTonalButton(
                onClick = {
                    if (config.buttons.size < MAX_BUTTONS) {
                        actions.onConfigChange(config.copy(buttons = config.buttons + newButton(config.buttons.size)))
                    }
                },
                enabled = config.buttons.size < MAX_BUTTONS,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.padding(end = 6.dp))
                Text(deckLabel("Tambah tombol", "Add button"), fontSize = 13.sp)
            }
        }

        config.buttons.forEachIndexed { index, button ->
            ButtonCard(
                index = index,
                button = button,
                macros = config.macros,
                radius = radius,
                onChange = { updated ->
                    actions.onConfigChange(
                        config.copy(buttons = config.buttons.map { if (it.id == button.id) updated else it })
                    )
                },
                onDelete = {
                    actions.onConfigChange(config.copy(buttons = config.buttons.filter { it.id != button.id }))
                }
            )
        }

        Text(
            deckLabel("Makro", "Macros"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp)
        )
        FilledTonalButton(
            onClick = actions.onRecord,
            enabled = rootReady,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.FiberManualRecord, null, Modifier.padding(end = 6.dp))
            Text(deckLabel("Rekam makro baru", "Record new macro"), fontSize = 13.sp)
        }
        if (config.macros.isEmpty()) {
            Text(
                deckLabel(
                    "Belum ada makro. Tekan rekam, lakukan gerakan, lalu Stop.",
                    "No macros yet. Press record, perform the moves, then Stop."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        config.macros.forEach { macro ->
            Surface(
                shape = RoundedCornerShape(radius),
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(macro.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${macro.steps.size} ${deckLabel("langkah", "steps")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { actions.onPlayMacro(macro.id) }, enabled = rootReady) {
                        Icon(Icons.Rounded.PlayArrow, null)
                    }
                    IconButton(onClick = {
                        actions.onConfigChange(
                            config.copy(macros = config.macros.map {
                                if (it.id == macro.id) it.copy(repeat = !it.repeat) else it
                            })
                        )
                    }) {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (macro.repeat) scheme.primary else scheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        actions.onConfigChange(
                            config.copy(
                                macros = config.macros.filter { it.id != macro.id },
                                buttons = config.buttons.map {
                                    if (it.macroId == macro.id) it.copy(macroId = null) else it
                                }
                            )
                        )
                    }) {
                        Icon(Icons.Rounded.Delete, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun ButtonCard(
    index: Int,
    button: MapButton,
    macros: List<Macro>,
    radius: androidx.compose.ui.unit.Dp,
    onChange: (MapButton) -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(radius),
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(scheme.primary, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("${index + 1}", color = scheme.onPrimary, fontWeight = FontWeight.Bold)
                }
                Text(
                    deckLabel("Tombol", "Button"),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                )
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, null) }
            }
            ChoiceRow(
                labels = listOf("Tap", "Turbo", deckLabel("Makro", "Macro")),
                selected = button.mode.ordinal,
                onSelect = { onChange(button.copy(mode = ButtonMode.entries[it])) }
            )
            if (button.mode == ButtonMode.MACRO) {
                if (macros.isEmpty()) {
                    Text(
                        deckLabel("Rekam makro dulu.", "Record a macro first."),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                } else {
                    ChoiceRow(
                        labels = macros.map { it.name },
                        selected = macros.indexOfFirst { it.id == button.macroId },
                        onSelect = { onChange(button.copy(macroId = macros[it].id)) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(deckLabel("Ukuran", "Size"), style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = button.size,
                    onValueChange = { onChange(button.copy(size = it)) },
                    valueRange = 0.2f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ChoiceRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Surface(
                shape = RoundedCornerShape(50),
                color = if (on) scheme.primary else scheme.surfaceContainerHighest,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(i) }
            ) {
                Text(
                    label,
                    color = if (on) scheme.onPrimary else scheme.onSurface,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

private const val MAX_BUTTONS = 8

private fun newButton(count: Int): MapButton {
    // Stagger new buttons so they don't stack exactly.
    val offset = (count % 4) * 0.12f
    return MapButton(
        id = UUID.randomUUID().toString(),
        x = 0.88f,
        y = (0.25f + offset).coerceAtMost(0.9f),
        size = 0.5f,
        targetX = 0.7f,
        targetY = (0.25f + offset).coerceAtMost(0.9f),
        mode = ButtonMode.TAP,
        macroId = null
    )
}
