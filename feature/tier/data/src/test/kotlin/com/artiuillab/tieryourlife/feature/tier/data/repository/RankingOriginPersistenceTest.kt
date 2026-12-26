package com.artiuillab.tieryourlife.feature.tier.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RankingOriginPersistenceTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var database: TierDatabase
    private lateinit var repository: RoomTierRepository
    private var owner: String? = "alice"

    @Before fun setUp() = open()

    @After fun close() = database.close()

    private fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.databaseBuilder(context, TierDatabase::class.java, File(folder.root, "ranking.db").absolutePath).build()
        repository = RoomTierRepository(database.tierDao(), TierImageStore(folder.newFolder(), openSource = { null }), { owner }) { 1000 }
    }

    private fun source() = TierList(
        id = 0, title = "Films", category = "film_tv",
        tiers = listOf(
            Tier(0, "S", "#111111", "#EEEEEE", listOf(TierItem(0, "Duplicate", null, sourceIndex = 1))),
            Tier(1, "Pool", "#222222", "#DDDDDD", listOf(TierItem(1, "Duplicate", null, sourceIndex = 0)), isPool = true),
        ),
    )

    @Test fun aRankingCopySurvivesReopenWithDuplicateBindingsAndUndo() = runBlocking {
        val id = repository.createRankingCopy(source(), "original", 123, RankingChoice.Private)
        val first = repository.getTierListById(id)!!
        database.close()
        open()
        val loaded = repository.getTierListByUid(first.uid)!!
        assertEquals("original", loaded.takenFrom)
        assertEquals(123L, loaded.originVersion)
        assertEquals(RankingChoice.Private, loaded.rankingChoice)
        assertEquals("film_tv", loaded.category)
        assertEquals(listOf(1, 0), loaded.tiers.flatMap { it.items }.map { it.sourceIndex })
        val removed = repository.deleteTierItem(loaded.tiers.first().items.single().id)!!
        repository.restoreTierItem(removed)
        assertEquals(1, repository.getTierListById(id)!!.tiers.first().items.single().sourceIndex)
        repository.setRankingChoice(id, RankingChoice.Offered)
        assertEquals(RankingChoice.Private, repository.getTierListById(id)!!.rankingChoice)
    }

    @Test fun anotherOwnerCannotReadOrChangeProvenanceAndAChangedVersionUnbindsIndices() = runBlocking {
        val id = repository.createRankingCopy(source(), "original", 123, RankingChoice.Private)
        val uid = repository.getTierListById(id)!!.uid
        owner = "bob"
        assertNull(repository.getTierListById(id))
        assertNull(repository.getTierListByUid(uid))
        repository.setRankingChoice(id, RankingChoice.Ranking)
        repository.setRankingOrigin(id, 999)
        owner = "alice"
        assertEquals(123L, repository.getTierListById(id)!!.originVersion)
        assertEquals(RankingChoice.Private, repository.getTierListById(id)!!.rankingChoice)
        repository.setRankingOrigin(id, 124)
        val updated = repository.getTierListById(id)!!
        assertEquals(124L, updated.originVersion)
        assertTrue(updated.tiers.flatMap { it.items }.all { it.sourceIndex == null })
    }

    @Test fun copiesOfAListAreOnlyThisAccountsBoardsTakenFromIt() = runBlocking {
        val first = repository.createRankingCopy(source(), "original", 123, RankingChoice.Private)
        repository.createRankingCopy(source(), "another", 5, RankingChoice.Private)
        repository.createTierList("Own", listOf("S"))
        owner = "bob"
        repository.createRankingCopy(source(), "original", 123, RankingChoice.Private)
        owner = "alice"

        val copies = repository.getCopiesOf("original")

        assertEquals(listOf(first), copies.map { it.id })
        assertEquals(repository.getAllTierLists().filter { it.takenFrom == "original" }, copies)
    }

    @Test fun aFailedCopyRollsBackTheBoardAndAllEarlierCards() = runBlocking {
        database.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_copy BEFORE INSERT ON tier_items WHEN NEW.title = 'Abort' BEGIN SELECT RAISE(ABORT, 'injected'); END")
        val source = source().let { it.copy(tiers = it.tiers + Tier(2, "A", "#333333", "#CCCCCC", listOf(TierItem(2, "Abort", null)))) }
        val result = runCatching { repository.createRankingCopy(source, "original", 123, RankingChoice.Offered) }
        assertTrue(result.isFailure)
        assertTrue(repository.getAllTierLists().isEmpty())
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM tier_items").use { cursor ->
            check(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test fun explicitReaderSaveUpdatesOneCopyAndRejectsAStaleVisitWithoutTouchingItsCards() = runBlocking {
        val id = repository.saveReaderVersion(null, source(), "original", 123, RankingChoice.Private)
        val before = requireNotNull(repository.getTierListById(id))
        val row = before.tiers.first()
        val pool = before.tiers.single { it.isPool }
        val changed = before.copy(
            tiers = listOf(
            row.copy(colorDark = "#123456", items = row.items + pool.items),
            pool.copy(items = listOf(TierItem(-2, "Reader added", null))),
        ),
        )
        assertEquals(id, repository.saveReaderVersion(before, changed, "original", 123, RankingChoice.Private))
        assertTrue(runCatching { repository.saveReaderVersion(before, before, "original", 123, null) }.isFailure)
        assertTrue(runCatching { repository.saveReaderVersion(null, source(), "original", 123, null) }.isFailure)
        database.close()
        open()
        val result = repository.getCopiesOf("original").single()
        assertEquals(before.uid, result.uid)
        assertEquals("#123456", result.tiers.first().colorDark)
        assertEquals((row.items + pool.items).map { it.uid }, result.tiers.first().items.map { it.uid })
        assertEquals("Reader added", result.tiers.single { it.isPool }.items.single().title)
    }

    @Test fun aCardAddedBeforeSaving_keepsTheNameItsLinkKnowsItBy() = runBlocking {
        fun TierList.adding(vararg cards: TierItem) = copy(tiers = tiers.map { if (it.isPool) it.copy(items = it.items + cards) else it })
        suspend fun uids(id: Long) = requireNotNull(repository.getTierListById(id)).tiers.flatMap { it.items }.associate { it.title to it.uid }

        val id = repository.saveReaderVersion(null, source().adding(TierItem(-2, "Fox", null, uid = "fox")), "original", 123, null)
        assertEquals("fox", uids(id)["Fox"])

        val before = requireNotNull(repository.getTierListById(id))
        repository.saveReaderVersion(before, before.adding(TierItem(-3, "Elk", null, uid = "elk")), "original", 123, null)
        assertEquals(listOf("fox", "elk"), uids(id).let { listOf(it["Fox"], it["Elk"]) })

        val other = repository.saveReaderVersion(null, source().adding(TierItem(-2, "Fox", null, uid = "fox")), "another", 123, null)
        assertTrue("one name is one card", uids(other)["Fox"] !in setOf("fox", "", null))
    }

    // UX review 23.12, item 13: work kept across the author's change is saved over the copy made before it.
    @Test fun savingOverACopyOfAnOlderVersion_followsTheListsCardsToTheirNewNumbers() = runBlocking {
        val old = TierList(
            id = 0, title = "Films", category = "film_tv",
            tiers = listOf(
                Tier(0, "S", "#111111", "#EEEEEE", listOf(TierItem(0, "Dune", "https://i/old.jpg", sourceIndex = 0))),
                Tier(1, "Pool", "#222222", "#DDDDDD", listOf(TierItem(1, "Heat", null, sourceIndex = 1), TierItem(-2, "My own", null)), isPool = true),
            ),
        )
        val id = repository.saveReaderVersion(null, old, "original", 1, RankingChoice.Private)
        val before = requireNotNull(repository.getTierListById(id))
        val uids = before.tiers.flatMap { it.items }.associate { it.title to it.uid }
        // The author took Heat off, put Alien in front and gave Dune another picture.
        val now = before.copy(
            tiers = listOf(
                before.tiers[0].copy(items = listOf(TierItem(1, "Dune", "https://i/new.jpg", sourceIndex = 1))),
                before.tiers[1].copy(items = listOf(TierItem(0, "Alien", null, sourceIndex = 0))),
            ),
        )

        assertEquals(id, repository.saveReaderVersion(before, now, "original", 2, RankingChoice.Private))

        val after = repository.getCopiesOf("original").single()
        assertEquals(2L, after.originVersion)
        val dune = after.tiers[0].items.single()
        assertEquals(listOf(uids["Dune"], "https://i/new.jpg", 1), listOf(dune.uid, dune.imageUrl, dune.sourceIndex))
        // Nothing already saved is lost: what the list no longer has waits in Cards left as the reader's own.
        assertEquals(listOf("Alien" to 0, "Heat" to null, "My own" to null), after.tiers[1].items.map { it.title to it.sourceIndex })
    }
}
