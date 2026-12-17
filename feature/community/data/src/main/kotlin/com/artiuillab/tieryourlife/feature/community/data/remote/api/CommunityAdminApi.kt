package com.artiuillab.tieryourlife.feature.community.data.remote.api

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.QueryMap

/** The admin's Community tab (Proxy CONTRACT, The Community tab; Feed top). Staff only. */
internal interface CommunityAdminApi {
    @GET("lists/admin/feed-top")
    suspend fun featured(): FeaturedDto

    @PUT("lists/admin/feed-top")
    suspend fun saveFeatured(@Body body: FeaturedChoiceDto): FeaturedDto

    @PUT("lists/admin/marks/{id}")
    suspend fun setMarks(@Path("id") id: String, @Body body: MarksChangeDto): StaffRowDto

    @GET("lists/admin/kept-out")
    suspend fun keptOut(): StaffRowsDto

    @GET("lists/admin/list-stats")
    suspend fun listStats(@QueryMap query: Map<String, String>): ListStatsDto

    @GET("lists/admin/list-stats/{id}")
    suspend fun listStatsOf(@Path("id") id: String, @QueryMap query: Map<String, String>): StaffRowDto
}

@Serializable
internal data class MarksDto(
    val offNew: Boolean = false,
    val offHome: Boolean = false,
    val staffPick: Boolean = false,
    val houseShelf: Int? = null,
    val house: Boolean = false,
    val popularScore: Int? = null,
    val popularPlace: Int? = null,
)

@Serializable
internal data class FeaturedEntryDto(
    val id: String,
    val untilMs: Long? = null,
    val active: Boolean = true,
    val shown: Boolean = true,
    val list: PublishedListSummaryDto? = null,
    val marks: MarksDto? = null,
)

@Serializable
internal data class FeaturedDto(val max: Int = 3, val lists: List<FeaturedEntryDto> = emptyList())

@Serializable
internal data class FeaturedChoiceDto(val lists: List<FeaturedPickDto>)

/** `untilMs` null is «No end», and is sent as null. */
@Serializable
internal data class FeaturedPickDto(val id: String, val untilMs: Long?)

/** Only the marks sent change; the others stay out of the body. */
@Serializable
internal data class MarksChangeDto(
    val offNew: Boolean? = null,
    val offHome: Boolean? = null,
    val staffPick: Boolean? = null,
)

@Serializable
internal data class PreviousFiguresDto(val opened: Int = 0, val took: Int = 0)

/**
 * StaffListRow, and on List stats its Figures and `inNew`/`featured` beside
 * it, and on a list's own page its days.
 */
@Serializable
internal data class StaffRowDto(
    val id: String,
    val title: String = "",
    val withdrawn: Boolean = false,
    val list: PublishedListSummaryDto? = null,
    val house: Boolean = false,
    val offNew: Boolean = false,
    val offHome: Boolean = false,
    val staffPick: Boolean = false,
    val houseShelf: Int? = null,
    val popularScore: Int? = null,
    val popularPlace: Int? = null,
    val publishedAt: Long? = null,
    val opened: Int = 0,
    val took: Int = 0,
    val rankings: Int = 0,
    val share: Double? = null,
    val fromNew: Int = 0,
    val fromFeatured: Int = 0,
    val previous: PreviousFiguresDto? = null,
    /** A number, "new", or null. */
    val placeChange: JsonElement? = null,
    val inNew: Boolean = false,
    val featured: Boolean = false,
    val days: List<ListDayDto> = emptyList(),
)

@Serializable
internal data class StaffRowsDto(val lists: List<StaffRowDto> = emptyList())

@Serializable
internal data class StatsSummaryDto(
    val publishedByPeople: Int = 0,
    val passedIntoNew: Int = 0,
    val authors: Int = 0,
    val openedPeople: Int = 0,
    val openedHouse: Int = 0,
    val listsTaken: Int = 0,
    val lists: Int = 0,
    val openedFromNew: Int = 0,
    val openedFromFeatured: Int = 0,
)

@Serializable
internal data class ListStatsDto(
    val summary: StatsSummaryDto = StatsSummaryDto(),
    val previousSummary: StatsSummaryDto? = null,
    val total: Int = 0,
    val lists: List<StaffRowDto> = emptyList(),
    val nextOffset: Int? = null,
)

@Serializable
internal data class ListDayDto(
    val day: String = "",
    val opened: Int = 0,
    val took: Int = 0,
    val inNew: Boolean = false,
    val featured: Boolean = false,
    val estimated: Boolean = false,
)
