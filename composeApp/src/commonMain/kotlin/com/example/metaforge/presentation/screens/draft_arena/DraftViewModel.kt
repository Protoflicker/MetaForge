package com.example.metaforge.presentation.screens.draft_arena

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.toHero
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMatchupEntry
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.DraftRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DraftViewModel(
    private val draftRepository: DraftRepository,
    private val heroMetaService: HeroMetaService
) : ViewModel() {

    /** What belongs to this screen and not to the draft itself. */
    private data class Own(
        val partySize: Int = 1,
        val picks: Set<Int> = setOf(1),
        val lanes: Set<HeroLane> = setOf(HeroLane.GOLD_LANE),
        /** The place the player pointed at; it counts as long as it is open. */
        val chosen: DraftSlot? = null,
        /** The team whose bans are being entered. */
        val bansOfAlly: Boolean = true,
        val selected: DraftSlot? = null,
        /** The list the player chose for this [situation]; the next situation starts with the fitting one again. */
        val showsAllHeroes: Boolean? = null,
        val situation: String = "",
        val steps: List<Step> = emptyList()
    )

    /** One step back. */
    private sealed interface Step {
        data class Put(val slot: DraftSlot, val before: Hero?) : Step
        data class Bans(val closedBefore: Boolean) : Step
    }

    private val own = MutableStateFlow(Own())
    private var scope = StatsScope()
    private var isUserFirstPick = true
    private var banCountPerSide = 5
    private var initialized = false
    private var observing: Job? = null

    private val _uiState = MutableStateFlow<DraftUiState>(DraftUiState.Loading)
    val uiState: StateFlow<DraftUiState> = _uiState.asStateFlow()

    /**
     * Initialise the draft once from navigation args.
     *
     * @param picks user-owned pick positions (1..5). Empty for Squad — recommendations
     *   then apply to every ally slot.
     * @param lanes preferred lanes, sized to [partySize]. Empty for Squad.
     * @param banCount per-side ban quota (3/4/5) derived from target tier.
     * @param rank the rank whose figures the suggestions use.
     */
    fun setupDraft(
        partySize: Int,
        picks: Set<Int>,
        isFirst: Boolean,
        lanes: Set<HeroLane>,
        banCount: Int,
        rank: RankTier = RankTier.MYTHIC
    ) {
        if (initialized) return
        initialized = true
        isUserFirstPick = isFirst
        banCountPerSide = banCount.coerceIn(3, 5)
        scope = StatsScope(rank)
        own.value = Own(partySize = partySize.coerceIn(1, 5), picks = picks, lanes = lanes)
        loadAndObserve()
    }

    /** Re-runs the load/observe pipeline; used by the Error state's retry action. */
    fun retry() {
        if (!initialized) return
        _uiState.value = DraftUiState.Loading
        loadAndObserve()
    }

    /** Mid-draft updaters (Duo/Trio): caps multi-select at partySize. */
    fun updateLanes(lanes: Set<HeroLane>) {
        own.update { it.copy(lanes = lanes.take(it.partySize).toSet()) }
        savePlan()
    }

    fun updatePickPositions(positions: Set<Int>) {
        own.update { it.copy(picks = positions.take(it.partySize).toSet(), chosen = null) }
        savePlan()
    }

    private fun savePlan() {
        viewModelScope.launch {
            val plan = draftRepository.getPlan().first() ?: return@launch
            draftRepository.updatePlan(plan.copy(picks = own.value.picks, lanes = own.value.lanes))
        }
    }

    private fun loadAndObserve() {
        observing?.cancel()
        observing = viewModelScope.launch {
            try {
                // Apply first-pick + banCount BEFORE collecting so the first emission
                // reflects the chosen tier instead of the default Mythic shape.
                draftRepository.setFirstPick(isUserFirstPick)
                draftRepository.setBanCountPerSide(banCountPerSide)
                launch { quietly { heroMetaService.refresh(scope) } }
                combine(draftRepository.getDraftState(), own, heroes()) { state, own, heroes -> ready(state, own, heroes) }
                    .collect { _uiState.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = DraftUiState.Error(e.message ?: "Failed to load heroes")
            }
        }
    }

    /** The hero list, again whenever newer figures were stored. Once there is a list, a failure keeps it. */
    private fun heroes(): Flow<List<HeroMetaEntry>> = flow {
        var known = false
        heroMetaService.version.collect {
            val list = try {
                heroMetaService.getAllHeroes(scope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (known) null else throw e
            }
            if (list != null) { known = true; emit(list) }
        }
    }

    private fun ready(state: DraftState, own: Own, heroes: List<HeroMetaEntry>): DraftUiState.Ready {
        val isSquad = own.partySize >= 5
        val ownSlots = if (isSquad) (0..4).toSet() else own.picks.map { it - 1 }.toSet()
        val activeOwnSlots = state.activePickSlots().filter { (isAlly, i) -> isAlly && i in ownSlots }
        val isUserTurn = state.isBanPhaseComplete && !state.isComplete && activeOwnSlots.isNotEmpty()
        val target = target(state, own, ownSlots)
        val banSuggestions = if (!state.isBanPhaseComplete) banSuggestions(state, heroes, target) else emptyList()
        val groups = if (isUserTurn) pickGroups(state, heroes, own.lanes, isSquad, activeOwnSlots.map { it.second }, own.picks) else emptyList()
        // The list that fits: suggestions for the own bans and picks, all heroes for what others do.
        val fitting = target != null && (!target.isAlly || (!target.isBan && target.index !in ownSlots))
        val byHand = own.showsAllHeroes.takeIf { own.situation == situation(target, ownSlots) }
        val byId = heroes.associateBy { it.id }
        return DraftUiState.Ready(
            draftState = state,
            isUserTurn = isUserTurn,
            banSuggestions = banSuggestions,
            pickSuggestionGroups = groups,
            turnMessage = turnMessage(state, target, ownSlots),
            currentPickPositions = own.picks,
            currentLanes = own.lanes,
            partySize = own.partySize,
            target = target,
            selected = own.selected?.takeIf { state.heroAt(it) != null },
            showsAllHeroes = (byHand ?: fitting) || (banSuggestions.isEmpty() && groups.none { it.targetSlotIndex != null }),
            canUndo = own.steps.isNotEmpty(),
            heroes = byId,
            verdicts = if (state.isComplete) verdicts(state, byId) else emptyList()
        )
    }

    // ─── Whose turn ──────────────────────────────────────────────────────────

    /** The place the next hero goes to: the one the player pointed at, otherwise the first open one, the own before a team-mate's. */
    private fun target(state: DraftState, own: Own, ownSlots: Set<Int>): DraftSlot? {
        own.chosen?.takeIf { isOpen(state, it) }?.let { return it }
        if (!state.isBanPhaseComplete) {
            val places = 0 until state.banCountPerSide
            return listOf(own.bansOfAlly, !own.bansOfAlly).firstNotNullOfOrNull { ally ->
                places.firstOrNull { state.canBan(it, ally) }?.let { DraftSlot(isBan = true, isAlly = ally, index = it) }
            }
        }
        val open = state.openPickSlots()
        val (isAlly, index) = open.firstOrNull { (isAlly, i) -> isAlly && i in ownSlots } ?: open.firstOrNull() ?: return null
        return DraftSlot(isBan = false, isAlly = isAlly, index = index)
    }

    private fun isOpen(state: DraftState, slot: DraftSlot): Boolean =
        if (slot.isBan) !state.isBanPhaseComplete && state.canBan(slot.index, slot.isAlly)
        else (slot.isAlly to slot.index) in state.openPickSlots()

    /** Whose hero comes next; the choice between the two lists holds as long as this stays the same. */
    private fun situation(target: DraftSlot?, ownSlots: Set<Int>): String = when {
        target == null -> "over"
        target.isBan -> if (target.isAlly) "own ban" else "enemy ban"
        !target.isAlly -> "enemy pick"
        target.index in ownSlots -> "own pick"
        else -> "team pick"
    }

    private fun turnMessage(state: DraftState, target: DraftSlot?, ownSlots: Set<Int>): String = when (situation(target, ownSlots)) {
        "own ban" -> "Your team bans"
        "enemy ban" -> "Enemy bans"
        "own pick" -> if (ownSlots.size == 5) state.getTurnMessage() else "Your pick"
        "team pick" -> "Your team picks"
        else -> state.getTurnMessage()
    }

    // ─── Ban suggestions ─────────────────────────────────────────────────────

    /**
     * Always lane-agnostic. Real ranked drafts ban the strongest meta threats
     * regardless of which lane the user plays — bans are a team-wide decision,
     * not a per-role preference.
     */
    private fun banSuggestions(state: DraftState, heroes: List<HeroMetaEntry>, target: DraftSlot?): List<HeroSuggestion> {
        val unavailable = unavailable(state, target)
        return heroes.filter { it.id !in unavailable }.map { hero ->
            val tierScore = tierScore(hero.tier)
            val banPriority = when (hero.tier) {
                HeroTier.SS -> 40; HeroTier.S -> 30; HeroTier.A -> 20
                HeroTier.B -> 10; HeroTier.C -> 5; HeroTier.D -> 0
            }
            val total = tierScore + banPriority
            HeroSuggestion(
                hero = hero, totalScore = total, tierScore = tierScore,
                counterBonus = banPriority, weaknessPenalty = 0, synergyBonus = 0,
                reasons = listOf("${hero.tier.label} tier — high ban priority"),
                warnings = emptyList()
            )
        }.sortedByDescending { it.totalScore }.take(SUGGESTIONS)
    }

    /**
     * Bans: the same team can't ban a hero twice, but both teams may ban the same one.
     * Picks: gone is whatever anyone picked or banned.
     */
    private fun unavailable(state: DraftState, target: DraftSlot?): Set<Int> = when {
        target?.isBan != true -> state.getAllPickedAndBannedHeroes()
        target.isAlly -> state.getAllPickedHeroes() + state.allyBans.filterNotNull()
        else -> state.getAllPickedHeroes() + state.enemyBans.filterNotNull()
    }.map { it.id }.toSet()

    // ─── Pick suggestion groups ──────────────────────────────────────────────

    /**
     * Solo/Duo/Trio: one group per preferred lane that ally hasn't covered yet.
     *   Once an ally hero is locked into a lane, that lane's group disappears
     *   so we never re-suggest a role the team already filled.
     *
     * Squad: meta-first. Every active ally slot gets a group whose candidates
     *   exclude any hero whose lanes are fully covered by:
     *     - lanes already locked in by [DraftState.allySlots], plus
     *     - the lane intended by previous slots in the same wave (so two
     *       simultaneously-active slots don't both top-pick Jungle).
     */
    private fun pickGroups(
        state: DraftState,
        heroes: List<HeroMetaEntry>,
        preferredLanes: Set<HeroLane>,
        isSquad: Boolean,
        activeAllyIndices: List<Int>,
        userPickPositions: Set<Int>
    ): List<PickSuggestionGroup> {
        val coveredLanes = state.allySlots.filterNotNull().map { it.lane }.toSet()

        return if (isSquad) {
            val excluded = coveredLanes.toMutableSet()
            // Skip slots already locked in this wave so a filled slot's group drops
            // out and the remaining slot(s) refresh against the newly-covered lanes.
            activeAllyIndices
                .filter { state.allySlots[it] == null }
                .map { slotIdx ->
                    val suggestions = laneSuggestions(state, heroes, lane = null, excludedLanes = excluded)
                    suggestions.firstOrNull()?.hero?.lanes
                        ?.firstOrNull { it !in excluded }
                        ?.let { excluded.add(it) }
                    PickSuggestionGroup(
                        label = "Slot ${slotIdx + 1}",
                        lane = null,
                        suggestions = suggestions,
                        targetSlotIndex = slotIdx
                    )
                }
        } else {
            // Pair user's pick positions with their preferred lanes by order so each
            // lane group knows which ally slot a click on its recommendation fills.
            //   Solo  picks={3}, lanes={Gold}            → Gold→slot 2
            //   Duo   picks={3,4}, lanes={Gold, ExpLane} → Gold→2, Exp→3
            val sortedPicks = userPickPositions.sorted().map { it - 1 }
            val laneToSlot = preferredLanes.toList().zip(sortedPicks).toMap()

            preferredLanes
                .filter { it !in coveredLanes }
                .map { lane ->
                    val mapped = laneToSlot[lane]
                    val target = mapped?.takeIf { it in activeAllyIndices && state.allySlots[it] == null }
                        ?: activeAllyIndices.firstOrNull { state.allySlots[it] == null }
                    PickSuggestionGroup(
                        label = lane.displayName,
                        lane = lane,
                        suggestions = laneSuggestions(state, heroes, lane),
                        targetSlotIndex = target
                    )
                }
        }
    }

    private fun laneSuggestions(
        state: DraftState,
        heroes: List<HeroMetaEntry>,
        lane: HeroLane?,
        excludedLanes: Set<HeroLane> = emptySet()
    ): List<HeroSuggestion> {
        val unavailable = state.getAllPickedAndBannedHeroes().map { it.id }.toSet()
        val allies = state.allySlots.filterNotNull()
        val enemies = state.enemySlots.filterNotNull()
        val banned = (state.allyBans + state.enemyBans).filterNotNull().map { it.id }.toSet()
        val free = heroes.filter { it.id !in unavailable }

        val candidates = free
            .filter { lane == null || lane in it.lanes }
            // For Squad: drop heroes whose every playable lane is already covered.
            .filter { hero -> excludedLanes.isEmpty() || hero.lanes.any { it !in excludedLanes } }
            .ifEmpty { free }

        return candidates.map { hero ->
            val tierScore = tierScore(hero.tier)
            val beats = enemies.among(hero.strongAgainst)
            val losesTo = enemies.among(hero.weakAgainst)
            val worksWith = allies.among(hero.synergies)
            val counterBonus = beats.size * 20
            val weaknessPenalty = losesTo.size * 15
            val synergyBonus = worksWith.size * 10
            val fitsLane = lane != null && lane in hero.lanes
            val total = tierScore + counterBonus - weaknessPenalty + synergyBonus + if (fitsLane) 10 else 0

            val reasons = buildList {
                if (beats.isNotEmpty()) add("Counters: ${beats.names()}")
                if (worksWith.isNotEmpty()) add("Synergy with ${worksWith.names()}")
                if (lane != null && fitsLane) add("Fits ${lane.displayName}")
                if (isEmpty()) add("${hero.tier.label} tier pick")
            }
            val warnings = buildList {
                if (losesTo.isNotEmpty()) add("Enemy has: ${losesTo.names()}")
                val openCounters = hero.weakAgainst.filter { it.id !in unavailable }.take(2)
                if (openCounters.isNotEmpty()) add("Open counters: ${openCounters.joinToString(", ") { it.name }}")
                val bannedCounters = hero.weakAgainst.filter { it.id in banned }.take(2)
                if (bannedCounters.isNotEmpty()) add("Counters banned: ${bannedCounters.joinToString(", ") { it.name }}")
            }
            HeroSuggestion(hero, total, tierScore, counterBonus, weaknessPenalty, synergyBonus, reasons, warnings, beats, losesTo, worksWith)
        }.sortedByDescending { it.totalScore }.take(SUGGESTIONS)
    }

    private fun List<Hero>.among(entries: List<HeroMatchupEntry>): List<Hero> {
        val ids = entries.map { it.id }.toSet()
        return filter { it.id in ids }
    }

    private fun List<Hero>.names() = take(2).joinToString(", ") { it.name }

    private fun tierScore(tier: HeroTier) = when (tier) {
        HeroTier.SS -> 100; HeroTier.S -> 80; HeroTier.A -> 60
        HeroTier.B -> 40; HeroTier.C -> 20; HeroTier.D -> 10
    }

    private fun verdicts(state: DraftState, heroes: Map<Int, HeroMetaEntry>): List<Verdict> {
        val enemies = state.enemySlots.filterNotNull()
        return state.allySlots.mapNotNull { picked ->
            val hero = heroes[picked?.id] ?: return@mapNotNull null
            Verdict(hero, enemies.among(hero.strongAgainst), enemies.among(hero.weakAgainst))
        }
    }

    // ─── What the player does ────────────────────────────────────────────────

    /** Points at an open place, or selects a filled one. */
    fun touch(slot: DraftSlot) {
        val ready = _uiState.value as? DraftUiState.Ready ?: return
        val state = ready.draftState
        when {
            state.heroAt(slot) != null -> own.update { it.copy(selected = if (it.selected == slot) null else slot) }
            isOpen(state, slot) -> own.update { it.copy(chosen = slot, selected = null, bansOfAlly = if (slot.isBan) slot.isAlly else it.bansOfAlly) }
            // An open ban while the picks are running: the bans were closed early, so open them again.
            slot.isBan && slot.index < state.banCountPerSide -> {
                own.update { it.copy(chosen = slot, selected = null, bansOfAlly = slot.isAlly) }
                closeBans(false)
            }
        }
    }

    fun clearSelection() = own.update { it.copy(selected = null) }

    fun showAllHeroes(all: Boolean) {
        val ready = _uiState.value as? DraftUiState.Ready ?: return
        own.update { it.copy(showsAllHeroes = all, situation = situation(ready.target, ready.ownSlots)) }
    }

    /** Puts a hero where the next one goes. */
    fun choose(hero: HeroMetaEntry) {
        val target = (_uiState.value as? DraftUiState.Ready)?.target ?: return
        put(target, hero)
    }

    /** Apply a ban suggestion to the ban that comes next, the own ones before the enemy's. */
    fun applyBanSuggestion(suggestion: HeroSuggestion) = choose(suggestion.hero)

    /**
     * Apply a pick suggestion to the slot the group is bound to. For Solo this is
     * the user's only pick slot; for Duo/Trio it's the slot paired with the group's
     * lane (e.g. user picks={3,4}, lanes={Gold,Exp} → Gold suggestions land in s3,
     * Exp in s4); for Squad it's the slot named in the group label.
     */
    fun applyPickSuggestion(group: PickSuggestionGroup, suggestion: HeroSuggestion) {
        val target = group.targetSlotIndex ?: return
        put(DraftSlot(isBan = false, isAlly = true, index = target), suggestion.hero)
    }

    private fun put(slot: DraftSlot, hero: HeroMetaEntry) {
        viewModelScope.launch {
            // Two quick taps: the second one finds the place filled or the hero gone.
            val state = draftRepository.getDraftState().first()
            if (!isOpen(state, slot) || hero.id in unavailable(state, slot)) return@launch
            own.update { it.copy(chosen = null, selected = null, bansOfAlly = if (slot.isBan) slot.isAlly else true, steps = it.steps + Step.Put(slot, null)) }
            set(slot, hero.toHero())
        }
    }

    /** Takes the selected hero off the board. */
    fun removeSelected() {
        val slot = (_uiState.value as? DraftUiState.Ready)?.selected ?: return
        removeHero(slot.index, slot.isAlly, slot.isBan)
    }

    fun removeHero(slotIndex: Int, isAlly: Boolean, isBan: Boolean) {
        viewModelScope.launch {
            val slot = DraftSlot(isBan, isAlly, slotIndex)
            val hero = draftRepository.getDraftState().first().heroAt(slot) ?: return@launch
            own.update { it.copy(selected = null, chosen = slot, bansOfAlly = if (isBan) isAlly else it.bansOfAlly, steps = it.steps + Step.Put(slot, hero)) }
            set(slot, null)
        }
    }

    /** Goes on to the picks although some bans are open, or back to the bans. */
    fun closeBans(closed: Boolean = true) {
        viewModelScope.launch {
            val before = draftRepository.getDraftState().first().bansClosed
            if (before == closed) return@launch
            own.update { it.copy(selected = null, steps = it.steps + Step.Bans(before)) }
            draftRepository.setBansClosed(closed)
        }
    }

    fun undo() {
        viewModelScope.launch {
            val step = own.value.steps.lastOrNull() ?: return@launch
            own.update { it.copy(steps = it.steps.dropLast(1), selected = null, chosen = null) }
            when (step) {
                is Step.Bans -> draftRepository.setBansClosed(step.closedBefore)
                is Step.Put -> {
                    if (step.slot.isBan) own.update { it.copy(bansOfAlly = step.slot.isAlly) }
                    set(step.slot, step.before)
                }
            }
        }
    }

    fun resetDraft() {
        viewModelScope.launch {
            own.update { it.copy(chosen = null, selected = null, bansOfAlly = true, steps = emptyList()) }
            draftRepository.clearDraft()
        }
    }

    private suspend fun set(slot: DraftSlot, hero: Hero?) {
        if (slot.isBan) draftRepository.banHero(slot.index, slot.isAlly, hero)
        else draftRepository.pickHero(slot.index, slot.isAlly, hero)
    }

    private suspend fun quietly(step: suspend () -> Unit) {
        try { step() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    private companion object {
        const val SUGGESTIONS = 5
    }
}
