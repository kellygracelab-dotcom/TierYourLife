package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The board's publication on its own, without the screen's ViewModel around it. */
class BoardPublishingTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun stop() = scope.cancel()

    private inner class Harness(
        list: TierList = boardWithOneCard(),
        publishedId: String? = null,
        val community: FakeCommunityRepositoryForDetail = FakeCommunityRepositoryForDetail(),
        val preferences: FakeAppPreferences = FakeAppPreferences(),
        initial: TierDetailScreenState = TierDetailScreenState(),
    ) {
        val repository = FakeTierRepository(list, publishedId)
        var board: TierList = list.copy(publishedId = publishedId)
        val screen = MutableStateFlow(initial)
        val messages = UserMessages()
        val usage = RecordingUsage()
        val reloads = MutableStateFlow(0)
        val publishing = BoardPublishing(
            1, repository, community, FakeAccountRepository(FakeAccountRepository.signedIn), preferences, usage, scope, screen, messages, null,
            shown = { board },
            edit = { change -> board = change(board) },
            reload = {
                board = repository.getTierListById(1)!!
                reloads.update { it + 1 }
            },
        ).also { it.start() }
    }

    @Test
    fun theStanding_isReadFromWhatTheLastCheckSaid() {
        val h = Harness(publishedId = "p-1")
        h.preferences.setAwaitingApproval(setOf("p-1"))
        h.preferences.setRefusedUpdates(mapOf("p-1" to "Words in a card"))
        h.preferences.setUpdateGoesOver(h.board.uid, true)

        h.publishing.readStanding(h.board)

        val publish = h.screen.value.publish
        assertTrue(publish.awaitingApproval)
        assertEquals(UpdateReview.Refused("Words in a card"), publish.updateReview)
        assertTrue(publish.changedElsewhere)

        // A board that is not out has no standing, whatever is remembered.
        h.publishing.readStanding(h.board.copy(publishedId = null))
        assertFalse(h.screen.value.publish.awaitingApproval)
        assertNull(h.screen.value.publish.updateReview)
        assertFalse(h.screen.value.publish.changedElsewhere)
    }

    @Test
    fun nothingToPublish_goesOnceTheBoardHasCards_aServerRefusalStays() {
        val empty = Harness(initial = TierDetailScreenState(publish = PublishState(error = PublishError.NothingToPublish)))
        empty.publishing.read(empty.board)
        assertNull(empty.screen.value.publish.error)

        val refused = Harness(initial = TierDetailScreenState(publish = PublishState(error = PublishError.TopicUnavailable)))
        refused.publishing.read(refused.board)
        assertEquals(PublishError.TopicUnavailable, refused.screen.value.publish.error)
    }

    @Test
    fun published_waitingForApproval_isWrittenOntoTheBoard_rememberedAndSaid() = runBlocking<Unit> {
        val h = Harness(community = FakeCommunityRepositoryForDetail(publishResult = Result.success(Published("p-1", "sent", awaitingApproval = true))))
        val said = async { h.messages.flow.first() }

        withContext(Dispatchers.Main) { h.publishing.setPublic(true) }
        h.publishing.publication.state.firstWithin { !it.busy }
        if (h.publishing.publication.state.value.preview != null) withContext(Dispatchers.Main) { h.publishing.publication.confirmPreview() }
        h.screen.firstWithin { it.publish.awaitingApproval && !it.publish.publishing }

        assertEquals(UserMessage.Published(updated = false, awaitingApproval = true), withTimeout(WAIT_MS) { said.await() })
        assertEquals("p-1", h.board.publishedId)
        assertEquals(setOf("p-1"), h.preferences.awaitingApproval())
        assertEquals(listOf(UsageStep.Published), h.usage.steps)
    }

    @Test
    fun deleted_aListOutComesDownFirst_thenGoesToTheTrash() = runBlocking<Unit> {
        val h = Harness(publishedId = "p-1")
        val gone = CompletableDeferred<Unit>()

        withContext(Dispatchers.Main) { h.publishing.delete { gone.complete(Unit) } }
        withTimeout(WAIT_MS) { gone.await() }

        assertEquals(listOf("p-1"), h.community.unpublished)
        assertEquals(listOf(1L to null), h.repository.publishedIds)
        assertEquals(listOf(1L), h.repository.deletedLists)
    }

    @Test
    fun deleted_aListThatWillNotComeDown_staysHere_andSaysSo() = runBlocking<Unit> {
        val h = Harness(publishedId = "p-1", community = FakeCommunityRepositoryForDetail(unpublishResult = Result.failure(IllegalStateException("500"))))
        val said = async { h.messages.flow.first() }
        var gone = false

        withContext(Dispatchers.Main) { h.publishing.delete { gone = true } }

        assertEquals(UserMessage.PublishedListStillPublic, withTimeout(WAIT_MS) { said.await() })
        assertFalse(gone)
        assertEquals(emptyList<Long>(), h.repository.deletedLists)
    }

    // Restored on a fresh install: the account kept the topic's id but never its name (QA 16.12).
    @Test
    fun aBoardRestoredWithATopic_learnsTheTopicsName_andKeepsIt() = runBlocking<Unit> {
        val h = Harness(list = boardWithOneCard().copy(topicId = "t1", topicName = null), publishedId = "p-1")

        withContext(Dispatchers.Main) { h.publishing.read(h.board) }
        withTimeout(WAIT_MS) { while (h.repository.topicsSet.isEmpty()) delay(10) }
        withContext(Dispatchers.Main) { h.publishing.read(h.board) }

        assertEquals(listOf(listOf(1L, "t1", "Oscars 2025", null)), h.repository.topicsSet)
        assertEquals("Oscars 2025", h.board.topicName)
        assertEquals("t1", h.board.topicId)
    }

    @Test
    fun aBoardThatNamesItsTopic_orWaitsOnANewOne_asksNothing() = runBlocking<Unit> {
        val named = Harness(list = boardWithOneCard().copy(topicId = "t1", topicName = "Studio Ghibli"))
        val waiting = Harness(list = boardWithOneCard().copy(topicId = "t1", topicName = null, newTopicName = "Ghibli films"))

        withContext(Dispatchers.Main) {
            named.publishing.read(named.board)
            waiting.publishing.read(waiting.board)
        }
        withContext(Dispatchers.Main) { yield() }

        assertTrue(named.repository.topicsSet.isEmpty())
        assertTrue(waiting.repository.topicsSet.isEmpty())
        assertEquals("Studio Ghibli", named.board.topicName)
    }

    @Test
    fun aCategoryNobodyAskedFor_isSaved_withoutPublishing() = runBlocking<Unit> {
        val h = Harness(list = boardWithOneCard().copy(category = null))

        withContext(Dispatchers.Main) { h.publishing.setCategory(ListCategory.Games.id) }
        h.reloads.firstWithin { it == 1 }

        assertEquals(ListCategory.Games.id, h.board.category)
        assertTrue(h.community.published.isEmpty())
        assertFalse(h.screen.value.publish.categoryWanted)
    }

    private fun boardWithOneCard() = TierList(
        id = 1,
        title = "Sci-fi films",
        uid = "board-1",
        category = ListCategory.FilmTv.id,
        tiers = listOf(
            Tier(
                id = 10,
                label = "Pool",
                colorLight = "#000000",
                colorDark = "#000000",
                items = listOf(TierItem(id = 100, title = "Arrival", imageUrl = null)),
                isPool = true,
            ),
        ),
    )
}

private const val WAIT_MS = 5_000L
