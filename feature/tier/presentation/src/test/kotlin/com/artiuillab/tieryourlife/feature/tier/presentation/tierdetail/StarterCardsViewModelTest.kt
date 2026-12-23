package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterCards
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Popular cards on a list started with a theme (UX review 23.12, item 6). */
class StarterCardsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val house = PublishedList(
        summary = PublishedListSummary(
            id = "house", title = "Popular films", authorUid = "house", authorName = "TierYourLife",
            category = "film_tv", itemCount = 30, tierColors = emptyList(), updatedAtMillis = 0,
        ),
        tiers = emptyList(),
        items = listOf(TierItem(0, "No picture", null)) + List(20) { TierItem(it.toLong(), "Film $it", "https://img.test/$it", credit = "TMDB") },
        translations = ListTranslations(byLocale = mapOf("ru" to mapOf("Film 0" to "Фильм 0"))),
    )
    private val answer = CompletableDeferred<PublishedList?>()
    private val preferences = FakeAppPreferences().apply { setStarterSection(BOARD, "film_tv") }
    private val boards = OneBoard()
    private val vm = StarterCardsViewModel(
        boards,
        object : StarterCards {
            override suspend fun listFor(section: String) = answer.await()
        },
        preferences,
        Usage.None,
    )

    private suspend fun offered(): StarterOffer = withTimeout(5_000) { vm.offer.first { it != null } }!!
    private fun seen() = vm.seen(boards.list, "ru-RU")

    private suspend fun toggle(at: Int) {
        vm.toggle(vm.offer.value!!.cards[at]) { seen() }
        settle()
    }

    /** On the main thread, like the screen; [settle] lets what the view model started there finish. */
    private fun onMain(test: suspend () -> Unit) = runBlocking(Dispatchers.Main) { test() }

    private suspend fun settle() = repeat(SETTLE_TURNS) { yield() }

    @Test
    fun theFirstTwelveWithAPicture_inTheReadersLanguage() = onMain {
        answer.complete(house)
        seen()
        val offer = offered()
        assertEquals(12, offer.cards.size)
        assertEquals(listOf("Фильм 0", "Film 1"), offer.cards.take(2).map { it.title })
        assertEquals("nothing is on the list by itself", 0, boards.pool().size)
    }

    @Test
    fun aTapPutsACardOnTheList_andAnotherTakesItOff_theRestStay() = onMain {
        answer.complete(house)
        seen()
        offered()

        toggle(0)
        toggle(1)
        assertEquals(setOf("Фильм 0", "Film 1"), boards.pool().map { it.title }.toSet())
        assertTrue(boards.drafts.all { it.credit == "TMDB" })
        assertTrue(vm.offer.value!!.isOn(vm.offer.value!!.cards[0]))

        toggle(0)
        assertEquals(listOf("Film 1"), boards.pool().map { it.title })
        assertFalse(vm.offer.value!!.isOn(vm.offer.value!!.cards[0]))
        assertEquals(12, vm.offer.value!!.cards.size)
    }

    @Test
    fun aCardOfOnesOwn_sendsThemAwayForGood() = onMain {
        answer.complete(house)
        seen()
        offered()
        toggle(0)

        boards.addItemsToPool(BOARD, listOf(PoolItemDraft("My film", null)))
        seen()

        assertNull(vm.offer.value)
        assertNull(preferences.starterSection(BOARD))
        assertEquals("what was chosen stays", 2, boards.pool().size)
        seen()
        assertNull(vm.offer.value)
    }

    @Test
    fun theFirstPlacedCard_andPlay_sendThemAwayToo() = onMain {
        answer.complete(house)
        seen()
        offered()
        toggle(0)
        boards.place()
        seen()
        assertNull(vm.offer.value)
        assertNull(preferences.starterSection(BOARD))
    }

    @Test
    fun anAnswerThatComesLate_isNotShownOnAListAlreadyBegun() = onMain {
        seen()
        boards.addItemsToPool(BOARD, listOf(PoolItemDraft("My film", null)))
        seen()
        answer.complete(house)
        settle()

        assertNull(vm.offer.value)
        assertNull(preferences.starterSection(BOARD))
    }

    @Test
    fun withNoAnswer_nothingIsOffered_andTheListKeepsItsChance() = onMain {
        answer.complete(null)
        seen()
        settle()
        assertNull(vm.offer.value)
        assertEquals("film_tv", preferences.starterSection(BOARD))
    }

    @Test
    fun aListNotStartedWithATheme_isNotOfferedAny() = onMain {
        preferences.setStarterSection(BOARD, null)
        answer.complete(house)
        seen()
        settle()
        assertNull(vm.offer.value)
    }

    private class OneBoard : TierRepository by RecordingTierRepository() {
        var list = TierList(
            id = BOARD,
            title = "Films",
            tiers = listOf(Tier(1, "S", "#B03A32", "#F1948C", emptyList()), Tier(9, "Pool", "#DAD7E0", "#46464F", emptyList(), isPool = true)),
        )
        val drafts = mutableListOf<PoolItemDraft>()
        private var next = 100L

        fun pool() = list.tiers.last().items

        override suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>): List<Long> {
            drafts += items
            val cards = items.map { TierItem(next++, it.title, it.imageUrl) }
            set(pool = cards + pool())
            return cards.map { it.id }
        }

        override suspend fun deleteTierItem(id: Long): RemovedTierItem? {
            set(pool = pool().filterNot { it.id == id })
            return null
        }

        fun place() = set(top = pool().take(1), pool = pool().drop(1))

        private fun set(top: List<TierItem> = list.tiers[0].items, pool: List<TierItem>) {
            list = list.copy(tiers = listOf(list.tiers[0].copy(items = top), list.tiers[1].copy(items = pool)))
        }
    }

    private companion object {
        const val BOARD = 7L
        const val SETTLE_TURNS = 20
    }
}
