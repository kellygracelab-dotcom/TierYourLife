package com.artiuillab.tieryourlife.feature.tier.data.local.dao

data class DeletedTierListRow(
    val id: Long,
    val title: String,
    val itemCount: Int,
    val deletedAt: Long,
    val publishedId: String?,
    val rankingOf: String?,
    val coverImageUrl: String? = null,
    val coverImageUrls: String? = null,
    val uid: String = "",
    /** How many of its cards carry the person's own words. */
    val notes: Int = 0,
)
