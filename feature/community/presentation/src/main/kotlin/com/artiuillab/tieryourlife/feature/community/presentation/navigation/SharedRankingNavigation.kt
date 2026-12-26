package com.artiuillab.tieryourlife.feature.community.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.artiuillab.tieryourlife.feature.community.presentation.link.SharedRankingScreen
import com.artiuillab.tieryourlife.feature.community.presentation.link.SharedRankingWays

/** Somebody's placing, sent as a link. */
fun NavGraphBuilder.sharedRankingScreen(ways: SharedRankingWays) {
    composable<CommunityRoute.SharedRanking> { SharedRankingScreen(ways) }
}

fun NavController.navigateToSharedRanking(code: String) {
    navigate(CommunityRoute.SharedRanking(code))
}
