package com.artiuillab.tieryourlife.feature.community.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMark
import com.artiuillab.tieryourlife.feature.community.presentation.components.mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Proxy #264, 17.12: the server counts lists opened from New and from the feed's top, by `?from=`. */
class OpenedFromRouteTest {

    private val summary = PublishedListSummary(id = "l1", title = "Films", authorUid = "u1", authorName = "Ann", category = "movies", itemCount = 2, updatedAtMillis = 0)

    @Test
    fun aListFromNewsRow_orTheTop_saysWhereItWasOpened() {
        assertEquals(OpenedFrom.New, OpenedFrom.of(CommunityRoute.CommunityList.of(summary, fresh = true).openedFrom))
        assertEquals(OpenedFrom.Featured, OpenedFrom.of(CommunityRoute.CommunityList.of(summary.copy(featured = true)).openedFrom))
        assertEquals(OpenedFrom.Featured, OpenedFrom.of(CommunityRoute.CommunityList.of(summary.copy(featured = true), fresh = true).openedFrom))
        assertNull(CommunityRoute.CommunityList.of(summary).openedFrom)
    }

    @Test
    fun whereItWasOpened_comesBackFromTheSavedState() {
        val handle = SavedStateHandle(
            mapOf(
                CommunityRoute.CommunityList::publishedId.name to "l1",
                CommunityRoute.CommunityList::openedFrom.name to OpenedFrom.New.wire,
            ),
        )
        assertEquals(OpenedFrom.New, OpenedFrom.of(handle.communityListRoute().openedFrom))
        assertNull(OpenedFrom.of("popular"))
    }

    @Test
    fun aListShowsOneMark_featuredFirst_thenStaffPick_thenNew() {
        assertEquals(ListMark.Featured, summary.copy(featured = true, staffPick = true).mark(fresh = true))
        assertEquals(ListMark.StaffPick, summary.copy(staffPick = true).mark(fresh = true))
        assertEquals(ListMark.New, summary.mark(fresh = true))
        assertNull(summary.mark())
    }
}
