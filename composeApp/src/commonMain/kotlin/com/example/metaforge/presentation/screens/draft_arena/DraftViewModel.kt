package com.example.metaforge.presentation.screens.draft_arena

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.core.util.searchByName
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.toHero
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.Draft
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.domain.usecase.DraftAdvisor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

class DraftViewModel(
    private val repository: DraftRepository,
    private val heroMetaService: HeroMetaService,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : ViewModel(), DraftActions {

    /** What belongs to this screen and not to the draft itself. */
    private data class Own(
        /** The place the player pointed at: an open one to fill, or a filled one to change. */
        val chosen: DraftPlace? = null,
        /** The player looks at the bans while the picks are running. */
        val opensBans: Boolean = false,
        /** Lanes chosen for this one hero; null leaves it to the turn. */
        val lanes: Set<HeroLane>? = null,
        val query: String = ""
    )

    /** The heroes with the figures of one rank. */
    private class Heroes(val rank: String, val strongest: List<HeroMetaEntry>) {
        val byId = strongest.associateBy { it.id }
        val byName = strongest.sortedBy { it.name }
        val oftenBanned = strongest.filter { it.isRated }.sortedByDescending { it.banRate }.take(OFTEN)
        val oftenPicked = strongest.filter { it.isRated }.sortedByDescending { it.pickRate }.take(OFTEN)
        val advisor = DraftAdvisor(strongest, rank)
    }

    private val own = MutableStateFlow(Own())
    private var watching: Job? = null
    private var lastChoice = -PAUSE_MS

    private val _uiState = MutableStateFlow<DraftUiState>(DraftUiState.Loading)
    val uiState: StateFlow<DraftUiState> = _uiState.asStateFlow()

    init { watch() }

    fun retry() {
        _uiState.value = DraftUiState.Loading
        watch()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun watch() {
        watching?.cancel()
        watching = viewModelScope.launch {
            try {
                if (!repository.getDraft().first().isStarted) repository.startDraft()
                val heroes = repository.getDraft().map { it.plan.rank }.distinctUntilChanged().flatMapLatest(::heroes)
                combine(repository.getDraft(), own, heroes, ::arrange).collect { _uiState.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = DraftUiState.Error(e.message ?: "The heroes could not be loaded.")
            }
        }
    }

    /** The hero list, again whenever newer figures were stored. Once there is a list, a failure keeps it. */
    private fun heroes(rank: String): Flow<Heroes> = flow {
        val scope = StatsScope(RankTier.fromLabel(rank))
        viewModelScope.launch { quietly { heroMetaService.refresh(scope) } }
        heroMetaService.version.collect {
            try {
                emit(Heroes(rank, heroMetaService.getAllHeroes(scope)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is DraftUiState.Ready) throw e
            }
        }
    }

    private fun arrange(draft: Draft, own: Own, heroes: Heroes): DraftUiState.Ready {
        val (plan, state) = draft
        val showsBans = state.isBanPhase || own.opensBans
        val places = state.turn()
        val target = own.chosen?.takeIf { (it is Ban) == showsBans } ?: when {
            showsBans -> Ban(state.bans.size).takeIf { state.bans.size < state.banPlaces }
            // The own place comes before a team-mate's.
            else -> places.firstOrNull { it.isAlly && it.index in plan.ownSlots } ?: places.firstOrNull()
        }
        val changing = target?.takeIf { state.heroAt(it) != null }
        val turn = when {
            showsBans -> Turn.BANS
            target !is Pick -> Turn.OVER
            !target.isAlly -> Turn.ENEMY
            target.index in plan.ownSlots -> Turn.OWN
            plan.isPlaceOpen && changing == null -> Turn.MAYBE_OWN
            else -> Turn.TEAM
        }
        val isForMe = turn == Turn.OWN || turn == Turn.MAYBE_OWN
        val lanes = own.lanes ?: if (isForMe) openLanes(plan, state, changing) else emptySet()
        val result = if (turn == Turn.OVER) heroes.advisor.result(state) else null
        val words = draftWords(plan, state, turn, target, showsBans, result)
        return DraftUiState.Ready(
            plan = plan,
            board = state,
            turn = turn,
            title = words.title,
            hint = words.hint,
            target = target,
            showsBans = showsBans,
            way = when {
                changing != null -> Way.CLEAR
                showsBans -> Way.TO_PICKS
                turn == Turn.OVER -> Way.NEW_DRAFT
                else -> Way.SKIP
            },
            lanes = lanes,
            suggestions = when {
                isForMe -> heroes.advisor.picks(state, lanes, changing)
                turn == Turn.BANS && target != null && changing == null -> heroes.advisor.bans(state)
                else -> emptyList()
            },
            needs = if (isForMe) heroes.advisor.needs(state, plan.lanes) else null,
            often = when {
                lanes.isNotEmpty() || turn == Turn.OWN -> emptyList()
                turn == Turn.BANS -> heroes.oftenBanned
                else -> heroes.oftenPicked
            },
            listed = when {
                own.query.isNotBlank() -> heroes.byName.searchByName(own.query) { it.name }
                lanes.isNotEmpty() -> heroes.byName.filter { hero -> hero.lanes.any { it in lanes } }
                else -> heroes.byName
            },
            query = own.query,
            taken = state.taken(changing),
            canUndo = draft.canUndo,
            canLetGo = own.chosen != null || (own.opensBans && !state.isBanPhase),
            heroes = heroes.byId,
            result = result
        )
    }

    /** The own lanes nobody of the party picked a hero for yet. */
    private fun openLanes(plan: DraftPlan, state: DraftState, changing: DraftPlace?): Set<HeroLane> {
        val picked = plan.ownSlots.map { Pick(isAlly = true, index = it) }.filter { it != changing }.mapNotNull { state.heroAt(it)?.lane }
        return plan.lanes - picked.toSet()
    }

    private val ready get() = _uiState.value as? DraftUiState.Ready

    // ── On the board ──────────────────────────────────────────────────────────

    /** Points at a place: the next hero goes there, whatever is in it now. The same place again lets go of it. */
    override fun touch(place: DraftPlace) {
        val state = ready?.board ?: return
        // Bans have no order, so an empty place among them is as good as the next one.
        val isNext = place is Ban && state.heroAt(place) == null
        own.update { it.copy(chosen = if (isNext || place == it.chosen) null else place, lanes = null, query = "") }
    }

    /** This team is the one that picks now. Before the first pick it says which team begins. */
    override fun touchTeam(isAlly: Boolean) {
        val state = ready?.board ?: return
        if (state.picked.isEmpty()) changePlan { it.copy(isFirstPick = isAlly) }
        own.update { Own(chosen = if (state.picked.isEmpty()) null else state.nextOf(isAlly)) }
    }

    /** Lets go of the place that was pointed at, then of the bans. */
    override fun letGo() = own.update { if (it.chosen != null) it.copy(chosen = null, lanes = null) else Own() }

    override fun openBans() = own.update { Own(opensBans = true) }

    /** The own place in the team, 1..5. */
    override fun sayPlace(place: Int) {
        changePlan { it.withPlace(place) }
        own.update { it.copy(chosen = null) }
    }

    // ── Finding a hero ────────────────────────────────────────────────────────

    override fun search(query: String) = own.update { it.copy(query = query) }

    /** Shows one lane, or all of them for null or the same lane again. On the own turn it is remembered as the player's lane. */
    override fun chooseLane(lane: HeroLane?) {
        val state = ready ?: return
        own.update { it.copy(lanes = if (lane == null || state.lanes == setOf(lane)) emptySet() else setOf(lane)) }
        val isForMe = state.turn == Turn.OWN || state.turn == Turn.MAYBE_OWN
        if (lane != null && isForMe && !state.plan.isSquad) changePlan { if (lane in it.lanes) it else it.withLane(lane) }
    }

    /** Puts a hero on the lit place. Taking a [suggestion] on an own team's turn also says that the place is the player's. */
    override fun choose(hero: HeroMetaEntry, suggestion: Boolean) {
        val state = ready ?: return
        val place = state.target ?: return
        // The list changes with every hero. A second tap that came too quickly would hit a hero nobody meant.
        if (hero.id in state.taken || now() - lastChoice < PAUSE_MS) return
        lastChoice = now()
        val isMine = suggestion && state.turn == Turn.MAYBE_OWN && place is Pick
        own.update { Own(opensBans = it.opensBans) }
        viewModelScope.launch {
            repository.step(plan = { if (isMine) it.withPlace((place as Pick).index + 1) else it }) { it.put(place, hero.toHero()) }
        }
    }

    // ── The two buttons ───────────────────────────────────────────────────────

    override fun undo() {
        own.value = Own()
        viewModelScope.launch { repository.undo() }
    }

    override fun goOn() {
        val state = ready ?: return
        val target = state.target
        own.value = Own(opensBans = state.way == Way.CLEAR && own.value.opensBans)
        viewModelScope.launch {
            when (state.way) {
                Way.TO_PICKS -> repository.step { it.copy(bansClosed = it.bansClosed || it.isBanPhase) }
                Way.CLEAR -> if (target != null) repository.step { it.clear(target) }
                Way.NEW_DRAFT -> repository.startDraft()
                Way.SKIP -> if (target is Pick) repository.step { board ->
                    // Out of turn it was one place, in turn it is what the team still has open.
                    board.pass(if (target in board.turn()) board.turn() else listOf(target))
                }
            }
        }
    }

    // ── The set-up ────────────────────────────────────────────────────────────

    override fun changePlan(change: (DraftPlan) -> DraftPlan) {
        viewModelScope.launch { repository.changePlan(change) }
    }

    fun startOver() {
        own.value = Own()
        viewModelScope.launch { repository.startDraft() }
    }

    private suspend fun quietly(step: suspend () -> Unit) {
        try { step() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    private companion object {
        /** Heroes above the alphabet, two rows of them. */
        const val OFTEN = 10
        const val PAUSE_MS = 250L
    }
}
