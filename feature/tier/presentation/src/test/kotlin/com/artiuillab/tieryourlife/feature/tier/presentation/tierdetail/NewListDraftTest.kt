package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NewListDraftTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun stop() = scope.cancel()

    @Test
    fun aNewListLeftAsItCame_isDiscarded_andTheWayOutGoesOn() = runBlocking<Unit> {
        val board = emptyBoard()
        val repository = FakeTierRepository(board)
        val draft = NewListDraft(1, repository, RecordingUsage(), scope, MutableStateFlow(TierDetailScreenState(untouchedDraft = true))) { board }
        draft.shown(board)

        val left = CompletableDeferred<Unit>()
        draft.leave { left.complete(Unit) }
        withTimeout(WAIT_MS) { left.await() }

        assertEquals(listOf("discarded 1"), repository.drafts)
    }

    @Test
    fun theFirstRealChange_keepsIt_once_andCountsTheBoard() = runBlocking<Unit> {
        val made = emptyBoard()
        val renamed = made.copy(title = "Films")
        val screen = MutableStateFlow(TierDetailScreenState(untouchedDraft = true))
        val usage = RecordingUsage()
        val repository = FakeTierRepository(made)
        val draft = NewListDraft(1, repository, usage, scope, screen) { renamed }
        draft.shown(made)
        // The database stamping a time is not a change.
        draft.shown(made.copy(editedAt = 5L))
        assertTrue(screen.value.untouchedDraft)

        draft.shown(renamed)
        draft.shown(renamed.copy(title = "Films 2"))
        val left = CompletableDeferred<Unit>()
        draft.leave { left.complete(Unit) }
        withTimeout(WAIT_MS) { left.await() }

        assertFalse(screen.value.untouchedDraft)
        assertEquals(listOf("kept 1"), repository.drafts)
        assertEquals(listOf(UsageStep.FirstBoard), usage.steps)
        assertEquals(listOf(UsageFeature.BoardTier.wire), usage.counted)
    }

    @Test
    fun aBoardThatIsNoDraft_isLeftAtOnce_untouched() = runBlocking<Unit> {
        val repository = FakeTierRepository(emptyBoard())
        val draft = NewListDraft(1, repository, RecordingUsage(), scope, MutableStateFlow(TierDetailScreenState())) { null }
        var left = false

        draft.leave { left = true }

        assertTrue(left)
        assertEquals(emptyList<String>(), repository.drafts)
    }

    @Test
    fun changedOnlyInTheDatabase_isKeptOnTheWayOut() = runBlocking<Unit> {
        val made = emptyBoard()
        val repository = FakeTierRepository(made)
        val screen = MutableStateFlow(TierDetailScreenState(untouchedDraft = true))
        val draft = NewListDraft(1, repository, RecordingUsage(), scope, screen) { made }
        draft.shown(made)
        // A card added by a game or the picker landed, the screen not yet showing it.
        repository.arrive { it.copy(title = "Changed meanwhile") }

        val left = CompletableDeferred<Unit>()
        draft.leave { left.complete(Unit) }
        withTimeout(WAIT_MS) { left.await() }

        screen.firstWithin { !it.untouchedDraft }
        assertEquals(listOf("kept 1"), repository.drafts)
    }

    private fun emptyBoard() = TierList(
        id = 1,
        title = "New list",
        tiers = listOf(Tier(id = 10, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true)),
    )
}

private const val WAIT_MS = 5_000L
