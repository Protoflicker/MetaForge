package com.example.metaforge.domain.model

/** @param shortName for buttons and other narrow places */
enum class HeroLane(val displayName: String, val shortName: String) {
    EXP_LANE("EXP Lane", "EXP"),
    GOLD_LANE("Gold Lane", "Gold"),
    MID_LANE("Mid Lane", "Mid"),
    JUNGLE("Jungle", "Jungle"),
    ROAM("Roam", "Roam");

    companion object {
        /** In the order they lie on the map, top to bottom. */
        val OnMap = listOf(EXP_LANE, JUNGLE, MID_LANE, ROAM, GOLD_LANE)

        /** In the order of the tabs in the game's draft. */
        val InDraft = listOf(EXP_LANE, GOLD_LANE, MID_LANE, ROAM, JUNGLE)

        /** Reads a lane out of any of the spellings the data sources use; null when it is none of them. */
        fun fromText(text: String): HeroLane? {
            val t = text.lowercase()
            return when {
                "exp" in t -> EXP_LANE
                "gold" in t -> GOLD_LANE
                "mid" in t -> MID_LANE
                "jungle" in t || "jng" in t -> JUNGLE
                "roam" in t || "support" in t -> ROAM
                else -> null
            }
        }
    }
}
