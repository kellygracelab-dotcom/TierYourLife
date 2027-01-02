package com.artiuillab.tieryourlife.feature.community.data.cache

import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileUnsavedRankingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After
    fun stop() = scope.cancel()

    /** The app started anew: nothing in memory. */
    private fun started() = FileUnsavedRankings(folder.root, scope) { "photo of $it".byteInputStream() }

    @Test
    fun aRankingLeft_isThereAfterARestart_whole() = runBlocking {
        val first = started()
        first.keep("list", null, ranking)
        assertEquals("read at once, before the write is waited for", ranking, first.read("list", null))
        assertEquals(ranking, started().read("list", null))
    }

    @Test
    fun aPersonsOwnWords_areNotWrittenHere() = runBlocking {
        val store = started()
        val noted = ranking.tiers.map { tier -> tier.copy(items = tier.items.map { it.copy(note = CardNote("only for me", 1, 1)) }) }
        store.keep("list", null, ranking.copy(tiers = noted))

        assertEquals(ranking, store.read("list", null))
        assertFalse(folder.root.walk().filter(File::isFile).any { "only for me" in it.readText() })
    }

    @Test
    fun eachAccountAndList_hasItsOwn() = runBlocking {
        val store = started()
        store.keep("list", null, ranking)
        store.keep("list", "ann", ranking.copy(version = 8))
        store.keep("list", null, null)

        assertNull(store.read("list", null))
        assertEquals(8L, started().read("list", "ann")?.version)
        assertNull(store.read("list", "bob"))
        assertNull(store.read("other", "ann"))
    }

    @Test
    fun aPickedPhoto_isCopiedOnce_andGoesOnceItsRankingHas() = runBlocking {
        val store = started()
        val withPhoto = ranking.copy(tiers = ranking.tiers + pool(TierItem(-2, "", "content://photo/1")))
        store.keep("list", null, withPhoto)
        store.keep("list", null, withPhoto.copy(version = 9))
        val address = checkNotNull(store.read("list", null)).tiers.last().items.single().imageUrl!!
        val photo = File(address.removePrefix("file://"))
        assertEquals("photo of content://photo/1", photo.readText())
        assertEquals(1, photo.parentFile!!.listFiles()!!.size)

        started().read("another", null)
        assertTrue("still named by a ranking", photo.exists())
        store.keep("list", null, null)
        store.read("list", null)
        assertTrue("until the next start an Undo may show it", photo.exists())
        started().read("another", null)
        assertFalse(photo.exists())
    }

    private fun pool(card: TierItem) = Tier(-1, "Unranked", "#DAD7E0", "#46464F", listOf(card), isPool = true)

    private val card = TierItem(
        id = 3, title = "Dune", imageUrl = "https://i/3.jpg", uid = "u3", credit = "Jane", attribution = PictureAttribution("tmdb", id = "tmdb:movie:1"),
        sourceIndex = 3, focus = CoverFocus(0.25f, 0.75f, 2f), keepWebCopyOnSave = true,
    )
    private val ranking = UnsavedRanking(7, listOf(card), listOf(Tier(0, "Love", "#B03A32", "#F1948C", listOf(card), caption = "best", uid = "t0")))
}
