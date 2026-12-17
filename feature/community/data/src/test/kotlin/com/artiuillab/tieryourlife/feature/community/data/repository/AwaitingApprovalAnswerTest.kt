package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ApproveListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import com.artiuillab.tieryourlife.feature.community.domain.model.AdultTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Proxy #207, 26.11: `awaitingApproval: true` while a new list waits for approval before the feed, absent otherwise. */
class AwaitingApprovalAnswerTest {

    @Test
    fun `a publish answer says whether the list waits for approval`() {
        val waiting = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p-1","awaitingApproval":true}""")
        val notWaiting = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p-1"}""")

        assertTrue(waiting.toPublished("sent").awaitingApproval)
        assertFalse(notWaiting.toPublished("sent").awaitingApproval)
    }

    @Test
    fun `one's own lists say which wait for approval`() {
        val mine = """{"id":"p-1","title":"Films","authorName":"Ann","itemCount":3,"updatedAt":1,"awaitingApproval":true}"""

        assertTrue(networkJson.decodeFromString(PublishedListSummaryDto.serializer(), mine).toSummary().awaitingApproval)
    }

    // Proxy #223, 29.11: an Update of a list people see may wait for staff; they see the approved list meanwhile.
    @Test
    fun `an Update's answer says whether it waits for staff`() {
        val waiting = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p-1","revision":7,"updateUnderReview":true}""")
        val clean = networkJson.decodeFromString(PublishedIdDto.serializer(), """{"id":"p-1","revision":7}""")

        assertTrue(waiting.toPublished("sent").updateUnderReview)
        assertFalse(clean.toPublished("sent").updateUnderReview)
    }

    @Test
    fun `one's own lists say which Update waits and why one was refused`() {
        fun mine(extra: String) = networkJson.decodeFromString(
            PublishedListSummaryDto.serializer(),
            """{"id":"p-1","title":"Films","authorName":"Ann","itemCount":3,"updatedAt":1$extra}""",
        ).toSummary().updateReview

        assertEquals(UpdateReview.Waiting, mine(""","updateUnderReview":true"""))
        assertEquals(UpdateReview.Refused("Words in a card"), mine(""","updateRefused":{"reason":" Words in a card ","at":1764400000000}"""))
        assertNull(mine(""))
    }

    // Proxy #259, 11.12: up to three lists the owner put at the top of the feed say so.
    @Test
    fun `a featured list says so, and a kept one still does`() {
        val featured = networkJson.decodeFromString(
            PublishedListSummaryDto.serializer(),
            """{"id":"p-1","title":"Films","authorName":"Ann","itemCount":3,"updatedAt":1,"featured":true}""",
        ).toSummary()
        val plain = networkJson.decodeFromString(
            PublishedListSummaryDto.serializer(),
            """{"id":"p-2","title":"Films","authorName":"Ann","itemCount":3,"updatedAt":1}""",
        ).toSummary()

        assertTrue(featured.featured)
        assertFalse(plain.featured)
        assertTrue(featured.toDto().toSummary().featured)
    }

    // Proxy #264, 17.12: a list by people staff picked says so, and the approval queue names the topic it may be about.
    @Test
    fun `a staff pick says so and keeps it, and a waiting list carries the server's hint`() {
        fun summary(extra: String) = networkJson.decodeFromString(
            PublishedListSummaryDto.serializer(),
            """{"id":"p-1","title":"Craft beer","authorName":"Ann","itemCount":3,"updatedAt":1$extra}""",
        ).toSummary()

        val picked = summary(""","staffPick":true""")
        assertTrue(picked.staffPick)
        assertTrue(picked.toDto().toSummary().staffPick)
        assertFalse(summary("").staffPick)
        assertEquals(AdultTopic.Alcohol, summary(""","hint":{"topic":"alcohol","word":"beer"}""").adultTopic)
        assertNull(summary(""","hint":null""").adultTopic)
        assertNull(summary(""","hint":{"topic":"later","word":"x"}""").adultTopic)
    }

    @Test
    fun `approving off the home page asks for it in the body`() {
        assertEquals("""{"offHome":true}""", networkJson.encodeToString(ApproveListRequestDto.serializer(), ApproveListRequestDto(offHome = true)))
    }
}
