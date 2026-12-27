package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** QA 23.12, А1: on the author's ranking a tap picks a card and a tap on a tier places it, as a drag did and as on the site. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class TapOnTheirsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val films = TierList(
        id = 0,
        title = "Films",
        tiers = listOf(
            Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Avatar", null), TierItem(2, "Titanic", null))),
            Tier(id = 2, label = "C", colorLight = "#3F8053", colorDark = "#7FC797", items = emptyList()),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = listOf(TierItem(3, "Brand new film", null))),
        ),
    )
    private val theirs = CommunityListUiState.Success(
        list = films,
        mine = films.copy(tiers = films.tiers.map { if (it.isPool) it.copy(items = films.tiers.flatMap(Tier::items)) else it.copy(items = emptyList()) }),
        authorName = "Ana",
        authorUid = "ana",
        knowsTheirs = true,
        showing = Showing.Theirs,
    )

    private val page = MutableStateFlow<CommunityListUiState>(theirs)
    private val history = ReaderHistory(page)
    private val start = TheirsStart(page, CoroutineScope(Dispatchers.Unconfined), {}, history) { null }
    private val now get() = page.value as CommunityListUiState.Success

    private fun open(state: CommunityListUiState.Success) {
        page.value = state
        composeRule.setContent {
            TierYourLifeTheme {
                val shown by page.collectAsState()
                CommunityListScreenContent(
                    state = shown,
                    onBack = {},
                    onMoveItem = { item, tier, position -> start.move(now, item, tier, position) },
                    onSave = {},
                    onRetry = {},
                    onPersonalEdit = {},
                )
            }
        }
    }

    private fun tap(tag: String) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        // A card waits this long for a second tap, which opens it.
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    private fun titlesIn(board: TierList, tier: Long) = board.tiers.single { it.id == tier }.items.map { it.title }

    @Test
    fun aCardLeftOver_isPickedByATap_andPlacedByATapOnATier() {
        open(theirs)
        tap(TierDetailTestTags.tile(3))
        composeRule.onNodeWithText("Tap a tier").assertIsDisplayed()
        assertEquals("picking changes nothing yet", Showing.Theirs, now.showing)

        tap(TierDetailTestTags.tierBand(2))

        assertEquals(Showing.Mine, now.showing)
        assertTrue(now.unsaved)
        assertEquals(listOf("Brand new film"), titlesIn(now.mine, 2))
        assertEquals("the rest starts from the author's", listOf("Avatar", "Titanic"), titlesIn(now.mine, 1))
        assertEquals("the author's own is as it was", films, now.theirs)

        val draft = now.draftId
        assertTrue(history.undo())
        assertEquals(theirs.copy(changes = 2, draftId = draft), now)
    }

    @Test
    fun aCardTheAuthorPlaced_movesByTapsToo() {
        open(theirs)
        tap(TierDetailTestTags.tile(1))
        tap(TierDetailTestTags.tierBand(2))
        assertEquals(listOf("Avatar"), titlesIn(now.mine, 2))
        assertEquals(films, now.theirs)
    }

    /** What the board's read-only side is there for: a version of one's own is not replaced by a look at the author's. */
    @Test
    fun withAVersionOfOnesOwn_theAuthorsIsOnlyLookedAt() {
        val looking = theirs.copy(unsaved = true, arranged = true)
        open(looking)
        tap(TierDetailTestTags.tile(3))
        composeRule.onNodeWithText("Tap a tier", substring = true).assertDoesNotExist()
        tap(TierDetailTestTags.tierBand(2))
        assertEquals(looking, now)
    }

    @Test
    fun onesOwnList_isNotArrangedHere() {
        val own = theirs.copy(own = true, authorUid = "me")
        open(own)
        tap(TierDetailTestTags.tile(3))
        composeRule.onNodeWithText("Tap a tier", substring = true).assertDoesNotExist()
        assertFalse(now.unsaved)
    }
}
