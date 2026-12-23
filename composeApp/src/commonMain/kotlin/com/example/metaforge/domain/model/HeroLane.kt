package com.example.metaforge.domain.model

enum class HeroLane(val displayName: String) {
    EXP_LANE("EXP Lane"),
    GOLD_LANE("Gold Lane"),
    MID_LANE("Mid Lane"),
    JUNGLE("Jungle"),
    ROAM("Roam");

    companion object {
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
