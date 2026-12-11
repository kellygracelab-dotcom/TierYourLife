package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.AdminAskViewModel.Companion.asks
import com.artiuillab.tieryourlife.feature.push.domain.FakePushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminAskViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun onlyTheOwnerIsAsked_andOnlyWhileAdminCannotReachThePhone() {
        assertFalse(asks(PushState(allowed = true, owner = false, chosen = emptySet()), notNow = false))
        assertTrue(asks(PushState(allowed = false, owner = true), notNow = false))
        assertTrue(asks(PushState(allowed = true, owner = true, blocked = setOf(PushChannel.Admin)), notNow = false))
        assertFalse(asks(PushState(allowed = true, owner = true), notNow = false))
        assertFalse(asks(PushState(allowed = false, owner = true), notNow = true))
    }

    @Test
    fun notNowIsRemembered(): Unit = runBlocking {
        val push = FakePushSettings(PushState(allowed = true, owner = true, chosen = emptySet()))
        val ask = AdminAskViewModel(push)
        ask.asking.firstWithin { it }
        ask.notNow()
        assertTrue(push.adminAskDismissed)
        ask.asking.firstWithin { !it }
    }

    @Test
    fun turningOnSwitchesAdminOn_andSaysWhenTheSystemStillStandsInTheWay() {
        val chosenOff = FakePushSettings(PushState(allowed = true, owner = true, chosen = emptySet()))
        assertFalse(AdminAskViewModel(chosenOff).turnOn())
        assertEquals(setOf(PushChannel.Admin), chosenOff.state.value.chosen)

        assertTrue(AdminAskViewModel(FakePushSettings(PushState(allowed = false, owner = true))).turnOn())

        val channelOff = AdminAskViewModel(FakePushSettings(PushState(allowed = true, owner = true, blocked = setOf(PushChannel.Admin))))
        assertTrue(channelOff.turnOn())
        assertTrue(channelOff.blockedHere())
    }
}
