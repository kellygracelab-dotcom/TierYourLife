package com.artiuillab.tieryourlife.feature.push.data

import android.app.NotificationManager
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PushRegistrarTest {

    @Test
    fun theServersYesMakesThisPhoneTheOwnersWithAnAdminChannel() = runBlocking {
        val app = PushFixture()
        app.api.uidNow = { PushFixture.OWNER }
        app.registrar.register()
        assertEquals(PushFixture.OWNER, app.prefs.ownerUid)
        assertTrue(app.settings.state.value.owner)
        assertTrue(app.hasAdminChannel())
        val sent = app.api.registered.first()
        assertEquals(PushFixture.TOKEN, sent.token)
        assertEquals("android", sent.platform)
    }

    @Test
    fun aModeratorIsNeverMadeTheOwner() = runBlocking {
        val app = PushFixture(signedIn = "moderator-uid")
        app.api.uidNow = { "moderator-uid" }
        app.registrar.register()
        assertNull(app.prefs.ownerUid)
        assertFalse(app.settings.state.value.owner)
        assertFalse(app.hasAdminChannel())
        assertFalse(app.api.registered.single().channels.admin)
    }

    @Test
    fun switchingAccountsMovesTheTokenAndTakesTheOwnersAdminAway() {
        val app = PushFixture()
        app.api.uidNow = { app.accounts.current().uid }
        app.registrar.start()
        waitUntil { app.prefs.ownerUid == PushFixture.OWNER }
        runBlocking { app.notifier.show(PushMessage.AdminSummary(1, 1, 0, 0, 0)) }
        assertEquals(1, app.shown.size)
        val before = app.api.registered.size

        app.signIn("someone-else")

        waitUntil { app.api.registered.size > before && app.prefs.ownerUid == null }
        assertFalse(app.settings.state.value.owner)
        assertFalse(app.hasAdminChannel())
        assertTrue(app.shown.isEmpty())
        assertFalse(app.api.registered.last().channels.admin)
    }

    @Test
    fun signingOutLetsGoOfTheTokenAsTheOldAccountAndForgetsTheOwner() = runBlocking {
        val app = PushFixture()
        app.api.uidNow = { PushFixture.OWNER }
        app.registrar.register()
        app.notifier.show(PushMessage.AdminSummary(1, 1, 0, 0, 0))

        app.registrar.run()

        assertEquals(listOf(PushFixture.TOKEN), app.api.forgotten)
        assertNull(app.prefs.ownerUid)
        assertTrue(app.shown.isEmpty())
    }

    @Test
    fun turningAChannelOffTellsTheServer() = runBlocking {
        val app = PushFixture(signedIn = null)
        app.registrar.register()
        app.settings.choose(PushChannel.News, false)
        app.registrar.register()
        assertEquals(2, app.api.registered.size)
        assertFalse(app.api.registered.last().channels.news)
        // Nothing changed since: coming back to the app sends nothing.
        app.registrar.register()
        assertEquals(2, app.api.registered.size)
    }

    private fun PushFixture.hasAdminChannel() =
        context.getSystemService(NotificationManager::class.java).getNotificationChannel(PushChannel.Admin.id) != null

    private fun waitUntil(condition: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < until) { "Not reached in 5 s" }
            Thread.sleep(20)
        }
    }
}
