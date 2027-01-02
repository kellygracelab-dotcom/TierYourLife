package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.network.ExpectedUserMismatch
import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptNotes
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CardWordsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotesChangeDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotesChoiceDto
import com.artiuillab.tieryourlife.feature.community.data.remote.errorText
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyCode
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.model.ReaderNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChange
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChangedElsewhere
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RetrofitPublishedNotes(
    private val api: ListNotesApi,
    private val kept: KeptNotes,
    private val me: () -> String?,
) : PublishedNotes {

    @Inject constructor(api: ListNotesApi, kept: KeptNotes, auth: FirebaseAuth) : this(api, kept, { auth.currentUser?.uid })

    /** One change or reading at a time: an answer never lands over a later one. */
    private val turn = Mutex()

    override fun own(listId: String): Flow<ListNotes?> = kept.of(me(), listId)

    override suspend fun read(listId: String): Result<ListNotes> = turn.withLock { attempt("Reading a list's own words") { readNow(listId, owner()) } }

    private suspend fun readNow(listId: String, owner: String): ListNotes =
        api.readOwned(listId, ExpectedUser(owner)).toOwn().also { kept.keep(owner, listId, it) }

    override suspend fun change(listId: String, change: NotesChange): Result<ListNotes> = turn.withLock {
        attempt("Changing who reads a list's words") {
            val owner = owner()
            // Towards others only over a choice this phone has seen; never seen, it is asked for first.
            val before = kept.now(owner, listId) ?: if (change.needsVersion) readNow(listId, owner) else ListNotes()
            try {
                val choice = api.change(listId, change.toDto(before.version), ExpectedUser(owner))
                before.withChoice(choice.version, choice.show, choice.hidden.toSet()).also { kept.keep(owner, listId, it) }
            } catch (failure: HttpException) {
                if (failure.proxyCode() != NOTES_CHANGED) throw failure
                failure.proxyNotesChoice()?.let { kept.keep(owner, listId, before.withChoice(it.version, it.show, it.hidden.toSet())) }
                throw NotesChangedElsewhere()
            }
        }
    }

    override suspend fun sent(listId: String, sent: NotesSent) = turn.withLock {
        val owner = me() ?: return@withLock
        kept.keep(owner, listId, (kept.now(owner, listId) ?: ListNotes()).after(sent))
    }

    override suspend fun forget(listId: String) = turn.withLock { me()?.let { kept.forget(it, listId) } ?: Unit }

    override suspend fun readAsReader(listId: String): Result<ReaderNotes> = attempt("Reading the words on a list's cards") {
        val answer = api.read(listId)
        // Its author sees the list as the Update left it, and the places are of that one.
        ReaderNotes(answer.version, (answer.waiting ?: answer.notes).filter { it.at >= 0 && it.text.isNotBlank() }.associate { it.at to it.text })
    }

    private fun owner(): String = me() ?: throw ExpectedUserMismatch()

    /** Only what kind of failure it was: a refusal's text may hold the words. */
    private inline fun <T> attempt(what: String, block: () -> T): Result<T> =
        runSuspendCatching(block).onFailure { Timber.w("$what failed: ${it.javaClass.simpleName}") }
}

/** The choice a `409 NOTES_CHANGED` carries. */
private fun Throwable.proxyNotesChoice(): NotesChoiceDto? =
    runCatching { networkJson.decodeFromString<NotesChoiceDto>(errorText()) }.getOrNull()

private val NotesChange.needsVersion: Boolean get() = this is NotesChange.Show || this is NotesChange.Unhide

private fun NotesChange.toDto(version: Long): NotesChangeDto = when (this) {
    NotesChange.Stop -> NotesChangeDto(show = false)
    is NotesChange.Hide -> NotesChangeDto(hide = listOf(card))
    is NotesChange.Show -> NotesChangeDto(show = true, unhide = unhide?.let(::listOf), version = version)
    is NotesChange.Unhide -> NotesChangeDto(unhide = listOf(card), version = version)
}

internal fun ListNotesDto.toOwn() = ListNotes(version, show, hidden.toSet(), notes.byCard(), waiting?.byCard())

private fun List<CardWordsDto>.byCard(): Map<String, String> =
    mapNotNull { words -> words.card?.takeIf { it.isNotBlank() }?.let { it to words.text } }.toMap()

private const val NOTES_CHANGED = "NOTES_CHANGED"
