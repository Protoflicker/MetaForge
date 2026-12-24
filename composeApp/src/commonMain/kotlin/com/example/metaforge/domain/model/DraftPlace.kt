package com.example.metaforge.domain.model

/** One place on the board. */
sealed interface DraftPlace {
    data class Ban(val index: Int) : DraftPlace
    data class Pick(val isAlly: Boolean, val index: Int) : DraftPlace
}
