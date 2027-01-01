package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.IncomingTier
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toSummaries
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.hasIgdbGames
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The database and a board read whole agree on which boards have games from IGDB. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class IgdbBoardsTest : SyncEngineBench() {

    private suspend fun board(title: String, picture: String?, source: String?, deletedAt: Long? = null) {
        val card = TierItemEntity(tierId = 0, position = 0, title = "Card", imageUrl = picture, attribution = source?.let { PictureAttribution(it) }, deletedAt = deletedAt)
        dao.addBoard(
            TierListEntity(title = title, ownerUid = someone),
            listOf(IncomingTier(TierEntity(tierListId = 0, position = 0, label = "S", colorLight = "#111111", colorDark = "#EEEEEE"), listOf(card))),
        )
    }

    @Test
    fun aBoardSaysWhetherItHasThem() = runBlocking {
        val cover = "https://images.igdb.com/igdb/image/upload/t_cover_big/co1.jpg"
        board("ours", "https://tieryourlife.web.app/img/c/1.jpg", "igdb")
        board("before attributions", cover, source = null)
        board("another source", cover, "steam")
        board("film", "https://image.tmdb.org/t/p/w500/a.jpg", source = null)
        board("taken off", cover, "igdb", deletedAt = 1)

        val summaries = database.tierDao().getSummaryRows(someone, previewLimit = 6).toSummaries()
        val whole = database.tierDao().getAllTierListsWithTiers(someone).map { it.toDomain() }

        assertEquals(listOf("ours", "before attributions"), summaries.filter { it.hasIgdbGames }.map { it.title })
        assertEquals(summaries.associate { it.title to it.hasIgdbGames }, whole.associate { it.title to it.hasIgdbGames })
    }
}
