package com.artiuillab.tieryourlife.navigation

import androidx.compose.runtime.Composable
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.artiuillab.tieryourlife.feature.account.presentation.rules.PublicRulesHost

/** The rules for public content, over every screen whenever a contribution waits for them. */
@Composable
fun PublicRulesOverlay(consent: PublicRulesConsent) = PublicRulesHost(consent)
