package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierListSettingsScreenContent
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Publication group: the bar's button before, then the status with Update, Share and Open in Community; Take it down is under Careful (Danylo, 16.11.2026; 23.11; 26.11). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsPublishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val published = mutableListOf<Publishing>()
    private val setPublic = mutableListOf<Boolean>()
    private var viewed = 0
    private var shared = 0

    @Test
    fun ownUnpublished_theButtonPublishesAtOnce() {
        show(previewTierList)
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_PUBLISH).performClick()
        assertEquals(listOf(Publishing.Publish), published)
        capture("settings_publish_own")
    }

    @Test
    fun aCopy_offersToShowItInRankings() {
        show(previewTierList.copy(takenFrom = "source", authorName = "Ann"))
        composeRule.onNodeWithText("Show in Rankings").performClick()
        assertEquals(listOf(Publishing.ShareRanking), published)
        capture("settings_publish_ranking")
    }

    @Test
    fun published_saysSo_andTakeDownIsUnderCareful() {
        show(previewTierList.copy(publishedId = "p"))
        composeRule.onNodeWithText("PUBLICATION").assertExists()
        composeRule.onNodeWithText("Published ✓").assertExists()
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_PUBLISH).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.UNPUBLISHED_CHANGES).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_TAKE_DOWN).performScrollTo().performClick()
        assertEquals(listOf(false), setPublic)
        composeRule.onRoot().performTouchInput { swipeDown() }
        capture("settings_published")
    }

    @Test
    fun published_opensInCommunity_underThatName() {
        show(previewTierList.copy(publishedId = "p"))
        composeRule.onNodeWithText("View").assertDoesNotExist()
        composeRule.onNodeWithText("Open in Community").performClick()
        assertEquals(1, viewed)
    }

    @Test
    fun published_sharesItsLink_asTheBarDoes() {
        show(previewTierList.copy(publishedId = "p"))
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_SHARE_LINK).performClick()
        assertEquals(1, shared)
    }

    @Test
    fun beingTakenDown_offersNeitherOpenNorShare() {
        show(previewTierList.copy(publishedId = "p"), publicPending = false)
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_SHARE_LINK).assertDoesNotExist()
    }

    @Test
    fun aRanking_opensTheListItAnswers_fromItsOwnRow_once() {
        var original = 0
        composeRule.setContent {
            TierYourLifeTheme {
                TierListSettingsScreenContent(
                    list = previewTierList.copy(takenFrom = "source", rankingOf = "source", authorName = "Ann"),
                    onBack = {},
                    onAddTier = { _, _, _, _ -> },
                    onSetDisplayMode = {},
                    signedIn = true,
                    onSeeInCommunity = { viewed++ },
                    onOpenOriginal = { original++ },
                )
            }
        }
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.OPEN_ORIGINAL_ROW).performClick()
        assertEquals(1, original)
        assertEquals(0, viewed)
    }

    @Test
    fun publishedAndChanged_offersUpdate_theSameAsTheBar() {
        show(previewTierList.copy(publishedId = "p"), behind = true, dark = true)
        composeRule.onNodeWithText("Changes not published yet").assertExists()
        composeRule.onNodeWithTag(TierDetailTestTags.UPDATE_PUBLISHED).performClick()
        assertEquals(listOf(Publishing.Update), published)
        capture("settings_published_update_dark")
    }

    @Test
    fun anUpdateUnderReview_saysOthersSeeThePreviousVersion() {
        show(previewTierList.copy(publishedId = "p"), updateReview = UpdateReview.Waiting)
        composeRule.onNodeWithText("Update under review. Until then others see the previous version.").assertExists()
    }

    @Test
    fun aRefusedUpdate_saysWhy() {
        show(previewTierList.copy(publishedId = "p"), updateReview = UpdateReview.Refused("Words in a card"))
        composeRule.onNodeWithText("Your last update was not approved: Words in a card. Others see the previous version.").assertExists()
    }

    @Test
    fun aRefusedUpdate_withNoReason_stillSaysSo() {
        show(previewTierList.copy(publishedId = "p"), updateReview = UpdateReview.Refused(""))
        composeRule.onNodeWithText("Your last update was not approved. Others see the previous version.").assertExists()
    }

    @Test
    fun aRanking_saysNothingOfAnUpdateUnderReview() {
        show(previewTierList.copy(takenFrom = "source", rankingOf = "source", publishedId = "p", authorName = "Ann"), updateReview = UpdateReview.Waiting)
        composeRule.onNodeWithTag(TierDetailTestTags.UPDATE_REVIEW).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "+ru")
    fun inRankings_inRussian() {
        show(previewTierList.copy(takenFrom = "source", rankingOf = "source", publishedId = "p", authorName = "Ann"))
        composeRule.onNodeWithText("В рейтингах ✓").assertExists()
        capture("settings_ranked_ru")
    }

    private fun show(
        list: TierList,
        behind: Boolean = false,
        dark: Boolean = false,
        publicPending: Boolean? = null,
        updateReview: UpdateReview? = null,
    ) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    TierListSettingsScreenContent(
                    list = list,
                    onBack = {},
                    onAddTier = { _, _, _, _ -> },
                    onSetDisplayMode = {},
                    signedIn = true,
                    publishedIsBehind = behind,
                    publicPending = publicPending,
                    updateReview = updateReview,
                    onSetPublic = { setPublic += it },
                    onPublish = { published += it },
                    onSeeInCommunity = { viewed++ },
                    onShareLink = { shared++ },
                )
                }
            }
        }
    }

    private fun capture(name: String) {
        composeRule.onRoot().captureRoboImage(
            "src/test/screenshots/$name.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
        )
    }
}
