package com.luminatweaks.gamedeck

internal data class DeckWidgetSpec(
    val key: String,
    val mergeGroup: String?
)

internal sealed interface DeckFeedBlock {
    data class Single(val key: String) : DeckFeedBlock
    data class Merged(val mergeGroup: String, val keys: List<String>) : DeckFeedBlock
}

internal val DECK_WIDGET_SPECS: Map<String, DeckWidgetSpec> = mapOf(
    "telemetry" to DeckWidgetSpec("telemetry", mergeGroup = "core"),
    "profile" to DeckWidgetSpec("profile", mergeGroup = "core"),
    "refresh_rate" to DeckWidgetSpec("refresh_rate", mergeGroup = "core"),
    "music" to DeckWidgetSpec("music", mergeGroup = null),
    "charge_hold" to DeckWidgetSpec("charge_hold", mergeGroup = null),
    "fps_monitor" to DeckWidgetSpec("fps_monitor", mergeGroup = null),
    "screen_record" to DeckWidgetSpec("screen_record", mergeGroup = null),
    "fps_log" to DeckWidgetSpec("fps_log", mergeGroup = null),
    "sliders" to DeckWidgetSpec("sliders", mergeGroup = null)
)

internal fun buildDeckFeedBlocks(orderedEnabledKeys: List<String>): List<DeckFeedBlock> {
    if (orderedEnabledKeys.isEmpty()) return emptyList()
    val result = ArrayList<DeckFeedBlock>()
    var i = 0
    while (i < orderedEnabledKeys.size) {
        val key = orderedEnabledKeys[i]
        val group = DECK_WIDGET_SPECS[key]?.mergeGroup
        if (group == null) {
            result.add(DeckFeedBlock.Single(key))
            i++
            continue
        }
        val collected = ArrayList<String>()
        collected.add(key)
        var j = i + 1
        while (j < orderedEnabledKeys.size) {
            val nextKey = orderedEnabledKeys[j]
            if (DECK_WIDGET_SPECS[nextKey]?.mergeGroup == group) {
                collected.add(nextKey)
                j++
            } else {
                break
            }
        }
        if (collected.size > 1) {
            result.add(DeckFeedBlock.Merged(group, collected))
        } else {
            result.add(DeckFeedBlock.Single(key))
        }
        i = j
    }
    return result
}
