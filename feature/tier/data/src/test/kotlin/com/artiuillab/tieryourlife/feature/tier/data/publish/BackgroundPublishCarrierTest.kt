package com.artiuillab.tieryourlife.feature.tier.data.publish

import com.artiuillab.tieryourlife.core.settings.DailySessionAsks
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carried
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.data.sync.Connection
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Designer, approved by Danylo 26.11.2026: Update goes on in the background, through a lost connection and a closed app. */
@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundPublishCarrierTest {

    @Test
    fun aLostConnection_isTriedAfter2_5And10Seconds_thenWhenOneComesBack() = runTest {
        val h = Harness(this)
        repeat(4) { h.community.answers += Result.failure(PublishRefused(PublishError.Offline)) }

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()
        assertEquals(1, h.community.sent.size)
        advanceTimeBy(2_001)
        assertEquals(2, h.community.sent.size)
        advanceTimeBy(5_001)
        assertEquals(3, h.community.sent.size)
        advanceTimeBy(10_001)
        assertEquals(4, h.community.sent.size)
        assertTrue(h.carrier.going.value.getValue(BOARD).offline)

        // No connection: nothing more goes, however long.
        advanceTimeBy(600_000)
        assertEquals(4, h.community.sent.size)

        h.connection.back.emit(Unit)
        advanceUntilIdle()
        assertEquals(5, h.community.sent.size)
        assertEquals(listOf(BOARD to "pub-1"), h.boards.published)
        assertTrue(h.ended.single() is Carried.Out)
        assertTrue(h.carrier.going.value.isEmpty())
        assertEquals(listOf(BOARD), h.backup.dropped.distinct())
    }

    // QA 15.12 (D-A5): with no network at all it says Waiting for connection at once, and goes with the same key when one is back.
    @Test
    fun noNetworkAtAll_waitsForOneAtOnce_thenGoesWithTheSameKey() = runTest {
        val h = Harness(this)
        h.connection.online = false
        h.community.answers += Result.failure(PublishRefused(PublishError.Offline))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()
        assertEquals(1, h.community.sent.size)
        assertTrue(h.carrier.going.value.getValue(BOARD).offline)

        advanceTimeBy(600_000)
        assertEquals(1, h.community.sent.size)

        h.connection.online = true
        h.connection.back.emit(Unit)
        advanceUntilIdle()
        assertEquals(2, h.community.sent.size)
        assertEquals(1, h.community.keys.distinct().size)
        assertTrue(h.ended.single() is Carried.Out)
    }

    @Test
    fun overAMinute_itSaysSo_andIsNoErrorYet() = runTest {
        val h = Harness(this)
        val answer = CompletableDeferred<Result<Published>>()
        h.community.waitFor = answer

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceTimeBy(60_001)
        assertTrue(h.carrier.going.value.getValue(BOARD).slow)

        answer.complete(Result.success(Published("pub-1", "fp")))
        advanceUntilIdle()
        assertTrue(h.ended.single() is Carried.Out)
    }

    @Test
    fun anEditDuringAnUpdate_waitsForTheNextTap() = runTest {
        val h = Harness(this)
        val tapped = h.boards.board
        val answer = CompletableDeferred<Result<Published>>()
        h.community.waitFor = answer

        h.carrier.send(CarryRequest(tapped, OWNER))
        runCurrent()
        h.boards.board = tapped.copy(title = "Films, edited after the tap")
        answer.complete(Result.success(Published("pub-1", "fp")))
        advanceUntilIdle()

        assertEquals(listOf("Films"), h.community.sent.map { it.title })
        assertEquals("Films", (h.ended.single() as Carried.Out).sent.title)
    }

    @Test
    fun takeItDown_whileTheRequestIsOnItsWay_waitsForItsAnswer() = runTest {
        val h = Harness(this)
        val answer = CompletableDeferred<Result<Published>>()
        h.community.waitFor = answer
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()

        val stopped = launch { h.carrier.stop(BOARD) }
        runCurrent()
        assertFalse(stopped.isCompleted)

        answer.complete(Result.success(Published("pub-1", "fp")))
        advanceUntilIdle()
        assertTrue(stopped.isCompleted)
        assertEquals(1, h.community.sent.size)
    }

    @Test
    fun takeItDown_whileWaitingToTryAgain_sendsNothingMore() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.Offline))
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()

        assertFalse(h.carrier.stop(BOARD))
        advanceUntilIdle()

        assertEquals(1, h.community.sent.size)
        assertTrue(h.ended.isEmpty())
        assertTrue(h.carrier.going.value.isEmpty())
        assertEquals(listOf(BOARD), h.backup.dropped.distinct())
    }

    // Codex AD04 (A12): Delete during a send that fails ends the tries at its answer, with no connection
    // to wait for, and says that no answer came: the community may hold what went.
    @Test
    fun stopDuringFailedPublishEndsRetryLoop() = runTest {
        val h = Harness(this)
        val answer = CompletableDeferred<Result<Published>>()
        h.community.waitFor = answer
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()

        val stopped = async { h.carrier.stop(BOARD) }
        runCurrent()
        assertFalse(stopped.isCompleted)
        answer.complete(Result.failure(PublishRefused(PublishError.Offline)))
        runCurrent()

        assertTrue(stopped.isCompleted)
        assertFalse(stopped.await())
        advanceTimeBy(600_000)
        assertEquals(1, h.community.sent.size)
        assertTrue(h.carrier.going.value.isEmpty())
        assertFalse(h.carrier.stop(BOARD))
    }

    // QA A-D2: the answer to a first publish can come after Delete gave up on it. The board is watched for what lands.
    @Test
    fun stoppedWithNoAnswer_theBoardIsWatchedForWhatLands() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.Offline))
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()

        assertFalse(h.carrier.stop(BOARD))
        assertEquals(listOf(OWNER to h.boards.board.uid), h.lookout.watched)
        advanceUntilIdle()
        assertFalse(h.carrier.stop(BOARD))
        assertEquals(2, h.lookout.watched.size)
    }

    @Test
    fun stoppedAfterAnAnswer_nothingIsWatched() = runTest {
        val h = Harness(this)
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertTrue(h.carrier.stop(BOARD))
        assertTrue(h.lookout.watched.isEmpty())
    }

    @Test
    fun takeItDown_afterAnAnswer_saysItWasAnswered() = runTest {
        val h = Harness(this)
        val answer = CompletableDeferred<Result<Published>>()
        h.community.waitFor = answer
        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        runCurrent()

        val stopped = async { h.carrier.stop(BOARD) }
        runCurrent()
        answer.complete(Result.success(Published("pub-1", "fp")))
        advanceUntilIdle()

        assertTrue(stopped.await())
        assertTrue(h.carrier.stop(BOARD))
    }

    // Codex AD04: tries have a pause, an end and a way on: offline after three reconnects, and Publish again.
    @Test
    fun aConnectionThatKeepsFailing_endsOffline_afterSixReconnects() = runTest {
        val h = Harness(this)
        repeat(10) { h.community.answers += Result.failure(PublishRefused(PublishError.Offline)) }

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceTimeBy(17_100)
        assertEquals(4, h.community.sent.size)
        repeat(6) { reconnect ->
            h.connection.back.emit(Unit)
            // QA 15.12 (N4): back on line, it goes in two seconds, as the website's does.
            advanceTimeBy(2_001)
            assertEquals(5 + reconnect, h.community.sent.size)
        }
        advanceUntilIdle()

        assertEquals(10, h.community.sent.size)
        assertEquals(Carried.Refused(BOARD, update = true, reason = PublishError.Offline), h.ended.single())
        assertTrue(h.carrier.going.value.isEmpty())
        assertFalse(h.carrier.stop(BOARD))
    }

    @Test
    fun aRefusal_endsIt_andNothingIsWritten() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.ListGone))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertEquals(Carried.Refused(BOARD, update = true, reason = PublishError.ListGone, sent = h.boards.board), h.ended.single())
        assertTrue(h.boards.published.isEmpty())
        // Marketing 12.12, rule 3: no review card in a sitting where a publish failed.
        assertFalse(h.sitting.calm())
    }

    // Codex AD07: the answer's revision is what the next Update says it replaces.
    @Test
    fun anUpdate_keepsTheRevisionItWasAnswered() = runTest {
        val h = Harness(this)
        h.community.answers += Result.success(Published("pub-1", "fp", revision = 5))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertEquals(listOf(BOARD to 5L), h.boards.revisions)
    }

    // Another device updated the list first: the board keeps all it has, learns the list's revision,
    // and only the author's next tap, after being told, replaces it.
    @Test
    fun aListChangedElsewhere_keepsTheBoard_andLearnsItsRevision() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.ChangedElsewhere, revision = 8))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertEquals(Carried.Refused(BOARD, update = true, reason = PublishError.ChangedElsewhere, sent = h.boards.board), h.ended.single())
        assertTrue(h.boards.published.isEmpty())
        assertEquals(listOf(BOARD to 8L), h.boards.revisions)
        assertEquals(1, h.community.sent.size)
        assertEquals(setOf("board-uid"), h.preferences.updatesGoingOver)

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()
        assertTrue(h.preferences.updatesGoingOver.isEmpty())
    }

    // Proxy 14.12: the server shows the list. The board keeps its base, so the next Update asks again; only a dot says so.
    @Test
    fun aListShownChanged_keepsTheBase_andMarksTheBoard() = runTest {
        val h = Harness(this)
        val shown = PublishedVersion(films().copy(title = "Films, theirs"), revision = 9)
        h.community.answers += Result.failure(PublishRefused(PublishError.ChangedElsewhere, revision = 9, published = shown))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        val ended = h.ended.single() as Carried.Refused
        assertEquals(shown, ended.published)
        assertTrue(h.boards.revisions.isEmpty())
        assertEquals(setOf("board-uid"), h.preferences.updatesGoingOver)
    }

    // One press, however often it is sent; Replace is a press of its own, over the revision it was shown.
    @Test
    fun aPress_keepsItsKeyAcrossTries_andReplaceSendsTheShownRevision() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.Offline))
        h.community.answers += Result.success(Published("pub-1", "fp", revision = 10))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()
        h.carrier.send(CarryRequest(h.boards.board, OWNER, replacing = 9))
        advanceUntilIdle()

        val (first, again, replace) = h.community.keys
        assertEquals(first, again)
        assertTrue(replace != first)
        assertEquals(9L, h.community.sent.last().publishedRevision)
    }

    // A copied list that changed says nothing about our own list's revision.
    @Test
    fun aSourceThatChanged_teachesNoRevision() = runTest {
        val h = Harness(this)
        h.community.answers += Result.failure(PublishRefused(PublishError.SourceChanged))

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertTrue(h.boards.revisions.isEmpty())
    }

    @Test
    fun theAppClosedOnIt_theBackupFinishesIt_fromTheBoardOnThisPhone() = runTest {
        val before = Harness(this)
        before.community.waitFor = CompletableDeferred()
        before.carrier.send(CarryRequest(before.boards.board, OWNER))
        runCurrent()
        val note = before.backup.kept.single()
        before.life.cancel()

        // A new process: nothing of the old one but the board on this phone and the note.
        val after = Harness(this, before.boards)
        after.carrier.resume(note)
        advanceUntilIdle()

        assertEquals(listOf("Films"), after.community.sent.map { it.title })
        assertEquals(listOf(BOARD to "pub-1"), after.boards.published)
    }

    @Test
    fun theAppClosedOnIt_andTheBoardChangedSince_waitsForTheNextTap() = runTest {
        val before = Harness(this)
        before.community.waitFor = CompletableDeferred()
        before.carrier.send(CarryRequest(before.boards.board, OWNER))
        runCurrent()
        val note = before.backup.kept.single()
        before.life.cancel()
        before.boards.board = before.boards.board.copy(title = "Films, edited after the tap")

        val after = Harness(this, before.boards)
        after.carrier.resume(note)
        advanceUntilIdle()

        assertTrue(after.community.sent.isEmpty())
        assertEquals(listOf(BOARD), after.backup.dropped)
    }

    @Test
    fun anotherAccountSignedIn_nothingGoes() = runTest {
        val h = Harness(this)
        h.accounts.accounts.value = Account.Guest

        h.carrier.send(CarryRequest(h.boards.board, OWNER))
        advanceUntilIdle()

        assertTrue(h.community.sent.isEmpty())
        assertTrue(h.carrier.going.value.isEmpty())
    }

    @Test
    fun aNote_comesBackFromWorkData_asItWent() {
        val note = BackupNote(BOARD, OWNER, "fp", originVersion = 10, categoryIfNone = "other")
        assertEquals(note, note.toData().toNote())
        assertEquals(note.copy(originVersion = null, categoryIfNone = null), note.copy(originVersion = null, categoryIfNone = null).toData().toNote())
    }

    private class Harness(scope: TestScope, val boards: Boards = Boards()) {
        /** The app's process: ended, it takes everything in memory with it. */
        val life = Job()
        val community = Community()
        val accounts = FakeAccountRepository(FakeAccountRepository.signedIn)
        val connection = Reconnecting()
        val backup = Backup()
        val ended = mutableListOf<Carried>()
        val lookout = Lookout()
        val preferences = FakeAppPreferences()
        val sitting = DailySessionAsks(preferences) { 1L }
        val carrier = BackgroundPublishCarrier(
            boards, community, accounts, preferences, NoPictures, connection, backup, lookout, CoroutineScope(scope.coroutineContext + life),
            BackgroundPublishCarrier.Pauses(), sitting,
        )

        init {
            scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { carrier.ended.collect { ended += it } }
        }
    }

    private class Boards(var board: TierList = films()) : TierRepository by RecordingTierRepository() {
        val published = mutableListOf<Pair<Long, String?>>()
        override suspend fun getTierListById(id: Long): TierList? = board.takeIf { it.id == id }
        override suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?) {
            published += id to publishedId
        }

        val revisions = mutableListOf<Pair<Long, Long?>>()
        override suspend fun setPublishedRevision(id: Long, revision: Long?) {
            revisions += id to revision
        }
    }

    private class Community : FakeCommunityRepository() {
        val sent = mutableListOf<TierList>()
        val answers = ArrayDeque<Result<Published>>()
        var waitFor: CompletableDeferred<Result<Published>>? = null
        val keys = mutableListOf<String?>()
        override suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?): Result<Published> {
            keys += updateKey
            return publishOwned(list, expectedOwnerUid)
        }

        override suspend fun publishOwned(list: TierList, expectedOwnerUid: String): Result<Published> {
            sent += list
            waitFor?.let { return it.await() }
            return answers.removeFirstOrNull() ?: Result.success(Published("pub-1", "fp"))
        }
    }

    private class Lookout : StrayLookout {
        val watched = mutableListOf<Pair<String, String>>()
        override fun watch(owner: String, boardUid: String) {
            watched += owner to boardUid
        }
    }

    private class Reconnecting : Connection {
        val back = MutableSharedFlow<Unit>()
        var online = true
        override val available: Flow<Unit> = back
        override fun unmetered(): Boolean = true
        override fun online(): Boolean = online
    }

    private class Backup : CarryBackup {
        val kept = mutableListOf<BackupNote>()
        val dropped = mutableListOf<Long>()
        override fun keep(note: BackupNote) {
            kept += note
        }
        override fun drop(boardId: Long) {
            dropped += boardId
        }
    }

    private object NoPictures : OwnPictures {
        override fun pictureIdOf(imageUrl: String?): String? = null
        override suspend fun sendNow(pictureIds: List<String>): Set<String> = emptySet()
    }

    private companion object {
        const val BOARD = 7L
        val OWNER = (FakeAccountRepository.signedIn as Account.SignedIn).recordKey

        fun films() = TierList(
            id = BOARD,
            uid = "board-uid",
            title = "Films",
            publishedId = "pub-1",
            tiers = listOf(Tier(1, "S", "#111111", "#EEEEEE", listOf(TierItem(id = 1, title = "Alien", imageUrl = null)))),
        )
    }
}
