package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Designer and Proxy 14.12: an Update's word on its button, and the quiet probe for a base. */
class UpdateMomentsTest {

    @Test
    fun aBoardWithoutItsBase_asksOnce_andKeepsTheOneItIsGiven() = runTest {
        val community = Probed(answer = 7)
        val boards = Boards()
        val moments = UpdateMoments(backgroundScope, community, boards) {}
        val list = TierList(id = 3, title = "Films", tiers = emptyList(), uid = "probe-once", publishedId = "pub-1")

        moments.learnBase(list, owner = "me", going = false)
        moments.learnBase(list, owner = "me", going = false)
        runCurrent()

        assertEquals(1, community.asked)
        assertEquals(listOf(3L to 7L), boards.revisions)
    }

    @Test
    fun aBoardThatKnowsItsBase_orIsOnItsWay_orIsAGuests_asksNothing() = runTest {
        val community = Probed(answer = 7)
        val moments = UpdateMoments(backgroundScope, community, Boards()) {}
        val out = TierList(id = 3, title = "Films", tiers = emptyList(), uid = "probe-never", publishedId = "pub-1")

        moments.learnBase(out.copy(publishedRevision = 4), owner = "me", going = false)
        moments.learnBase(out, owner = "me", going = true)
        moments.learnBase(out, owner = null, going = false)
        runCurrent()

        assertEquals(0, community.asked)
    }

    @Test
    fun theButtonSaysHowItWent_forAMoment() = runTest {
        val said = mutableListOf<UpdateDone?>()
        val moments = UpdateMoments(backgroundScope, Probed(answer = null), Boards()) { said += it }

        moments.done(UpdateDone.UpToDate)
        advanceTimeBy(1_000)
        assertEquals(listOf<UpdateDone?>(UpdateDone.UpToDate), said)
        advanceTimeBy(1_100)
        assertTrue(said.last() == null)
    }

    private class Probed(private val answer: Long?) : FakeCommunityRepository() {
        var asked = 0
        override suspend fun learnBase(list: TierList, expectedOwnerUid: String): Long? {
            asked++
            return answer
        }
    }

    private class Boards : TierRepository by RecordingTierRepository() {
        val revisions = mutableListOf<Pair<Long, Long?>>()
        override suspend fun setPublishedRevision(id: Long, revision: Long?) {
            revisions += id to revision
        }
    }
}
