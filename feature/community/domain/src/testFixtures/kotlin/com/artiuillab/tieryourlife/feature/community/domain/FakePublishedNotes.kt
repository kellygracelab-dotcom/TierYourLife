package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.model.ReaderNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChange
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

/** The server's side of one list's words, in memory: a change moves its version, as there. */
class FakePublishedNotes(server: ListNotes = ListNotes()) : PublishedNotes {
    private val told = MutableStateFlow<ListNotes?>(null)

    var server: ListNotes = server
    var failure: Throwable? = null
    var reader: Result<ReaderNotes> = Result.failure(IOException("no words"))
    var readerReads = 0
        private set
    val changes = mutableListOf<NotesChange>()
    val forgotten = mutableListOf<String>()

    override fun own(listId: String): Flow<ListNotes?> = told

    override suspend fun read(listId: String): Result<ListNotes> =
        failure?.let { Result.failure(it) } ?: Result.success(server.also { told.value = it })

    override suspend fun change(listId: String, change: NotesChange): Result<ListNotes> {
        changes += change
        failure?.let { return Result.failure(it) }
        val (show, hidden) = when (change) {
            NotesChange.Stop -> false to server.hidden
            is NotesChange.Show -> true to server.hidden - setOfNotNull(change.unhide)
            is NotesChange.Hide -> server.show to server.hidden + change.card
            is NotesChange.Unhide -> server.show to server.hidden - change.card
        }
        server = server.withChoice(server.version + 1, show, hidden)
        return read(listId)
    }

    override suspend fun sent(listId: String, sent: NotesSent) {
        server = server.after(sent)
        told.value = server
    }

    override suspend fun forget(listId: String) {
        forgotten += listId
        told.value = null
    }

    override suspend fun readAsReader(listId: String): Result<ReaderNotes> {
        readerReads++
        return reader
    }
}
