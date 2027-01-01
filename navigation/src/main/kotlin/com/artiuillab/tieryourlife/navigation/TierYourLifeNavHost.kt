package com.artiuillab.tieryourlife.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.artiuillab.tieryourlife.core.settings.Features
import com.artiuillab.tieryourlife.core.settings.ThemeChoice
import com.artiuillab.tieryourlife.core.theme.layout.FullScreenTasks
import com.artiuillab.tieryourlife.core.theme.layout.LocalFullScreenTasks
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.feature.account.presentation.navigation.accountScreen
import com.artiuillab.tieryourlife.feature.account.presentation.navigation.navigateToAccount
import com.artiuillab.tieryourlife.feature.aistudio.presentation.navigation.aiStudioScreen
import com.artiuillab.tieryourlife.feature.aistudio.presentation.navigation.navigateToAiStudio
import com.artiuillab.tieryourlife.feature.community.presentation.explore.CommunityHomeScreen
import com.artiuillab.tieryourlife.feature.community.presentation.explore.PrepareCommunityPictures
import com.artiuillab.tieryourlife.feature.community.presentation.link.SharedRankingWays
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.ProvideAdminWaiting
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.CommunityRoute
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.allSectionsScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.authorScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.communityListScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.followingScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.moderationScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToAllSections
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToAuthor
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToCommunityList
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToFollowing
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToModeration
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToProposeSection
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToSection
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToSharedRanking
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.navigateToTopic
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.proposeSectionScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.rememberListOpener
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.sectionScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.sharedRankingScreen
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.topicScreen
import com.artiuillab.tieryourlife.feature.play.presentation.PlayOverBoards
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.hiddenScreen
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.navigateToHidden
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.navigateToNotifications
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.navigateToSettings
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.notificationsScreen
import com.artiuillab.tieryourlife.feature.settings.presentation.navigation.settingsScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.ADDED_ITEMS_RESULT_KEY
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.COVER_CHANGED_RESULT_KEY
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.REMOVED_TIER_RESULT_KEY
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.Route
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.TOPIC_CHANGED_RESULT_KEY
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.adjustCoverScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.coverPickerScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.navigateToAdjustCover
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.navigateToCoverPicker
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.navigateToTierDetail
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.navigateToTopicPicker
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.navigateToTrash
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.tierDetailScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.topicPickerScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.trashScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.BoardCardPicker
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsScreen

@Composable
fun TierYourLifeNavHost(
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
    navController: NavHostController = rememberNavController(),
    handOff: HandOff? = null,
    onHandOffDone: () -> Unit = {},
    onBoardShown: (Long?) -> Unit = {},
    opening: PushOpen? = null,
    onOpened: () -> Unit = {},
) {
    // The rail replaces the tabs once there is room beside the content.
    // Outside the NavHost so it stays put while destinations change under it.
    // A full-screen task, the duels or the AI studio, has the window to itself.
    val tasks = remember { FullScreenTasks() }
    val entry by navController.currentBackStackEntryAsState()
    val listsLeft = remember { ListsLeftByBack() }
    ProvideAdminWaiting {
    Row(Modifier.fillMaxSize()) {
        if (currentWindowShape.hasRail && !tasks.any && !railHiddenOn(entry?.destination?.route)) {
            HomeRail(
                selected = railDestinationOf(entry),
                onSelect = { destination -> navController.goTo(destination) },
                // The phone's corner button, moved. The request travels in the
                // route, so only the lists screen it opens hears it.
                onNewList = { navController.navigateToHome(community = false, makeBoard = true) },
            )
        }
        CompositionLocalProvider(LocalFullScreenTasks provides tasks) {
            NavContent(
                navController = navController,
                themeChoice = themeChoice,
                onThemeChoiceChange = onThemeChoiceChange,
                languageTag = languageTag,
                onLanguageTagChange = onLanguageTagChange,
                whenLeftByBack = listsLeft::shown,
            )
        }
    }
    }
    TellListsLeftByBack(navController, listsLeft)
    HandOffDelivery(navController, handOff, onHandOffDone)
    PushDelivery(navController, opening, onOpened)
    BoardReporter(navController, onBoardShown)
}

/** Where a tapped notification goes, once the graph is set: on top of wherever the app was. */
@Composable
private fun PushDelivery(navController: NavHostController, opening: PushOpen?, onDone: () -> Unit) {
    LaunchedEffect(opening) {
        when (val target = opening ?: return@LaunchedEffect) {
            PushOpen.Home -> navController.navigateToHome(community = false)
            PushOpen.Community -> navController.navigateToHome(community = true)
            is PushOpen.PublishedList -> navController.navigateToCommunityList(target.id)
            is PushOpen.SharedRanking -> navController.navigateToSharedRanking(target.code)
            is PushOpen.Admin -> navController.navigateToModeration(target.pane)
        }
        onDone()
    }
}

/** What the cover handed over, opened once the phone is open: after the graph is set, so there is somewhere to go. */
@Composable
private fun HandOffDelivery(navController: NavHostController, handOff: HandOff?, onDone: () -> Unit) {
    LaunchedEffect(handOff) {
        val subject = handOff?.subject ?: return@LaunchedEffect
        when (val destination = HandOffRules.destinationOf(subject)) {
            is HandOffDestination.Board -> navController.navigateToTierDetail(destination.listId, destination.focusTierId)
            is HandOffDestination.CommunityList -> navController.navigateToCommunityList(
                CommunityRoute.CommunityList(publishedId = destination.publishedId, title = destination.title.ifEmpty { null }),
            )
            HandOffDestination.Home -> Unit
        }
        onDone()
    }
}

/** Tells the cover which board is open, so a phone shut on one opens the cover on that list. */
@Composable
private fun BoardReporter(navController: NavHostController, onBoardShown: (Long?) -> Unit) {
    val entry by navController.currentBackStackEntryAsState()
    LaunchedEffect(entry) {
        val board = entry?.takeIf { it.destination.hasRoute<Route.TierDetail>() }?.toRoute<Route.TierDetail>()
        onBoardShown(board?.tierListId)
    }
}

/** Null off the rail's own destinations: a rail with nothing lit is honest about being somewhere it did not take you. */
private fun railDestinationOf(entry: NavBackStackEntry?): RailDestination? {
    val route = entry?.destination?.route
    // Read only when the route is the one that carries it: toRoute on any
    // other destination throws, and a board is not a place to crash.
    val onCommunity = route?.contains("TierLists") == true &&
        runCatching { entry.toRoute<Route.TierLists>().community }.getOrDefault(false)
    return railDestinationFor(route, onCommunity)
}

/** The rule on its own, so it can be unit-tested. A type-safe route serialises to its class name plus arguments; only the last name counts, so a sibling route in the same file cannot light the wrong item. */
internal fun railDestinationFor(route: String?, onCommunity: Boolean): RailDestination? =
    when (route?.substringBefore('?')?.substringBefore('/')?.substringAfterLast('.')) {
        null -> null
        "TierLists" -> if (onCommunity) RailDestination.Community else RailDestination.Lists
        "Settings" -> RailDestination.Settings
        else -> null
    }

/**
 * Opened from a board's List settings. The usual push fades the new screen in
 * over the old, and the settings showed through for the length of it; here
 * the new screen is solid from its first frame and the settings fade at once.
 */
internal fun takesOverListSettings(route: String?): Boolean =
    route?.substringBefore('?')?.substringBefore('/')?.substringAfterLast('.') in LIST_SETTINGS_TARGETS

private val LIST_SETTINGS_TARGETS = setOf("CoverPicker", "TopicPicker", "AdjustCover")

/** Destinations that are one task from end to end and want every pixel of a short window for it. */
internal fun railHiddenOn(route: String?): Boolean =
    route?.substringBefore('?')?.substringBefore('/')?.substringAfterLast('.') == "AiStudioRoute"

private fun NavHostController.goTo(destination: RailDestination) {
    when (destination) {
        RailDestination.Lists -> navigateToHome(community = false)
        RailDestination.Community -> navigateToHome(community = true)
        RailDestination.Settings -> navigateToSettings()
    }
}

/** The two halves of the home screen are joined here rather than in a feature: they are on their way into two, and only this module will see both. */
private fun NavGraphBuilder.homeScreen(navController: NavHostController, openList: (CommunityRoute.CommunityList) -> Unit) {
    composable<Route.TierLists> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.TierLists>()
        val hasRail = currentWindowShape.hasRail
        PrepareCommunityPictures(beside = if (hasRail) RAIL_WIDTH else 0.dp)
        HomeScreen(
            startOnCommunity = route.community,
            mine = { tabs, arrival, toCommunity ->
                TierListsScreen(
                    makeBoard = route.makeBoard,
                    onTierListClick = { id -> navController.navigateToTierDetail(id) },
                    onSettingsClick = { navController.navigateToSettings() },
                    onSignInClick = { navController.navigateToAccount() },
                    onNewListCreated = { id, first -> navController.navigateToTierDetail(id, fresh = true, firstBoard = first) },
                    tabs = tabs,
                    onContinueStarted = { id, resume -> openList(CommunityRoute.CommunityList(publishedId = id, resumeGame = resume)) },
                    onTryReadyList = { id, title, cards ->
                        openList(CommunityRoute.CommunityList(publishedId = id, title = title, itemCount = cards, anonymous = true, rankFirst = true))
                    },
                    // The rail shows which half is open, so there it is the rail's own way over.
                    onMoreLists = { if (hasRail) navController.goTo(RailDestination.Community) else toCommunity() },
                    arrival = arrival,
                )
            },
            community = { tabs ->
                CommunityHomeScreen(
                    onOpenList = openList,
                    onAuthorClick = { uid, name, photoUrl -> navController.navigateToAuthor(uid, name, photoUrl) },
                    onSettingsClick = { navController.navigateToSettings() },
                    onManageFollowing = { navController.navigateToFollowing() },
                    onOpenSection = { route -> navController.navigateToSection(route) },
                    onOpenTopic = { route -> navController.navigateToTopic(route) },
                    tabs = tabs,
                    onOpenAllSections = { navController.navigateToAllSections() },
                    onSignIn = { navController.navigateToAccount() },
                    onListMade = { id -> navController.navigateToTierDetail(id, fresh = true) },
                )
            },
        )
    }
}

// Claude Design, 03.11: shared axis X where the old screen never fades. Every
// frame draws over one solid screen, so the darker frame of two translucent
// ones cannot happen.
private const val PUSH_MILLIS = 300
private const val PUSH_FADE_MILLIS = 200
private const val POP_MILLIS = 250
private const val POP_FADE_MILLIS = 150
private const val TOP_LEVEL_FADE_MILLIS = 150
private const val HANDOVER_FADE_MILLIS = 90
private const val GESTURE_SCALE = 0.92f
private val AXIS_SHIFT = 30.dp

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTopLevels(): Boolean =
    isTopLevel(initialState) && isTopLevel(targetState)

private fun isTopLevel(entry: NavBackStackEntry): Boolean = railDestinationFor(entry.destination.route, false) != null

private fun pushIn(shift: Int): EnterTransition =
    slideInHorizontally(tween(PUSH_MILLIS, easing = EmphasizedDecelerate)) { shift } +
        fadeIn(tween(PUSH_FADE_MILLIS, easing = LinearEasing))

private fun pushAside(shift: Int): ExitTransition =
    slideOutHorizontally(tween(PUSH_MILLIS, easing = Emphasized)) { -shift }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.fromListSettings(): Boolean =
    initialState.destination.hasRoute<Route.TierDetail>() && takesOverListSettings(targetState.destination.route)

private fun takeOver(shift: Int): EnterTransition = slideInHorizontally(tween(PUSH_MILLIS, easing = EmphasizedDecelerate)) { shift }

private fun giveWay(shift: Int): ExitTransition = pushAside(shift) + fadeOut(tween(HANDOVER_FADE_MILLIS, easing = LinearEasing))

private fun comeBack(shift: Int): EnterTransition =
    slideInHorizontally(tween(POP_MILLIS, easing = EmphasizedDecelerate)) { -shift }

private fun popOut(shift: Int): ExitTransition =
    slideOutHorizontally(tween(POP_MILLIS, easing = EmphasizedAccelerate)) { shift } +
        fadeOut(tween(POP_FADE_MILLIS, easing = LinearEasing))

/** Under the finger the screen also shrinks a little, a card lifted off the one behind. */
private fun popOutUnderFinger(shift: Int): ExitTransition =
    popOut(shift) + scaleOut(tween(POP_MILLIS, easing = EmphasizedAccelerate), targetScale = GESTURE_SCALE)

/** Siblings at the top level don't move: the new one fades up over the old, which stays whole until it is gone. */
private fun topLevelIn(): EnterTransition = fadeIn(tween(TOP_LEVEL_FADE_MILLIS, easing = LinearEasing))

private fun holdBeneath(millis: Int): ExitTransition = fadeOut(tween(millis), targetAlpha = 1f)

/** Top-level destinations replace each other rather than piling up. */
private fun NavHostController.navigateToHome(community: Boolean, makeBoard: Boolean = false) {
    navigate(Route.TierLists(community, makeBoard)) {
        popUpTo(graph.startDestinationId) { inclusive = true }
        launchSingleTop = true
    }
}

@Composable
private fun NavContent(
    navController: NavHostController,
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
    whenLeftByBack: (NavBackStackEntry, () -> Unit) -> Unit,
) {
    // A card that knows the list is the reader's own goes to its board, with no page pushed in between.
    val openList = rememberListOpener(
        toBoard = { id -> navController.navigateToTierDetail(id) },
        toList = { route -> navController.navigateToCommunityList(route) },
    )
    val shift = with(LocalDensity.current) { AXIS_SHIFT.roundToPx() }
    NavHost(
        navController = navController,
        startDestination = Route.TierLists(),
        enterTransition = {
            when {
                betweenTopLevels() -> topLevelIn()
                fromListSettings() -> takeOver(shift)
                else -> pushIn(shift)
            }
        },
        exitTransition = {
            when {
                betweenTopLevels() -> holdBeneath(TOP_LEVEL_FADE_MILLIS)
                fromListSettings() -> giveWay(shift)
                else -> pushAside(shift)
            }
        },
        popEnterTransition = { if (betweenTopLevels()) topLevelIn() else comeBack(shift) },
        popExitTransition = { if (betweenTopLevels()) holdBeneath(TOP_LEVEL_FADE_MILLIS) else popOut(shift) },
        predictivePopEnterTransition = { if (betweenTopLevels()) topLevelIn() else comeBack(shift) },
        predictivePopExitTransition = { if (betweenTopLevels()) holdBeneath(TOP_LEVEL_FADE_MILLIS) else popOutUnderFinger(shift) },
    ) {
        homeScreen(navController, openList)
        tierDetailScreen(
            onBack = { navController.popBackStack() },
            onSignIn = { navController.navigateToAccount() },
            onSignInAtOnce = { navController.navigateToAccount(atOnce = true) },
            // Replaces the board rather than stacking: the column beside it
            // switches boards, it does not go deeper.
            onOpenList = { id ->
                navController.navigate(Route.TierDetail(id)) {
                    popUpTo<Route.TierDetail> { inclusive = true }
                }
            },
            onOpenAiStudio = { tierListId, listTitle ->
                if (Features.GENERATION_OFFERED) navController.navigateToAiStudio(tierListId, listTitle)
            },
            onChooseCover = { id -> navController.navigateToCoverPicker(id) },
            onAdjustCover = { id -> navController.navigateToAdjustCover(id) },
            onAdjustPicture = { id, itemId -> navController.navigateToAdjustCover(id, itemId = itemId) },
            onChooseTopic = { id -> navController.navigateToTopicPicker(id) },
            onOpenPublishedList = { id -> navController.navigateToCommunityList(id) },
            // As others see it, without handing straight back to this board.
            onSeeInCommunity = { id ->
                navController.navigateToCommunityList(CommunityRoute.CommunityList(id, mine = true, fromBoard = true))
            },
            play = PlayOverBoards,
            onProposeSection = { fileUnder, name -> navController.navigateToProposeSection(fileUnder, name) },
            whenLeftByBack = whenLeftByBack,
        )
        coverPickerScreen(
            onBack = { navController.popBackStack() },
            // The board behind it reads its own row again rather than being told what changed.
            onSaved = {
                navController.previousBackStackEntry?.savedStateHandle?.set(COVER_CHANGED_RESULT_KEY, true)
                navController.popBackStack()
            },
            onAdjust = { id ->
                navController.previousBackStackEntry?.savedStateHandle?.set(COVER_CHANGED_RESULT_KEY, true)
                navController.navigateToAdjustCover(id, replacingPicker = true)
            },
        )
        adjustCoverScreen(
            onClose = { navController.popBackStack() },
            onSaved = {
                navController.previousBackStackEntry?.savedStateHandle?.set(COVER_CHANGED_RESULT_KEY, true)
                navController.popBackStack()
            },
        )
        topicPickerScreen(
            onBack = { navController.popBackStack() },
            onSaved = {
                navController.previousBackStackEntry?.savedStateHandle?.set(TOPIC_CHANGED_RESULT_KEY, true)
                navController.popBackStack()
            },
        )
        settingsScreen(
            onBack = { navController.popBackStack() },
            onTrashClick = { navController.navigateToTrash() },
            onHiddenClick = { navController.navigateToHidden() },
            onNotificationsClick = { navController.navigateToNotifications() },
            onModerationClick = { navController.navigateToModeration() },
            onAccountClick = { navController.navigateToAccount() },
            themeChoice = themeChoice,
            onThemeChoiceChange = onThemeChoiceChange,
            languageTag = languageTag,
            onLanguageTagChange = onLanguageTagChange,
        )
        trashScreen(onBack = { navController.popBackStack() })
        hiddenScreen(onBack = { navController.popBackStack() })
        notificationsScreen(onBack = { navController.popBackStack() })
        moderationScreen(
            onBack = { navController.popBackStack() },
            // Only reachable on a window too narrow for the pane beside the queue.
            onOpenList = { id -> navController.navigateToCommunityList(id) },
        )
        accountScreen(onClose = { navController.popBackStack() })
        authorScreen(
            onBack = { navController.popBackStack() },
            onOpenList = openList,
            onSignIn = { navController.navigateToAccount() },
        )
        sectionScreen(
            onBack = { navController.popBackStack() },
            onOpenList = openList,
            onAuthorClick = { uid, name, photoUrl -> navController.navigateToAuthor(uid, name, photoUrl) },
            onOpenTopic = { route -> navController.navigateToTopic(route) },
            onSignIn = { navController.navigateToAccount() },
            onOpenBoard = { id -> navController.navigateToTierDetail(id) },
            onOpenSection = { route -> navController.navigateToSection(route) },
        )
        allSectionsScreen(
            onBack = { navController.popBackStack() },
            onOpenSection = { route -> navController.navigateToSection(route) },
            onProposeSection = { navController.navigateToProposeSection() },
            onSignIn = { navController.navigateToAccount() },
        )
        proposeSectionScreen(
            onClose = { navController.popBackStack() },
            // The form goes; a guest comes back to it signed in by opening it again.
            onSignIn = {
                navController.popBackStack()
                navController.navigateToAccount()
            },
            onOpenSection = { route ->
                navController.popBackStack()
                navController.navigateToSection(route)
            },
        )
        followingScreen(
            onBack = { navController.popBackStack() },
            onOpenAuthor = { uid, name, photoUrl -> navController.navigateToAuthor(uid, name, photoUrl) },
            onOpenTopic = { route -> navController.navigateToTopic(route) },
            onOpenSection = { route -> navController.navigateToSection(route) },
        )
        topicScreen(
            onBack = { navController.popBackStack() },
            onOpenList = openList,
            onAuthorClick = { uid, name, photoUrl -> navController.navigateToAuthor(uid, name, photoUrl) },
            onSignIn = { navController.navigateToAccount() },
            onOpenTopic = { route -> navController.navigateToTopic(route) },
            onOpenSection = { route -> navController.navigateToSection(route) },
        )
        sharedRankingScreen(
            SharedRankingWays(
                onBack = { navController.popBackStack() },
                onOpenList = { id, toRank -> navController.navigateToCommunityList(CommunityRoute.CommunityList(id, rankFirst = toRank)) },
                onOpenBoard = { id -> navController.navigateToTierDetail(id) },
                onOpenCommunity = { navController.navigateToHome(community = true) },
            ),
        )
        communityListScreen(
            cardPicker = { board, dismiss, items, signIn ->
                BoardCardPicker(board, dismiss, items, signIn)
            },
            onBack = { navController.popBackStack() },
            onOpenList = { id -> navController.navigateToCommunityList(id) },
            // The copy takes the published list's place: one move, and back
            // leads to where the list was found.
            onOpenBoard = { board ->
                navController.navigate(Route.TierDetail(board.boardId, focusTierId = board.focusTierId, focusPoolCardId = board.focusPoolCardId)) {
                    popUpTo<CommunityRoute.CommunityList> { inclusive = true }
                }
                board.removedTier?.let { navController.currentBackStackEntry?.savedStateHandle?.set(REMOVED_TIER_RESULT_KEY, it) }
            },
            onAuthorClick = { uid, name, photoUrl -> navController.navigateToAuthor(uid, name, photoUrl) },
            play = PlayOverBoards,
            onSignIn = { navController.navigateToAccount() },
            onSignInAtOnce = { navController.navigateToAccount(atOnce = true) },
            whenLeftByBack = whenLeftByBack,
        )
        // Not offered, not in the graph: no route reaches the screen, so the release does not carry it (Codex AD35).
        if (Features.GENERATION_OFFERED) {
            aiStudioScreen(
                onBack = { ids ->
                    if (ids.isNotEmpty()) {
                        navController.previousBackStackEntry?.savedStateHandle?.set(ADDED_ITEMS_RESULT_KEY, ArrayList(ids))
                    }
                    navController.popBackStack()
                },
            )
        }
    }
}
