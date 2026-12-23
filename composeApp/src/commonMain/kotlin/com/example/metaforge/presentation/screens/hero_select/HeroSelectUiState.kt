package com.example.metaforge.presentation.screens.hero_select

import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry

sealed interface HeroSelectUiState {
    data object Loading : HeroSelectUiState
    data class Error(val message: String) : HeroSelectUiState
    data class Ready(
        /** Strongest first. */
        val allHeroes: List<HeroMetaEntry>,
        val filteredHeroes: List<HeroMetaEntry>,
        val pickedIds: Set<Int> = emptySet(),      // ally + enemy picks only
        val allyBannedIds: Set<Int> = emptySet(),  // only ally team bans
        val enemyBannedIds: Set<Int> = emptySet(), // only enemy team bans
        val selectedLane: HeroLane? = null,
        val searchQuery: String = ""
    ) : HeroSelectUiState {
        /**
         * Ban rule: same team can't ban the same hero twice, different teams may ban the same one.
         * Pick rule: can't pick a hero already picked or banned by anyone.
         */
        fun isOut(heroId: Int, isAlly: Boolean, isBan: Boolean): Boolean = heroId in pickedIds || when {
            !isBan -> heroId in allyBannedIds || heroId in enemyBannedIds
            isAlly -> heroId in allyBannedIds
            else -> heroId in enemyBannedIds
        }
    }
}
