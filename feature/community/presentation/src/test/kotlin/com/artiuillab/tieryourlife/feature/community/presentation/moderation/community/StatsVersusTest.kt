package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What List stats' changes are against, under the periods (BRIEF v2 §57, QA A5). */
class StatsVersusTest {
    @Test
    fun eachPeriod_isAgainstTheSameDaysBefore_andAllTimeAgainstNothing() {
        assertEquals(R.string.admin_stats_versus_7, versusRes(StatsPeriod.Week))
        assertEquals(R.string.admin_stats_versus_30, versusRes(StatsPeriod.Month))
        assertEquals(R.string.admin_stats_versus_90, versusRes(StatsPeriod.Quarter))
        assertEquals(R.string.admin_stats_versus_dates, versusRes(StatsPeriod.Between("2026-12-01", "2026-12-10")))
        assertNull(versusRes(StatsPeriod.AllTime))
    }
}
