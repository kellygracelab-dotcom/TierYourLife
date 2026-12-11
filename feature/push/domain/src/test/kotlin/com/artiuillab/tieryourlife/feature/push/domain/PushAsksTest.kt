package com.artiuillab.tieryourlife.feature.push.domain

import com.artiuillab.tieryourlife.feature.push.domain.AskMoment.Published
import com.artiuillab.tieryourlife.feature.push.domain.AskMoment.Result
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks.Companion.offered
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design's brief of 12.12, «Правила показа (2 и 3)». */
class PushAsksTest {

    private val day1 = AskRecord(installDay = 10)

    @Test
    fun onlyWhileTheSystemMayStillAsk() {
        assertTrue(offered(Published, day1, today = 10, systemMayAsk = true))
        // Android 12 and earlier, or the permission already given.
        assertFalse(offered(Published, day1, today = 10, systemMayAsk = false))
    }

    @Test
    fun notNowOrARefusal_endsBothCards() {
        val dismissed = day1.copy(dismissed = true, finished = 5)
        assertFalse(offered(Published, dismissed, today = 20, systemMayAsk = true))
        assertFalse(offered(Result, dismissed, today = 20, systemMayAsk = true))
    }

    @Test
    fun atMostOneCardADay() {
        val shownToday = day1.copy(lastShownDay = 12, finished = 3)
        assertFalse(offered(Published, shownToday, today = 12, systemMayAsk = true))
        assertFalse(offered(Result, shownToday, today = 12, systemMayAsk = true))
        assertTrue(offered(Result, shownToday, today = 13, systemMayAsk = true))
    }

    @Test
    fun onTheInstallDay_theResultAsksFromTheSecondFinishedList() {
        assertFalse(offered(Result, day1.copy(finished = 0), today = 10, systemMayAsk = true))
        assertFalse(offered(Result, day1.copy(finished = 1), today = 10, systemMayAsk = true))
        assertTrue(offered(Result, day1.copy(finished = 2), today = 10, systemMayAsk = true))
    }

    @Test
    fun fromTheSecondDay_theFirstFinishedListIsEnough() {
        assertFalse(offered(Result, day1.copy(finished = 0), today = 11, systemMayAsk = true))
        assertTrue(offered(Result, day1.copy(finished = 1), today = 11, systemMayAsk = true))
    }

    @Test
    fun aFirstPublish_needsNoFinishedList() {
        assertTrue(offered(Published, day1.copy(finished = 0), today = 10, systemMayAsk = true))
    }
}
