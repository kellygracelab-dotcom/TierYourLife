package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SPEC list-flow п. 5: the author first, a thumb on everyone else's, this reader's own with Withdraw, no counts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class RankingsSheetScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val day = 1_700_000_000_000L
    private val rankings = listOf(
        Ranking("r1", "Kyle H.", null, emptyList(), emptyList(), updatedAtMillis = day, likedByMe = true),
        Ranking("me", "Ann", null, emptyList(), emptyList(), updatedAtMillis = day, mine = true),
        Ranking("r2", "Marta", null, emptyList(), emptyList(), updatedAtMillis = day),
    )

    private val olenas = CommunityListUiState.Success(
        list = TierList(id = 0, title = "Films", tiers = emptyList()),
        authorName = "Olena M.",
        rankings = rankings,
        rankingCount = rankings.size,
    )
    private val house = CommunityListUiState.Success(
        list = TierList(id = 0, title = "Pizza styles", tiers = emptyList()),
        authorName = "",
        authorUid = "",
        editorial = true,
    )

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String, dark: Boolean, state: CommunityListUiState.Success = olenas) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                RankingsSheet(
                    state = state,
                    onDismiss = {},
                    onChoose = {},
                    onLoadMore = {},
                    onWithdraw = {},
                    onPlay = {},
                )
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun light() = capture("rankings_sheet_likes", dark = false)

    @Test
    fun dark() = capture("rankings_sheet_likes_dark", dark = true)

    // Designer, 20.11: the house's own placing under its own name and face, never "Someone".
    @Test
    fun theHouse() = capture("rankings_sheet_house_dark", dark = true, state = house.copy(rankings = rankings.take(1), rankingCount = 1))

    @Test
    fun nobodyYet() = capture("rankings_sheet_empty_dark", dark = true, state = house.copy(knowsTheirs = false))

    // UX review 23.12, item 18: with one's cards placed, the button shows one's own.
    @Test
    fun nobodyYet_andMineIsPlaced() = capture("rankings_sheet_first_mine", dark = false, state = olenas.copy(rankings = emptyList(), rankingCount = 0, arranged = true))

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun nobodyYet_onTheSmallestPhone() = capture("rankings_sheet_first_320_ru_large", dark = false, state = house.copy(knowsTheirs = false))

    // Codex BU05: the rankings that did not load say so in the sheet, with Try again.
    @Test
    fun readFailed() = capture("rankings_sheet_read_failed", dark = false, state = olenas.copy(rankings = emptyList(), rankingsReadFailed = true))

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
