package com.luminatweaks.gamedeck

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.zip.GZIPOutputStream
import java.util.zip.GZIPInputStream
import java.util.UUID
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import android.util.Base64

enum class ButtonMode { TAP, TURBO, MACRO }

enum class RepeatTriggerMode { HOLD, TOGGLE }

enum class StepAction { DOWN, MOVE, UP }

data class MapButton(
    val id: String,
    val x: Float,
    val y: Float,
    val size: Float,
    val targetX: Float,
    val targetY: Float,
    val mode: ButtonMode,
    val macroId: String?,
    val opacity: Float = 0.85f,
    val label: String? = null,
    val enabled: Boolean = true,
    val repeatStartDelayMs: Long = 0L,
    val repeatIntervalMs: Long = 82L,
    val repeatHoldMs: Long = 38L,
    val repeatRadiusPct: Int = 0,
    val repeatTriggerMode: RepeatTriggerMode = DEFAULT_REPEAT_TRIGGER_MODE,
    val name: String? = null
)

data class MacroStep(
    val action: StepAction,
    val pointer: Int,
    val x: Float,
    val y: Float,
    val delayMs: Long
)

val MACRO_SPEED_OPTIONS: List<Float> = listOf(1f, 2f, 3f, 5f)

fun nextMacroSpeed(current: Float): Float {
    val idx = MACRO_SPEED_OPTIONS.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
    return MACRO_SPEED_OPTIONS[(idx + 1) % MACRO_SPEED_OPTIONS.size]
}

fun formatMacroSpeed(speed: Float): String {
    val clamped = if (speed.isFinite()) speed.coerceIn(1f, 5f) else 1f
    val rounded = kotlin.math.round(clamped * 10f) / 10f
    return if (rounded % 1f == 0f) "${rounded.toInt()}x" else "${rounded}x"
}

data class Macro(
    val id: String,
    val name: String,
    val steps: List<MacroStep>,
    val repeat: Boolean,
    val trimIdle: Boolean = true,
    val speed: Float = 1f
)

data class MappingConfig(
    val enabled: Boolean,
    val buttons: List<MapButton>,
    val macros: List<Macro>,
    val lockPositions: Boolean = false
)

internal val DEFAULT_REPEAT_TRIGGER_MODE = RepeatTriggerMode.TOGGLE
internal const val DEFAULT_REPEAT_START_DELAY_MS = 0L
internal const val DEFAULT_REPEAT_INTERVAL_MS = 82L
internal const val DEFAULT_REPEAT_HOLD_MS = 38L
internal const val DEFAULT_REPEAT_RADIUS_PCT = 0
internal const val MIN_REPEAT_INTERVAL_MS = 30L
internal const val MAX_REPEAT_INTERVAL_MS = 1000L
internal const val MIN_REPEAT_HOLD_MS = 1L
internal const val MAX_REPEAT_HOLD_MS = 500L
internal const val MAX_REPEAT_START_DELAY_MS = 2000L
internal const val REPEAT_GAP_MIN_MS = 10L
internal const val REPEAT_MAX_RADIUS_DP = 48f

internal fun clampRepeatHoldMs(holdMs: Long, intervalMs: Long): Long {
    val safeInterval = intervalMs.coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
    val maxHold = (safeInterval - REPEAT_GAP_MIN_MS).coerceIn(MIN_REPEAT_HOLD_MS, MAX_REPEAT_HOLD_MS)
    return holdMs.coerceIn(MIN_REPEAT_HOLD_MS, maxHold)
}

/**
 * Computes the next tick index anchored at [startMs].
 * If scheduling fell behind by more than [holdMs], missed ticks are skipped
 * to prevent burst-spamming catch-up taps after a stall.
 */
internal fun nextScheduledRepeatTick(
    startMs: Long,
    nowMs: Long,
    periodMs: Long,
    holdMs: Long,
    currentTick: Long
): Long {
    if (periodMs <= 0L) return currentTick
    val targetAt = startMs + currentTick * periodMs
    return if (nowMs - targetAt > holdMs) {
        ((nowMs - startMs).coerceAtLeast(0L) / periodMs) + 1L
    } else {
        currentTick
    }
}

object MappingJson {
    private fun fraction(v: Double): Float = v.toFloat().coerceIn(0f, 1f)

    fun encode(c: MappingConfig): String {
        val root = JSONObject()
        root.put("enabled", c.enabled)
        root.put("lock", c.lockPositions)
        root.put("buttons", JSONArray().also { arr ->
            c.buttons.forEach { b ->
                arr.put(JSONObject().apply {
                    put("id", b.id)
                    put("x", b.x.toDouble())
                    put("y", b.y.toDouble())
                    put("size", b.size.toDouble())
                    put("tx", b.targetX.toDouble())
                    put("ty", b.targetY.toDouble())
                    put("mode", b.mode.name)
                    put("macro", b.macroId ?: JSONObject.NULL)
                    put("opacity", b.opacity.coerceIn(0.2f, 1f).toDouble())
                    put("label", b.label?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                    put("enabled", b.enabled)
                    put("repeatStartDelay", b.repeatStartDelayMs.coerceIn(0L, MAX_REPEAT_START_DELAY_MS))
                    put("repeatInterval", b.repeatIntervalMs.coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS))
                    put("repeatHold", clampRepeatHoldMs(b.repeatHoldMs, b.repeatIntervalMs))
                    put("repeatRadius", b.repeatRadiusPct.coerceIn(0, 100))
                    put("repeatTriggerMode", b.repeatTriggerMode.name)
                    put("name", b.name?.takeIf { it.isNotBlank() }?.take(40) ?: JSONObject.NULL)
                })
            }
        })
        root.put("macros", JSONArray().also { arr ->
            c.macros.forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("repeat", m.repeat)
                    put("trimIdle", m.trimIdle)
                    put("speed", (if (m.speed.isFinite()) m.speed.coerceIn(1f, 5f) else 1f).toDouble())
                    put("steps", JSONArray().also { sa ->
                        m.steps.forEach { s ->
                            sa.put(JSONObject().apply {
                                put("a", s.action.name)
                                put("p", s.pointer)
                                put("x", s.x.toDouble())
                                put("y", s.y.toDouble())
                                put("d", s.delayMs)
                            })
                        }
                    })
                })
            }
        })
        return root.toString()
    }

    fun decode(s: String?): MappingConfig {
        val empty = MappingConfig(false, emptyList(), emptyList(), lockPositions = false)
        if (s.isNullOrBlank()) return empty
        return try {
            val root = JSONObject(s)
            val buttons = root.optJSONArray("buttons")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    MapButton(
                        id = o.getString("id"),
                        x = fraction(o.getDouble("x")),
                        y = fraction(o.getDouble("y")),
                        size = o.optDouble("size", 0.5).toFloat().coerceIn(0.2f, 1f),
                        targetX = fraction(o.getDouble("tx")),
                        targetY = fraction(o.getDouble("ty")),
                        mode = runCatching { ButtonMode.valueOf(o.getString("mode")) }
                            .getOrDefault(ButtonMode.TAP),
                        macroId = if (o.isNull("macro")) null else o.getString("macro"),
                        opacity = o.optDouble("opacity", 0.85).toFloat().coerceIn(0.2f, 1f),
                        label = if (o.isNull("label")) null else o.optString("label").takeIf { it.isNotBlank() },
                        enabled = o.optBoolean("enabled", true),
                        repeatStartDelayMs = o.optLong("repeatStartDelay", DEFAULT_REPEAT_START_DELAY_MS).coerceIn(0L, MAX_REPEAT_START_DELAY_MS),
                        repeatIntervalMs = o.optLong("repeatInterval", DEFAULT_REPEAT_INTERVAL_MS).coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS),
                        repeatHoldMs = clampRepeatHoldMs(o.optLong("repeatHold", DEFAULT_REPEAT_HOLD_MS), o.optLong("repeatInterval", DEFAULT_REPEAT_INTERVAL_MS)),
                        repeatRadiusPct = o.optInt("repeatRadius", DEFAULT_REPEAT_RADIUS_PCT).coerceIn(0, 100),
                        repeatTriggerMode = runCatching {
                            RepeatTriggerMode.valueOf(o.optString("repeatTriggerMode", DEFAULT_REPEAT_TRIGGER_MODE.name))
                        }.getOrDefault(DEFAULT_REPEAT_TRIGGER_MODE),
                        name = if (o.isNull("name")) null else o.optString("name").trim().take(40).takeIf { it.isNotBlank() }
                    )
                }
            }.orEmpty()
            val macros = root.optJSONArray("macros")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val steps = o.optJSONArray("steps")?.let { sa ->
                        (0 until sa.length()).map { j ->
                            val so = sa.getJSONObject(j)
                            MacroStep(
                                action = StepAction.valueOf(so.getString("a")),
                                pointer = so.getInt("p"),
                                x = fraction(so.getDouble("x")),
                                y = fraction(so.getDouble("y")),
                                delayMs = so.getLong("d").coerceAtLeast(0L)
                            )
                        }
                    }.orEmpty()
                    val rawSpeed = o.optDouble("speed", 1.0).toFloat()
                    val speed = (if (rawSpeed.isFinite()) rawSpeed else 1f).coerceIn(1f, 5f)
                    Macro(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        steps = steps,
                        repeat = o.optBoolean("repeat", false),
                        trimIdle = o.optBoolean("trimIdle", true),
                        speed = speed
                    )
                }
            }.orEmpty()
            MappingConfig(
                enabled = root.optBoolean("enabled", false),
                buttons = buttons,
                macros = macros,
                lockPositions = root.optBoolean("lock", false)
            )
        } catch (_: JSONException) {
            empty
        } catch (_: IllegalArgumentException) {
            empty
        }
    }
}

object MappingStore {
    private const val PREFS = "gamedeck_mapping"
    private const val KEY = "config"

    fun load(context: Context): MappingConfig =
        MappingJson.decode(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        )

    fun save(context: Context, c: MappingConfig) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, MappingJson.encode(c)).apply()
    }
}

data class PresetPayload(
    val macros: List<Macro>,
    val buttons: List<MapButton>
)

data class ImportSummary(
    val macroCount: Int,
    val addedButtons: Int,
    val droppedButtons: Int
)

object MappingPresetCodec {
    private const val PREFIX = "LUMINA-MACRO:1:"
    private const val MAX_INPUT_CHARS = 65_536
    private const val MAX_DECOMPRESSED_BYTES = 262_144
    private const val MAX_IMPORT_MACROS = 24
    private const val MAX_STEPS_PER_MACRO = 2_000
    private const val MAX_NAME_LEN = 40

    fun encodeFull(config: MappingConfig): String =
        encodePayload(config.macros, config.buttons)

    fun encodeSingle(macro: Macro, boundButton: MapButton?): String =
        encodePayload(listOf(macro), listOfNotNull(boundButton))

    fun encodeSingleJson(macro: Macro, boundButton: MapButton?): String =
        buildPayloadJson(listOf(macro), listOfNotNull(boundButton)).toString(2)

    private fun encodePayload(macros: List<Macro>, buttons: List<MapButton>): String {
        val root = buildPayloadJson(macros, buttons)
        val rawBytes = root.toString().toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(rawBytes) }
        val encoded = Base64.encodeToString(
            bos.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$PREFIX$encoded"
    }

    private fun buildPayloadJson(macros: List<Macro>, buttons: List<MapButton>): JSONObject =
        JSONObject().apply {
            put("v", 1)
            put("macros", JSONArray().also { arr ->
                macros.forEach { m ->
                    arr.put(JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name.trim().take(MAX_NAME_LEN).ifEmpty { "Macro" })
                        put("repeat", m.repeat)
                        put("trimIdle", m.trimIdle)
                        put("speed", (if (m.speed.isFinite()) m.speed.coerceIn(1f, 5f) else 1f).toDouble())
                        put("steps", JSONArray().also { sa ->
                            m.steps.take(MAX_STEPS_PER_MACRO).forEach { s ->
                                sa.put(JSONObject().apply {
                                    put("a", s.action.name)
                                    put("p", s.pointer)
                                    put("x", s.x.coerceIn(0f, 1f).toDouble())
                                    put("y", s.y.coerceIn(0f, 1f).toDouble())
                                    put("d", s.delayMs.coerceAtLeast(0L))
                                })
                            }
                        })
                    })
                }
            })
            put("buttons", JSONArray().also { arr ->
                buttons.forEach { b ->
                    arr.put(JSONObject().apply {
                        put("id", b.id)
                        put("x", b.x.coerceIn(0f, 1f).toDouble())
                        put("y", b.y.coerceIn(0f, 1f).toDouble())
                        put("size", b.size.coerceIn(0.2f, 1f).toDouble())
                        put("tx", b.targetX.coerceIn(0f, 1f).toDouble())
                        put("ty", b.targetY.coerceIn(0f, 1f).toDouble())
                        put("mode", b.mode.name)
                        put("macro", b.macroId ?: JSONObject.NULL)
                        put("opacity", b.opacity.coerceIn(0.2f, 1f).toDouble())
                        put("label", b.label?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                        put("enabled", b.enabled)
                        put("repeatStartDelay", b.repeatStartDelayMs.coerceIn(0L, MAX_REPEAT_START_DELAY_MS))
                        put("repeatInterval", b.repeatIntervalMs.coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS))
                        put("repeatHold", clampRepeatHoldMs(b.repeatHoldMs, b.repeatIntervalMs))
                        put("repeatRadius", b.repeatRadiusPct.coerceIn(0, 100))
                        put("repeatTriggerMode", b.repeatTriggerMode.name)
                        put("name", b.name?.takeIf { it.isNotBlank() }?.take(MAX_NAME_LEN) ?: JSONObject.NULL)
                    })
                }
            })
        }

    fun decode(rawInput: String): Result<PresetPayload> = runCatching {
        val trimmed = rawInput.trim()
        require(trimmed.isNotEmpty()) { "Kode preset kosong" }
        require(trimmed.length <= MAX_INPUT_CHARS) { "Kode preset terlalu panjang" }

        val jsonText = when {
            trimmed.startsWith(PREFIX) -> {
                val payload = trimmed.removePrefix(PREFIX).trim()
                val compressed = Base64.decode(
                    payload,
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
                )
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                GZIPInputStream(ByteArrayInputStream(compressed)).use { gz ->
                    while (true) {
                        val read = gz.read(buf)
                        if (read <= 0) break
                        total += read
                        require(total <= MAX_DECOMPRESSED_BYTES) { "Data preset terlalu besar" }
                        out.write(buf, 0, read)
                    }
                }
                out.toString(Charsets.UTF_8.name())
            }
            trimmed.startsWith("{") -> trimmed
            else -> throw IllegalArgumentException("Format kode preset tidak dikenali")
        }

        val root = JSONObject(jsonText)
        val macros = root.optJSONArray("macros")?.let { arr ->
            require(arr.length() <= MAX_IMPORT_MACROS) { "Terlalu banyak makro dalam preset" }
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val stepsArr = o.optJSONArray("steps")
                val steps = if (stepsArr != null) {
                    require(stepsArr.length() <= MAX_STEPS_PER_MACRO) { "Langkah makro melebihi batas" }
                    (0 until stepsArr.length()).mapNotNull { j ->
                        val so = stepsArr.getJSONObject(j)
                        val act = runCatching { StepAction.valueOf(so.getString("a")) }.getOrNull()
                            ?: return@mapNotNull null
                        MacroStep(
                            action = act,
                            pointer = so.optInt("p", 0).coerceIn(0, 15),
                            x = so.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                            y = so.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                            delayMs = so.optLong("d", 0L).coerceAtLeast(0L)
                        )
                    }
                } else {
                    emptyList()
                }
                val rawSpeed = o.optDouble("speed", 1.0).toFloat()
                val speed = (if (rawSpeed.isFinite()) rawSpeed else 1f).coerceIn(1f, 5f)
                val cleanName = o.optString("name", "Macro").trim().take(MAX_NAME_LEN).ifEmpty { "Macro" }
                Macro(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = cleanName,
                    steps = steps,
                    repeat = o.optBoolean("repeat", false),
                    trimIdle = o.optBoolean("trimIdle", true),
                    speed = speed
                )
            }
        }.orEmpty()

        val buttons = root.optJSONArray("buttons")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MapButton(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    x = o.optDouble("x", 0.86).toFloat().coerceIn(0f, 1f),
                    y = o.optDouble("y", 0.4).toFloat().coerceIn(0f, 1f),
                    size = o.optDouble("size", 0.45).toFloat().coerceIn(0.2f, 1f),
                    targetX = o.optDouble("tx", 0.62).toFloat().coerceIn(0f, 1f),
                    targetY = o.optDouble("ty", 0.4).toFloat().coerceIn(0f, 1f),
                    mode = runCatching { ButtonMode.valueOf(o.optString("mode", "TAP")) }
                        .getOrDefault(ButtonMode.TAP),
                    macroId = if (o.isNull("macro")) null else o.optString("macro").takeIf { it.isNotBlank() },
                    opacity = o.optDouble("opacity", 0.85).toFloat().coerceIn(0.2f, 1f),
                    label = if (o.isNull("label")) null else o.optString("label").takeIf { it.isNotBlank() }?.take(6),
                    enabled = o.optBoolean("enabled", true),
                    repeatStartDelayMs = o.optLong("repeatStartDelay", DEFAULT_REPEAT_START_DELAY_MS).coerceIn(0L, MAX_REPEAT_START_DELAY_MS),
                    repeatIntervalMs = o.optLong("repeatInterval", DEFAULT_REPEAT_INTERVAL_MS).coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS),
                    repeatHoldMs = clampRepeatHoldMs(o.optLong("repeatHold", DEFAULT_REPEAT_HOLD_MS), o.optLong("repeatInterval", DEFAULT_REPEAT_INTERVAL_MS)),
                    repeatRadiusPct = o.optInt("repeatRadius", DEFAULT_REPEAT_RADIUS_PCT).coerceIn(0, 100),
                    repeatTriggerMode = runCatching {
                        RepeatTriggerMode.valueOf(o.optString("repeatTriggerMode", DEFAULT_REPEAT_TRIGGER_MODE.name))
                    }.getOrDefault(DEFAULT_REPEAT_TRIGGER_MODE),
                    name = if (o.isNull("name")) null else o.optString("name").trim().take(MAX_NAME_LEN).takeIf { it.isNotBlank() }
                )
            }
        }.orEmpty()

        require(macros.isNotEmpty() || buttons.isNotEmpty()) { "Preset tidak berisi makro atau tombol" }
        PresetPayload(macros = macros, buttons = buttons)
    }

    fun applyImport(
        current: MappingConfig,
        payload: PresetPayload,
        replaceAll: Boolean
    ): Pair<MappingConfig, ImportSummary> {
        val idMap = HashMap<String, String>()
        val newMacros = payload.macros.map { m ->
            val newId = UUID.randomUUID().toString()
            idMap[m.id] = newId
            m.copy(id = newId)
        }
        val validOldIds = payload.macros.map { it.id }.toSet()
        val mappedButtons = payload.buttons.map { b ->
            val remappedMacro = b.macroId?.let { oldId ->
                idMap[oldId] ?: if (oldId in validOldIds) null else null
            }
            b.copy(id = UUID.randomUUID().toString(), macroId = remappedMacro)
        }.filter { it.mode != ButtonMode.MACRO || it.macroId != null }

        return if (replaceAll) {
            val kept = mappedButtons.take(MAX_BUTTONS)
            current.copy(macros = newMacros, buttons = kept) to ImportSummary(
                macroCount = newMacros.size,
                addedButtons = kept.size,
                droppedButtons = mappedButtons.size - kept.size
            )
        } else {
            val slotsLeft = (MAX_BUTTONS - current.buttons.size).coerceAtLeast(0)
            val kept = mappedButtons.take(slotsLeft)
            current.copy(
                macros = current.macros + newMacros,
                buttons = current.buttons + kept
            ) to ImportSummary(
                macroCount = newMacros.size,
                addedButtons = kept.size,
                droppedButtons = mappedButtons.size - kept.size
            )
        }
    }
}
