package com.artiuillab.tieryourlife.feature.community.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /api/rank/{code}` of the website. */
@Serializable
data class SharedRankingDto(
    val listId: String,
    val listAvailable: Boolean = false,
    val snapshot: RankedSnapshotDto,
    val rows: List<List<Int>>,
    val poolOrder: List<Int> = emptyList(),
    /** How many of the last cards are the person's own. */
    val ownCards: Int = 0,
    /** Kept by the account that asks; a guest is never told. */
    val yours: Boolean = false,
)

/** The list as it was when it was placed. */
@Serializable
data class RankedSnapshotDto(
    val title: String,
    /** The list stands without an author. */
    val editorial: Boolean = false,
    val authorName: String = "",
    val category: String = "other",
    val tiers: List<PublishedTierDto> = emptyList(),
    val items: List<PublishedItemDto> = emptyList(),
    val translations: Map<String, Map<String, String>> = emptyMap(),
    val names: Map<String, String> = emptyMap(),
    val language: String? = null,
)
