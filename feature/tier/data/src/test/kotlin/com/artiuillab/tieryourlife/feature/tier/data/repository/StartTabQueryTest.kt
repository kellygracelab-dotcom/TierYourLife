package com.artiuillab.tieryourlife.feature.tier.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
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
import java.util.Collections

/** Codex AD28: the start tab asks one question of the database, and gets the answer the list of boards would give. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class StartTabQueryTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var database: TierDatabase
    private var owner: String? = "alice"
    private val selects: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private lateinit var repository: RoomTierRepository

    @Before fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.databaseBuilder(context, TierDatabase::class.java, File(folder.root, "start.db").absolutePath)
            .setQueryCallback({ sql, _ -> if (isBoardRead(sql)) selects += sql }, Runnable::run)
            .build()
        repository = RoomTierRepository(database.tierDao(), TierImageStore(folder.newFolder(), openSource = { null }), { owner }) { 1000 }
    }

    @After fun close() = database.close()

    private fun isBoardRead(sql: String) = sql.trimStart().startsWith("SELECT", ignoreCase = true) && "room_table_modification_log" !in sql

    private suspend fun agrees(expected: Boolean) {
        assertEquals(expected, repository.getTierListSummaries().isNotEmpty())
        assertEquals(expected, repository.hasTierLists())
    }

    @Test fun startTabCheckDoesNotLoadEveryPreview() = runBlocking {
        agrees(false)

        val draft = repository.createDraft("Untitled", emptyList())
        agrees(false)
        repository.discardDraft(draft)

        val trashed = repository.createTierList("Old", emptyList())
        repository.deleteTierLists(listOf(trashed))
        agrees(false)

        owner = "bob"
        repository.createTierList("Bob's", emptyList())
        owner = "alice"
        agrees(false)

        repeat(200) { repository.createTierList("Board $it", emptyList()) }
        agrees(true)

        selects.clear()
        assertTrue(repository.hasTierLists())
        val forTheTab = selects.size
        selects.clear()
        repository.getTierListSummaries()
        val forTheTiles = selects.size

        assertEquals(1, forTheTab)
        assertFalse("the tiles took $forTheTiles reads", forTheTiles <= forTheTab)
    }
}
