package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreen
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens

/** Null is a phone that could not get one, or has no need of it. */
class FakeFirstScreens(override val ready: FirstScreen? = null, private val answer: suspend () -> FirstScreen? = { ready }) : FirstScreens {
    override suspend fun get(): FirstScreen? = answer()
}
