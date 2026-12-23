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
 * UI tests — Party Size selection and its effects on the own picks and lanes.
 *
 * Critical flows:
 *  - Duo requires 2 picks + 2 lanes before the draft can start
 *  - Team side (Blue/Red) toggle is always available regardless of party size
 *  - The picks carry the number they have in the real draft order
 */
@RunWith(AndroidJUnit4::class)
class DraftSetupPartySizeTest {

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

    @Test
    fun duo_requires_two_picks_and_two_lanes_before_start_enables() {
        setScreen()
        rule.onNodeWithText("Duo").performClick()

        // Only 1 pick selected → still disabled
        rule.onNodeWithContentDescription("Pick 1").performScrollTo().performClick()
        rule.onNodeWithText("Start the draft").assertIsNotEnabled()

        // 2 picks but no lanes → still disabled, and the button says what is missing
        rule.onNodeWithContentDescription("Pick 4").performScrollTo().performClick()
        rule.onNodeWithText("Start the draft").assertIsNotEnabled()
        rule.onNodeWithText("2 more lanes").assertIsDisplayed()

        // 1 lane added → still disabled (need 2)
        rule.onNodeWithText("Gold").performScrollTo().performClick()
        rule.onNodeWithText("Start the draft").assertIsNotEnabled()

        // 2 lanes now → the draft can start
        rule.onNodeWithText("Jungle").performScrollTo().performClick()
        rule.onNodeWithText("Start the draft").assertIsEnabled()
    }

    @Test
    fun team_side_blue_and_red_always_visible() {
        setScreen()
        // Blue/Red must be present regardless of party size
        rule.onNodeWithText("Blue").assertIsDisplayed()
        rule.onNodeWithText("Red").assertIsDisplayed()

        // Also hold after switching to Squad
        rule.onNodeWithText("Squad").performClick()
        rule.onNodeWithText("Blue").assertIsDisplayed()
        rule.onNodeWithText("Red").assertIsDisplayed()
    }

    @Test
    fun picks_are_numbered_by_the_draft_order_of_the_chosen_side() {
        setScreen()
        // Blue picks 1, 4, 5, 8 and 9
        rule.onNodeWithContentDescription("Pick 4").assertExists()
        rule.onNodeWithContentDescription("Pick 2").assertDoesNotExist()

        // Red picks 2, 3, 6, 7 and 10
        rule.onNodeWithText("Red").performClick()
        rule.onNodeWithContentDescription("Pick 2").assertExists()
        rule.onNodeWithContentDescription("Pick 4").assertDoesNotExist()
    }
}
