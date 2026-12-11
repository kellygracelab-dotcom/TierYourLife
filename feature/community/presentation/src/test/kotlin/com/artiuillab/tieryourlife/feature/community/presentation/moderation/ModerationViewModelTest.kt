package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.TargetIsStaff
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModerationViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun theQueue_isWhatTheServerHandedBack() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(twoAboutOneList() + about("b")), FakeAdminWaiting())

        val ready = viewModel.state.firstWithin { it is ModerationUiState.Ready } as ModerationUiState.Ready

        assertEquals(listOf("a", "b"), ready.reports.map { it.listId })
        assertEquals(2, ready.reports.first().reportCount)
    }

    // Everyone who is not the one person allowed to read these is turned away,
    // which is the same answer as the queue being unreachable.
    @Test
    fun beingTurnedAway_readsAsAFailure() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(emptyList(), readable = false), FakeAdminWaiting())

        val reached = viewModel.state.firstWithin { it is ModerationUiState.Failed }

        assertEquals(ModerationUiState.Failed, reached)
    }

    @Test
    fun takingAListDown_clearsEveryComplaintAboutIt() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList() + about("b"))
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a")
        viewModel.confirmTakeDown()
        val left = viewModel.state.firstWithin { it.isSettled() } as ModerationUiState.Ready

        assertEquals(listOf("b"), left.reports.map { it.listId })
        assertEquals(listOf("a"), repository.takenDown)
        assertTrue(repository.dismissed.isEmpty())
    }

    // The server deletes the list and its pictures for good, so the only undo
    // there can be is not having sent it yet.
    @Test
    fun takingAListDown_sendsNothingWhileItCanStillBeUndone() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList() + about("b"))
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a", BanLength.Month)
        val waiting = viewModel.state.value as ModerationUiState.Ready

        assertEquals(listOf("b"), waiting.reports.map { it.listId })
        assertEquals("a", waiting.pendingTakeDown?.report?.listId)
        assertEquals(BanLength.Month, waiting.pendingTakeDown?.ban)
        assertTrue(repository.takenDown.isEmpty())
    }

    @Test
    fun undoingATakedown_putsTheRowBackWhereItWas() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList() + about("b"))
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a")
        viewModel.undoTakeDown()
        val back = viewModel.state.value as ModerationUiState.Ready

        assertEquals(listOf("a", "b"), back.reports.map { it.listId })
        assertEquals(null, back.pendingTakeDown)
        assertTrue(repository.takenDown.isEmpty())
    }

    @Test
    fun leavingAListUp_clearsTheComplaintsWithoutRemovingIt() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList())
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.dismiss("a")
        viewModel.state.firstWithin { (it as? ModerationUiState.Ready)?.reports?.isEmpty() == true }

        assertEquals(listOf("a"), repository.dismissed)
        assertTrue(repository.takenDown.isEmpty())
    }

    // Moving answers the complaint that a list sits in the wrong place; the complaints close with it.
    @Test
    fun movingAList_sendsTheSectionAndClosesItsComplaints() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList())
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.move("a", ListCategory.Games.id)
        viewModel.state.firstWithin { (it as? ModerationUiState.Ready)?.reports?.isEmpty() == true }

        assertEquals(listOf("a" to ListCategory.Games.id), repository.moved)
        assertEquals(listOf("a"), repository.dismissed)
    }

    // A queue that quietly loses entries is worse than one that will not budge.
    @Test
    fun anActionThatFails_leavesTheQueueWhereItWas() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList(), actionsFail = true)
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a")
        viewModel.confirmTakeDown()
        val still = viewModel.state.firstWithin { it.isSettled() } as ModerationUiState.Ready

        assertEquals(listOf("a"), still.reports.map { it.listId })
        assertEquals(2, still.reports.single().reportCount)
    }

    // "Taken down" was on screen before anything was sent; a failure has to say it did not happen.
    @Test
    fun aTakedownThatFails_saysTheListIsStillUp() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(twoAboutOneList(), actionsFail = true), FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a")
        viewModel.confirmTakeDown()

        assertEquals(ModerationFailure.NotTakenDown, withTimeout(5_000) { viewModel.failed.first() })
    }

    @Test
    fun leavingUpOrMovingThatFails_saysWhichDidNotHappen() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(twoAboutOneList(), actionsFail = true), FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.dismiss("a")
        assertEquals(ModerationFailure.NotKept, withTimeout(5_000) { viewModel.failed.first() })
        viewModel.state.firstWithin { it.isSettled() }
        viewModel.move("a", ListCategory.Food.id)
        assertEquals(ModerationFailure.NotMoved, withTimeout(5_000) { viewModel.failed.first() })
    }

    @Test
    fun aMoveWhoseDismissFails_saysItMovedAndKeepsTheReports() = runBlocking {
        val repository = FakeModerationRepository(twoAboutOneList(), dismissFails = true)
        val viewModel = ModerationViewModel(repository, FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.move("a", ListCategory.Food.id)

        assertEquals(ModerationFailure.MovedNotDismissed, withTimeout(5_000) { viewModel.failed.first() })
        val still = viewModel.state.firstWithin { it.isSettled() } as ModerationUiState.Ready
        assertEquals(listOf("a" to ListCategory.Food.id), repository.moved)
        assertEquals(listOf("a"), still.reports.map { it.listId })
    }

    @Test
    fun aListByStaff_saysOnlyTheOwnerCanAct_andKeepsTheRow() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(twoAboutOneList(), actionsFail = true, failure = { TargetIsStaff() }), FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.takeDown("a", BanLength.Week)
        viewModel.confirmTakeDown()
        assertEquals(ModerationFailure.TargetIsStaff, withTimeout(5_000) { viewModel.failed.first() })
        viewModel.state.firstWithin { it.isSettled() }
        viewModel.dismiss("a")
        assertEquals(ModerationFailure.TargetIsStaff, withTimeout(5_000) { viewModel.failed.first() })
        viewModel.state.firstWithin { it.isSettled() }
        viewModel.move("a", ListCategory.Food.id)
        assertEquals(ModerationFailure.TargetIsStaff, withTimeout(5_000) { viewModel.failed.first() })

        val still = viewModel.state.firstWithin { it.isSettled() } as ModerationUiState.Ready
        assertEquals(listOf("a"), still.reports.map { it.listId })
    }

    @Test
    fun anActionThatGoesThrough_saysNothingFailed() = runBlocking {
        val viewModel = ModerationViewModel(FakeModerationRepository(twoAboutOneList() + about("b")), FakeAdminWaiting())
        viewModel.state.firstWithin { it is ModerationUiState.Ready }

        viewModel.dismiss("a")
        viewModel.state.firstWithin { it is ModerationUiState.Ready && it.reports.size == 1 }

        assertNull(withTimeoutOrNull(200) { viewModel.failed.first() })
    }

    // The server groups by list now, so two complaints about one board arrive
    // as one row carrying a count of two.
    private fun twoAboutOneList() = listOf(about("a", reportCount = 2))

    private fun about(listId: String, reportCount: Int = 1) = ModerationReport(
        listId = listId,
        listTitle = "A list",
        authorName = "Someone",
        reasons = List(reportCount) { ReportReason.Spam },
        notes = emptyList(),
        reportCount = reportCount,
        newestAtMillis = 0,
        hidden = false,
        reviewed = false,
    )
}

private class FakeModerationRepository(
    private val queue: List<ModerationReport>,
    private val readable: Boolean = true,
    private val actionsFail: Boolean = false,
    private val dismissFails: Boolean = false,
    private val failure: () -> Throwable = { IllegalStateException("offline") },
) : FakeCommunityRepository() {
    val takenDown = mutableListOf<String>()
    val dismissed = mutableListOf<String>()
    val moved = mutableListOf<Pair<String, String>>()

    override suspend fun moveList(publishedId: String, category: String, topicId: String?): Result<Unit> {
        if (actionsFail) return Result.failure(failure())
        moved += publishedId to category
        return Result.success(Unit)
    }

    override suspend fun reports(): Result<List<ModerationReport>> =
        if (readable) Result.success(queue) else Result.failure(IllegalStateException("not yours"))

    override suspend fun takeDown(publishedId: String, ban: BanLength?): Result<Unit> {
        if (actionsFail) return Result.failure(failure())
        takenDown += publishedId
        return Result.success(Unit)
    }

    override suspend fun dismissReports(publishedId: String): Result<Unit> {
        if (actionsFail || dismissFails) return Result.failure(failure())
        dismissed += publishedId
        return Result.success(Unit)
    }
}

private fun ModerationUiState.isSettled(): Boolean =
    this is ModerationUiState.Ready && settling == null && pendingTakeDown == null
