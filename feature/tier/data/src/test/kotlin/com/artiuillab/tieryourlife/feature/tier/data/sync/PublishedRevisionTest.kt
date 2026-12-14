package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Codex AD07: the revision belongs to one list, and goes with the board's tie to it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PublishedRevisionTest : SyncEngineBench() {

    @Test
    fun theRevision_staysWithItsList_andGoesWhenTheBoardIsOutAsAnother() = runBlocking {
        val uid = givenLocalBoard("Films", publishedId = "pub-1")
        val id = dao.boardByUid(uid)!!.id
        val tiers = database.tierDao()

        tiers.setPublishedRevision(id, 4)
        tiers.setPublished(id, "pub-1", "fp-2")
        assertEquals(4L, dao.boardByUid(uid)!!.publishedRevision)

        tiers.setPublished(id, "pub-2", "fp-3")
        assertNull(dao.boardByUid(uid)!!.publishedRevision)

        tiers.setPublishedRevision(id, 1)
        tiers.setPublished(id, null, null)
        assertNull(dao.boardByUid(uid)!!.publishedRevision)
        // Nothing to keep on a board that is not out.
        tiers.setPublishedRevision(id, 9)
        assertNull(dao.boardByUid(uid)!!.publishedRevision)
    }

    // The account says the list is gone: the revision goes with the id.
    @Test
    fun aListGoneFromTheAccount_takesItsRevision() = runBlocking {
        val uid = givenLocalBoard("Films", publishedId = "pub-1")
        database.tierDao().setPublishedRevision(dao.boardByUid(uid)!!.id, 4)

        dao.forgetPublished(someone, listOf("pub-1"))

        assertNull(dao.boardByUid(uid)!!.publishedRevision)
    }

    // Proxy 14.12: the base belongs to the content; content from elsewhere with none leaves the board with none.
    @Test
    fun aBoardFromTheAccount_withNoBase_leavesNone() = runBlocking {
        val preferences = FakeAppPreferences().apply { setBackUpBoards(someone, true) }
        val accounts = FakeAccountRepository(initial = FakeAccountRepository.signedIn)
        val uid = givenLocalBoard("Films", publishedId = "pub-1")
        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()
        database.tierDao().setPublishedRevision(dao.boardByUid(uid)!!.id, 4)
        boards.server[uid] = theirBoard(uid, title = "Films, renamed elsewhere", revision = 2, fingerprint = "theirs-2").copy(publishedId = "pub-1")

        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()

        assertEquals("Films, renamed elsewhere", dao.boardByUid(uid)!!.title)
        assertEquals("pub-1", dao.boardByUid(uid)!!.publishedId)
        assertNull(dao.boardByUid(uid)!!.publishedRevision)
    }

    // Proxy 14.12: a base learned here goes up alone, so another phone edits from it; once, not every run.
    @Test
    fun aBaseLearnedHere_goesUpAlone_once() = runBlocking {
        val preferences = FakeAppPreferences().apply { setBackUpBoards(someone, true) }
        val accounts = FakeAccountRepository(initial = FakeAccountRepository.signedIn)
        val uid = givenLocalBoard("Films", publishedId = "pub-1")
        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()
        val engine = engine(preferences = preferences, accounts = accounts, community = PubOneOut)
        assertEquals(emptySet<String>(), engine.unsent())
        database.tierDao().setPublishedRevision(dao.boardByUid(uid)!!.id, 4)
        // QA 14.12 (D-A1): a base learned here is something to send, so the edits watcher sends it at once.
        assertEquals(setOf("$uid:base:4"), engine.unsent())

        engine.sync()
        assertEquals(emptySet<String>(), engine.unsent())
        assertEquals(4L, boards.server.getValue(uid).publishedRevision)
        assertEquals(4L, boards.kept.last().second.publishedRevision)
        val writes = boards.kept.size

        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()
        assertEquals(writes, boards.kept.size)
    }

    // The base belongs to the content it came with: another phone's edit brings its own.
    @Test
    fun aBoardFromTheAccount_bringsItsBase() = runBlocking {
        val preferences = FakeAppPreferences().apply { setBackUpBoards(someone, true) }
        val accounts = FakeAccountRepository(initial = FakeAccountRepository.signedIn)
        val uid = givenLocalBoard("Films", publishedId = "pub-1")
        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()
        database.tierDao().setPublishedRevision(dao.boardByUid(uid)!!.id, 4)
        boards.server[uid] = theirBoard(uid, title = "Films, updated elsewhere", revision = 5, fingerprint = "theirs-5")
            .copy(publishedId = "pub-1", publishedRevision = 6)

        engine(preferences = preferences, accounts = accounts, community = PubOneOut).sync()

        assertEquals(6L, dao.boardByUid(uid)!!.publishedRevision)
    }

    /** The account has pub-1 out, so the board's tie to it stands. */
    private object PubOneOut : FakeCommunityRepository() {
        override suspend fun myPublished(): Result<List<PublishedListSummary>> = Result.success(
            listOf(PublishedListSummary(id = "pub-1", title = "Films", authorUid = "", authorName = "", category = "film_tv", itemCount = 1, updatedAtMillis = 0)),
        )
    }
}
