package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptItemDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptNoteDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

private val lenient = Json { ignoreUnknownKeys = true }

/** The words the account keeps for this card; one that does not read is none, and is left to the account. */
internal fun KeptItemDto.keptNote(): KeptNoteDto? = note?.takeUnless { it is JsonNull }
    ?.let { runCatching { lenient.decodeFromJsonElement<KeptNoteDto>(it) }.getOrNull() }
    ?.takeIf { it.text.isNotBlank() }

/**
 * What the account is told: the words, that they were taken away here, or nothing where none were ever here. Those it
 * keeps to itself then: a build before this one may have taken the board down without them.
 */
internal fun TierItemEntity.noteToSend(): JsonElement? = when {
    note != null -> lenient.encodeToJsonElement(KeptNoteDto(note, createdAt = noteCreatedAt ?: noteChangedAt ?: 0, updatedAt = noteChangedAt ?: 0))
    noteChangedAt != null -> JsonNull
    else -> null
}
