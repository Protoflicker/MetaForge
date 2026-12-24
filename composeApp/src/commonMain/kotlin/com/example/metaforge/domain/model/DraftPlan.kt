package com.example.metaforge.domain.model

/** What a draft depends on besides the heroes. All of it has a default, so a draft can begin without a question. */
data class DraftPlan(
    val rank: String = "Mythic",
    val partySize: Int = 1,
    /** Own places in the team, 1..5. Empty as long as nobody said so, and when the whole team is playing together. */
    val picks: Set<Int> = emptySet(),
    val isFirstPick: Boolean = true,
    /** Own lanes. Empty stands for any lane. */
    val lanes: Set<HeroLane> = emptySet(),
    /** Bans per team, see [bansIn]. */
    val banCount: Int = bansIn(rank)
) {
    val isSquad: Boolean get() = partySize >= SQUAD
    /** The own places are not known yet, so any pick of the own team can be the player's. */
    val isPlaceOpen: Boolean get() = !isSquad && picks.size < partySize
    /** The own places as slots of the team, 0..4. */
    val ownSlots: Set<Int> get() = if (isSquad) (0..4).toSet() else picks.map { it - 1 }.toSet()

    /** The next draft: rank, party and lanes stay, the places are dealt again. */
    fun again() = copy(picks = emptySet(), isFirstPick = true)

    fun withRank(rank: String) = copy(rank = rank, banCount = bansIn(rank))

    /** A smaller party keeps the first of its places and lanes; five friends need neither. */
    fun withParty(size: Int) =
        if (size >= SQUAD) copy(partySize = SQUAD, picks = emptySet(), lanes = emptySet())
        else copy(partySize = size, picks = picks.take(size).toSet(), lanes = lanes.take(size).toSet())

    /** Takes a place or gives it back. When all are taken, the new one replaces the oldest. */
    fun withPlace(place: Int) = copy(picks = picks.toggled(place))
    fun withLane(lane: HeroLane) = copy(lanes = lanes.toggled(lane))

    private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else (this + value).toList().takeLast(partySize).toSet()

    companion object {
        const val SQUAD = 5
        /** The ranks a draft can be set to; Honor and Glory draft like Mythic. */
        val Ranks = listOf("Epic", "Legend", "Mythic")

        fun bansIn(rank: String): Int = when (rank) {
            "Epic" -> 3
            "Legend" -> 4
            else -> 5
        }
    }
}
