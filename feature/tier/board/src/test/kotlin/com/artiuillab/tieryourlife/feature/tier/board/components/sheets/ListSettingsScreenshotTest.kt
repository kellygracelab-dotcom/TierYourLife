package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ReadyColours
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.note.NoCalls
import com.artiuillab.tieryourlife.feature.tier.board.components.note.Thoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsState
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsTrouble
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** List settings as cards (Designer 02.01.2027, variant A): each state, width, language and colour, the whole screen at once. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = TALL_360)
class ListSettingsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var added = 0
    private var list = OUT
    private var signedIn = true
    private var behind = false
    private var awaiting = false
    private var review: UpdateReview? = null
    private var error: PublishError? = null
    private var original: (() -> Unit)? = null
    private var thoughts: ThoughtsState? = null

    @Test
    fun upToDate_dark() = capture("list_settings_up_to_date_dark", dark = true)

    @Test
    fun upToDate_light() = capture("list_settings_up_to_date")

    @Test
    fun changed_dark() {
        behind = true
        capture("list_settings_changed_dark", dark = true)
    }

    @Test
    fun awaitingApproval() {
        awaiting = true
        capture("list_settings_awaiting_dark", dark = true)
        composeRule.onNodeWithText("Up to date").assertDoesNotExist()
    }

    @Test
    fun updateRefused() {
        review = UpdateReview.Refused("Words in a card")
        capture("list_settings_update_refused")
        composeRule.onNodeWithText("Up to date").assertDoesNotExist()
    }

    @Test
    fun publishRefused() {
        list = previewTierList
        error = PublishError.PictureRefused
        capture("list_settings_publish_refused")
    }

    @Test
    fun notPublished_dark() {
        list = previewTierList
        capture("list_settings_not_published_dark", dark = true)
        composeRule.onNodeWithText("Only you see it. Publish it, and anyone can open and rank it").assertExists()
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY).assertDoesNotExist()
    }

    @Test
    fun empty_leadsToItsCards() {
        list = previewTierList.copy(tiers = previewTierList.tiers.map { it.copy(items = emptyList()) })
        capture("list_settings_empty")
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_PUBLISH).assertIsNotEnabled()
        composeRule.onNodeWithText("Not published").assertHasClickAction().performTouchInput { click(Offset(centerX, 20.dp.toPx())) }
        assertEquals(1, added)
    }

    @Test
    fun thoughtsOff() {
        list = WRITTEN
        thoughts = ThoughtsState(ListNotes(version = 1, show = false))
        capture("list_settings_thoughts_off")
    }

    @Test
    fun thoughtsShown_dark() {
        list = WRITTEN
        behind = true
        thoughts = ThoughtsState(ListNotes(version = 1, show = true, hidden = setOf("w2"), out = mapOf("w0" to "Words 0")), behind = true)
        capture("list_settings_thoughts_shown_dark", dark = true)
    }

    @Test
    fun thoughtsNotTurnedOff() {
        list = WRITTEN
        thoughts = ThoughtsState(ListNotes(version = 1, show = true, out = mapOf("w0" to "Words 0")), trouble = ThoughtsTrouble.StillShown)
        capture("list_settings_thoughts_off_failed")
    }

    @Test
    fun guest() {
        list = previewTierList
        signedIn = false
        capture("list_settings_guest")
    }

    @Test
    fun rankingOfSomebodysList() {
        list = OUT.copy(takenFrom = "source", rankingOf = "source", authorName = "Ann")
        original = {}
        capture("list_settings_ranking")
        composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY).assertDoesNotExist()
    }

    @Test
    fun ownCover() {
        list = OUT.copy(coverImageUrl = "https://img.test/cover.jpg")
        capture("list_settings_own_cover")
    }

    @Test
    @Config(qualifiers = TALL_411)
    fun wide() = capture("list_settings_411")

    @Test
    @Config(qualifiers = "ru-w360dp-h1800dp-normal-long-notround-port-xhdpi-keyshidden-nonav")
    fun russian_largeText() = capture("list_settings_ru_large_dark", dark = true, fontScale = 1.3f)

    @Test
    @Config(qualifiers = "de-$TALL_360")
    fun german() {
        behind = true
        capture("list_settings_de_dark", dark = true)
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$TALL_360")
    fun arabic() = capture("list_settings_ar", direction = LayoutDirection.Rtl)

    @Test
    fun matcha() = capture("list_settings_matcha", colour = MATCHA)

    @Test
    fun matcha_dark() = capture("list_settings_matcha_dark", dark = true, colour = MATCHA)

    @Test
    @Config(qualifiers = "w673dp-h1500dp-large-notlong-notround-port-mdpi-keyshidden-nonav")
    fun fold() = capture("list_settings_fold")

    @Test
    @Config(qualifiers = "w1280dp-h1500dp-xlarge-notlong-notround-land-mdpi-keyshidden-nonav")
    fun tablet() = capture("list_settings_tablet")

    // Two words that fit stand side by side, equally wide; Russian at 1.3 does not and goes one under another, whole.
    @Test
    fun updateAndShare_shareTheRow() {
        show()
        val update = composeRule.onNodeWithTag(TierDetailTestTags.UPDATE_PUBLISHED).getBoundsInRoot()
        val share = composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_SHARE_LINK).getBoundsInRoot()
        assertEquals(update.top, share.top)
        assertEquals((update.right - update.left).value, (share.right - share.left).value, 1f)
        assertEquals(48f, (update.bottom - update.top).value, 1f)
    }

    @Test
    @Config(qualifiers = "ru-$TALL_360")
    fun longerWords_standOneUnderAnother() {
        show(fontScale = 1.3f)
        val update = composeRule.onNodeWithTag(TierDetailTestTags.UPDATE_PUBLISHED).getBoundsInRoot()
        val share = composeRule.onNodeWithTag(TierDetailTestTags.SETTINGS_SHARE_LINK).getBoundsInRoot()
        assertTrue(update.bottom < share.top)
        assertEquals(update.left, share.left)
        assertEquals(update.right, share.right)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-normal-notlong-notround-port-xhdpi-keyshidden-nonav")
    fun smallScreen_largeText_reachesEveryRow() {
        show(fontScale = 1.3f)
        listOf(
            TierDetailTestTags.COVER_ROW,
            TierDetailTestTags.LIST_SETTINGS_MODE_RANKED,
            TierDetailTestTags.CORNER_ON_CARDS,
            TierDetailTestTags.SETTINGS_TAKE_DOWN,
            TierDetailTestTags.SETTINGS_DELETE_LIST,
        ).forEach { composeRule.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/list_settings_320_large_end.png", roborazziOptions = OPTIONS)
    }

    // What TalkBack is told: a choice of three and two switches; the signs beside the words say nothing of their own.
    @Test
    fun rolesAndStates_areSaid_andSignsAreSilent() {
        show()
        node(TierDetailTestTags.LIST_SETTINGS_MODE_WRAP).assertIsSelected().assert(hasRole(Role.RadioButton)).assert(saysOnly("Wrapped rows", "Every card visible, rows grow taller"))
        node(TierDetailTestTags.LIST_SETTINGS_MODE_STRIP).assertIsNotSelected().assert(hasRole(Role.RadioButton))
        node(TierDetailTestTags.LIST_SETTINGS_MODE_RANKED).assertIsNotSelected().assert(hasRole(Role.RadioButton))
        node(TierDetailTestTags.NAMES_ON_CARDS).assertIsOn().assert(hasRole(Role.Switch))
            .assert(saysOnly("Names on cards", "A strip with the name at the bottom of each picture"))
        node(TierDetailTestTags.CORNER_ON_CARDS).assertIsOn().assert(hasRole(Role.Switch))
        node(TierDetailTestTags.CATEGORY_ROW).assert(saysNothingButItsText())
        composeRule.onNodeWithText("Published").assert(saysOnly("Published"))
        composeRule.onNodeWithText("Up to date").assert(saysOnly("Up to date"))
    }

    private fun node(tag: String): SemanticsNodeInteraction = composeRule.onNodeWithTag(tag)

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun saysNothingButItsText() = SemanticsMatcher("has no description") { it.config.getOrNull(SemanticsProperties.ContentDescription) == null }

    private fun saysOnly(vararg words: String) = SemanticsMatcher("says only ${words.toList()}") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.map { it.text } == words.toList() &&
            node.config.getOrNull(SemanticsProperties.ContentDescription) == null
    }

    private fun show(
        dark: Boolean = false,
        fontScale: Float = 1f,
        colour: ThemeColour = ThemeColour.Lavender,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalWindowShape provides WindowShape.of(maxWidth, minOf(maxHeight, 900.dp)),
                    LocalShortWindow provides false,
                    LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory(),
                    LocalDensity provides Density(density.density, fontScale),
                    LocalLayoutDirection provides direction,
                ) {
                    TierYourLifeTheme(darkTheme = dark, colour = colour) {
                        Surface(color = MaterialTheme.colorScheme.background) {
                            TierListSettingsScreenContent(
                                list = list,
                                onBack = {},
                                onAddTier = { _, _, _, _ -> },
                                onSetDisplayMode = {},
                                signedIn = signedIn,
                                publishError = error,
                                publishedIsBehind = behind,
                                awaitingApproval = awaiting,
                                updateReview = review,
                                onPublish = {},
                                onAddCards = { added++ },
                                onShareLink = {},
                                onSeeInCommunity = {},
                                onOpenOriginal = original,
                                onReturnAllToPool = {},
                                onDeleteList = {},
                                hasWords = true,
                                thoughts = thoughts?.let { Thoughts(it, NoCalls) },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun capture(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
        colour: ThemeColour = ThemeColour.Lavender,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        show(dark, fontScale, colour, direction)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
        val OUT: TierList = previewTierList.copy(publishedId = "p", category = "film_tv")
        val WRITTEN: TierList = OUT.copy(
            tiers = OUT.tiers.map { tier ->
                tier.copy(items = tier.items.map { if (it.id < 3) it.copy(uid = "w${it.id}", note = CardNote("Words ${it.id}", 1, 1)) else it })
            },
        )
        val MATCHA: ThemeColour = ReadyColours.colourOf(ReadyColours.MATCHA, 0)
    }
}

private const val TALL_360 = "w360dp-h1500dp-normal-long-notround-port-xhdpi-keyshidden-nonav"
private const val TALL_411 = "w411dp-h1500dp-normal-long-notround-port-xhdpi-keyshidden-nonav"
