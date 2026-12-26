package com.artiuillab.tieryourlife.feature.community.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** The whole placing, the same when a link is made and when it is changed; [listId] is read only when it is made. */
@Serializable
data class LinkBodyDto(
    val listId: String? = null,
    /** The list's version the positions were counted on; a PUT that names it replaces everything the link had. */
    val version: Long,
    /** A row for each tier: the list's cards by position, one's own at N+k. */
    val rows: List<List<Int>>,
    val poolOrder: List<Int>,
    /** The list's cards this person took off; they are in neither of the two above. */
    val removed: List<Int>? = null,
    val ownCards: OwnCardsDto? = null,
    /**
     * Only in what goes without a press: the keeping of one's own cards the link had when last heard of, JsonNull for
     * none. The site refuses it when another device shared others since.
     */
    val knownRevision: JsonElement? = null,
    /** One's own words on the list's tiers; null where a tier keeps the list's. */
    val tierLabels: List<String?>? = null,
    /** One's own tiers, sent when they differ from the list's in more than the words. */
    val tiers: List<PublishedTierDto>? = null,
)

/** One's own cards as they were kept by [SharedCardsDto]: that [revision] of them, their [keys] in the order of N+k. */
@Serializable
data class OwnCardsDto(val revision: Long, val keys: List<String>)

@Serializable
data class MadeLinkDto(val code: String, val claimToken: String? = null)

@Serializable
data class MyLinksDto(val rankings: List<MyLinkDto> = emptyList())

@Serializable
data class MyLinkDto(val code: String, val listId: String)

@Serializable
data class ClaimTokenDto(val claimToken: String? = null)

@Serializable
data class SharedCardsDto(val addedCards: List<SharedCardDto>)

@Serializable
data class KeptCardsDto(val revision: Long)

@Serializable
data class SharedCardDto(
    /** This app's lasting name for the card, which the link's `ownCards` repeats. */
    val key: String,
    val title: String? = null,
    val imageUrl: String? = null,
    val pictureId: String? = null,
    val attribution: PublishedAttributionDto? = null,
    val credit: String? = null,
)
