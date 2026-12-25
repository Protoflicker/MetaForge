package com.example.metaforge.domain.model

import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick

/** The board: who is banned and who picked whom. */
data class DraftState(
    val allySlots: List<Hero?> = Five,
    val enemySlots: List<Hero?> = Five,
    /** Both teams ban at the same time without seeing the other's bans, so the same hero can be in both rows. */
    val allyBans: List<Hero?> = Five,
    val enemyBans: List<Hero?> = Five,
    val isUserFirstPick: Boolean = true,
    val banCountPerSide: Int = 5,
    /** Players let bans run out, so the picks can begin although some bans are open. */
    val bansClosed: Boolean = false,
    /** Empty places the player does not want to be asked for. */
    val passed: Set<Pick> = emptySet()
) {
    val isBanPhase: Boolean get() = !bansClosed && nextBan() != null

    val allyCount: Int get() = allySlots.count { it != null }
    val enemyCount: Int get() = enemySlots.count { it != null }
    val picked: List<Hero> get() = (allySlots + enemySlots).filterNotNull()
    /** Heroes that are banned, each of them once. */
    val bans: List<Hero> get() = (allyBans.take(banCountPerSide) + enemyBans.take(banCountPerSide)).filterNotNull().distinctBy { it.id }
    val isEmpty: Boolean get() = picked.isEmpty() && bans.isEmpty()

    /** Nothing is left to ask for. A place that was passed over may still be empty. */
    val isComplete: Boolean get() = !isBanPhase && picked.isNotEmpty() && turn().isEmpty()

    fun heroAt(place: DraftPlace): Hero? = when (place) {
        is Ban -> (if (place.isAlly) allyBans else enemyBans).take(banCountPerSide).getOrNull(place.index)
        is Pick -> (if (place.isAlly) allySlots else enemySlots).getOrNull(place.index)
    }

    /**
     * The heroes [place] can't have: what is picked and banned, except its own hero, which it gives back.
     * A team may ban what the other one has banned already.
     */
    fun taken(place: DraftPlace? = null): Set<Int> {
        val banned = if (place is Ban) (if (place.isAlly) allyBans else enemyBans).take(banCountPerSide).filterNotNull() else bans
        return (picked + banned).map { it.id }.toSet() - setOfNotNull(place?.let(::heroAt)?.id)
    }

    // ── Bans ──────────────────────────────────────────────────────────────────

    /** Bans per team in the first of the two rounds. */
    private val firstRound: Int get() = when (banCountPerSide) { 3 -> 1; 4 -> 2; else -> 3 }

    /** The own team's bans of a round, then what the enemy turns out to have banned in it. */
    fun banOrder(): List<Ban> = listOf(0 until firstRound, firstRound until banCountPerSide)
        .flatMap { round -> listOf(true, false).flatMap { isAlly -> round.map { Ban(isAlly, it) } } }

    fun isSecondRound(ban: Ban): Boolean = ban.index >= firstRound

    /** The next open ban after the last one that was entered; the gaps before it come at the end. */
    fun nextBan(): Ban? {
        val order = banOrder()
        val reached = order.indexOfLast { heroAt(it) != null } + 1
        return (order.drop(reached) + order.take(reached)).firstOrNull { heroAt(it) == null }
    }

    // ── Picks ─────────────────────────────────────────────────────────────────

    /** The teams take turns: one pick, then two each, one at the end. */
    fun waves(): List<List<Pick>> {
        val left = mutableMapOf(true to 0, false to 0)
        return listOf(1, 2, 2, 2, 2, 1).mapIndexed { turn, size ->
            val isAlly = (turn % 2 == 0) == isUserFirstPick
            List(size) { Pick(isAlly, left.getValue(isAlly).also { left[isAlly] = it + 1 }) }
        }
    }

    /** When a place picks, 1..10. */
    fun turnOf(place: Pick): Int = waves().flatten().indexOf(place) + 1

    /** How far the game is: the last turn somebody entered a pick for. */
    private fun reached(waves: List<List<Pick>>): Int = waves.indexOfLast { wave -> wave.any { heroAt(it) != null } }.coerceAtLeast(0)

    /**
     * The places the teams fill now. Drafts are entered in a hurry and with gaps, so this goes on
     * from the last turn that has a pick, and only at the end returns to what was left out before.
     */
    fun turn(): List<Pick> {
        if (isBanPhase) return emptyList()
        val waves = waves()
        val reached = reached(waves)
        return (waves.drop(reached) + waves.take(reached)).map { wave -> wave.filter { heroAt(it) == null && it !in passed } }.firstOrNull { it.isNotEmpty() }.orEmpty()
    }

    // ── Changing ──────────────────────────────────────────────────────────────

    /** Puts a hero on a place, or changes the one that is there. Heroes that are taken stay where they are. A pick ends the bans. */
    fun put(place: DraftPlace, hero: Hero): DraftState =
        if (hero.id in taken(place) || (place is Ban && place.index >= banCountPerSide)) this
        else set(place, hero).let { if (place is Pick) it.copy(passed = passed - place, bansClosed = bansClosed || isBanPhase) else it }

    /** Takes a hero off the board. */
    fun clear(place: DraftPlace): DraftState = if (heroAt(place) == null) this else set(place, null)

    private fun set(place: DraftPlace, hero: Hero?): DraftState {
        fun List<Hero?>.with() = mapIndexed { i, old -> if (i == place.index) hero else old }
        return when (place) {
            is Ban -> if (place.isAlly) copy(allyBans = allyBans.with()) else copy(enemyBans = enemyBans.with())
            is Pick -> if (place.isAlly) copy(allySlots = allySlots.with()) else copy(enemySlots = enemySlots.with())
        }
    }

    /** Goes on without the heroes of these places. */
    fun pass(places: List<Pick>): DraftState = copy(passed = passed + places)

    private companion object {
        val Five: List<Hero?> = List(5) { null }
    }
}
