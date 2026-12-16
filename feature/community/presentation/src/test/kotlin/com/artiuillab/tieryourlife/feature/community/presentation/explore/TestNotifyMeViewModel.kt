package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits

/** NotifyMeViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testNotifyMeViewModel(
    waits: SearchWaits,
    push: PushSettings,
    usage: Usage = Usage.None,
) = NotifyMeViewModel(waits, push, usage)
