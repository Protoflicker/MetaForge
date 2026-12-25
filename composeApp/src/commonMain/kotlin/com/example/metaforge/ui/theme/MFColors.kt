package com.example.metaforge.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.metaforge.domain.model.HeroTier

object MFThemeState {
    var isDark: Boolean by mutableStateOf(true)
}

/**
 * Night-blue steel. Blue and red are the two sides of a draft, see [TeamColors]; blue is the main action too.
 * The tier colours are the ones steel takes when it is tempered; they only ever say how
 * strong a hero is.
 */
object MFColors {
    private fun pick(dark: Long, light: Long) = Color(if (MFThemeState.isDark) dark else light)

    // ── Ground and plates ─────────────────────────────────────────────────────
    /** Ground of every screen. */
    val Ink   get() = pick(0xFF071A2C, 0xFFEDF2F6)
    /** Anything that can hold something: rows, empty slots, unselected parts. */
    val Plate get() = pick(0xFF0D2A45, 0xFFDCE6EE)
    /** Carved into a plate: the lanes of the map. */
    val Cut   get() = pick(0xFF081F35, 0xFFC9D7E2)
    /** Outline of fields and the edge of a selected slot. */
    val Edge  get() = pick(0xFF2A5B82, 0xFF9DB6CA)
    val River get() = pick(0xFF103F63, 0xFFBBD3E6)

    val Text  get() = pick(0xFFEAF4FC, 0xFF0A2238)
    val Dim   get() = pick(0xFF8FB0CC, 0xFF4C6A84)

    // ── Sides ─────────────────────────────────────────────────────────────────
    val Blue  get() = pick(0xFF2F95F2, 0xFF0F74D1)
    val Red   get() = pick(0xFFE8505B, 0xFFCF3340)
    /** Red as a text colour on a plate. */
    val RedText get() = pick(0xFFFF7A82, 0xFFB72632)
    /** The red side while nothing happens there. */
    val RedPlate get() = pick(0xFF3A2536, 0xFFE9CDD3)
    val OnSide = Color.White
    /** The band that says whose turn it is: deep enough for small white letters. */
    val OwnTurn   = Color(0xFF1767B8)
    val TeamTurn  = Color(0xFF1D4F7F)
    val EnemyTurn = Color(0xFFB4303D)

    /** The colours of a team on the board. It has the side the player said before the draft. */
    fun team(isBlue: Boolean) = if (isBlue) TeamColors(Blue, TeamTurn, Plate) else TeamColors(Red, EnemyTurn, RedPlate)

    // ── The step that is due ──────────────────────────────────────────────────
    /** The button that confirms, the hero it is about, and the player's own name. */
    val Gold       = Color(0xFFF2C24B)
    val GoldOnSide = Color(0xFFFFDC7A)
    /** Gold letters on the ground of the screen. */
    val GoldText get() = pick(0xFFF2C24B, 0xFF7A5600)
    /** Lies below letters on a picture, and in empty places on a coloured bar. */
    val Shade = Color(0xD9071A2C)

    // ── Tiers ─────────────────────────────────────────────────────────────────
    val TierSS get() = pick(0xFFF4D67E, 0xFFE9BC4A)
    val TierS  get() = pick(0xFFE38B48, 0xFFD9772F)
    val TierA  get() = pick(0xFFAE5FC4, 0xFF9A48B2)
    val TierB  get() = pick(0xFF5B6FE8, 0xFF4759DA)
    val TierC  get() = pick(0xFF74A9DC, 0xFF5C97CF)
    val TierD  get() = pick(0xFF8C9AA8, 0xFF7C8A98)
    /** Letters on a tier colour. */
    val OnTier = Color(0xFF071A2C)

    fun tier(tier: HeroTier): Color = when (tier) {
        HeroTier.SS -> TierSS
        HeroTier.S  -> TierS
        HeroTier.A  -> TierA
        HeroTier.B  -> TierB
        HeroTier.C  -> TierC
        HeroTier.D  -> TierD
    }

    // ── Names the older parts of the app use ──────────────────────────────────
    val Bg            get() = Ink
    val BgCard        get() = Plate
    val BgElevated    get() = Edge
    val Primary       get() = Blue
    val PrimaryLt     get() = Blue
    val Accent        get() = Blue
    val TextPrimary   get() = Text
    val TextSecondary get() = Dim
    val TextHint      get() = Dim
    val AllyBlue      get() = Blue
    val EnemyRed      get() = Red
    val BanRed        get() = Red
    val Success       get() = Blue
    val Warning       get() = TierSS
}

/**
 * @param due the place the next hero goes to
 * @param lit every other place whose turn it is, and the bar of the bans
 * @param idle the rest
 */
class TeamColors(val due: Color, val lit: Color, val idle: Color)
