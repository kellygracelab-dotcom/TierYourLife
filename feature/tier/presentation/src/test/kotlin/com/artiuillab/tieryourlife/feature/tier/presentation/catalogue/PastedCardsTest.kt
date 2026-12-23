package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import com.artiuillab.tieryourlife.feature.tier.domain.lists.pastedNames
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.repository.LinkPicture
import com.artiuillab.tieryourlife.feature.tier.domain.repository.LinkRefusal
import com.artiuillab.tieryourlife.feature.tier.domain.repository.PictureLinks
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PastedCardsTest {

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private var made: List<PoolItemDraft>? = null

    @Test
    fun names_areCardsWithoutPictures_andNothingIsAsked() {
        PastedCards(links { error("asked for $it") }, scope).make(pastedNames("Tea\nCoffee\n" + "x".repeat(90))) { made = it }

        assertEquals(listOf("Tea", "Coffee", "x".repeat(80)), made?.map { it.title })
        assertTrue(made.orEmpty().all { it.imageUrl == null })
    }

    @Test
    fun aPictureThatDoesNotCome_leavesTheName_andAnAddressAloneNoCard() {
        val answers = mapOf("https://a.org/tea.jpg" to LinkPicture.Found("file:tea", null, "a.org"))
        val cards = PastedCards(links { answers[it] ?: LinkPicture.Refused(LinkRefusal.NotAPicture) }, scope)

        cards.make(pastedNames("Tea https://a.org/tea.jpg https://a.org/tea\nCoffee https://a.org/no\nhttps://a.org/alone")) { made = it }

        assertEquals(listOf("Tea" to "file:tea", "Coffee" to null), made?.map { it.title to it.imageUrl })
        assertEquals("https://a.org/tea", made?.first()?.attribution?.link)
    }

    @Test
    fun leaving_whilePicturesAreOnTheirWay_addsNothing() {
        val held = CompletableDeferred<LinkPicture>()
        val cards = PastedCards(links { held.await() }, scope)
        cards.make(pastedNames("Tea https://a.org/tea.jpg")) { made = it }
        assertTrue(cards.working.value)

        cards.stop()
        held.complete(LinkPicture.Found("file:tea", null, null))

        assertNull(made)
        assertFalse(cards.working.value)
    }

    private fun links(answer: suspend (String) -> LinkPicture) = object : PictureLinks {
        override suspend fun fetch(url: String) = answer(url)
    }
}
