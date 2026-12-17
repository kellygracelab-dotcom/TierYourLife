package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksRefused
import com.artiuillab.tieryourlife.feature.community.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list menu's rules (BRIEF v2, section 5) and the top of the feed's, without a screen. */
class CommunityAdminLogicTest {

    private val now = 1_000_000L
    private val top = FeaturedLists(
        max = 3,
        entries = listOf(
            FeaturedEntry("a", untilMillis = now + 10),
            FeaturedEntry("ended", untilMillis = now - 1),
            FeaturedEntry("b", untilMillis = null),
            FeaturedEntry("dropped", untilMillis = null, active = false),
        ),
    )

    @Test
    fun aSaveKeepsOnlyWhatIsStillOnTop_inItsOrder() {
        assertEquals(listOf("a" to now + 10, "b" to null), keptChoice(top, now))
    }

    @Test
    fun pinningAddsAWeekAtTheEnd_butNotTwiceAndNotIntoAFullTop() {
        assertEquals(listOf("a" to now + 10, "b" to null, "c" to 99L), pinnedChoice(top, "c", 99L, now).getOrThrow())
        assertTrue(pinnedChoice(top, "a", 99L, now).exceptionOrNull() is AlreadyPinned)
        val full = top.copy(entries = top.entries + FeaturedEntry("c", null))
        assertEquals(FeaturedRefusal.Full, (pinnedChoice(full, "d", 99L, now).exceptionOrNull() as FeaturedRefused).why)
    }

    @Test
    fun undoSendsTheOpposite_andGivesBackAStaffPickThatKeepingOffHomeTookAway() {
        val picked = ListMarks(staffPick = true)
        assertEquals(
            listOf(MarksChange(offHome = false), MarksChange(staffPick = true)),
            undoSteps(picked, MarksChange(offHome = true)),
        )
        assertEquals(listOf(MarksChange(offNew = false)), undoSteps(ListMarks(), MarksChange(offNew = true)))
        assertEquals(listOf(MarksChange(staffPick = true)), undoSteps(picked, MarksChange(staffPick = false)))
        assertEquals(listOf(MarksChange(offHome = false)), undoSteps(ListMarks(), MarksChange(offHome = true)))
    }

    @Test
    fun eachMarkAndRefusalIsSaidInItsOwnWords() {
        assertEquals(R.string.admin_news_off_home, saidFor(MarksChange(offHome = true)))
        assertEquals(R.string.admin_news_on_home, saidFor(MarksChange(offHome = false)))
        assertEquals(R.string.admin_news_off_new, saidFor(MarksChange(offNew = true)))
        assertEquals(R.string.admin_news_on_new, saidFor(MarksChange(offNew = false)))
        assertEquals(R.string.admin_news_staff_pick, saidFor(MarksChange(staffPick = true)))
        assertEquals(R.string.admin_news_no_staff_pick, saidFor(MarksChange(staffPick = false)))
        assertEquals(R.string.admin_refused_house_pick, refusalOf(MarksRefused("HOUSE_LIST")))
        assertEquals(R.string.admin_refused_off_home_pick, refusalOf(MarksRefused("OFF_HOME")))
        assertEquals(R.string.admin_action_failed, refusalOf(IllegalStateException()))
        assertEquals(R.string.admin_featured_already, pinFailure(AlreadyPinned()))
        assertEquals(R.string.admin_featured_full, pinFailure(FeaturedRefused(FeaturedRefusal.Full)))
        assertEquals(R.string.admin_featured_not_shown, featuredText(FeaturedRefusal.NotShown))
        assertEquals(R.string.admin_featured_off_home, featuredText(FeaturedRefusal.OffHome))
        assertEquals(R.string.admin_featured_owner_only, featuredText(FeaturedRefusal.OwnerOnly))
        assertEquals(R.string.admin_action_failed, featuredText(FeaturedRefusal.Failed))
        assertEquals(R.string.admin_action_failed, pinFailure(IllegalStateException()))
    }

    @Test
    fun aPastedLinkNamesItsList_asTheWebsiteReadsIt() {
        assertEquals("AbC123", linkedListId("https://tieryourlife.web.app/l/AbC123"))
        assertEquals("AbC123", linkedListId("  tieryourlife.com/l/AbC123?from=share "))
        assertEquals("AbC123", linkedListId("/l/AbC123#top"))
        assertNull(linkedListId("Birds I've seen"))
        assertNull(linkedListId("https://x/l/bad-id"))
    }

    @Test
    fun aShareUnderTwentyOpeningsIsADash() {
        assertEquals("—", shareText(null))
        assertEquals("15%", shareText(0.146))
    }
}
