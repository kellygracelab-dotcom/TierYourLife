package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityAdminApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedChoiceDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedPickDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListStatsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.MarksChangeDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.MarksDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.StaffRowDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.StatsSummaryDto
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyCode
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.ListDay
import com.artiuillab.tieryourlife.feature.community.domain.model.ListFigures
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsDetail
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsRow
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PlaceChange
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import retrofit2.HttpException
import java.net.HttpURLConnection
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RetrofitCommunityAdmin @Inject constructor(private val api: CommunityAdminApi) : CommunityAdmin {

    override suspend fun featured(): Result<FeaturedLists> = featuredCall { api.featured() }

    override suspend fun saveFeatured(entries: List<Pair<String, Long?>>): Result<FeaturedLists> =
        featuredCall { api.saveFeatured(FeaturedChoiceDto(entries.map { (id, until) -> FeaturedPickDto(id, until) })) }

    override suspend fun setMarks(id: String, change: MarksChange): Result<StaffListRow> = runSuspendCatching {
        try {
            api.setMarks(id, MarksChangeDto(change.offNew, change.offHome, change.staffPick)).toRow()
        } catch (refused: HttpException) {
            throw refused.proxyCode()?.let(::MarksRefused) ?: refused
        }
    }

    override suspend fun keptOut(): Result<List<StaffListRow>> = runSuspendCatching { api.keptOut().lists.map { it.toRow() } }

    override suspend fun listStats(query: StatsQuery): Result<ListStatsPage> = runSuspendCatching {
        api.listStats(query.toWire()).toPage()
    }

    override suspend fun listStatsOf(id: String, period: StatsPeriod): Result<ListStatsDetail> = runSuspendCatching {
        api.listStatsOf(id, period.toWire()).let { row ->
            ListStatsDetail(
                row = row.toRow(),
                figures = row.toFigures(),
                days = row.days.map { ListDay(it.day, it.opened, it.took, it.inNew, it.featured, it.estimated) },
            )
        }
    }

    private suspend fun featuredCall(call: suspend () -> FeaturedDto): Result<FeaturedLists> = runSuspendCatching {
        try {
            call().toDomain()
        } catch (refused: HttpException) {
            throw FeaturedRefused(featuredRefusal(refused.code(), refused.proxyCode()), refused)
        }
    }
}

internal fun featuredRefusal(status: Int, code: String?): FeaturedRefusal = when {
    code == "FEED_TOP_FULL" -> FeaturedRefusal.Full
    code == "NOT_SHOWN" -> FeaturedRefusal.NotShown
    code == "OFF_HOME" -> FeaturedRefusal.OffHome
    status == HttpURLConnection.HTTP_FORBIDDEN -> FeaturedRefusal.OwnerOnly
    else -> FeaturedRefusal.Failed
}

internal fun FeaturedDto.toDomain() = FeaturedLists(
    max = max,
    entries = lists.map {
        FeaturedEntry(it.id, it.untilMs, it.active, it.shown, it.list?.toSummary(), it.marks?.toDomain())
    },
)

internal fun MarksDto.toDomain() = ListMarks(offNew, offHome, staffPick, houseShelf, house, popularScore, popularPlace)

internal fun StaffRowDto.toRow() = StaffListRow(
    id = id,
    title = title,
    withdrawn = withdrawn,
    list = list?.toSummary(),
    marks = ListMarks(offNew, offHome, staffPick, houseShelf, house, popularScore, popularPlace),
    publishedAtMillis = publishedAt,
)

internal fun StaffRowDto.toFigures() = ListFigures(
    opened = opened,
    took = took,
    rankings = rankings,
    share = share,
    fromNew = fromNew,
    fromFeatured = fromFeatured,
    previousOpened = previous?.opened,
    previousTook = previous?.took,
    placeChange = placeChangeOf(placeChange),
)

internal fun placeChangeOf(raw: JsonElement?): PlaceChange {
    val value = raw as? JsonPrimitive ?: return PlaceChange.Unknown
    if (value.isString) return if (value.content == "new") PlaceChange.New else PlaceChange.Unknown
    return value.intOrNull?.let(PlaceChange::Moved) ?: PlaceChange.Unknown
}

private fun StatsSummaryDto.toDomain() = StatsSummary(
    publishedByPeople, passedIntoNew, authors, openedPeople, openedHouse, listsTaken, lists, openedFromNew, openedFromFeatured,
)

internal fun ListStatsDto.toPage() = ListStatsPage(
    summary = summary.toDomain(),
    previous = previousSummary?.toDomain(),
    total = total,
    rows = lists.map { ListStatsRow(it.toRow(), it.toFigures(), it.inNew, it.featured) },
    nextOffset = nextOffset,
)

internal fun StatsPeriod.toWire(): Map<String, String> = when (this) {
    is StatsPeriod.Days -> mapOf("period" to days.toString())
    StatsPeriod.AllTime -> mapOf("period" to "all")
    is StatsPeriod.Between -> mapOf("from" to from, "to" to to)
}

internal fun StatsQuery.toWire(): Map<String, String> = period.toWire() + mapOf(
    "who" to who.wire,
    "sort" to sort.wire,
    "order" to if (descending) "desc" else "asc",
    "offset" to offset.toString(),
    "limit" to PAGE.toString(),
) + listOfNotNull(section?.let { "section" to it }, mark?.let { "mark" to it.wire })

private const val PAGE = 50
