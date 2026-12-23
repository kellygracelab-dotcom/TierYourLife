package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What others will see, and the sign-in it takes, in one window (UX review 23.12, item 8). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
class ShowRankingSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val told = mutableListOf<String>()

    @Test
    fun aGuest_seesWhatOthersWill_andSignsInFromHere() {
        show(signedIn = false)
        capture("show_ranking_guest")

        composeRule.onNodeWithText("Pizza styles · 22 cards").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in with Google").performClick()
        assertEquals(listOf("sign in"), told)
    }

    @Test
    fun signedIn_theButtonShowsIt() {
        show(signedIn = true)
        capture("show_ranking")

        composeRule.onNodeWithText("Show in Rankings").performClick()
        composeRule.onNodeWithTag(ShareTestTags.RANKING_NOT_NOW).performClick()
        assertEquals(listOf("show", "not now"), told)
    }

    @Test
    fun whileTheBoardIsStillArriving_theButtonWaits() {
        show(signedIn = true, enabled = false)
        composeRule.onNodeWithTag(ShareTestTags.RANKING_GO).assertIsNotEnabled()
    }

    @Test
    fun dark() {
        show(signedIn = false, dark = true)
        capture("show_ranking_dark")
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun onTheSmallestPhone_inLargeType_theButtonsAreInSight() {
        show(signedIn = false)
        capture("show_ranking_320_ru_large")
        composeRule.onNodeWithTag(ShareTestTags.RANKING_GO).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTestTags.RANKING_NOT_NOW).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-w360dp-h380dp-mdpi")
    fun onAFlipsCover() {
        show(signedIn = false)
        capture("show_ranking_flip_cover")
        composeRule.onNodeWithTag(ShareTestTags.RANKING_GO).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun onATablet() {
        show(signedIn = true)
        capture("show_ranking_tablet")
    }

    private fun show(signedIn: Boolean, enabled: Boolean = true, dark: Boolean = false) = composeRule.setContent {
        TierYourLifeTheme(darkTheme = dark) {
            ShowRankingSheet(pizzas, signedIn, enabled, onShow = { told += "show" }, onSignIn = { told += "sign in" }, onDismiss = { told += "not now" })
        }
    }

    private fun capture(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )

    private companion object {
        val pizzas = TierList(
            id = 1,
            title = "Pizza styles",
            takenFrom = "source",
            tiers = listOf(tier(1, "S", "#B03A32", 4), tier(2, "A", "#C06A25", 11), tier(3, "B", "#A98B1F", 3), tier(4, "C", "#3E8056", 4)),
        )

        fun tier(id: Long, label: String, colour: String, cards: Int) =
            Tier(id, label, colour, colour, List(cards) { TierItem(id * 100 + it, "Pizza $it", null) })
    }
}
