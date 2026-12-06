package com.artiuillab.tieryourlife.feature.tier.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Codex AD19: no way of adding takes a board past the cards the account keeps; a board from before keeps all of its own. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BoardCardCeilingTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var database: TierDatabase
    private lateinit var repository: RoomTierRepository

    @Before fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, TierDatabase::class.java).build()
        repository = RoomTierRepository(database.tierDao(), TierImageStore(folder.newFolder(), openSource = { null }), { null }) { 1000 }
    }

    @After fun close() = database.close()

    private fun drafts(count: Int, name: String = "Card") = List(count) { PoolItemDraft("$name $it", imageUrl = null) }

    private suspend fun boardWith(cards: Int): Long {
        val board = repository.createTierList("Every film", emptyList())
        repository.addItemsToPool(board, drafts(cards))
        return board
    }

    private suspend fun cardsOn(board: Long) = repository.getTierListById(board)!!.tiers.sumOf { it.items.size }

    @Test fun twoOntoNineteenNinetyNine_takesOne_andSaysSo() = runBlocking {
        val board = boardWith(TierList.MAX_CARDS - 1)

        val full = runCatching { repository.addItemsToPool(board, drafts(2, "New")) }.exceptionOrNull()

        assertEquals(1, (full as BoardFull).added)
        assertEquals(TierList.MAX_CARDS, cardsOn(board))
        val pool = repository.getTierListById(board)!!.tiers.single { it.isPool }.items
        assertEquals(listOf("New 0", "Card 0", "Card 1"), pool.take(3).map { it.title })
        assertEquals(pool.first().id, full.firstAddedId)
    }

    @Test fun oneOntoAFullBoard_takesNone_byEitherWay() = runBlocking {
        val board = boardWith(TierList.MAX_CARDS)

        val many = runCatching { repository.addItemsToPool(board, drafts(1, "New")) }.exceptionOrNull()
        val one = runCatching { repository.addItemToPool(board, "New", imageUrl = null) }.exceptionOrNull()

        assertEquals(0, (many as BoardFull).added)
        assertEquals(0, (one as BoardFull).added)
        assertEquals(TierList.MAX_CARDS, cardsOn(board))
    }

    @Test fun aLargerBoardFromBefore_keepsAllItsCards_andTakesNoMore() = runBlocking {
        val board = boardWith(TierList.MAX_CARDS)
        val pool = database.tierDao().getAllTiersByTierListId(board).single { it.isPool }
        database.tierDao().insertTierItem(TierItemEntity(tierId = pool.id, position = TierList.MAX_CARDS, title = "From before", imageUrl = null))

        val one = runCatching { repository.addItemToPool(board, "New", imageUrl = null) }.exceptionOrNull()

        assertEquals(0, (one as BoardFull).added)
        assertEquals(TierList.MAX_CARDS + 1, cardsOn(board))
    }

    @Test fun cardsInTheTrash_leaveRoom() = runBlocking {
        val board = boardWith(TierList.MAX_CARDS)
        val pool = database.tierDao().getAllTiersByTierListId(board).single { it.isPool }
        val last = database.tierDao().getAllTierItemsByTierId(pool.id).maxBy { it.position }
        database.tierDao().removeTierItem(last)

        repository.addItemToPool(board, "New", imageUrl = null)

        assertEquals(TierList.MAX_CARDS, cardsOn(board))
    }
}
