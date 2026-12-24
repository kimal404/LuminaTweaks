package com.luminatweaks.gamedeck

import org.junit.Assert.assertEquals
import org.junit.Test

class MappingJsonTest {

    private val empty = MappingConfig(false, emptyList(), emptyList())

    @Test
    fun roundTripKeepsButtonsAndMacros() {
        val cfg = MappingConfig(
            enabled = true,
            buttons = listOf(
                MapButton("b1", 0.8f, 0.5f, 0.5f, 0.25f, 0.75f, ButtonMode.TURBO, null),
                MapButton("b2", 0.1f, 0.2f, 0.7f, 0.3f, 0.4f, ButtonMode.MACRO, "m1")
            ),
            macros = listOf(
                Macro(
                    "m1", "Combo",
                    listOf(
                        MacroStep(StepAction.DOWN, 0, 0.5f, 0.5f, 0L),
                        MacroStep(StepAction.UP, 0, 0.5f, 0.5f, 120L)
                    ),
                    repeat = true
                )
            ),
            lockPositions = true
        )
        assertEquals(cfg, MappingJson.decode(MappingJson.encode(cfg)))
    }

    @Test
    fun decodeInvalidReturnsEmptyDisabled() {
        assertEquals(empty, MappingJson.decode("{bad"))
        assertEquals(empty, MappingJson.decode(null))
    }

    @Test
    fun decodeClampsFractions() {
        val cfg = MappingConfig(
            true,
            listOf(MapButton("b", 1.7f, -0.2f, 0.5f, 2f, -1f, ButtonMode.TAP, null)),
            emptyList()
        )
        val b = MappingJson.decode(MappingJson.encode(cfg)).buttons.single()
        assertEquals(1f, b.x, 0f)
        assertEquals(0f, b.y, 0f)
        assertEquals(1f, b.targetX, 0f)
        assertEquals(0f, b.targetY, 0f)
    }

    @Test
    fun roundTripKeepsTrimIdleAndSpeed() {
        val cfg = MappingConfig(
            enabled = true,
            buttons = emptyList(),
            macros = listOf(
                Macro(
                    id = "m1",
                    name = "Fast Swap",
                    steps = listOf(
                        MacroStep(StepAction.DOWN, 0, 0.2f, 0.3f, 0L),
                        MacroStep(StepAction.UP, 0, 0.2f, 0.3f, 80L)
                    ),
                    repeat = false,
                    trimIdle = false,
                    speed = 3f
                )
            )
        )
        assertEquals(cfg, MappingJson.decode(MappingJson.encode(cfg)))
    }

    @Test
    fun decodeLegacyMacroDefaultsTrimIdleAndSpeed() {
        val legacy = """
            {
              "enabled": true,
              "buttons": [],
              "macros": [
                {
                  "id": "m-old",
                  "name": "Legacy",
                  "repeat": false,
                  "steps": [
                    {"a": "DOWN", "p": 0, "x": 0.5, "y": 0.5, "d": 0},
                    {"a": "UP", "p": 0, "x": 0.5, "y": 0.5, "d": 100}
                  ]
                }
              ]
            }
        """.trimIndent()
        val macro = MappingJson.decode(legacy).macros.single()
        assertEquals(true, macro.trimIdle)
        assertEquals(1f, macro.speed, 0f)
    }

    @Test
    fun decodeClampsInvalidSpeed() {
        fun decodeSpeed(rawSpeed: String): Float {
            val json = """
                {
                  "enabled": true,
                  "buttons": [],
                  "macros": [
                    {"id": "m", "name": "S", "repeat": false, "speed": $rawSpeed, "steps": []}
                  ]
                }
            """.trimIndent()
            return MappingJson.decode(json).macros.single().speed
        }
        assertEquals(1f, decodeSpeed("0"), 0f)
        assertEquals(1f, decodeSpeed("-2"), 0f)
        assertEquals(5f, decodeSpeed("99"), 0f)
    }

    @Test
    fun roundTripKeepsRepeatTapFieldsAndTriggerMode() {
        val cfg = MappingConfig(
            enabled = true,
            buttons = listOf(
                MapButton(
                    id = "r1",
                    x = 0.8f,
                    y = 0.5f,
                    size = 0.5f,
                    targetX = 0.3f,
                    targetY = 0.4f,
                    mode = ButtonMode.TURBO,
                    macroId = null,
                    repeatStartDelayMs = 150L,
                    repeatIntervalMs = 80L,
                    repeatHoldMs = 25L,
                    repeatRadiusPct = 40,
                    repeatTriggerMode = RepeatTriggerMode.TOGGLE
                )
            ),
            macros = emptyList()
        )
        assertEquals(cfg, MappingJson.decode(MappingJson.encode(cfg)))
    }

    @Test
    fun decodeLegacyButtonDefaultsRepeatTriggerModeToToggle() {
        val legacy = """
            {
              "enabled": true,
              "buttons": [
                {"id": "b-old", "x": 0.5, "y": 0.5, "size": 0.5, "tx": 0.5, "ty": 0.5, "mode": "TURBO", "macro": null}
              ],
              "macros": []
            }
        """.trimIndent()
        val btn = MappingJson.decode(legacy).buttons.single()
        assertEquals(RepeatTriggerMode.TOGGLE, btn.repeatTriggerMode)
        assertEquals(DEFAULT_REPEAT_INTERVAL_MS, btn.repeatIntervalMs)
        assertEquals(DEFAULT_REPEAT_HOLD_MS, btn.repeatHoldMs)
    }

    @Test
    fun clampRepeatHoldEnforcesMinimumGap() {
        assertEquals(20L, clampRepeatHoldMs(holdMs = 50L, intervalMs = 30L))
        assertEquals(38L, clampRepeatHoldMs(holdMs = 38L, intervalMs = 82L))
        assertEquals(MIN_REPEAT_HOLD_MS, clampRepeatHoldMs(holdMs = 0L, intervalMs = 82L))
    }

    @Test
    fun nextScheduledRepeatTickSkipsMissedTicksWhenStalled() {
        assertEquals(2L, nextScheduledRepeatTick(startMs = 1000L, nowMs = 1170L, periodMs = 80L, holdMs = 25L, currentTick = 2L))
        assertEquals(5L, nextScheduledRepeatTick(startMs = 1000L, nowMs = 1350L, periodMs = 80L, holdMs = 25L, currentTick = 2L))
    }

    @Test
    fun presetJsonRoundTripsRepeatTriggerMode() {
        for (mode in RepeatTriggerMode.entries) {
            val b = MapButton("b", 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, ButtonMode.TURBO, null, repeatTriggerMode = mode)
            val m = Macro("m", "M", emptyList(), false)
            val json = MappingPresetCodec.encodeSingleJson(m, b)
            val out = MappingPresetCodec.decode(json).getOrThrow()
            assertEquals(mode, out.buttons.single().repeatTriggerMode)
        }
    }
}
