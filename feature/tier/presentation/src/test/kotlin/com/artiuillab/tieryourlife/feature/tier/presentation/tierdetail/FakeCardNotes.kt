package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.feature.tier.domain.model.joinNotes
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import kotlinx.coroutines.CompletableDeferred

/** The words by card id, kept as the database keeps them; [held] holds every write until it completes. */
internal class FakeCardNotes(vararg kept: Pair<Long, String>) : CardNotes {
    val kept = mutableMapOf(*kept)
    var held: CompletableDeferred<Unit>? = null
    var failing = false
    var writes = 0

    override suspend fun keep(itemId: Long, text: String, seen: String): String {
        held?.await()
        check(!failing) { "the disk is full" }
        writes++
        val now = kept[itemId].orEmpty()
        val next = when {
            now == seen || now.isEmpty() -> text
            text.isEmpty() -> now
            else -> joinNotes(newer = text, older = now)
        }
        kept[itemId] = next
        return next
    }

    override suspend fun any(): Boolean = kept.values.any { it.isNotEmpty() }
}
