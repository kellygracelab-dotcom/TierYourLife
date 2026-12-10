package com.artiuillab.tieryourlife.feature.tier.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.TierDao
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.summary
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

private val CAPTIONS = listOf("Best", "Great", "Good", "Okay", "Worst")

@RunWith(AndroidJUnit4::class)
class RoomTierRepositoryTest {

    private lateinit var database: TierDatabase
    private lateinit var dao: TierDao
    private lateinit var imagesDir: File
    private lateinit var repository: RoomTierRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            TierDatabase::class.java,
        ).build()
        dao = database.tierDao()
        imagesDir = File(context.cacheDir, "test_tier_images_${System.nanoTime()}")
        val imageStore = TierImageStore(imagesDir, openSource = { uri -> ByteArrayInputStream("bytes of $uri".toByteArray()) })
        repository = RoomTierRepository(dao, imageStore, BoardOwnership(FakeAccountRepository(), database.ownerDao(), database.guestBoardsDao(), FakeAppPreferences()))
    }

    @After
    fun tearDown() {
        database.close()
        imagesDir.deleteRecursively()
    }

    @Test
    fun concurrentEditsReuseOnePersonalCopyAndKeepItsLocalChanges() = runBlocking {
        val source = requireNotNull(repository.getTierListById(repository.createTierList("Films", CAPTIONS)))
        val ids = List(2) { async { repository.createRankingCopy(source, "published", 10, null) } }.awaitAll()
        assertEquals(1, ids.distinct().size)
        val copy = repository.getCopiesOf("published").single()
        val row = copy.tiers.first { !it.isPool }
        repository.editTier(row.id, "My favourites", row.caption, "#123456", "#654321")
        assertEquals(copy.id, repository.createRankingCopy(source, "published", 10, null))
        val edited = repository.getCopiesOf("published").single().tiers.single { it.id == row.id }
        assertEquals("My favourites", edited.label)
        assertEquals("#123456", edited.colorLight)
        assertEquals("#654321", edited.colorDark)
        assertEquals(source, repository.getTierListById(source.id))
    }

    @Test
    fun get_tier_list_by_missing_id_returns_null() = runBlocking {
        val actual = repository.getTierListById(Long.MAX_VALUE)

        assertNull(actual)
    }

    @Test
    fun get_tier_list_by_existing_id_returns_mapped_domain_graph() = runBlocking {
        val tierList = TierListEntity(title = "Films")
        val tierListId = dao.insertTierList(tierList)
        val tier = TierEntity(
            tierListId = tierListId,
            position = 1,
            label = "S",
            colorLight = "#B03A32",
            colorDark = "#F1948C",
        )
        val tierId = dao.insertTier(tier)
        val item = TierItemEntity(
            tierId = tierId,
            position = 1,
            title = "The Shawshank Redemption",
            imageUrl = "https://example.com/shawshank.jpg",
        )
        dao.insertTierItem(item)

        val actual = requireNotNull(repository.getTierListById(tierListId))

        assertEquals(tierListId, actual.id)
        assertEquals(tierList.title, actual.title)
        assertEquals(tier.label, actual.tiers.single().label)
        assertEquals(item.title, actual.tiers.single().items.single().title)
    }

    @Test
    fun create_tier_list_defaults_to_wrap_display_mode() = runBlocking {
        val id = repository.createTierList("Films", CAPTIONS)

        val actual = requireNotNull(repository.getTierListById(id))

        assertEquals(TierListDisplayMode.WRAP, actual.displayMode)
    }

    @Test
    fun set_tier_list_display_mode_persists_and_is_read_back_by_id_and_by_overview() = runBlocking {
        val id = dao.insertTierList(TierListEntity(title = "Films"))

        repository.setTierListDisplayMode(id, TierListDisplayMode.HORIZONTAL_SCROLL)

        val byId = requireNotNull(repository.getTierListById(id))
        val overview = repository.getAllTierLists().single { it.id == id }
        assertEquals(TierListDisplayMode.HORIZONTAL_SCROLL, byId.displayMode)
        assertEquals(TierListDisplayMode.HORIZONTAL_SCROLL, overview.displayMode)
    }

    @Test
    fun get_all_tier_lists_carries_each_lists_own_display_mode() = runBlocking {
        val filmsId = dao.insertTierList(TierListEntity(title = "Films"))
        val gamesId = dao.insertTierList(TierListEntity(title = "Games"))
        repository.setTierListDisplayMode(filmsId, TierListDisplayMode.FLAT_RANKED)

        val lists = repository.getAllTierLists()

        assertEquals(TierListDisplayMode.FLAT_RANKED, lists.single { it.id == filmsId }.displayMode)
        assertEquals(TierListDisplayMode.WRAP, lists.single { it.id == gamesId }.displayMode)
    }

    @Test
    fun get_all_tier_lists_returns_complete_tiers_and_items() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        repository.addItemToPool(listId, "Interstellar", imageUrl = null)

        val list = repository.getAllTierLists().single { it.id == listId }

        assertEquals(6, list.tiers.size)
        assertEquals(listOf("Interstellar"), list.tiers.single { it.isPool }.items.map { it.title })
    }

    @Test
    fun unrecognized_stored_display_mode_reads_back_as_wrap_by_id_and_in_overview() = runBlocking {
        val id = dao.insertTierList(TierListEntity(title = "Films", displayMode = "SOME_FUTURE_MODE"))

        val byId = requireNotNull(repository.getTierListById(id))
        val overview = repository.getAllTierLists().single { it.id == id }

        assertEquals(TierListDisplayMode.WRAP, byId.displayMode)
        assertEquals(TierListDisplayMode.WRAP, overview.displayMode)
    }

    @Test
    fun move_item_relocates_item_to_target_tier_and_position() = runBlocking {
        val tierListId = dao.insertTierList(TierListEntity(title = "Films"))
        val sourceTierId = dao.insertTier(
            TierEntity(
                tierListId = tierListId,
                position = 1,
                label = "S",
                colorLight = "#B03A32",
                colorDark = "#F1948C",
            ),
        )
        val targetTierId = dao.insertTier(
            TierEntity(
                tierListId = tierListId,
                position = 2,
                label = "A",
                colorLight = "#C06A25",
                colorDark = "#E9A867",
            ),
        )
        val itemId = dao.insertTierItem(
            TierItemEntity(
                tierId = sourceTierId,
                position = 0,
                title = "Interstellar",
                imageUrl = null,
            ),
        )

        repository.moveItem(itemId = itemId, toTierId = targetTierId, toPosition = 0)

        val movedList = requireNotNull(repository.getTierListById(tierListId))
        val sourceTier = movedList.tiers.single { it.id == sourceTierId }
        val targetTier = movedList.tiers.single { it.id == targetTierId }
        assertEquals(emptyList<String>(), sourceTier.items.map { it.title })
        assertEquals(listOf("Interstellar"), targetTier.items.map { it.title })
    }

    @Test
    fun delete_tier_removes_it_and_moves_its_items_to_the_pool() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val before = requireNotNull(repository.getTierListById(listId))
        val sTierId = before.tiers.single { it.label == "S" }.id
        val poolTierId = before.tiers.single { it.isPool }.id
        dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 0, title = "Doomed", imageUrl = null))

        assertTrue(repository.deleteTierToPool(sTierId))
        assertFalse(repository.deleteTierToPool(sTierId))

        val list = requireNotNull(repository.getTierListById(listId))
        assertNull(list.tiers.find { it.id == sTierId })
        assertEquals(listOf("Doomed"), list.tiers.single { it.id == poolTierId }.items.map { it.title })
    }

    // A card an older phone trashed is kept with the board rather than destroyed with its tier.
    @Test
    fun delete_tier_keeps_a_card_trashed_elsewhere_by_moving_it_to_the_pool() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val before = requireNotNull(repository.getTierListById(listId))
        val sTierId = before.tiers.single { it.label == "S" }.id
        val poolTierId = before.tiers.single { it.isPool }.id
        val trashedId = dao.insertTierItem(
            TierItemEntity(tierId = sTierId, position = 0, title = "Rescued", imageUrl = null, deletedAt = 1_000L),
        )

        repository.deleteTierToPool(sTierId)

        assertEquals(listOf(trashedId), dao.getTrashedItemsByTierId(poolTierId).map { it.id })
        assertTrue(repository.getTrashEntries().none { it.title == "Rescued" })
    }

    @Test
    fun a_removed_card_put_back_is_the_same_card_in_the_same_place() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val sTierId = requireNotNull(repository.getTierListById(listId)).tiers.single { it.label == "S" }.id
        dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 0, title = "First", imageUrl = null))
        val movedId = dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 1, title = "Moon", imageUrl = "/moon", source = "GENERATED"))
        dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 2, title = "Last", imageUrl = null))
        val before = requireNotNull(repository.getTierListById(listId)).tiers.single { it.id == sTierId }.items

        val removed = requireNotNull(repository.deleteTierItem(movedId))

        assertNull(dao.getTierItemImageById(movedId))
        assertTrue(repository.getTrashEntries().isEmpty())
        repository.restoreTierItem(removed)
        assertEquals(before, requireNotNull(repository.getTierListById(listId)).tiers.single { it.id == sTierId }.items)
    }

    @Test
    fun delete_tier_keeps_every_active_item_in_its_original_order() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val before = requireNotNull(repository.getTierListById(listId))
        val sTierId = before.tiers.single { it.label == "S" }.id
        val poolTierId = before.tiers.single { it.isPool }.id
        dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 0, title = "First", imageUrl = null))
        dao.insertTierItem(TierItemEntity(tierId = sTierId, position = 1, title = "Second", imageUrl = null))

        repository.deleteTierToPool(sTierId)

        val list = requireNotNull(repository.getTierListById(listId))
        assertEquals(listOf("First", "Second"), list.tiers.single { it.id == poolTierId }.items.map { it.title })
    }

    @Test
    fun delete_tier_on_the_pool_is_a_no_op_and_exactly_one_pool_remains() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val poolTierId = requireNotNull(repository.getTierListById(listId)).tiers.single { it.isPool }.id

        assertFalse(repository.deleteTierToPool(poolTierId))

        val list = requireNotNull(repository.getTierListById(listId))
        assertEquals(1, list.tiers.count { it.isPool })
        assertEquals(poolTierId, list.tiers.single { it.isPool }.id)
    }

    @Test
    fun removingTheLastRankedTierKeepsItsPoolAndCanBeUndone() = runBlocking {
        val id = repository.createTierList("Films", CAPTIONS)
        val rows = requireNotNull(repository.getTierListById(id)).tiers.filterNot { it.isPool }
        rows.drop(1).forEach { assertTrue(repository.deleteTierToPool(it.id)) }
        val last = rows.first()
        val card = dao.insertTierItem(TierItemEntity(tierId = last.id, position = 0, title = "Moon", imageUrl = null))
        assertTrue(repository.deleteTierToPool(last.id))
        val pool = requireNotNull(repository.getTierListById(id)).tiers.single()
        assertTrue(pool.isPool)
        assertEquals(listOf(card), pool.items.map { it.id })
        repository.restoreTier(id, last.label, last.caption, last.colorLight, last.colorDark, 0, listOf(card))
        val restored = requireNotNull(repository.getTierListById(id)).tiers.single { !it.isPool }
        assertEquals(last.label, restored.label)
        assertEquals(listOf(card), restored.items.map { it.id })
    }

    @Test
    fun restore_tier_recreates_its_position_and_returns_its_items_from_the_pool() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val before = requireNotNull(repository.getTierListById(listId))
        val tier = before.tiers.first { it.label == "A" }
        val itemId = dao.insertTierItem(
            TierItemEntity(tierId = tier.id, position = 0, title = "Arrival", imageUrl = null),
        )
        val originalPosition = before.tiers.filterNot { it.isPool }.indexOfFirst { it.id == tier.id }

        repository.deleteTierToPool(tier.id)
        repository.restoreTier(
            tierListId = listId,
            label = tier.label,
            caption = tier.caption,
            colorLight = tier.colorLight,
            colorDark = tier.colorDark,
            position = originalPosition,
            itemIds = listOf(itemId),
        )

        val restored = requireNotNull(repository.getTierListById(listId))
        val restoredTier = restored.tiers.filterNot { it.isPool }[originalPosition]
        assertEquals("A", restoredTier.label)
        assertEquals(listOf("Arrival"), restoredTier.items.map { it.title })
        assertEquals(emptyList<String>(), restored.tiers.single { it.isPool }.items.map { it.title })
    }

    @Test
    fun rename_recolor_and_reorder_tiers_through_the_repository() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)
        val ranked = requireNotNull(repository.getTierListById(listId)).tiers.filterNot { it.isPool }
        val sTierId = ranked.first { it.label == "S" }.id

        repository.renameTier(sTierId, label = "S+", caption = "Legendary")
        repository.updateTierColors(sTierId, colorLight = "#111111", colorDark = "#222222")
        repository.reorderTiers(ranked.map { it.id }.reversed())

        val updated = requireNotNull(repository.getTierListById(listId))
        val sTier = updated.tiers.single { it.id == sTierId }
        assertEquals("S+", sTier.label)
        assertEquals("Legendary", sTier.caption)
        assertEquals("#111111", sTier.colorLight)
        assertEquals("#222222", sTier.colorDark)
        assertEquals(ranked.map { it.id }.reversed(), updated.tiers.filterNot { it.isPool }.map { it.id })
    }

    @Test
    fun bulk_add_items_through_the_repository_prepends_all_of_them_in_order() = runBlocking {
        val listId = repository.createTierList("Films", CAPTIONS)

        repository.addItemToPool(listId, "Existing", null)
        repository.addItemsToPool(
            listId,
            listOf(
                PoolItemDraft(title = "Interstellar", imageUrl = "https://example.com/1.jpg"),
                PoolItemDraft(title = "Arrival", imageUrl = null),
            ),
        )

        val pool = requireNotNull(repository.getTierListById(listId)).tiers.single { it.isPool }
        assertEquals(listOf("Interstellar", "Arrival", "Existing"), pool.items.map { it.title })
    }

    @Test
    fun a_cards_credit_stays_with_it_from_the_search_to_a_copy_of_its_board() = runBlocking {
        val listId = repository.createTierList("Animals", CAPTIONS)

        repository.addItemsToPool(
            listId,
            listOf(
                PoolItemDraft(title = "Red fox", imageUrl = "https://example.com/fox.jpg", credit = "© Jane Doe, CC BY"),
                PoolItemDraft(title = "Badger", imageUrl = null),
            ),
        )
        val pool = requireNotNull(repository.getTierListById(listId)).tiers.single { it.isPool }
        val copyId = repository.createFromTemplate(title = "Animals", authorName = "", tiers = emptyList(), items = pool.items, takenFrom = null)

        val copied = requireNotNull(repository.getTierListById(copyId)).tiers.single { it.isPool }
        assertEquals(listOf("© Jane Doe, CC BY", null), pool.items.map { it.credit })
        assertEquals(listOf("© Jane Doe, CC BY", null), copied.items.map { it.credit })
    }

    @Test
    fun a_cards_attribution_stays_with_it_to_a_copy_decides_tmdb_and_goes_with_its_picture() = runBlocking {
        val listId = repository.createTierList("Mixed", CAPTIONS)
        val commons = PictureAttribution("wikimedia", "Jane Doe", "CC BY-SA 4.0", link = "https://commons.wikimedia.org/wiki/File:Fox.jpg")
        val film = PictureAttribution("tmdb", link = "https://www.themoviedb.org/movie/348")

        repository.addItemsToPool(
            listId,
            listOf(
                PoolItemDraft(title = "Red fox", imageUrl = "https://upload.wikimedia.org/fox.jpg", credit = "© Jane Doe", attribution = commons),
                PoolItemDraft(title = "Alien", imageUrl = "https://firebasestorage.googleapis.com/alien.jpg", attribution = film),
                PoolItemDraft(title = "Old poster", imageUrl = "https://image.tmdb.org/t/p/w500/a.jpg"),
                PoolItemDraft(title = "Old photo", imageUrl = "https://example.com/b.jpg"),
            ),
        )
        val pool = requireNotNull(repository.getTierListById(listId)).tiers.single { it.isPool }
        val copyId = repository.createFromTemplate(title = "Mixed", authorName = "", tiers = emptyList(), items = pool.items, takenFrom = null)
        val copied = requireNotNull(repository.getTierListById(copyId)).tiers.single { it.isPool }

        assertEquals(listOf(commons, film, null, null), pool.items.map { it.attribution })
        assertEquals(listOf(commons, film, null, null), copied.items.map { it.attribution })
        val sources = listOf(TierItemSource.MANUAL, TierItemSource.TMDB, TierItemSource.TMDB, TierItemSource.MANUAL)
        assertEquals(sources, pool.items.map { it.source })
        assertEquals(sources, copied.items.map { it.source })

        repository.attachImageToItem(pool.items.first().id, "content://media/own.jpg")
        val own = requireNotNull(repository.getTierListById(listId)).tiers.single { it.isPool }.items.first()
        assertNull(own.attribution)
        assertNull(own.credit)
    }

    @Test
    fun the_board_published_as_an_id_is_found_without_the_others_and_never_from_the_trash() = runBlocking {
        val films = repository.createTierList("Films", CAPTIONS)
        val games = repository.createTierList("Games", CAPTIONS)
        val trashed = repository.createTierList("Old films", CAPTIONS)
        repository.createTierList("Private", CAPTIONS)
        repository.setPublished(films, "pub-films", null)
        repository.setPublished(games, "pub-games", "stale")
        repository.setPublished(trashed, "pub-old", null)
        repository.deleteTierLists(listOf(trashed))

        assertEquals(films, repository.boardPublishedAs("pub-films")?.id)
        assertNull(repository.boardPublishedAs("pub-old"))
        assertNull(repository.boardPublishedAs("pub-nobody"))
        val standing = repository.publishedStanding()
        assertEquals(setOf("pub-films", "pub-games"), standing.canUpdate)
        assertEquals(setOf("pub-games"), standing.knownBehind)
        assertTrue(repository.isKnownBehind(requireNotNull(repository.getTierListById(games))))
        assertFalse(repository.isKnownBehind(requireNotNull(repository.getTierListById(films))))
    }

    @Test
    fun summaries_say_what_the_whole_boards_say_without_reading_their_cards() = runBlocking {
        val films = repository.createTierList("Films", CAPTIONS)
        val filmsTiers = dao.getAllTiersByTierListId(films)
        val best = filmsTiers.first { !it.isPool }.id
        repeat(8) { index ->
            dao.insertTierItem(TierItemEntity(tierId = best, position = index, title = "Film $index", imageUrl = "https://example.com/$index.jpg"))
        }
        dao.insertTierItem(TierItemEntity(tierId = best, position = 8, title = "No picture", imageUrl = null))
        dao.insertTierItem(TierItemEntity(tierId = best, position = 9, title = "Gone", imageUrl = "https://example.com/gone.jpg", deletedAt = 1L))
        repository.addItemToPool(films, "Pooled", imageUrl = "https://example.com/pool.jpg")
        val collage = repository.createTierList("Collage", CAPTIONS)
        repository.addItemToPool(collage, "Card", imageUrl = "https://example.com/card.jpg")
        repository.setCover(collage, listOf("https://example.com/a.jpg", "https://example.com/b.jpg"))
        repository.setFavouritedAt(collage, 7L)
        val trashed = repository.createTierList("Trashed", CAPTIONS)
        repository.deleteTierLists(listOf(trashed))
        dao.insertTierList(TierListEntity(title = "Someone else's", ownerUid = "someone-else"))

        val summaries = repository.getTierListSummaries()

        assertEquals(repository.getAllTierLists().map { it.summary() }, summaries)
        assertEquals(listOf("Films", "Collage"), summaries.map { it.title })
        val filmsSummary = summaries.first { it.id == films }
        assertEquals(9, filmsSummary.rankedCount)
        assertEquals(1, filmsSummary.poolCount)
        assertEquals((0 until 6).map { "https://example.com/$it.jpg" }, filmsSummary.previewImages)
        assertEquals(emptyList<String>(), summaries.first { it.id == collage }.previewImages)
    }
}
