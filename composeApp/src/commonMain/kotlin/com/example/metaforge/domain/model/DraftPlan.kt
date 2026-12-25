package com.example.metaforge.domain.model

import com.example.metaforge.domain.model.DraftPlace.Pick

/** How many friends play together. Ranked matches know no party of four. */
enum class Party(val label: String, val size: Int) {
    SOLO("Solo", 1), DUO("Duo", 2), TRIO("Trio", 3), SQUAD("Squad", 5);

    companion object {
        fun of(size: Int): Party = entries.firstOrNull { it.size == size } ?: SOLO
    }
}

/** What a draft depends on besides the heroes. The page before the draft asks for all of it. */
data class DraftPlan(
    val rank: String = "Mythic",
    val party: Party = Party.SOLO,
    /** The team that picks first is on the blue side, the other one on the red side. */
    val isFirstPick: Boolean = true,
    /** The places of the player and their friends in the team, 0..4. The one that was said last stands at the end. */
    val seats: Set<Int> = emptySet(),
    /** The lanes they play, in the same order. None of them stands for any lane. */
    val lanes: Set<HeroLane> = emptySet(),
    /** Bans per team, see [bansIn]. */
    val banCount: Int = bansIn(rank)
) {
    /** Everybody in the party has a place. */
    val isReady: Boolean get() = seats.size == party.size

    /** The next draft: rank, party and lanes stay, the places are dealt again. */
    fun again() = copy(seats = if (party == Party.SQUAD) Everyone else emptySet(), isFirstPick = true)

    fun withRank(rank: String) = copy(rank = rank, banCount = bansIn(rank))

    /** A smaller party keeps what was said last. A squad has the whole team, so there is nothing to choose. */
    fun withParty(party: Party) = when {
        party == this.party -> this
        party == Party.SQUAD -> copy(party = party, seats = Everyone, lanes = emptySet())
        this.party == Party.SQUAD -> copy(party = party, seats = emptySet())
        else -> copy(party = party, seats = seats.newest(party.size), lanes = lanes.newest(party.size))
    }

    /** Takes a place or gives it back. When the party has all of its places, the oldest one goes. */
    fun withSeat(seat: Int) = when {
        party == Party.SQUAD -> this
        seat in seats -> copy(seats = seats - seat)
        else -> copy(seats = (seats + seat).newest(party.size))
    }

    /** The same for a lane. Null stands for any lane. */
    fun withLane(lane: HeroLane?) = when {
        party == Party.SQUAD -> this
        lane == null -> copy(lanes = emptySet())
        lane in lanes -> copy(lanes = lanes - lane)
        else -> copy(lanes = (lanes + lane).newest(party.size))
    }

    /** One of the party's places. A squad has them all, so none of them stands out. */
    fun isOwn(place: DraftPlace?): Boolean = place is Pick && place.isAlly && place.index in seats && party != Party.SQUAD

    companion object {
        /** The ranks a draft can be set to; Honor and Glory draft like Mythic. */
        val Ranks = listOf("Epic", "Legend", "Mythic")
        private val Everyone = (0..4).toSet()

        fun bansIn(rank: String): Int = when (rank) {
            "Epic" -> 3
            "Legend" -> 4
            else -> 5
        }

        private fun <T> Set<T>.newest(count: Int): Set<T> = toList().takeLast(count).toSet()
    }
}
