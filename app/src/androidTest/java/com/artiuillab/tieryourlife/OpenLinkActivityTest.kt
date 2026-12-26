package com.artiuillab.tieryourlife

import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenLinkActivityTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun link(url: String) = Intent(Intent.ACTION_VIEW, url.toUri())
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .setPackage(context.packageName)

    private fun opens(url: String): String? =
        context.packageManager.resolveActivity(link(url), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.name

    @Test
    fun onlyTheLinkOfAListOrAPlacing_comesToTheApp() {
        val here = OpenLinkActivity::class.java.name
        assertEquals(here, opens("https://tieryourlife.com/l/abc"))
        assertEquals(here, opens("https://tieryourlife.com/l/abc?utm_source=telegram&from=share"))
        assertEquals(here, opens("https://tieryourlife.web.app/l/abc"))
        assertEquals(here, opens("https://tieryourlife.com/r/abc"))
        assertEquals(here, opens("https://tieryourlife.web.app/r/abc"))
        listOf(
            "https://tieryourlife.com/",
            "https://tieryourlife.com/lists/abc",
            "https://tieryourlife.com/privacy.html",
            "https://www.tieryourlife.com/l/abc",
            "https://www.tieryourlife.com/r/abc",
        ).forEach { assertEquals(it, null, opens(it)) }
    }

    // The first tap starts the app; the second reaches the same copy of it instead of putting another on top.
    @Test
    fun aLink_opensItsList_andTheNextOneInTheSameApp() {
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        try {
            val app = open("https://tieryourlife.com/l/first?utm_source=telegram", monitor)
            assertNotNull(app)
            assertEquals(PushOpen.PublishedList("first"), app?.asked())

            context.startActivity(link("https://tieryourlife.com/l/second?from=share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            waitUntil { app?.asked() == PushOpen.PublishedList("second") }
            // It has the new link a moment before it is resumed, which is when the monitor hears of it.
            waitUntil { monitor.lastActivity != null }
            assertSame(app, monitor.lastActivity)

            // Back leaves the list for the app's own screen under it, not the app.
            waitUntil { app?.onBackPressedDispatcher?.hasEnabledCallbacks() == true }
            instrumentation.runOnMainSync { app?.onBackPressedDispatcher?.onBackPressed() }
            instrumentation.waitForIdleSync()
            assertFalse(app?.isFinishing == true)
            instrumentation.runOnMainSync { app?.finish() }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    private fun open(url: String, monitor: Instrumentation.ActivityMonitor): MainActivity? {
        context.startActivity(link(url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return monitor.waitForActivityWithTimeout(WAIT_MS) as? MainActivity
    }

    private fun waitUntil(met: () -> Boolean) {
        val until = System.currentTimeMillis() + WAIT_MS
        var now = false
        while (!now && System.currentTimeMillis() < until) {
            instrumentation.runOnMainSync { now = met() }
            if (!now) Thread.sleep(POLL_MS)
        }
        assertTrue("Waited $WAIT_MS ms for nothing", now)
    }

    private fun MainActivity.asked(): PushOpen? = PushOpen.fromExtras { intent.getStringExtra(it) }

    private companion object {
        const val WAIT_MS = 20_000L
        const val POLL_MS = 100L
    }
}
