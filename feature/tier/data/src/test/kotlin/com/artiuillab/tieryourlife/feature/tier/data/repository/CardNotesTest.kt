package com.artiuillab.tieryourlife.feature.tier.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PublishFingerprint
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What a person wrote about a card stays with the card whatever happens to it, and is no change to what they published. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CardNotesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: TierDatabase
    private lateinit var lists: RoomTierRepository
    private lateinit var notes: RoomCardNotes
    private var clock = 1_000L

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, TierDatabase::class.java).build()
        lists = RoomTierRepository(database.tierDao(), TierImageStore(directory = folder.root, openSource = { null })) { clock }
        notes = RoomCardNotes(database.cardNoteDao(), { null }, { clock })
    }

    @After
    fun tearDown() = database.close()

    private suspend fun board(vararg titles: String): TierList {
        val id = lists.createTierList("Films", emptyList())
        lists.addItemsToPool(id, titles.map { PoolItemDraft(it, imageUrl = "https://i/$it.jpg") })
        return lists.getTierListById(id)!!
    }

    private fun TierList.card(title: String): TierItem = tiers.flatMap { it.items }.single { it.title == title }
    private suspend fun TierList.now() = lists.getTierListById(id)!!

    @Test
    fun written_changed_andTakenAway() = runBlocking {
        val board = board("Dune")
        val card = board.card("Dune")

        assertEquals("Good\n\nVery", notes.keep(card.id, "Good\r\n\rVery", seen = ""))
        clock = 2_000
        notes.keep(card.id, "Great", seen = "Good\n\nVery")
        val note = board.now().card("Dune").note!!
        assertEquals("Great", note.text)
        assertEquals("first written", 1_000, note.createdAt)
        assertEquals(2_000, note.changedAt)

        assertEquals("", notes.keep(card.id, " \n ", seen = "Great"))
        assertNull(board.now().card("Dune").note)
    }

    @Test
    fun theSameWords_areNotAnEdit() = runBlocking {
        val card = board("Dune").card("Dune")
        notes.keep(card.id, "Good", seen = "")
        clock = 2_000

        notes.keep(card.id, "Good", seen = "Good")

        assertEquals(1_000, lists.getAllTierLists().single().card("Dune").note!!.changedAt)
    }

    @Test
    fun wordsThatCameFromTheAccountWhileWriting_areJoined_notWrittenOver() = runBlocking {
        val card = board("Dune").card("Dune")
        notes.keep(card.id, "From the site", seen = "")

        assertEquals("Typed here\n\nFrom the site", notes.keep(card.id, "Typed here", seen = ""))
        assertEquals("nothing typed takes nothing away", "Typed here\n\nFrom the site", notes.keep(card.id, "", seen = ""))
    }

    @Test
    fun spacesAround_areNotKept() = runBlocking {
        val card = board("Dune").card("Dune")
        assertEquals("Good\n\n film", notes.keep(card.id, listOf("", " Good", "", " film ", "").joinToString("\r\n"), seen = ""))
    }

    @Test
    fun aMove_aNewNameOrPicture_andATierGone_leaveTheWords() = runBlocking {
        val board = board("Dune", "Alien")
        val card = board.card("Dune")
        notes.keep(card.id, "Good", seen = "")
        val tier = board.tiers.first { !it.isPool }

        lists.moveItem(card.id, tier.id, 0)
        lists.renameItem(card.id, "Dune (2021)")
        lists.deleteTierToPool(tier.id)

        assertEquals("Good", board.now().card("Dune (2021)").note?.text)
    }

    @Test
    fun aGame_placingEveryCard_leavesTheWords() = runBlocking {
        val board = board("Dune", "Alien")
        notes.keep(board.card("Dune").id, "Good", seen = "")
        val before = board.now().tiers.associate { tier -> tier.id to tier.items.map { it.id } }
        val first = board.tiers.first { !it.isPool }.id
        val after = before.mapValues { (tier, _) -> if (tier == first) before.values.flatten().reversed() else emptyList() }

        assertTrue(lists.arrangeBoard(board.id, before, after))

        assertEquals("Good", board.now().tiers.first { it.id == first }.items.single { it.title == "Dune" }.note?.text)
    }

    @Test
    fun aCardTakenOff_bringsItsWordsBackWithUndo() = runBlocking {
        val board = board("Dune")
        val card = board.card("Dune")
        notes.keep(card.id, "Good", seen = "")

        val removed = lists.deleteTierItem(card.id)!!
        lists.restoreTierItem(removed)

        assertEquals("Good", board.now().card("Dune").note?.text)
    }

    @Test
    fun theTrash_keepsTheWords_andSaysThereAreSome() = runBlocking {
        val board = board("Dune")
        val plain = board("Alien")
        notes.keep(board.card("Dune").id, "Good", seen = "")
        assertTrue(notes.any())

        lists.deleteTierLists(listOf(board.id, plain.id))
        val entries = lists.getTrashEntries().filterIsInstance<TrashEntry.DeletedList>().associateBy { it.id }
        assertEquals(1, entries.getValue(board.id).cardsWithNotes)
        assertEquals(0, entries.getValue(plain.id).cardsWithNotes)
        assertFalse("none on a list one can open", notes.any())

        lists.restoreTierLists(listOf(board.id))
        assertEquals("Good", board.now().card("Dune").note?.text)
    }

    @Test
    fun aCopyOfOnesOwnList_hasTheWords() = runBlocking {
        val board = board("Dune")
        notes.keep(board.card("Dune").id, "Good", seen = "")
        val now = board.now()

        val copy = lists.createFromTemplate("Copy", "", now.tiers.filterNot { it.isPool }, now.tiers.filter { it.isPool }.flatMap { it.items })

        assertEquals("Good", lists.getTierListById(copy)!!.card("Dune").note?.text)
    }

    @Test
    fun wordsAlone_areNoChangeToThePublishedList() = runBlocking {
        val board = board("Dune")
        lists.setPublished(board.id, "pub-1", PublishFingerprint.of(board.now()) { null })
        assertFalse(lists.isKnownBehind(board.now()))

        notes.keep(board.card("Dune").id, "Good", seen = "")

        assertFalse(lists.isKnownBehind(board.now()))
        assertEquals(emptySet<String>(), lists.publishedStanding().knownBehind)
    }

    @Test
    fun aCardFromTheSearch_remembersWhatItIs_afterAnotherPicture() = runBlocking {
        val id = lists.createTierList("Films", emptyList())
        val found = com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution("tmdb", id = "tmdb:movie:603")
        val card = lists.addItemsToPool(id, listOf(PoolItemDraft("The Matrix", "https://i/m.jpg", attribution = found))).single()

        database.tierDao().updateTierItemImage(card, "/files/tier_images/photo-1")

        assertEquals("tmdb:movie:603", database.boardSyncDao().itemsOf(id).single().catalogueId)
    }
}
