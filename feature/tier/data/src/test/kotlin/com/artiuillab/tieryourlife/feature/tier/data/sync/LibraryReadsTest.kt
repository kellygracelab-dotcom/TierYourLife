package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Collections

/** Codex AD32: a library of a hundred boards with one edited is read in a few queries, and only that board goes up. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LibraryReadsTest : SyncEngineBench() {

    private val reads: MutableList<String> = Collections.synchronizedList(mutableListOf())

    @Before
    fun countReads() {
        database.close()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, TierDatabase::class.java)
            .setQueryCallback({ sql, _ -> if (isRead(sql)) reads += sql }, Runnable::run)
            .build()
        dao = database.boardSyncDao()
    }

    private fun isRead(sql: String) = sql.trimStart().startsWith("SELECT", ignoreCase = true) && "room_table_modification_log" !in sql

    @Test
    fun oneEditInAHundredBoards_isFoundAndSentInAFewReads_andOnlyItGoesUp() = runBlocking {
        val uids = List(BOARDS) { givenLocalBoard("Board $it", itemTitle = "Card $it") }
        val engine = engine()
        engine.sync()
        assertEquals(emptySet<String>(), engine.unsent())
        val keptBefore = boards.kept.size

        database.tierDao().updateTierListTitle(dao.boardByUid(uids[42])!!.id, "Board 42, renamed")
        reads.clear()
        val unsent = engine.unsent()
        val readsToFindIt = reads.size
        reads.clear()
        val report = engine.sync()
        val readsToSendIt = reads.size

        assertEquals(1, unsent.size)
        assertTrue(unsent.single().startsWith(uids[42]))
        assertTrue("found in $readsToFindIt reads, was two a board", readsToFindIt <= FEW)
        assertTrue("sent in $readsToSendIt reads, was seven a board", readsToSendIt <= RUN)
        assertEquals(1, report.carried)
        assertEquals(listOf(uids[42]), boards.kept.drop(keptBefore).map { it.first })
        assertEquals("Board 42, renamed", boards.server.getValue(uids[42]).title)
        assertEquals(emptySet<String>(), engine.unsent())
    }

    @Test
    fun aRunWithNothingNew_carriesNothing() = runBlocking {
        List(10) { givenLocalBoard("Board $it") }
        val engine = engine()
        assertEquals(10, engine.sync().carried)

        val again = engine.sync()

        assertEquals("boards both sides agree on are not written down again", 0, again.carried)
        assertEquals(10, boards.kept.size)
    }

    @Test
    fun anAgreementMissingHere_isWrittenDownAgain() = runBlocking {
        val uid = givenLocalBoard("Films")
        val engine = engine()
        engine.sync()
        agreed.forget(someone, uid)

        assertEquals(1, engine.sync().carried)

        assertTrue(agreed.holds(someone, uid))
        assertEquals(0, engine.sync().carried)
    }

    @Test
    fun aBoardThrownInTheTrash_andAStar_stillGoUp() = runBlocking {
        val uids = List(10) { givenLocalBoard("Board $it") }
        val engine = engine()
        engine.sync()
        val tiers = database.tierDao()

        tiers.markTierListsDeleted(listOf(dao.boardByUid(uids[3])!!.id), deletedAt = 5)
        tiers.setFavouritedAt(dao.boardByUid(uids[7])!!.id, 6, 6)
        val unsent = engine.unsent()

        assertTrue(unsent.any { it.startsWith(uids[3]) })
        assertTrue(unsent.any { it.startsWith("${uids[7]}:star") })
        val keptBefore = boards.kept.size
        engine.sync()
        assertEquals(5L, boards.kept.drop(keptBefore).single { it.first == uids[3] }.second.deletedAt)
        assertEquals(6L, boards.server.getValue(uids[7]).favouritedAt)
        assertEquals(emptySet<String>(), engine.unsent())
    }

    private companion object {
        const val BOARDS = 100

        /** The sync records, the account's boards, their tiers and their cards. */
        const val FEW = 4

        /** 19 measured for the whole run: the library twice over, the one board sent, its pictures and covers. */
        const val RUN = 25
    }
}
