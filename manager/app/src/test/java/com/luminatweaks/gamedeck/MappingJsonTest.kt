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
}
