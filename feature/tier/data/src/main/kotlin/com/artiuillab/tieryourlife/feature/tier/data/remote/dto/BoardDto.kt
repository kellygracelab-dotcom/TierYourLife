package com.artiuillab.tieryourlife.feature.tier.data.remote.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * A board as the account keeps it, trash and pool and order included -- not
 * [PublishListRequestDto], which is a picture arranged for strangers.
 */
@Serializable
data class KeptBoardDto(
    val uid: String,
    val revision: Int = 0,
    val deleted: Boolean = false,
    val fingerprint: String? = null,
    /** On a marker: [BoardRemoval.FOREVER] or [BoardRemoval.CLOUD]; older ones have none. */
    val removal: String? = null,
    /** The phone that last wrote it, shown on the copy kept after a conflict. */
    val deviceName: String? = null,
    val title: String = "",
    val displayMode: String = "WRAP",
    val category: String? = null,
    val coverImageUrl: String? = null,
    /** The collage chosen for the cover, in its order; empty when the cards decide. */
    val coverImageUrls: List<String> = emptyList(),
    /** The person's own photo as the whole cover, by the file's name; absent when there is none. */
    val coverPictureId: String? = null,
    /** Which part of the single cover shows; absent for the picture's default. */
    val coverFocus: CoverFocusDto? = null,
    val authorName: String? = null,
    val publishedId: String? = null,
    /** The published list's revision this board's content was last sent at or read from: an Update's base. Absent when unknown. */
    val publishedRevision: Long? = null,
    /** The community topic the published list is filed under. Absent when unknown. */
    val topicId: String? = null,
    val takenFrom: String? = null,
    val origin: KeptOriginDto? = null,
    val rankingChoice: String? = null,
    val deletedAt: Long? = null,
    /** Present only when true. */
    val anonymous: Boolean = false,
    /** The saved Play game; absent when there is none. Kept as it came, never read here. */
    val play: JsonElement? = null,
    /** The star and when it last changed; absent on a board no device has sent one for. */
    val favouritedAt: Long? = null,
    val favouriteChangedAt: Long? = null,
    val tiers: List<KeptTierDto> = emptyList(),
    val items: List<KeptItemDto> = emptyList(),
)

@Serializable
data class KeptOriginDto(val listId: String, val version: Long)

@Serializable
data class KeptTierDto(
    val uid: String,
    val position: Int,
    val label: String,
    val caption: String? = null,
    val colorLight: String,
    val colorDark: String,
    val isPool: Boolean = false,
)

@Serializable
data class KeptItemDto(
    val uid: String,
    /** This person's own picture, by the file's name: the path means nothing on a second phone. */
    val pictureId: String? = null,
    /** Which tier it sits in, by that tier's uid rather than a row number. */
    val tierUid: String,
    val position: Int,
    val title: String,
    val imageUrl: String? = null,
    val source: String = "MANUAL",
    val deletedAt: Long? = null,
    /** Who the picture's license asks to be named. Not in the fingerprint: an older app rewriting the board drops it. */
    val credit: String? = null,
    val sourceIndex: Int? = null,
    /** Not in the fingerprint either: it changes only with the picture, which is. */
    val attribution: PictureAttributionDto? = null,
    /** Always sent, null for the picture's default: left out, the account keeps the focus it has. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val pictureFocus: CoverFocusDto? = null,
    /** What the card is at its catalogue; left out, the account keeps its own. */
    val catalogueId: String? = null,
    /** The person's own words, a [KeptNoteDto]; sent as `JsonNull` once taken away, and left out when none were ever here: the account keeps its own. */
    val note: JsonElement? = null,
) {
    override fun toString(): String = "KeptItemDto(uid=$uid)"
}

@Serializable
data class KeptNoteDto(val text: String, val createdAt: Long = 0, val updatedAt: Long = 0) {
    override fun toString(): String = "KeptNoteDto"
}

/** What a board looks like in the index: enough to decide whether to fetch it. */
@Serializable
data class KeptBoardSummaryDto(
    val uid: String,
    val revision: Int,
    val deleted: Boolean = false,
    val fingerprint: String? = null,
    val deviceName: String? = null,
    val title: String = "",
    val itemCount: Int = 0,
    val removal: String? = null,
    val updatedAt: Long = 0,
    val favouritedAt: Long? = null,
    val favouriteChangedAt: Long? = null,
)

@Serializable
data class KeptBoardIndexDto(
    @SerialName("boards")
    val boards: List<KeptBoardSummaryDto> = emptyList(),
    val next: String? = null,
)

/**
 * What the account writes back once it has taken a board. [copies]: the
 * catalogue pictures it now shows from its own shared copies, catalogue
 * address to ours; the stored revision and fingerprint are still this phone's.
 */
@Serializable
data class KeptBoardRevisionDto(val uid: String, val revision: Int, val copies: Map<String, String> = emptyMap())

/** A refused write: the board already there comes back with it, so the phone can keep both without a second request. */
@Serializable
data class BoardConflictDto(
    val error: String = "",
    val code: String = "",
    val board: KeptBoardDto? = null,
)

/**
 * [basedOn] is the revision this phone worked from; the account refuses the
 * write if it has moved on, which turns a silent overwrite into a second board.
 */
@Serializable
data class KeepBoardRequestDto(
    val basedOn: Int? = null,
    val deviceName: String? = null,
    val fingerprint: String,
    val title: String,
    val displayMode: String,
    val category: String? = null,
    val coverImageUrl: String? = null,
    val coverImageUrls: List<String> = emptyList(),
    /**
     * Three ways, as the account reads them: the id, `JsonNull` to clear it,
     * or left out (null here) to keep the one it has.
     */
    val coverPictureId: JsonElement? = null,
    /** Always sent, null for the picture's default: left out, the account keeps the focus it has. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val coverFocus: CoverFocusDto? = null,
    val authorName: String? = null,
    val publishedId: String? = null,
    /** The published list's revision this board's content was last sent at or read from: an Update's base. Absent when unknown. */
    val publishedRevision: Long? = null,
    /** The community topic the published list is filed under. Absent when unknown. */
    val topicId: String? = null,
    val takenFrom: String? = null,
    val origin: KeptOriginDto? = null,
    val rankingChoice: String? = null,
    val deletedAt: Long? = null,
    /** True or left out, as the account stores it: a null is not sent at all. */
    val anonymous: Boolean? = null,
    /** The full game, or JsonNull to explicitly finish it. Nullable default is for legacy request compatibility. */
    val play: JsonElement? = null,
    /**
     * The star, or `JsonNull` for none, with [favouriteChangedAt]: the later
     * change wins in the account. Both left out, the account keeps its star.
     */
    val favouritedAt: JsonElement? = null,
    val favouriteChangedAt: Long? = null,
    val tiers: List<KeptTierDto>,
    val items: List<KeptItemDto>,
)

/** Shares of the picture's width and height for its middle, and how far in; see `CoverFocus`. */
@Serializable
data class CoverFocusDto(val x: Float, val y: Float, val zoom: Float)
