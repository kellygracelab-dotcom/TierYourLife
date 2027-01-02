package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** One's own words without a database: [kept] holds what was sent last, [answer] what is said to be kept. */
internal class WordsInMemory(vararg kept: Pair<Long, String>, private val answer: (String) -> String? = { it }) : CardWords {
    val kept = mutableMapOf(*kept)
    override var any by mutableStateOf(kept.isNotEmpty())

    private val fields = HashMap<Long, NoteField>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    override fun of(item: TierItem): NoteField = fields.getOrPut(item.id) {
        NoteField(kept[item.id] ?: item.note?.text.orEmpty(), scope) { text, _ -> answer(text)?.also { kept[item.id] = it } }
    }
}
