package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityAdminApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedChoiceDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.FeaturedPickDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListStatsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.MarksChangeDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.StaffRowDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.StaffRowsDto
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PlaceChange
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsWho
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** Proxy CONTRACT, The Community tab: the top of the feed, a list's marks, and List stats. */
class CommunityAdminTest {

    private val top = """
        {"max":3,"updatedAtMs":5,"lists":[
          {"id":"a","untilMs":1765000000000,"active":true,"shown":true,
           "list":{"id":"a","title":"Birds","authorName":"Mia","itemCount":15,"updatedAt":1,"staffPick":true},
           "marks":{"offNew":false,"offHome":false,"staffPick":true,"houseShelf":null,"house":false,"popularScore":12,"popularPlace":3}},
          {"id":"b","untilMs":null,"active":true,"shown":false,"list":null,"marks":null}]}
    """.trimIndent()

    private val stats = """
        {"period":{"from":"2026-11-17","to":"2026-12-16"},"previous":{"from":"2026-10-18","to":"2026-11-16"},
         "summary":{"publishedByPeople":8,"passedIntoNew":5,"authors":4,"openedPeople":120,"openedHouse":64,
                    "listsTaken":23,"lists":261,"openedFromNew":30,"openedFromFeatured":12},
         "previousSummary":{"publishedByPeople":6,"passedIntoNew":3,"authors":2,"openedPeople":90,"openedHouse":40,
                    "listsTaken":20,"lists":250,"openedFromNew":20,"openedFromFeatured":9},
         "total":2,"nextOffset":null,"score":{},"countedFrom":"2026-12-01",
         "lists":[
          {"id":"a","title":"Birds","withdrawn":false,"list":{"id":"a","title":"Birds","authorName":"Mia","itemCount":15,"updatedAt":1},
           "house":false,"offNew":false,"offHome":false,"staffPick":false,"houseShelf":null,"popularScore":40,"popularPlace":1,
           "publishedAt":1764000000000,"opened":82,"took":10,"rankings":2,"share":0.146,"fromNew":30,"fromFeatured":0,
           "previous":{"opened":0,"took":0,"rankings":0,"share":null,"place":14},"placeChange":13,"inNew":true,"featured":false},
          {"id":"c","title":"Beer","withdrawn":false,"list":null,"house":false,"offNew":true,"offHome":true,"staffPick":false,
           "houseShelf":null,"popularScore":0,"popularPlace":null,"publishedAt":null,"opened":12,"took":1,"rankings":0,
           "share":null,"fromNew":0,"fromFeatured":0,"previous":null,"placeChange":"new","inNew":false,"featured":false}]}
    """.trimIndent()

    @Test
    fun `the top of the feed says each list's end, whether people see it, and its marks`() = runBlocking {
        val admin = RetrofitCommunityAdmin(Api(featured = networkJson.decodeFromString(FeaturedDto.serializer(), top)))

        val lists = admin.featured().getOrThrow()

        assertEquals(3, lists.max)
        val (first, second) = lists.entries
        assertEquals(1765000000000L, first.untilMillis)
        assertTrue(first.list!!.staffPick)
        assertEquals(3, first.marks!!.popularPlace)
        assertNull(second.untilMillis)
        assertFalse(second.shown)
    }

    @Test
    fun `a save sends each list with its end, and no end as null`() = runBlocking {
        val api = Api(featured = FeaturedDto())
        RetrofitCommunityAdmin(api).saveFeatured(listOf("a" to 9L, "b" to null)).getOrThrow()

        assertEquals(FeaturedChoiceDto(listOf(FeaturedPickDto("a", 9L), FeaturedPickDto("b", null))), api.saved)
        assertEquals("""{"lists":[{"id":"a","untilMs":9},{"id":"b","untilMs":null}]}""", networkJson.encodeToString(FeaturedChoiceDto.serializer(), api.saved!!))
    }

    @Test
    fun `the server's refusals of the top are told apart`() = runBlocking {
        val api = Api(featured = FeaturedDto())
        val admin = RetrofitCommunityAdmin(api)
        val cases = listOf(
            refusal(409, "FEED_TOP_FULL") to FeaturedRefusal.Full,
            refusal(409, "NOT_SHOWN") to FeaturedRefusal.NotShown,
            refusal(409, "OFF_HOME") to FeaturedRefusal.OffHome,
            refusal(403, "NOT_YOURS") to FeaturedRefusal.OwnerOnly,
            refusal(500, null) to FeaturedRefusal.Failed,
        )
        cases.forEach { (failure, why) ->
            api.failure = failure
            assertEquals(why, (admin.featured().exceptionOrNull() as FeaturedRefused).why)
        }
    }

    @Test
    fun `a mark sends only what changes, and a refusal keeps its code`() = runBlocking {
        val api = Api(row = networkJson.decodeFromString(StaffRowDto.serializer(), """{"id":"a","title":"Birds","offHome":true}"""))
        val admin = RetrofitCommunityAdmin(api)

        val row = admin.setMarks("a", MarksChange(offHome = true)).getOrThrow()

        assertTrue(row.marks.offHome)
        assertEquals("a" to MarksChangeDto(offHome = true), api.marked)
        assertEquals("""{"offHome":true}""", networkJson.encodeToString(MarksChangeDto.serializer(), api.marked!!.second))
        api.failure = refusal(409, "HOUSE_LIST")
        assertEquals("HOUSE_LIST", (admin.setMarks("a", MarksChange(staffPick = true)).exceptionOrNull() as MarksRefused).code)
    }

    @Test
    fun `List stats reads the summary, each list's figures and how its place moved`() = runBlocking {
        val api = Api(stats = networkJson.decodeFromString(ListStatsDto.serializer(), stats))
        val page = RetrofitCommunityAdmin(api).listStats(StatsQuery()).getOrThrow()

        assertEquals(8, page.summary.publishedByPeople)
        assertEquals(6, page.previous!!.publishedByPeople)
        val (birds, beer) = page.rows
        assertEquals(82, birds.figures.opened)
        assertEquals(0.146, birds.figures.share!!, 0.0)
        assertEquals(PlaceChange.Moved(13), birds.figures.placeChange)
        assertTrue(birds.inNew)
        assertEquals(PlaceChange.New, beer.figures.placeChange)
        assertTrue(beer.row.marks.offHome)
        assertNull(beer.figures.share)
        assertNull(page.nextOffset)
    }

    @Test
    fun `a query names its period, who, sort and page as the server reads them`() {
        val query = StatsQuery(period = StatsPeriod.Week, who = StatsWho.House, sort = StatsSort.Took, descending = false, offset = 50)
        assertEquals(
            mapOf("period" to "7", "who" to "house", "sort" to "took", "order" to "asc", "offset" to "50", "limit" to "50"),
            query.toWire(),
        )
        assertEquals(mapOf("period" to "all"), StatsPeriod.AllTime.toWire())
        assertEquals(mapOf("from" to "2026-12-01", "to" to "2026-12-10"), StatsPeriod.Between("2026-12-01", "2026-12-10").toWire())
    }

    @Test
    fun `a section and a label go only when chosen`() {
        val query = StatsQuery(section = "birds", mark = StatsMark.Featured)

        assertEquals("birds", query.toWire()["section"])
        assertEquals("featured", query.toWire()["mark"])
        assertFalse("section" in StatsQuery().toWire() || "mark" in StatsQuery().toWire())
    }

    @Test
    fun `a place change that is neither a number nor new says nothing`() {
        assertEquals(PlaceChange.Unknown, placeChangeOf(null))
        assertEquals(PlaceChange.Unknown, placeChangeOf(JsonPrimitive("later")))
        assertEquals(PlaceChange.Moved(-2), placeChangeOf(JsonPrimitive(-2)))
    }

    @Test
    fun `a list's page has its ninety days, and the lists kept out come as rows`() = runBlocking {
        val detail = """{"id":"a","title":"Birds","opened":5,"days":[{"day":"2026-12-16","opened":3,"took":1,"inNew":true,"featured":false,"estimated":true}]}"""
        val api = Api(
            row = networkJson.decodeFromString(StaffRowDto.serializer(), detail),
            kept = StaffRowsDto(listOf(networkJson.decodeFromString(StaffRowDto.serializer(), """{"id":"c","title":"Beer","offNew":true}"""))),
        )
        val admin = RetrofitCommunityAdmin(api)

        val page = admin.listStatsOf("a", StatsPeriod.Month).getOrThrow()
        assertEquals(5, page.figures.opened)
        val day = page.days.single()
        assertTrue(day.inNew && day.estimated)
        assertEquals(mapOf("period" to "30"), api.detailQuery)
        assertTrue(admin.keptOut().getOrThrow().single().marks.offNew)
    }

    private fun refusal(status: Int, code: String?): HttpException {
        val body = code?.let { """{"code":"$it"}""" } ?: "{}"
        return HttpException(Response.error<Any>(status, body.toResponseBody("application/json".toMediaType())))
    }

    private class Api(
        private val featured: FeaturedDto = FeaturedDto(),
        private val row: StaffRowDto = StaffRowDto(id = "x", title = "x"),
        private val stats: ListStatsDto? = null,
        private val kept: StaffRowsDto = StaffRowsDto(),
    ) : CommunityAdminApi {
        var failure: Throwable? = null
        var saved: FeaturedChoiceDto? = null
        var marked: Pair<String, MarksChangeDto>? = null
        var detailQuery: Map<String, String>? = null

        private fun <T> answer(value: T): T = failure?.let { throw it } ?: value

        override suspend fun featured(): FeaturedDto = answer(featured)

        override suspend fun saveFeatured(body: FeaturedChoiceDto): FeaturedDto {
            saved = body
            return answer(featured)
        }

        override suspend fun setMarks(id: String, body: MarksChangeDto): StaffRowDto {
            marked = id to body
            return answer(row)
        }

        override suspend fun keptOut(): StaffRowsDto = answer(kept)

        override suspend fun listStats(query: Map<String, String>): ListStatsDto = answer(stats!!)

        override suspend fun listStatsOf(id: String, query: Map<String, String>): StaffRowDto {
            detailQuery = query
            return answer(row)
        }
    }
}
