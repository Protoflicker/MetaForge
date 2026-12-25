package com.example.metaforge.data.repository

import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.Party
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.Draft
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.domain.repository.HeroStatsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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

    /** The board before a step, and its plan if another draft began then. */
    private data class Before(val state: DraftState, val plan: DraftPlan? = null)

    /** The draft in progress. Phones close this app while the game is running, so every step is saved. */
    private data class Running(
        val plan: DraftPlan = DraftPlan(),
        val state: DraftState = DraftState(),
        val history: List<Before> = emptyList(),
        val isStarted: Boolean = false
    )

    private val running = MutableStateFlow(Running())
    private val changing = Mutex()
    private var restored = false
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    override fun getDraft(): Flow<Draft> = flow {
        changing.withLock { restore() }
        emitAll(running.map { Draft(it.plan, it.state, it.history.isNotEmpty(), it.isStarted) })
    }

    /** The synced list, or the one that came with the app until there is one. */
    override fun getAllHeroes(): Flow<List<Hero>> =
        database.getAllHeroesFlow().map { list -> list.ifEmpty { snapshot.load().heroes.map { it.toHero() } } }

    override suspend fun startDraft(plan: DraftPlan) = change { old ->
        // A finished draft is done with. One that is still running can be had back.
        val history = if (old.state.isEmpty || old.state.isComplete) emptyList()
        else old.history + Before(old.state, old.plan)
        Running(plan, DraftState().following(plan), history, isStarted = true)
    }

    override suspend fun changePlan(change: (DraftPlan) -> DraftPlan) = change { old ->
        val plan = change(old.plan)
        old.copy(plan = plan, state = old.state.following(plan), isStarted = true)
    }

    override suspend fun step(change: (DraftState) -> DraftState) = change { old ->
        val state = change(old.state)
        if (state == old.state) old else Running(old.plan, state.following(old.plan), old.history + Before(old.state), isStarted = true)
    }

    override suspend fun undo() = change { old ->
        val before = old.history.lastOrNull() ?: return@change old
        // Only the start of another draft changed the plan.
        val plan = before.plan ?: old.plan
        old.copy(plan = plan, state = before.state.following(plan), history = old.history.dropLast(1))
    }

    /** Before the first draft: the rank whose figures the player looks at. */
    private suspend fun firstPlan(): DraftPlan {
        val rank = prefs?.getStatsScope()?.first()?.rank?.label
        return DraftPlan().withRank(rank?.takeIf { it in DraftPlan.Ranks } ?: DraftPlan().rank)
    }

    private fun DraftState.following(plan: DraftPlan) = copy(isUserFirstPick = plan.isFirstPick, banCountPerSide = plan.banCount.coerceIn(3, 5))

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

    // ── Keeping the draft ─────────────────────────────────────────────────────

    /** One change after the other: two quick taps must not both work with the same old board. */
    private suspend fun change(step: suspend (Running) -> Running) = changing.withLock {
        restore()
        val before = running.value
        val after = step(before).let { it.copy(history = it.history.takeLast(HISTORY)) }
        if (after != before) {
            running.value = after
            // Also when the screen that asked for it is closed in the meantime.
            withContext(NonCancellable) { bestEffort { prefs?.saveLastDraft(json.encodeToString(SavedDraft.serializer(), after.saved())) } }
        }
    }

    private suspend fun restore() {
        if (restored) return
        bestEffort { running.value = Running(firstPlan()) }
        bestEffort {
            prefs?.getLastDraft()?.first()?.let { running.value = json.decodeFromString(SavedDraft.serializer(), it).toRunning() }
        }
        restored = true
    }

    private fun Running.saved(): SavedDraft {
        val onBoard = state.picked + (state.allyBans + state.enemyBans).filterNotNull()
        val earlier = history.flatMap { it.state.picked + (it.state.allyBans + it.state.enemyBans).filterNotNull() }.distinctBy { it.id } - onBoard.toSet()
        return SavedDraft(
            rank = plan.rank, party = plan.party.size, picks = plan.seats.map { it + 1 }, isFirstPick = plan.isFirstPick,
            lanes = plan.lanes.map { it.name }, banCount = plan.banCount, bansClosed = state.bansClosed,
            ally = state.allySlots.map { it?.saved() }, enemy = state.enemySlots.map { it?.saved() },
            allyBans = state.allyBans.map { it?.saved() }, enemyBans = state.enemyBans.map { it?.saved() },
            passed = state.passed.map { it.number() },
            earlier = earlier.map { it.saved() },
            steps = history.map { before ->
                val old = before.state
                SavedStep(
                    picks = (old.allySlots + old.enemySlots).map { it?.id ?: 0 }, bans = (old.allyBans + old.enemyBans).map { it?.id ?: 0 },
                    bansClosed = old.bansClosed, passed = old.passed.map { it.number() }, plan = before.plan?.saved()
                )
            }
        )
    }

    private fun SavedDraft.toRunning(): Running {
        val plan = SavedPlan(rank, party ?: partySize ?: 1, picks, isFirstPick, lanes).toPlan()
        // Version 1.2 had one row for both teams and cut it after the fifth, also in ranks with fewer bans per team.
        val isOneRow = partySize != null && allyBans.drop(banCount).any { it != null }
        val (own, theirs) = if (isOneRow) (allyBans + enemyBans).filterNotNull().let { it.take(banCount) to it.drop(banCount) } else allyBans to enemyBans
        val state = DraftState(
            allySlots = ally.five(), enemySlots = enemy.five(),
            allyBans = own.five(), enemyBans = theirs.five(),
            bansClosed = bansClosed, passed = passed.map(::place).toSet()
        ).following(plan)
        val heroes = (ally + enemy + allyBans + enemyBans + earlier).filterNotNull().associate { it.id to it.toHero() }
        val history = steps.map { step ->
            val slots = List(10) { heroes[step.picks.getOrNull(it)] }
            val row = step.bans.map(heroes::get)
            // Ten numbers are five for each team; fewer are the one row of version 1.2.
            val cut = if (row.size == 10) 5 else banCount
            Before(
                DraftState(
                    allySlots = slots.take(5), enemySlots = slots.drop(5), allyBans = row.take(cut).filled(), enemyBans = row.drop(cut).filled(),
                    bansClosed = step.bansClosed, passed = step.passed.map(::place).toSet()
                ).following(plan),
                // Version 1.3 kept only what it changed.
                step.plan?.toPlan() ?: step.isFirstPick?.let { plan.copy(party = Party.SOLO, seats = step.own.orEmpty().map { seat -> seat - 1 }.toSet(), isFirstPick = it) }
            )
        }
        return Running(plan, state, history, isStarted = true)
    }

    /** The ten places as numbers: the own team 0..4, the enemy 5..9. */
    private fun DraftPlace.Pick.number() = if (isAlly) index else index + 5
    private fun place(number: Int) = DraftPlace.Pick(isAlly = number < 5, index = number % 5)

    private fun List<SavedHero?>.five(): List<Hero?> = map { it?.toHero() }.filled()
    private fun List<Hero?>.filled(): List<Hero?> = List(5) { getOrNull(it) }

    private fun DraftPlan.saved() = SavedPlan(rank, party.size, seats.map { it + 1 }, isFirstPick, lanes.map { it.name })

    private fun Hero.saved() = SavedHero(id, name, lanes.map { it.name }, role, imageUrl, specialty)

    @Serializable
    private data class SavedDraft(
        val rank: String, val picks: List<Int>, val isFirstPick: Boolean, val lanes: List<String>, val banCount: Int,
        /** Only versions up to 1.2 wrote it, and that is how to tell them. */
        val partySize: Int? = null,
        val party: Int? = null,
        val bansClosed: Boolean = false,
        val ally: List<SavedHero?>, val enemy: List<SavedHero?>, val allyBans: List<SavedHero?>, val enemyBans: List<SavedHero?>,
        val passed: List<Int> = emptyList(),
        val steps: List<SavedStep> = emptyList(),
        /** Heroes that are only in [steps] and not on the board any more. */
        val earlier: List<SavedHero> = emptyList()
    )

    /** The board before a step, heroes by their id, 0 for nobody. */
    @Serializable
    private data class SavedStep(
        val picks: List<Int>, val bans: List<Int> = emptyList(), val bansClosed: Boolean = false, val passed: List<Int> = emptyList(),
        val plan: SavedPlan? = null,
        /** Both only from version 1.3. */
        val own: List<Int>? = null, val isFirstPick: Boolean? = null
    )

    @Serializable
    private data class SavedPlan(val rank: String, val party: Int, val picks: List<Int>, val isFirstPick: Boolean, val lanes: List<String>) {
        fun toPlan(): DraftPlan {
            val start = DraftPlan(rank, isFirstPick = isFirstPick).withParty(Party.of(party))
            if (start.party == Party.SQUAD) return start
            return start.copy(
                seats = picks.map { it - 1 }.filter { it in 0..4 }.take(start.party.size).toSet(),
                lanes = lanes.mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }.take(start.party.size).toSet()
            )
        }
    }

    @Serializable
    private data class SavedHero(val id: Int, val name: String, val lanes: List<String>, val role: String = "", val picture: String = "", val specialty: String = "") {
        fun toHero(): Hero {
            val known = lanes.mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }.ifEmpty { listOf(HeroLane.MID_LANE) }
            return Hero(id = id, name = name, lane = known.first(), role = role, imageUrl = picture, iconUrl = picture, specialty = specialty, lanes = known)
        }
    }

    private companion object {
        /** Steps that can be taken back: more than a whole draft with its corrections. */
        const val HISTORY = 60
    }
}
