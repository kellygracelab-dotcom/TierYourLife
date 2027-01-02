package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.LinkBodyDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedItemDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedTierDto
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.withoutNotes
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** What a person wrote about a card is theirs alone: nothing that leaves for other people has it. */
class OwnWordsStayHomeTest {

    private object NoPictures : OwnPictures {
        override fun pictureIdOf(imageUrl: String?): String? = null
        override suspend fun sendNow(pictureIds: List<String>): Set<String> = emptySet()
    }

    private fun card(id: Long, at: Int?) = TierItem(id, "Card $id", null, uid = "card-$id", sourceIndex = at, note = CardNote(SECRET, 1, 2))

    private val board = TierList(
        1, "Pizza",
        listOf(
            Tier(1, "S", "#AA0000", "#FFAAAA", listOf(card(10, 0), card(20, null))),
            Tier(2, "Pool", "#111111", "#EEEEEE", listOf(card(11, 1)), isPool = true),
        ),
        publishedId = "list",
    )

    @Test
    fun aPublish_anUpdate_andTheQuestionBeforeThem() {
        listOf(board, board.copy(publishedId = null)).forEach { list ->
            val sent = list.toRequest(NoPictures, emptySet())
            assertEquals(list.withoutNotes().toRequest(NoPictures, emptySet()), sent)
            assertUnsaid(networkJson.encodeToString(PublishListRequestDto.serializer(), sent))
        }
    }

    @Test
    fun theRankingsLink() {
        val source = PublishedListDto(
            id = "list", title = "Pizza", authorName = "Ann", updatedAt = 7,
            tiers = listOf(PublishedTierDto("S", null, "#AA0000", "#FFAAAA")),
            items = (0..1).map { PublishedItemDto("Card $it") },
        )
        val linked = board.linkedTo(source)
        assertEquals(board.withoutNotes().linkedTo(source).body, linked.body)
        assertUnsaid(networkJson.encodeToString(LinkBodyDto.serializer(), linked.body))
    }

    @Test
    fun aLineInALog() {
        assertUnsaid(board.toString())
        assertUnsaid(card(1, 0).note.toString())
    }

    private fun assertUnsaid(text: String) = assertFalse(text, SECRET in text || "\"note" in text)

    private companion object {
        const val SECRET = "only for me"
    }
}
