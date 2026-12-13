package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CI run 49110235622: whether the author is followed, answered while a move was being written, was lost with it. */
class ReaderHistoryTest {

    private val board = TierList(
        id = 0,
        title = "Every A24 film",
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(0, "Hereditary", null))),
            Tier(id = 1, label = "A", colorLight = "#C06A25", colorDark = "#E9A867", items = emptyList()),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = listOf(TierItem(1, "Moonlight", null))),
        ),
    )
    private val real = MutableStateFlow<CommunityListUiState>(
        CommunityListUiState.Success(list = board, authorName = "Olena M.", authorUid = "author-1", showing = Showing.Mine),
    )
    private val state = AnsweredMidway(real)
    private val history = ReaderHistory(state)
    private val following = FollowState(following = true)

    @Test
    fun aMove_keepsTheFollowAnswerThatArrivedWhileItWasWritten() {
        state.meanwhile = ::followAnswerArrives

        val id = history.apply(board.withItemMoved(itemId = 1, toTierId = 1, toPosition = 0))

        assertNotNull(id)
        val after = real.value as CommunityListUiState.Success
        assertEquals(following, after.follow)
        assertEquals(listOf("Moonlight"), after.mine.tiers.first { it.id == 1L }.items.map { it.title })
    }

    @Test
    fun anUndo_keepsTheFollowAnswerThatArrivedWhileItWasWritten() {
        history.apply(board.withItemMoved(itemId = 1, toTierId = 1, toPosition = 0))
        state.meanwhile = ::followAnswerArrives

        assertTrue(history.undo())

        val after = real.value as CommunityListUiState.Success
        assertEquals(following, after.follow)
        assertEquals(board, after.mine)
    }

    private fun followAnswerArrives() {
        real.update { (it as CommunityListUiState.Success).copy(follow = following) }
    }

    /** The page's state, where another writer gets in right after the next read. */
    @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
    private class AnsweredMidway(private val real: MutableStateFlow<CommunityListUiState>) : MutableStateFlow<CommunityListUiState> by real {
        var meanwhile: (() -> Unit)? = null

        override var value: CommunityListUiState
            get() = real.value.also {
                val write = meanwhile
                meanwhile = null
                write?.invoke()
            }
            set(value) {
                real.value = value
            }
    }
}
