package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class CopyInReadersLanguageTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val boards = Copies()
    private val viewModel by lazy { testTierDetailViewModel(boards, FakeCommunityRepositoryForDetail(), FakeAccountRepository(), SavedStateHandle(mapOf("tierListId" to 1L, "startInTitleEdit" to false))) }

    private fun title() = (viewModel.screen.value.board as? TierDetailUiState.Success)?.list?.title
    private suspend fun awaitTitle(title: String) {
        viewModel.screen.firstWithin { title() == title }
    }

    @Test
    fun theBoardIsShownAtOnce_andSaysItsWordsOnceTheyAreFound() = runBlocking {
        viewModel.readIn("uk")
        awaitTitle("Фильмы")
        boards.found("Фільми")
        awaitTitle("Фільми")
    }

    @Test
    fun inAnotherLanguage_itIsReadAgain_evenWithNoWordsFound() = runBlocking {
        boards.found("Фільми")
        viewModel.readIn("uk")
        awaitTitle("Фільми")
        boards.failsWith("Фильмы")
        viewModel.readIn("de")
        awaitTitle("Фильмы")
        assertEquals(2, boards.asked)
    }

    private companion object {
        fun copy() = TierList(id = 1, title = "Фильмы", takenFrom = "films", tiers = listOf(Tier(10, "Pool", "#1", "#1", emptyList(), isPool = true)))
    }

    private class Copies(private val base: FakeTierRepository = FakeTierRepository(copy())) : TierRepository by base {
        private var said = "Фильмы"
        private var next = CompletableDeferred<String?>()
        var asked = 0

        fun found(title: String) {
            next.complete(title)
        }

        fun failsWith(title: String) {
            said = title
            next = CompletableDeferred(null as String?)
        }

        override suspend fun getTierListById(id: Long): TierList? = base.getTierListById(id)?.copy(title = said)

        override suspend fun refreshWords(id: Long): Boolean {
            asked++
            said = next.await() ?: throw IOException("no network")
            return true
        }
    }
}
