package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.Immutable
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.ReaderNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the author wrote about the cards and lets everybody read; kept beside the board, so that no copy of it takes the words along. */
@Immutable
data class AuthorsThoughts(
    val version: Long,
    /** The cards that have words, as the list said: the place among its items, and the id here. */
    val places: Map<Int, Long>,
    /** By the card's id; null until they came. */
    val words: Map<Long, String>? = null,
    val failed: Boolean = false,
) {
    val cards: Set<Long> = words?.keys ?: places.values.toSet()

    /** Never the words: a state is printed into logs. */
    override fun toString(): String = "AuthorsThoughts(version=$version, cards=${cards.size})"
}

internal fun PublishedList.thoughtsAfter(before: AuthorsThoughts?): AuthorsThoughts? {
    val now = noted ?: return null
    val places = now.cards.mapNotNull { at -> items.getOrNull(at)?.let { at to it.id } }.toMap()
    if (places.isEmpty()) return null
    return before?.takeIf { it.version == now.version && it.places == places } ?: AuthorsThoughts(now.version, places)
}

/** Reads the words as soon as a list with any is open, before anybody taps a card. */
internal class AuthorsThoughtsReader(
    private val listId: String,
    private val notes: PublishedNotes,
    private val state: MutableStateFlow<CommunityListUiState>,
    private val scope: CoroutineScope,
    private val reread: suspend () -> Unit,
) {
    private var reading: Job? = null

    fun read() {
        if (reading?.isActive == true || now()?.words != null || now() == null) return
        reading = scope.launch {
            change { it.copy(failed = false) }
            var answer = ask()
            if (answer == Answer.OfAnotherVersion) {
                // The author changed something between the list and its words: the places are only right within one version.
                reread()
                answer = ask()
            }
            if (answer != Answer.Read) change { it.copy(failed = true) }
        }
    }

    private enum class Answer { Read, OfAnotherVersion, None }

    private suspend fun ask(): Answer {
        val asked = now() ?: return Answer.Read
        val answer = notes.readAsReader(listId).getOrNull()
        return when (answer?.version) {
            null -> Answer.None
            asked.version -> {
                change { current -> current.with(answer) }
                Answer.Read
            }
            else -> Answer.OfAnotherVersion
        }
    }

    private fun AuthorsThoughts.with(answer: ReaderNotes): AuthorsThoughts? {
        if (version != answer.version) return this
        val read = answer.words.mapNotNull { (at, text) -> places[at]?.let { it to text } }.toMap()
        return copy(words = read, failed = false).takeIf { read.isNotEmpty() }
    }

    private fun now(): AuthorsThoughts? = (state.value as? CommunityListUiState.Success)?.thoughts

    private fun change(how: (AuthorsThoughts) -> AuthorsThoughts?) = state.update { current ->
        val thoughts = (current as? CommunityListUiState.Success)?.thoughts ?: return@update current
        current.copy(thoughts = how(thoughts))
    }
}
