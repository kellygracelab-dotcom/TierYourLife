package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Designer's brief of 25.12: a card's picture on the whole screen, from a tap, from its details and where nothing moves. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class PictureViewerTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()
    private val moves = mutableListOf<Triple<Long, Long, Int>>()
    private var list by mutableStateOf(board())

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    @Test
    fun aPickedCard_offersItsPicture_andIsStillPickedAfterIt() {
        setBoard()
        tap(COON)
        node(TierDetailTestTags.PICKED_NAME).assertTextEquals("Maine Coon")
        node(TierDetailTestTags.POOL_COUNT).assertTextEquals("Back to Cards left")

        node(TierDetailTestTags.VIEW_PICTURE).performClick()
        assertSays("Maine Coon, S, 1 of 4")
        node(TierDetailTestTags.PICTURE_CLOSE).performClick()

        gone()
        node(TierDetailTestTags.PICKED_NAME).assertTextEquals("Maine Coon")
        node(TierDetailTestTags.tierRow(TIER_A)).performClick()
        assertEquals(listOf(Triple(COON, TIER_A, 1)), moves)
    }

    @Test
    fun aPickedCard_stillMovesWithOneTap_andTheHeadStillReturnsIt() {
        setBoard()
        tap(COON)
        node(TierDetailTestTags.POOL_TOGGLE).performTouchInput { click(Offset(width / 4f, height / 2f)) }

        assertEquals(listOf(Triple(COON, POOL, 2)), moves)
        node(TierDetailTestTags.VIEW_PICTURE).assertDoesNotExist()
    }

    @Test
    fun aPoolCard_saysTapATier_andACardWithoutAPictureOffersNone() {
        setBoard()
        tap(LEFT)
        node(TierDetailTestTags.POOL_COUNT).assertTextEquals("Tap a tier")
        node(TierDetailTestTags.VIEW_PICTURE).assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(DOUBLE_TAP_GAP)
        tap(TEXT_ONLY)
        node(TierDetailTestTags.PICKED_NAME).assertTextEquals("Lykoi")
        node(TierDetailTestTags.VIEW_PICTURE).assertDoesNotExist()
    }

    @Test
    fun thePanel_keepsItsHeight_asACardIsPicked() {
        setBoard()
        val before = node(TierDetailTestTags.POOL_TOGGLE).fetchSemanticsNode().size.height
        tap(COON)
        assertEquals(before, node(TierDetailTestTags.POOL_TOGGLE).fetchSemanticsNode().size.height)
    }

    @Test
    fun theArrowsAndASwipe_goThroughTheBoardTopToBottom_passingCardsWithoutAPicture() {
        setBoard()
        open(COON)
        node(TierDetailTestTags.PICTURE_PREVIOUS).assertIsNotEnabled()

        node(TierDetailTestTags.PICTURE_NEXT).performClick()
        assertSays("Ragdoll, S, 2 of 4")
        node(TierDetailTestTags.PICTURE_VIEWER).performTouchInput { swipeLeft() }
        assertSays("Persian, A, 3 of 4")
        node(TierDetailTestTags.PICTURE_NEXT).performClick()
        assertSays("Siberian, Cards left, 4 of 4")
        node(TierDetailTestTags.PICTURE_NEXT).assertIsNotEnabled()
        node(TierDetailTestTags.PICTURE_PREVIOUS).assertIsEnabled()
        assertEquals(emptyList<Triple<Long, Long, Int>>(), moves)
    }

    @Test
    fun back_closesThePicture_andLeavesTheCardPicked() {
        setBoard()
        open(COON)
        androidx.test.espresso.Espresso.pressBack()

        gone()
        node(TierDetailTestTags.PICKED_NAME).assertIsDisplayed()
    }

    @Test
    fun aPullDown_closesIt_andAShortOneDoesNot() {
        setBoard()
        open(COON)
        node(TierDetailTestTags.PICTURE_VIEWER).performTouchInput { swipeDown(startY = centerY, endY = centerY + 60f, durationMillis = 600) }
        composeRule.waitForIdle()
        node(TierDetailTestTags.PICTURE_VIEWER).assertIsDisplayed()

        node(TierDetailTestTags.PICTURE_VIEWER).performTouchInput { swipeDown(startY = centerY, endY = bottom - 10f) }
        gone()
    }

    @Test
    fun zoomedIn_aSwipeMovesThePicture_ratherThanLeafing() {
        setBoard()
        open(COON)
        node(TierDetailTestTags.PICTURE_VIEWER).performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        node(TierDetailTestTags.PICTURE_VIEWER).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertSays("Maine Coon, S, 1 of 4")
    }

    @Test
    fun aDoubleTap_opensTheDetails_whosePictureOpensLarge_andClosingComesBackToThem() {
        setBoard()
        node(TierDetailTestTags.tile(COON)).performTouchInput { doubleClick() }
        val picture = node(TierDetailTestTags.MOVE_SHEET_PICTURE).fetchSemanticsNode().config
        assertEquals(listOf("Maine Coon"), picture.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals("View picture", picture.getOrNull(SemanticsActions.OnClick)?.label)
        node(TierDetailTestTags.MOVE_SHEET_PICTURE).performClick()
        assertSays("Maine Coon, S, 1 of 4")

        node(TierDetailTestTags.PICTURE_CLOSE).performClick()
        gone()
        node(TierDetailTestTags.MOVE_SHEET).assertIsDisplayed()
        node(TierDetailTestTags.moveSheetTierOption(TIER_A)).performClick()
        assertEquals(listOf(Triple(COON, TIER_A, 1)), moves)
    }

    @Test
    fun whereNothingCanBePlaced_oneTapOpensThePicture() {
        setBoard(readOnly = true)
        assertEquals("View picture", node(TierDetailTestTags.tile(PERSIAN)).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label)

        tap(PERSIAN)

        assertSays("Persian, A, 3 of 4")
    }

    @Test
    fun aReaderWhoCanPlaceCards_picksWithATap_asOnTheirOwn() {
        setBoard(readOnly = true, places = true)
        tap(PERSIAN)

        node(TierDetailTestTags.PICTURE_VIEWER).assertDoesNotExist()
        node(TierDetailTestTags.VIEW_PICTURE).assertIsDisplayed()
    }

    @Test
    fun aLongList_asksOnlyForThePicturesAround() {
        val many = List(266) { TierItem(id = 1_000L + it, title = "Card $it", imageUrl = "https://img.test/600x800/$it.jpg") }
        list = TierList(1, "Many", listOf(tier(TIER_S, "S", many), tier(POOL, "Pool", emptyList(), isPool = true)))
        setBoard()
        val large = { synchronized(pictures.asked) { pictures.asked.filter { it.isLarge() }.map { it.data }.toSet() } }
        composeRule.onNodeWithTag(TierDetailTestTags.tile(1_000)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).performClick()
        repeat(10) { node(TierDetailTestTags.PICTURE_NEXT).performClick() }

        assertSays("Card 10, S, 11 of 266")
        assertTrue("asked for ${large().size}", large().size <= 14)
    }

    @Test
    fun thePictureGone_whileOpen_closesTheViewer() {
        setBoard()
        open(COON)
        list = list.copy(tiers = list.tiers.map { t -> t.copy(items = t.items.filterNot { it.id == COON }) })
        gone()
    }

    private fun coil3.request.ImageRequest.isLarge() = precision == coil3.size.Precision.INEXACT && scale == coil3.size.Scale.FIT

    private fun open(id: Long) {
        tap(id)
        node(TierDetailTestTags.VIEW_PICTURE).performClick()
        node(TierDetailTestTags.PICTURE_VIEWER).assertIsDisplayed()
    }

    private fun tap(id: Long) = node(TierDetailTestTags.tile(id)).performClick()

    private fun gone() {
        composeRule.waitForIdle()
        node(TierDetailTestTags.PICTURE_VIEWER).assertDoesNotExist()
    }

    private fun assertSays(words: String) {
        composeRule.waitForIdle()
        assertEquals(listOf(words), node(TierDetailTestTags.PICTURE_NAME).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
    }

    private fun node(tag: String): SemanticsNodeInteraction = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun setBoard(readOnly: Boolean = false, places: Boolean = false) = composeRule.setContent {
        CompositionLocalProvider(LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory()) {
            TierYourLifeTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(list),
                    actions = TierDetailActions(onMoveItem = { id, to, at -> moves += Triple(id, to, at) }, placesWhenReadOnly = places),
                    readOnly = readOnly,
                )
            }
        }
    }

    private fun board() = TierList(
        id = 1,
        title = "Cat breeds",
        tiers = listOf(
            tier(TIER_S, "S", listOf(cat(COON, "Maine Coon"), cat(RAGDOLL, "Ragdoll"))),
            tier(TIER_A, "A", listOf(cat(PERSIAN, "Persian"))),
            tier(POOL, "Pool", listOf(TierItem(TEXT_ONLY, "Lykoi", null), cat(LEFT, "Siberian")), isPool = true),
        ),
    )

    private fun cat(id: Long, name: String) = TierItem(id = id, title = name, imageUrl = "https://img.test/900x1200/$id.jpg")

    private fun tier(id: Long, label: String, items: List<TierItem>, isPool: Boolean = false) =
        Tier(id = id, label = label, colorLight = "#B03A32", colorDark = "#F1948C", items = items, isPool = isPool)

    private companion object {
        const val TIER_S = 1L
        const val TIER_A = 2L
        const val POOL = 6L
        const val COON = 100L
        const val RAGDOLL = 101L
        const val PERSIAN = 102L
        const val TEXT_ONLY = 200L
        const val LEFT = 201L
        const val DOUBLE_TAP_GAP = 1_000L
    }
}
