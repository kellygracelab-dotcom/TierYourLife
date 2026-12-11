package com.artiuillab.tieryourlife.feature.push.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.DailySessionAsks
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.push.domain.AskMoment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Marketing 12.12, rule 2: the notifications card and Play's review card share one ask a sitting. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AndroidPushAsksTest {

    private val today = LocalDate.of(2026, 12, 12)
    private val preferences = FakeAppPreferences()

    private fun asks(day: LocalDate, sitting: DailySessionAsks) = AndroidPushAsks(
        prefs = PushPreferences(ApplicationProvider.getApplicationContext()),
        installedAt = { 0L },
        today = { day },
        systemMayAsk = { true },
        session = sitting,
    )

    @Test
    fun aReviewAskedInThisSitting_holdsTheCardUntilAnotherDay() {
        val sitting = DailySessionAsks(preferences) { today.toEpochDay() }
        sitting.asked()

        assertFalse(asks(today, sitting).take(AskMoment.Published))
        val tomorrow = today.plusDays(1)
        assertTrue(asks(tomorrow, DailySessionAsks(preferences) { tomorrow.toEpochDay() }).take(AskMoment.Published))
    }

    @Test
    fun theCardShown_spendsTheSittingsAsk() {
        val sitting = DailySessionAsks(preferences) { today.toEpochDay() }

        assertTrue(asks(today, sitting).take(AskMoment.Published))

        assertFalse(sitting.mayAsk())
    }
}
