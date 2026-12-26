package com.example.metaforge.domain.usecase

import com.example.metaforge.core.util.asPercent
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import kotlin.math.abs

/** A hero worth banning or picking now, the best thing to say for it and, if there is one, the thing to say against it. */
data class Suggestion(val hero: HeroMetaEntry, val reason: String, val warning: String? = null)

/** One of the own heroes against the enemy's five. */
data class Verdict(val hero: HeroMetaEntry, val beats: List<Hero>, val losesTo: List<Hero>)

/** The enemy that is strong against most of the own heroes. */
data class Threat(val hero: HeroMetaEntry, val against: List<Hero>)

enum class Better { YOURS, THEIRS, EVEN }

data class DraftResult(val better: Better, val reasons: List<String>, val threat: Threat?, val own: List<Verdict>)

/**
 * What the figures say about a draft, in words a player uses.
 *
 * @param heroes every hero, strongest first
 * @param rank the rank the figures are from
 */
class DraftAdvisor(private val heroes: List<HeroMetaEntry>, private val rank: String) {

    private val byId = heroes.associateBy { it.id }

    // ── What to ban ───────────────────────────────────────────────────────────

    /** Free heroes for a ban, the best first. Bans are for the whole team, so no lane plays a part. */
    fun bans(state: DraftState, place: DraftPlace.Ban): List<HeroMetaEntry> {
        val taken = state.taken(place)
        val free = heroes.filter { it.isRated && it.id !in taken }
        // Whom the enemy bans is a guess, and the ban rate is the best one there is.
        return if (place.isAlly) free else free.sortedByDescending { it.banRate }
    }

    /** Whom the enemy probably takes. */
    fun expected(state: DraftState, place: DraftPlace.Pick): List<HeroMetaEntry> {
        val taken = state.taken(place)
        return heroes.filter { it.isRated && it.id !in taken }.sortedByDescending { it.pickRate }
    }

    /** The one thing to say about a hero before it goes to [place]. */
    fun about(hero: HeroMetaEntry, state: DraftState, place: DraftPlace, lanes: Set<HeroLane> = emptySet()): Suggestion {
        if (place is DraftPlace.Ban) return Suggestion(hero, if (hero.isRated) banReason(hero) else "No figures for this hero yet")
        // The enemy's heroes are looked at the same way, from the other side.
        val board = state.clear(place)
        val view = if (place.isAlly) View(board.allySlots.filterNotNull(), board.enemySlots.filterNotNull()) else View(board.enemySlots.filterNotNull(), board.allySlots.filterNotNull())
        return judge(hero, view, if (place.isAlly) lanes else emptySet(), place.isAlly).second
    }

    private fun banReason(hero: HeroMetaEntry): String {
        val bans = hero.banRate ?: 0f
        return if (bans >= 0.1f) "Banned in ${bans.asPercent(0)} of $rank matches" else winReason(hero)
    }

    private fun winReason(hero: HeroMetaEntry) = "Wins ${(hero.winRate ?: 0f).asPercent(0)} of its $rank matches"

    // ── What to pick ──────────────────────────────────────────────────────────

    /** The teams as one of them sees it. */
    private class View(val own: List<Hero>, val others: List<Hero>)

    /**
     * Free heroes for a place of the own team, the best first.
     *
     * @param lanes the lanes to choose for; without any, all the team has nobody for
     * @param kept lanes the player and their friends will take, so that a team-mate need not fill them
     */
    fun picks(state: DraftState, place: DraftPlace.Pick, lanes: Set<HeroLane> = emptySet(), kept: Set<HeroLane> = emptySet()): List<HeroMetaEntry> {
        val board = state.clear(place)
        val taken = board.taken()
        val allies = board.allySlots.filterNotNull()
        val enemies = board.enemySlots.filterNotNull()
        val open = openLanes(allies)
        val wanted = lanes.ifEmpty { (open - kept).ifEmpty { open }.toSet() }
        val view = View(allies, enemies)

        val free = heroes.filter { it.id !in taken }
        val (fitting, others) = free.partition { hero -> hero.lanes.any { it in wanted } }
        fun List<HeroMetaEntry>.ranked() = map { it to judge(it, view, lanes, isAlly = true).first }.sortedByDescending { it.second }.map { it.first }
        // Heroes for other lanes come after those that fit.
        return fitting.ranked() + others.ranked()
    }

    /** How much speaks for a hero, and the words for it. */
    private fun judge(hero: HeroMetaEntry, view: View, lanes: Set<HeroLane>, isAlly: Boolean): Pair<Int, Suggestion> {
        val beats = view.others.filter { hero.beats(it) }
        val losesTo = view.others.filter { it.beats(hero) }
        val worksWith = view.own.filter { ally -> hero.synergies.any { it.id == ally.id } }
        val fills = missingClasses(view.own).firstOrNull { it in hero.heroClass }
        val score = tierScore(hero.tier) + beats.size * 20 - losesTo.size * 15 + worksWith.size * 10 +
            (if (fills != null) 15 else 0) + (if (hero.lanes.firstOrNull() in lanes) 6 else 0)
        val your = if (isAlly) "" else "your "
        val reason = when {
            beats.isNotEmpty() -> "Strong against $your${beats.names()}"
            fills != null && isAlly -> "Your team has no ${fills.lowercase()} yet"
            worksWith.isNotEmpty() -> "Works well with ${worksWith.names()}"
            !hero.isRated -> "No figures for this hero yet"
            else -> strength(hero, lanes)
        }
        return score to Suggestion(hero, reason, if (losesTo.isEmpty()) null else "Weak against $your${losesTo.names()}")
    }

    private fun strength(hero: HeroMetaEntry, lanes: Set<HeroLane>): String {
        val lane = (lanes.firstOrNull { it in hero.lanes } ?: hero.lanes.firstOrNull())?.shortName
        return if ((hero.winRate ?: 0f) >= 0.5f || lane == null) winReason(hero) else "One of the strongest for $lane"
    }

    private fun tierScore(tier: HeroTier) = when (tier) {
        HeroTier.SS -> 100; HeroTier.S -> 80; HeroTier.A -> 60
        HeroTier.B -> 40; HeroTier.C -> 20; HeroTier.D -> 10
    }

    private fun lacks(team: String, heroes: List<Hero>, lanes: List<HeroLane>): String? {
        val classes = missingClasses(heroes).joinToString(" and ") { "no ${it.lowercase()}" }
        val open = if (lanes.isEmpty()) "" else "nobody for ${lanes.map { it.shortName }.listed("or")}"
        val parts = listOf(classes, open).filter { it.isNotEmpty() }
        return if (parts.isEmpty()) null else "$team has ${parts.joinToString(", and ")}."
    }

    /** Damage that armour doesn't stop comes from mages, and somebody has to stand in front. */
    private fun missingClasses(heroes: List<Hero>): List<String> =
        if (heroes.size < 2) emptyList() else listOf("Tank", "Mage").filter { role -> heroes.none { role in it.role } }

    /** The lanes out of [lanes] nobody is left for when every hero takes one it is played in. */
    fun openLanes(heroes: List<Hero>, lanes: Collection<HeroLane> = HeroLane.OnMap): List<HeroLane> {
        val taken = mutableMapOf<HeroLane, Hero>()
        // A hero may send another one to its second lane.
        fun place(hero: Hero, tried: MutableSet<HeroLane>): Boolean = hero.lanes.any { lane ->
            lane in lanes && tried.add(lane) && (taken[lane].let { it == null || place(it, tried) }).also { if (it) taken[lane] = hero }
        }
        heroes.forEach { place(it, mutableSetOf()) }
        return lanes.filter { it !in taken }
    }

    // ── How it ended ──────────────────────────────────────────────────────────

    /** Null as long as one of the teams is empty. */
    fun result(state: DraftState): DraftResult? {
        val allies = state.allySlots.filterNotNull()
        val enemies = state.enemySlots.filterNotNull()
        if (allies.isEmpty() || enemies.isEmpty()) return null

        val own = allies.mapNotNull { ally ->
            byId[ally.id]?.let { hero -> Verdict(hero, enemies.filter { hero.beats(it) }, enemies.filter { it.beats(hero) }) }
        }
        val threats = enemies.mapNotNull { enemy ->
            byId[enemy.id]?.let { hero -> Threat(hero, allies.filter { hero.beats(it) }) }
        }
        val wins = allies.averageWins() to enemies.averageWins()

        // Points of win rate, so that everything can be added up: what the heroes win on their own, what
        // each match-up changes, a little for partners, and something off for what a team lacks.
        val points = own.sumOf { it.hero.pointsAgainst(it.beats) } - threats.sumOf { it.hero.pointsAgainst(it.against) } +
            (if (wins.first != null && wins.second != null) (wins.first!! - wins.second!!) * 100.0 * 5 else 0.0) +
            allies.partners() - enemies.partners() - 3.0 * (allies.lackCount() - enemies.lackCount())
        val better = if (abs(points) < EVEN) Better.EVEN else if (points > 0) Better.YOURS else Better.THEIRS

        val reasons = listOfNotNull(
            matchupWords(own.count { it.beats.isNotEmpty() }, threats.count { it.against.isNotEmpty() }),
            winWords(wins.first, wins.second),
            lacks("Your team", allies, if (allies.size < 5) emptyList() else openLanes(allies))
                ?: lacks("The enemy", enemies, if (enemies.size < 5) emptyList() else openLanes(enemies)),
            gapWords(10 - allies.size - enemies.size)
        )
        val threat = threats.filter { it.against.isNotEmpty() }.maxWithOrNull(compareBy({ it.against.size }, { it.hero.overallScore }))
        return DraftResult(better, reasons, threat, own)
    }

    private fun matchupWords(own: Int, enemy: Int): String {
        fun are(count: Int) = if (count == 1) "is" else "are"
        return when {
            own == 0 && enemy == 0 -> "No hero here is known to be strong against another."
            enemy == 0 -> "${Count[own]} of your heroes ${are(own)} strong against theirs, none of theirs against yours."
            own == 0 -> "${Count[enemy]} of their heroes ${are(enemy)} strong against yours, none of yours against theirs."
            else -> "${Count[own]} of your heroes ${are(own)} strong against theirs, ${Count[enemy].lowercase()} of theirs against yours."
        }
    }

    private fun winWords(own: Float?, enemy: Float?): String? {
        if (own == null || enemy == null) return null
        return "In $rank your heroes win ${own.asPercent()} of their matches, theirs ${enemy.asPercent()}."
    }

    private fun gapWords(open: Int): String? = when (open) {
        0 -> null
        1 -> "One pick is missing, so this is a rough view."
        else -> "${Count.getOrElse(open) { "$open" }} picks are missing, so this is a rough view."
    }

    /** Null when not every hero has figures: an average without the new ones would say something else. */
    private fun List<Hero>.averageWins(): Float? {
        val rates = map { byId[it.id]?.winRate ?: return null }
        return rates.average().toFloat()
    }

    private fun List<Hero>.lackCount() = missingClasses(this).size + if (size < 5) 0 else openLanes(this).size

    private fun List<Hero>.partners(): Double =
        sumOf { hero -> count { other -> byId[hero.id]?.synergies.orEmpty().any { it.id == other.id } } } * 0.5

    private fun HeroMetaEntry.pointsAgainst(others: List<Hero>): Double =
        others.sumOf { other -> strongAgainst.firstOrNull { it.id == other.id }?.gain?.let { it * 100.0 } ?: TYPICAL_GAIN }

    // ── Who beats whom ────────────────────────────────────────────────────────

    private fun HeroMetaEntry.beats(other: Hero) = strongAgainst.any { it.id == other.id } || byId[other.id]?.weakAgainst.orEmpty().any { it.id == id }
    private fun Hero.beats(other: HeroMetaEntry) = other.weakAgainst.any { it.id == id } || byId[id]?.strongAgainst.orEmpty().any { it.id == other.id }

    private companion object {
        /** Nobody measured some of the match-ups; they count like an ordinary one. */
        const val TYPICAL_GAIN = 2.5
        /** Closer than this and neither draft looks better. */
        const val EVEN = 4.0
        val Count = listOf("None", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight")
    }
}

/** "Fanny", "Fanny and Ling", "Fanny, Ling and Saber" */
fun List<String>.listed(last: String = "and"): String =
    if (size < 2) joinToString("") else "${dropLast(1).joinToString(", ")} $last ${last()}"

/** Two names are enough for a reason. */
private fun List<Hero>.names() = take(2).map { it.name }.listed()
