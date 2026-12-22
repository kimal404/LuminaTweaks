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

data class Macro(
    val id: String,
    val name: String,
    val steps: List<MacroStep>,
    val repeat: Boolean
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
                    Macro(o.getString("id"), o.getString("name"), steps, o.optBoolean("repeat", false))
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
