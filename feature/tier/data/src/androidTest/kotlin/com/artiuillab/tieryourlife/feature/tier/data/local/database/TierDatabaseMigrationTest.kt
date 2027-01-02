package com.artiuillab.tieryourlife.feature.tier.data.local.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TierDatabaseMigrationTest {

    @Test
    fun migration18To19KeepsOwnersProgressAndDuplicateCardsWithoutInventingAChoice() {
        helper.createDatabase(TEST_DB, 18).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid, takenFrom, rankingOf, play) VALUES (1, 'Films', 'board-1', 'alice', 'original', 'original', '{game}')")
            execSQL("INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, uid) VALUES (1, 1, 0, 'S', '#111111', '#EEEEEE', 0, 'tier-1')")
            execSQL("INSERT INTO tier_items (id, tierId, position, title, imageUrl, uid) VALUES (1, 1, 0, 'Duplicate', NULL, 'card-1')")
            execSQL("INSERT INTO tier_items (id, tierId, position, title, imageUrl, uid) VALUES (2, 1, 1, 'Duplicate', NULL, 'card-2')")
            execSQL("INSERT INTO board_sync (account, listUid, revision, fingerprint, syncedAt, remoteFingerprint) VALUES ('alice', 'board-1', 4, 'local', 123, 'game-v1:remote')")
            close()
        }
        val migrated = helper.runMigrationsAndValidate(TEST_DB, 19, true, MIGRATION_18_19)
        migrated.query("SELECT ownerUid, takenFrom, rankingOf, play, originVersion, rankingChoice FROM active_tier_lists").use {
            check(it.moveToFirst())
            assertEquals("alice", it.getString(0))
            assertEquals("original", it.getString(1))
            assertEquals("original", it.getString(2))
            assertEquals("{game}", it.getString(3))
            assertTrue(it.isNull(4))
            assertTrue(it.isNull(5))
        }
        migrated.query("SELECT uid, position, sourceIndex FROM tier_items ORDER BY position").use {
            assertEquals(2, it.count)
            check(it.moveToFirst())
            assertEquals("card-1", it.getString(0))
            assertTrue(it.isNull(2))
            check(it.moveToNext())
            assertEquals("card-2", it.getString(0))
            assertEquals(1, it.getInt(1))
            assertTrue(it.isNull(2))
        }
        migrated.query("SELECT remoteFingerprint FROM board_sync").use {
            check(it.moveToFirst())
            assertEquals("game-v1:remote", it.getString(0))
        }
    }

    // No cover had a part chosen before: every board keeps its cover and shows it from the centre.
    // Cards gained a focus like covers: every card comes through as it was, its picture at its default.
    @Test
    fun migration21To22_keepsEveryCard_withoutAFocus() {
        helper.createDatabase(TEST_DB, 21).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid) VALUES (1, 'Animals', 'board-1', 'alice')")
            execSQL("INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, uid) VALUES (1, 1, 0, 'S', '#111111', '#EEEEEE', 0, 'tier-1')")
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, uid) " +
                    "VALUES (1, 1, 0, 'Red fox', 'https://i/fox.jpg', 'MANUAL', 'card-1')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 22, true, MIGRATION_21_22)

        migrated.query("SELECT title, imageUrl, focusX, focusY, focusZoom FROM tier_items").use {
            check(it.moveToFirst())
            assertEquals("Red fox", it.getString(0))
            assertEquals("https://i/fox.jpg", it.getString(1))
            assertTrue("no focus", it.isNull(2) && it.isNull(3) && it.isNull(4))
        }
    }

    @Test
    fun migration22To23_keepsEveryBoard_noneADraft() {
        helper.createDatabase(TEST_DB, 22).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid) VALUES (1, 'Untitled', 'board-1', 'alice')")
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 23, true, MIGRATION_22_23)

        migrated.query("SELECT title, draft FROM tier_lists").use {
            check(it.moveToFirst())
            assertEquals("Untitled", it.getString(0))
            assertEquals(0, it.getInt(1))
        }
    }

    @Test
    fun migration25To26_keepsEveryCard_withNoWordsYet() {
        helper.createDatabase(TEST_DB, 25).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid) VALUES (1, 'Films', 'board-1', 'alice')")
            execSQL("INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, uid) VALUES (1, 1, 0, 'S', '#111111', '#EEEEEE', 0, 'tier-1')")
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, uid, focusX, focusY, focusZoom) " +
                    "VALUES (1, 1, 0, 'Dune', 'https://i/dune.jpg', 'TMDB', 'card-1', 0.5, 0.2, 1.5)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 26, true, MIGRATION_25_26)

        // Through the view, which has to show the new columns too.
        migrated.query("SELECT title, imageUrl, uid, focusZoom, note, noteCreatedAt, noteChangedAt, catalogueId FROM active_tier_items").use {
            assertEquals(1, it.count)
            check(it.moveToFirst())
            assertEquals("Dune", it.getString(0))
            assertEquals("https://i/dune.jpg", it.getString(1))
            assertEquals("card-1", it.getString(2))
            assertEquals(1.5, it.getDouble(3), 0.0)
            assertTrue((4..7).all(it::isNull))
        }
    }

    // Codex AD07: no board knows its list's revision yet; its published id and fingerprint stay.
    @Test
    fun migration24To25_keepsEveryPublishedList_withNoRevisionYet() {
        helper.createDatabase(TEST_DB, 24).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid, publishedId, publishedFingerprint) VALUES (1, 'Films', 'board-1', 'alice', 'pub-1', 'v1')")
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 25, true, MIGRATION_24_25)

        migrated.query("SELECT publishedId, publishedFingerprint, publishedRevision FROM tier_lists").use {
            check(it.moveToFirst())
            assertEquals("pub-1", it.getString(0))
            assertEquals("v1", it.getString(1))
            assertTrue(it.isNull(2))
        }
    }

    // A star from before keeps its place and goes up once: no change of it was timed yet, here or as heard.
    @Test
    fun migration23To24_keepsEveryStar_untimed() {
        helper.createDatabase(TEST_DB, 23).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid, favouritedAt) VALUES (1, 'Films', 'board-1', 'alice', 1793146000000)")
            execSQL("INSERT INTO board_sync (account, listUid, revision, fingerprint, syncedAt) VALUES ('alice', 'board-1', 4, 'local', 123)")
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 24, true, MIGRATION_23_24)

        migrated.query("SELECT favouritedAt, favouriteChangedAt FROM tier_lists").use {
            check(it.moveToFirst())
            assertEquals(1_793_146_000_000, it.getLong(0))
            assertTrue(it.isNull(1))
        }
        migrated.query("SELECT revision, favouriteChangedAt FROM board_sync").use {
            check(it.moveToFirst())
            assertEquals(4, it.getInt(0))
            assertTrue(it.isNull(1))
        }
    }

    @Test
    fun migration20To21_keepsEveryCover_centred() {
        helper.createDatabase(TEST_DB, 20).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid, coverImageUrl) VALUES (1, 'Animals', 'board-1', 'alice', 'https://i/fox.jpg')")
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 21, true, MIGRATION_20_21)

        migrated.query("SELECT title, coverImageUrl, coverFocusX, coverFocusY, coverFocusZoom FROM tier_lists").use {
            check(it.moveToFirst())
            assertEquals("Animals", it.getString(0))
            assertEquals("https://i/fox.jpg", it.getString(1))
            assertTrue("no focus", it.isNull(2) && it.isNull(3) && it.isNull(4))
        }
    }

    // Nothing said where a picture came from before: every card comes through as it was, without an attribution.
    @Test
    fun migration19To20_keepsEveryCard_withoutAnAttribution() {
        helper.createDatabase(TEST_DB, 19).apply {
            execSQL("INSERT INTO tier_lists (id, title, uid, ownerUid) VALUES (1, 'Animals', 'board-1', 'alice')")
            execSQL("INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, uid) VALUES (1, 1, 0, 'S', '#111111', '#EEEEEE', 0, 'tier-1')")
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, uid, credit, sourceIndex) " +
                    "VALUES (1, 1, 0, 'Red fox', 'https://upload.wikimedia.org/fox.jpg', 'TMDB', 'card-1', '© Jane Doe', 3)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 20, true, MIGRATION_19_20)

        migrated.query("SELECT title, imageUrl, source, uid, credit, sourceIndex, attribution FROM tier_items").use {
            check(it.moveToFirst())
            assertEquals("Red fox", it.getString(0))
            assertEquals("https://upload.wikimedia.org/fox.jpg", it.getString(1))
            assertEquals("TMDB", it.getString(2))
            assertEquals("card-1", it.getString(3))
            assertEquals("© Jane Doe", it.getString(4))
            assertEquals(3, it.getInt(5))
            assertTrue("no attribution", it.isNull(6))
        }
    }

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        TierDatabase::class.java,
    )

    @Test
    fun migrate_1_to_2_backfills_source_from_image_url_and_keeps_existing_data() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode) " +
                    "VALUES (1, 'Films', NULL, 'WRAP')",
            )
            execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, caption) " +
                    "VALUES (1, 1, 0, 'S', '#B03A32', '#F1948C', 0, NULL)",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, deletedAt) " +
                    "VALUES (1, 1, 0, 'Interstellar', 'https://image.tmdb.org/t/p/w500/poster.jpg', NULL)",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, deletedAt) " +
                    "VALUES (2, 1, 1, 'Hand-picked poster', '/data/user/0/app/files/tier_images/local.jpg', NULL)",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, deletedAt) " +
                    "VALUES (3, 1, 2, 'No poster yet', NULL, NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2)

        val itemsCursor = migratedDb.query(
            "SELECT id, title, imageUrl, source FROM tier_items ORDER BY id",
        )
        val items = itemsCursor.use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor else null }.map {
                MigratedItem(
                    id = it.getLong(0),
                    title = it.getString(1),
                    imageUrl = if (it.isNull(2)) null else it.getString(2),
                    source = it.getString(3),
                )
            }.toList()
        }

        assertEquals(3, items.size)
        assertEquals(
            MigratedItem(1, "Interstellar", "https://image.tmdb.org/t/p/w500/poster.jpg", "TMDB"),
            items[0],
        )
        assertEquals(
            MigratedItem(2, "Hand-picked poster", "/data/user/0/app/files/tier_images/local.jpg", "MANUAL"),
            items[1],
        )
        assertEquals(MigratedItem(3, "No poster yet", null, "MANUAL"), items[2])

        val tierListCursor = migratedDb.query("SELECT title FROM tier_lists WHERE id = 1")
        val tierListTitle = tierListCursor.use { cursor ->
            check(cursor.moveToFirst())
            cursor.getString(0)
        }
        assertEquals("Films", tierListTitle)

        val tierCursor = migratedDb.query("SELECT label FROM tiers WHERE id = 1")
        val tierLabel = tierCursor.use { cursor ->
            check(cursor.moveToFirst())
            cursor.getString(0)
        }
        assertEquals("S", tierLabel)
    }

    // A list that predates categories keeps its rows and has no category until
    // its owner picks one, which is what blocks publishing.
    @Test
    fun migrate_3_to_4_adds_category_and_cover_without_touching_existing_lists() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', 'published-1', 'Olena M.')",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 4, true, MIGRATION_3_4)

        val cursor = migratedDb.query(
            "SELECT title, publishedId, authorName, category, coverImageUrl FROM tier_lists WHERE id = 1",
        )
        cursor.use {
            check(it.moveToFirst())
            assertEquals("Films", it.getString(0))
            assertEquals("published-1", it.getString(1))
            assertEquals("Olena M.", it.getString(2))
            assertEquals(true, it.isNull(3))
            assertEquals(true, it.isNull(4))
        }
    }

    @Test
    fun migrate_4_to_5_gives_every_row_its_own_stable_id_and_keeps_the_data() {
        helper.createDatabase(TEST_DB, 4).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl) VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL)",
            )
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl) VALUES (2, 'Games', NULL, 'WRAP', NULL, NULL, NULL, NULL)",
            )
            execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, caption) " +
                    "VALUES (1, 1, 0, 'S', '#B03A32', '#F1948C', 0, NULL)",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, deletedAt) " +
                    "VALUES (1, 1, 0, 'Arrival', NULL, 'MANUAL', NULL)",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, deletedAt) " +
                    "VALUES (2, 1, 1, 'Moonlight', NULL, 'MANUAL', NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 5, true, MIGRATION_4_5)

        // The titles are still there: this only adds a name, it moves nothing.
        migratedDb.query("SELECT title FROM tier_lists ORDER BY id").use {
            check(it.moveToFirst())
            assertEquals("Films", it.getString(0))
            check(it.moveToNext())
            assertEquals("Games", it.getString(0))
        }

        listOf("tier_lists" to 2, "tiers" to 1, "tier_items" to 2).forEach { (table, rows) ->
            val ids = migratedDb.query("SELECT uid FROM $table").use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor else null }
                    .map { it.getString(0) }
                    .toList()
            }
            assertEquals("$table should have kept its rows", rows, ids.size)
            assertTrue("$table left a row without an id", ids.none { it.isEmpty() })
            assertEquals("$table handed out the same id twice", ids.size, ids.distinct().size)
        }
    }

    @Test
    fun migrate_5_to_6_makes_room_for_the_account_copy_without_moving_anything() {
        helper.createDatabase(TEST_DB, 5).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl, uid) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL, 'board-1')",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 6, true, MIGRATION_5_6)

        migratedDb.query("SELECT title, uid, arrivedFrom FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("Films", it.getString(0))
            assertEquals("board-1", it.getString(1))
            // Nothing arrived from anywhere: this board has only ever been here.
            assertEquals(true, it.isNull(2))
        }

        // The table has to be empty rather than absent. A phone that has never
        // synced must read as "never sent", not as "thrown away".
        migratedDb.query("SELECT COUNT(*) FROM board_sync").use {
            check(it.moveToFirst())
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migrate_6_to_7_remembers_nothing_and_loses_nothing() {
        helper.createDatabase(TEST_DB, 6).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl, uid, arrivedFrom) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL, 'board-1', NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 7, true, MIGRATION_6_7)

        migratedDb.query("SELECT title FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("Films", it.getString(0))
        }

        // Empty, not absent. A phone that has never sent a picture must read
        // as "none sent yet" rather than as a broken database.
        migratedDb.query("SELECT COUNT(*) FROM picture_sync").use {
            check(it.moveToFirst())
            assertEquals(0, it.getInt(0))
        }
    }

    // The point of doing this in SQL: there are dozens of places that edit a
    // board, and the database cannot forget any of them.
    @Test
    fun migrate_7_to_8_stamps_a_board_whenever_anything_in_it_changes() {
        helper.createDatabase(TEST_DB, 7).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl, uid, arrivedFrom) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL, 'board-1', NULL)",
            )
            execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, " +
                    "caption, uid) VALUES (1, 1, 0, 'S', '#B03A32', '#F1948C', 0, NULL, 'tier-1')",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 8, true, MIGRATION_7_8)

        // Every board that already existed is stamped, so nothing reads as
        // never having been touched.
        val backfilled = migratedDb.query("SELECT editedAt FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            it.getLong(0)
        }
        assertTrue("a board that predates the column should still have an age", backfilled > 0)

        migratedDb.execSQL("UPDATE tier_lists SET editedAt = 1 WHERE id = 1")
        migratedDb.execSQL(
            "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, deletedAt, uid) " +
                "VALUES (1, 1, 0, 'Arrival', NULL, 'MANUAL', NULL, 'item-1')",
        )
        assertTrue("adding a card should age the board", editedAt(migratedDb) > 1)

        migratedDb.execSQL("UPDATE tier_lists SET editedAt = 1 WHERE id = 1")
        migratedDb.execSQL("UPDATE tier_items SET position = 3 WHERE id = 1")
        assertTrue("moving a card should age the board", editedAt(migratedDb) > 1)

        migratedDb.execSQL("UPDATE tier_lists SET editedAt = 1 WHERE id = 1")
        migratedDb.execSQL("DELETE FROM tier_items WHERE id = 1")
        assertTrue("removing a card should age the board", editedAt(migratedDb) > 1)

        migratedDb.execSQL("UPDATE tier_lists SET editedAt = 1 WHERE id = 1")
        migratedDb.execSQL("UPDATE tier_lists SET title = 'Shows' WHERE id = 1")
        assertTrue("renaming the board should age it", editedAt(migratedDb) > 1)
    }

    /** Null for a board published before this column existed: claiming its copy is behind would send somebody to republish a right list. */
    @Test
    fun migration8To9_leavesAnAlreadyPublishedBoardSayingNothingAboutWhatWasSent() {
        helper.createDatabase(TEST_DB, 8).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, authorName, " +
                    "category, coverImageUrl, uid, arrivedFrom, editedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', 'published-1', NULL, NULL, NULL, 'board-1', NULL, 1)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 9, true, MIGRATION_8_9)

        migratedDb.query("SELECT publishedId, publishedFingerprint FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("published-1", it.getString(0))
            assertTrue("nothing is known about what was sent", it.isNull(1))
        }
    }

    // Every board that already exists is one nobody has starred, which is what
    // the absence of the column meant all along.
    @Test
    fun migration9To10_leavesEveryExistingBoardUnstarred() {
        helper.createDatabase(TEST_DB, 9).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, " +
                    "publishedFingerprint, authorName, category, coverImageUrl, uid, arrivedFrom, editedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL, NULL, 'board-1', NULL, 1)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 10, true, MIGRATION_9_10)

        migratedDb.query("SELECT title, favouritedAt FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("Films", it.getString(0))
            assertTrue("a board nobody starred", it.isNull(1))
        }
    }

    // A cover chosen before there were collages is the same cover afterwards, with no collage beside it.
    @Test
    fun migration10To11_leavesEveryExistingCoverAsItWas() {
        helper.createDatabase(TEST_DB, 10).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                    "authorName, category, coverImageUrl, uid, arrivedFrom, editedAt, favouritedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', NULL, NULL, NULL, NULL, 'https://example.test/cover.jpg', " +
                    "'board-1', NULL, 1, NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 11, true, MIGRATION_10_11)

        migratedDb.query("SELECT coverImageUrl, coverImageUrls FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("https://example.test/cover.jpg", it.getString(0))
            assertTrue("no collage was ever chosen", it.isNull(1))
        }
    }

    // Nothing had a topic before there were topics; every board comes through with none.
    @Test
    fun migration11To12_leavesEveryBoardWithoutATopic() {
        helper.createDatabase(TEST_DB, 11).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                    "authorName, category, coverImageUrl, coverImageUrls, uid, arrivedFrom, editedAt, favouritedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', 'pub-1', NULL, NULL, 'film_tv', NULL, NULL, 'board-1', NULL, 1, NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 12, true, MIGRATION_11_12)

        migratedDb.query("SELECT topicId, topicName, newTopicName, publishedId FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertTrue("no topic yet", it.isNull(0))
            assertTrue(it.isNull(1))
            assertTrue(it.isNull(2))
            assertEquals("pub-1", it.getString(3))
        }
    }

    // Nothing was taken from anywhere before copies remembered it; every board comes through as its own.
    @Test
    fun migration12To13_leavesEveryBoardAsItsOwn() {
        helper.createDatabase(TEST_DB, 12).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                    "authorName, category, coverImageUrl, coverImageUrls, topicId, topicName, newTopicName, " +
                    "uid, arrivedFrom, editedAt, favouritedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', 'pub-1', NULL, 'Olena', 'film_tv', NULL, NULL, NULL, NULL, NULL, " +
                    "'board-1', NULL, 1, NULL)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 13, true, MIGRATION_12_13)

        migratedDb.query("SELECT takenFrom, rankingOf, publishedId FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertTrue("taken from nowhere", it.isNull(0))
            assertTrue(it.isNull(1))
            assertEquals("pub-1", it.getString(2))
        }
    }

    // Room's own migration from the two schemas: two columns with defaults,
    // every board kept as it was, none of them anonymous and none with a game.
    @Test
    fun migration13To14_keepsEveryBoard_namedAndWithoutAGame() {
        helper.createDatabase(TEST_DB, 13).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                    "authorName, category, coverImageUrl, coverImageUrls, topicId, topicName, newTopicName, " +
                    "takenFrom, rankingOf, uid, arrivedFrom, editedAt, favouritedAt) " +
                    "VALUES (1, 'Films', NULL, 'WRAP', 'pub-1', 'print-1', NULL, 'film_tv', NULL, NULL, 't-1', 'Oscars', NULL, " +
                    "NULL, NULL, 'board-1', NULL, 5, 7)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 14, true)

        migratedDb.query("SELECT anonymous, play, title, publishedId, publishedFingerprint, topicName, favouritedAt FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("not anonymous", 0, it.getInt(0))
            assertTrue("no game", it.isNull(1))
            assertEquals("Films", it.getString(2))
            assertEquals("pub-1", it.getString(3))
            assertEquals("print-1", it.getString(4))
            assertEquals("Oscars", it.getString(5))
            assertEquals(7L, it.getLong(6))
        }
    }

    // Every row kept and claimed by nobody: whose it was is not written anywhere,
    // and the first account to sync takes only the ones it can.
    @Test
    fun migration14To15_keepsEverySyncRow_unclaimed() {
        helper.createDatabase(TEST_DB, 14).apply {
            execSQL(
                "INSERT INTO board_sync (listUid, revision, fingerprint, syncedAt) VALUES ('board-1', 3, 'print-1', 9)",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 15, true, MIGRATION_14_15)

        migratedDb.query("SELECT account, listUid, revision, fingerprint, syncedAt FROM board_sync").use {
            check(it.moveToFirst())
            assertEquals("", it.getString(0))
            assertEquals("board-1", it.getString(1))
            assertEquals(3, it.getInt(2))
            assertEquals("print-1", it.getString(3))
            assertEquals(9L, it.getLong(4))
            assertEquals(1, it.count)
        }
    }

    // Nothing was credited before credits existed: every card comes through as it was, credited to nobody.
    @Test
    fun migration15To16_keepsEveryCard_creditedToNobody() {
        helper.createDatabase(TEST_DB, 15).apply {
            execSQL(
                "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                    "authorName, category, coverImageUrl, coverImageUrls, topicId, topicName, newTopicName, " +
                    "takenFrom, rankingOf, uid, arrivedFrom, editedAt, favouritedAt, anonymous, play) " +
                    "VALUES (1, 'Animals', NULL, 'WRAP', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, " +
                    "NULL, NULL, 'board-1', NULL, 5, NULL, 0, NULL)",
            )
            execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, caption, uid) " +
                    "VALUES (1, 1, 0, 'Unranked', '#DAD7E0', '#46464F', 1, NULL, 'tier-1')",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, deletedAt, uid) " +
                    "VALUES (1, 1, 0, 'Red fox', 'https://example.test/fox.jpg', 'TMDB', NULL, 'card-1')",
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 16, true, MIGRATION_15_16)

        migratedDb.query("SELECT title, imageUrl, uid, credit FROM tier_items WHERE id = 1").use {
            check(it.moveToFirst())
            assertEquals("Red fox", it.getString(0))
            assertEquals("https://example.test/fox.jpg", it.getString(1))
            assertEquals("card-1", it.getString(2))
            assertTrue("credited to nobody", it.isNull(3))
        }
    }

    // Whose each board is cannot be known in SQL: every one is marked to be
    // settled on the first run, and nothing else about it changes.
    @Test
    fun migration16To17_keepsEveryBoardAndRecord_withItsOwnerStillToSettle() {
        helper.createDatabase(TEST_DB, 16).apply {
            listOf(1 to "Films", 2 to "Games", 3 to "Books").forEach { (id, title) ->
                execSQL(
                    "INSERT INTO tier_lists (id, title, deletedAt, displayMode, publishedId, publishedFingerprint, " +
                        "authorName, category, coverImageUrl, coverImageUrls, topicId, topicName, newTopicName, " +
                        "takenFrom, rankingOf, uid, arrivedFrom, editedAt, favouritedAt, anonymous, play) " +
                        "VALUES ($id, '$title', ${if (id == 3) "7" else "NULL"}, 'WRAP', NULL, NULL, NULL, NULL, " +
                        "NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'board-$id', NULL, 5, NULL, 0, NULL)",
                )
            }
            execSQL(
                "INSERT INTO tiers (id, tierListId, position, label, colorLight, colorDark, isPool, caption, uid) " +
                    "VALUES (1, 1, 0, 'S', '#B03A32', '#F1948C', 0, NULL, 'tier-1')",
            )
            execSQL(
                "INSERT INTO tier_items (id, tierId, position, title, imageUrl, source, deletedAt, uid, credit) " +
                    "VALUES (1, 1, 0, 'Alien', NULL, 'MANUAL', NULL, 'card-1', NULL)",
            )
            // Films agreed with one account, Games with two, Books with none.
            execSQL("INSERT INTO board_sync VALUES ('ann', 'board-1', 3, 'print-1', 9)")
            execSQL("INSERT INTO board_sync VALUES ('ann', 'board-2', 1, 'print-2', 4)")
            execSQL("INSERT INTO board_sync VALUES ('bob', 'board-2', 2, 'print-2', 8)")
            execSQL("INSERT INTO picture_sync VALUES ('pic-1', 6)")
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 17, true, MIGRATION_16_17)

        migratedDb.query("SELECT uid, title, ownerUid, deletedAt, editedAt FROM tier_lists ORDER BY id").use {
            val rows = generateSequence { if (it.moveToNext()) it else null }.map { row ->
                listOf(row.getString(0), row.getString(1), row.getString(2), row.getString(3), row.getLong(4))
            }.toList()
            assertEquals(
                listOf(
                    listOf("board-1", "Films", "?", null, 5L),
                    listOf("board-2", "Games", "?", null, 5L),
                    listOf("board-3", "Books", "?", "7", 5L),
                ),
                rows,
            )
        }
        migratedDb.query("SELECT uid, ownerUid FROM active_tier_lists ORDER BY id").use {
            assertEquals(2, it.count)
            check(it.moveToFirst())
            assertEquals("?", it.getString(1))
        }
        migratedDb.query("SELECT account, listUid, revision FROM board_sync ORDER BY account, listUid").use {
            val rows = generateSequence { if (it.moveToNext()) it else null }
                .map { row -> "${row.getString(0)}/${row.getString(1)}@${row.getInt(2)}" }
                .toList()
            assertEquals(listOf("ann/board-1@3", "ann/board-2@1", "bob/board-2@2"), rows)
        }
        migratedDb.query("SELECT COUNT(*) FROM tier_items WHERE uid = 'card-1'").use {
            check(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        // Which account holds each picture was never written down: they are sent again, per account.
        migratedDb.query("SELECT COUNT(*) FROM picture_sync").use {
            check(it.moveToFirst())
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migration17To18_preservesAgreementsAndDoesNotPretendToHaveDownloadedTheGame() {
        helper.createDatabase(TEST_DB, 17).apply {
            execSQL("INSERT INTO board_sync VALUES ('ann', 'board-1', 3, 'local-hash', 9)")
            execSQL("INSERT INTO board_sync VALUES ('bob', 'board-1', 7, 'other-hash', 11)")
            close()
        }
        val migrated = helper.runMigrationsAndValidate(TEST_DB, 18, true, MIGRATION_17_18)
        migrated.query("SELECT account, revision, fingerprint, syncedAt, remoteFingerprint FROM board_sync ORDER BY account").use {
            assertEquals(2, it.count)
            check(it.moveToFirst())
            assertEquals("ann", it.getString(0))
            assertEquals(3, it.getInt(1))
            assertEquals("local-hash", it.getString(2))
            assertEquals(9L, it.getLong(3))
            assertTrue(it.isNull(4))
            check(it.moveToNext())
            assertEquals("bob", it.getString(0))
            assertEquals(7, it.getInt(1))
            assertEquals("other-hash", it.getString(2))
            assertEquals(11L, it.getLong(3))
            assertTrue(it.isNull(4))
        }
    }

    private fun editedAt(db: androidx.sqlite.db.SupportSQLiteDatabase): Long =
        db.query("SELECT editedAt FROM tier_lists WHERE id = 1").use {
            check(it.moveToFirst())
            it.getLong(0)
        }

    private data class MigratedItem(
        val id: Long,
        val title: String,
        val imageUrl: String?,
        val source: String,
    )

    private companion object {
        const val TEST_DB = "tier-database-migration-test"
    }
}
