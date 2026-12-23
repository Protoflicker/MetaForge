package com.example.metaforge.data.repository

import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.domain.repository.HeroStatsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class DraftRepositoryImpl(
    private val prefs: DraftPreferences?,
    private val database: MetaForgeDatabaseWrapper,
    private val api: MLBBApiService,
    private val stats: HeroStatsRepository,
    private val heroMeta: HeroMetaFetcher,
    private val snapshot: HeroSnapshotSource
) : DraftRepository {

    /** The draft in progress. Phones close this app while the game is running, so every step is saved. */
    private data class Running(val plan: DraftPlan?, val state: DraftState)

    private val running = MutableStateFlow(Running(null, DraftState()))
    private val restoring = Mutex()
    private var restored = false
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    override fun getDraftState(): Flow<DraftState> = flow { restore(); emitAll(running.map { it.state }) }
    override fun getPlan(): Flow<DraftPlan?> = flow { restore(); emitAll(running.map { it.plan }) }

    /** The synced list, or the one that came with the app until there is one. */
    override fun getAllHeroes(): Flow<List<Hero>> =
        database.getAllHeroesFlow().map { list -> list.ifEmpty { snapshot.load().heroes.map { it.toHero() } } }

    override suspend fun setFirstPick(isFirstPick: Boolean) = change { it.copy(isUserFirstPick = isFirstPick) }

    override suspend fun setBanCountPerSide(count: Int) = change { it.copy(banCountPerSide = count.coerceIn(3, 5)) }

    override suspend fun setBansClosed(closed: Boolean) = change { it.copy(bansClosed = closed) }

    override suspend fun startDraft(plan: DraftPlan) {
        restore()
        running.value = Running(plan, DraftState(isUserFirstPick = plan.isFirstPick, banCountPerSide = plan.banCount.coerceIn(3, 5)))
        save()
    }

    override suspend fun updatePlan(plan: DraftPlan) {
        restore()
        running.update { it.copy(plan = plan) }
        save()
    }

    /**
     * Fetches everything the app keeps. The figures come first and have to work: without them
     * this throws, so that "last update" never claims more than it should.
     * The rest is best-effort, because an older hero list is still a good one.
     */
    override suspend fun syncHeroes() {
        val chosen = prefs?.getStatsScope()?.first() ?: StatsScope()
        stats.refresh(chosen, maxAgeMs = 60_000)
        prefs?.saveLastFetchedAt(Clock.System.now().toEpochMilliseconds())
        bestEffort { syncRoster() }
        bestEffort { heroMeta.refresh() }
        // The ranks a draft can be set to, so that suggestions work without a connection too.
        listOf(RankTier.MYTHIC, RankTier.LEGEND, RankTier.EPIC).map { StatsScope(it) }
            .filter { it != chosen }
            .forEach { scope -> bestEffort { stats.refresh(scope) } }
    }

    private suspend fun syncRoster() {
        val heroes = api.fetchHeroesPositions().data?.records.orEmpty().mapNotNull { record ->
            val id = record.data?.hero_id?.takeIf { it > 0 } ?: return@mapNotNull null
            val data = record.data.hero?.data ?: return@mapNotNull null
            val name = data.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lanes = data.laneTitles.mapNotNull(HeroLane::fromText).distinct().ifEmpty { listOf(HeroLane.MID_LANE) }
            Hero(
                id = id, name = name, lane = lanes.first(), role = data.classTitles.joinToString(", "),
                imageUrl = data.smallmap.orEmpty(), iconUrl = data.smallmap.orEmpty(), lanes = lanes
            )
        }
        if (heroes.isNotEmpty()) database.saveHeroes(heroes)
    }

    private suspend fun bestEffort(step: suspend () -> Unit) {
        try { step() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    override suspend fun pickHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) = change { state ->
        when {
            hero == null && isAlly -> state.removeAlly(slotIndex)
            hero == null -> state.removeEnemy(slotIndex)
            isAlly -> state.pickAlly(slotIndex, hero)
            else -> state.pickEnemy(slotIndex, hero)
        }
    }

    override suspend fun banHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) = change { state ->
        when {
            hero == null && isAlly -> state.removeAllyBan(slotIndex)
            hero == null -> state.removeEnemyBan(slotIndex)
            isAlly -> state.banAlly(slotIndex, hero)
            else -> state.banEnemy(slotIndex, hero)
        }
    }

    override suspend fun clearDraft() = change { it.resetAll() }

    // ── Keeping the draft ─────────────────────────────────────────────────────

    private suspend fun change(step: (DraftState) -> DraftState) {
        restore()
        val before = running.value
        val after = before.copy(state = step(before.state))
        if (after == before) return
        running.value = after
        save()
    }

    private suspend fun save() {
        val (plan, state) = running.value
        if (plan == null) return
        val saved = SavedDraft(
            rank = plan.rank, partySize = plan.partySize, picks = plan.picks.toList(), isFirstPick = plan.isFirstPick,
            lanes = plan.lanes.map { it.name }, banCount = plan.banCount, bansClosed = state.bansClosed,
            ally = state.allySlots.map { it?.saved() }, enemy = state.enemySlots.map { it?.saved() },
            allyBans = state.allyBans.map { it?.saved() }, enemyBans = state.enemyBans.map { it?.saved() }
        )
        bestEffort { prefs?.saveLastDraft(json.encodeToString(SavedDraft.serializer(), saved)) }
    }

    private suspend fun restore() {
        if (restored) return
        restoring.withLock {
            if (restored) return
            bestEffort {
                prefs?.getLastDraft()?.first()?.let { text ->
                    val s = json.decodeFromString(SavedDraft.serializer(), text)
                    val plan = DraftPlan(
                        rank = s.rank, partySize = s.partySize, picks = s.picks.toSet(), isFirstPick = s.isFirstPick,
                        lanes = s.lanes.mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }.toSet(),
                        banCount = s.banCount
                    )
                    val state = DraftState(
                        allySlots = s.ally.five(), enemySlots = s.enemy.five(), allyBans = s.allyBans.five(), enemyBans = s.enemyBans.five(),
                        isUserFirstPick = s.isFirstPick, banCountPerSide = s.banCount.coerceIn(3, 5), bansClosed = s.bansClosed
                    )
                    running.value = Running(plan, state)
                }
            }
            restored = true
        }
    }

    private fun List<SavedHero?>.five(): List<Hero?> = List(5) { getOrNull(it)?.toHero() }

    private fun Hero.saved() = SavedHero(id, name, lanes.map { it.name }, role, imageUrl, specialty)

    @Serializable
    private data class SavedDraft(
        val rank: String, val partySize: Int, val picks: List<Int>, val isFirstPick: Boolean, val lanes: List<String>, val banCount: Int,
        val bansClosed: Boolean = false,
        val ally: List<SavedHero?>, val enemy: List<SavedHero?>, val allyBans: List<SavedHero?>, val enemyBans: List<SavedHero?>
    )

    @Serializable
    private data class SavedHero(val id: Int, val name: String, val lanes: List<String>, val role: String = "", val picture: String = "", val specialty: String = "") {
        fun toHero(): Hero {
            val known = lanes.mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }.ifEmpty { listOf(HeroLane.MID_LANE) }
            return Hero(id = id, name = name, lane = known.first(), role = role, imageUrl = picture, iconUrl = picture, specialty = specialty, lanes = known)
        }
    }
}
