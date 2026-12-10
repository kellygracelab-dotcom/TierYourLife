package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.RankingDto
import org.junit.Assert.assertEquals
import org.junit.Test

/** Codex BU12, Proxy PX21: the service's stand-in for no name is not passed on as a name. */
class AuthorNameMissingTest {

    private fun ranking(json: String) = networkJson.decodeFromString<RankingDto>(json).toDomain()

    @Test
    fun unnamedRankingLocalizesWithoutRenamingRealAuthor() {
        assertEquals("", ranking("""{"uid":"u1","authorName":"Anonymous","authorNameMissing":true}""").authorName)
        assertEquals("Anonymous", ranking("""{"uid":"u2","authorName":"Anonymous"}""").authorName)
        assertEquals("Olena M.", ranking("""{"uid":"u3","authorName":"Olena M."}""").authorName)
    }

    @Test
    fun aListWhoseAuthorGaveNoName_isUnnamedToo_andAPersonCalledAnonymousIsNot() {
        fun summary(extra: String) = networkJson.decodeFromString<PublishedListSummaryDto>(
            """{"id":"l1","title":"Pizza","authorName":"Anonymous","itemCount":3$extra}""",
        ).toSummary()

        assertEquals("", summary(""","authorNameMissing":true""").authorName)
        assertEquals("Anonymous", summary("").authorName)
    }
}
