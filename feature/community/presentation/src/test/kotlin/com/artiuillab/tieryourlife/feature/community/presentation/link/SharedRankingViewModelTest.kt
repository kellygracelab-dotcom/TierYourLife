package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.LinkTurnedOff
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.NoSuchLink
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDraft
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.community.domain.repository.SharedRankings
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.presentation.list.FakeUnsavedRankings
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SharedRankingViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val ann = Account.SignedIn(email = null, photoUrl = null, uid = "ann")
    private val accounts = FakeAccountRepository(Account.Guest)
    private var answer: Result<SharedRanking> = Result.success(sharedRanking)
    private val asked = mutableListOf<String>()
    private val links = object : SharedRankings {
        override suspend fun open(code: String): Result<SharedRanking> {
            asked += code
            return answer
        }
    }
    private val said = MutableSharedFlow<String>()
    private val upkeep = object : RankingLinkUpkeep by RankingLinkUpkeep.None {
        override val said = this@SharedRankingViewModelTest.said
    }
    private val subjects = mutableListOf<ReportSubject>()
    private var filing: Result<Unit> = Result.success(Unit)
    private val community = object : FakeCommunityRepository() {
        override suspend fun report(subject: ReportSubject, reason: ReportReason, note: String?): Result<Unit> {
            subjects += subject
            return filing
        }
    }
    private val unsaved = FakeUnsavedRankings()
    private val drafts = mutableMapOf<Pair<String, String?>, RankingDraft>()
    private val keptDrafts = object : RankingDrafts {
        override suspend fun read(listId: String, owner: String?) = drafts[listId to owner]
        override suspend fun keep(listId: String, draft: RankingDraft, owner: String?) = Unit
    }
    private var boards = emptyList<TierList>()
    private val tiers = object : TierRepository by RecordingTierRepository() {
        override suspend fun getCopiesOf(publishedId: String) = boards.filter { it.takenFrom == publishedId }
    }

    private var sharedFrom: PlacingVersion? = null
    private val adopted = mutableListOf<String>()
    private val madeHere = object : RankingLinks by RankingLinks.None {
        override suspend fun sharedFrom(listId: String) = this@SharedRankingViewModelTest.sharedFrom

        override suspend fun adopt(listId: String, code: String, uid: String) {
            adopted += "$listId $code $uid"
        }
    }

    private fun model() = SharedRankingViewModel(
        links, community, PlacingsHere(tiers, keptDrafts, unsaved, madeHere), accounts, upkeep, SavedStateHandle(mapOf("code" to "k7mnp2xq")),
    )

    private fun mine(available: Boolean = true) {
        answer = Result.success(sharedRanking.copy(mine = true, listAvailable = available))
    }

    private suspend fun SharedRankingViewModel.opened() = state.firstWithin { it != SharedRankingUiState.Loading }

    private suspend fun SharedRankingViewModel.shown(matches: (SharedRankingUiState.Shown) -> Boolean = { true }) =
        state.firstWithin { it is SharedRankingUiState.Shown && matches(it) } as SharedRankingUiState.Shown

    private suspend fun ownAfterOpening() = model().shown().own

    /** Lets whatever was started run as far as it goes: every fake answers at once. */
    private suspend fun settle() = repeat(20) { yield() }

    @Test
    fun anAddress_opensWhatItSays() = onMain {
        assertEquals(SharedRankingUiState.Shown(sharedRanking), model().opened())
        answer = Result.failure(LinkTurnedOff("a24"))
        assertEquals(SharedRankingUiState.TurnedOff("a24"), model().opened())
        answer = Result.failure(NoSuchLink())
        assertEquals(SharedRankingUiState.Missing, model().opened())
        assertEquals(setOf("k7mnp2xq"), asked.toSet())
    }

    @Test
    fun whatWasNotReadThisTime_isAskedForAgain() = onMain {
        answer = Result.failure(IllegalStateException("offline"))
        val model = model()
        assertEquals(SharedRankingUiState.Failed, model.opened())
        answer = Result.success(sharedRanking)
        model.retry()
        assertEquals(SharedRankingUiState.Shown(sharedRanking), model.opened())
    }

    @Test
    fun onesOwnLink_leadsToThePlacing_whereverItIsKept() = onMain {
        mine()
        assertNull("nothing of it here", ownAfterOpening())

        drafts["a24" to null] = RankingDraft(1, listOf(emptyList()), listOf(0, 1))
        assertNull("opened, and nothing placed", ownAfterOpening())
        drafts["a24" to null] = RankingDraft(1, listOf(listOf(0)), listOf(1))
        assertEquals(OwnPlacing.OnTheList, ownAfterOpening())

        drafts.clear()
        unsaved.kept["a24" to null] = UnsavedRanking(1, emptyList(), emptyList())
        assertEquals(OwnPlacing.OnTheList, ownAfterOpening())

        unsaved.kept.clear()
        boards = listOf(TierList(7, "Mine", emptyList(), takenFrom = "a24"))
        assertEquals(OwnPlacing.OnBoard(7), ownAfterOpening())
    }

    @Test
    fun withADraftBesideTheCopy_theOneTheLinkFollowsIsChanged() = onMain {
        mine()
        unsaved.kept["a24" to null] = UnsavedRanking(1, emptyList(), emptyList())
        boards = listOf(7L to 1L, 8L to 2L).map { (id, edited) -> TierList(id, "Mine", emptyList(), takenFrom = "a24", uid = "copy$id", editedAt = edited) }

        sharedFrom = PlacingVersion.Copy("copy7")
        assertEquals("not the one changed last", OwnPlacing.OnBoard(7, "copy7"), ownAfterOpening())
        sharedFrom = PlacingVersion.Draft()
        assertEquals(OwnPlacing.OnTheList, ownAfterOpening())
        sharedFrom = null
        assertEquals("made before versions were kept", OwnPlacing.OnBoard(8, "copy8"), ownAfterOpening())
        boards = boards.map { if (it.id == 7L) it.copy(rankingOf = "a24") else it }
        assertEquals("the main copy, whichever was changed last here", OwnPlacing.OnBoard(7, "copy7"), ownAfterOpening())
        sharedFrom = PlacingVersion.Copy("deleted since")
        assertEquals("no other copy stands in for it", OwnPlacing.OnTheList, ownAfterOpening())
    }

    @Test
    fun editing_theCopyKeepsUpTheLinkItOpened() = onMain {
        mine()
        boards = listOf(TierList(7, "Mine", emptyList(), takenFrom = "a24", uid = "copy7"))
        val model = model()
        model.shown()
        assertTrue("looking is not changing", adopted.isEmpty())
        model.editing()
        settle()
        assertEquals(listOf("a24 k7mnp2xq copy7"), adopted)
    }

    @Test
    fun withTheListGone_onlyASavedCopyCanBeChanged() = onMain {
        mine(available = false)
        drafts["a24" to null] = RankingDraft(1, listOf(listOf(0)), listOf(1))
        assertNull(ownAfterOpening())
        boards = listOf(TierList(7, "Mine", emptyList(), takenFrom = "a24"))
        assertEquals(OwnPlacing.OnBoard(7), ownAfterOpening())
    }

    @Test
    fun somebodyElsesLink_neverOffersToChangeIt() = onMain {
        boards = listOf(TierList(7, "Mine", emptyList(), takenFrom = "a24"))
        assertNull(ownAfterOpening())
    }

    @Test
    fun anotherAccount_asksWhoseItIsAgain() = onMain {
        val model = model()
        model.shown()
        mine()
        accounts.accounts.value = ann
        model.shown { it.ranking.mine }
        assertEquals(2, asked.size)
    }

    @Test
    fun onesOwnLink_isReadAgainAfterAChange_andAFailureKeepsTheBoard() = onMain {
        mine()
        val model = model()
        model.shown()
        settle()
        said.emit("another list")
        settle()
        assertEquals(1, asked.size)
        said.emit("a24")
        settle()
        assertEquals(2, asked.size)
        model.returned()
        settle()
        assertEquals(3, asked.size)
        answer = Result.failure(IllegalStateException("offline"))
        model.returned()
        settle()
        assertEquals(4, asked.size)
        assertEquals(true, (model.state.value as SharedRankingUiState.Shown).ranking.mine)
    }

    @Test
    fun comingBackToSomebodyElsesLink_asksNothing() = onMain {
        val model = model()
        model.shown()
        model.returned()
        settle()
        assertEquals(1, asked.size)
    }

    @Test
    fun aReport_isAboutTheLink_andSaysWhetherItWentIn() = onMain {
        val model = model()
        val filed = mutableListOf<Boolean>()
        model.report(ReportReason.entries.first(), null) { filed += it }
        settle()
        filing = Result.failure(IllegalStateException("offline"))
        model.report(ReportReason.entries.first(), null) { filed += it }
        settle()
        assertEquals(listOf<ReportSubject>(ReportSubject.Link("k7mnp2xq"), ReportSubject.Link("k7mnp2xq")), subjects)
        assertEquals(listOf(true, false), filed)
    }

    @Test
    fun theBoard_isAsPlaced_inTheReadersWords() = onMain {
        val house = sharedRanking.list.copy(
            summary = sharedRanking.list.summary.copy(names = mapOf("uk" to "Усі фільми A24")),
            translations = ListTranslations(mapOf("uk" to mapOf("Hereditary" to "Спадковість", "S" to "Шедевр"))),
        )
        val board = sharedRanking.copy(list = house).boardIn("uk-UA")
        assertEquals("Усі фільми A24", board.title)
        assertEquals("Шедевр", board.tiers.first().label)
        assertEquals(listOf("Moonlight", "Спадковість"), board.tiers.first().items.map(TierItem::title))
        assertEquals(listOf("Midsommar", "Aftersun", "Pearl"), board.tiers.single { it.isPool }.items.map(TierItem::title))
    }
}
