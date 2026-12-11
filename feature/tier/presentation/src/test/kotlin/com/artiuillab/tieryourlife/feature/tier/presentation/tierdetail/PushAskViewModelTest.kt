package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.feature.push.domain.FakePushAsks
import com.artiuillab.tieryourlife.feature.push.domain.FakePushSettings
import com.artiuillab.tieryourlife.feature.push.domain.SystemAnswer
import org.junit.Assert.assertEquals
import org.junit.Test

class PushAskViewModelTest {

    // Backend's names of 12.12: push.ask.published.{shown|turn_on|granted|not_now}.
    @Test
    fun eachStepOfTheCard_isCountedUnderThePublishedMoment() {
        val usage = RecordingUsage()
        val card = PushAskViewModel(FakePushSettings(), FakePushAsks(), usage).card
        card.offer()
        card.turnOn()
        card.answered(SystemAnswer.Granted)
        assertEquals(listOf("push.ask.published.shown", "push.ask.published.turn_on", "push.ask.published.granted"), usage.counted)
    }

    @Test
    fun notNow_isCountedToo() {
        val usage = RecordingUsage()
        val card = PushAskViewModel(FakePushSettings(), FakePushAsks(), usage).card
        card.offer()
        card.notNow()
        assertEquals(listOf("push.ask.published.shown", "push.ask.published.not_now"), usage.counted)
    }
}
