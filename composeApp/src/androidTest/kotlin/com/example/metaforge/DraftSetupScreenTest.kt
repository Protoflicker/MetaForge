package com.example.metaforge

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metaforge.presentation.screens.draft_setup.DraftSetupScreen
import com.example.metaforge.presentation.screens.draft_setup.DraftSetupViewModel
import com.example.metaforge.presentation.theme.MetaForgeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for [DraftSetupScreen] — the entry point for every draft session.
 *
 * These tests drive the composable in isolation by supplying a freshly
 * instantiated [DraftSetupViewModel] directly (no Koin needed) and assert
 * on visible text nodes to cover three critical flows:
 *
 * 1. All tier + party chips render on first load.
 * 2. The draft can't start until the user makes the required selections.
 * 3. Squad mode hides the pick and lane sections.
 */
@RunWith(AndroidJUnit4::class)
class DraftSetupScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun setScreen(vm: DraftSetupViewModel = DraftSetupViewModel()) {
        rule.setContent {
            MetaForgeTheme(isDark = true) {
                DraftSetupScreen(
                    onNavigateBack = {},
                    onStartDraft = { _, _, _, _, _, _ -> },
                    viewModel = vm
                )
            }
        }
    }

    // ─── Test 1: initial render ───────────────────────────────────────────────

    /**
     * All three tier chips (Epic / Legend / Mythic) and all four party-size
     * chips (Solo / Duo / Trio / Squad) must be visible on screen when the
     * user first opens "New draft".
     */
    @Test
    fun draft_setup_shows_all_tier_and_party_chips() {
        setScreen()

        // Tier chips
        rule.onNodeWithText("Epic").assertIsDisplayed()
        rule.onNodeWithText("Legend").assertIsDisplayed()
        rule.onNodeWithText("Mythic").assertIsDisplayed()

        // Party size chips
        rule.onNodeWithText("Solo").assertIsDisplayed()
        rule.onNodeWithText("Duo").assertIsDisplayed()
        rule.onNodeWithText("Trio").assertIsDisplayed()
        rule.onNodeWithText("Squad").assertIsDisplayed()
    }

    // ─── Test 2: button disabled → enabled (Solo critical flow) ──────────────

    /**
     * With Solo selected, the user MUST choose exactly 1 pick AND 1 lane
     * before "Start the draft" becomes enabled. Verifies the canStart gate
     * that prevents an accidental empty-selection launch.
     */
    @Test
    fun start_disabled_until_solo_pick_and_lane_are_selected() {
        setScreen()

        // Initially nothing selected → the draft must not start
        rule.onNodeWithText("Start the draft").assertIsNotEnabled()

        // Choose a pick
        rule.onNodeWithContentDescription("Pick 1").performScrollTo().performClick()

        // Still missing a lane → still disabled
        rule.onNodeWithText("Start the draft").assertIsNotEnabled()

        // Choose a lane
        rule.onNodeWithText("Gold").performScrollTo().performClick()

        // Now both required selections made → the draft can start
        rule.onNodeWithText("Start the draft").assertIsEnabled()
    }

    // ─── Test 3: Squad hides the pick and lane sections ──────────────────────

    /**
     * Squad mode (party = 5) hides the picks and lanes because suggestions
     * cover all ally slots automatically. Instead, a line says so.
     */
    @Test
    fun squad_hides_pick_and_lane_sections() {
        setScreen()

        rule.onNodeWithText("Squad").performClick()

        // Picks must not exist
        rule.onNodeWithContentDescription("Pick 1").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pick 4").assertDoesNotExist()

        // Lanes must not exist
        rule.onNodeWithText("Gold").assertDoesNotExist()
        rule.onNodeWithText("Jungle").assertDoesNotExist()

        // The Squad line should be visible instead
        rule.onNodeWithText("All five picks are yours", substring = true).performScrollTo().assertIsDisplayed()
    }
}
