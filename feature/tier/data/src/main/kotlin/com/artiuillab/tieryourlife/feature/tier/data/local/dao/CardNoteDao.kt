package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.joinNotes

/** What a person wrote about their cards. */
@Dao
interface CardNoteDao {

    @Query("SELECT note FROM tier_items WHERE id = :itemId")
    suspend fun noteOf(itemId: Long): String?

    @Query("SELECT COUNT(*) FROM tier_items WHERE id = :itemId")
    suspend fun count(itemId: Long): Int

    /** With no [text] the time stays: it tells words taken away from words never written. */
    @Query(
        "UPDATE tier_items SET note = :text, noteCreatedAt = CASE WHEN :text IS NULL THEN NULL ELSE COALESCE(noteCreatedAt, :at) END, " +
            "noteChangedAt = :at WHERE id = :itemId",
    )
    suspend fun write(itemId: Long, text: String?, at: Long)

    /** As [CardNotes.keep][com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes.keep]. */
    @Transaction
    suspend fun keep(itemId: Long, text: String, seen: String, at: Long): String {
        val kept = noteOf(itemId).orEmpty()
        val wanted = CardNote.clean(text)
        val now = when {
            CardNote.clean(kept) == wanted -> kept
            CardNote.clean(kept) == CardNote.clean(seen) -> wanted
            wanted.isEmpty() -> kept
            else -> joinNotes(newer = wanted, older = kept)
        }
        if (now != kept && count(itemId) > 0) write(itemId, now.ifEmpty { null }, at)
        return now
    }

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM tier_items i JOIN tiers t ON i.tierId = t.id JOIN tier_lists l ON t.tierListId = l.id
            WHERE i.note IS NOT NULL AND i.deletedAt IS NULL AND l.deletedAt IS NULL AND l.ownerUid IS :owner
        )
        """,
    )
    suspend fun any(owner: String?): Boolean
}
