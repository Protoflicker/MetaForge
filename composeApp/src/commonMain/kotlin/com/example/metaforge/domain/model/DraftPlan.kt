package com.example.metaforge.domain.model

/** What the player chose before the draft began. */
data class DraftPlan(
    val rank: String = "Mythic",
    val partySize: Int = 1,
    /** Own pick positions, 1..5. Empty when the whole team is playing together. */
    val picks: Set<Int> = emptySet(),
    val isFirstPick: Boolean = true,
    val lanes: Set<HeroLane> = emptySet(),
    val banCount: Int = 5
)
