package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The chip under a list's title: Featured, then Staff pick, then New, as on the website (QA A2, 17.12). */
class ListPageMarkTest {

    private val list = PublishedListSummary("l1", "Dishes", "u1", "Ann", category = "food", itemCount = 3, updatedAtMillis = 1)

    @Test
    fun aStaffPick_openedFromNew_isAStaffPick() {
        assertEquals(ListMark.StaffPick, markOf(list.copy(staffPick = true), OpenedFrom.New))
    }

    @Test
    fun aListOpenedFromFeatured_isFeatured_evenWhenItsAnswerDoesNotSay() {
        assertEquals(ListMark.Featured, markOf(list.copy(staffPick = true), OpenedFrom.Featured))
        assertEquals(ListMark.Featured, markOf(list.copy(featured = true), null))
    }

    @Test
    fun aPlainList_isNewOnlyFromNew() {
        assertEquals(ListMark.New, markOf(list, OpenedFrom.New))
        assertNull(markOf(list, null))
    }
}
