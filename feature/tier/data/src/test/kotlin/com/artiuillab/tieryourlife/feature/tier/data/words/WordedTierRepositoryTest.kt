package com.artiuillab.tieryourlife.feature.tier.data.words

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.OriginalLists
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Danylo, 26.12: the app spoke Ukrainian and a copy of a House list stayed in Russian. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WordedTierRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private lateinit var database: TierDatabase
    private lateinit var saved: RoomTierRepository
    private lateinit var boards: WordedTierRepository
    private val originals = Originals()
    private var language = "uk-UA"
    private var unspoken: String? = null
    private var now = NOW

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, TierDatabase::class.java).build()
        saved = RoomTierRepository(database.tierDao(), TierImageStore(folder.newFolder(), openSource = { null })) { NOW }
        boards = started()
    }

    @After fun close() = database.close()

    /** As the app starts: what was shown before is forgotten, what the phone keeps is not. */
    private fun started() = WordedTierRepository(
        saved, FileCopyWords(File(folder.root, "words.json"), database.guestBoardsDao()::everyBoardUid), originals, { language }, { unspoken }, { now },
    )

    private suspend fun russianCopy(): Long = saved.createRankingCopy(
        TierList(
            id = 0, title = "Фильмы",
            tiers = listOf(
                Tier(0, "Лучшее", "#1", "#1", listOf(TierItem(0, "Схватка", HEAT, sourceIndex = 1)), caption = "Люблю"),
                Tier(1, "Pool", "#2", "#2", listOf(TierItem(1, "Чужой", ALIEN, sourceIndex = 0)), isPool = true),
            ),
        ),
        "films", VERSION, RankingChoice.Private,
    )

    private suspend fun shown(id: Long) = requireNotNull(boards.getTierListById(id))
    private suspend fun kept(id: Long) = requireNotNull(saved.getTierListById(id))
    private fun TierList.names() = tiers.flatMap { it.items }.map { it.title }
    private val TierList.first get() = tiers.first()

    @Test fun opened_aCopySpeaksTheReadersLanguage_andNothingSavedChanges() = runBlocking {
        val id = russianCopy()
        val before = kept(id)
        assertEquals("until it is opened, as it was saved", before, shown(id))

        assertTrue(boards.refreshWords(id))
        val board = shown(id)
        assertEquals("Фільми", board.title)
        assertEquals(listOf("Сутичка", "Чужий"), board.names())
        assertEquals("Найкраще" to "Люблю це", board.first.label to board.first.caption)
        assertEquals("Фільми", boards.getTierListSummaries().single().title)
        assertEquals(board, boards.getAllTierLists().single())
        assertEquals(board, boards.getTierListByUid(board.uid))
        assertEquals("what sync sends is what was saved, edited when it was", before, kept(id))
        assertFalse("found again, nothing reads differently", boards.refreshWords(id))
    }

    /** Danylo's phone, 27.12: the name in Your lists stayed Russian until the copy was opened. */
    @Test fun aCopyNeverOpened_isNamedAsOneToLookUp_untilItsWordsAreFound() = runBlocking {
        val id = russianCopy()
        saved.createTierList("Own", emptyList())
        assertEquals(listOf(id), boards.copiesWithoutWords())
        assertTrue(boards.refreshWords(id))
        assertEquals(emptyList<Long>(), boards.copiesWithoutWords())
        language = "en"
        assertEquals("in another language they are others", listOf(id), boards.copiesWithoutWords())
    }

    @Test fun aListThatDidNotAnswer_isNotAskedAtEveryLook() = runBlocking {
        val id = russianCopy()
        originals.reachable = false
        assertFalse(boards.refreshWords(id))
        assertEquals(emptyList<Long>(), boards.copiesWithoutWords())
        now += 10 * 60 * 1000
        assertEquals(listOf(id), boards.copiesWithoutWords())
    }

    @Test fun withNoNetwork_theWordsFoundEarlierStay_andAnotherLanguageShowsWhatIsSaved() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        originals.reachable = false
        boards = started()
        assertFalse(boards.refreshWords(id))
        assertEquals("Фільми", shown(id).title)

        language = "de"
        assertFalse(boards.refreshWords(id))
        assertEquals(kept(id), shown(id))
        originals.reachable = true
        assertTrue(boards.refreshWords(id))
        assertEquals("a language it has no words in reads it as written", listOf("Heat", "Alien"), shown(id).names())
    }

    @Test fun closedUnchanged_aNameIsNotWritten_andAnotherIsThePersonsOwn() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        val before = kept(id)
        val board = shown(id)
        val card = board.first.items.single()
        boards.renameTierList(id, board.title)
        boards.renameItem(card.id, card.title)
        boards.editTier(board.first.id, board.first.label, board.first.caption, "#9", "#9")
        assertEquals(before.title, kept(id).title)
        assertEquals(before.names(), kept(id).names())
        assertEquals(before.first.label to before.first.caption, kept(id).first.label to kept(id).first.caption)
        assertEquals("#9", kept(id).first.colorLight)

        boards.renameItem(card.id, "Лучший фильм")
        boards.renameTierList(id, "Мои вечера")
        boards.refreshWords(id)
        assertEquals("Мои вечера", shown(id).title)
        assertEquals(listOf("Лучший фильм", "Чужий"), shown(id).names())
    }

    @Test fun aScreenFromBeforeTheLanguageChanged_stillWritesNothingOfIt() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        val card = shown(id).first.items.single()
        language = "en"
        boards.refreshWords(id)
        assertEquals("Heat", shown(id).first.items.single().title)
        boards.renameItem(card.id, card.title)
        assertEquals("Схватка", kept(id).first.items.single().title)
    }

    @Test fun aTierDeletedAndBroughtBack_keepsItsSavedWords() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        val before = shown(id)
        val row = before.first
        assertTrue(boards.deleteTierToPool(row.id))
        shown(id)
        boards.restoreTier(id, row.label, row.caption, row.colorLight, row.colorDark, 0, row.items.map { it.id })
        assertEquals("Лучшее" to "Люблю", kept(id).first.label to kept(id).first.caption)
        assertEquals("and reads as it did", row.label to row.caption, shown(id).first.label to shown(id).first.caption)
        assertEquals(before.names(), shown(id).names())

        boards.renameTier(kept(id).first.id, "Моё", null)
        val own = shown(id).first
        boards.deleteTierToPool(own.id)
        boards.restoreTier(id, own.label, own.caption, own.colorLight, own.colorDark, 0, own.items.map { it.id })
        assertEquals("the person's own words come back as they are", "Моё" to null, kept(id).first.label to kept(id).first.caption)
    }

    @Test fun goingOutAsAListOfItsOwn_itTakesTheWordsShown() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        val sent = shown(id)
        boards.setPublished(id, "mine", "print")
        assertEquals(sent.names(), kept(id).names())
        assertEquals(sent.title, kept(id).title)
        assertEquals(sent.first.label to sent.first.caption, kept(id).first.label to kept(id).first.caption)

        language = "en"
        boards.refreshWords(id)
        assertEquals("what everybody reads", sent.names(), shown(id).names())
        boards.editTier(sent.first.id, sent.first.label, sent.first.caption, "#9", "#9")
        assertEquals("not back to the words it was saved in", sent.first.label, kept(id).first.label)
    }

    @Test fun onTheListsPage_theCopySpeaksTheSame_andSavingKeepsItsWords() = runBlocking {
        val id = russianCopy()
        val before = kept(id)
        val copy = boards.getCopiesOf("films").single()
        assertEquals(listOf("Сутичка", "Чужий"), copy.names())
        assertEquals("the page's own reading of the list is enough", 0, originals.asked)

        val (ranked, pool) = copy.tiers
        val all = copy.copy(id = 0, tiers = listOf(ranked.copy(id = 1, items = pool.items + ranked.items), pool.copy(id = -1, items = emptyList())))
        assertEquals(id, boards.saveReaderVersion(copy, all, "films", VERSION, RankingChoice.Private))
        assertEquals(before.title, kept(id).title)
        assertEquals("Лучшее" to "Люблю", kept(id).first.label to kept(id).first.caption)
        assertEquals(listOf("Чужой", "Схватка"), kept(id).first.items.map { it.title })
    }

    @Test fun overANewerVersionOfTheList_itsCardsAreFoundByTheNamesShown() = runBlocking {
        val id = russianCopy()
        val copy = boards.getCopiesOf("films").single()
        val page = copy.copy(
            id = 0,
            tiers = copy.tiers.map { row -> row.copy(items = row.items.map { it.copy(uid = "", sourceIndex = 1 - requireNotNull(it.sourceIndex)) }) },
        )
        boards.saveReaderVersion(copy, page, "films", VERSION + 1, RankingChoice.Private)
        assertEquals("no card twice", listOf("Схватка", "Чужой"), kept(id).names())
        assertEquals(VERSION + 1, kept(id).originVersion)
    }

    @Test fun inTheTrash_itSaysTheSame_andWordsOfABoardThatIsGoneGoToo() = runBlocking {
        val id = russianCopy()
        boards.refreshWords(id)
        boards.deleteTierLists(listOf(id))
        assertEquals("Фільми", boards.getTrashEntries().single().title)
        val uid = boards.getTrashEntries().single().let { (it as TrashEntry.DeletedList).uid }
        boards.emptyTrash()
        boards.refreshWords(russianCopy())
        assertFalse(uid in File(folder.root, "words.json").readText())
    }

    /** A Persian reader's copy, saved in the English the app showed before. */
    @Test fun aCopyOfAListInTheReadersOwnLanguage_speaksItsAuthorsWords() = runBlocking {
        language = "en-US"
        originals.list = films.copy(
            summary = films.summary.copy(title = "فیلم‌ها", names = emptyMap()),
            tiers = films.tiers.map { it.copy(label = "عالی", caption = null) },
            translations = ListTranslations(mapOf("en" to mapOf("فیلم‌ها" to "Films", "عالی" to "Excellent"))),
            language = "fa",
        )
        val id = saved.createRankingCopy(
            TierList(
                id = 0, title = "Films",
                tiers = listOf(
                    Tier(0, "Excellent", "#1", "#1", listOf(TierItem(0, "Heat", HEAT, sourceIndex = 1))),
                    Tier(1, "Pool", "#2", "#2", listOf(TierItem(1, "Alien", ALIEN, sourceIndex = 0)), isPool = true),
                ),
            ),
            "films", VERSION, RankingChoice.Private,
        )
        boards.refreshWords(id)
        assertEquals("Films" to "Excellent", shown(id).title to shown(id).first.label)

        unspoken = "fa"
        assertEquals("the English found before is not theirs", listOf(id), boards.copiesWithoutWords())
        assertTrue(boards.refreshWords(id))
        assertEquals("فیلم‌ها" to "عالی", shown(id).title to shown(id).first.label)
        assertEquals("فیلم‌ها", boards.getTierListSummaries().single().title)
        assertEquals("Films", kept(id).title)

        unspoken = null
        boards.refreshWords(id)
        assertEquals("English chosen in Settings", "Films" to "Excellent", shown(id).title to shown(id).first.label)
    }

    private class Originals : OriginalLists {
        var reachable = true
        var asked = 0
        var list = films
        override suspend fun now(id: String): PublishedList? {
            asked++
            return list.takeIf { reachable && id == "films" }
        }

        override suspend fun lastSeen(id: String): PublishedList? = list.takeIf { reachable && id == "films" }
    }

    private companion object {
        const val NOW = 1_000L
        const val VERSION = 100L
        const val HEAT = "https://img.test/heat"
        const val ALIEN = "https://img.test/alien"

        val films = PublishedList(
            summary = PublishedListSummary(
                id = "films", title = "Films", authorUid = "house", authorName = "TierYourLife", category = "film_tv", itemCount = 2,
                updatedAtMillis = VERSION, names = mapOf("ru" to "Фильмы", "uk" to "Фільми"),
            ),
            tiers = listOf(Tier(1, "Best", "#1", "#1", emptyList(), caption = "Loved")),
            items = listOf(TierItem(1, "Alien", ALIEN), TierItem(2, "Heat", HEAT)),
            translations = ListTranslations(
                mapOf(
                    "ru" to mapOf("Alien" to "Чужой", "Heat" to "Схватка", "Best" to "Лучшее", "Loved" to "Люблю"),
                    "uk" to mapOf("Alien" to "Чужий", "Heat" to "Сутичка", "Best" to "Найкраще", "Loved" to "Люблю це"),
                ),
            ),
        )
    }
}
