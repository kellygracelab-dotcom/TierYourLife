package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A tablet's and an open fold's header of someone else's list, in one line (UX review 23.12, item 19). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class WideHeaderScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val board = TierList(
        id = 0,
        title = "Monster Energy",
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Ultra White", null), TierItem(3, "Juiced", null))),
            Tier(id = 1, label = "A", colorLight = "#C06A25", colorDark = "#F2B27A", items = listOf(TierItem(4, "Mango Loco", null))),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = listOf(TierItem(2, "Pipeline Punch", null))),
        ),
    )
    private val yours = CommunityListUiState.Success(
        list = board,
        authorName = "Olena M.",
        authorUid = "olena",
        showing = Showing.Mine,
        arranged = true,
        unsaved = true,
    )

    private val shown = mutableListOf<Showing>()

    private fun capture(name: String, state: CommunityListUiState.Success, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                // As AppRoot says it: a Flip's cover is glanceable, without the side panel.
                val window = LocalWindowInfo.current.containerSize
                val shape = with(LocalDensity.current) { WindowShape.of(window.width.toDp(), window.height.toDp()) }
                CompositionLocalProvider(LocalLayoutDirection provides direction, LocalWindowShape provides shape) {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onShow = { shown += it },
                    onPlay = {},
                    onStartOver = { startedOver++ },
                )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private val templated = yours.copy(section = null, follow = FollowState(false), rankingCount = 24, signedIn = true)
    private var startedOver = 0

    @Test
    @Config(qualifiers = TABLET)
    fun onATablet_everythingIsInOneLine() {
        capture("wide_header_tablet", templated)
        val title = composeRule.onNodeWithText("Monster Energy").fetchSemanticsNode().boundsInRoot
        listOf("Author’s ranking", "Yours · Unsaved", "Share", "Save my version", "24 rankings", "Follow").forEach { words ->
            val at = composeRule.onNodeWithText(words).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("$words at $at", at.top < title.bottom + 30)
        }
        composeRule.onNodeWithText("Yours · Unsaved").assertIsSelected()
        composeRule.onNodeWithText("Author’s ranking").performClick()
        composeRule.runOnIdle { assertEquals(listOf(Showing.Theirs), shown) }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun beforeAVersion_theTabsRoomIsKept() {
        capture("wide_header_tablet_theirs", templated.copy(arranged = false, unsaved = false, showing = Showing.Theirs))
        composeRule.onNodeWithText("Yours").assertDoesNotExist()
        composeRule.onNodeWithText("Save a copy").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun aGuest_dark() = capture("wide_header_tablet_guest_dark", templated.copy(signedIn = false), dark = true)

    @Test
    @Config(qualifiers = "ar-w1280dp-h800dp-land-mdpi")
    fun inArabic() = capture("wide_header_tablet_ar", templated, direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "de-w800dp-h1280dp-mdpi")
    fun upright_inGerman_theTabsTakeTheirOwnLine() = capture("wide_header_upright_de", templated)

    @Test
    @Config(qualifiers = "ru-w800dp-h1280dp-mdpi")
    fun upright_inRussian_theSectionGivesWayToTheNumbers() {
        capture("wide_header_upright_ru_section", templated.copy(section = "film_tv", signedIn = false))
        listOf("4 карточки", "24 рейтинга").forEach { assertFalse("$it is cut", cut(it)) }
        assertTrue("the section has room after all", cut("Кино и сериалы"))
    }

    @Test
    @Config(qualifiers = "en-w841dp-h673dp-land-mdpi", fontScale = 1.3f)
    fun aGuest_inLargeType_saveHasRoomAroundItsTwoLines() {
        capture("wide_header_841x673_guest_large", templated.copy(signedIn = false))
        val button = composeRule.onNodeWithTag(CommunityListTestTags.SAVE).fetchSemanticsNode().boundsInRoot
        val first = composeRule.onNodeWithText("Save my version", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val second = composeRule.onNodeWithText("On this device", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("$first in $button", first.top - button.top >= 4)
        assertTrue("$second in $button", button.bottom - second.bottom >= 4)
    }

    private fun cut(words: String): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(words).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().isLineEllipsized(0)
    }

    @Test
    @Config(qualifiers = "en-w800dp-h1280dp-mdpi")
    fun upright() = capture("wide_header_upright", templated)

    @Test
    @Config(qualifiers = "en-w800dp-h1280dp-mdpi")
    fun upright_everyCardPlaced() {
        val cards = board.tiers.last().items
        val placed = board.copy(tiers = board.tiers.map { if (it.isPool) it.copy(items = emptyList()) else if (it.id == 1L) it.copy(items = it.items + cards) else it })
        capture("wide_header_upright_placed", templated.copy(list = placed, mine = placed))
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-w841dp-h673dp-land-mdpi", fontScale = 1.3f)
    fun onAnOpenFold_inRussian_inLargeType() {
        capture("wide_header_841x673_ru_large", templated)
        listOf("от Olena M.", "Подписаться", "4 карточки", "24 рейтинга").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "en-w673dp-h841dp-mdpi")
    fun onAnOpenFold_upright() {
        capture("wide_header_673x841", templated)
        composeRule.onNodeWithTag(CommunityListTestTags.SHARE_LINK).assertIsDisplayed()
        listOf("Save my version", "Author’s ranking", "Yours · Unsaved").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "en-w360dp-h380dp-mdpi")
    fun onAFlipsCover_saveIsReadWhole() {
        capture("wide_header_flip_cover", templated)
        composeRule.onNodeWithText("see Olena M.’s", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityListTestTags.BAR_AUTHOR).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun aLongTitle_givesWayToTheTabs() =
        board.copy(title = "Every Monster Energy flavour ever sold in Europe, from the first can to the last").let {
            capture("wide_header_tablet_long_title", templated.copy(list = it, mine = it))
        }

    private companion object {
        const val TABLET = "en-w1280dp-h800dp-land-mdpi"
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
    }
}
