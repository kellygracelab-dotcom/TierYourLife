package com.artiuillab.tieryourlife.feature.community.presentation.topic

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityNetwork
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.TargetIsStaff
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.presentation.feed.CommunityFeed
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.signedInFollows
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.CommunityRoute
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val pokemon = Topic(
    id = "t1",
    name = "Pokémon",
    section = ListCategory.Games.id,
    status = TopicStatus.Approved,
    followerCount = 3,
)

class TopicViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun theHeader_isRightFromTheRoute_beforeTheServerAnswers() = runBlocking {
        val viewModel = topicFor(TopicFake(answers = false))

        val state = viewModel.state.value

        assertEquals("Pokémon", state.name)
        assertEquals(ListCategory.Games.id, state.section)
        assertNull(state.topic)
    }

    @Test
    fun thePartOfThePictureTheTileShowed_isThePartTheHeaderOpensOn() = runBlocking {
        val tile = pokemon.copy(pictureUrl = "https://i/pikachu.jpg", pictureFocus = CoverFocus(0.5f, 0.2f, 1.5f))
        val route = CommunityRoute.Topic.of(tile)
        val viewModel = topicFor(
            TopicFake(answers = false),
            route = mapOf("topicId" to route.topicId, "picture" to route.picture, "pictureFocus" to route.pictureFocus),
        )

        assertEquals(CoverFocus(0.5f, 0.2f, 1.5f), viewModel.state.value.pictureFocus)
        assertEquals("a centre chosen on purpose stays", CoverFocus.CENTRED, CommunityRoute.Topic(topicId = "t1", pictureFocus = "0.5,0.5,1.0").focus)
        assertNull(CommunityRoute.Topic(topicId = "t1", pictureFocus = "nonsense").focus)
    }

    @Test
    fun aNextPageThatFails_isSaid_andAskedAgainByTryAgain_orAtTheEndTenSecondsLater() = runBlocking {
        val more = ArrayDeque(
            listOf(
                Result.failure<CommunityPage>(IOException("offline")),
                Result.failure(IOException("offline")),
                Result.success(CommunityPage(listOf(published("b")))),
            ),
        )
        val clock = FakeCommunityClock(now = 1_000_000)
        val viewModel = topicFor(TopicFake(lists = listOf(published("a")), more = more), clock = clock)
        viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.canLoadMore == true }

        viewModel.loadMore()
        viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.moreFailed == true }
        viewModel.loadMore()
        assertEquals("the end again at once does not ask again", 2, more.size)

        viewModel.retryMore()
        viewModel.state.firstWithin { more.size == 1 && (it.feed as? CommunityFeed.Ready)?.moreFailed == true }

        clock.now += 10_000
        viewModel.loadMore()
        val shown = viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.lists?.size == 2 }.feed as CommunityFeed.Ready
        assertFalse(shown.moreFailed)
    }

    // QA 19.12, L1: the topic's foot waited for Try again even after the phone was back online.
    @Test
    fun theNetworkComingBack_asksAgainForATopicsPageThatFailed() = runBlocking {
        val more = ArrayDeque(listOf(Result.failure<CommunityPage>(IOException("offline")), Result.success(CommunityPage(listOf(published("b"))))))
        val network = FakeCommunityNetwork()
        val viewModel = topicFor(TopicFake(lists = listOf(published("a")), more = more), network = network)
        viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.canLoadMore == true }
        viewModel.loadMore()
        viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.moreFailed == true }

        network.comeBack()

        val shown = viewModel.state.firstWithin { (it.feed as? CommunityFeed.Ready)?.lists?.size == 2 }.feed as CommunityFeed.Ready
        assertFalse(shown.moreFailed)
    }

    @Test
    fun theServersTopic_fillsTheCountsIn() = runBlocking {
        val viewModel = topicFor(TopicFake())

        val state = viewModel.state.firstWithin { it.topic != null }

        assertEquals(pokemon, state.topic)
        assertFalse(state.headerFailed)
    }

    // Newest asked, then Popular before it answered: the first answer must not land on top of the second.
    @Test
    fun aSortChosenWhileTheLastOneLoads_isTheOneThatShows() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val community = TopicFake(lists = listOf(published("a")), recentGate = gate)
        val viewModel = topicFor(community)
        viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }

        viewModel.selectSort(FeedSort.Recent)
        viewModel.selectSort(FeedSort.Popular)
        viewModel.state.firstWithin { it.sort == FeedSort.Popular && it.feed is CommunityFeed.Ready }
        gate.complete(Unit)
        delay(SETTLE_MILLIS)

        assertEquals(listOf("a"), (viewModel.state.value.feed as CommunityFeed.Ready).lists.map { it.id })
    }

    @Test
    fun aTopicTheServerWillNotDescribe_stillShowsItsLists() = runBlocking {
        val community = TopicFake(answers = false, lists = listOf(published("a")))
        val viewModel = topicFor(community)

        val state = viewModel.state.firstWithin { it.headerFailed && it.feed is CommunityFeed.Ready }

        assertEquals(listOf("a"), (state.feed as CommunityFeed.Ready).lists.map { it.id })
    }

    @Test
    fun theLists_areTheTopicsOwn_withoutWhatIsHidden() = runBlocking {
        val preferences = FakeAppPreferences().apply { hideList("b", "Hidden one") }
        val community = TopicFake(lists = listOf(published("a"), published("b")))
        val viewModel = topicFor(community, preferences)

        val state = viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }

        assertEquals(listOf("a"), (state.feed as CommunityFeed.Ready).lists.map { it.id })
        assertEquals(listOf("t1"), community.topicsAsked)
    }

    @Test
    fun itOpensOnPopular_andAnotherOrderAsksAgain() = runBlocking {
        val community = TopicFake(lists = listOf(published("a")))
        val viewModel = topicFor(community)
        viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }

        viewModel.selectSort(FeedSort.Recent)
        val asked = community.sortsAsked.firstWithin { it.size == 2 }

        assertEquals(listOf(FeedSort.Popular, FeedSort.Recent), asked)
    }

    @Test
    fun following_answersAtOnce_andTellsTheServer() = runBlocking {
        val community = TopicFake()
        val viewModel = topicFor(community)
        viewModel.state.firstWithin { it.topic != null }

        viewModel.toggleFollow()

        val now = viewModel.state.value.topic!!
        assertTrue(now.following)
        assertEquals("t1", withTimeout(WAIT_MILLIS) { community.followAsked.await() })
    }

    @Test
    fun aRefusedFollow_goesBackToHowItWas() = runBlocking {
        val viewModel = topicFor(TopicFake(refuses = true))
        viewModel.state.firstWithin { it.topic != null }

        viewModel.toggleFollow()

        val back = viewModel.state.firstWithin { it.topic?.following == false }
        assertEquals(pokemon, back.topic)
        assertEquals(FollowRefusal.Follow, withTimeout(WAIT_MILLIS) { viewModel.followRefusals.first() })
    }

    @Test
    fun aGuestsFollow_asksForASignIn_andTheSignInFollows() = runBlocking {
        val accounts = FakeAccountRepository()
        val community = TopicFake()
        val viewModel = topicFor(community, afterSignIn = FollowAfterSignIn(accounts))
        viewModel.state.firstWithin { it.topic != null }

        viewModel.toggleFollow()

        withTimeout(WAIT_MILLIS) { viewModel.signInRequests.first() }
        assertFalse(viewModel.state.value.topic!!.following)
        accounts.accounts.value = FakeAccountRepository.signedIn
        assertEquals("t1", withTimeout(WAIT_MILLIS) { community.followAsked.await() })
        viewModel.state.firstWithin { it.topic?.following == true }
        Unit
    }

    // The list is fine, it is just not of this topic: a moderator moves it, nothing disappears.
    @Test
    fun notThisTopic_isAReportThatHidesNothing() = runBlocking {
        val community = TopicFake(lists = listOf(published("a")))
        val viewModel = topicFor(community)
        val shown = viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }

        viewModel.notThisTopic((shown.feed as CommunityFeed.Ready).lists.single())

        assertEquals("a" to ReportReason.WrongCategory, withTimeout(WAIT_MILLIS) { community.reported.await() })
        assertEquals(listOf("a"), (viewModel.state.value.feed as CommunityFeed.Ready).lists.map { it.id })
    }

    @Test
    fun reportingAStaffMembersList_eitherWay_saysOnlyTheOwnerActsOnIt() = runBlocking {
        val viewModel = topicFor(TopicFake(lists = listOf(published("a")), reportRefusal = TargetIsStaff()))
        val list = (viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }.feed as CommunityFeed.Ready).lists.single()

        viewModel.notThisTopic(list)
        assertEquals(UserMessage.TargetIsStaff, withTimeout(WAIT_MILLIS) { viewModel.userMessages.first() })
        viewModel.report(list, ReportReason.Spam, null)
        assertEquals(UserMessage.TargetIsStaff, withTimeout(WAIT_MILLIS) { viewModel.userMessages.first() })
    }

    // Codex AU16: hiding the author from a report's receipt in a topic hides their lists there, now and when it opens again.
    @Test
    fun hidingAnAuthorFromATopic_hidesTheirLists_andKeepsThemHidden() = runBlocking {
        val preferences = FakeAppPreferences()
        val community = TopicFake(lists = listOf(published("a"), published("b")))
        val viewModel = topicFor(community, preferences)
        viewModel.state.firstWithin { it.feed is CommunityFeed.Ready }

        viewModel.hideAuthor("author-a", "Ann")
        val now = (viewModel.state.value.feed as CommunityFeed.Ready).lists.map { it.id }
        val again = topicFor(community, preferences).state.firstWithin { it.feed is CommunityFeed.Ready }

        assertEquals(listOf("b"), now)
        assertEquals(listOf("b"), (again.feed as CommunityFeed.Ready).lists.map { it.id })
    }

    @Test
    fun aTopicReport_isReceiptedOnlyOnceTheServerTookIt() = runBlocking {
        val taken = topicFor(TopicFake(lists = listOf(published("a"))))
        val refused = topicFor(TopicFake(lists = listOf(published("a")), reportRefusal = TargetIsStaff()))
        val list = (taken.state.firstWithin { it.feed is CommunityFeed.Ready }.feed as CommunityFeed.Ready).lists.single()
        refused.state.firstWithin { it.feed is CommunityFeed.Ready }
        val answers = CompletableDeferred<Boolean>()
        val refusals = CompletableDeferred<Boolean>()

        taken.report(list, ReportReason.Spam, null) { answers.complete(it) }
        refused.report(list, ReportReason.Spam, null) { refusals.complete(it) }

        assertTrue(withTimeout(WAIT_MILLIS) { answers.await() })
        assertFalse(withTimeout(WAIT_MILLIS) { refusals.await() })
    }

    private fun topicFor(
        community: TopicFake,
        preferences: FakeAppPreferences = FakeAppPreferences(),
        afterSignIn: FollowAfterSignIn = signedInFollows(),
        route: Map<String, Any?> = mapOf("topicId" to "t1", "name" to "Pokémon", "section" to "games"),
        network: FakeCommunityNetwork = FakeCommunityNetwork(),
        clock: FakeCommunityClock = FakeCommunityClock(),
    ) = TopicViewModel(
        community = community,
        preferences = preferences,
        afterSignIn = afterSignIn,
        savedStateHandle = SavedStateHandle(route),
        network = network,
        clock = clock,
    )

    private fun published(id: String) = PublishedListSummary(
        id = id,
        title = "List $id",
        authorUid = "author-$id",
        authorName = "Olena M.",
        category = ListCategory.Games.id,
        itemCount = 12,
        updatedAtMillis = 0,
        topicId = "t1",
        topicName = "Pokémon",
    )
}

private class TopicFake(
    private val answers: Boolean = true,
    private val lists: List<PublishedListSummary> = emptyList(),
    private val refuses: Boolean = false,
    private val reportRefusal: Throwable? = null,
    /** Held while a request for the newest lists is in flight; the rest answer at once. */
    private val recentGate: CompletableDeferred<Unit>? = null,
    /** The pages after the first, in turn; with them the first page says there is more. */
    private val more: ArrayDeque<Result<CommunityPage>>? = null,
) : FakeCommunityRepository() {
    val topicsAsked = mutableListOf<String?>()

    // A flow, not a list: waiting on the view model's state cannot see it change,
    // since the state after the second answer equals the one before it.
    val sortsAsked = MutableStateFlow<List<FeedSort>>(emptyList())
    val followAsked = CompletableDeferred<String>()
    val reported = CompletableDeferred<Pair<String, ReportReason>>()

    override suspend fun topic(id: String): Result<Topic> =
        if (answers) Result.success(pokemon) else Result.failure(IllegalStateException("offline"))

    override suspend fun feed(
        category: String?,
        query: String?,
        author: String?,
        after: String?,
        sort: FeedSort,
        following: Boolean,
        topic: String?,
    ): Result<CommunityPage> {
        topicsAsked += topic
        sortsAsked.update { it + sort }
        if (sort == FeedSort.Recent && recentGate != null) {
            recentGate.await()
            return Result.success(CommunityPage(emptyList()))
        }
        if (more != null) return if (after == null) Result.success(CommunityPage(lists, nextCursor = "next")) else more.removeFirst()
        return Result.success(CommunityPage(lists))
    }

    override suspend fun followTopic(id: String): Result<Unit> {
        followAsked.complete(id)
        return if (refuses) Result.failure(IllegalStateException("offline")) else Result.success(Unit)
    }

    override suspend fun report(publishedId: String, reason: ReportReason, note: String?): Result<Unit> {
        reported.complete(publishedId to reason)
        return reportRefusal?.let { Result.failure(it) } ?: Result.success(Unit)
    }
}

private const val WAIT_MILLIS = 5_000L
private const val SETTLE_MILLIS = 200L
