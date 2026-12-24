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

class DraftViewModel(
    private val repository: DraftRepository,
    private val heroMetaService: HeroMetaService
) : ViewModel(), DraftActions {

    /** What belongs to this screen and not to the draft itself. */
    private data class Own(
        /** The place the player pointed at: an open one to fill, or a filled one to change. */
        val chosen: DraftPlace? = null,
        /** The hero in the glowing card that is not confirmed yet. */
        val preview: Int? = null,
        val tab: HeroTab = HeroTab.BEST,
        val query: String = ""
    )

    /** The heroes with the figures of one rank. */
    private class Heroes(rank: String, strongest: List<HeroMetaEntry>) {
        val byId = strongest.associateBy { it.id }
        /** The game has them in this order when no filter is on. */
        val byNumber = strongest.sortedBy { it.id }
        val advisor = DraftAdvisor(strongest, rank)
    }

    private val own = MutableStateFlow(Own())
    private var watching: Job? = null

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

    /** Where the next hero goes: the place that was pointed at, else the next one in the order of the game. */
    private fun target(plan: DraftPlan, board: DraftState, chosen: DraftPlace?): DraftPlace? {
        if (chosen != null && (chosen !is Ban || chosen.index < board.banCountPerSide)) return chosen
        if (board.isBanPhase) return board.nextBan()
        val turn = board.turn()
        // The own pick needs thinking, a team-mate's only has to be entered.
        return turn.firstOrNull { it.isAlly && it.index == plan.seat } ?: turn.firstOrNull()
    }

    private fun arrange(draft: Draft, own: Own, heroes: Heroes): DraftUiState.Ready {
        val (plan, board) = draft
        val target = target(plan, board, own.chosen)
        val taken = board.taken(target)
        val lane = plan.lane.takeIf { target is Pick && target.isAlly && target.index == plan.seat }
        val best = when {
            target == null -> emptyList()
            target is Ban -> heroes.advisor.bans(board, target)
            target is Pick && target.isAlly -> heroes.advisor.picks(board, target, lane)
            else -> heroes.advisor.expected(board, target as Pick)
        }
        return DraftUiState.Ready(
            plan = plan,
            board = board,
            target = target,
            tab = own.tab,
            listed = when {
                own.query.isNotBlank() -> heroes.byNumber.searchByName(own.query) { it.name }
                own.tab == HeroTab.BEST -> best
                own.tab.lane != null -> heroes.byNumber.filter { own.tab.lane in it.lanes }
                else -> heroes.byNumber
            },
            starred = if (target?.isAlly == true) best.take(STARS).map { it.id }.toSet() else emptySet(),
            preview = target?.let { place ->
                own.preview?.takeIf { it !in taken && it != board.heroAt(place)?.id }?.let(heroes.byId::get)?.let { heroes.advisor.about(it, board, place, lane) }
            },
            query = own.query,
            taken = taken,
            way = when {
                target == null -> null
                board.heroAt(target) != null -> Way.CLEAR
                target is Ban -> Way.TO_PICKS.takeIf { board.isBanPhase }
                else -> Way.SKIP
            },
            canUndo = draft.canUndo,
            canLetGo = own.chosen != null || own.preview != null,
            heroes = heroes.byId,
            result = if (target == null) heroes.advisor.result(board) else null
        )
    }

    private val ready get() = _uiState.value as? DraftUiState.Ready

    // ── On the board ──────────────────────────────────────────────────────────

    /** Points at a place: the next hero goes there, whatever is in it now. The same place again lets go of it. */
    override fun touch(place: DraftPlace) = own.update { it.copy(chosen = if (place == it.chosen) null else place) }

    /** Lets go of the hero, then of the place that was pointed at. */
    override fun letGo() = own.update { if (it.preview != null) it.copy(preview = null) else it.copy(chosen = null) }

    override fun sayFirst(isAlly: Boolean) = changePlan { it.copy(isFirstPick = isAlly) }

    /** The player's own card, 0..4, or null for none of them. */
    override fun saySeat(seat: Int?) = changePlan { it.copy(seat = seat) }

    override fun sayLane(lane: HeroLane?) = changePlan { it.copy(lane = lane) }

    override fun sayRank(rank: String) = changePlan { it.withRank(rank) }

    private fun changePlan(change: (DraftPlan) -> DraftPlan) {
        viewModelScope.launch { repository.changePlan(change) }
    }

    // ── Finding a hero ────────────────────────────────────────────────────────

    override fun show(tab: HeroTab) = own.update { it.copy(tab = tab, query = "") }

    override fun search(query: String) = own.update { it.copy(query = query) }

    /** Shows the hero in the glowing card. */
    override fun point(hero: HeroMetaEntry) {
        val state = ready ?: return
        if (state.target != null && hero.id !in state.taken) own.update { it.copy(preview = hero.id) }
    }

    /** The first tap shows the hero in the glowing card, the second one confirms it. */
    override fun tap(hero: HeroMetaEntry) = if (own.value.preview == hero.id) confirm() else point(hero)

    // ── The buttons ───────────────────────────────────────────────────────────

    override fun confirm() {
        val state = ready ?: return
        val hero = own.value.preview?.let(state.heroes::get) ?: return
        val chosen = own.value.chosen
        own.update { Own(tab = it.tab) }
        // The place is looked up on the board as it is then. The screen may still show the one before.
        viewModelScope.launch {
            repository.step { board -> target(state.plan, board, chosen)?.let { board.put(it, hero.toHero()) } ?: board }
        }
    }

    override fun undo() {
        own.update { Own(tab = it.tab) }
        viewModelScope.launch { repository.undo() }
    }

    override fun goOn() {
        val state = ready ?: return
        val target = state.target ?: return
        own.update { Own(tab = it.tab) }
        viewModelScope.launch {
            when (state.way) {
                Way.TO_PICKS -> repository.step { it.copy(bansClosed = true) }
                Way.CLEAR -> repository.step { it.clear(target) }
                Way.SKIP -> repository.step { it.pass(listOf(target as Pick)) }
                null -> Unit
            }
        }
    }

    override fun startNew() {
        own.value = Own()
        viewModelScope.launch { repository.startDraft() }
    }

    private suspend fun quietly(step: suspend () -> Unit) {
        try { step() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    private companion object {
        /** So many are recommended. */
        const val STARS = 3
    }
}
