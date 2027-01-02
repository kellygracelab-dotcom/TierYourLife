package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.FakePublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotedCards
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.ReaderNotes
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** What the author lets others read, on the page of their list. */
class AuthorsThoughtsTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val made = mutableListOf<CommunityListViewModel>()
    private val notes = FakePublishedNotes()
    private val community = Lists()

    @After
    fun clear() = made.forEach { it.viewModelScope.cancel() }

    private class Lists : FakeCommunityRepository() {
        var noted: NotedCards? = NotedCards(4, setOf(1))

        /** After the first opening. */
        var later: NotedCards? = null
        var opens = 0

        override suspend fun open(id: String): Result<PublishedList> {
            opens++
            return Result.success(published.copy(arrangement = listOf(0, 1), noted = later?.takeIf { opens > 1 } ?: noted))
        }
    }

    private fun open(): CommunityListViewModel {
        val accounts = FakeAccountRepository()
        return testCommunityListViewModel(
            community = community,
            tiers = RecordingTierRepository(),
            preferences = FakeAppPreferences(),
            savedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")),
            accounts = accounts,
            openedLists = FakeOpenedLists(),
            afterSignIn = FollowAfterSignIn(accounts),
            publishedNotes = notes,
        ).also { made += it }
    }

    private suspend fun CommunityListViewModel.until(what: (CommunityListUiState.Success) -> Boolean) =
        state.firstWithin { it is CommunityListUiState.Success && what(it) } as CommunityListUiState.Success

    @Test
    fun theWords_areReadAsTheListOpens_andStayOffTheBoards() = runBlocking<Unit> {
        notes.reader = Result.success(ReaderNotes(4, mapOf(1 to "It broke my heart")))

        val loaded = open().until { it.thoughts?.words != null }

        assertEquals(listOf("It broke my heart"), loaded.thoughts?.words?.values?.toList())
        // A copy, a picture to share and a ranking are all made of these boards.
        val cards = (loaded.shown.tiers + loaded.mine.tiers).flatMap { it.items }
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all { it.note == null })
        assertFalse("heart" in loaded.toString())
    }

    @Test
    fun aListWithoutAny_asksForNothing() = runBlocking<Unit> {
        community.noted = null

        val loaded = open().until { !it.arriving }

        assertNull(loaded.thoughts)
        assertEquals(0, notes.readerReads)
    }

    @Test
    fun overTheReadersOwnArrangement_noneAreShown() = runBlocking<Unit> {
        notes.reader = Result.success(ReaderNotes(4, mapOf(1 to "It broke my heart")))
        val viewModel = open()
        assertNotNull(viewModel.until { it.thoughts?.words != null }.copy(showing = Showing.Theirs).thoughtsShown)

        assertNull(viewModel.until { true }.copy(showing = Showing.Mine).thoughtsShown)
    }

    @Test
    fun wordsThatDidNotCome_sayso_andAreAskedForAgain() = runBlocking<Unit> {
        notes.reader = Result.failure(IOException("offline"))
        val viewModel = open()
        val failed = viewModel.until { it.thoughts?.failed == true }
        assertEquals(1, failed.thoughts?.cards?.size)
        // A connection that failed is no reason to read the list again.
        assertEquals(1, community.opens)

        notes.reader = Result.success(ReaderNotes(4, mapOf(1 to "It broke my heart")))
        viewModel.thoughts.read()

        assertFalse(viewModel.until { it.thoughts?.words != null }.thoughts!!.failed)
    }

    @Test
    fun wordsOfAnotherVersion_neverLandOnTheseCards() = runBlocking<Unit> {
        notes.reader = Result.success(ReaderNotes(5, mapOf(0 to "Of the other card")))
        community.later = NotedCards(5, setOf(0))

        val loaded = open().until { it.thoughts?.words != null }

        assertEquals(2, community.opens)
        assertEquals(5L, loaded.thoughts?.version)
        val card = loaded.shown.tiers.flatMap { it.items }.first { it.title == "Hereditary" }
        assertEquals(mapOf(card.id to "Of the other card"), loaded.thoughts?.words)
    }

    @Test
    fun hiddenBeforeTheyCame_theCornersGo() = runBlocking<Unit> {
        notes.reader = Result.success(ReaderNotes(4, emptyMap()))

        open().until { it.thoughts == null }
        assertEquals(1, notes.readerReads)
    }
}
