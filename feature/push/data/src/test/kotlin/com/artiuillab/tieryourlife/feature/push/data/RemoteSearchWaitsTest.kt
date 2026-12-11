package com.artiuillab.tieryourlife.feature.push.data

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits
import com.artiuillab.tieryourlife.feature.push.domain.WaitAnswer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSearchWaitsTest {

    private val api = FakePushApi()
    private val waits = RemoteSearchWaits(api, FakeAppPreferences())

    @Test
    fun aSearchAskedForIsSentAsTypedAndShowsAsWaiting() = runBlocking {
        assertEquals(WaitAnswer.Waiting, waits.wait("  GTA 5 cars "))
        assertEquals("GTA 5 cars", api.waitedFor.single().q)
        assertTrue(SearchWaits.key("gta 5  cars") in waits.waiting.value)
    }

    @Test
    fun theServersRefusalsAreSaidApart() = runBlocking {
        api.waitRefusal = 429
        assertEquals(WaitAnswer.TooMany, waits.wait("films"))
        api.waitRefusal = 400
        assertEquals(WaitAnswer.NotKept, waits.wait("me@example.invalid"))
        api.waitRefusal = 503
        assertEquals(WaitAnswer.Failed, waits.wait("films"))
        assertTrue(waits.waiting.value.isEmpty())
    }

    @Test
    fun cancellingOneTheServerNoLongerHasStillLetsItGo_butAFailureKeepsIt() = runBlocking {
        waits.wait("films")
        api.cancelRefusal = 503
        assertFalse(waits.cancel("films"))
        assertTrue("films" in waits.waiting.value)
        api.cancelRefusal = 404
        assertTrue(waits.cancel("films"))
        assertTrue(waits.waiting.value.isEmpty())
    }

    @Test
    fun whatWaitsAlreadyIsReadOnce() = runBlocking {
        api.alreadyWaiting = listOf("Best Ramen")
        waits.load()
        assertEquals(setOf("best ramen"), waits.waiting.value)
    }
}
