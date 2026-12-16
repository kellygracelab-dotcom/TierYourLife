package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RemovedCardsTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val repository = FakeTierRepository(board())
    private val reads = MutableStateFlow(0)
    private val cards = RemovedCards(repository, scope, UserMessages()) { reads.update { it + 1 } }

    @After
    fun stop() = scope.cancel()

    @Test
    fun undo_putsTheSameCardBackWhereItWas() = runBlocking<Unit> {
        cards.delete(101)
        reads.firstWithin { it == 1 }

        cards.restore(101)
        reads.firstWithin { it == 2 }

        val back = repository.restoredItems.single()
        assertEquals(101L, back.id)
        assertEquals(1, back.position)
        assertEquals(listOf("Arrival", "Dune"), repository.getTierListById(1)!!.tiers.single().items.map { it.title })
    }

    @Test
    fun letGo_forgetsTheCardForGood_andUndoAfterDoesNothing() = runBlocking<Unit> {
        cards.delete(100)
        cards.forget(100)

        assertEquals(100L, withTimeout(WAIT_MS) { repository.forgotten.await() }.id)
        cards.restore(100)
        reads.firstWithin { it == 1 }
        assertEquals(emptyList<Any>(), repository.restoredItems)
    }

    @Test
    fun undoOfACardNeverDeleted_doesNothing() = runBlocking<Unit> {
        cards.restore(100)
        cards.forget(100)

        assertEquals(0, reads.value)
        assertEquals(emptyList<Any>(), repository.restoredItems)
    }

    private fun board() = TierList(
        id = 1,
        title = "Films",
        tiers = listOf(
            Tier(
                id = 10,
                label = "Pool",
                colorLight = "#000000",
                colorDark = "#000000",
                items = listOf(TierItem(id = 100, title = "Arrival", imageUrl = null), TierItem(id = 101, title = "Dune", imageUrl = null)),
                isPool = true,
            ),
        ),
    )
}

private const val WAIT_MS = 5_000L
