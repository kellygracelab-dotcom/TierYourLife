package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.ListGone
import com.artiuillab.tieryourlife.feature.community.domain.model.PublicationKind
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ShownRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.InlinePublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.community.domain.repository.RecordPublished
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardPublicationController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BoardPublicationControllerTest {
    @Test
    fun oneCardShortDoesNotOffer_andTheLastCardRemembersBeforeShowing() = runTest {
        val h = Harness(this, copy(placed = 19))
        h.controller.loaded(h.visible)
        advanceUntilIdle()
        assertEquals(0, h.community.classified.size)
        assertNull(h.controller.state.value.offer)

        h.replace(copy(placed = 20))
        h.controller.loaded(h.visible)
        advanceUntilIdle()
        val offer = h.controller.state.value.offer!!
        assertEquals(20, offer.placed)
        assertEquals(20, offer.total)
        assertEquals(RankingChoice.Offered, h.repository.board.rankingChoice)
        assertEquals(10L, h.repository.board.originVersion)
        assertTrue(h.community.published.isEmpty())
    }

    // UX review 23.12, item 8: a game's own result has the button, and a copy already done says nothing on opening.
    @Test
    fun aGame_andOpeningACopyAlreadyPlaced_offerNothing() = runTest {
        val opened = Harness(this)
        opened.controller.loaded(opened.visible)
        opened.controller.loaded(opened.visible)
        advanceUntilIdle()
        assertNull(opened.controller.state.value.offer)

        val played = Harness(this, copy(placed = 0))
        played.controller.loaded(played.visible)
        played.replace(copy(placed = 20))
        played.controller.loaded(played.visible, byGame = true)
        advanceUntilIdle()
        assertNull(played.controller.state.value.offer)
        assertTrue(played.community.classified.isEmpty())
    }

    @Test
    fun theLastCardTakenOff_isNotTheLastOnePlaced() = runTest {
        val h = Harness(this, copy(placed = 19))
        h.controller.loaded(h.visible)
        h.replace(copy(placed = 19, total = 19))
        h.controller.loaded(h.visible)
        advanceUntilIdle()
        assertNull(h.controller.state.value.offer)
    }

    @Test
    fun aSmallListIsOfferedOnceEveryCardIsPlaced() = runTest {
        val h = Harness(this, copy(placed = 3, total = 3))
        h.placeLast()
        advanceUntilIdle()
        assertEquals(3, h.controller.state.value.offer!!.placed)
    }

    @Test
    fun dismissAndReopenDoNotOfferAgain_andProgressIsRetained() = runTest {
        val h = Harness(this)
        val arrangement = h.visible.tiers
        h.placeLast()
        advanceUntilIdle()
        h.controller.dismissOffer()
        val reopened = Harness(this, h.repository.board)
        reopened.controller.loaded(reopened.visible)
        advanceUntilIdle()
        assertNull(reopened.controller.state.value.offer)
        assertEquals(arrangement, reopened.repository.board.tiers)
        assertTrue(reopened.community.classified.isEmpty())
    }

    @Test
    fun manuallyChangedCopyDoesNotOfferRanking() = runTest {
        val h = Harness(this)
        h.community.classification = { Result.success(PublicationKind.NewList(BasedOn("source", "Original", "Author"))) }
        h.placeLast()
        advanceUntilIdle()
        assertNull(h.controller.state.value.offer)
        assertNull(h.repository.board.rankingChoice)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun failedOfferPersistenceDoesNotShowAnUnrememberedDialog() = runTest {
        val h = Harness(this)
        h.repository.failChoice = true
        h.placeLast()
        advanceUntilIdle()
        assertNull(h.controller.state.value.offer)
        assertNull(h.repository.board.rankingChoice)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun aGuestsOffer_goesNowhereWithoutAnAccount() = runTest {
        val h = Harness(this, account = Account.Guest)
        val arrangement = h.visible.tiers
        h.placeLast()
        advanceUntilIdle()
        h.controller.shareOffer()
        advanceUntilIdle()
        assertEquals(20, h.controller.state.value.offer!!.placed)
        assertEquals(arrangement, h.repository.board.tiers)
        assertTrue(h.community.published.isEmpty())

        h.accounts.accounts.value = FakeAccountRepository.signedIn
        h.controller.accountChanged()
        h.controller.loaded(h.visible)
        advanceUntilIdle()
        assertTrue(h.community.published.isEmpty())
        assertNull(h.controller.state.value.offer)
    }

    @Test
    fun signedInPublicOfferPostsOnlyAfterChoice_andUsesSourceVersionAndCategoryFallback() = runTest {
        val h = Harness(this, copy().copy(category = null))
        h.placeLast()
        advanceUntilIdle()
        assertTrue(h.community.published.isEmpty())
        h.controller.shareOffer()
        advanceUntilIdle()
        assertEquals(10L, h.community.published.single().originVersion)
        assertEquals("other", h.community.published.single().category)
        assertEquals(0, h.categoryRequests)
        assertEquals(RankingChoice.Ranking, h.repository.board.rankingChoice)
    }

    @Test
    fun manualPublishShowsAuthoritativeTypeBeforeAnyWrite() = runTest {
        val h = Harness(this, copy().copy(rankingChoice = RankingChoice.Private))
        h.community.classification = { Result.success(PublicationKind.NewList()) }
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertTrue(h.controller.state.value.preview!!.kind is PublicationKind.NewList)
        assertTrue(h.community.published.isEmpty())
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertEquals(1, h.community.published.size)
    }

    // SPEC 14.11 п.4: a changed copy of somebody else's list is not a separate list of one's own.
    @Test
    fun aCopyThatDiffersFromItsSource_isRefused_neverPublishedAsASeparateList() = runTest {
        val h = Harness(this, copy().copy(originVersion = null))
        h.community.classification = { Result.success(PublicationKind.NewList(BasedOn("source", "Original", "Author"), sourceVersion = 42)) }
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertNull(h.controller.state.value.preview)
        assertEquals(PublishError.RankInstead, h.controller.state.value.error)
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertTrue(h.community.published.isEmpty())
    }

    // Danylo 16.11: Show in Rankings goes on the tap, with no refusal and no second panel.
    @Test
    fun showInRankings_onACopyWithCardsOfOnesOwn_goesThereAtOnce() = runTest {
        val h = Harness(this, copy().copy(originVersion = 42))
        h.community.classification = { Result.success(PublicationKind.NewList(BasedOn("source", "Original", "Author"), sourceVersion = 42)) }

        h.controller.setPublic(public = true, asRanking = true, direct = true)
        advanceUntilIdle()

        assertNull(h.controller.state.value.error)
        assertNull(h.controller.state.value.offer)
        assertNull(h.controller.state.value.preview)
        assertEquals(listOf("source"), h.community.shownBoards)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun showInRankings_onAnUnchangedCopy_publishesTheRankingAtOnce() = runTest {
        val h = Harness(this, copy())
        h.community.classification = { Result.success(PublicationKind.Ranking("source", 10)) }

        h.controller.setPublic(public = true, asRanking = true, direct = true)
        advanceUntilIdle()

        assertNull(h.controller.state.value.preview)
        assertEquals(10L, h.community.published.single().originVersion)
    }

    @Test
    fun publish_onOnesOwnList_goesAtOnce_orAsksOnlyForTheMissingSection() = runTest {
        val h = Harness(this, copy().copy(takenFrom = null, category = null))
        h.community.classification = { Result.success(PublicationKind.NewList()) }

        h.controller.setPublic(public = true, direct = true)
        advanceUntilIdle()

        assertEquals(1, h.categoryRequests)
        assertNull(h.controller.state.value.preview)
        assertTrue(h.community.published.isEmpty())

        h.replace(h.repository.board.copy(category = "films"))
        h.controller.setPublic(public = true, direct = true)
        advanceUntilIdle()

        assertEquals(1, h.community.published.size)
    }

    // SPEC list-flow К3–К4: what a changed copy can do instead is offered, and goes as the reader's version with their cards.
    @Test
    fun aCopyWithCardsOfOnesOwn_isOfferedToRankings_andGoesThereWithThem() = runTest {
        val h = Harness(this, copy().copy(originVersion = 42))
        h.community.classification = { Result.success(PublicationKind.NewList(BasedOn("source", "Original", "Author"), sourceVersion = 42)) }
        h.controller.setPublic(true)
        advanceUntilIdle()
        val offer = h.controller.state.value.offer!!
        assertEquals(PublicationKind.Ranking("source", 42, ownCards = true), offer.kind)

        h.controller.shareOffer()
        advanceUntilIdle()

        assertTrue(h.community.published.isEmpty())
        assertEquals(listOf("source"), h.community.shownBoards)
        assertEquals("source", h.repository.board.rankingOf)
        assertEquals(RankingChoice.Ranking, h.repository.board.rankingChoice)
    }

    @Test
    fun aCopyWithCardsOfOnesOwn_isOfferedOnceAllArePlaced() = runTest {
        val h = Harness(this, copy().copy(originVersion = 42))
        h.community.classification = { Result.success(PublicationKind.NewList(BasedOn("source", "Original", "Author"), sourceVersion = 42)) }
        h.placeLast()
        advanceUntilIdle()
        assertEquals(PublicationKind.Ranking("source", 42, ownCards = true), h.controller.state.value.offer!!.kind)
    }

    @Test
    fun onlyNewListRequestsCategory_afterExplicitPreviewConfirmation() = runTest {
        val h = Harness(this, copy().copy(category = null))
        h.community.classification = { Result.success(PublicationKind.NewList()) }
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertEquals(0, h.categoryRequests)
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertEquals(1, h.categoryRequests)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun changedLocalRevisionCannotUseOldPreview_andRequiresFreshConfirmation() = runTest {
        val h = Harness(this)
        h.controller.setPublic(true)
        advanceUntilIdle()
        h.replace(h.visible.copy(title = "My edited list"))
        h.community.classification = { Result.success(PublicationKind.NewList()) }
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertTrue(h.community.published.isEmpty())
        assertTrue(h.controller.state.value.preview!!.kind is PublicationKind.NewList)
        assertEquals("My edited list", h.controller.state.value.preview!!.list.title)
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertEquals("My edited list", h.community.published.single().title)
    }

    @Test
    fun databaseEditNotYetShownCannotUseOldPreview() = runTest {
        val h = Harness(this)
        h.controller.setPublic(true)
        advanceUntilIdle()
        h.repository.board = h.visible.copy(title = "Arrived from other phone")
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertTrue(h.community.published.isEmpty())
        assertEquals("Arrived from other phone", h.controller.state.value.preview!!.list.title)
    }

    @Test
    fun latePreflightAfterAccountRoundTripCannotCreatePreviewOrPost() = runTest {
        val h = Harness(this)
        val reply = CompletableDeferred<Result<PublicationKind>>()
        h.community.classification = { reply.await() }
        h.controller.setPublic(true)
        runCurrent()
        h.accounts.accounts.value = Account.Guest
        h.controller.accountChanged()
        h.accounts.accounts.value = FakeAccountRepository.signedIn
        h.controller.accountChanged()
        reply.complete(Result.success(PublicationKind.Ranking("source", 10)))
        advanceUntilIdle()
        assertNull(h.controller.state.value.preview)
        assertFalse(h.controller.state.value.busy)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun accountChangeInvalidatesVisiblePreview() = runTest {
        val h = Harness(this)
        h.controller.setPublic(true)
        advanceUntilIdle()
        h.accounts.accounts.value = Account.SignedIn(email = "b@example.test", photoUrl = null, uid = "B")
        h.controller.accountChanged()
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertNull(h.controller.state.value.preview)
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun existingPublicUpdateKeepsItsType_withoutNewPreflight() = runTest {
        val h = Harness(this, copy().copy(publishedId = "existing"))
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertEquals("existing", h.community.published.single().publishedId)
        assertTrue(h.community.classified.isEmpty())
    }

    @Test
    fun legacyRankingWithdrawRemembersChoice_evenWithoutTakenFrom() = runTest {
        val h = Harness(this, copy().copy(takenFrom = null, rankingOf = "source"))
        h.placeLast()
        h.controller.setPublic(false)
        advanceUntilIdle()
        assertEquals(1, h.withdrawals)
        assertEquals(RankingChoice.Ranking, h.repository.board.rankingChoice)
        assertTrue(h.community.classified.isEmpty())
        assertTrue(h.community.published.isEmpty())
    }

    @Test
    fun sourceChangedRefuses_andExplicitRecheckRetainsLayoutUnbindsIndicesAndNeedsNewPreview() = runTest {
        val h = Harness(this, copy().copy(originVersion = 9))
        val layout = h.visible.tiers.map { it.items.map(TierItem::id) }
        h.community.classification = { board ->
            if (board.originVersion == 9L) Result.failure(PublishRefused(PublishError.SourceChanged))
            else Result.success(PublicationKind.Ranking("source", 10))
        }
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertEquals(PublishError.SourceChanged, h.controller.state.value.error)
        assertTrue(h.community.opened.isEmpty())
        assertTrue(h.community.published.isEmpty())

        h.controller.recheckOriginal()
        advanceUntilIdle()
        assertEquals(listOf("source"), h.community.opened)
        assertEquals(10L, h.repository.board.originVersion)
        assertEquals(layout, h.repository.board.tiers.map { it.items.map(TierItem::id) })
        assertTrue(h.repository.board.tiers.flatMap(Tier::items).all { it.sourceIndex == null })
        assertEquals(PublicationKind.Ranking("source", 10), h.controller.state.value.preview!!.kind)
        assertTrue(h.community.published.isEmpty())
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertEquals(10L, h.community.published.single().originVersion)
    }

    // QA A-D1: an original taken down answered every recheck as changed, and the same question came back for ever.
    @Test
    fun recheckingAnOriginalThatIsGone_saysSo_once() = runTest {
        for ((failure, said) in listOf(ListGone() to PublishError.OriginalGone, IOException("offline") to PublishError.Offline)) {
            val h = Harness(this, copy().copy(originVersion = 9))
            h.community.opening = { Result.failure(failure) }

            h.controller.recheckOriginal()
            advanceUntilIdle()

            assertEquals(said, h.controller.state.value.error)
            assertEquals(9L, h.repository.board.originVersion)
            assertTrue(h.community.published.isEmpty())
        }
    }

    @Test
    fun originalRecheckCannotChangeVersionAfterLocalEditOrAccountChange() = runTest {
        val h = Harness(this, copy().copy(originVersion = 9))
        val opened = CompletableDeferred<Result<PublishedList>>()
        h.community.opening = { opened.await() }
        h.controller.recheckOriginal()
        runCurrent()
        h.replace(h.visible.copy(title = "Edited during recheck"))
        opened.complete(Result.success(original()))
        advanceUntilIdle()
        assertEquals(9L, h.repository.board.originVersion)
        assertNull(h.controller.state.value.preview)
        assertTrue(h.community.published.isEmpty())
    }

    // An older server says only that the list changed: the dialog says so, and its Update goes over it.
    @Test
    fun anUpdateRefusedAsChangedElsewhere_withNothingShown_asksInTheDialog() = runTest {
        val h = Harness(this, elsewhere())
        h.community.publishResult = Result.failure(PublishRefused(PublishError.ChangedElsewhere, revision = 8))
        h.controller.setPublic(true)
        advanceUntilIdle()
        assertEquals(PublishError.ChangedElsewhere, h.controller.state.value.error)
        assertNull(h.controller.comparison.window.value)
        assertEquals(1, h.community.published.size)

        h.community.publishResult = Result.success(Published("existing", "fp"))
        h.controller.updateOverElsewhere()
        advanceUntilIdle()
        assertNull(h.controller.state.value.error)
        assertEquals(2, h.community.published.size)
        assertTrue(h.goingOver.isEmpty())
    }

    // Proxy 14.12: the server shows the list. Both versions side by side; nothing goes until Replace.
    @Test
    fun anUpdateRefusedWithTheListShown_opensTheComparison_andReplaceGoesOverWhatWasShown() = runTest {
        val h = Harness(this, elsewhere())
        val theirs = elsewhere().copy(title = "Films, from the web")
        h.community.publishResult = Result.failure(PublishRefused(PublishError.ChangedElsewhere, 9, PublishedVersion(theirs, revision = 9, waitingForReview = true)))
        h.controller.setPublic(true)
        advanceUntilIdle()

        val window = h.controller.comparison.window.value!!
        assertNull(h.controller.state.value.error)
        assertEquals("Films, from the web", window.publishedTitle)
        assertTrue(window.waitingForReview)
        assertFalse(window.unknownBase || window.changedAgain || window.replacing)
        assertEquals(setOf("board-uid"), h.goingOver)

        h.community.publishResult = Result.success(Published("existing", "fp", revision = 10))
        h.controller.comparison.replace()
        assertTrue(h.controller.comparison.window.value!!.replacing)
        advanceUntilIdle()

        assertNull(h.controller.comparison.window.value)
        assertEquals(9L, h.community.published.last().publishedRevision)
        assertTrue(h.goingOver.isEmpty())
    }

    // Changed again while the author looked: the window shows the newer one and says so; nothing was written.
    @Test
    fun aReplaceRefusedAgain_showsTheNewerList_asChangedAgain() = runTest {
        val h = Harness(this, elsewhere())
        val shown = { revision: Long -> PublishRefused(PublishError.ChangedElsewhere, revision, PublishedVersion(elsewhere(), revision)) }
        h.community.publishResult = Result.failure(shown(9))
        h.controller.setPublic(true)
        advanceUntilIdle()
        h.community.publishResult = Result.failure(shown(11))
        h.controller.comparison.replace()
        advanceUntilIdle()

        val window = h.controller.comparison.window.value!!
        assertTrue(window.changedAgain)
        assertFalse(window.replacing)

        h.controller.comparison.close()
        assertNull(h.controller.comparison.window.value)
        assertEquals(setOf("board-uid"), h.goingOver)
    }

    // A board that moved between phones before the account kept its base: compare first, as the Designer asked.
    @Test
    fun anUnknownBase_comparesBeforeAnything() = runTest {
        val h = Harness(this, elsewhere())
        h.community.publishResult = Result.failure(PublishRefused(PublishError.BaseUnknown, 9, PublishedVersion(elsewhere(), 9)))
        h.controller.setPublic(true)
        advanceUntilIdle()

        assertTrue(h.controller.comparison.window.value!!.unknownBase)
    }

    // No connection: nothing was checked or sent, and a line says so with Try again.
    @Test
    fun anUpdateWithNoConnection_saysItCouldNotCheck() = runTest {
        val h = Harness(this, elsewhere())
        h.community.publishResult = Result.failure(PublishRefused(PublishError.Offline))
        h.controller.setPublic(true)
        advanceUntilIdle()

        assertEquals(1, h.couldNotCheck)
        assertNull(h.controller.state.value.error)
        assertNull(h.controller.comparison.window.value)
    }

    private fun elsewhere() = copy().copy(uid = "board-uid", publishedId = "existing", takenFrom = null, originVersion = null)

    @Test
    fun sourceCanChangeAgainAfterPreview_andServerRefusalStaysVisible() = runTest {
        val h = Harness(this)
        h.community.publishResult = Result.failure(PublishRefused(PublishError.SourceChanged))
        h.controller.setPublic(true)
        advanceUntilIdle()
        h.controller.confirmPreview()
        advanceUntilIdle()
        assertEquals(PublishError.SourceChanged, h.controller.state.value.error)
        assertEquals(1, h.community.published.size)
        assertEquals(0, h.recorded)
    }

    // Danylo 16.11: what settings can put right opens them on the Publication row; the rest is still a dialog.
    @Test
    fun aRefusalPutRightInSettings_isSaidThere_notInADialog() = runTest {
        for ((refusal, dialog) in listOf(PublishError.PictureRefused to false, PublishError.TooLarge to true)) {
            val h = Harness(this, copy().copy(takenFrom = null, originVersion = null))
            h.community.publishResult = Result.failure(PublishRefused(refusal))

            h.controller.setPublic(public = true, asRanking = false, direct = true)
            advanceUntilIdle()

            assertEquals(refusal, h.errors.last())
            assertEquals(if (dialog) refusal else null, h.controller.state.value.error)
        }
    }

    // CI 29.11: the sheet said done before the screen showed the publish on its way, and a reader in between saw neither.
    @Test
    fun aPublishHandedOn_reachesTheScreen_beforeTheSheetSaysTheChecksAreDone() = runTest {
        val h = Harness(this)
        h.community.classification = { Result.success(PublicationKind.NewList()) }
        h.community.publishResult = Result.success(Published("p-1", "fp"))

        h.controller.setPublic(public = true, asRanking = false, direct = true)
        advanceUntilIdle()

        assertEquals(listOf(true), h.checksEndedWhileSheetBusy)
        assertFalse(h.controller.state.value.busy)
    }

    private class Harness(scope: TestScope, board: TierList = copy(), account: Account = FakeAccountRepository.signedIn) {
        val repository = Boards(board)
        val community = Community()
        val goingOver = mutableSetOf<String>()
        val carrier = InlinePublishCarrier(
            scope,
            community,
            RecordPublished(repository, community, goesOver = { uid, over -> if (over) goingOver += uid else goingOver -= uid }),
        )
        val accounts = FakeAccountRepository(account)
        var visible = board
        var categoryRequests = 0
        var withdrawals = 0
        var recorded = 0
        var couldNotCheck = 0
        val errors = mutableListOf<PublishError?>()

        /** The board as it is shown, its last card having just gone to a tier. */
        fun placeLast() {
            val last = visible.tiers.first { !it.isPool }.items.last()
            val before = visible.tiers.map { tier -> if (tier.isPool) tier.copy(items = tier.items + last) else tier.copy(items = tier.items - last) }
            controller.loaded(visible.copy(tiers = before))
            controller.loaded(visible)
        }

        /** Each end of the checks the screen heard of, with whether the sheet's state still said busy then. */
        val checksEndedWhileSheetBusy = mutableListOf<Boolean>()
        val controller: BoardPublicationController = BoardPublicationController(
            repository, community, accounts, scope,
            current = { visible },
            busy = { value, _ -> if (!value) checksEndedWhileSheetBusy += controller.state.value.busy },
            error = { errors += it },
            wantsCategory = { categoryRequests++ },
            takeDown = {
                withdrawals++
                Result.success(null)
            },
            recorded = { _, result ->
                recorded++
                repository.board = repository.board.copy(publishedId = result?.takeUnless { it.ranking }?.id, rankingOf = result?.takeIf { it.ranking }?.id)
            },
            reload = { visible = repository.board },
            carrier = carrier,
            couldNotCheck = { couldNotCheck++ },
            compute = UnconfinedTestDispatcher(scope.testScheduler),
        )

        init {
            // Unconfined: advancing the test runs no background work once the foreground is idle.
            scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { carrier.ended.collect { controller.carried(it) } }
        }

        fun replace(board: TierList) {
            repository.board = board
            visible = board
        }
    }

    private class Boards(var board: TierList) : TierRepository by RecordingTierRepository() {
        var failChoice = false
        override suspend fun getTierListById(id: Long): TierList = board
        override suspend fun setRankingChoice(id: Long, choice: RankingChoice) {
            check(!failChoice)
            board = board.copy(rankingChoice = choice)
        }
        override suspend fun setRankingOf(id: Long, listId: String?) {
            board = board.copy(rankingOf = listId)
        }
        override suspend fun setRankingOrigin(id: Long, sourceVersion: Long) {
            val changedVersion = board.originVersion != null && board.originVersion != sourceVersion
            board = board.copy(
                originVersion = sourceVersion,
                tiers = board.tiers.map { tier ->
                tier.copy(items = tier.items.map { if (changedVersion) it.copy(sourceIndex = null) else it })
            },
            )
        }
    }

    private class Community : FakeCommunityRepository() {
        val classified = mutableListOf<TierList>()
        val published = mutableListOf<TierList>()
        val opened = mutableListOf<String>()
        var classification: suspend (TierList) -> Result<PublicationKind> = { Result.success(PublicationKind.Ranking("source", 10)) }
        var opening: suspend () -> Result<PublishedList> = { Result.success(original()) }
        var publishResult = Result.success(Published("source", "fp", ranking = true))
        override suspend fun classifyPublication(list: TierList): Result<PublicationKind> {
            classified += list
            return classification(list)
        }
        override suspend fun publish(list: TierList): Result<Published> {
            published += list
            return publishResult
        }
        override suspend fun open(id: String): Result<PublishedList> {
            opened += id
            return opening()
        }
        val shownBoards = mutableListOf<String>()
        override suspend fun showBoardInRankings(board: TierList, listId: String, expectedOwnerUid: String): Result<ShownRanking> {
            shownBoards += listId
            return Result.success(ShownRanking(Ranking("me", "Ann", null, emptyList(), emptyList(), 0, mine = true), created = true))
        }
    }

    private companion object {
        fun copy(placed: Int = 20, total: Int = 20): TierList {
            val cards = (0 until total).map { TierItem(id = it.toLong(), title = "Card $it", imageUrl = null, sourceIndex = it) }
            return TierList(
                id = 1, title = "Original", takenFrom = "source", category = "art", uid = "board",
                tiers = listOf(
                    Tier(1, "A", "#000000", "#000000", cards.take(placed)),
                    Tier(2, "Pool", "#000000", "#000000", cards.drop(placed), isPool = true),
                ),
            )
        }
        fun original() = PublishedList(
            PublishedListSummary("source", "Original", "author", "Author", category = "art", itemCount = 20, updatedAtMillis = 10),
            tiers = emptyList(), items = emptyList(),
        )
    }
}
