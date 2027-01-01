package com.artiuillab.tieryourlife.feature.tier.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** IGDB's line goes by a card's attribution, or by the address of a card made before there was one. */
class IgdbGamesTest {

    private val cover = "https://images.igdb.com/igdb/image/upload/t_cover_big/co1.jpg"
    private val copy = "https://tieryourlife.web.app/img/c/igdb/co1.jpg"

    private fun games(card: TierItem, pool: Boolean = false) = TierList(
        id = 1,
        title = "Games",
        tiers = listOf(
            Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(card).filterNot { pool }),
            Tier(id = 2, label = "Pool", colorLight = "#DAD7E0", colorDark = "#46464F", items = listOf(card).filter { pool }, isPool = true),
        ),
    )

    @Test
    fun oneGame_rankedOrStillInTheTray_isEnough() {
        val game = TierItem(1, "Hades", copy, attribution = PictureAttribution("igdb"))
        assertTrue(games(game).hasIgdbGames)
        assertTrue(games(game, pool = true).hasIgdbGames)
        assertTrue(games(TierItem(1, "Hades", cover)).hasIgdbGames)
        assertTrue(games(game, pool = true).summary().hasIgdbGames)
    }

    @Test
    fun aListOfOtherSources_hasNone() {
        assertFalse(games(TierItem(1, "Hades", null)).hasIgdbGames)
        assertFalse(games(TierItem(1, "Alien", "https://image.tmdb.org/t/p/w500/a.jpg")).hasIgdbGames)
        assertFalse(games(TierItem(1, "Hades", cover, attribution = PictureAttribution("steam"))).hasIgdbGames)
    }

    @Test
    fun aResult_isKnownByItsSourceToo() {
        assertTrue(CatalogueItem("igdb:1", "Hades", "2020", copy, source = "igdb").isIgdbGame)
        assertTrue(CatalogueItem("x", "Hades", "2020", cover).isIgdbGame)
        assertFalse(CatalogueItem("tmdb:1", "Alien", "1979", "https://image.tmdb.org/t/p/w500/a.jpg", source = "tmdb").isIgdbGame)
    }
}
