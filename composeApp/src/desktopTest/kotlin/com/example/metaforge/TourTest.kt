package com.example.metaforge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.metaforge.core.util.Backs
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.core.util.Strokes
import com.example.metaforge.data.local.datastore.TourPreferences
import com.example.metaforge.presentation.components.LocalTourSpots
import com.example.metaforge.presentation.components.Spot
import com.example.metaforge.presentation.components.Tour
import com.example.metaforge.presentation.components.TourPart
import com.example.metaforge.presentation.components.TourSpots
import com.example.metaforge.presentation.components.tourSpot
import com.example.metaforge.presentation.theme.MetaForgeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The tour: one stop after the other, only for what is on the screen, and never longer than somebody wants it. */
class TourTest {

    @get:Rule
    val rule = createComposeRule()

    private var seen = 0
    private var skipped = 0
    private var isReady by mutableStateOf(false)

    /** A page with these things on it. */
    private fun open(vararg spots: Spot) {
        rule.setContent {
            val places = remember { TourSpots() }
            MetaForgeTheme(isDark = true) {
                CompositionLocalProvider(LocalTourSpots provides places) {
                    Box(Modifier.fillMaxSize()) {
                        spots.forEachIndexed { i, spot -> Box(Modifier.offset(y = (i * 60).dp).size(80.dp, 40.dp).tourSpot(spot)) }
                        if (isReady) Tour(TourPart.DRAFT, places, onSeen = { seen++ }, onSkip = { skipped++ })
                    }
                }
            }
        }
        // The app waits for the things to lie in their places too.
        rule.runOnIdle { isReady = true }
        rule.waitForIdle()
    }

    private fun press(word: String) { rule.onNodeWithText(word).performClick(); rule.waitForIdle() }
    private fun send(stroke: Stroke) { rule.runOnIdle { Strokes.send(stroke) }; rule.waitForIdle() }

    @Test
    fun it_goes_from_stop_to_stop_and_leaves_out_what_is_not_there() {
        open(Spot.NEXT_PLACE, Spot.CONFIRM, Spot.SETUP)
        rule.onNodeWithText("Follow your game").assertIsDisplayed()
        rule.onNodeWithText("1 of 3").assertIsDisplayed()
        press("Next")
        rule.onNodeWithText("Lock it in").assertIsDisplayed()
        press("Next")
        rule.onNodeWithText("Skip the tour").assertDoesNotExist()
        press("Got it")
        assertEquals(1 to 0, seen to skipped)
    }

    @Test
    fun it_can_be_skipped_with_the_button_and_with_escape() {
        open(Spot.NEXT_PLACE, Spot.CONFIRM)
        press("Skip the tour")
        rule.runOnIdle { Backs.press() }
        assertEquals(0 to 2, seen to skipped)
    }

    @Test
    fun the_keys_walk_through_it() {
        open(Spot.NEXT_PLACE, Spot.CONFIRM)
        send(Stroke.Move(1, 0))
        rule.onNodeWithText("Lock it in").assertIsDisplayed()
        send(Stroke.Move(-1, 0))
        rule.onNodeWithText("Follow your game").assertIsDisplayed()
        repeat(2) { send(Stroke.Enter) }
        assertEquals(1, seen)
    }

    @Test
    fun what_was_seen_stays_seen_until_it_is_asked_for() = runTest {
        val tours = TourPreferences(MemoryDataStore())
        tours.see(listOf("HOME")); tours.see(listOf("DRAFT"))
        assertEquals(setOf("HOME", "DRAFT"), tours.getSeen().first())
        tours.forget()
        assertEquals(emptySet<String>(), tours.getSeen().first())
    }
}
