package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.feature.push.domain.FakePushSettings
import com.artiuillab.tieryourlife.feature.push.domain.FakeSearchWaits
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import com.artiuillab.tieryourlife.feature.push.domain.WaitAnswer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotifyMeViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun aRefusedPermission_keepsNothing_andSaysSo() {
        val waits = FakeSearchWaits()
        val notifyMe = testNotifyMeViewModel(waits, FakePushSettings(PushState(allowed = false)))
        notifyMe.notify("ramen", allowed = false)
        assertEquals(NotifyProblem("ramen", NotifyProblem.Kind.Off), notifyMe.problem.value)
        assertTrue(waits.asked.isEmpty())
    }

    @Test
    fun theChannelOffInTheSystem_isOffToo() {
        val notifyMe = testNotifyMeViewModel(FakeSearchWaits(), FakePushSettings(PushState(allowed = true, blocked = setOf(PushChannel.AskedFor))))
        notifyMe.notify("ramen", allowed = true)
        assertEquals(NotifyProblem.Kind.Off, notifyMe.problem.value?.kind)
        assertEquals(PushChannel.AskedFor.id, notifyMe.blockedChannel())
    }

    @Test
    fun thePressIsTheConsent_itTurnsListsYouAskedForOn_andTheSearchWaits(): Unit = runBlocking {
        val waits = FakeSearchWaits()
        val push = FakePushSettings(PushState(allowed = true, chosen = emptySet()))
        val notifyMe = testNotifyMeViewModel(waits, push)
        notifyMe.notify("ramen", allowed = true)
        notifyMe.waiting.firstWithin { "ramen" in it }
        assertTrue(PushChannel.AskedFor in push.state.value.chosen)
        assertEquals(listOf("ramen"), waits.asked)

        notifyMe.cancel("ramen")
        notifyMe.waiting.firstWithin { it.isEmpty() }
    }

    @Test
    fun tooManyWaitsIsSaid(): Unit = runBlocking {
        val notifyMe = testNotifyMeViewModel(FakeSearchWaits(WaitAnswer.TooMany), FakePushSettings())
        notifyMe.notify("ramen", allowed = true)
        notifyMe.problem.firstWithin { it?.kind == NotifyProblem.Kind.TooMany }
    }

    // Backend's names of 12.12: the search moment counts the press, the system's dialog and its answer.
    @Test
    fun theSearchMoment_countsThePressTheDialogAndItsAnswer() {
        val usage = RecordingUsage()
        val notifyMe = testNotifyMeViewModel(FakeSearchWaits(), FakePushSettings(PushState(allowed = false)), usage)
        notifyMe.pressed()
        notifyMe.asked()
        notifyMe.notify("a", allowed = false)
        // Asked again with the permission already given: no dialog, so no answer to count.
        notifyMe.pressed()
        notifyMe.notify("a", allowed = false)
        assertEquals(
            listOf("push.ask.search.turn_on", "push.ask.search.shown", "push.ask.search.not_now", "push.ask.search.turn_on"),
            usage.counted,
        )
    }
}
