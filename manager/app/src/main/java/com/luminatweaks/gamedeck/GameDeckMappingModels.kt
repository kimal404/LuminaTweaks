package com.luminatweaks.gamedeck

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class ButtonMode { TAP, TURBO, MACRO }

enum class StepAction { DOWN, MOVE, UP }

data class MapButton(
    val id: String,
    val x: Float,
    val y: Float,
    val size: Float,
    val targetX: Float,
    val targetY: Float,
    val mode: ButtonMode,
    val macroId: String?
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
                        macroId = if (o.isNull("macro")) null else o.getString("macro")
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
