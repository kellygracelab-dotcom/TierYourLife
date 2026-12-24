package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.Library
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreOrderTest {

    private var nextTier = 1L

    private fun board(id: Long, editedAt: Long, starredAt: Long? = null, trashed: Boolean = false, cover: String? = null, collage: String? = null) =
        TierListEntity(
            id = id, title = "Board $id", editedAt = editedAt, favouritedAt = starredAt, deletedAt = if (trashed) 1L else null,
            coverImageUrl = cover, coverImageUrls = collage,
        )

    /** [rows] top down, each its cards' pictures; handed over bottom up, as a database may. */
    private fun library(vararg boards: Pair<TierListEntity, List<List<String?>>>): Library {
        val tiers = mutableListOf<TierEntity>()
        val items = mutableListOf<TierItemEntity>()
        boards.forEach { (board, rows) ->
            rows.forEachIndexed { position, pictures ->
                val tier = TierEntity(id = nextTier++, tierListId = board.id, position = position, label = "S", colorLight = "#111111", colorDark = "#EEEEEE")
                tiers += tier
                pictures.forEachIndexed { index, picture -> items += TierItemEntity(tierId = tier.id, position = index, title = "", imageUrl = picture) }
            }
        }
        return Library(boards.map { it.first }, tiers.reversed(), items.reversed())
    }

    private fun Library.restored() = picturesToRestore(this) { url -> url?.takeUnless { it.startsWith("http") } }

    @Test
    fun theStarredComeFirst_thenTheNewest() {
        val library = library(
            board(1, editedAt = 10) to listOf(listOf("old")),
            board(2, editedAt = 30) to listOf(listOf("new")),
            board(3, editedAt = 5, starredAt = 1) to listOf(listOf("starred")),
        )

        assertEquals(listOf("starred", "new", "old"), library.restored())
    }

    @Test
    fun aTilesPicturesComeBeforeAnyOtherCard_andACoverStandsForItsCards() {
        val library = library(
            board(1, editedAt = 20, cover = "cover") to listOf(listOf("a1", "a2")),
            board(2, editedAt = 10) to listOf(listOf("b1", "b2", "b3"), listOf("b4", "b5", "b6", "b7")),
        )

        assertEquals(listOf("cover", "b1", "b2", "b3", "b4", "b5", "b6", "a1", "a2", "b7"), library.restored())
    }

    @Test
    fun aCollageOfWebPictures_andTheTrash_waitForTheTiles() {
        val library = library(
            board(1, editedAt = 40, trashed = true, cover = "binned") to listOf(listOf("binned-1")),
            board(2, editedAt = 30, collage = "https://a\nhttps://b") to listOf(listOf("under-the-collage")),
            board(3, editedAt = 20) to listOf(listOf("https://poster", "mine", null)),
        )

        assertEquals(listOf("mine", "binned", "binned-1", "under-the-collage"), library.restored())
    }

    @Test
    fun aPictureOnSeveralCards_isNamedOnce() {
        val library = library(
            board(1, editedAt = 20, cover = "same") to listOf(listOf("same", "other")),
            board(2, editedAt = 10) to listOf(listOf("same", "same")),
        )

        assertEquals(listOf("same", "other"), library.restored())
    }
}
