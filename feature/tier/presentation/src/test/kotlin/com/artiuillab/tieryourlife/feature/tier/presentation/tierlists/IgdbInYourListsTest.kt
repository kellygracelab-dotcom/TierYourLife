package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.IGDB_NOTICE_TAG
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierSummary
import com.artiuillab.tieryourlife.feature.tier.presentation.cover.CoverListsScreen
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LINE = "Games metadata is powered by IGDB.com"

/** IGDB's line after the last of Your lists, while any of them has its games. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class IgdbInYourListsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun board(id: Long, title: String, games: Boolean = false, starredAt: Long? = null) = TierListSummary(
        id = id,
        title = title,
        tiers = listOf(TierSummary(id, "#B03A32", "#F1948C", isPool = false, cards = 4)),
        editedAt = id,
        favouritedAt = starredAt,
        hasIgdbGames = games,
    )

    private fun show(
        lists: List<TierListSummary>,
        favourites: List<TierListSummary> = emptyList(),
        asPictures: Boolean = false,
        mode: HomeMode = HomeMode.Browsing,
    ) = composeRule.setContent {
        TierYourLifeTheme {
            TierListsScreenContent(
                state = TierListsUiState.Success(
                    lists = lists,
                    totalListCount = lists.size + favourites.size,
                    rankedCount = 4,
                    mode = mode,
                    asPictures = asPictures,
                    favourites = favourites,
                    grouped = favourites.isNotEmpty(),
                ),
                onTierListClick = {},
            )
        }
    }

    @Test
    fun rows_sayItAfterTheLastList() {
        show(listOf(board(1, "Games I finished", games = true), board(2, "Films")))
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/your_lists_igdb.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun pictures_sayItToo_forAStarredListAlone() {
        show(listOf(board(2, "Films")), favourites = listOf(board(1, "Games", games = true, starredAt = 1)), asPictures = true)
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun aSearchAmongThem_saysItForWhatItFound() {
        show(listOf(board(1, "Games", games = true)), mode = HomeMode.Searching("ga"))
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun withoutGames_nothingIsSaid() {
        show(listOf(board(1, "Books"), board(2, "Films")))
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h380dp-xhdpi")
    fun aFlipsCover_saysItToo() {
        composeRule.setContent {
            TierYourLifeTheme { CoverListsScreen(listOf(board(1, "Games", games = true)), lastOpenedId = null, onOpen = {}, onCommunity = {}, onOpenMain = {}) }
        }
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
