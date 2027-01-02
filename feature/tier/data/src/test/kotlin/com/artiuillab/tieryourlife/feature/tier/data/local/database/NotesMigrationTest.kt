package com.artiuillab.tieryourlife.feature.tier.data.local.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomCardNotes
import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomTierRepository
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** A library of the build before, opened by this one: Room itself checks the schema, and every list is still there. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 35])
class NotesMigrationTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun libraryOfVersion25() {
        val schema = Json.parseToJsonElement(File("schemas/${TierDatabase::class.java.name}/25.json").readText())
            .jsonObject.getValue("database").jsonObject
        val path = context.getDatabasePath(NAME).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            fun JsonObject.sql(key: String, name: String) = getValue(key).jsonPrimitive.content.replace("\${TABLE_NAME}", name).replace("\${VIEW_NAME}", name)
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { table ->
                val name = table.getValue("tableName").jsonPrimitive.content
                db.execSQL(table.sql("createSql", name))
                table["indices"]?.jsonArray.orEmpty().forEach { db.execSQL(it.jsonObject.sql("createSql", name)) }
            }
            schema["views"]?.jsonArray.orEmpty().map { it.jsonObject }.forEach { view ->
                db.execSQL(view.sql("createSql", view.getValue("viewName").jsonPrimitive.content))
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO tier_lists (id, title, uid, publishedId, publishedFingerprint) VALUES (1, 'Films', 'board-1', 'pub-1', 'v1'), (2, 'Games', 'board-2', NULL, NULL)")
            db.execSQL("UPDATE tier_lists SET deletedAt = 5 WHERE id = 2")
            db.execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, uid) VALUES " +
                    "(1, 1, 0, 'S', '#111111', '#EEEEEE', 0, 't-1'), (2, 1, 1, 'Unranked', '#111111', '#EEEEEE', 1, 't-2'), (3, 2, 0, 'S', '#111111', '#EEEEEE', 0, 't-3')",
            )
            db.execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, uid, focusX, focusY, focusZoom) VALUES " +
                    "(1, 1, 0, 'Dune', 'https://i/dune.jpg', 'TMDB', 'card-1', 0.5, 0.2, 1.5), (2, 2, 0, 'Alien', NULL, 'MANUAL', 'card-2', NULL, NULL, NULL), " +
                    "(3, 3, 0, 'Doom', NULL, 'MANUAL', 'card-3', NULL, NULL, NULL)",
            )
            db.version = 25
        }
    }

    @Test
    fun everyListAndCard_isStillThere_andCanBeWrittenAbout() = runBlocking {
        libraryOfVersion25()
        val database = Room.databaseBuilder(context, TierDatabase::class.java, NAME).addMigrations(MIGRATION_25_26).build()
        try {
            val lists = RoomTierRepository(database.tierDao(), TierImageStore(directory = context.cacheDir, openSource = { null })) { 9 }

            val films = lists.getTierListById(1)!!
            assertEquals("pub-1", films.publishedId)
            assertEquals(mapOf("S" to listOf("Dune"), "Unranked" to listOf("Alien")), films.tiers.associate { tier -> tier.label to tier.items.map { it.title } })
            val dune = films.tiers.first().items.single()
            assertEquals("https://i/dune.jpg", dune.imageUrl)
            assertEquals(1.5f, dune.focus!!.zoom)
            assertNull(dune.note)
            assertEquals(listOf("Games" to 1), lists.getTrashEntries().map { it.title to (it as com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry.DeletedList).itemCount })

            RoomCardNotes(database.cardNoteDao(), { null }, { 7 }).keep(dune.id, "Loved it", seen = "")
            assertEquals("Loved it", lists.getTierListById(1)!!.tiers.first().items.single().note?.text)
        } finally {
            database.close()
            context.deleteDatabase(NAME)
        }
    }

    private companion object {
        const val NAME = "library-25.db"
    }
}
