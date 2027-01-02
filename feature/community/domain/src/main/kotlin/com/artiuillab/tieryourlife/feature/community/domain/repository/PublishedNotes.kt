package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.model.ReaderNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The words on the cards of published lists. Whether they are shown and which are hidden is the server's to keep: this
 * phone holds what it was last told, and nothing is called hidden before the server says so.
 */
interface PublishedNotes {

    /** What the server last told the author of [listId]; null until it has told this phone anything. */
    fun own(listId: String): Flow<ListNotes?>

    /** Asks the server, and keeps the answer. */
    suspend fun read(listId: String): Result<ListNotes>

    /**
     * Takes effect at once, before any Update. Fails as [NotesChangedElsewhere] when another device chose meanwhile:
     * what it chose is kept, and the person decides again.
     */
    suspend fun change(listId: String, change: NotesChange): Result<ListNotes>

    /** What an answered publish or Update of [listId] did with the words it carried. */
    suspend fun sent(listId: String, sent: NotesSent)

    /** The list is down, and its words with it. */
    suspend fun forget(listId: String)

    /** The words as anybody reads them; they are for the list's own screen and kept nowhere. */
    suspend fun readAsReader(listId: String): Result<ReaderNotes>

    /** Where nothing is published. */
    object None : PublishedNotes {
        override fun own(listId: String): Flow<ListNotes?> = flowOf(null)
        override suspend fun read(listId: String): Result<ListNotes> = Result.failure(UnsupportedOperationException())
        override suspend fun change(listId: String, change: NotesChange): Result<ListNotes> = Result.failure(UnsupportedOperationException())
        override suspend fun sent(listId: String, sent: NotesSent) = Unit
        override suspend fun forget(listId: String) = Unit
        override suspend fun readAsReader(listId: String): Result<ReaderNotes> = Result.failure(UnsupportedOperationException())
    }
}

/** One press: either away from others, which always holds, or towards them, which needs the last word of the server. */
sealed interface NotesChange {
    data object Stop : NotesChange
    data class Hide(val card: String) : NotesChange

    /** [unhide]: the card it was asked for from, hidden until now. */
    data class Show(val unhide: String? = null) : NotesChange
    data class Unhide(val card: String) : NotesChange
}

class NotesChangedElsewhere : Exception("The choice was changed on another device")
