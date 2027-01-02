package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The words from the page to the database, with the board around them read again and again. */
class OwnCardWordsTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val notes = FakeCardNotes()
    private val usage = RecordingUsage()
    private val words = OwnCardWords(notes, usage, CoroutineScope(Dispatchers.Unconfined))

    private fun type(item: TierItem, text: String, into: OwnCardWords = words) = into.of(item).typed(TextFieldValue(text))

    @Test
    fun theFirstWords_areCounted_andTheSettingsKnowOfThem() {
        type(DUNE, "Sand")
        assertEquals("Sand", notes.kept[DUNE.id])
        assertTrue(words.any)
        assertEquals(listOf(UsageStep.FirstNote), usage.steps.distinct())
    }

    @Test
    fun takenAway_thereAreNone_andNothingIsCounted() {
        notes.kept[DUNE.id] = "Sand"
        type(DUNE.copy(note = CardNote("Sand", 1, 1)), "")
        assertFalse(words.any)
        assertEquals(emptyList<UsageStep>(), usage.steps)
    }

    @Test
    fun theBoard_isToldTheMomentACardHasWords_beforeTheyAreKept() {
        val marks = mutableListOf<Pair<Long, Boolean>>()
        words.onMarked = { id, note -> marks += id to (note != null) }
        notes.held = CompletableDeferred()
        type(DUNE, "S")
        assertEquals(listOf(DUNE.id to true), marks)
    }

    @Test
    fun aBoardReadBeforeTheWordsWereKept_hasThemAllTheSame() {
        notes.failing = true
        type(DUNE, "Sand")
        val read = words.over(LIST)
        assertEquals("Sand", read.tiers[0].items[0].note?.text)
        assertEquals("Sand", words.of(DUNE).value.text)
    }

    @Test
    fun aBoardReadAfterwards_bringsWhatTheOtherDeviceWrote() {
        words.of(DUNE)
        val read = LIST.copy(tiers = LIST.tiers.map { t -> t.copy(items = t.items.map { it.copy(note = CardNote("From the tablet", 5, 5)) }) })
        assertEquals(read, words.over(read))
        assertEquals("From the tablet", words.of(DUNE).value.text)
        assertSame(words.of(DUNE), words.of(read.tiers[0].items[0]))
    }

    @Test
    fun theScreen_marksTheCard_asItIsWrittenAbout_andUnmarksIt() = runBlocking {
        val viewModel = testTierDetailViewModel(
            FakeTierRepository(LIST), FakeCommunityRepositoryForDetail(), FakeAccountRepository(), SavedStateHandle(mapOf("tierListId" to 1L)), notes = notes,
        )
        suspend fun shownWith(words: Boolean) = viewModel.board.firstWithin {
            it is TierDetailUiState.Success && (it.list.tiers[0].items[0].note != null) == words
        }

        shownWith(words = false)
        type(DUNE, "S", viewModel.words)
        shownWith(words = true)
        assertEquals("the words alone are no change to what is published", 0, viewModel.screen.value.changes)
        type(DUNE, "", viewModel.words)
        shownWith(words = false)
        Unit
    }

    @Test
    fun theScreenGone_theLastLettersAreStillKept() = runBlocking {
        val held = CompletableDeferred<Unit>()
        notes.held = held
        val viewModel = testTierDetailViewModel(
            FakeTierRepository(LIST), FakeCommunityRepositoryForDetail(), FakeAccountRepository(), SavedStateHandle(mapOf("tierListId" to 1L)), notes = notes,
        )
        type(DUNE, "Sand", viewModel.words)
        androidx.lifecycle.ViewModelStore().apply { put("board", viewModel) }.clear()
        held.complete(Unit)
        withTimeout(5_000) { while (notes.kept[DUNE.id] != "Sand") delay(10) }
    }

    private companion object {
        val DUNE = TierItem(7, "Dune", null)
        val LIST = TierList(1, "Films", listOf(Tier(10, "S", "#AA0000", "#FFAAAA", listOf(DUNE)), Tier(11, "Pool", "#111111", "#EEEEEE", emptyList(), isPool = true)))
    }
}
