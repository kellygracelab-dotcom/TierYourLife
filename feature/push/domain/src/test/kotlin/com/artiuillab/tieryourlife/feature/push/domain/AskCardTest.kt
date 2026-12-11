package com.artiuillab.tieryourlife.feature.push.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskCardTest {

    private val asks = FakePushAsks()
    private val push = FakePushSettings(PushState(allowed = false, chosen = emptySet()))
    private val steps = mutableListOf<AskStep>()
    private val card = AskCard(AskMoment.Published, asks, push) { steps += it }

    @Test
    fun offered_itStandsOnce_andTakesTodaysPlace() {
        card.offer()
        card.offer()
        assertTrue(card.showing.value)
        assertEquals(listOf(AskStep.Shown), steps)
        assertFalse(AskCard(AskMoment.Result, asks.apply { record = record.copy(finished = 2) }, push) {}.also { it.offer() }.showing.value)
    }

    @Test
    fun turnOn_choosesNewListsAndUpdates_andAYesSaysNotificationsOn() {
        card.offer()
        card.turnOn()
        assertFalse(card.showing.value)
        assertTrue(PushChannel.News in push.state.value.chosen)
        card.answered(SystemAnswer.Granted)
        assertEquals(1, card.grants.value)
        assertEquals(listOf(AskStep.Shown, AskStep.TurnOn, AskStep.Granted), steps)
        assertFalse(asks.record.dismissed)
    }

    @Test
    fun aNoInTheSystemsDialog_endsBothCards() {
        card.offer()
        card.turnOn()
        card.answered(SystemAnswer.Refused)
        assertTrue(asks.record.dismissed)
        assertEquals(0, card.grants.value)
    }

    @Test
    fun notNow_endsBothCards() {
        card.offer()
        card.notNow()
        assertFalse(card.showing.value)
        assertTrue(asks.record.dismissed)
        assertEquals(listOf(AskStep.Shown, AskStep.NotNow), steps)
    }

    @Test
    fun aYesInTheSystemsSettings_countsOnReturn() {
        card.offer()
        card.turnOn()
        card.answered(SystemAnswer.Settings)
        card.resumed()
        assertEquals(0, card.grants.value)
        push.states.value = push.states.value.copy(allowed = true)
        card.resumed()
        card.resumed()
        assertEquals(1, card.grants.value)
        assertEquals(AskStep.Granted, steps.last())
    }

    @Test
    fun withoutTheSettingsPage_comingBackCountsNothing() {
        push.states.value = push.states.value.copy(allowed = true)
        card.resumed()
        assertEquals(0, card.grants.value)
        assertTrue(steps.isEmpty())
    }
}
