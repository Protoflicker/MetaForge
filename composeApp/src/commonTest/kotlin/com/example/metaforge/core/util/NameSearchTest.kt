package com.example.metaforge.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [searchByName] with real hero names, from A to Z like the list in the app. */
class NameSearchTest {

    private val names = listOf(
        "Alucard", "Angela", "Belerick", "Carmilla", "Chang'e", "Chou", "Claude", "Fanny", "Franco", "Gatotkaca", "Guinevere", "Hayabusa",
        "Kagura", "Karrie", "Khufra", "Lancelot", "Lapu-Lapu", "Ling", "Luo Yi", "Lylia", "Minotaur", "Minsitthar", "Miya", "Pharsa",
        "Popol and Kupa", "Wanwan", "X.Borg", "Xavier", "Yi Sun-shin", "Yu Zhong", "Yve", "Zhask"
    )

    private fun find(query: String) = names.searchByName(query) { it }

    @Test
    fun `one letter is enough to begin with`() {
        // Names that begin with it, then later words, then the letter anywhere.
        assertEquals(listOf("Minotaur", "Minsitthar", "Miya", "Carmilla"), find("mi"))
        assertEquals(listOf("Yi Sun-shin", "Yu Zhong", "Yve", "Luo Yi"), find("y").take(4))
    }

    @Test
    fun `case, spaces and signs don't matter`() {
        listOf("change", "Chang'e", "CHANG E").forEach { assertEquals(listOf("Chang'e"), find(it)) }
        listOf("xborg", "x.borg", "borg").forEach { assertEquals(listOf("X.Borg"), find(it)) }
        assertEquals(listOf("Lapu-Lapu"), find("lapulapu"))
    }

    @Test
    fun `later words and initials are found`() {
        assertEquals(listOf("Yi Sun-shin"), find("sunshin"))
        assertEquals("Yi Sun-shin", find("yss").first())
        assertEquals(listOf("Popol and Kupa"), find("kupa"))
        assertEquals("Popol and Kupa", find("pak").first())
        assertEquals("Yu Zhong", find("yz").first())
    }

    @Test
    fun `typing mistakes are forgiven`() {
        mapOf(
            "fany" to "Fanny", "funny" to "Fanny", "guinever" to "Guinevere", "gwinevere" to "Guinevere", "hayabuza" to "Hayabusa", "hayabsua" to "Hayabusa",
            "kufra" to "Khufra", "lancelto" to "Lancelot", "minitaur" to "Minotaur", "clade" to "Claude", "gatokaca" to "Gatotkaca",
            "wnwn" to "Wanwan", "farsa" to "Pharsa", "yuzong" to "Yu Zhong", "karie" to "Karrie", "xavir" to "Xavier"
        ).forEach { (typed, meant) -> assertEquals(meant, find(typed).firstOrNull(), "\"$typed\"") }
    }

    @Test
    fun `names that are one mistake away come after the ones that fit`() {
        assertEquals(listOf("Karina", "Karrie"), (names + "Karina").searchByName("kari") { it })
        assertEquals(listOf("Ling"), find("ling"))
        assertEquals(listOf("Fanny"), find("fan"), "three letters are too few to guess")
    }

    @Test
    fun `the enter key takes the hero that is meant`() {
        assertEquals("Xavier", find("xa").meantBy("xa"))
        assertEquals("Karina", listOf("Karina", "Karrie").meantBy("kari"))
        assertNull(find("mi").meantBy("mi"), "three heroes begin with it")
        assertNull(find("qqqq").meantBy("qqqq"))
    }

    @Test
    fun `nonsense finds nobody and nothing typed finds everybody`() {
        assertTrue(find("qqqq").isEmpty())
        assertEquals(names, find("  "))
        assertEquals(names, find("'"))
    }
}
