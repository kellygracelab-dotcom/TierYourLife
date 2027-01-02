package com.artiuillab.tieryourlife.feature.community.data.remote.dto

import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotedCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotesAnswerDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotesRequestDto
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class PublishedListSummaryDto(
    val id: String,
    val title: String,
    val authorUid: String = "",
    val authorName: String,
    /** The author gave no name and [authorName] is the service's stand-in (PX21): shown in the reader's words. */
    val authorNameMissing: Boolean = false,
    val authorPhotoUrl: String? = null,
    val category: String = "other",
    val itemCount: Int,
    val coverImageUrl: String? = null,
    val coverFocus: CoverFocusDto? = null,
    val previewImages: List<String> = emptyList(),
    /** Beside [previewImages], one for one: the focus of the first card with that picture, or null. Absent when none has one. */
    val previewFocus: List<CoverFocusDto?>? = null,
    val tierColors: List<String> = emptyList(),
    val updatedAt: Long = 0,
    val anonymous: Boolean = false,
    /** True while the list waits for approval before the feed: its link opens all the same. Absent otherwise. */
    val awaitingApproval: Boolean = false,
    /** One of up to three the owner put at the top of the feed. */
    val featured: Boolean = false,
    /** Staff's pick among lists by people; absent otherwise. */
    val staffPick: Boolean = false,
    /** In the approval queue: the words of an adult topic the server found in it, a hint for staff. */
    val hint: TopicHintDto? = null,
    /** In the approval queue too: how many cards have words. */
    val noteCards: Int = 0,
    /** To its author alone: their last Update waits for staff, and this is that Update. */
    val updateUnderReview: Boolean = false,
    /** To its author alone, until they publish again: staff refused their last Update. */
    val updateRefused: UpdateRefusedDto? = null,
    val topicId: String? = null,
    val topicName: String? = null,
    val rankingCount: Int = 0,
    val basedOn: BasedOnDto? = null,
    /** From `GET lists/mine`: the author's own waiting proposal this list moves to, and its name. */
    val proposedSection: String? = null,
    val proposedSectionName: String? = null,
    /** Sent only to the list's owner, and only as true. */
    val mine: Boolean = false,
    val tierCounts: List<Int> = emptyList(),
    /** Only to a signed-in reader, and only on a named list. */
    val viewerFollowsAuthor: Boolean? = null,
    /** The title in other languages, by locale; only a house list has any. */
    val names: Map<String, String> = emptyMap(),
    /** From `GET lists/mine`: the uid of the board it was published from, on lists published since the server kept it. */
    val boardUid: String? = null,
    /** The mosaic drawn once as one picture, by the website; only on a list with no cover and two pictures or more. */
    val collageUrl: String? = null,
)

@Serializable
data class PublishedFeedDto(
    val lists: List<PublishedListSummaryDto> = emptyList(),
    val nextCursor: String? = null,
    val followingNobody: Boolean = false,
)

@Serializable
data class FollowStateDto(val following: Boolean = false)

@Serializable
data class SuggestedAuthorDto(
    val uid: String,
    val name: String = "",
    val photoUrl: String? = null,
)

@Serializable
data class SuggestedAuthorsDto(
    val authors: List<SuggestedAuthorDto> = emptyList(),
)

@Serializable
data class FollowedAuthorDto(
    val uid: String,
    val name: String = "",
    val photoUrl: String? = null,
)

@Serializable
data class FollowedAuthorsDto(
    val authors: List<FollowedAuthorDto> = emptyList(),
    val topics: List<TopicDto> = emptyList(),
    val sections: List<FollowedSectionDto> = emptyList(),
)

@Serializable
data class PublishedTierDto(
    val label: String,
    val caption: String? = null,
    val colorLight: String,
    val colorDark: String,
)

@Serializable
data class PublishedItemDto(
    val title: String,
    val imageUrl: String? = null,
    /**
     * The person's own photograph, named rather than addressed: it lives in
     * their private folder, so the server copies it into the feed's folder.
     * Null for a poster, which has an address already.
     */
    val pictureId: String? = null,
    /**
     * Which tier the author put this card in, by position among the published
     * tiers, or null for one they left unranked. Absent on everything
     * published before this existed.
     */
    val tierIndex: Int? = null,
    /** Who the picture's license asks to be named; absent when it asks for nobody. */
    val credit: String? = null,
    val sourceIndex: Int? = null,
    /** Of what is sent, the server reads only `link` and `originalUrl`; it works out the rest. */
    val attribution: PublishedAttributionDto? = null,
    /**
     * Which part of the card's picture shows. A publish always sends it, a
     * JsonNull for the picture's default; left out (null here) the list keeps
     * the one it had, as a ranking's added cards do.
     */
    val pictureFocus: JsonElement? = null,
)

@Serializable
data class PublishedListDto(
    val id: String,
    val title: String,
    val authorUid: String = "",
    val authorName: String,
    /** The author gave no name and [authorName] is the service's stand-in (PX21): shown in the reader's words. */
    val authorNameMissing: Boolean = false,
    val authorPhotoUrl: String? = null,
    val category: String = "other",
    val itemCount: Int = 0,
    val coverImageUrl: String? = null,
    val coverFocus: CoverFocusDto? = null,
    val previewImages: List<String> = emptyList(),
    val tierColors: List<String> = emptyList(),
    val updatedAt: Long = 0,
    val tiers: List<PublishedTierDto> = emptyList(),
    val items: List<PublishedItemDto> = emptyList(),
    val anonymous: Boolean = false,
    val topicId: String? = null,
    val topicName: String? = null,
    val rankingCount: Int = 0,
    val basedOn: BasedOnDto? = null,
    val mine: Boolean = false,
    val tierCounts: List<Int> = emptyList(),
    val viewerFollowsAuthor: Boolean? = null,
    val names: Map<String, String> = emptyMap(),
    /** Per locale, each text of the list as written mapped to how it reads there. */
    val translations: Map<String, Map<String, String>> = emptyMap(),
    val language: String? = null,
    /** A house list's cover credit; only the list's own page carries it. */
    val coverAttribution: CoverAttributionDto? = null,
    val listSource: ListSourceDto? = null,
    /** The list's revision; on an Update's refusal, the version to replace. */
    val revision: Long? = null,
    /** Read by its author: the list is their Update still waiting for staff. */
    val updateUnderReview: Boolean = false,
    val featured: Boolean = false,
    /** The Staff pick chip, on a person's list shown on the home page. */
    val staffPick: Boolean = false,
    /** Which cards have words to read; the words come by themselves. */
    val notes: NotedCardsDto? = null,
)

@Serializable
data class PublishListRequestDto(
    val title: String,
    val category: String,
    val coverImageUrl: String? = null,
    val coverPictureId: String? = null,
    /** Always sent, null for the centre: left out, the list keeps the focus it had for the same cover. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val coverFocus: CoverFocusDto? = null,
    /** The author's collage, web addresses only; a single cover above it wins when set. */
    val coverImageUrls: List<String> = emptyList(),
    val tiers: List<PublishedTierDto>,
    val items: List<PublishedItemDto>,
    /** One or the other: a topic the server knows, or a name it has not seen. */
    val topicId: String? = null,
    val newTopic: String? = null,
    /** Sent only as true, and never beside either of the two above: without it the server keeps the topic the list had. */
    val noTopic: Boolean = false,
    /** The board's own uid: publishing the same board again answers the list the first publish made. */
    val boardUid: String? = null,
    /** The published list the cards were taken from; the server decides whether this is a ranking of it. */
    val takenFrom: String? = null,
    val sourceVersion: Long? = null,
    /** On an Update, the list's revision this board last heard; a newer one is refused, nothing written. */
    val baseRevision: Long? = null,
    /** One per press of Update; the same press sent again carries the same, and is written once. */
    val updateKey: String? = null,
    /** The words its author shows others, apart from [items], which never carry any. */
    val notes: NotesRequestDto? = null,
)

@Serializable
data class PublicationKindDto(
    val kind: String,
    val listId: String? = null,
    val version: Long? = null,
    val basedOn: BasedOnDto? = null,
)

@Serializable
data class PublishedIdDto(
    val id: String,
    /** The topic the list was filed under, named by the server once a new one exists. */
    val topicId: String? = null,
    /** True when the server kept it as a ranking of [id] rather than as a list. */
    val ranking: Boolean = false,
    /** True when this board was out already: [id] is the list an earlier publish made, and nothing new was. */
    val existing: Boolean = false,
    /** True when the list was kept but starts out of the feed, held for a moderator; an "existing" answer may not carry it. */
    val underReview: Boolean = false,
    /** Pictures from other sites the server could not fetch or check in time, published without; absent when none. */
    val droppedPictures: Int = 0,
    /** True when a new list waits for approval before the feed; its link opens all the same. */
    val awaitingApproval: Boolean = false,
    /** True when this Update waits for staff; everybody else sees the list as it was meanwhile. */
    val updateUnderReview: Boolean = false,
    /** The list's revision now: the next baseRevision. */
    val revision: Long? = null,
    /** An Update's outcome: "updated", or "unchanged" when the list said this already and nothing was written. */
    val outcome: String? = null,
    /** Absent while the author has neither chosen nor hidden anything. */
    val notes: NotesAnswerDto? = null,
)

@Serializable
data class UpdateRefusedDto(
    val reason: String = "",
    val at: Long = 0,
)

@Serializable
data class ReportRequestDto(
    val reason: String,
    val note: String? = null,
)

/** `POST /lists/report`: whom or what of theirs, why, and the reporter's words. */
@Serializable
data class SubjectReportRequestDto(
    val target: ReportTargetDto,
    val reason: String,
    val note: String? = null,
)

@Serializable
data class ReportTargetDto(val kind: String, val uid: String? = null, val listId: String? = null, val code: String? = null)

@Serializable
data class BasedOnDto(
    val id: String,
    val title: String = "",
    /** Empty for an anonymous original, and on copies made before credits carried a uid. */
    val authorUid: String = "",
    /** Empty, or missing, for an anonymous original. */
    val authorName: String? = null,
)

@Serializable
data class RankingDto(
    val uid: String,
    val authorName: String = "",
    /** The author gave no name and [authorName] is the service's stand-in (PX21): shown in the reader's words. */
    val authorNameMissing: Boolean = false,
    val authorPhotoUrl: String? = null,
    val arrangement: List<Int?> = emptyList(),
    val tierLabels: List<String> = emptyList(),
    val updatedAtMs: Long = 0,
    val mine: Boolean = false,
    /** Empty for a placing kept before its order was. */
    val rows: List<List<Int>> = emptyList(),
    val isAuthor: Boolean = false,
    val likedByMe: Boolean = false,
    /** The reader's own cards, at N+k in [allRows]; absent when they added none. */
    val addedCards: List<PublishedItemDto> = emptyList(),
    val allRows: List<List<Int>> = emptyList(),
)

@Serializable
data class LikedDto(val likedByMe: Boolean = false)

/**
 * The tiers' cards left to right by item position, and the same as one entry
 * per item (a tier's position or null) for a server that does not read rows.
 * A server that does lets rows win.
 */
@Serializable
data class ShowRankingRequestDto(
    val arrangement: List<Int?>,
    val rows: List<List<Int>>,
    val tierLabels: List<String>,
    val version: Long? = null,
    /** Cards the reader added, at N+k in [rows]; absent when there are none. */
    val addedCards: List<PublishedItemDto>? = null,
)

@Serializable
data class ShownRankingDto(
    val uid: String,
    val authorName: String = "",
    /** The author gave no name and [authorName] is the service's stand-in (PX21): shown in the reader's words. */
    val authorNameMissing: Boolean = false,
    val authorPhotoUrl: String? = null,
    val arrangement: List<Int?> = emptyList(),
    val tierLabels: List<String> = emptyList(),
    val updatedAtMs: Long = 0,
    val created: Boolean = false,
    val rows: List<List<Int>> = emptyList(),
    val addedCards: List<PublishedItemDto> = emptyList(),
    val allRows: List<List<Int>> = emptyList(),
)

@Serializable
data class RankingsPageDto(
    val rankings: List<RankingDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class TopicHintDto(val topic: String = "", val word: String = "")

@Serializable
data class ApproveListRequestDto(val offHome: Boolean)
