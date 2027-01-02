package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The words on the cards of one's own list; a board that is not one's own has none of this. */
@Stable
interface CardWords {
    /** Whether any card of any list has words: until one does, the corner's switch has nothing to switch. */
    val any: Boolean

    fun of(item: TierItem): NoteField
}

/**
 * What one card's page holds, kept as it is typed: every change goes to the database at once, in a [scope] that outlives
 * the screen. [keep] answers what is kept now, more than was sent where another device's words had come meanwhile, or
 * null when it could not.
 */
@Stable
class NoteField(kept: String, private val scope: CoroutineScope, private val keep: suspend (text: String, seen: String) -> String?) {

    var value by mutableStateOf(TextFieldValue(kept, TextRange(kept.length)))
        private set

    /** Kept at least once since the page was opened. */
    var saved by mutableStateOf(false)
        private set

    /** How many times keeping it failed; the words stay in the field and go with the next change. */
    var failures by mutableIntStateOf(0)
        private set

    /** What is known to be in the database. */
    private var seen = CardNote.clean(kept)
    private var saving: Job? = null

    val words: String get() = CardNote.clean(value.text)

    fun opened() {
        saved = false
        if (words != seen) save()
    }

    fun typed(next: TextFieldValue) {
        val fitted = next.withOneKindOfBreaks().within(value)
        val changed = fitted.text != value.text
        value = fitted
        if (changed) save()
    }

    fun cursorAt(offset: Int) {
        value = value.copy(selection = TextRange(offset.coerceIn(0, value.text.length)))
    }

    /** What a fresh read of the board says; words typed and not kept yet are newer than it. */
    fun read(kept: String) {
        val now = CardNote.clean(kept)
        if (words != seen || now == seen) return
        show(kept)
        seen = now
    }

    private fun save() {
        if (saving?.isActive == true) return
        saving = scope.launch {
            while (words != seen) {
                val sent = words
                val kept = keep(sent, seen)
                if (kept == null) {
                    failures++
                    break
                }
                saved = true
                took(sent, kept)
            }
        }
    }

    private fun took(sent: String, kept: String) {
        when {
            CardNote.clean(kept) == sent -> Unit

            words == sent -> show(kept)

            kept.startsWith(sent) -> value = value.copy(text = value.text + kept.removePrefix(sent))

            // Typed on, over words that now stand differently: asked again against what was seen before.
            else -> return
        }
        seen = CardNote.clean(kept)
    }

    private fun show(text: String) {
        value = TextFieldValue(text, TextRange(value.selection.end.coerceAtMost(text.length)))
    }

    override fun toString(): String = "NoteField"
}

private fun TextFieldValue.withOneKindOfBreaks(): TextFieldValue {
    if ('\r' !in text) return this
    val after = text.length - selection.end
    val plain = text.replace("\r\n", "\n").replace('\r', '\n')
    return TextFieldValue(plain, TextRange(plain.length - after))
}

/**
 * No more than [most]: of what was put in, as much as fits. Words longer than that already, two devices' together, can
 * only get shorter.
 */
internal fun TextFieldValue.within(before: TextFieldValue, most: Int = CardNote.LONGEST): TextFieldValue {
    val limit = maxOf(most, before.text.length)
    if (text.length <= limit) return this
    val start = text.commonPrefixWith(before.text).length
    val end = text.drop(start).commonSuffixWith(before.text.drop(start)).length
    var room = (limit - start - end).coerceAtLeast(0)
    val put = text.substring(start, text.length - end)
    if (room in 1..<put.length && put[room - 1].isHighSurrogate()) room--
    val fitting = put.take(room)
    return TextFieldValue(text.take(start) + fitting + text.takeLast(end), TextRange(start + fitting.length))
}
