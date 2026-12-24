package com.example.metaforge.domain.model

import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick

/** The board: who is banned and who picked whom. */
data class DraftState(
    val allySlots: List<Hero?> = List(5) { null },
    val enemySlots: List<Hero?> = List(5) { null },
    /** What both teams banned, in the order it was entered. They ban at the same time, and whose ban it was changes nothing afterwards. */
    val bans: List<Hero> = emptyList(),
    val isUserFirstPick: Boolean = true,
    val banCountPerSide: Int = 5,
    /** Players let bans run out, and both teams may ban the same hero, so the picks can begin although some bans are open. */
    val bansClosed: Boolean = false,
    /** Empty places the player does not want to be asked for. */
    val passed: Set<Pick> = emptySet()
) {
    val banPlaces: Int get() = banCountPerSide * 2
    val isBanPhase: Boolean get() = !bansClosed && bans.size < banPlaces

    val allyCount: Int get() = allySlots.count { it != null }
    val enemyCount: Int get() = enemySlots.count { it != null }
    val picked: List<Hero> get() = (allySlots + enemySlots).filterNotNull()
    val isEmpty: Boolean get() = picked.isEmpty() && bans.isEmpty()

    /** Nothing is left to ask for. A place that was passed over may still be empty. */
    val isComplete: Boolean get() = !isBanPhase && picked.isNotEmpty() && turn().isEmpty()

    fun heroAt(place: DraftPlace): Hero? = when (place) {
        is Ban -> bans.getOrNull(place.index)
        is Pick -> (if (place.isAlly) allySlots else enemySlots).getOrNull(place.index)
    }

    /** Banned or picked heroes can't be had any more, except by the place [changing], which gives its own back. */
    fun taken(changing: DraftPlace? = null): Set<Int> =
        (picked + bans).map { it.id }.toSet() - setOfNotNull(changing?.let(::heroAt)?.id)

    /** The teams take turns: one pick, then two each, one at the end. */
    fun waves(): List<List<Pick>> {
        val left = mutableMapOf(true to 0, false to 0)
        return listOf(1, 2, 2, 2, 2, 1).mapIndexed { turn, size ->
            val isAlly = (turn % 2 == 0) == isUserFirstPick
            List(size) { Pick(isAlly, left.getValue(isAlly).also { left[isAlly] = it + 1 }) }
        }
    }

    /** Position of a place among all ten picks, 1..10. */
    fun order(place: Pick): Int = waves().flatten().indexOf(place) + 1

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
        return (waves.drop(reached) + waves.take(reached)).map { wave -> wave.filter { isAsked(it) } }.firstOrNull { it.isNotEmpty() }.orEmpty()
    }

    /** The places of [turn] were left out earlier. */
    fun isTurnLate(): Boolean {
        val waves = waves()
        val first = turn().firstOrNull() ?: return false
        return waves.indexOfFirst { first in it } < reached(waves)
    }

    /** The next open place of a team, for when the other team is not the one that picks. */
    fun nextOf(isAlly: Boolean): Pick? {
        val waves = waves()
        val reached = reached(waves)
        val open = (waves.drop(reached) + waves.take(reached)).flatten().filter { it.isAlly == isAlly && heroAt(it) == null }
        return open.firstOrNull { isAsked(it) } ?: open.firstOrNull()
    }

    private fun isAsked(place: Pick) = heroAt(place) == null && place !in passed

    /** Puts a hero on a place, or changes the one that is there. Heroes that are taken stay where they are. */
    fun put(place: DraftPlace, hero: Hero): DraftState = when {
        hero.id in taken(place) -> this
        place is Ban && place.index < bans.size -> copy(bans = bans.replace(place.index, hero))
        place is Ban -> if (bans.size < banPlaces) copy(bans = bans + hero) else this
        place is Pick && place.isAlly -> copy(allySlots = allySlots.replace(place.index, hero), passed = passed - place)
        place is Pick -> copy(enemySlots = enemySlots.replace(place.index, hero), passed = passed - place)
        else -> this
    }

    /** Takes a hero off the board. */
    fun clear(place: DraftPlace): DraftState = when {
        heroAt(place) == null -> this
        place is Ban -> copy(bans = bans.filterIndexed { i, _ -> i != place.index })
        place is Pick && place.isAlly -> copy(allySlots = allySlots.replace(place.index, null))
        place is Pick -> copy(enemySlots = enemySlots.replace(place.index, null))
        else -> this
    }

    /** Goes on without the heroes of this turn. */
    fun pass(places: List<Pick>): DraftState = copy(passed = passed + places)

    private fun <T> List<T>.replace(index: Int, value: T): List<T> = mapIndexed { i, old -> if (i == index) value else old }
}
