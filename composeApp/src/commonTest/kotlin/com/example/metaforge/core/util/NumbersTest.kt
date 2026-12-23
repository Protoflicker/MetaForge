package com.example.metaforge.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Unit tests for the number and address helpers the screens print with. */
class NumbersTest {

    // ─── Percentages and points ──────────────────────────────────────────────

    @Test
    fun `rates are printed as percentages`() {
        assertEquals("57.7%", 0.5768f.asPercent())
        assertEquals("58%", 0.5768f.asPercent(digits = 0))
        assertEquals("0.0%", 0f.asPercent())
        assertEquals("100.0%", 1f.asPercent())
    }

    @Test
    fun `a digit after the point keeps its leading zero`() {
        assertEquals("3.05%", 0.0305f.asPercent(digits = 2))
    }

    @Test
    fun `gains always carry a sign`() {
        assertEquals("+6.1", 0.061f.asPoints())
        assertEquals("−4.3", (-0.043f).asPoints())
    }

    @Test
    fun `a number that rounds to zero loses its minus`() {
        assertEquals("0.0", (-0.01f).toFixed(1))
        assertEquals("-0.1", (-0.06f).toFixed(1))
    }

    // ─── Places ──────────────────────────────────────────────────────────────

    @Test
    fun `places end the way they are spoken`() {
        val spoken = listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 103, 111, 134).map(::ordinal)
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "103rd", "111th", "134th"), spoken)
    }

    // ─── Lines of a chart ────────────────────────────────────────────────────

    @Test
    fun `chart lines enclose every value at round distances`() {
        val steps = roundSteps(0.487f, 0.531f)
        assertTrue(steps.first() <= 0.487f && steps.last() >= 0.531f, "got $steps")
        assertEquals(listOf("48%", "50%", "52%", "54%"), steps.map { it.asPercent(digitsFor(steps)) })
    }

    @Test
    fun `a rate that hardly moves is not blown up`() {
        val steps = roundSteps(0.5f, 0.5001f)
        assertTrue(steps.last() - steps.first() >= 0.009f, "the frame is too tight: $steps")
    }

    @Test
    fun `chart labels get the digits they need to differ`() {
        val steps = roundSteps(0.0011f, 0.0034f)
        val labels = steps.map { it.asPercent(digitsFor(steps)) }
        assertEquals(labels.size, labels.toSet().size, "labels repeat: $labels")
    }

    // ─── Pictures ────────────────────────────────────────────────────────────

    @Test
    fun `pictures are asked for in the size they are shown in`() {
        assertEquals("https://wsrv.nl/?url=a.png&w=240&output=webp&q=80", sizedPicture("https://wsrv.nl/?url=a.png"))
        assertEquals("https://wsrv.nl/?url=https%3A%2F%2Fx.com%2Fa.png&w=500&output=webp&q=80", sizedPicture("https://x.com/a.png", width = 500))
    }

    @Test
    fun `a sized picture is left alone and no picture stays none`() {
        val sized = sizedPicture("https://wsrv.nl/?url=a.png")
        assertEquals(sized, sizedPicture(sized))
        assertEquals("", sizedPicture(""))
    }
}
