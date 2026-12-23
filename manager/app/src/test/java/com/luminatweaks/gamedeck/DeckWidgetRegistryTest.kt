package com.luminatweaks.gamedeck

import org.junit.Assert.assertEquals
import org.junit.Test

class DeckWidgetRegistryTest {

    @Test
    fun defaultOrderMergesCoreAndQuickPills() {
        val blocks = buildDeckFeedBlocks(DEFAULT_DASHBOARD_WIDGET_ORDER)
        assertEquals(
            listOf(
                DeckFeedBlock.Merged("core", listOf("telemetry", "profile", "refresh_rate")),
                DeckFeedBlock.Single("music"),
                DeckFeedBlock.Merged("quick_pills", listOf("charge_hold", "fps_monitor")),
                DeckFeedBlock.Single("sliders")
            ),
            blocks
        )
    }

    @Test
    fun separatingCoreWidgetsSplitsMergeGroup() {
        val reordered = listOf("telemetry", "music", "profile", "refresh_rate", "sliders")
        val blocks = buildDeckFeedBlocks(reordered)
        assertEquals(
            listOf(
                DeckFeedBlock.Single("telemetry"),
                DeckFeedBlock.Single("music"),
                DeckFeedBlock.Merged("core", listOf("profile", "refresh_rate")),
                DeckFeedBlock.Single("sliders")
            ),
            blocks
        )
    }

    @Test
    fun disabledItemsCollapseSingletonGroupToSingle() {
        val blocks = buildDeckFeedBlocks(listOf("telemetry", "charge_hold"))
        assertEquals(
            listOf(
                DeckFeedBlock.Single("telemetry"),
                DeckFeedBlock.Single("charge_hold")
            ),
            blocks
        )
    }

    @Test
    fun emptyListProducesEmptyBlocks() {
        assertEquals(emptyList<DeckFeedBlock>(), buildDeckFeedBlocks(emptyList()))
    }
}
