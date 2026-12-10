package com.artiuillab.tieryourlife.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.GameSpec
import com.artiuillab.tieryourlife.feature.play.domain.Outcome
import com.artiuillab.tieryourlife.feature.play.domain.SharedGame
import com.artiuillab.tieryourlife.feature.play.domain.SharedGameJson
import com.artiuillab.tieryourlife.feature.play.domain.nextPair
import com.artiuillab.tieryourlife.feature.play.domain.progress
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardRemoval
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** Two phones signed into one account, each with its own database, meeting only through the proxy. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SyncTest {

    private lateinit var first: Phone
    private lateinit var second: Phone

    private lateinit var account: Identity

    @Before
    fun signInTwice() {
        account = Emulators.newAccount()
        first = Phone(account)
        second = Phone(Emulators.signIn(account))
    }

    @After
    fun closePhones() {
        first.close()
        second.close()
    }

    @Test
    fun aBoardMadeOnOnePhone_arrivesOnTheOther_andSoDoItsChanges() = runBlocking<Unit> {
        val id = first.newBoard("Albums", ranked = mapOf("S" to listOf("Kid A"), "A" to listOf("Blue Lines", "Mezzanine")))
        val uid = first.board(id).uid

        assertEquals(1, first.sync.sync().carried)
        second.sync.sync()

        val arrived = checkNotNull(second.boardByUid(uid))
        assertEquals("Albums", arrived.title)
        assertEquals(listOf("S", "A", "B", "C", "D"), arrived.tiers.filterNot { it.isPool }.map { it.label })
        assertEquals(listOf("Kid A"), second.cardsIn(arrived, "S"))
        assertEquals(listOf("Blue Lines", "Mezzanine"), second.cardsIn(arrived, "A"))

        val board = first.board(id)
        first.boards.renameTierList(id, "Albums, revised")
        val mezzanine = board.tiers.single { it.label == "A" }.items.single { it.title == "Mezzanine" }
        first.boards.moveItem(mezzanine.id, board.tiers.single { it.label == "S" }.id, 1)
        first.sync.sync()
        second.sync.sync()

        val changed = checkNotNull(second.boardByUid(uid))
        assertEquals("Albums, revised", changed.title)
        assertEquals(listOf("Kid A", "Mezzanine"), second.cardsIn(changed, "S"))
        assertEquals(listOf(200, 200), first.answersTo("PUT", "/boards/$uid").map { it.status })
    }

    // The site's e2e caught its own version of this: the first run on a new
    // phone came while the sign-in was settling, and nothing came down until
    // something changed there.
    @Test
    fun aPhoneSigningInWithNothingOfItsOwn_getsTheAccountsBoardsOnItsFirstSync() = runBlocking<Unit> {
        val films = first.board(first.newBoard("Films")).uid
        val games = first.board(first.newBoard("Games")).uid
        first.sync.sync()

        Phone(Emulators.signIn(account)).use { fresh ->
            fresh.ownership.hold()
            assertFalse(fresh.sync.sync().signedIn)
            fresh.ownership.release(moveGuestBoardsIn = false)
            val report = fresh.sync.sync()

            assertEquals(2, report.carried)
            assertEquals("Films", fresh.boardByUid(films)?.title)
            assertEquals("Games", fresh.boardByUid(games)?.title)
            assertTrue(fresh.answersTo("PUT", "/boards/$films").isEmpty())
        }
    }

    @Test
    fun displayModes_surviveTheTripBothWays() = runBlocking<Unit> {
        val scrolling = first.newBoard("Scrolling")
        val ranked = first.newBoard("Ranked")
        first.boards.setTierListDisplayMode(scrolling, TierListDisplayMode.HORIZONTAL_SCROLL)
        first.boards.setTierListDisplayMode(ranked, TierListDisplayMode.FLAT_RANKED)
        val scrollingUid = first.board(scrolling).uid
        val rankedUid = first.board(ranked).uid

        first.sync.sync()
        second.sync.sync()

        assertEquals("HORIZONTAL_SCROLL", second.boardsApi.board(scrollingUid).displayMode)
        assertEquals("FLAT_RANKED", second.boardsApi.board(rankedUid).displayMode)
        assertEquals(TierListDisplayMode.HORIZONTAL_SCROLL, second.boardByUid(scrollingUid)?.displayMode)
        assertEquals(TierListDisplayMode.FLAT_RANKED, second.boardByUid(rankedUid)?.displayMode)

        val there = checkNotNull(second.boardByUid(scrollingUid))
        second.boards.setTierListDisplayMode(there.id, TierListDisplayMode.FLAT_RANKED)
        second.sync.sync()
        first.sync.sync()

        assertEquals(TierListDisplayMode.FLAT_RANKED, first.board(scrolling).displayMode)
    }

    @Test
    fun editsOnBothPhones_keepBothBoards() = runBlocking<Unit> {
        val id = first.newBoard("Films")
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()
        val there = checkNotNull(second.boardByUid(uid))

        first.boards.renameTierList(id, "Films, first phone")
        first.sync.sync()
        second.boards.renameTierList(there.id, "Films, second phone")
        val report = second.sync.sync()

        assertEquals(0, report.refused)
        assertEquals("Films, second phone", second.boardByUid(uid)?.title)
        val kept = second.boards.getAllTierLists().single { it.uid != uid }
        assertEquals("Films, first phone", kept.title)
        assertNotNull(kept.arrivedFrom)
        assertEquals("Films, second phone", second.boardsApi.board(uid).title)

        first.sync.sync()
        assertEquals("Films, second phone", first.board(id).title)
    }

    // Danylo, 25.11: with the phone and the site both open, a second board
    // appeared. Different cards changed on each side are one board with both.
    @Test
    fun differentCardsMovedOnBothPhones_makeOneBoardWithBoth() = runBlocking<Unit> {
        val id = first.newBoard("Albums", ranked = mapOf("S" to listOf("Kid A"), "A" to listOf("Blue Lines")))
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()

        val here = first.board(id)
        first.boards.moveItem(here.tiers.single { it.label == "S" }.items.single().id, here.tiers.single { it.label == "A" }.id, 1)
        first.sync.sync()
        val there = checkNotNull(second.boardByUid(uid))
        second.boards.moveItem(there.tiers.single { it.label == "A" }.items.single().id, there.tiers.single { it.label == "B" }.id, 0)
        second.boards.renameTierList(there.id, "Albums, second phone")
        assertEquals(0, second.sync.sync().refused)
        first.sync.sync()

        for (phone in listOf(first, second)) {
            assertEquals(listOf(uid), phone.boards.getAllTierLists().map { it.uid })
            val board = checkNotNull(phone.boardByUid(uid))
            assertEquals("Albums, second phone", board.title)
            assertEquals(emptyList<String>(), phone.cardsIn(board, "S"))
            assertEquals(listOf("Kid A"), phone.cardsIn(board, "A"))
            assertEquals(listOf("Blue Lines"), phone.cardsIn(board, "B"))
        }
    }

    // 24.11, Backend's logs: only this phone wrote, and its own write coming
    // back made a second board. Writes in a row, the answer to one lost.
    @Test
    fun ownWritesInARow_withAnAnswerLost_makeNoSecondBoard() = runBlocking<Unit> {
        val id = first.newBoard("Series", ranked = mapOf("S" to listOf("The Wire"), "A" to listOf("Lost")))
        val uid = first.board(id).uid
        first.sync.sync()

        first.boards.renameTierList(id, "Series I've watched")
        val lose = AtomicBoolean(true)
        first.afterAnswer = { answer ->
            if (answer.method == "PUT" && answer.path == "/boards/$uid" && lose.getAndSet(false)) throw IOException("The answer never came")
        }
        first.sync.sync()
        first.afterAnswer = {}
        val board = first.board(id)
        first.boards.moveItem(board.tiers.single { it.label == "A" }.items.single().id, board.tiers.single { it.label == "B" }.id, 0)
        assertEquals(0, first.sync.sync().refused)
        first.sync.sync()
        second.sync.sync()

        for (phone in listOf(first, second)) {
            assertEquals(listOf(uid), phone.boards.getAllTierLists().map { it.uid })
            val arrived = checkNotNull(phone.boardByUid(uid))
            assertEquals("Series I've watched", arrived.title)
            assertEquals(listOf("Lost"), phone.cardsIn(arrived, "B"))
        }
    }

    // QA 490 N2b: the website discarded a game and started another; nothing on
    // the board changed but its game, which still has to reach a phone that has
    // already run once with the board open.
    @Test
    fun aNewGameAndNothingElse_comesDownWithTheNextRun() = runBlocking<Unit> {
        val id = first.newBoard("Films", ranked = mapOf("S" to listOf("Alien", "Arrival"), "A" to listOf("Dune", "Heat")))
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()
        val there = checkNotNull(second.boardByUid(uid))
        val cards = there.tiers.flatMap { it.items }.map { it.uid }
        val bracket = GameSpec(GameKind.Bracket, cards.size, seed = 5)
        val history = mutableListOf<Outcome>()
        repeat(2) {
            val (one, other) = checkNotNull(nextPair(bracket, history))
            history += Outcome(one, other, winner = one)
        }
        val game = SharedGame(bracket, ids = cards, history = history, round = progress(bracket, history).round, startedAt = System.currentTimeMillis())

        second.boards.setPlay(there.id, SharedGameJson.encode(game))
        second.sync.sync()
        val report = first.sync.sync()

        assertEquals(1, report.carried)
        val arrived = checkNotNull(SharedGameJson.decode(checkNotNull(first.board(id).play)))
        assertEquals(GameKind.Bracket, arrived.spec.kind)
        assertEquals(2, arrived.history.size)
    }

    // The other phone writes between this one reading the index and sending its
    // own: the account refuses with 409 and the board it holds, and nothing is lost.
    @Test
    fun aWriteThatLostTheRace_isRefused_andKeepsBoth() = runBlocking<Unit> {
        val id = first.newBoard("Games")
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()
        val there = checkNotNull(second.boardByUid(uid))
        second.boards.renameTierList(there.id, "Games, second phone")

        val raced = AtomicBoolean(false)
        second.afterAnswer = { answer ->
            if (answer.method == "GET" && answer.path == "/boards" && raced.compareAndSet(false, true)) {
                runBlocking {
                    first.boards.renameTierList(id, "Games, first phone")
                    first.sync.sync()
                }
            }
        }
        val report = second.sync.sync()

        assertTrue(raced.get())
        assertEquals(0, report.refused)
        val writes = second.answersTo("PUT", "/boards/$uid")
        assertEquals(listOf(409, 200), writes.map { it.status })
        assertTrue("CONFLICT" in writes.first().body)
        assertEquals("Games, second phone", second.boardByUid(uid)?.title)
        assertEquals("Games, first phone", second.boards.getAllTierLists().single { it.uid != uid }.title)
        assertEquals("Games, second phone", second.boardsApi.board(uid).title)
    }

    @Test
    fun aBoardDeletedForGoodOnOnePhone_isGoneFromTheOther() = runBlocking<Unit> {
        val id = first.newBoard("Sport")
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()

        first.boards.deleteTierListPermanently(id)
        first.sync.sync()
        second.sync.sync()

        assertEquals(listOf(204), first.answersTo("DELETE", "/boards/$uid").map { it.status })
        assertNull(second.boardByUid(uid))
        assertTrue(second.boards.getTrashEntries().isEmpty())
        val marker = second.boardsApi.index(second.expectedUser).boards.single { it.uid == uid }
        assertTrue(marker.deleted)
        assertEquals(BoardRemoval.FOREVER, marker.removal)
    }

    // 15.11: deleted for good elsewhere, a board with an edit of this phone's
    // waits in its trash; taken back out, it is in the account again.
    @Test
    fun aBoardTakenBackOutOfTheTrash_afterADeleteElsewhere_returnsToTheAccountAndTheOtherPhone() = runBlocking<Unit> {
        val id = first.newBoard("Pixar", ranked = mapOf("S" to listOf("Up")))
        val uid = first.board(id).uid
        first.sync.sync()
        second.sync.sync()
        second.boards.deleteTierListPermanently(second.boardByUid(uid)!!.id)
        second.sync.sync()
        first.boards.moveItem(first.board(id).tiers.single { it.label == "S" }.items.single().id, first.board(id).tiers.single { it.label == "A" }.id, 0)
        first.sync.sync()
        assertTrue(first.boardsApi.index(first.expectedUser).boards.single { it.uid == uid }.deleted)
        val trashed = first.boards.getTrashEntries().filterIsInstance<TrashEntry.DeletedList>().single { it.title == "Pixar" }

        first.boards.restoreTierLists(listOf(trashed.id))
        first.sync.sync()
        second.sync.sync()
        first.sync.sync()

        assertFalse(first.boardsApi.index(first.expectedUser).boards.single { it.uid == uid }.deleted)
        assertNull(first.boardsApi.board(uid).deletedAt)
        assertEquals(listOf("Up"), second.cardsIn(second.boardByUid(uid)!!, "A"))
        assertNotNull(first.boardByUid(uid))
        assertTrue(first.boards.getTrashEntries().none { it.title == "Pixar" })
    }
}
