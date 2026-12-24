package com.example.metaforge.domain.model

/** What a draft depends on besides the heroes. All of it has a default, so a draft can begin without a question. */
data class DraftPlan(
    val rank: String = "Mythic",
    /** The player's own card in the team, 0..4. Null as long as nobody said so. */
    val seat: Int? = null,
    val isFirstPick: Boolean = true,
    /** The player's own lane. Null stands for any lane. */
    val lane: HeroLane? = null,
    /** Bans per team, see [bansIn]. */
    val banCount: Int = bansIn(rank)
) {
    /** The next draft: rank and lane stay, the seats are dealt again. */
    fun again() = copy(seat = null, isFirstPick = true)

    fun withRank(rank: String) = copy(rank = rank, banCount = bansIn(rank))

    companion object {
        /** The ranks a draft can be set to; Honor and Glory draft like Mythic. */
        val Ranks = listOf("Epic", "Legend", "Mythic")

        fun bansIn(rank: String): Int = when (rank) {
            "Epic" -> 3
            "Legend" -> 4
            else -> 5
        }
    }
}
