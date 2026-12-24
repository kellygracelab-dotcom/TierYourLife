package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.model.AppUnverified
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.PageGone
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CachedFeed
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The loading rules of §13, one at a time. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedLoaderTest {

    private val minute = 60_000L
    private val clock = FakeCommunityClock(now = 100 * minute)
    private var answers = ArrayDeque<Result<CommunityPage>>()
    private val asked = mutableListOf<String?>()
    private fun summary(id: String) = PublishedListSummary(
        id = id,
        title = "List $id",
        authorUid = "u",
        authorName = "Author",
        category = ListCategory.Food.id,
        itemCount = 3,
        updatedAtMillis = 0,
    )

    private fun page(vararg ids: String, next: String? = null) = CommunityPage(ids.map(::summary), nextCursor = next)

    private fun TestScope.loader(cache: FakeCommunityFeedCache = FakeCommunityFeedCache()) = FeedLoader(
        key = "explore",
        scope = this,
        cache = cache,
        clock = clock,
    ) { after ->
        asked += after
        answers.removeFirstOrNull() ?: Result.failure(IOException("nothing set up"))
    }

    // A's lists, "Your list" on A's anonymous ones included, must be gone before B sees the tab.
    @Test
    fun somebodyElseSignedInMeanwhile_startsFromNothingAndAsksForThem() = runTest {
        val cache = object : FakeCommunityFeedCache() {
            var who: String? = "uid-a"
            private val keptFor = mutableMapOf<String, String?>()
            override fun reader(): String? = who
            override suspend fun read(key: String): CachedFeed? = super.read(key)?.takeIf { keptFor[key] == who }
            override suspend fun write(key: String, page: CommunityPage, fetchedAtMillis: Long) {
                keptFor[key] = who
                super.write(key, page, fetchedAtMillis)
            }
        }
        answers += Result.success(page("a-list"))
        val loader = loader(cache)
        loader.open()
        advanceUntilIdle()

        cache.who = "uid-b"
        answers += Result.success(page("b-list"))
        loader.open()

        assertEquals(FeedPane(), loader.pane.value)
        advanceUntilIdle()
        assertEquals(listOf("b-list"), loader.pane.value.lists.map { it.id })
        assertEquals(listOf<String?>(null, null), asked)
    }

    // Danylo, 24.12: the first launch showed grey cards for five seconds.
    @Test
    fun theFirstScreen_showsUntilTheAnswer_andNeverOverIt_norIsKeptAsOne() = runTest {
        val cache = FakeCommunityFeedCache()
        val loader = loader(cache)
        loader.showFirst(page("a", next = "a"), 1L)
        assertEquals(listOf("a"), loader.pane.value.lists.map { it.id })
        assertTrue(cache.kept.isEmpty())

        answers += Result.success(page("a", "b"))
        loader.open()
        advanceUntilIdle()
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })

        loader.showFirst(page("late"), 2L)
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun becomingAGuestOnTheFirstLaunch_leavesTheFeedOnScreen() = runTest {
        val cache = object : FakeCommunityFeedCache() {
            var who: String? = null
            override fun reader(): String? = who
        }
        val loader = loader(cache)
        answers += Result.success(page("a", "b"))
        loader.open()
        advanceUntilIdle()

        cache.who = "guest"
        answers += Result.success(page("a", "b"))
        loader.open()

        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun theSamePersonComingBack_asksTheServerAgain() = runTest {
        answers += Result.success(page("a"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        answers += Result.success(page("b", "a"))
        loader.open()
        advanceUntilIdle()

        assertEquals(listOf("b", "a"), loader.pane.value.lists.map { it.id })
        assertEquals(2, asked.size)
    }

    // 409 CURSOR_GONE: the last list on the page went; asking from that cursor again is refused again.
    @Test
    fun aPageThatIsGone_startsTheFeedAgainFromTheTop() = runTest {
        answers += Result.success(page("a", "b", next = "b"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        answers += Result.failure(PageGone())
        answers += Result.success(page("c", "a", next = "a"))
        loader.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(null, "b", null), asked)
        assertEquals(listOf("c", "a"), loader.pane.value.lists.map { it.id })
        assertTrue(loader.pane.value.canLoadMore)
    }

    @Test
    fun aPageThatFailsOtherwise_keepsItsCursorForTheNextTry() = runTest {
        answers += Result.success(page("a", "b", next = "b"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        answers += Result.failure(IOException("offline"))
        loader.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(null, "b"), asked)
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
    }

    // Danylo 19.12: the end of the feed sat still. While the page is on its way the foot shows it, and a failure says so.
    @Test
    fun theNextPage_isShownComing_andAFailureIsSaid_andAskedAgainAtMostOnceInTenSeconds() = runTest {
        answers += Result.success(page("a", "b", next = "b"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        val slow = CompletableDeferred<Result<CommunityPage>>()
        val waiting = FeedLoader(key = "explore", scope = this, cache = FakeCommunityFeedCache(), clock = clock) { after ->
            asked += after
            if (after == null) Result.success(page("a", "b", next = "b")) else slow.await()
        }
        waiting.open()
        advanceUntilIdle()
        waiting.loadMore()
        runCurrent()
        assertTrue(waiting.pane.value.loadingMore)
        assertFalse(waiting.pane.value.moreFailed)
        slow.complete(Result.failure(IOException("offline")))
        advanceUntilIdle()
        assertFalse(waiting.pane.value.loadingMore)
        assertTrue(waiting.pane.value.moreFailed)

        answers += Result.failure(IOException("offline"))
        loader.loadMore()
        advanceUntilIdle()
        assertTrue(loader.pane.value.moreFailed)
        val before = asked.size
        // Scrolling near the end again does not keep asking at once; Try again does.
        loader.loadMore()
        advanceUntilIdle()
        assertEquals(before, asked.size)
        answers += Result.failure(IOException("offline"))
        loader.retryMore()
        advanceUntilIdle()
        assertEquals(before + 1, asked.size)

        // Back at the end ten seconds later, it asks by itself.
        clock.now += 10_000
        answers += Result.success(page("c"))
        loader.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("a", "b", "c"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.moreFailed)
    }

    @Test
    fun theNetworkComingBack_asksAgainForAPageThatFailed() = runTest {
        answers += Result.success(page("a", next = "a"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()
        answers += Result.failure(IOException("offline"))
        loader.loadMore()
        advanceUntilIdle()

        answers += Result.success(page("b"))
        loader.onNetworkBack()
        advanceUntilIdle()

        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.moreFailed)
    }

    // QA 19.12, L2: a next page still out when a first page landed blocked Try again for as long as it hung.
    @Test
    fun aNextPageStillOut_whenAFirstPageLands_givesWayToTryAgain() = runTest {
        val hung = CompletableDeferred<Result<CommunityPage>>()
        var calls = 0
        val loader = FeedLoader("explore", backgroundScope, FakeCommunityFeedCache(), clock) { after ->
            asked += after
            calls++
            if (calls == 2) hung.await() else answers.removeFirstOrNull() ?: Result.failure(IOException("nothing set up"))
        }
        answers += Result.success(page("a", next = "a"))
        loader.open()
        runCurrent()
        loader.loadMore()
        runCurrent()
        assertTrue(loader.pane.value.loadingMore)

        answers += Result.success(page("a", next = "a"))
        loader.pullToRefresh()
        runCurrent()
        assertFalse(loader.pane.value.loadingMore)

        answers += Result.success(page("b"))
        loader.retryMore()
        runCurrent()
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
        hung.complete(Result.success(page("x")))
        runCurrent()
        assertEquals("the old cursor's page never lands", listOf("a", "b"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun aFreshFirstPage_clearsAFailedNextOne() = runTest {
        answers += Result.success(page("a", next = "a"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()
        answers += Result.failure(IOException("offline"))
        loader.loadMore()
        advanceUntilIdle()

        answers += Result.success(page("a", "z", next = "z"))
        loader.pullToRefresh()
        advanceUntilIdle()

        assertFalse(loader.pane.value.moreFailed)
    }

    @Test
    fun aKeptFeedShowsAtOnce_beforeTheServerAnswers() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = clock.now - minute)))
        val gate = CompletableDeferred<Result<CommunityPage>>()
        val loader = FeedLoader("explore", backgroundScope, cache, clock) { gate.await() }

        loader.open()
        runCurrent()

        assertEquals(listOf("a"), loader.pane.value.lists.map { it.id })
        assertEquals(FeedPhase.Ready, loader.pane.value.phase)
        gate.complete(Result.success(page("b", "a")))
        runCurrent()
        assertEquals(listOf("b", "a"), loader.pane.value.lists.map { it.id })
    }

    // SPEC list-flow К6: a kept page a minute old is still asked for again, not shown for five minutes.
    @Test
    fun aKeptFeedOnlyAMinuteOld_isStillRefreshedInPlaceWhenNotScrolled() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = clock.now - minute)))
        answers += Result.success(page("b", "a"))
        val loader = loader(cache)

        loader.open()
        advanceUntilIdle()

        assertEquals(listOf("b", "a"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.newListsWaiting)
        assertEquals(clock.now, cache.kept.getValue("explore").fetchedAtMillis)
    }

    @Test
    fun anAnswerWhileScrolledDown_isHeldBehindThePill() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = clock.now - 6 * minute)))
        answers += Result.success(page("b", "a"))
        val loader = loader(cache)
        loader.onScrolledDown(true)

        loader.open()
        advanceUntilIdle()

        assertEquals(listOf("a"), loader.pane.value.lists.map { it.id })
        assertTrue(loader.pane.value.newListsWaiting)

        loader.applyHeld()
        assertEquals(listOf("b", "a"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.newListsWaiting)
    }

    @Test
    fun scrollingBackToTheTop_appliesWhatWasHeld() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = clock.now - 6 * minute)))
        answers += Result.success(page("b"))
        val loader = loader(cache)
        loader.onScrolledDown(true)
        loader.open()
        advanceUntilIdle()

        loader.onScrolledDown(false)

        assertEquals(listOf("b"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun firstOpenWithoutAnythingKept_failsIntoTheErrorBlock() = runTest {
        answers += Result.failure(IOException("offline"))
        val loader = loader()

        loader.open()
        advanceUntilIdle()

        assertEquals(FeedPhase.Failed, loader.pane.value.phase)
        assertFalse(loader.pane.value.unverified)
    }

    @Test
    fun anInstallationTheProxyWillNotVouchFor_failsSayingSo_notAsALostConnection() = runTest {
        answers += Result.failure(AppUnverified())
        answers += Result.success(page("a"))
        val loader = loader()

        loader.open()
        advanceUntilIdle()

        assertEquals(FeedPhase.Failed, loader.pane.value.phase)
        assertTrue(loader.pane.value.unverified)

        loader.retry()
        advanceUntilIdle()

        assertEquals(FeedPhase.Ready, loader.pane.value.phase)
        assertFalse(loader.pane.value.unverified)
    }

    // Codex BU07: a server that answered with a failure was told as a lost connection.
    @Test
    fun feedFailureMessageMatchesCauseAndCache() = runTest {
        answers += Result.failure(IOException("offline"))
        val offline = loader()
        offline.open()
        advanceUntilIdle()
        assertFalse(offline.pane.value.serverDown)

        answers += Result.failure(IllegalStateException("HTTP 503"))
        val down = loader()
        down.open()
        advanceUntilIdle()
        assertEquals(FeedPhase.Failed, down.pane.value.phase)
        assertTrue(down.pane.value.serverDown)
        assertFalse(down.pane.value.unverified)

        answers += Result.failure(AppUnverified())
        val unverified = loader()
        unverified.open()
        advanceUntilIdle()
        assertTrue(unverified.pane.value.unverified)
        assertFalse(unverified.pane.value.serverDown)

        val oldAt = clock.now - 2 * 60 * minute
        answers += Result.failure(IllegalStateException("HTTP 503"))
        val kept = loader(FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = oldAt))))
        kept.open()
        advanceUntilIdle()
        assertEquals(listOf("a"), kept.pane.value.lists.map { it.id })
        assertEquals(oldAt, kept.pane.value.offlineSinceMillis)
        assertTrue(kept.pane.value.serverDown)

        answers += Result.success(page("b"))
        kept.retry()
        advanceUntilIdle()
        assertFalse(kept.pane.value.serverDown)
    }

    @Test
    fun aFailureKeepsTheKeptFeed_andTheStripOnlyWhenItIsOverAnHourOld() = runTest {
        val recent = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = clock.now - 30 * minute)))
        answers += Result.failure(IOException("offline"))
        val young = loader(recent)
        young.open()
        advanceUntilIdle()
        assertEquals(listOf("a"), young.pane.value.lists.map { it.id })
        assertNull(young.pane.value.offlineSinceMillis)

        val oldAt = clock.now - 2 * 60 * minute
        val old = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = oldAt)))
        answers += Result.failure(IOException("offline"))
        val stale = loader(old)
        stale.open()
        advanceUntilIdle()
        assertEquals(oldAt, stale.pane.value.offlineSinceMillis)
    }

    @Test
    fun aFailedPull_saysSoInASnackbarAndNotTheStrip() = runTest {
        val keptAt = clock.now - 2 * 60 * minute
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a"), fetchedAtMillis = keptAt)))
        answers += Result.success(page("a"))
        val loader = loader(cache)
        loader.open()
        advanceUntilIdle()

        answers += Result.failure(IOException("offline"))
        loader.pullToRefresh()
        advanceUntilIdle()

        assertEquals(FeedNotice.RefreshFailed(clock.now), loader.notices.first())
        assertNull(loader.pane.value.offlineSinceMillis)
        assertFalse(loader.pane.value.refreshing)
    }

    @Test
    fun theNetworkComingBack_retriesAFailedFeed_atMostOnceInTenSeconds() = runTest {
        answers += Result.failure(IOException("offline"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        answers += Result.failure(IOException("still offline"))
        loader.onNetworkBack()
        advanceUntilIdle()
        loader.onNetworkBack()
        advanceUntilIdle()
        assertEquals(2, asked.size)

        clock.now += 10_000
        answers += Result.success(page("a"))
        loader.onNetworkBack()
        advanceUntilIdle()
        assertEquals(3, asked.size)
        assertEquals(FeedPhase.Ready, loader.pane.value.phase)
    }

    @Test
    fun moreLists_followTheCursor_withoutRepeats() = runTest {
        answers += Result.success(page("a", "b", next = "c1"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        answers += Result.success(page("b", "c"))
        loader.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(null, "c1"), asked)
        assertEquals(listOf("a", "b", "c"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.canLoadMore)
    }

    @Test
    fun hiddenLists_leaveWithANoteWhereTheyWere() = runTest {
        val hidden = mutableSetOf<String>()
        answers += Result.success(page("a", "b"))
        val loader = FeedLoader("explore", this, FakeCommunityFeedCache(), clock, visible = { it.id !in hidden }) { answers.removeFirst() }
        loader.open()
        advanceUntilIdle()

        hidden += "a"
        loader.refilter(justHidden = mapOf("a" to true))
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
        assertEquals(mapOf("a" to true), loader.pane.value.justHidden)

        loader.refilter(justHidden = emptyMap())
        assertEquals(listOf("b"), loader.pane.value.lists.map { it.id })
    }

    // Danylo 19.12, Play 772: the kept page had no cursor, the foot said the lists ended, then more came.
    @Test
    fun aKeptPageNotYetAnswered_isNotTheEnd_itsFootWaitsForTheFirstPage_thenAsksForTheNext() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a", "b"), fetchedAtMillis = clock.now - minute)))
        val first = CompletableDeferred<Result<CommunityPage>>()
        val loader = FeedLoader(key = "explore", scope = this, cache = cache, clock = clock) { after ->
            asked += after
            if (after == null) first.await() else Result.success(page("c"))
        }
        loader.open()
        runCurrent()
        assertEquals(listOf("a", "b"), loader.pane.value.lists.map { it.id })
        assertTrue(loader.pane.value.canLoadMore)

        loader.loadMore()
        runCurrent()
        assertTrue(loader.pane.value.loadingMore)
        assertEquals(listOf<String?>(null), asked)

        first.complete(Result.success(page("a", "b", next = "b")))
        advanceUntilIdle()
        assertEquals(listOf(null, "b"), asked)
        assertEquals(listOf("a", "b", "c"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.loadingMore)
        assertFalse(loader.pane.value.canLoadMore)
    }

    @Test
    fun atTheFootOfAKeptPage_anAnswerThatWouldWaitBehindThePill_comesInUnderIt_withItsCursor() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a", "b"), fetchedAtMillis = clock.now - minute)))
        val first = CompletableDeferred<Result<CommunityPage>>()
        val loader = FeedLoader(key = "explore", scope = this, cache = cache, clock = clock) { after ->
            asked += after
            if (after == null) first.await() else Result.success(page("d"))
        }
        loader.open()
        runCurrent()
        loader.onScrolledDown(true)
        loader.loadMore()
        runCurrent()

        first.complete(Result.success(page("x", "a", "b", "c", next = "c")))
        advanceUntilIdle()
        assertEquals(listOf("a", "b", "x", "c"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.newListsWaiting)
        assertFalse(loader.pane.value.loadingMore)

        loader.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(null, "c"), asked)
        assertEquals(listOf("a", "b", "x", "c", "d"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun anAnswerWaitingBehindThePill_givesTheFootOfTheKeptPageItsNextLists() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a", "b"), fetchedAtMillis = clock.now - minute)))
        answers += Result.success(page("x", "a", "b", next = "b"))
        val loader = loader(cache)
        loader.onScrolledDown(true)
        loader.open()
        advanceUntilIdle()
        assertTrue(loader.pane.value.newListsWaiting)

        loader.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("a", "b", "x"), loader.pane.value.lists.map { it.id })
        assertTrue(loader.pane.value.canLoadMore)
    }

    @Test
    fun theFirstPageFailing_whileTheFootOfAKeptPageWaits_isSaid_andTryAgainAsksAgain() = runTest {
        val cache = FakeCommunityFeedCache(mapOf("explore" to CachedFeed(page("a", "b"), fetchedAtMillis = clock.now - minute)))
        val first = CompletableDeferred<Result<CommunityPage>>()
        val loader = FeedLoader(key = "explore", scope = this, cache = cache, clock = clock) { after ->
            asked += after
            if (after == null && asked.size == 1) first.await() else Result.success(if (after == null) page("a", "b", next = "b") else page("c"))
        }
        loader.open()
        runCurrent()
        loader.loadMore()
        runCurrent()
        first.complete(Result.failure(IOException("offline")))
        advanceUntilIdle()
        assertFalse(loader.pane.value.loadingMore)
        assertTrue(loader.pane.value.moreFailed)

        loader.retryMore()
        advanceUntilIdle()
        assertEquals(listOf(null, null, "b"), asked)
        assertEquals(listOf("a", "b", "c"), loader.pane.value.lists.map { it.id })
        assertFalse(loader.pane.value.moreFailed)
    }

    @Test
    fun anAnsweredPageWithNoCursor_isTheEnd_andAsksNothingMore() = runTest {
        answers += Result.success(page("a", "b"))
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        loader.loadMore()
        advanceUntilIdle()
        assertEquals(listOf<String?>(null), asked)
        assertFalse(loader.pane.value.canLoadMore)
        assertFalse(loader.pane.value.loadingMore)
    }
}
