package com.artiuillab.tieryourlife.feature.tier.presentation.topicpicker

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val oscars = Topic(id = "t1", name = "Oscars", section = ListCategory.FilmTv.id, status = TopicStatus.Approved)
private val snubs = Topic(id = "t2", name = "Oscar snubs", section = ListCategory.FilmTv.id, status = TopicStatus.Approved)
private val pixar = Topic(id = "t3", name = "Pixar", section = ListCategory.FilmTv.id, status = TopicStatus.Approved)

private fun pending(n: Int) = Topic(id = "p$n", name = "Waiting $n", section = null, status = TopicStatus.Pending, createdBy = "me")

class TopicPickerViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun theBoardsOwnTopic_isWhatOpens() = runBlocking {
        val known = pickerFor(board(topicId = "t1", topicName = "Oscars"))
        assertEquals(TopicChoice.Known::class, known.state.firstWithin { it.title == "Films" }.chosen::class)

        val drafted = pickerFor(board(newTopicName = "Oscars 2025"))
        assertEquals(TopicChoice.New("Oscars 2025"), drafted.state.firstWithin { it.title == "Films" }.chosen)
    }

    @Test
    fun typing_asksTheServer_andTheAnswerIsTheList() = runBlocking {
        val community = TopicsFake(found = listOf(oscars, snubs, pixar))
        val viewModel = pickerFor(board(), community)
        viewModel.state.firstWithin { it.title == "Films" && it.results.size == 3 }

        viewModel.onQueryChange("Osc")

        val state = viewModel.state.firstWithin { it.results.size == 2 && !it.searching }
        assertEquals(listOf("Oscars", "Oscar snubs"), state.results.map { it.name })
        assertEquals("Osc", community.queries.last())
    }

    // Danylo, 23.11: a list in Movies was offered every topic of every section.
    @Test
    fun onlyTheListsSectionsTopics_areAskedFor() = runBlocking {
        val community = TopicsFake(found = listOf(oscars, snubs))
        val viewModel = pickerFor(board(title = "Oscar snubs of the decade"), community)
        viewModel.state.firstWithin { it.results.isNotEmpty() && it.suggestion != null }

        viewModel.onQueryChange("Osc")
        viewModel.state.firstWithin { it.query == "Osc" && !it.searching }

        assertTrue(community.sections.isNotEmpty())
        assertTrue(community.sections.all { it == ListCategory.FilmTv.id })
    }

    @Test
    fun noSectionYet_noTopics_onlyTheWayToChooseOne() = runBlocking {
        val community = TopicsFake(found = listOf(oscars))
        val viewModel = pickerFor(board().copy(category = null), community)

        val state = viewModel.state.firstWithin { it.loaded }

        assertTrue(state.needsSection)
        assertTrue(state.results.isEmpty())
        assertTrue(community.queries.isEmpty())
    }

    @Test
    fun proposeATopic_opensTheFieldWithWhatWasSearched() = runBlocking {
        val viewModel = pickerFor(board(), TopicsFake())
        viewModel.state.firstWithin { it.loaded }
        viewModel.onQueryChange("Kharkiv restaurants")

        viewModel.startProposing()

        assertEquals("Kharkiv restaurants", viewModel.state.value.proposal)
    }

    @Test
    fun proposing_namesTheTopic_whileFewerThanThreeWait() = runBlocking {
        val viewModel = pickerFor(board(), TopicsFake(mine = listOf(pending(1), pending(2))))
        viewModel.state.firstWithin { it.loaded && it.mine.size == 2 }

        viewModel.startProposing()
        viewModel.onProposalChange("Kharkiv restaurants")
        viewModel.propose()

        val state = viewModel.state.firstWithin { it.proposal == null }
        assertEquals(TopicChoice.New("Kharkiv restaurants"), state.chosen)
    }

    @Test
    fun aFourthWaitingTopic_isNotOffered() = runBlocking {
        val viewModel = pickerFor(board(), TopicsFake(mine = listOf(pending(1), pending(2), pending(3))))
        val state = viewModel.state.firstWithin { it.title == "Films" && it.mine.size == 3 }
        assertFalse(state.canCreate)

        viewModel.startProposing()
        viewModel.onProposalChange("One more")
        viewModel.propose()

        assertEquals(TopicChoice.None, viewModel.state.value.chosen)
    }

    // A name the section already has is that topic, not a twin of it, even when it is not on screen.
    @Test
    fun proposingAKnownName_choosesTheKnownTopicInstead() = runBlocking {
        val viewModel = pickerFor(board(), TopicsFake(found = listOf(oscars, pixar)))
        viewModel.state.firstWithin { it.loaded && it.results.isNotEmpty() }
        viewModel.onQueryChange("Pix")
        viewModel.state.firstWithin { it.query == "Pix" && it.results.size == 1 }

        viewModel.startProposing()
        viewModel.onProposalChange("  oscars ")
        viewModel.propose()

        assertEquals(TopicChoice.Known(oscars), viewModel.state.firstWithin { it.proposal == null }.chosen)
    }

    @Test
    fun theTitle_pointsAtATopicItContains() = runBlocking {
        val viewModel = pickerFor(board(title = "Oscar snubs of the decade"), TopicsFake(found = listOf(oscars, snubs)))

        val state = viewModel.state.firstWithin { it.suggestion != null }

        assertEquals("Oscar snubs", state.suggestion?.name)
    }

    // Codex AD10: what a private board's title gives away is the one word looked up, never the title (docs/data-safety.md).
    @Test
    fun theTitle_sendsOnlyTheWordItLooksUp() = runBlocking {
        val community = TopicsFake(found = listOf(oscars, snubs))
        val viewModel = pickerFor(board(title = "Oscar snubs of the decade"), community)

        viewModel.state.firstWithin { it.suggestion != null }

        assertEquals(listOf("Oscar"), community.queries.filterNotNull())
    }

    @Test
    fun done_storesTheChoice_andLeaves() = runBlocking {
        val repository = RecordingTierRepository(boards = listOf(board()))
        val viewModel = pickerFor(repository, TopicsFake(found = listOf(oscars)))
        viewModel.state.firstWithin { it.title == "Films" && it.results.isNotEmpty() }
        viewModel.choose(oscars)

        viewModel.save()
        viewModel.state.firstWithin { it.saved }

        assertEquals(listOf(listOf(1L, "t1", "Oscars", null)), repository.topics)
    }

    @Test
    fun aNewName_isStoredAsADraft() = runBlocking {
        val repository = RecordingTierRepository(boards = listOf(board()))
        val viewModel = pickerFor(repository, TopicsFake())
        viewModel.state.firstWithin { it.loaded }
        viewModel.startProposing()
        viewModel.onProposalChange("Oscars 2025")
        viewModel.propose()
        viewModel.state.firstWithin { it.proposal == null }

        viewModel.save()
        viewModel.state.firstWithin { it.saved }

        assertEquals(listOf(listOf(1L, null, null, "Oscars 2025")), repository.topics)
    }

    // The board keeps the name beside the id while its topic waits; the server's later word settles it.
    @Test
    fun aWaitingTopic_opensAsWaiting_untilTheServerSaysItIsApproved() = runBlocking {
        val repository = RecordingTierRepository(boards = listOf(board(topicId = "p1", topicName = "Waiting 1", newTopicName = "Waiting 1")))
        val approved = pending(1).copy(status = TopicStatus.Approved, section = ListCategory.Games.id)
        val picker = pickerFor(repository, TopicsFake(mine = listOf(approved)))

        val chosen = picker.state.firstWithin { (it.chosen as? TopicChoice.Known)?.topic?.status == TopicStatus.Approved }.chosen

        assertEquals(TopicChoice.Known(approved), chosen)
        assertEquals(listOf(listOf(1L, "p1", "Waiting 1", null)), repository.topics)
    }

    @Test
    fun aTopicTurnedDown_leavesTheBoard() = runBlocking {
        val repository = RecordingTierRepository(boards = listOf(board(topicId = "p1", topicName = "Waiting 1", newTopicName = "Waiting 1")))
        val picker = pickerFor(repository, TopicsFake(mine = listOf(pending(1).copy(status = TopicStatus.Rejected))))

        // The board is read first, so the empty start does not count as the answer.
        picker.state.firstWithin { it.title == "Films" && it.chosen == TopicChoice.None }

        assertEquals(listOf(listOf(1L, null, null, null)), repository.topics)
    }

    private fun board(
        title: String = "Films",
        topicId: String? = null,
        topicName: String? = null,
        newTopicName: String? = null,
    ) = TierList(
        id = 1,
        title = title,
        tiers = emptyList(),
        category = ListCategory.FilmTv.id,
        topicId = topicId,
        topicName = topicName,
        newTopicName = newTopicName,
    )

    private fun pickerFor(board: TierList, community: FakeCommunityRepository = TopicsFake()) =
        pickerFor(RecordingTierRepository(boards = listOf(board)), community)

    private fun pickerFor(repository: RecordingTierRepository, community: FakeCommunityRepository) = TopicPickerViewModel(
        repository = repository,
        community = community,
        savedStateHandle = SavedStateHandle(mapOf("tierListId" to 1L)),
    )
}

private class TopicsFake(
    private val found: List<Topic> = emptyList(),
    private val mine: List<Topic> = emptyList(),
) : FakeCommunityRepository() {
    val queries = mutableListOf<String?>()
    val sections = mutableListOf<String?>()

    override suspend fun topics(query: String?, section: String?): Result<List<Topic>> {
        queries += query
        sections += section
        val wanted = query?.lowercase()
        return Result.success(if (wanted == null) found else found.filter { it.name.lowercase().startsWith(wanted) })
    }

    override suspend fun myTopics(): Result<List<Topic>> = Result.success(mine)
}
