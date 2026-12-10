package com.artiuillab.tieryourlife.feature.tier.domain.model

data class PoolItemDraft(
    val title: String,
    val imageUrl: String?,
    /** The picture is on a site that may not keep it: copy it onto the phone rather than keep the address. */
    val keepCopy: Boolean = false,
    val credit: String? = null,
    val attribution: PictureAttribution? = null,
    /** A temporary gallery permission. The repository copies this picture before storing the card. */
    val galleryUri: String? = null,
)

fun manualPoolItems(title: String, photos: List<String>): List<PoolItemDraft> {
    if (photos.isEmpty()) return listOf(PoolItemDraft(title, null))
    val cardTitle = if (photos.size == 1) title else ""
    return photos.map { PoolItemDraft(cardTitle, imageUrl = null, galleryUri = it) }
}
