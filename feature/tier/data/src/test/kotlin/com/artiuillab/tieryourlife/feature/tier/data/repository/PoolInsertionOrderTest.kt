package com.artiuillab.tieryourlife.feature.tier.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.manualPoolItems
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PoolInsertionOrderTest {
    @get:Rule val images = TemporaryFolder()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "pool-${UUID.randomUUID()}.db"
    private lateinit var database: TierDatabase

    private fun open(source: (String) -> InputStream? = { null }): RoomTierRepository {
        database = Room.databaseBuilder(context, TierDatabase::class.java, name).build()
        return RoomTierRepository(database.tierDao(), TierImageStore(images.root, source), { null }) { 1000L }
    }

    @After fun close() {
        database.close()
        context.deleteDatabase(name)
    }

    @Test fun batchesAndSingleCardsStayAtTheFrontAfterReopeningAndManualMovesKeepTheirDestination() = runBlocking {
        val repository = open()
        val board = repository.createTierList("Places", emptyList())
        repository.addItemsToPool(board, listOf(PoolItemDraft("A", null), PoolItemDraft("B", null)))
        val added = repository.addItemsToPool(board, listOf(PoolItemDraft("X", null), PoolItemDraft("Y", null)))
        val last = repository.addItemToPool(board, "Z", null)
        database.close()

        val reopened = open()
        val tiers = requireNotNull(reopened.getTierListById(board)).tiers
        val pool = tiers.single { it.isPool }
        assertEquals(listOf("Z", "X", "Y", "A", "B"), pool.items.map { it.title })
        assertEquals(listOf(last) + added, pool.items.take(3).map { it.id })
        reopened.moveItem(last, tiers.first { !it.isPool }.id, 0)
        reopened.moveItem(last, pool.id, 2)
        assertEquals(listOf("X", "Y", "Z", "A", "B"), database.tierDao().getAllTierItemsByTierId(pool.id).map { it.title })
    }

    @Test fun concurrentGalleryAndSearchAddsEachStayTogetherInSelectionOrder() = runBlocking {
        val repository = open { it.byteInputStream() }
        val board = repository.createTierList("Mixed", emptyList())
        val old = repository.addItemToPool(board, "A", null)
        val gallery = async(Dispatchers.IO) { repository.addItemsToPool(board, manualPoolItems("", listOf("photo:Y", "photo:X"))) }
        val search = async(Dispatchers.IO) { repository.addItemsToPool(board, listOf(PoolItemDraft("Q", null), PoolItemDraft("P", null))) }
        val photos = gallery.await()
        val hits = search.await()
        val cards = requireNotNull(repository.getTierListById(board)).tiers.single { it.isPool }.items
        val ids = cards.map { it.id }
        assertTrue(ids == photos + hits + old || ids == hits + photos + old)
        assertEquals(listOf("photo:Y", "photo:X"), cards.filter { it.id in photos }.map { File(requireNotNull(it.imageUrl)).readText() })
        assertEquals(listOf("Q", "P"), cards.filter { it.id in hits }.map { it.title })
    }

    @Test fun competingAddDuringGalleryCopyKeepsOnlyTheFittingPrefixAndItsFile() = runBlocking {
        val copying = CompletableDeferred<Unit>()
        val resume = CountDownLatch(1)
        val repository = open { uri ->
            if (uri == "gallery:first") {
                copying.complete(Unit)
                check(resume.await(10, TimeUnit.SECONDS))
            }
            uri.byteInputStream()
        }
        val board = repository.createTierList("Nearly full", emptyList())
        repository.addItemsToPool(board, List(TierList.MAX_CARDS - 2) { PoolItemDraft("Old $it", null) })
        val gallery = async(Dispatchers.IO) {
            runCatching { repository.addItemsToPool(board, manualPoolItems("", listOf("gallery:first", "gallery:second"))) }.exceptionOrNull()
        }
        try {
            withTimeout(10_000L) { copying.await() }
            repository.addItemToPool(board, "Concurrent", null)
        } finally {
            resume.countDown()
        }
        val full = gallery.await() as BoardFull
        val pool = requireNotNull(repository.getTierListById(board)).tiers.single { it.isPool }.items
        assertEquals(1, full.added)
        assertEquals(pool.first().id, full.firstAddedId)
        assertEquals(listOf("", "Concurrent", "Old 0"), pool.take(3).map { it.title })
        assertEquals(TierList.MAX_CARDS, pool.size)
        val kept = File(requireNotNull(pool.first().imageUrl))
        assertEquals("gallery:first", kept.readText())
        assertEquals(listOf(kept), images.root.listFiles()!!.toList())
    }

    @Test fun unreadableGallerySelectionLeavesThePreviousOrderAndNoUnownedCopy() = runBlocking {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("gallery read failed")
        }
        val repository = open { uri -> if (uri == "missing") broken else uri.byteInputStream() }
        val board = repository.createTierList("Gallery", emptyList())
        repository.addItemToPool(board, "Old", null)
        val failure = runCatching { repository.addItemsToPool(board, manualPoolItems("", listOf("valid", "missing"))) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertTrue(images.root.listFiles()!!.isEmpty())
        assertEquals(listOf("Old"), requireNotNull(repository.getTierListById(board)).tiers.single { it.isPool }.items.map { it.title })
    }
}
