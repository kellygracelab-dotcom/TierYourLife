package com.artiuillab.tieryourlife.feature.community.data.remote.dto

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import kotlinx.serialization.Serializable

@Serializable
data class ModerationReportDto(
    val listId: String,
    val listTitle: String = "",
    val authorName: String = "",
    val authorUid: String? = null,
    val authorPhotoUrl: String? = null,
    val coverImageUrl: String? = null,
    /** Absent from older proxies. */
    val anonymous: Boolean = false,
    /** Newest first. One per person who complained. */
    val reasons: List<String> = emptyList(),
    val notes: List<String> = emptyList(),
    val reportCount: Int = 0,
    val newestAtMs: Long = 0,
    /** Out of the feed while it waits to be looked at. */
    val hidden: Boolean = false,
    /** Looked at once and kept, so later complaints no longer hide it. */
    val reviewed: Boolean = false,
    val noteCards: Int = 0,
)

/** GET lists/admin/counts. Fields after the first two came later; an older proxy leaves them out. */
@Serializable
data class AdminCountsDto(
    val reports: Int = 0,
    val proposals: Int = 0,
    val awaitingApproval: Int = 0,
    val updatesAwaiting: Int = 0,
    val subjectReports: Int = 0,
    /** "owner" or "moderator" (Proxy e786a18). */
    val role: String? = null,
)

fun AdminCountsDto.toAdminCounts() = AdminCounts(reports, proposals, awaitingApproval, updatesAwaiting, subjectReports, owner = role == "owner")

@Serializable
data class ModerationQueueDto(
    val reports: List<ModerationReportDto> = emptyList(),
)

/** Where a picture of somebody's own ended up once it was made a face. */
@Serializable
data class FaceDto(val url: String)

/**
 * What a takedown asks for. Null bans nobody, which is what taking down a
 * list without judging its author means.
 */
@Serializable
data class TakeDownRequestDto(val ban: String? = null)
