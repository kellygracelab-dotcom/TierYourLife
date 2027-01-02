package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardWords
import com.artiuillab.tieryourlife.feature.tier.board.components.note.NoteField
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import timber.log.Timber
import javax.inject.Inject

/**
 * The words on one board's cards, from the page to the database. They are written in a scope of their own: the board
 * closed right after the last letter still keeps it. Nothing here is logged but that it failed.
 */
class OwnCardWords internal constructor(
    private val notes: CardNotes,
    private val usage: Usage,
    private val scope: CoroutineScope,
) : CardWords {

    @Inject constructor(notes: CardNotes, usage: Usage) : this(notes, usage, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val fields = HashMap<Long, NoteField>()

    /** Told when a card comes to have words, or to have none: the board marks it at once. */
    internal var onMarked: (itemId: Long, note: CardNote?) -> Unit = { _, _ -> }

    override var any by mutableStateOf(false)
        private set

    /** How many times words were kept, to tell a board read before the last of them from one read after. */
    internal var kept = 0
        private set

    override fun of(item: TierItem): NoteField = fields.getOrPut(item.id) {
        NoteField(item.note?.text.orEmpty(), scope) { text, seen -> keep(item.id, text, seen) }
    }

    private suspend fun keep(itemId: Long, text: String, seen: String): String? {
        mark(itemId, text)
        val now = runSuspendCatching { notes.keep(itemId, text, seen) }
            .onFailure { Timber.w("Keeping a card's words failed: ${it.javaClass.simpleName}") }
            .getOrNull() ?: return null
        kept++
        mark(itemId, now)
        if (text.isNotEmpty()) usage.step(UsageStep.FirstNote)
        if (now.isNotEmpty()) any = true else findAny()
        return now
    }

    private fun mark(itemId: Long, text: String) = onMarked(itemId, if (text.isEmpty()) null else CardNote(text, 0, 0))

    /** [list] as just read, with what is typed and not in the database yet; the pages take in what is new in it. */
    internal fun over(list: TierList): TierList = list.copy(
        tiers = list.tiers.map { tier ->
            tier.copy(
                items = tier.items.map { item ->
                    val field = fields[item.id] ?: return@map item
                    field.read(item.note?.text.orEmpty())
                    val words = field.words
                    if (words == item.note?.text.orEmpty()) item else item.copy(note = if (words.isEmpty()) null else CardNote(words, 0, 0))
                },
            )
        },
    )

    /** [list] with every card's words as they stand on its page; the pages themselves are left as they are. */
    internal fun typed(list: TierList): TierList = list.copy(
        tiers = list.tiers.map { tier ->
            tier.copy(
                items = tier.items.map { item ->
                    val words = fields[item.id]?.words
                    if (words == null || words == item.note?.text.orEmpty()) item else item.copy(note = if (words.isEmpty()) null else CardNote(words, 0, 0))
                },
            )
        },
    )

    internal suspend fun findAny() {
        runSuspendCatching { notes.any() }.onSuccess { any = it }.onFailure { Timber.w("Looking for cards with words failed: ${it.javaClass.simpleName}") }
    }
}
