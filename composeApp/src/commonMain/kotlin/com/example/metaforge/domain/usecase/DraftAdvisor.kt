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

    /** The strongest heroes that are still free. Bans are for the whole team, so no lane plays a part. */
    fun bans(state: DraftState): List<Suggestion> {
        val taken = state.taken()
        return heroes.filter { it.isRated && it.id !in taken }.take(SUGGESTIONS).map { Suggestion(it, banReason(it)) }
    }

    private fun banReason(hero: HeroMetaEntry): String {
        val bans = hero.banRate ?: 0f
        return if (bans >= 0.1f) "Banned in ${bans.asPercent(0)} of $rank matches" else winReason(hero)
    }

    private fun winReason(hero: HeroMetaEntry) = "Wins ${(hero.winRate ?: 0f).asPercent(0)} of its $rank matches"

    // ── What to pick ──────────────────────────────────────────────────────────

    /**
     * The best heroes for the player.
     *
     * @param lanes the lanes to choose from; when empty, the ones the team has nobody for
     */
    fun picks(state: DraftState, lanes: Set<HeroLane>, changing: DraftPlace? = null): List<Suggestion> {
        val board = if (changing != null) state.clear(changing) else state
        val taken = board.taken()
        val allies = board.allySlots.filterNotNull()
        val enemies = board.enemySlots.filterNotNull()
        val missing = missingClasses(allies)
        val wanted = lanes.ifEmpty { openLanes(allies).toSet() }

        val free = heroes.filter { it.id !in taken }
        val best = free.filter { hero -> hero.lanes.any { it in wanted } }.ifEmpty { free }.map { hero ->
            val beats = enemies.filter { hero.beats(it) }
            val losesTo = enemies.filter { it.beats(hero) }
            val worksWith = allies.filter { ally -> hero.synergies.any { it.id == ally.id } }
            val fills = missing.firstOrNull { it in hero.heroClass }
            val score = tierScore(hero.tier) + beats.size * 20 - losesTo.size * 15 + worksWith.size * 10 +
                (if (fills != null) 15 else 0) + (if (hero.lanes.firstOrNull() in lanes) 6 else 0)
            val reason = when {
                beats.isNotEmpty() -> "Strong against ${beats.names()}"
                fills != null -> "Your team has no ${fills.lowercase()} yet"
                worksWith.isNotEmpty() -> "Works well with ${worksWith.names()}"
                else -> null
            }
            Triple(score, hero, reason to if (losesTo.isEmpty()) null else "Weak against ${losesTo.names()}")
        }.sortedByDescending { it.first }.take(SUGGESTIONS)
        // Three times the same sentence would say nothing.
        var saysBanned = false
        return best.map { (_, hero, words) ->
            val (reason, warning) = words
            val isOftenBanned = !saysBanned && (hero.banRate ?: 0f) >= 0.2f
            if (reason == null && isOftenBanned) saysBanned = true
            Suggestion(hero, reason ?: if (isOftenBanned) "Often banned, and still free" else strength(hero, lanes), warning)
        }
    }

    private fun strength(hero: HeroMetaEntry, lanes: Set<HeroLane>): String {
        val lane = (lanes.firstOrNull { it in hero.lanes } ?: hero.lanes.firstOrNull())?.shortName
        return if ((hero.winRate ?: 0f) >= 0.5f || lane == null) winReason(hero) else "One of the strongest for $lane"
    }

    private fun tierScore(tier: HeroTier) = when (tier) {
        HeroTier.SS -> 100; HeroTier.S -> 80; HeroTier.A -> 60
        HeroTier.B -> 40; HeroTier.C -> 20; HeroTier.D -> 10
    }

    /** What the own team still lacks, null as long as that is no news. [own] lanes are the player's own business. */
    fun needs(state: DraftState, own: Set<HeroLane>): String? {
        val allies = state.allySlots.filterNotNull()
        if (allies.size < 2) return null
        return lacks("Your team", allies, openLanes(allies) - own, " yet")
    }

    private fun lacks(team: String, heroes: List<Hero>, lanes: List<HeroLane>, end: String = ""): String? {
        val classes = missingClasses(heroes).joinToString(" and ") { "no ${it.lowercase()}" }
        val open = if (lanes.isEmpty()) "" else "nobody for ${lanes.map { it.shortName }.listed("or")}"
        val parts = listOf(classes, open).filter { it.isNotEmpty() }
        return if (parts.isEmpty()) null else "$team has ${parts.joinToString(", and ")}$end."
    }

    /** Damage that armour doesn't stop comes from mages, and somebody has to stand in front. */
    private fun missingClasses(heroes: List<Hero>): List<String> =
        if (heroes.size < 2) emptyList() else listOf("Tank", "Mage").filter { role -> heroes.none { role in it.role } }

    /** The lanes nobody is left for when every hero takes one it is played in. */
    private fun openLanes(heroes: List<Hero>): List<HeroLane> {
        val taken = mutableMapOf<HeroLane, Hero>()
        // A hero may send another one to its second lane.
        fun place(hero: Hero, tried: MutableSet<HeroLane>): Boolean = hero.lanes.any { lane ->
            tried.add(lane) && (taken[lane].let { it == null || place(it, tried) }).also { if (it) taken[lane] = hero }
        }
        heroes.forEach { place(it, mutableSetOf()) }
        return HeroLane.OnMap.filter { it !in taken }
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
        const val SUGGESTIONS = 3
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
