package com.example.metaforge.domain.model

/**
 * How strong a hero is right now. The colours are the ones steel takes when it is tempered,
 * from the hardest edge (straw) to the softest part (bare grey).
 */
enum class HeroTier(val label: String, val colorValue: Long, val description: String) {
    SS("SS", 0xFFF4D67EL, "Picked or banned in almost every draft"),
    S("S", 0xFFE38B48L, "Strong with nearly any team"),
    A("A", 0xFFAE5FC4L, "Reliable, wins more than it loses"),
    B("B", 0xFF5B6FE8L, "Fine when the team suits it"),
    C("C", 0xFF74A9DCL, "Needs the right match-up"),
    D("D", 0xFF8C9AA8L, "Struggles at the moment")
}

data class HeroMatchupEntry(
    val id: Int,
    val name: String,
    val tier: HeroTier,
    /** Change in win rate against or beside this hero (0.05 = five points). Null when it was not measured. */
    val gain: Float? = null
)

data class HeroMetaEntry(
    val id: Int,
    val name: String,
    val heroClass: String,
    val lanes: List<HeroLane>,
    val speciality: List<String>,
    val portraitUrl: String,
    val tier: HeroTier,
    /** What the tiers are cut from: win rate, bans and picks weighed together. */
    val overallScore: Float,
    val strongAgainst: List<HeroMatchupEntry>,
    val weakAgainst: List<HeroMatchupEntry>,
    val synergies: List<HeroMatchupEntry>,
    /** Real win rate from API (0.0–1.0), null if unavailable */
    val winRate: Float? = null,
    /** Real pick/appearance rate from API (0.0–1.0), null if unavailable */
    val pickRate: Float? = null,
    /** Real ban rate from API (0.0–1.0), null if unavailable */
    val banRate: Float? = null
) {
    /** A hero nobody has figures for yet has no tier to show. */
    val isRated: Boolean get() = winRate != null
}

data class RankStats(
    val rank: RankTier,
    val winRate: Float,
    val pickRate: Float,
    val banRate: Float
)

enum class StatType { WIN_RATE, PICK_RATE, BAN_RATE }

/** The ranks the statistics service splits its figures by. */
enum class RankTier(val label: String, val apiName: String) {
    EPIC("Epic", "epic"),
    LEGEND("Legend", "legend"),
    MYTHIC("Mythic", "mythic"),
    HONOR("Mythical Honor", "honor"),
    GLORY("Mythical Glory", "glory");

    companion object {
        fun fromLabel(label: String): RankTier = entries.firstOrNull { it.label == label } ?: MYTHIC
    }
}

enum class TimePeriod(val label: String, val days: Int) {
    LAST_3_DAYS("3 days", 3),
    LAST_7_DAYS("7 days", 7),
    LAST_30_DAYS("30 days", 30)
}

/** Whose matches, and how many days of them, a set of figures covers. */
data class StatsScope(
    val rank: RankTier = RankTier.MYTHIC,
    val period: TimePeriod = TimePeriod.LAST_7_DAYS
) {
    val key: String get() = "${rank.apiName}:${period.days}"
}

/** Raw rank statistics for a single hero, from the Rone Arena API. */
data class HeroRankData(
    val heroId: Int,
    val heroName: String,
    /** Win rate as a fraction 0.0–1.0 */
    val winRate: Double,
    /** Appearance/pick rate as a fraction 0.0–1.0 */
    val pickRate: Double,
    /** Ban rate as a fraction 0.0–1.0+ (can exceed 1.0 for multi-ban formats) */
    val banRate: Double,
    /** The heroes it does best against, with the measured gain in win rate. */
    val bestAgainst: List<MeasuredGain> = emptyList()
)

data class MeasuredGain(val heroId: Int, val gain: Double)

/** One day of a hero's rates. */
data class TrendPoint(val date: String, val winRate: Float, val pickRate: Float, val banRate: Float)

/** Measured match-ups of one hero: who it beats and who beats it. */
data class HeroMatchups(val beats: List<MeasuredGain>, val losesTo: List<MeasuredGain>)

/** Measured team-mates of one hero: with whom it wins more, and with whom less. */
data class HeroPartners(val good: List<MeasuredGain>, val bad: List<MeasuredGain>)

/** The large picture and the one-line story of a hero. */
data class HeroProfile(val artUrl: String, val story: String)
