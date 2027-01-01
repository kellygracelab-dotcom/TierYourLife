package com.artiuillab.tieryourlife.feature.tier.presentation.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.NoPlay
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTier
import com.artiuillab.tieryourlife.feature.tier.presentation.coveradjust.AdjustCoverScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.coverpicker.CoverPickerScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.TierDetailScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.topicpicker.TopicPickerScreen
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.TrashScreen

const val REMOVED_TIER_RESULT_KEY = "removed_reader_tier"

const val ADDED_ITEMS_RESULT_KEY = "ai_added_item_ids"

/** Set by the cover picker on its way out, so the board behind it reads its row again. */
const val COVER_CHANGED_RESULT_KEY = "cover_changed"

/** The same, from the topic picker. */
const val TOPIC_CHANGED_RESULT_KEY = "topic_changed"

fun NavGraphBuilder.tierDetailScreen(
    onBack: () -> Unit,
    onOpenList: (Long) -> Unit = {},
    onOpenAiStudio: (tierListId: Long, listTitle: String) -> Unit,
    onChooseCover: (tierListId: Long) -> Unit = {},
    onAdjustCover: (tierListId: Long) -> Unit = {},
    onAdjustPicture: (tierListId: Long, itemId: Long) -> Unit = { _, _ -> },
    onChooseTopic: (tierListId: Long) -> Unit = {},
    onOpenPublishedList: (String) -> Unit = {},
    onSeeInCommunity: ((String) -> Unit)? = null,
    play: BoardPlay = NoPlay,
    onProposeSection: ((fileUnder: String?, name: String?) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    onSignInAtOnce: () -> Unit = onSignIn,
    whenLeftByBack: (NavBackStackEntry, () -> Unit) -> Unit = { _, _ -> },
) {
    composable<Route.TierDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.TierDetail>()
        val addedItemIds by backStackEntry.savedStateHandle
            .getStateFlow<List<Long>>(ADDED_ITEMS_RESULT_KEY, emptyList())
            .collectAsStateWithLifecycle()
        val removedTier by backStackEntry.savedStateHandle.getStateFlow<RemovedTier?>(REMOVED_TIER_RESULT_KEY, null).collectAsStateWithLifecycle()
        val coverChanged by backStackEntry.savedStateHandle
            .getStateFlow(COVER_CHANGED_RESULT_KEY, false)
            .collectAsStateWithLifecycle()
        val topicChanged by backStackEntry.savedStateHandle
            .getStateFlow(TOPIC_CHANGED_RESULT_KEY, false)
            .collectAsStateWithLifecycle()
        TierDetailScreen(
            onBack = onBack,
            onOpenAiStudio = { listTitle -> onOpenAiStudio(route.tierListId, listTitle) },
            onOpenList = onOpenList,
            onChooseCover = { onChooseCover(route.tierListId) },
            onAdjustCover = { onAdjustCover(route.tierListId) },
            onAdjustPicture = { itemId -> onAdjustPicture(route.tierListId, itemId) },
            addedItemIds = addedItemIds,
            openPoolAtStart = route.firstBoard,
            onAddedItemConsumed = { backStackEntry.savedStateHandle[ADDED_ITEMS_RESULT_KEY] = ArrayList<Long>() },
            coverChanged = coverChanged,
            onCoverChangeConsumed = { backStackEntry.savedStateHandle[COVER_CHANGED_RESULT_KEY] = false },
            onChooseTopic = { onChooseTopic(route.tierListId) },
            topicChanged = topicChanged,
            onTopicChangeConsumed = { backStackEntry.savedStateHandle[TOPIC_CHANGED_RESULT_KEY] = false },
            onOpenPublishedList = onOpenPublishedList,
            onSeeInCommunity = onSeeInCommunity,
            focusTierId = route.focusTierId,
            focusPoolCardId = route.focusPoolCardId,
            removedTier = removedTier,
            onRemovedTierConsumed = { backStackEntry.savedStateHandle.set<RemovedTier?>(REMOVED_TIER_RESULT_KEY, null) },
            play = play,
            onProposeSection = onProposeSection,
            onSignIn = onSignIn,
            onSignInAtOnce = onSignInAtOnce,
            whenLeftByBack = { told -> whenLeftByBack(backStackEntry, told) },
        )
    }
}

/** [onAdjust]: saved as a single picture, which goes straight on to choosing the part of it that shows. */
fun NavGraphBuilder.coverPickerScreen(onBack: () -> Unit, onSaved: () -> Unit, onAdjust: (tierListId: Long) -> Unit = {}) {
    composable<Route.CoverPicker> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.CoverPicker>()
        CoverPickerScreen(onBack = onBack, onSaved = onSaved, onAdjust = { onAdjust(route.tierListId) })
    }
}

fun NavGraphBuilder.adjustCoverScreen(onClose: () -> Unit, onSaved: () -> Unit) {
    composable<Route.AdjustCover> {
        AdjustCoverScreen(onClose = onClose, onSaved = onSaved)
    }
}

fun NavGraphBuilder.topicPickerScreen(onBack: () -> Unit, onSaved: () -> Unit) {
    composable<Route.TopicPicker> {
        TopicPickerScreen(onBack = onBack, onSaved = onSaved)
    }
}

fun NavGraphBuilder.trashScreen(onBack: () -> Unit) {
    composable<Route.Trash> {
        TrashScreen(onBack = onBack)
    }
}

fun NavController.navigateToTierDetail(id: Long, focusTierId: Long? = null, fresh: Boolean = false, firstBoard: Boolean = false) {
    navigate(Route.TierDetail(id, focusTierId, fresh, firstBoard))
}

fun NavController.navigateToCoverPicker(tierListId: Long) {
    navigate(Route.CoverPicker(tierListId))
}

/** In place of the picker when it hands over, so Back from here returns to the board. With [itemId], a card's picture. */
fun NavController.navigateToAdjustCover(tierListId: Long, replacingPicker: Boolean = false, itemId: Long? = null) {
    navigate(Route.AdjustCover(tierListId, itemId)) {
        if (replacingPicker) popUpTo<Route.CoverPicker> { inclusive = true }
    }
}

fun NavController.navigateToTopicPicker(tierListId: Long) {
    navigate(Route.TopicPicker(tierListId))
}

fun NavController.navigateToTrash() {
    navigate(Route.Trash)
}
