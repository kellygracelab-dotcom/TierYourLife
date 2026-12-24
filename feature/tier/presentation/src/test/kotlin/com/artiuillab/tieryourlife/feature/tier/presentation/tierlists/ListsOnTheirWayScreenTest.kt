package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class ListsOnTheirWayScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var created = 0

    private fun show(onTheirWay: Boolean, started: List<StartedList> = emptyList()) = composeRule.setContent {
        TierYourLifeTheme {
            TierListsScreenContent(
                state = TierListsUiState.Success(emptyList(), totalListCount = 0, rankedCount = 0, listsOnTheirWay = onTheirWay, started = started),
                onTierListClick = {},
                onCreateList = { created++ },
            )
        }
    }

    @Test
    fun whileTheListsCome_itLoads_andNewListWorks() {
        show(onTheirWay = true)

        composeRule.onNodeWithTag(TierListsTestTags.LOADING).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.FAB).performClick()
        composeRule.runOnIdle { assertEquals(1, created) }
    }

    @Test
    fun aListBegunHere_staysAboveTheLoading() {
        show(onTheirWay = true, started = listOf(StartedList(listId = "l", title = "Films", placed = 1, total = 5)))

        composeRule.onNodeWithTag(TierListsTestTags.CONTINUE_BLOCK).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.LOADING).assertIsDisplayed()
    }

    @Test
    fun withNoneToCome_itIsTheNewcomersScreen() {
        show(onTheirWay = false)

        composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.LOADING).assertDoesNotExist()
    }
}
