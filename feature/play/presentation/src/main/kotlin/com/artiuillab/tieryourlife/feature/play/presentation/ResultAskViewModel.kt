package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.core.theme.ui.rememberAskNotifications
import com.artiuillab.tieryourlife.core.usage.PushAskMoment
import com.artiuillab.tieryourlife.core.usage.PushAskStep
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.feature.push.domain.AskCard
import com.artiuillab.tieryourlife.feature.push.domain.AskMoment
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.SystemAnswer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The card in «Your ranking is ready» asking for notifications (Design's brief of 12.12, moment 3). */
@HiltViewModel
class ResultAskViewModel @Inject constructor(push: PushSettings, asks: PushAsks, usage: Usage) : ViewModel() {
    val card = AskCard(AskMoment.Result, asks, push) { step ->
        usage.count(UsageFeature.pushAsk(PushAskMoment.Result, PushAskStep.valueOf(step.name)))
    }
}

@Composable
internal fun rememberPushAsk(card: AskCard): PushAsk {
    val showing by card.showing.collectAsStateWithLifecycle()
    val grants by card.grants.collectAsStateWithLifecycle()
    val ask = rememberAskNotifications { answer -> card.answered(SystemAnswer.valueOf(answer.name)) }
    LifecycleResumeEffect(card) {
        card.resumed()
        onPauseOrDispose {}
    }
    return PushAsk(
        showing = showing,
        grants = grants,
        onTurnOn = {
            card.turnOn()
            ask()
        },
        onNotNow = card::notNow,
        onOffer = card::offer,
    )
}
