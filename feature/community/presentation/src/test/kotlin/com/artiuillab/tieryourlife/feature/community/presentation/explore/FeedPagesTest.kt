package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Codex AD31: a long feed grows by the page that came, not by going over everything already read. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedPagesTest {

    private val hiddenAuthors = mutableSetOf<String>()
    private var looks = 0
    private val pages = ArrayDeque<CommunityPage>()

    private fun summary(id: String, author: String = "u-$id") = PublishedListSummary(
        id = id,
        title = "List $id",
        authorUid = author,
        authorName = "Author $author",
        category = ListCategory.Food.id,
        itemCount = 3,
        updatedAtMillis = 0,
    )

    private fun TestScope.loader() = FeedLoader(
        key = "explore",
        scope = this,
        cache = FakeCommunityFeedCache(),
        clock = FakeCommunityClock(now = 0),
        visible = {
            looks++
            it.authorUid !in hiddenAuthors
        },
    ) { Result.success(pages.removeFirst()) }

    private fun page(number: Int, size: Int = PAGE, last: Int = PAGES) = CommunityPage(
        lists = List(size) { summary("p$number-$it") },
        nextCursor = if (number < last) "after-$number" else null,
    )

    @Test
    fun theThirtiethPageCostsWhatTheSecondDid() = runTest {
        pages += page(1)
        val loader = loader()
        loader.open()
        advanceUntilIdle()

        val costs = (2..PAGES).map { number ->
            pages += page(number)
            looks = 0
            loader.loadMore()
            advanceUntilIdle()
            looks
        }

        assertEquals(PAGE * PAGES, loader.pane.value.lists.size)
        assertEquals("each page looked at only its own lists", List(PAGES - 1) { PAGE }, costs)
    }

    @Test
    fun anAuthorHiddenAfterSeveralPages_staysHiddenOnTheNextOnes_andNothingRepeats() = runTest {
        pages += CommunityPage(listOf(summary("a"), summary("b", author = "x")), nextCursor = "2")
        val loader = loader()
        loader.open()
        advanceUntilIdle()
        pages += CommunityPage(listOf(summary("b", author = "x"), summary("c")), nextCursor = "3")
        loader.loadMore()
        advanceUntilIdle()

        hiddenAuthors += "x"
        loader.refilter(justHidden = mapOf("b" to false))
        assertEquals("the note stands where the card was", listOf("a", "b", "c"), loader.pane.value.lists.map { it.id })

        pages += CommunityPage(listOf(summary("c"), summary("d", author = "x"), summary("e")), nextCursor = null)
        loader.loadMore()
        advanceUntilIdle()
        assertEquals("the note stays as the next page comes", listOf("a", "b", "c", "e"), loader.pane.value.lists.map { it.id })

        loader.refilter(justHidden = emptyMap())
        assertEquals(listOf("a", "c", "e"), loader.pane.value.lists.map { it.id })
    }

    @Test
    fun aRefreshAfterManyPages_startsTheCountAgain() = runTest {
        pages += page(1, last = 3)
        val loader = loader()
        loader.open()
        advanceUntilIdle()
        pages += page(2, last = 3)
        loader.loadMore()
        advanceUntilIdle()

        pages += CommunityPage(listOf(summary("p2-0"), summary("new")), nextCursor = "after-1")
        loader.pullToRefresh()
        advanceUntilIdle()
        pages += page(2, last = 3)
        loader.loadMore()
        advanceUntilIdle()

        val ids = loader.pane.value.lists.map { it.id }
        assertEquals(listOf("p2-0", "new") + List(PAGE - 1) { "p2-${it + 1}" }, ids)
    }

    private companion object {
        const val PAGE = 20
        const val PAGES = 30
    }
}
