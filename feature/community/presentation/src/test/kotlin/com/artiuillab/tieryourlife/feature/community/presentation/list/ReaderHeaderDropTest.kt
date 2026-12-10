package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h823dp-port-280dpi")
class ReaderHeaderDropTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun authorsShortBoardWithAnExistingCopy() = expandedDrop(existingCopy = true, participant = false)

    @Test
    fun anotherParticipantsShortBoardWithAnExistingCopy() = expandedDrop(existingCopy = true, participant = true)

    @Test
    fun authorsShortBoardWithNoCopy() = expandedDrop(existingCopy = false, participant = false)

    @Test
    fun anotherParticipantsShortBoardWithNoCopy() = expandedDrop(existingCopy = false, participant = true)

    @Test
    @Config(qualifiers = "en-w360dp-h800dp-port-xhdpi")
    fun designWidthKeepsTheHeaderAndDropInPlace() = expandedDrop(existingCopy = false, participant = false, capture = true)

    private fun expandedDrop(existingCopy: Boolean, participant: Boolean, capture: Boolean = false) {
        val sky = Tier(1, "Sky", "#998877", "#998877", listOf(TierItem(1, "One", null), TierItem(2, "Two", null)))
        val sea = Tier(2, "Sea", "#778899", "#778899", listOf(TierItem(3, "Three", null)))
        val land = Tier(3, "Land", "#778877", "#778877", listOf(TierItem(4, "Four", null)))
        val pool = Tier(-1, "Pool", "#887788", "#887788", items = emptyList(), isPool = true)
        val board = TierList(id = 1, title = "QA Short Custom", tiers = listOf(sky, sea, land, pool))
        val other = if (participant) Ranking("guest-2", "Anonymous", null, emptyList(), emptyList(), 1) else null
        val state = mutableStateOf(
            CommunityListUiState.Success(
                list = board, authorName = "poster-author", authorUid = "poster-author", signedIn = true,
                follow = FollowState(false), savedId = if (existingCopy) 12 else null, chosenRanking = other,
            ),
        )
        rule.setContent {
            TierYourLifeTheme(darkTheme = true) {
                CommunityListScreenContent(
                    state = state.value, onBack = {}, onRetry = {}, onSave = {}, onPlay = {},
                    onMoveItem = { id, to, at ->
                        state.value = state.value.copy(mine = state.value.shown.withItemMoved(id, to, at), arranged = true, unsaved = true, showing = Showing.Mine)
                    },
                )
            }
        }
        rule.onNodeWithText("by poster-author").assertIsDisplayed()
        rule.onNodeWithText(if (existingCopy) "Open saved copy" else "Save a copy").assertIsDisplayed()
        val share = rule.onNodeWithTag(CommunityListTestTags.SHARE_LINK).fetchSemanticsNode().boundsInRoot
        val title = rule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).fetchSemanticsNode().boundsInRoot
        val counts = rule.onNodeWithTag(TierDetailTestTags.OWN_BAR_COUNTS).fetchSemanticsNode().boundsInRoot
        val author = rule.onNodeWithText("by poster-author").fetchSemanticsNode().boundsInRoot
        val play = rule.onNodeWithTag(TierDetailTestTags.PLAY).fetchSemanticsNode().boundsInRoot
        // Reader brief 09.12: Share with Play and the copy under the title; on 320–360 dp it may take the next line.
        val actions = rule.onNodeWithTag(TierDetailTestTags.READER_ACTIONS).fetchSemanticsNode().boundsInRoot
        assertTrue("Share must be among Play and the copy", share.center.y >= play.top && share.bottom <= actions.bottom + 0.5f)
        assertTrue("Counts, byline, Play must follow in order", title.bottom <= counts.top && counts.bottom <= author.top && author.bottom <= play.top)
        if (capture) rule.onRoot().captureRoboImage("src/test/screenshots/reader_header_360_author.png")
        val source = if (participant) 4L else 2L
        fun tile(id: Long) = rule.onNodeWithTag(TierDetailTestTags.tile(id)).fetchSemanticsNode().boundsInRoot
        val start = tile(source).center
        val end = tile(3).centerRight - Offset(4f, 0f)
        val root = rule.onRoot()
        val header = rule.onNodeWithTag(TierDetailTestTags.OWN_BAR)
        val bottom = header.fetchSemanticsNode().boundsInRoot.bottom
        rule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(start)
                advanceEventTime(600)
                moveTo(start + Offset(2f, 0f))
                moveTo(end)
            }
            rule.mainClock.advanceTimeBy(240)
            val before = tile(3).top
            root.performTouchInput { up() }
            rule.mainClock.advanceTimeByFrame()
            val first = tile(3).top
            rule.mainClock.advanceTimeBy(700)
            assertTrue(state.value.mine.tiers.single { it.label == "Sea" }.items.any { it.id == source })
            assertEquals("Header after the first edit", bottom, header.fetchSemanticsNode().boundsInRoot.bottom, 1f)
            assertEquals("First frame of the drop", before, first, 2f)
            assertEquals("Settled Sea poster", before, tile(3).top, 2f)
            rule.onNodeWithText(if (existingCopy) "Update saved copy" else "Save my version").assertIsDisplayed()
            rule.onNodeWithText("by poster-author").assertIsDisplayed()
            rule.onNodeWithText("Your version · not saved").assertIsDisplayed()
            if (!participant) rule.onNodeWithText("View author’s ranking").assertIsDisplayed()
            assertEquals(share, rule.onNodeWithTag(CommunityListTestTags.SHARE_LINK).fetchSemanticsNode().boundsInRoot)
            if (capture) root.captureRoboImage("src/test/screenshots/reader_header_360_trial.png")
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    @Config(qualifiers = "en-w411dp-h823dp-port-280dpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theFirstDropKeepsTheAuthorsFoldedHeaderWhenTheLongerSaveLabelWrapsNextToPlay() {
        val tiers = (1L..16L).map { id ->
            val cards = when (id) {
                8L -> 6
                9L -> 10
                else -> 12
            }
            Tier(id, "Festival $id", "#889977", "#889977", List(cards) { at -> TierItem(100 * id + at, "Card $id/$at", null) })
        }
        val pool = Tier(-1, "Pool", "#887788", "#887788", isPool = true, items = List(4) { at -> TierItem(2000L + at, "Pool $at", null) })
        val board = TierList(id = 1, title = "Community film festival", tiers = tiers + pool)
        val state = mutableStateOf(
            CommunityListUiState.Success(list = board, authorName = "poster-author", authorUid = "test-author", signedIn = true, follow = FollowState(false)),
        )
        rule.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state.value,
                    onBack = {},
                    onMoveItem = { id, to, at ->
                        state.value = state.value.copy(mine = state.value.shown.withItemMoved(id, to, at), arranged = true, unsaved = true, showing = Showing.Mine)
                    },
                    onPlay = {},
                    onSave = {},
                    onRetry = {},
                )
            }
        }
        val rows = rule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        rows.performTouchInput { swipeUp() }
        rows.performScrollToIndex(7)
        val header = rule.onNodeWithTag(TierDetailTestTags.OWN_BAR)
        val headerBottom = header.fetchSemanticsNode().boundsInRoot.bottom
        val top = rows.fetchSemanticsNode().boundsInRoot.top
        val author = rule.onNodeWithText("by poster-author")
        author.assertIsNotDisplayed()
        val root = rule.onRoot()
        fun tile(id: Long) = rule.onNodeWithTag(TierDetailTestTags.tile(id)).fetchSemanticsNode().boundsInRoot
        val start = tile(805).center
        val end = tile(908).center
        rule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(start)
                advanceEventTime(600)
                moveTo(start + Offset(2f, 0f))
                moveTo(end)
            }
            rule.mainClock.advanceTimeBy(300)
            val before = tile(900).top
            root.performTouchInput { up() }
            rule.mainClock.advanceTimeByFrame()
            assertEquals("First layout after UP", before, tile(900).top, 2f)
            rule.mainClock.advanceTimeBy(700)
            assertEquals("Folded header", headerBottom, header.fetchSemanticsNode().boundsInRoot.bottom, 1f)
            assertEquals("Board viewport", top, rows.fetchSemanticsNode().boundsInRoot.top, 1f)
            assertEquals("Settled destination ($headerBottom header, $top viewport, end $end)", before, tile(900).top, 2f)
            author.assertIsNotDisplayed()
            assertTrue(state.value.mine.tiers.single { it.id == 9L }.items.any { it.id == 805L })
            rule.onNodeWithText("Your version · not saved").assertExists()
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun firstCommunityDropAfterReversingAnEdgeDragKeepsTheHeaderFoldedAndTheLandingVisible() {
        val tiers = (1L..32L).map { id ->
            Tier(id, "Festival $id", "#889977", "#889977", listOf(TierItem(id, "Poster $id", null)))
        }
        val board = TierList(id = 1, title = "Festival", tiers = tiers)
        val state = mutableStateOf(CommunityListUiState.Success(list = board, authorName = "Olena", authorUid = "olena"))
        rule.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state.value,
                    onBack = {},
                    onMoveItem = { id, to, at ->
                        state.value = state.value.copy(mine = state.value.shown.withItemMoved(id, to, at), arranged = true, unsaved = true, showing = Showing.Mine)
                    },
                    onSave = {},
                    onRetry = {},
                )
            }
        }
        val rows = rule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        rows.performTouchInput { swipeUp() }
        rows.performScrollToIndex(8)
        val viewport = rows.fetchSemanticsNode().boundsInRoot
        val author = rule.onNodeWithText("by Olena")
        author.assertIsNotDisplayed()
        val root = rule.onRoot()
        val source = rule.onNodeWithTag(TierDetailTestTags.tile(10)).fetchSemanticsNode().boundsInRoot.center
        fun destination() = rule.onAllNodesWithTag(TierDetailTestTags.tile(19)).fetchSemanticsNodes()
            .firstOrNull()?.boundsInRoot?.takeIf { it.center.y in (viewport.top + viewport.height * .2f)..(viewport.bottom - viewport.height * .2f) }
        rule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(source)
                advanceEventTime(600)
                moveTo(source + Offset(2f, 0f))
                moveTo(Offset(viewport.center.x, viewport.bottom - 8f))
            }
            rule.mainClock.advanceTimeUntil(timeoutMillis = 20_000) { destination() != null }
            author.assertIsNotDisplayed()
            assertEquals(viewport.top, rows.fetchSemanticsNode().boundsInRoot.top, 1f)
            val end = checkNotNull(destination()).center
            root.performTouchInput { moveTo(end) }
            rule.mainClock.advanceTimeBy(300)
            val before = checkNotNull(destination()).top
            root.performTouchInput { up() }
            rule.mainClock.advanceTimeByFrame()
            assertEquals(before, checkNotNull(destination()).top, 2f)
            rule.mainClock.advanceTimeBy(700)
            assertEquals(before, checkNotNull(destination()).top, 2f)
            author.assertIsNotDisplayed()
            assertEquals(19L, state.value.mine.tiers.single { tier -> tier.items.any { it.id == 10L } }.id)
            assertEquals(board, state.value.theirs)
            assertTrue(state.value.unsaved)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
