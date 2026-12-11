package com.artiuillab.tieryourlife.feature.push.data

import android.app.Notification
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.push.domain.PushMessage
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PushNotifierTest {

    private val summary = PushMessage.AdminSummary(total = 3, approval = 2, updates = 0, reports = 1, proposals = 0)

    @Test
    fun anAccountTheServerNeverCalledTheOwnerSeesNoWaitingForYou() = runBlocking {
        val app = PushFixture(signedIn = "moderator-uid")
        app.notifier.show(summary)
        assertTrue(app.shown.isEmpty())
    }

    @Test
    fun theOwnerSignedOutAndAnotherInSeesNothingOfTheOwners() = runBlocking {
        val app = PushFixture()
        app.settings.ownerIs(PushFixture.OWNER)
        app.signIn("someone-else")
        app.notifier.show(summary)
        assertTrue(app.shown.isEmpty())
    }

    @Test
    fun theServerSayingModeratorNowDropsItEvenOnTheOwnersPhone() = runBlocking {
        val app = PushFixture()
        app.settings.ownerIs(PushFixture.OWNER)
        app.waiting.answer = Result.success(AdminCounts(owner = false))
        app.notifier.show(summary)
        assertTrue(app.shown.isEmpty())
    }

    @Test
    fun theOwnerSeesOneNotificationThatTheNextReplacesAndZeroTakesDown() = runBlocking {
        val app = PushFixture()
        app.settings.ownerIs(PushFixture.OWNER)
        app.notifier.show(summary)
        val first = app.shown.single()
        assertEquals("Waiting for you", first.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("2 lists to approve · 1 report", first.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals("admin", first.channelId)

        app.notifier.show(summary.copy(total = 4, reports = 2))
        assertEquals(1, app.shown.size)

        app.notifier.show(summary.copy(total = 0, approval = 0, reports = 0))
        assertTrue(app.shown.isEmpty())
    }

    @Test
    fun aNetworkFailureStillShowsItWhenThePhoneKnowsTheOwner() = runBlocking {
        val app = PushFixture()
        app.settings.ownerIs(PushFixture.OWNER)
        app.waiting.answer = Result.failure(java.io.IOException("offline"))
        app.notifier.show(summary)
        assertEquals(1, app.shown.size)
    }

    @Test
    fun tappingItOpensAdminOnTheFirstQueueThatWaits() = runBlocking {
        val app = PushFixture()
        app.settings.ownerIs(PushFixture.OWNER)
        app.notifier.show(summary.copy(approval = 0, reports = 1))
        val tapped = shadowOf(app.shown.single().contentIntent).savedIntent
        assertEquals(PushOpen.Admin("reports"), PushOpen.fromExtras { tapped.getStringExtra(it) })
    }

    @Test
    fun aListThatWasAskedForComesInItsOwnChannelWithTheDefaultWordsAndOpensTheList() = runBlocking {
        val app = PushFixture(signedIn = null)
        app.notifier.show(PushMessage.SearchReady(id = "n1", listId = "list-9", listTitle = "Best ramen", title = null, body = null))
        val made = app.shown.single()
        assertEquals("askedFor", made.channelId)
        assertEquals("We made it: Best ramen", made.extras.getString(Notification.EXTRA_TITLE))
        val tapped = shadowOf(made.contentIntent).savedIntent
        assertEquals(PushOpen.PublishedList("list-9"), PushOpen.fromExtras { tapped.getStringExtra(it) })
    }
}
