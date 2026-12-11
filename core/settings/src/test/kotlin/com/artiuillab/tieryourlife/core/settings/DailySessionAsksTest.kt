package com.artiuillab.tieryourlife.core.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DailySessionAsksTest {

    @Test
    fun oneAskASitting_andNoneMoreThatDay_evenAfterARestart() {
        val preferences = SharedPreferencesAppPreferences(ApplicationProvider.getApplicationContext())
        val sitting = DailySessionAsks(preferences) { 20_000L }
        assertTrue(sitting.mayAsk())

        sitting.asked()

        assertFalse(sitting.mayAsk())
        val restarted = SharedPreferencesAppPreferences(ApplicationProvider.getApplicationContext())
        assertFalse(DailySessionAsks(restarted) { 20_000L }.mayAsk())
        assertTrue(DailySessionAsks(restarted) { 20_001L }.mayAsk())
    }

    @Test
    fun aFailureLastsTheSitting() {
        val preferences = FakeAppPreferences()
        val sitting = DailySessionAsks(preferences) { 1L }
        assertTrue(sitting.calm())

        sitting.troubled()

        assertFalse(sitting.calm())
        assertTrue(DailySessionAsks(preferences) { 1L }.calm())
    }
}
