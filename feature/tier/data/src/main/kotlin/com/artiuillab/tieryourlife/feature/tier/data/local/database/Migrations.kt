package com.artiuillab.tieryourlife.feature.tier.data.local.database

import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity

/** A person's own words about a card: nobody has written any yet, and every card stays as it was. */
val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_items ADD COLUMN catalogueId TEXT")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN note TEXT")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN noteCreatedAt INTEGER")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN noteChangedAt INTEGER")
    }
}

/** No board knows its list's revision yet: its next Update goes unchecked, as every one did, and learns it. */
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN publishedRevision INTEGER")
    }
}

/** The star follows the account; nobody has timed a change of it yet. */
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN favouriteChangedAt INTEGER")
        db.execSQL("ALTER TABLE board_sync ADD COLUMN favouriteChangedAt INTEGER")
    }
}

/** No board is a draft: every one made before was kept as it was made. */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN draft INTEGER NOT NULL DEFAULT 0")
    }
}

/** Which part of each card's picture shows: none yet, so every card keeps its picture's default. */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_items ADD COLUMN focusX REAL")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN focusY REAL")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN focusZoom REAL")
    }
}

/** Which part of the cover shows. Every board keeps the centre it always had until someone moves it. */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN coverFocusX REAL")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN coverFocusY REAL")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN coverFocusZoom REAL")
    }
}

/**
 * Where each card's picture came from and whom it names, beside the old credit
 * text. Every card made before has none until its picture is found again.
 */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_items ADD COLUMN attribution TEXT")
    }
}

/** Additive private lineage and one-time decision memory; every existing board/card stays intact. */
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN originVersion INTEGER")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN rankingChoice TEXT")
        db.execSQL("ALTER TABLE tier_items ADD COLUMN sourceIndex INTEGER")
    }
}

/** Existing agreements do not prove that a retained large game has been read. */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE board_sync ADD COLUMN remoteFingerprint TEXT")
    }
}

/**
 * A cover chosen from the gallery was once kept as the gallery's address, and
 * the permission to read it ended with the process that picked it. It is no
 * cover, so the cards' art decides; the address is never opened. Only such
 * rows change, so after the first open there is nothing left to do.
 */
val FORGET_GALLERY_COVERS = object : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE tier_lists SET coverImageUrl = NULL WHERE coverImageUrl LIKE 'content://%'")
    }
}

/**
 * Boards belong to someone: an account, or nobody for the ones made without
 * one. Nothing before said whose a board was, so every board is marked
 * unsettled and worked out from its sync records once the app knows who is
 * signed in; nothing is dropped. The view is made again so it carries the new
 * column whatever the SQLite. Which pictures went up is now kept per account;
 * the old rows could not say which, so they go and the pictures are sent again.
 */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN ownerUid TEXT")
        db.execSQL("UPDATE tier_lists SET ownerUid = '${TierListEntity.UNSETTLED}'")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tier_lists_ownerUid` ON `tier_lists` (`ownerUid`)")
        db.execSQL("DROP VIEW IF EXISTS `active_tier_lists`")
        db.execSQL("CREATE VIEW `active_tier_lists` AS SELECT * FROM tier_lists WHERE deletedAt IS NULL")
        db.execSQL("DROP TABLE IF EXISTS `picture_sync`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `picture_sync` (" +
                "`account` TEXT NOT NULL, `pictureId` TEXT NOT NULL, `uploadedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`account`, `pictureId`))",
        )
    }
}

/** Who a card's picture is credited to. Every card made before is credited to nobody, which is what it showed. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_items ADD COLUMN credit TEXT")
    }
}

/**
 * Sync rows say which account they are with. The key grows a column, which
 * SQLite cannot alter in place, so the table is rebuilt and every row kept,
 * claimed by nobody: the first account to sync takes the ones it can.
 */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `board_sync_new` (" +
                "`account` TEXT NOT NULL, `listUid` TEXT NOT NULL, `revision` INTEGER NOT NULL, " +
                "`fingerprint` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`account`, `listUid`))",
        )
        db.execSQL(
            "INSERT INTO `board_sync_new` (account, listUid, revision, fingerprint, syncedAt) " +
                "SELECT '', listUid, revision, fingerprint, syncedAt FROM `board_sync`",
        )
        db.execSQL("DROP TABLE `board_sync`")
        db.execSQL("ALTER TABLE `board_sync_new` RENAME TO `board_sync`")
    }
}

/** Where a copy came from, and the list it is out as a ranking of. */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN takenFrom TEXT")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN rankingOf TEXT")
    }
}

/** The topic a list is filed under in the community, and a name waiting to become one. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN topicId TEXT")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN topicName TEXT")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN newTopicName TEXT")
    }
}

/** The author's collage, beside the single cover rather than inside it: a list in that column would make every reader of one address a parser. */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN coverImageUrls TEXT")
    }
}

/** Starred boards. A time rather than a boolean: null is "not starred", and the time orders the starred ones for free. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN favouritedAt INTEGER")
    }
}

/**
 * Stamped by SQL triggers rather than at every edit site: the first site
 * forgotten is a board whose age is quietly wrong. The board's trigger names
 * its columns because Room enables recursive triggers, and one firing on any
 * update would fire on the stamp it had just written.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN publishedFingerprint TEXT")
        // Null on boards already published: the screen says nothing rather
        // than claim a copy is stale when it is not.
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN editedAt INTEGER")
        db.execSQL("UPDATE tier_lists SET editedAt = CAST(strftime('%s','now') AS INTEGER) * 1000")

        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS tier_lists_edited
            AFTER UPDATE OF title, deletedAt, displayMode, category, coverImageUrl, authorName, arrivedFrom
            ON tier_lists
            BEGIN
                UPDATE tier_lists SET editedAt = CAST(strftime('%s','now') AS INTEGER) * 1000
                WHERE id = NEW.id;
            END
            """.trimIndent(),
        )
        listOf("INSERT" to "NEW", "UPDATE" to "NEW", "DELETE" to "OLD").forEach { (verb, row) ->
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS tiers_edited_${verb.lowercase()} AFTER $verb ON tiers
                BEGIN
                    UPDATE tier_lists SET editedAt = CAST(strftime('%s','now') AS INTEGER) * 1000
                    WHERE id = $row.tierListId;
                END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS tier_items_edited_${verb.lowercase()} AFTER $verb ON tier_items
                BEGIN
                    UPDATE tier_lists SET editedAt = CAST(strftime('%s','now') AS INTEGER) * 1000
                    WHERE id = (SELECT tierListId FROM tiers WHERE id = $row.tierId);
                END
                """.trimIndent(),
            )
        }
    }
}

/** Which pictures have gone up. No foreign key: the row is about a file that outlives the card pointing at it. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `picture_sync` (" +
                "`pictureId` TEXT NOT NULL, `uploadedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`pictureId`))",
        )
    }
}

/**
 * The copy an account keeps. `board_sync` has no foreign key on purpose: the
 * row must outlive the board, being the only thing that tells "thrown away
 * here" from "never sent".
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN arrivedFrom TEXT")
        // Written the way Room writes it, so the migration test compares like with like.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `board_sync` (" +
                "`listUid` TEXT NOT NULL, `revision` INTEGER NOT NULL, " +
                "`fingerprint` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`listUid`))",
        )
    }
}

/**
 * A uid per row that means the same on another device; primary keys are this
 * database's own counters, so two phones both hand out id 1. Backfilled in
 * SQL so a large library is not read into memory; randomblob is per row.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("tier_lists", "tiers", "tier_items").forEach { table ->
            db.execSQL("ALTER TABLE $table ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE $table SET uid = lower(hex(randomblob(16)))")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_${table}_uid ON $table (uid)")
        }
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN category TEXT")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN coverImageUrl TEXT")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN publishedId TEXT")
        db.execSQL("ALTER TABLE tier_lists ADD COLUMN authorName TEXT")
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tier_items ADD COLUMN source TEXT NOT NULL DEFAULT 'MANUAL'")
        db.execSQL("UPDATE tier_items SET source = 'TMDB' WHERE imageUrl LIKE 'http%'")
    }
}
