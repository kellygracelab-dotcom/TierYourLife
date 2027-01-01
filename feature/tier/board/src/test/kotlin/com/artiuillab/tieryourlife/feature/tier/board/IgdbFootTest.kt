package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.core.theme.ui.IGDB_NOTICE_TAG
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LINE = "Games metadata is powered by IGDB.com"

/** IGDB's line, after the last row of a list with its games and on no other. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class IgdbFootTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val names = listOf("Hades", "Celeste", "Portal 2", "Outer Wilds", "Hollow Knight", "Disco Elysium", "Tunic")

    private fun games(source: String?, mode: TierListDisplayMode = TierListDisplayMode.WRAP): TierList {
        val cards = names.mapIndexed { at, name ->
            TierItem(at + 1L, name, TestPictures.POSTER.takeIf { at % 2 == 0 }, attribution = source?.let { PictureAttribution(it) })
        }
        return TierList(
            id = 1,
            title = "Games I finished",
            displayMode = mode,
            tiers = listOf(
                Tier(1, "S", colorLight = "#B03A32", colorDark = "#F1948C", items = cards.take(2)),
                Tier(2, "A", colorLight = "#C06A25", colorDark = "#E9A867", items = cards.subList(2, 4)),
                Tier(3, "B", colorLight = "#A98B1F", colorDark = "#D8C05A", items = cards.subList(4, 5)),
                Tier(4, "Pool", colorLight = "#DAD7E0", colorDark = "#46464F", items = cards.drop(5), isPool = true),
            ),
        )
    }

    private fun board(list: TierList, readOnly: Boolean = false, dark: Boolean = false) = composeRule.setContent {
        TierYourLifeTheme(darkTheme = dark) {
            TestPictures.Provide { TierDetailScreenContent(state = TierDetailUiState.Success(list), readOnly = readOnly) }
        }
    }

    private fun shown(list: TierList, footer: String? = null) = composeRule.setContent {
        TierYourLifeTheme {
            TestPictures.Provide {
                ShownBoardPage(
                    list,
                    ShownBoardFrame(ShownByline("by Olena M.", "ranked by a visitor"), onBack = {}, share = {}, footer = footer?.let { { Text(it) } }),
                )
            }
        }
    }

    private fun capture(name: String) =
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)

    @Test
    fun onesOwnList_saysItAfterTheLastRow() {
        board(games("igdb"))
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
        capture("board_igdb")
    }

    @Test
    fun onesOwnList_dark() {
        board(games("igdb"), dark = true)
        capture("board_igdb_dark")
    }

    @Test
    fun somebodyElsesList_saysItToo() {
        board(games("igdb"), readOnly = true)
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun aRankedColumn_saysItUnderTheLastPlace() {
        board(games("igdb", TierListDisplayMode.FLAT_RANKED))
        composeRule.onNodeWithTag(TierDetailTestTags.RANKED_LIST).performScrollToNode(hasTestTag(IGDB_NOTICE_TAG))
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun somebodysPlacing_saysIt_besideThePagesOwnWord() {
        shown(games("igdb"), footer = "The list is gone")
        composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST).performScrollToNode(hasTestTag(IGDB_NOTICE_TAG))
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
        composeRule.onNodeWithText("The list is gone").assertIsDisplayed()
        capture("shown_board_igdb")
    }

    @Test
    fun withoutIgdbsGames_thereIsNoLine() {
        board(games("steam"))
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
        capture("board_games_not_igdb")
    }

    @Test
    fun aPlacingWithoutThem_keepsOnlyThePagesOwnWord() {
        shown(games(null), footer = "The list is gone")
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("The list is gone").assertExists()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
