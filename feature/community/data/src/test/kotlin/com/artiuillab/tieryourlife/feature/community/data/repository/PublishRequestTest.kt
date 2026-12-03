package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.CoverFocusDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedAttributionDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedItemDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedTierDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toFocus
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toJson
import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What leaves the phone when a board is published, and what a published list becomes on the way back. */
class PublishRequestTest {

    private object Pictures : OwnPictures {
        override fun pictureIdOf(imageUrl: String?): String? =
            imageUrl?.takeIf { it.startsWith("file://") }?.substringAfterLast('/')

        override suspend fun sendNow(pictureIds: List<String>): Set<String> = pictureIds.toSet()
    }

    private val poster = "https://image.tmdb.org/t/p/w500/poster.jpg"

    private fun tier(id: Long, label: String, vararg items: TierItem, pool: Boolean = false) =
        Tier(id = id, label = label, colorLight = "#111111", colorDark = "#EEEEEE", items = items.toList(), isPool = pool)

    private val board = TierList(
        id = 1,
        title = "Films",
        category = ListCategory.FilmTv.id,
        coverImageUrl = "file:///pictures/cover-1",
        tiers = listOf(
            tier(10, "S", TierItem(1, "Alien", poster)),
            tier(20, "A", TierItem(2, "Heat", "file:///pictures/photo-2")),
            tier(30, "Pool", TierItem(3, "Up", "file:///pictures/photo-3"), pool = true),
        ),
    )

    @Test
    fun `a moved cover goes out with its focus, a centred one as an explicit null`() {
        val moved = board.copy(coverFocus = CoverFocus(0.5f, 0.15f, 2f)).toRequest(Pictures, uploaded = setOf("cover-1"))
        val centred = networkJson.encodeToJsonElement(PublishListRequestDto.serializer(), board.toRequest(Pictures, uploaded = setOf("cover-1")))

        assertEquals(CoverFocusDto(0.5f, 0.15f, 2f), moved.coverFocus)
        assertEquals(JsonNull, centred.jsonObject["coverFocus"])
    }

    @Test
    fun `a moved card goes out with its focus, the rest as an explicit null`() {
        val moved = board.copy(
            tiers = listOf(
                tier(
                    10, "S",
                    TierItem(1, "Alien", poster, focus = CoverFocus(0.3f, 0.15f, 2f)),
                    TierItem(2, "Heat", poster),
                    TierItem(3, "Up", null, focus = CoverFocus(0.3f, 0.15f, 2f)),
                ),
            ),
        )

        val body = networkJson.encodeToJsonElement(PublishListRequestDto.serializer(), moved.toRequest(Pictures, uploaded = emptySet())).jsonObject
        val items = body.getValue("items").jsonArray.map { it.jsonObject }

        assertEquals(CoverFocus(0.3f, 0.15f, 2f), items[0]["pictureFocus"].toFocus())
        assertEquals(JsonNull, items[1]["pictureFocus"])
        assertEquals("a card without a picture has no part to show", JsonNull, items[2]["pictureFocus"])
    }

    @Test
    fun `a card's focus comes back on the list and stays through the kept copy`() {
        val focus = CoverFocus(0.3f, 0.15f, 2f).toJson()
        val published = PublishedListDto(
            id = "p1",
            title = "Films",
            authorName = "Ann",
            items = listOf(PublishedItemDto("Alien", poster, pictureFocus = focus), PublishedItemDto("Heat", poster), PublishedItemDto("Up", pictureFocus = focus)),
        ).toDomain()

        val expected = listOf(CoverFocus(0.3f, 0.15f, 2f), null, null)
        assertEquals(expected, published.items.map { it.focus })
        assertEquals(expected, published.toDto().toDomain().items.map { it.focus })
    }

    @Test
    fun `a feed collage cuts each picture by its first card's focus, and a kept page keeps it`() {
        val kiwi = "https://i/kiwi.jpg"
        val summary = PublishedListSummaryDto(
            id = "l1", title = "Fruit", authorName = "a", itemCount = 4,
            previewImages = listOf(poster, kiwi, "null", poster),
            previewFocus = listOf(CoverFocusDto(0.3f, 0.15f, 2f), null, CoverFocusDto(0.1f, 0.1f, 1f), CoverFocusDto(0.9f, 0.9f, 1f)),
        ).toSummary()

        assertEquals(mapOf(poster to CoverFocus(0.3f, 0.15f, 2f)), summary.previewFocus)
        assertEquals(summary, summary.toDto().toSummary())
        assertEquals(emptyMap<String, CoverFocus>(), PublishedListSummaryDto(id = "l2", title = "T", authorName = "a", itemCount = 1, previewImages = listOf(kiwi)).toSummary().previewFocus)
    }

    @Test
    fun `a focus does not go out with a cover that did not`() {
        val request = board.copy(coverFocus = CoverFocus(0.5f, 0.15f, 2f)).toRequest(Pictures, uploaded = emptySet())

        assertNull(request.coverFocus)
    }

    @Test
    fun `a list's focus comes back with its cover`() {
        val summary = PublishedListSummaryDto(
            id = "l1", title = "Films", authorName = "a", itemCount = 1,
            coverImageUrl = poster, coverFocus = CoverFocusDto(0.25f, 0.8f, 2.75f),
        ).toSummary()

        assertEquals(CoverFocus(0.25f, 0.8f, 2.75f), summary.coverFocus)
    }

    @Test
    fun `the pool is not published as a tier`() {
        val request = board.toRequest(Pictures, uploaded = setOf("photo-2", "photo-3", "cover-1"))

        assertEquals(listOf("S", "A"), request.tiers.map { it.label })
    }

    @Test
    fun `each card names its tier among the published ones, and a pool card names none`() {
        val request = board.toRequest(Pictures, uploaded = setOf("photo-2", "photo-3", "cover-1"))

        assertEquals(listOf(0, 1, null), request.items.map { it.tierIndex })
    }

    @Test
    fun `a poster travels by address and an own photo by name`() {
        val request = board.toRequest(Pictures, uploaded = setOf("photo-2", "photo-3", "cover-1"))

        val alien = request.items[0]
        val heat = request.items[1]
        assertEquals(poster, alien.imageUrl)
        assertNull(alien.pictureId)
        assertNull(heat.imageUrl)
        assertEquals("photo-2", heat.pictureId)
        assertEquals("cover-1", request.coverPictureId)
        assertNull(request.coverImageUrl)
    }

    @Test
    fun `a photo that did not upload is left unnamed rather than named and missing`() {
        val request = board.toRequest(Pictures, uploaded = setOf("photo-3"))

        assertNull(request.items[1].pictureId)
        assertNull(request.coverPictureId)
    }

    @Test
    fun `a chosen collage travels by its web addresses`() {
        val collage = listOf(poster, "https://example.test/b.jpg")
        val request = board.copy(coverImageUrl = null, coverImageUrls = collage).toRequest(Pictures, uploaded = emptySet())

        assertEquals(collage, request.coverImageUrls)
        assertNull(request.coverImageUrl)
    }

    // The server decides whether the same cards make this a ranking of that list; the phone only says where they came from.
    @Test
    fun `a copy names the list it was taken from`() {
        val request = board.copy(takenFrom = "src-1").toRequest(Pictures, uploaded = emptySet())

        assertEquals("src-1", request.takenFrom)
        assertNull(board.toRequest(Pictures, uploaded = emptySet()).takenFrom)
    }

    // Codex AD07: an Update says which revision of our own list it replaces; the source's version stays its own field.
    @Test
    fun `an Update names the revision it replaces, a new publication none`() {
        val update = board.copy(publishedId = "p1", publishedRevision = 4, takenFrom = "src-1", originVersion = 900).toRequest(Pictures, uploaded = emptySet())

        assertEquals(4L, update.baseRevision)
        assertEquals(900L, update.sourceVersion)
        assertNull(board.copy(publishedRevision = 4).toRequest(Pictures, uploaded = emptySet()).baseRevision)
        assertNull(board.copy(publishedId = "p1").toRequest(Pictures, uploaded = emptySet()).baseRevision)
    }

    // Danylo 16.11: no more anonymous publishing. Left out, the server keeps an old anonymous list so and names a new one.
    @Test
    fun `whether a list goes out anonymously is never said, not even for one that was`() {
        val sent = networkJson.parseToJsonElement(
            networkJson.encodeToString(PublishListRequestDto.serializer(), board.copy(anonymous = true).toRequest(Pictures, uploaded = emptySet())),
        ).jsonObject

        assertFalse("anonymous" in sent)
    }

    @Test
    fun `an anonymous original is credited to nobody, and a missing name reads as none`() {
        val json = """{"id":"p1","title":"T","authorName":"A","basedOn":{"id":"src","title":"Films","authorUid":"","authorName":null}}"""

        val basedOn = networkJson.decodeFromString(PublishedListDto.serializer(), json).toDomain().summary.basedOn

        assertEquals(BasedOn(id = "src", title = "Films", authorName = "", authorUid = ""), basedOn)
    }

    @Test
    fun `a named original keeps its author and their uid`() {
        val json = """{"id":"p1","title":"T","authorName":"A","basedOn":{"id":"src","title":"Films","authorUid":"u-7","authorName":"Olena"}}"""

        val basedOn = networkJson.decodeFromString(PublishedListDto.serializer(), json).toDomain().summary.basedOn

        assertEquals(BasedOn(id = "src", title = "Films", authorName = "Olena", authorUid = "u-7"), basedOn)
    }

    @Test
    fun `a credited picture is credited in the feed, and an uncredited one sends no key`() {
        val credited = board.copy(
            tiers = listOf(tier(10, "S", TierItem(1, "Red fox", poster, credit = "© Jane Doe, CC BY"), TierItem(2, "Badger", poster))),
        )

        val body = networkJson.parseToJsonElement(
            networkJson.encodeToString(PublishListRequestDto.serializer(), credited.toRequest(Pictures, uploaded = emptySet())),
        ).jsonObject
        val items = body.getValue("items").jsonArray.map { it.jsonObject }

        assertEquals(JsonPrimitive("© Jane Doe, CC BY"), items[0]["credit"])
        assertFalse("credit" in items[1])
    }

    // What an opened list is kept as reads back through the same mapping, so a credit must survive both ways.
    @Test
    fun `a published list's credits come back, and stay through the copy kept of it`() {
        val dto = PublishedListDto(
            id = "p1",
            title = "Animals",
            authorName = "Ann",
            items = listOf(PublishedItemDto("Red fox", poster, credit = "© Jane Doe, CC BY"), PublishedItemDto("Badger", null)),
        )

        val published = dto.toDomain()

        assertEquals(listOf("© Jane Doe, CC BY", null), published.items.map { it.credit })
        assertEquals(listOf("© Jane Doe, CC BY", null), published.toDto().toDomain().items.map { it.credit })
    }

    // The server reads only link and originalUrl of what is sent; a copy of ours goes back with the address it was made from.
    @Test
    fun `a card's attribution goes out with it, and comes back on the list and its kept copy`() {
        val copy = PictureAttribution(
            source = "wikimedia",
            author = "Jane Doe",
            license = "CC BY-SA 4.0",
            link = "https://commons.wikimedia.org/wiki/File:Fox.jpg",
            originalUrl = "https://upload.wikimedia.org/fox.jpg",
        )
        val attributed = board.copy(tiers = listOf(tier(10, "S", TierItem(1, "Red fox", poster, attribution = copy), TierItem(2, "Badger", poster))))

        val body = networkJson.parseToJsonElement(
            networkJson.encodeToString(PublishListRequestDto.serializer(), attributed.toRequest(Pictures, uploaded = emptySet())),
        ).jsonObject
        val items = body.getValue("items").jsonArray.map { it.jsonObject }
        assertEquals(JsonPrimitive("https://upload.wikimedia.org/fox.jpg"), items[0].getValue("attribution").jsonObject["originalUrl"])
        assertFalse("attribution" in items[1])

        val published = PublishedListDto(
            id = "p1",
            title = "Animals",
            authorName = "Ann",
            items = listOf(PublishedItemDto("Red fox", poster, attribution = PublishedAttributionDto("tmdb", link = "https://www.themoviedb.org/movie/1"))),
        ).toDomain()
        val expected = listOf(PictureAttribution("tmdb", link = "https://www.themoviedb.org/movie/1"))
        assertEquals(expected, published.items.map { it.attribution })
        assertEquals(expected, published.toDto().toDomain().items.map { it.attribution })
    }

    @Test
    fun `a board without a category is published as other`() {
        val request = board.copy(category = null).toRequest(Pictures, uploaded = emptySet())

        assertEquals(ListCategory.Other.id, request.category)
    }

    @Test
    fun `the pool goes out in the order its owner put it in`() {
        val pool = listOf(TierItem(7, "Up", null), TierItem(5, "Dune", null), TierItem(6, "Heat", null))
        val reordered = board.copy(tiers = board.tiers.dropLast(1) + tier(30, "Pool", *pool.toTypedArray(), pool = true))

        val request = reordered.toRequest(Pictures, uploaded = emptySet())

        assertEquals(listOf("Up", "Dune", "Heat"), request.items.filter { it.tierIndex == null }.map { it.title })
    }

    @Test
    fun `a published list comes back with its tiers, cards and the author's arrangement`() {
        val dto = PublishedListDto(
            id = "p1",
            title = "Films",
            authorName = "Ann",
            category = "film_tv",
            tiers = listOf(PublishedTierDto("S", null, "#111111", "#EEEEEE"), PublishedTierDto("A", "Good", "#222222", "#DDDDDD")),
            items = listOf(
                PublishedItemDto("Alien", poster, tierIndex = 1),
                PublishedItemDto("Up", null, tierIndex = null),
            ),
        )

        val published = dto.toDomain()

        assertEquals(listOf("S", "A"), published.tiers.map { it.label })
        assertEquals("Good", published.tiers[1].caption)
        assertEquals(listOf("Alien", "Up"), published.items.map { it.title })
        assertEquals(listOf(1, null), published.arrangement)
        assertEquals(ListCategory.FilmTv.id, published.summary.category)
    }

    @Test
    fun `a section this app has not heard of keeps its id, for the section list to name later`() {
        val dto = PublishedListDto(id = "p1", title = "T", authorName = "A", category = "street-food")

        assertEquals("street-food", dto.toDomain().summary.category)
    }

    @Test
    fun `a list filed nowhere reads as other`() {
        val dto = PublishedListDto(id = "p1", title = "T", authorName = "A", category = " ")

        assertEquals(ListCategory.Other.id, dto.toDomain().summary.category)
    }

    @Test
    fun `a board in somebody's section is published under that section`() {
        assertEquals("street-food", board.copy(category = "street-food").toRequest(Pictures, uploaded = emptySet()).category)
    }

    @Test
    fun `a known topic travels by id, a new one by name, never both`() {
        val known = board.copy(topicId = "t1", topicName = "Oscars", newTopicName = "stale draft").toRequest(Pictures, uploaded = emptySet())
        assertEquals("t1", known.topicId)
        assertNull(known.newTopic)

        val fresh = board.copy(newTopicName = "Oscars 2025").toRequest(Pictures, uploaded = emptySet())
        assertNull(fresh.topicId)
        assertEquals("Oscars 2025", fresh.newTopic)
    }

    private fun body(list: TierList) = networkJson.parseToJsonElement(
        networkJson.encodeToString(PublishListRequestDto.serializer(), list.toRequest(Pictures, uploaded = emptySet())),
    ).jsonObject

    // The author took it off: without noTopic the server would keep it while the section stays the same.
    @Test
    fun `a topic the author took off is said to be off, and nothing else about topics goes`() {
        val off = body(board.copy(publishedId = "p1", topicTakenOff = true))

        assertEquals(JsonPrimitive(true), off["noTopic"])
        assertFalse("topicId" in off)
        assertFalse("newTopic" in off)
    }

    // A moderator may have moved the list into a topic since; a board that knows of none must not undo that.
    @Test
    fun `a board that knows of no topic says nothing about one`() {
        val none = body(board.copy(publishedId = "p1"))

        assertFalse("noTopic" in none)
        assertFalse("topicId" in none)
        assertFalse("newTopic" in none)
    }

    @Test
    fun `a board with a topic, known or new, sends no noTopic at all`() {
        val known = body(board.copy(topicId = "t1", topicName = "Oscars"))
        val fresh = body(board.copy(newTopicName = "Oscars 2025"))

        assertEquals(JsonPrimitive("t1"), known["topicId"])
        assertFalse("noTopic" in known)
        assertEquals(JsonPrimitive("Oscars 2025"), fresh["newTopic"])
        assertFalse("noTopic" in fresh)
    }

    @Test
    fun `the board's uid goes with every publish, trimmed`() {
        assertEquals(JsonPrimitive("b-123"), body(board.copy(uid = " b-123 "))["boardUid"])
        assertEquals(JsonPrimitive("b-123"), body(board.copy(uid = "b-123", publishedId = "p1"))["boardUid"])
    }

    @Test
    fun `a uid the server would refuse is left out rather than sent`() {
        assertFalse("boardUid" in body(board.copy(uid = " ")))
        assertFalse("boardUid" in body(board.copy(uid = "x".repeat(101))))
        assertEquals(JsonPrimitive("x".repeat(100)), body(board.copy(uid = "x".repeat(100)))["boardUid"])
    }

    private val ownPhoto = "https://firebasestorage.googleapis.com/v0/b/app.appspot.com/o/users%2Fuid-anna%2Fpictures%2Fphoto-2?alt=media&token=t"

    // The website keeps a cover from the person's own photo by its private address, which names their account.
    @Test
    fun `a cover the website chose from an own photo goes by name, never by its private address`() {
        val request = board.copy(coverImageUrl = ownPhoto, coverImageUrls = listOf(ownPhoto)).toRequest(Pictures, uploaded = setOf("photo-2", "photo-3"))

        assertNull(request.coverImageUrl)
        assertEquals("photo-2", request.coverPictureId)
        assertEquals(emptyList<String>(), request.coverImageUrls)
    }

    @Test
    fun `a private cover whose card has left the board goes nowhere`() {
        val request = board.copy(coverImageUrl = ownPhoto.replace("photo-2", "photo-9")).toRequest(Pictures, uploaded = setOf("photo-2", "photo-9"))

        assertNull(request.coverImageUrl)
        assertNull(request.coverPictureId)
    }

    @Test
    fun `no private address travels in a collage or on a card`() {
        val list = board.copy(
            coverImageUrl = null,
            coverImageUrls = listOf(poster, ownPhoto),
            tiers = listOf(tier(10, "S", TierItem(1, "Holiday", ownPhoto))),
        )

        val body = networkJson.encodeToString(PublishListRequestDto.serializer(), list.toRequest(Pictures, uploaded = setOf("photo-2")))

        assertFalse(body, body.contains("users%2F", ignoreCase = true))
        assertTrue(body, body.contains(poster))
        assertEquals("photo-2", list.toRequest(Pictures, uploaded = setOf("photo-2")).items.single().pictureId)
    }

    @Test
    fun `a private address is known by its folder, whatever the case of its escapes`() {
        assertTrue(isPrivatePicture(ownPhoto))
        assertTrue(isPrivatePicture(ownPhoto.replace("%2F", "%2f")))
        assertFalse(isPrivatePicture("https://firebasestorage.googleapis.com/v0/b/app.appspot.com/o/published%2Fp1%2Fphoto-2?alt=media"))
        assertEquals("photo-2", privatePictureIdOf(ownPhoto.replace("%2F", "%2f")))
        assertNull(privatePictureIdOf(poster))
    }

    // 200 with existing: the list an interrupted publish made. The board takes its id as it would a new one's.
    @Test
    fun `a list the server had out already links the board like a new one`() {
        val existing = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p7","topicId":"t1","existing":true}""")
        val made = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p7","topicId":"t1"}""")

        assertTrue(existing.existing)
        assertFalse(made.existing)
        assertEquals(Published(id = "p7", fingerprint = "f", topicId = "t1"), existing.toPublished("f"))
        assertEquals(made.toPublished("f"), existing.toPublished("f"))
    }

    @Test
    fun `an answer that holds the list for a moderator says so, and one without the field does not`() {
        val held = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p8","topicId":"t1","underReview":true}""")
        val out = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p8","topicId":"t1"}""")

        assertTrue(held.toPublished("f").underReview)
        assertFalse(out.toPublished("f").underReview)
    }

    // Proxy #97: pictures from other sites it could not fetch or check in time are left out, and counted.
    @Test
    fun `pictures from other sites left out are counted, and none is the field absent`() {
        val short = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p9","droppedPictures":4}""")
        val whole = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p9"}""")

        assertEquals(4, short.toPublished("f").droppedPictures)
        assertEquals(0, whole.toPublished("f").droppedPictures)
    }

    @Test
    fun `the board a list of mine was published from comes back with it`() {
        val mine = networkJson.decodeFromString(
            PublishedListSummaryDto.serializer(),
            """{"id":"p1","title":"T","authorName":"A","itemCount":1,"boardUid":"b-123"}""",
        )
        val older = networkJson.decodeFromString(PublishedListSummaryDto.serializer(), """{"id":"p2","title":"T","authorName":"A","itemCount":1}""")

        assertEquals("b-123", mine.toSummary().boardUid)
        assertEquals("b-123", mine.toSummary().toDto().toSummary().boardUid)
        assertNull(older.toSummary().boardUid)
    }
}
