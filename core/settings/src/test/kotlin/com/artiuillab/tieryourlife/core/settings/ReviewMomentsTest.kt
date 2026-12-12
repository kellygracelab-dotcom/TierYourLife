package com.artiuillab.tieryourlife.core.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

/** Play's review card: the first finished list from five cards, not in the first ten minutes, once per install. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReviewMomentsTest {

    private val installed = 1_800_000_000_000L
    private val later = installed + OnceReviewMoments.FIRST_MINUTES_MS

    private val utc = ZoneOffset.UTC

    private fun moments(
        preferences: AppPreferences = FakeAppPreferences(),
        now: Long = later,
        offered: Boolean = true,
        session: SessionAsks = SessionAsks.None,
        production: Boolean = false,
    ) = OnceReviewMoments(
        preferences,
        installedAt = { installed },
        now = { now },
        offered = offered,
        session = session,
        productionMoment = production,
        zone = { utc },
    )

    private fun dayOf(millis: Long) = Instant.ofEpochMilli(millis).atZone(utc).toLocalDate().toEpochDay()

    private suspend fun OnceReviewMoments.asked(): Boolean = withTimeoutOrNull(200) { asks.first() } != null

    @Test
    fun theFirstFinishedList_asksOnce_andTheNextOnesStayQuiet() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val moments = moments(preferences)

            moments.listFinished(5)
            moments.listFinished(25)

            assertEquals(Unit, withTimeoutOrNull(1_000) { moments.asks.first() })
            assertFalse(moments.asked())
            assertTrue(preferences.reviewAsked)
        }
    }

    @Test
    fun fewerThanFiveCards_isNotAList() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val moments = moments(preferences)

            moments.listFinished(4)

            assertFalse(moments.asked())
            assertFalse(preferences.reviewAsked)
        }
    }

    @Test
    fun inTheFirstTenMinutes_nothingIsAsked_andTheChanceIsNotSpent() {
        runBlocking {
            val preferences = FakeAppPreferences()

            val soon = moments(preferences, now = later - 1)
            soon.listFinished(10)
            assertFalse(soon.asked())
            assertFalse(preferences.reviewAsked)

            val afterwards = moments(preferences)
            afterwards.listFinished(10)
            assertTrue(afterwards.asked())
        }
    }

    @Test
    fun onceAskedOnThisPhone_aLaterStartDoesNotAskAgain() {
        runBlocking {
            val moments = moments(FakeAppPreferences().apply { reviewAsked = true })

            moments.listFinished(10)

            assertFalse(moments.asked())
        }
    }

    @Test
    fun whileTheSwitchIsOff_nothingIsAsked_andNothingIsSpent() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val moments = moments(preferences, offered = false)

            moments.listFinished(10)

            assertNull(withTimeoutOrNull(200) { moments.asks.first() })
            assertFalse(preferences.reviewAsked)
        }
    }

    // Danylo 12.12: on in the closed test, with the closed test's moment until production.
    @Test
    fun theClosedTest_offersTheCard_atTheFirstFinishedList() {
        assertTrue(Features.REVIEW_CARD_OFFERED)
        assertFalse(Features.REVIEW_MOMENT_PRODUCTION)
    }

    // Marketing 12.12, rule 2: the notifications card shown in this sitting was its one ask.
    @Test
    fun afterTheNotificationsCard_theReviewWaitsForAFinishedListOnAnotherDay() {
        runBlocking {
            val preferences = FakeAppPreferences()
            var today = dayOf(later)
            val sitting = DailySessionAsks(preferences) { today }
            sitting.asked()

            val first = moments(preferences, session = sitting)
            first.listFinished(10)
            assertFalse(first.asked())
            assertFalse(preferences.reviewAsked)

            // The next sitting, the same day: still waits.
            val sameDay = moments(preferences, session = DailySessionAsks(preferences) { today })
            sameDay.listFinished(10)
            assertFalse(sameDay.asked())

            today += 1
            val nextDay = moments(preferences, session = DailySessionAsks(preferences) { today })
            nextDay.listFinished(10)
            assertTrue(nextDay.asked())
            assertTrue(preferences.reviewAsked)
        }
    }

    // Rule 2 the other way: a review asked for spends the sitting, so the notifications card waits.
    @Test
    fun askingForAReview_spendsTheSittingsOneAsk() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val today = dayOf(later)
            val sitting = DailySessionAsks(preferences) { today }

            moments(preferences, session = sitting).also { it.listFinished(10) }.let { assertTrue(it.asked()) }

            assertFalse(sitting.mayAsk())
            assertEquals(today, preferences.lastAskDay)
            assertFalse(DailySessionAsks(preferences) { today }.mayAsk())
            assertTrue(DailySessionAsks(preferences) { today + 1 }.mayAsk())
        }
    }

    // Rule 3: a save or a publish that failed in this sitting asks for no review, and spends nothing.
    @Test
    fun afterAFailedSaveOrPublish_noReviewIsAskedInThisSitting() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val today = dayOf(later)
            val sitting = DailySessionAsks(preferences) { today }
            sitting.troubled()

            val troubled = moments(preferences, session = sitting)
            troubled.listFinished(10)
            assertFalse(troubled.asked())
            assertFalse(preferences.reviewAsked)
            assertNull(preferences.lastAskDay)

            val calm = moments(preferences, session = DailySessionAsks(preferences) { today })
            calm.listFinished(10)
            assertTrue(calm.asked())
        }
    }

    // The production moment: a finished list on the second day of use, or the third finished list.
    @Test
    fun productionMoment_waitsForTheSecondDayOrTheThirdList() {
        runBlocking {
            val preferences = FakeAppPreferences()
            val firstDay = moments(preferences, production = true)

            firstDay.listFinished(10)
            firstDay.listFinished(10)
            assertFalse(firstDay.asked())
            firstDay.listFinished(10)
            assertTrue(firstDay.asked())
        }
        runBlocking {
            val preferences = FakeAppPreferences()
            val nextDay = installed + 24 * 60 * 60 * 1000L
            val secondDay = moments(preferences, now = nextDay, production = true)

            secondDay.listFinished(10)
            assertTrue(secondDay.asked())
        }
    }

    @Test
    fun theAskIsThePhones_soForgettingThePersonKeepsIt() {
        val preferences = SharedPreferencesAppPreferences(ApplicationProvider.getApplicationContext())
        assertFalse(preferences.reviewAsked())

        preferences.markReviewAsked()
        preferences.forgetThePerson()

        assertTrue(SharedPreferencesAppPreferences(ApplicationProvider.getApplicationContext()).reviewAsked())
    }
}
