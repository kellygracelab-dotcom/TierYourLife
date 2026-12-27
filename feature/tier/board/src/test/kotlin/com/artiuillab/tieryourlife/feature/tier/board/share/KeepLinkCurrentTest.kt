package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeepLinkCurrentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var unsentOf: PlacingVersion? = null
    private val told = mutableListOf<String>()
    private val upkeep = object : RankingLinkUpkeep by RankingLinkUpkeep.None {
        override fun changed(board: TierList, listId: String, from: PlacingVersion) {
            told += board.names() + if (from is PlacingVersion.Copy) " of ${from.uid}" else ""
        }

        override fun saved(board: TierList, listId: String, draft: PlacingVersion.Draft, uid: String) {
            told += "${board.names()} of ${draft.id} saved as $uid"
        }

        override fun left(listId: String) {
            told += "left $listId"
        }

        override suspend fun hasUnsent(listId: String, from: PlacingVersion) = from == unsentOf
    }

    private fun TierList.names() = tiers.single().items.joinToString("") { it.title }

    private fun board(vararg names: String) = TierList(
        1, "Pizza", listOf(Tier(1, "Love", "#111111", "#EEEEEE", names.map { TierItem(it.first().code.toLong(), it, null) })),
    )

    private var shown: TierList? by mutableStateOf(null)
    private var from: PlacingVersion by mutableStateOf(PlacingVersion.Draft())
    private var changes by mutableIntStateOf(0)
    private var saved: SavedDraft? by mutableStateOf(null)
    private var open by mutableStateOf(true)

    private fun show() = composeRule.setContent { if (open) KeepLinkCurrent(upkeep, "list", shown?.let { PlacingOnScreen(it, from, changes, saved) }) }

    @Test
    fun openingAndWhatArrives_sayNothing_andAChangeMadeHereIsTold() {
        show()
        shown = board("A", "B")
        composeRule.waitForIdle()
        shown = board("B", "A")
        composeRule.waitForIdle()
        assertTrue("$told", told.isEmpty())

        changes = 1
        shown = board("A", "B")
        composeRule.waitForIdle()
        assertEquals(listOf("AB"), told)
    }

    @Test
    fun whatDidNotGoLastTime_goesOnOpening() {
        unsentOf = PlacingVersion.Draft()
        shown = board("A", "B")
        show()
        composeRule.waitForIdle()
        assertEquals(listOf("AB"), told)
    }

    @Test
    fun whatAnotherVersionDidNotSend_staysItsOwn() {
        unsentOf = PlacingVersion.Copy("copy")
        shown = board("A", "B")
        show()
        composeRule.waitForIdle()
        assertTrue("$told", told.isEmpty())
    }

    @Test
    fun aDraftSaved_isTheCopy_andOneThrownAwayIsNot() {
        shown = board("A", "B")
        show()
        composeRule.waitForIdle()
        from = PlacingVersion.Copy("copy")
        composeRule.waitForIdle()
        assertTrue("nothing was saved: $told", told.isEmpty())

        saved = SavedDraft("draft", 1)
        composeRule.waitForIdle()
        assertEquals(listOf("AB of draft saved as copy"), told)
        changes = 1
        shown = board("B", "A")
        composeRule.waitForIdle()
        assertEquals("BA of copy", told.last())
    }

    @Test
    fun leavingTheScreen_isTold() {
        shown = board("A")
        show()
        composeRule.waitForIdle()
        open = false
        composeRule.waitForIdle()
        assertEquals(listOf("left list"), told)
    }
}
