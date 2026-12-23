package com.example.metaforge.presentation.screens.heroselect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.core.connectivity.ConnectivityObserver
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.HeroMatchupEntry
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.MeasuredGain
import com.example.metaforge.domain.model.RankStats
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.HeroStatsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One hero's page. The hero itself comes from the stored list and shows at once; picture, curve,
 * match-ups and the other ranks follow, each on its own, and the page does without what can't be had.
 */
class HeroInfoViewModel(
    private val heroMetaService: HeroMetaService,
    private val stats: HeroStatsRepository,
    private val prefs: DraftPreferences,
    private val connectivity: ConnectivityObserver
) : ViewModel() {

    private companion object {
        /** Other ranks are for comparing, figures from this morning do. */
        const val OTHER_RANKS_MAX_AGE_MS = 24L * 60 * 60 * 1000
        /** How long the page waits for measured match-ups before it shows the ones from the hero list. */
        const val PATIENCE_MS = 2_500L
        const val RELATIONS = 5
    }

    private val _uiState = MutableStateFlow(HeroInfoUiState())
    val uiState: StateFlow<HeroInfoUiState> = _uiState.asStateFlow()

    private var heroId = 0
    private var loading: Job? = null

    fun load(heroId: Int) {
        if (heroId == this.heroId) return
        this.heroId = heroId
        _uiState.value = HeroInfoUiState()
        loading?.cancel()
        loading = viewModelScope.launch {
            // A connection that comes back brings what was missing; what is there already is not asked for again.
            combine(prefs.getStatsScope(), heroMetaService.version, connectivity.isConnected) { scope, _, _ -> scope }
                .collectLatest { show(heroId, it) }
        }
    }

    /** Shows the hero in another rank. Home and the tier list follow, they share the choice. */
    fun showRank(rank: RankTier) {
        val scope = _uiState.value.scope.copy(rank = rank)
        viewModelScope.launch {
            val failure = attempt { heroMetaService.getAllHeroes(scope); prefs.saveStatsScope(scope) }
            _uiState.update { it.copy(notice = failure?.let { e -> e.message ?: "These figures could not be loaded." }) }
        }
    }

    private suspend fun show(id: Int, scope: StatsScope): Unit = coroutineScope {
        var heroes = emptyList<HeroMetaEntry>()
        val failure = attempt { heroes = heroMetaService.getAllHeroes(scope) }
        val hero = heroes.firstOrNull { it.id == id }
        if (hero == null) {
            val message = failure?.let { it.message ?: "Failed to load the heroes" } ?: "This hero is not in the list."
            _uiState.update { if (it.hero == null) it.copy(message = message) else it }
            return@coroutineScope
        }
        val rated = heroes.filter { it.isRated }
        _uiState.update { old ->
            old.copy(
                hero = hero, message = null, scope = scope, place = rated.indexOf(hero), total = rated.size,
                isTrendLoading = true, isOnline = connectivity.isConnected.value,
                relations = if (old.scope == scope) old.relations else null,
                otherRanks = if (old.scope.period == scope.period) old.otherRanks else emptyMap()
            )
        }

        launch { attempt { stats.getProfile(id).let { profile -> _uiState.update { it.copy(profile = profile) } } } }
        launch {
            var trend = _uiState.value.trend
            val missed = attempt { trend = stats.getTrend(id, scope) }
            // A curve of another rank must not stay when there is none for this one.
            _uiState.update { it.copy(trend = if (missed == null) trend else emptyList(), isTrendLoading = false) }
        }
        launch { showRelations(hero, heroes, scope) }
        RankTier.entries.filter { it != scope.rank }.forEach { rank -> launch { showOtherRank(id, scope.copy(rank = rank)) } }
    }

    private suspend fun showRelations(hero: HeroMetaEntry, heroes: List<HeroMetaEntry>, scope: StatsScope) = coroutineScope {
        val byId = heroes.associateBy { it.id }
        fun measured(list: List<MeasuredGain>?) = list.orEmpty().mapNotNull { gain -> byId[gain.heroId]?.let { Relation(it, gain.gain.toFloat()) } }
        fun listed(list: List<HeroMatchupEntry>) = list.mapNotNull { entry -> byId[entry.id]?.let { Relation(it, entry.gain) } }
        fun show(beats: List<Relation>, losesTo: List<Relation>, worksWith: List<Relation>) = _uiState.update {
            it.copy(relations = Relations(
                beats = beats.ifEmpty { listed(hero.strongAgainst) }.take(RELATIONS),
                losesTo = losesTo.ifEmpty { listed(hero.weakAgainst) }.take(RELATIONS),
                worksWith = worksWith.ifEmpty { listed(hero.synergies) }.take(RELATIONS)
            ))
        }

        val asked = async {
            val matchups = async { orNull { stats.getMatchups(hero.id, scope) } }
            val partners = orNull { stats.getPartners(hero.id, scope) }
            val found = matchups.await()
            Triple(measured(found?.beats), measured(found?.losesTo), measured(partners?.good))
        }
        if (withTimeoutOrNull(PATIENCE_MS) { asked.join() } == null) show(emptyList(), emptyList(), emptyList())
        asked.await().let { (beats, losesTo, worksWith) -> show(beats, losesTo, worksWith) }
    }

    private suspend fun showOtherRank(id: Int, scope: StatsScope) {
        suspend fun show() = stats.getRankData(scope)[id]?.let { hero ->
            _uiState.update { it.copy(otherRanks = it.otherRanks + (scope.rank to hero.toStats(scope.rank))) }
        }
        attempt { show() }
        attempt { if (stats.refresh(scope, OTHER_RANKS_MAX_AGE_MS)) show() }
    }

    private fun HeroRankData.toStats(rank: RankTier) = RankStats(rank, winRate.toFloat(), pickRate.toFloat(), banRate.toFloat())

    private suspend fun <T : Any> orNull(step: suspend () -> T): T? {
        var result: T? = null
        attempt { result = step() }
        return result
    }

    /** Runs [step] and hands back what went wrong, null when nothing did. */
    private suspend fun attempt(step: suspend () -> Unit): Exception? = try {
        step()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e
    }
}
