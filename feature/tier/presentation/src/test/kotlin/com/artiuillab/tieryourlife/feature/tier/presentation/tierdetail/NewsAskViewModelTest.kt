package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.feature.push.domain.FakePushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.NewsAskViewModel.Companion.asks
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NewsAskViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun offeredOnlyWhileNewsCannotReachThePhone_andUntilAnswered() {
        assertTrue(asks(PushState(allowed = false), answered = false))
        assertTrue(asks(PushState(allowed = true, chosen = emptySet()), answered = false))
        assertFalse(asks(PushState(allowed = true), answered = false))
        assertFalse(asks(PushState(allowed = false), answered = true))
    }

    @Test
    fun turningOn_choosesNews_isRemembered_andSaysWhenTheSystemStandsInTheWay() {
        val push = FakePushSettings(PushState(allowed = false, chosen = emptySet()))
        assertTrue(NewsAskViewModel(push).turnOn())
        assertTrue(PushChannel.News in push.state.value.chosen)
        assertTrue(push.newsAskDismissed)

        assertFalse(NewsAskViewModel(FakePushSettings(PushState(allowed = true, chosen = emptySet()))).turnOn())
    }

    @Test
    fun notNowIsRemembered() {
        val push = FakePushSettings(PushState(allowed = false))
        NewsAskViewModel(push).notNow()
        assertTrue(push.newsAskDismissed)
    }
}
