package com.artiuillab.tieryourlife.feature.community.presentation.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.artiuillab.tieryourlife.feature.community.presentation.author.AuthorScreen
import com.artiuillab.tieryourlife.feature.community.presentation.following.FollowingScreen
import com.artiuillab.tieryourlife.feature.community.presentation.list.CommunityListScreen
import com.artiuillab.tieryourlife.feature.community.presentation.list.ListNotice
import com.artiuillab.tieryourlife.feature.community.presentation.list.ReaderCardPicker
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.AdminPane
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.ModerationScreen
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.NoPlay

fun NavGraphBuilder.communityListScreen(
    onBack: () -> Unit,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit,
    onAuthorClick: (uid: String, name: String, photoUrl: String?) -> Unit,
    /** Another published list named on this one: the one it was based on. */
    onOpenList: (String) -> Unit = {},
    /** Play over the list; its result fills Mine. */
    play: BoardPlay = NoPlay,
    cardPicker: ReaderCardPicker? = null,
    /** A guest asked to follow or to like: the account screen, and back to the list after. */
    onSignIn: () -> Unit = {},
    onSignInAtOnce: () -> Unit = onSignIn,
    whenLeftByBack: (NavBackStackEntry, () -> Unit) -> Unit = { _, _ -> },
) {
    composable<CommunityRoute.CommunityList> { entry ->
        CommunityListScreen(
            onBack = onBack,
            onOpenSaved = { onOpenBoard(ListNotice.OpenBoard(it)) },
            onOpenBoard = onOpenBoard,
            onAuthorClick = onAuthorClick,
            onOpenList = onOpenList,
            play = play,
            cardPicker = cardPicker,
            onSignIn = onSignIn,
            onSignInAtOnce = onSignInAtOnce,
            whenLeftByBack = { told -> whenLeftByBack(entry, told) },
        )
    }
}

/** With what the card showed, so the screen has something to draw before the answer. */
fun NavController.navigateToCommunityList(route: CommunityRoute.CommunityList) {
    navigate(route)
}

/** By id alone, from a place that holds no card: the screen waits with a spinner. */
fun NavController.navigateToCommunityList(publishedId: String) {
    navigate(CommunityRoute.CommunityList(publishedId))
}

fun NavGraphBuilder.authorScreen(
    onBack: () -> Unit,
    onOpenList: (CommunityRoute.CommunityList) -> Unit,
    /** A guest tapped Follow: the account screen, and the follow once they are in. */
    onSignIn: () -> Unit = {},
) {
    composable<CommunityRoute.Author> {
        AuthorScreen(onBack = onBack, onOpenList = onOpenList, onSignIn = onSignIn)
    }
}

fun NavController.navigateToAuthor(uid: String, name: String, photoUrl: String?) {
    navigate(CommunityRoute.Author(uid, name, photoUrl))
}

fun NavGraphBuilder.followingScreen(
    onBack: () -> Unit,
    onOpenAuthor: (uid: String, name: String, photoUrl: String?) -> Unit,
    onOpenTopic: (CommunityRoute.Topic) -> Unit,
    onOpenSection: (CommunityRoute.Section) -> Unit = {},
) {
    composable<CommunityRoute.Following> {
        FollowingScreen(
            onBack = onBack,
            onOpenAuthor = onOpenAuthor,
            onOpenTopic = { onOpenTopic(CommunityRoute.Topic.of(it)) },
            onOpenSection = { onOpenSection(CommunityRoute.Section(it)) },
        )
    }
}

fun NavController.navigateToFollowing() {
    navigate(CommunityRoute.Following)
}

fun NavGraphBuilder.moderationScreen(onBack: () -> Unit, onOpenList: (String) -> Unit) {
    composable<CommunityRoute.Moderation> { entry ->
        ModerationScreen(onBack = onBack, onOpenList = onOpenList, startPane = AdminPane.named(entry.toRoute<CommunityRoute.Moderation>().pane))
    }
}

fun NavController.navigateToModeration(pane: String? = null) {
    navigate(CommunityRoute.Moderation(pane))
}
