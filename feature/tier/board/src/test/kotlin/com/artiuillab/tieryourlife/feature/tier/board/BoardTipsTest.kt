package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.tips.InMemoryTipMemory
import com.artiuillab.tieryourlife.core.theme.tips.LocalTipMemory
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.tips.TipTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The newcomer's three tips on a board (artboards 47–50): when each shows, what closes it, and how it looks. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = BoardTipsTest.PHONE_PORTRAIT)
class BoardTipsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun board(placed: Int, inPool: Int): TierList {
        val cards = (1L..(placed + inPool).toLong()).map { TierItem(id = it, title = "Card $it", imageUrl = null) }
        return TierList(
            id = 1,
            title = "Sci-fi films",
            tiers = listOf(
                Tier(id = 10, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = cards.take(placed)),
                Tier(id = 20, label = "A", colorLight = "#C06A25", colorDark = "#E9A867", items = emptyList()),
                Tier(id = 30, label = "B", colorLight = "#A98B1F", colorDark = "#D8C05A", items = emptyList()),
                Tier(id = POOL, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = cards.drop(placed), isPool = true),
            ),
        )
    }

    private fun show(
        list: TierList,
        memory: InMemoryTipMemory,
        actions: TierDetailActions = TierDetailActions(),
        dark: Boolean = false,
        direction: LayoutDirection = LayoutDirection.Ltr,
        layout: BoardLayoutMemory = InMemoryBoardLayoutMemory(),
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalTipMemory provides memory, LocalLayoutDirection provides direction, LocalBoardLayoutMemory provides layout) {
                TierYourLifeTheme(darkTheme = dark) {
                    TierDetailScreenContent(state = TierDetailUiState.Success(list), actions = actions)
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun tips(vararg seen: Tip) = InMemoryTipMemory(off = false, seen = seen.toSet())

    @Test
    fun whichTip_followsWhatThePersonHasDone() {
        val fresh = tips()
        assertEquals(Tip.Place, fresh.tipFor(board(placed = 0, inPool = 10), readOnly = false, canAdd = true, canPlay = true))
        assertEquals(Tip.Add, fresh.tipFor(board(placed = 0, inPool = 0), readOnly = false, canAdd = true, canPlay = true))
        assertNull("someone else's list has no Add", fresh.tipFor(board(placed = 0, inPool = 0), readOnly = false, canAdd = false, canPlay = true))
        assertNull("not before the first card", fresh.tipFor(board(placed = 2, inPool = 8), readOnly = false, canAdd = true, canPlay = true))

        val placedOne = tips(Tip.Place)
        assertEquals(Tip.Play, placedOne.tipFor(board(placed = 1, inPool = 7), readOnly = false, canAdd = true, canPlay = true))
        assertNull("under eight cards", placedOne.tipFor(board(placed = 1, inPool = 6), readOnly = false, canAdd = true, canPlay = true))
        assertNull("no Play here", placedOne.tipFor(board(placed = 1, inPool = 9), readOnly = false, canAdd = true, canPlay = false))
        assertNull(tips(Tip.Place, Tip.Play).tipFor(board(placed = 1, inPool = 9), readOnly = false, canAdd = true, canPlay = true))

        assertNull("the author's ranking, read", fresh.tipFor(board(placed = 0, inPool = 10), readOnly = true, canAdd = false, canPlay = true))
        assertNull("no more tips", InMemoryTipMemory(off = true).tipFor(board(placed = 0, inPool = 10), readOnly = false, canAdd = true, canPlay = true))
    }

    @Test
    fun placeTip_ringsTheFirstCard_andGotItPutsItAwayForGood() {
        val memory = tips()
        show(board(placed = 0, inPool = 10), memory)

        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertIsDisplayed()
        composeRule.onNodeWithTag(TipTestTags.RING).assertIsDisplayed()
        composeRule.onNodeWithTag(TipTestTags.GOT_IT).performClick()

        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertDoesNotExist()
        assertTrue(memory.seen(Tip.Place))
        assertFalse(memory.off)
    }

    // UX review 23.12, item 15: the ring said the card was picked, and the tier it asked for opened its settings.
    @Test
    fun theRingedCard_isPicked_andTheTierTappedTakesIt() {
        val memory = tips()
        val moved = mutableListOf<Pair<Long, Long>>()
        show(board(placed = 0, inPool = 10), memory, TierDetailActions(onMoveItem = { id, tier, _ -> moved += id to tier }))

        composeRule.onNodeWithTag(TierDetailTestTags.tierBand(10)).performClick()

        assertEquals(listOf(1L to 10L), moved)
        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertDoesNotExist()
        composeRule.onNodeWithText("Edit tier").assertDoesNotExist()
        assertTrue(memory.seen(Tip.Place))
    }

    @Test
    fun theTipPutAway_letsTheCardGo_andATierOpensItsSettings() {
        val moved = mutableListOf<Long>()
        show(board(placed = 0, inPool = 10), tips(), TierDetailActions(onMoveItem = { id, _, _ -> moved += id }))
        composeRule.onNodeWithTag(TipTestTags.GOT_IT).performClick()

        composeRule.onNodeWithTag(TierDetailTestTags.tierBand(10)).performClick()

        composeRule.onNodeWithText("Edit tier").assertExists()
        assertTrue(moved.isEmpty())
    }

    @Test
    fun aTapPastTheTip_onNothing_letsTheCardGo() {
        val moved = mutableListOf<Long>()
        show(board(placed = 0, inPool = 10), tips(), TierDetailActions(onMoveItem = { id, _, _ -> moved += id }))
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performTouchInput { longClick() }

        composeRule.onNodeWithTag(TierDetailTestTags.tierBand(10)).performClick()

        assertTrue(moved.isEmpty())
    }

    @Test
    fun noMoreTips_turnsThemAllOff() {
        val memory = tips()
        show(board(placed = 0, inPool = 10), memory)

        composeRule.onNodeWithTag(TipTestTags.NO_MORE).performClick()

        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertDoesNotExist()
        assertTrue(memory.off)
    }

    @Test
    fun aTapElsewhere_closesTheTip_andStillDoesWhatItWasFor() {
        val memory = tips()
        var played = 0
        show(board(placed = 0, inPool = 10), memory, TierDetailActions(onPlay = { played++ }))

        composeRule.onNodeWithTag(TierDetailTestTags.PLAY).performClick()

        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertDoesNotExist()
        assertEquals(1, played)
        assertTrue(memory.seen(Tip.Place))
    }

    @Test
    fun doingIt_isAsGoodAsBeingTold() {
        val memory = tips()
        val moved = mutableListOf<Long>()
        var heard: TierDetailActions? = null
        val list = board(placed = 0, inPool = 10)
        composeRule.setContent {
            CompositionLocalProvider(LocalTipMemory provides memory) {
                TierYourLifeTheme {
                    BoardTips(list, TierDetailActions(onMoveItem = { id, _, _ -> moved += id }, onPlay = {}), readOnly = false) { heard = it }
                }
            }
        }
        composeRule.waitForIdle()
        val actions = heard!!

        actions.onMoveItem(1, POOL, 0)
        assertFalse("back to the pool is not placing", memory.seen(Tip.Place))
        actions.onMoveItem(1, 10, 0)
        assertTrue(memory.seen(Tip.Place))
        actions.onPlay!!()
        assertTrue(memory.seen(Tip.Play))
        actions.onAddClick!!()
        assertTrue(memory.seen(Tip.Add))
        assertEquals(listOf(1L, 1L), moved)
    }

    @Test
    fun withTheTipsOff_theBoardIsAsItWas() {
        show(board(placed = 0, inPool = 10), InMemoryTipMemory())

        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertDoesNotExist()
    }

    // Codex AU02: a name alone makes a card without a picture; only a chosen result brings one.
    @Test
    fun addHintMatchesNameOnlyAndCataloguePaths() {
        show(board(placed = 0, inPool = 0), tips())

        composeRule.onNodeWithText("Type a name, or pick a result to bring its picture.", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("the picture comes with it", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun placeTip_light() = capture("tip_place_light", board(placed = 0, inPool = 10), tips())

    @Test
    fun placeTip_dark() = capture("tip_place_dark", board(placed = 0, inPool = 10), tips(), dark = true)

    @Test
    fun playTip_light() = capture("tip_play_light", board(placed = 1, inPool = 24), tips(Tip.Place), TierDetailActions(onPlay = {}))

    // Designer, 24.12, point 8: the Play tip hid the card just placed.
    private fun boundsOf(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun dp(value: Int): Float = with(composeRule.density) { value.dp.toPx() }

    /** Five tiers, one card in the [tier]-th, the rest in the pool. */
    private fun oneIn(tier: Int): TierList {
        val cards = (1L..12L).map { TierItem(id = it, title = "Card $it", imageUrl = null) }
        val tiers = listOf("S", "A", "B", "C", "D").mapIndexed { at, label ->
            Tier(id = at + 1L, label = label, colorLight = "#B03A32", colorDark = "#F1948C", items = cards.take(1).takeIf { at == tier }.orEmpty())
        }
        return TierList(id = 1, title = "Sci-fi films", tiers = tiers + Tier(POOL, "Pool", "#000000", "#000000", cards.drop(1), isPool = true))
    }

    private val play = TierDetailActions(onPlay = {}, onAddClick = {})

    @Test
    fun playTip_standsOverTheTray_clearOfThePlacedCard() {
        show(oneIn(tier = 0), tips(Tip.Place), play)

        val bubble = boundsOf(TipTestTags.BUBBLE)
        assertEquals(boundsOf(TierDetailTestTags.POOL_PANEL).top - dp(8), bubble.bottom, 1f)
        assertEquals(boundsOf(TierDetailTestTags.POOL_PANEL).right - dp(12), bubble.right, 1f)
        assertFalse(bubble.overlaps(boundsOf(TierDetailTestTags.tile(1))))
        composeRule.onNodeWithTag(TipTestTags.RING).assertIsDisplayed()
    }

    @Test
    fun playTip_inArabic_standsAtTheLinesEnd() {
        show(oneIn(tier = 0), tips(Tip.Place), play, direction = LayoutDirection.Rtl)

        assertEquals(dp(12), boundsOf(TipTestTags.BUBBLE).left, 1f)
    }

    @Test
    @Config(qualifiers = CI_EMULATOR)
    fun playTip_overACardLowOnASmallScreen_goesBackUnderPlay() {
        // B is the lowest tier whole on this screen, right over the tray.
        show(oneIn(tier = 2), tips(Tip.Place), play)

        val bubble = boundsOf(TipTestTags.BUBBLE)
        assertTrue(bubble.top > boundsOf(TierDetailTestTags.PLAY).bottom)
        assertTrue(bubble.bottom < boundsOf(TierDetailTestTags.POOL_PANEL).top - dp(8) - 1f)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/tip_play_320x640_low.png", roborazziOptions = OPTIONS)
    }

    // Coordinator, 24.12, build 806: seven pixels over the card in B sent the tip under Play, over two cards in S.
    @Test
    @Config(qualifiers = SAMSUNG)
    fun playTip_overATallTray_coversNoCard() {
        val cards = (1L..8L).map { TierItem(id = it, title = "Card $it", imageUrl = null) }
        val placed = listOf(cards.take(2), cards.subList(2, 3), cards.subList(3, 4), emptyList(), emptyList())
        val tiers = listOf("S", "A", "B", "C", "D").mapIndexed { at, label ->
            Tier(id = at + 1L, label = label, colorLight = "#B03A32", colorDark = "#F1948C", items = placed[at])
        }
        val list = TierList(id = 1, title = "Films", tiers = tiers + Tier(POOL, "Pool", "#000000", "#000000", cards.drop(4), isPool = true))
        show(list, tips(Tip.Place), play, layout = InMemoryBoardLayoutMemory().apply { oneCardAtATime = true })

        val bubble = boundsOf(TipTestTags.BUBBLE)
        for (id in 1L..4L) assertFalse("card $id", bubble.overlaps(boundsOf(TierDetailTestTags.tile(id))))
        assertTrue("above the tray's own buttons", bubble.bottom <= boundsOf(TierDetailTestTags.POOL_PANEL).top + dp(18) + 1f)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/tip_play_tall_tray.png", roborazziOptions = OPTIONS)
    }

    @Test
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun playTip_withThePoolBeside_standsAtTheBoardsFoot() {
        show(oneIn(tier = 0), tips(Tip.Place), play)

        val bubble = boundsOf(TipTestTags.BUBBLE)
        assertTrue(bubble.right < boundsOf(TierDetailTestTags.POOL_COLUMN).left)
        assertEquals(composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom - dp(12), bubble.bottom, 1f)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/tip_play_landscape.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun addTip_light() = capture("tip_add_light", board(placed = 0, inPool = 0), tips())

    @Test
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun placeTip_besideTheColumn_landscape() = capture("tip_place_landscape", board(placed = 0, inPool = 10), tips())

    @Test
    @Config(qualifiers = CI_EMULATOR)
    fun placeTip_onTheSmallestPhone() = capture("tip_place_320x640", board(placed = 0, inPool = 10), tips())

    private fun capture(name: String, list: TierList, memory: InMemoryTipMemory, actions: TierDetailActions = TierDetailActions(), dark: Boolean = false) {
        show(list, memory, actions, dark)
        composeRule.onNodeWithTag(TipTestTags.BUBBLE).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    companion object {
        private const val POOL = 99L
        const val PHONE_PORTRAIT = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav"

        /** 1080×2640 at 480 dpi, less its bars. */
        const val SAMSUNG = "w360dp-h800dp-normal-long-notround-port-480dpi-keyshidden-nonav"
        const val PHONE_LANDSCAPE = "w914dp-h411dp-normal-long-notround-land-420dpi-keyshidden-nonav"
        const val CI_EMULATOR = "w320dp-h640dp-normal-notlong-notround-port-mdpi-keyshidden-nonav"

        // Text antialiasing differs a little between the Windows that records and the Linux that verifies.
        private val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
