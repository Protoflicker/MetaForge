package com.example.metaforge.data.local

import com.example.metaforge.core.util.sizedPicture
import com.example.metaforge.domain.model.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class HeroMetaJsonRoot(val data: List<HeroMetaJsonEntry> = emptyList())

@Serializable
data class HeroMetaJsonEntry(
    @SerialName("hero_name") val heroName: String = "",
    @SerialName("mlid") val mlid: String = "0",
    @SerialName("portrait") val portrait: String = "",
    @SerialName("laning") val laning: List<String> = emptyList(),
    @SerialName("class") val heroClass: String = "",
    @SerialName("speciality") val speciality: List<String> = emptyList(),
    @SerialName("counters") val counters: List<HeroRelationJson> = emptyList(),
    @SerialName("synergies") val synergies: List<HeroRelationJson> = emptyList()
)

@Serializable
data class HeroRelationJson(
    @SerialName("heroid") val heroId: Int = 0,
    @SerialName("heroname") val heroName: String = ""
)

object HeroMetaRepository {

    /** Longest list of match-ups kept per hero. */
    private const val MATCHUPS = 10

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    /** The hero-meta JSON without the parts this app never reads (skills, lore, ...): 1 MB becomes about 60 KB. */
    fun trim(jsonString: String): String {
        val root = json.decodeFromString<HeroMetaJsonRoot>(jsonString)
        val used = root.data.filter { it.isHero() }.map { e ->
            e.copy(
                counters = e.counters.map { it.copy(heroName = "") },
                synergies = e.synergies.map { it.copy(heroName = "") }
            )
        }
        require(used.isNotEmpty()) { "The hero list is empty" }
        return json.encodeToString(HeroMetaJsonRoot.serializer(), HeroMetaJsonRoot(used))
    }

    /**
     * Builds the full [HeroMetaEntry] list, strongest hero first.
     *
     * @param jsonString hero-meta JSON from GitHub: class, speciality, counters and synergies
     * @param rankDataMap map of heroId → [HeroRankData] from the Rone Arena API. Tiers and
     *   statistics come from here only. A hero that is missing in it stays unrated.
     * @param roster heroes as the Rone Arena API lists them. It knows new heroes months
     *   before the JSON does, so its names, lanes and portraits win.
     */
    fun parseAndBuild(
        jsonString: String,
        rankDataMap: Map<Int, HeroRankData> = emptyMap(),
        roster: List<Hero> = emptyList()
    ): List<HeroMetaEntry> {
        val meta = json.decodeFromString<HeroMetaJsonRoot>(jsonString).data
            .filter { it.isHero() }
            .mapNotNull { e -> e.mlid.toIntOrNull()?.let { it to e } }
            .toMap()
        val listed = roster.filter { it.id > 0 && it.name.isNotBlank() }.associateBy { it.id }
        val names = LinkedHashMap<Int, String>()
        listed.values.forEach { names[it.id] = it.name }
        rankDataMap.values.forEach { if (it.heroName.isNotBlank()) names.getOrPut(it.heroId) { it.heroName } }
        meta.forEach { (id, e) -> names.getOrPut(id) { e.heroName } }

        val scores = rankDataMap.mapValues { score(it.value) }
        val tiers = computeDynamicTiers(scores)
        val matchups = Matchups(rankDataMap, meta)

        fun entry(id: Int, gain: Double? = null): HeroMatchupEntry? {
            val name = names[id] ?: return null
            return HeroMatchupEntry(id, name, tiers[id] ?: HeroTier.C, gain?.toFloat())
        }

        return names.map { (id, name) ->
            val hero = listed[id]
            val old = meta[id]
            val rates = rankDataMap[id]
            HeroMetaEntry(
                id = id,
                name = name,
                heroClass = hero?.role?.ifBlank { null } ?: old?.heroClass?.classNames().orEmpty(),
                lanes = hero?.lanes ?: old?.laning.orEmpty().flatMap { it.split(',', '/') }.mapNotNull(HeroLane::fromText).distinct(),
                speciality = old?.speciality.orEmpty(),
                portraitUrl = sizedPicture(hero?.imageUrl?.ifBlank { null } ?: old?.portrait.orEmpty()),
                tier = tiers[id] ?: HeroTier.C,
                overallScore = (scores[id] ?: 0.0).toFloat(),
                strongAgainst = matchups.beats(id).mapNotNull { entry(it.heroId, it.gain) }.take(MATCHUPS),
                weakAgainst = matchups.losesTo(id).mapNotNull { entry(it.heroId, it.gain) }.take(MATCHUPS),
                synergies = old?.synergies.orEmpty().mapNotNull { entry(it.heroId) }.take(MATCHUPS),
                winRate = rates?.winRate?.toFloat(),
                pickRate = rates?.pickRate?.toFloat(),
                banRate = rates?.banRate?.toFloat()
            )
        }.sortedWith(compareByDescending<HeroMetaEntry> { it.isRated }.thenByDescending { it.overallScore }.thenBy { it.name })
    }

    /**
     * Who beats whom. Measured match-ups come first, then the lists of the hero-meta JSON
     * (`counters` in it = heroes that beat this hero), unless the measurement says the opposite.
     */
    private class Matchups(ranks: Map<Int, HeroRankData>, meta: Map<Int, HeroMetaJsonEntry>) {
        private val wins = ranks.mapValues { (_, hero) -> hero.bestAgainst.sortedByDescending { it.gain } }
        private val losses = HashMap<Int, MutableList<MeasuredGain>>().apply {
            wins.forEach { (winner, list) ->
                list.forEach { getOrPut(it.heroId) { mutableListOf() }.add(MeasuredGain(winner, -it.gain)) }
            }
        }
        private val listedLosses = meta.mapValues { (_, hero) -> hero.counters.map { it.heroId } }
        private val listedWins = HashMap<Int, MutableList<Int>>().apply {
            listedLosses.forEach { (loser, list) -> list.forEach { getOrPut(it) { mutableListOf() }.add(loser) } }
        }

        fun beats(id: Int) = join(wins[id].orEmpty(), losses[id].orEmpty(), listedWins[id].orEmpty())
        fun losesTo(id: Int) = join(losses[id].orEmpty().sortedBy { it.gain }, wins[id].orEmpty(), listedLosses[id].orEmpty())

        private fun join(measured: List<MeasuredGain>, opposite: List<MeasuredGain>, listed: List<Int>): List<Pick> {
            val known = (measured + opposite).map { it.heroId }.toSet()
            return measured.map { Pick(it.heroId, it.gain) } + listed.filter { it !in known }.distinct().map { Pick(it, null) }
        }
    }

    private class Pick(val heroId: Int, val gain: Double?)

    /** Composite score = winRate * 40 + banRate * 35 + pickRate * 25 */
    private fun score(data: HeroRankData): Double =
        data.winRate * 40.0 + data.banRate.coerceAtMost(1.0) * 35.0 + data.pickRate * 25.0

    /** Assigns tiers by percentile ranking of the composite score among all heroes. */
    private fun computeDynamicTiers(scores: Map<Int, Double>): Map<Int, HeroTier> {
        val sorted = scores.entries.sortedByDescending { it.value }
        return sorted.mapIndexed { index, (heroId, _) ->
            val percentile = (index.toFloat() / sorted.size) * 100f
            val tier = when {
                percentile < 5f  -> HeroTier.SS  // Top 5%
                percentile < 15f -> HeroTier.S   // Top 5–15%
                percentile < 35f -> HeroTier.A   // Top 15–35%
                percentile < 60f -> HeroTier.B   // Top 35–60%
                percentile < 85f -> HeroTier.C   // Top 60–85%
                else             -> HeroTier.D   // Bottom 15%
            }
            heroId to tier
        }.toMap()
    }

    private fun HeroMetaJsonEntry.isHero() =
        heroName.isNotBlank() && heroName != "None" && mlid.isNotBlank() && mlid != "0"

    /** "Tank/Support" and "tank, support" both become "Tank, Support". */
    private fun String.classNames(): String =
        split(',', '/').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ") { it.replaceFirstChar(Char::uppercase) }
}
