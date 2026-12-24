package com.example.metaforge.domain.model

/** One place on the board: which team it belongs to, and which of its five it is. */
sealed interface DraftPlace {
    val isAlly: Boolean
    val index: Int

    data class Ban(override val isAlly: Boolean, override val index: Int) : DraftPlace
    data class Pick(override val isAlly: Boolean, override val index: Int) : DraftPlace
}
