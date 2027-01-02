package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.api.NoteRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotesRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** The cards in the order the request lists them, as [toRequest] does. */
private fun TierList.cardsInOrder(): List<String> = tiers.flatMap { tier -> tier.items.map { it.uid } }

internal fun NotesToSend.toDto(list: TierList) = NotesRequestDto(
    show = show,
    cards = list.cardsInOrder().mapIndexedNotNull { at, card -> cards[card]?.let { NoteRequestDto(at, card, it) } },
    hide = hide.takeIf { it.isNotEmpty() }?.sorted(),
)

/** Null when the server said nothing of words: the author has not chosen yet. */
internal fun PublishedIdDto.sentNotes(list: TierList, notes: NotesToSend?): NotesSent? {
    val said = this.notes?.takeIf { !ranking && notes != null } ?: return null
    val order = list.cardsInOrder()
    val taken = said.cards.mapNotNull(order::getOrNull).toSet()
    return NotesSent(said.version, said.show, said.hidden.toSet(), notes?.cards.orEmpty().filterKeys { it in taken }, underReview = updateUnderReview)
}
