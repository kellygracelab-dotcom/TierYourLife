package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.common.currentLanguageTag
import com.artiuillab.tieryourlife.feature.tier.board.components.compare.UpdateCompareWindow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalPictureLost
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TrayAsk
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.NoPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.board.share.ShowRankingSheet
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardPublicationDialogs
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PublishSheet
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PublishSheetCalls
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.behindOr
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.boardThoughts

@Composable
fun TierDetailScreen(
    onBack: () -> Unit,
    onOpenList: (Long) -> Unit = {},
    onOpenAiStudio: (listTitle: String) -> Unit = {},
    onChooseCover: () -> Unit = {},
    onAdjustCover: () -> Unit = {},
    onAdjustPicture: (itemId: Long) -> Unit = {},
    coverChanged: Boolean = false,
    onCoverChangeConsumed: () -> Unit = {},
    onChooseTopic: () -> Unit = {},
    topicChanged: Boolean = false,
    onTopicChangeConsumed: () -> Unit = {},
    /** The published list this board is out as a ranking of, from the credit under the title. */
    onOpenPublishedList: (String) -> Unit = {},
    /** This board's own published list, as others see it. */
    onSeeInCommunity: ((String) -> Unit)? = null,
    addedItemIds: List<Long> = emptyList(),
    openPoolAtStart: Boolean = false,
    onAddedItemConsumed: () -> Unit = {},
    focusTierId: Long? = null,
    focusPoolCardId: Long? = null,
    removedTier: RemovedTier? = null,
    onRemovedTierConsumed: () -> Unit = {},
    /** Play over this board; navigation hands in the real one. */
    play: BoardPlay = NoPlay,
    /** The proposal form, from the end of the category picker. */
    onProposeSection: ((fileUnder: String?, name: String?) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    /** Google's own sheet at once, and back here: the window asking has said what the account is for. */
    onSignInAtOnce: () -> Unit = onSignIn,
    /** Takes what to call once the person has gone back from this board. */
    whenLeftByBack: (() -> Unit) -> Unit = {},
    viewModel: TierDetailViewModel = hiltViewModel(),
    originalLinks: OriginalLinkViewModel = hiltViewModel(),
    pushAsks: PushAskViewModel = hiltViewModel(),
    starterCards: StarterCardsViewModel = hiltViewModel(),
    ownLink: OwnLinkViewModel = hiltViewModel(),
) {
    val pushAsk = rememberPushAsk(pushAsks.card)
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val publication by viewModel.publicationState.collectAsStateWithLifecycle()
    val back = { viewModel.leave(onBack) }
    BackHandler(enabled = screen.untouchedDraft, onBack = back)
    LaunchedEffect(viewModel) { whenLeftByBack(viewModel.finishing::leftByBack) }
    val languageTag = currentLanguageTag()
    LaunchedEffect(viewModel, languageTag) { viewModel.readIn(languageTag) }
    LifecycleResumeEffect(viewModel) {
        viewModel.screenResumed()
        onPauseOrDispose {}
    }
    val state = screen.board
    val publish = screen.publish
    val thoughts = boardThoughts(viewModel.thoughts)
    KeepCopysLink(ownLink.upkeep, screen)
    var incomingPoolCard by rememberSaveable(focusPoolCardId) { mutableStateOf(focusPoolCardId) }
    var addSheetVisible by rememberSaveable { mutableStateOf(false) }
    var playOpen by rememberSaveable { mutableStateOf(false) }
    var showRanking by rememberSaveable { mutableStateOf(false) }
    var shareAsked by rememberSaveable { mutableStateOf(false) }
    val playRequest = (state as? TierDetailUiState.Success)?.list?.let { remember(it) { PlayRequest.ownBoard(it) } }

    // The picker is a screen of its own; the board reads its row again when it comes back changed.
    LaunchedEffect(coverChanged) {
        if (coverChanged) {
            viewModel.loadTierList()
            onCoverChangeConsumed()
        }
    }
    LaunchedEffect(topicChanged) {
        if (topicChanged) {
            viewModel.loadTierList()
            onTopicChangeConsumed()
        }
    }

    val loadedList = (state as? TierDetailUiState.Success)?.list
    val starters = starterTray(loadedList, starterCards, onChanged = viewModel::loadTierList)
    val originalLink = originalLinkOf(loadedList, originalLinks, onOpenPublishedList)

    CompositionLocalProvider(LocalPictureLost provides viewModel::pictureLost) {
        TierDetailScreenContent(
            state = state,
            allLists = screen.allLists,
            onOpenList = onOpenList,
            onBoardsBesideWanted = viewModel::wantBoardsBeside,
            addedItemIds = addedItemIds,
            userMessages = viewModel.userMessages,
            belowTopBar = originalLink,
            actions = TierDetailActions(
                pushAsk = pushAsk,
                onBack = back,
                onRetryRead = viewModel::retryRead,
                signedIn = screen.signedIn,
                ownName = screen.ownName,
                publishing = publish.publishing,
                publishError = publish.error,
                publicPending = publish.publicPending,
                categoryWanted = publish.categoryWanted,
                onSetPublic = viewModel::setPublic,
                publishedIsBehind = thoughts.behindOr(publish.publishedIsBehind),
                updateFilled = publish.updateFilled,
                updateDone = publish.done,
                changedElsewhere = publish.changedElsewhere,
                awaitingApproval = publish.awaitingApproval,
                updateReview = publish.updateReview,
                waitingForConnection = publish.waitingForConnection,
                onUpdatePublished = viewModel::updatePublished,
                onSeeInCommunity = onSeeInCommunity,
                onOpenOriginal = loadedList?.original()?.let { id -> { onOpenPublishedList(id) } },
                ownLink = ownLinkOf(loadedList, ownLink.link, screen.signedIn, onSignInAtOnce),
                onSetCategory = viewModel::setCategory,
                onCategoryNotChosen = viewModel::categoryNotChosen,
                onProposeSection = onProposeSection?.let { propose -> { fileUnder -> propose(fileUnder, null) } },
                onChooseCover = onChooseCover,
                onAdjustCover = onAdjustCover,
                onAdjustPicture = onAdjustPicture,
                onChooseTopic = onChooseTopic,
                onAddClick = { addSheetVisible = true },
                openPoolAtStart = openPoolAtStart,
                removedTier = removedTier,
                onRemovedTierConsumed = onRemovedTierConsumed,
                addedPoolCard = screen.addedPoolCard ?: incomingPoolCard,
                onPoolCardShown = { id ->
                    if (id == incomingPoolCard) incomingPoolCard = null
                    viewModel.poolCardShown(id)
                },
                onMoveItem = viewModel::moveItem,
                onReturnAllToPool = viewModel::returnAllToPool,
                onDeleteList = { viewModel.deleteList(onGone = back) },
                onDeleteItem = viewModel::deleteItem,
                onRestoreItem = viewModel::restoreItem,
                onForgetDeletedItem = viewModel::forgetDeletedItem,
                onReorderTiers = viewModel::reorderTiers,
                onDeleteTierToPool = viewModel::deleteTierToPool,
                onRestoreTier = viewModel::restoreTier,
                onAddTier = viewModel::addTier,
                onEditTier = viewModel::editTier,
                onSetDisplayMode = viewModel::setDisplayMode,
                onRenameList = viewModel::renameTierList,
                words = viewModel.words,
                thoughts = thoughts,
                onRenameItem = viewModel::renameItem,
                onOpenAiStudio = onOpenAiStudio,
                onConsumeAddedItem = {
                    onAddedItemConsumed()
                    viewModel.loadTierList()
                },
                onUndoAddedItem = viewModel::removeAddedItems,
                focusTierId = focusTierId,
                onPlay = {
                    starterCards.leave()
                    playOpen = true
                },
                starters = starters,
                trayAsk = TrayAsk.of(loadedList?.category),
                playSaved = playRequest?.let { play.isSaved(it.key) } == true,
                onPublish = barPublish(viewModel, screen.signedIn, onSignIn, onShowRanking = { showRanking = true }),
                shareAsked = shareAsked,
                onShareShown = { shareAsked = false },
            ),
        )
    }

    BoardPublicationDialogs(
        state = publication,
        signedIn = screen.signedIn,
        onConfirm = viewModel::confirmPublication,
        onDismissPreview = viewModel::dismissPublication,
        onDismissError = viewModel::dismissPublicationError,
        onRecheckOriginal = viewModel::recheckOriginal,
        onUpdateOverElsewhere = viewModel::updateOverElsewhere,
        onSignIn = onSignIn,
    )

    RankingOffer(viewModel, loadedList, publication, screen.signedIn, asked = showRanking, onAsked = { showRanking = it }, onSignIn = onSignInAtOnce)

    viewModel.comparison.collectAsStateWithLifecycle().value?.let { window ->
        UpdateCompareWindow(window, onReplace = viewModel::replacePublished, onKeepEditing = viewModel::keepEditing)
    }

    if (loadedList != null) {
        BoardPublishSheet(viewModel, loadedList, publish.publishing, publish.error, onProposeSection, onChooseCover, screen.signedIn, onSignIn)
    }

    if (playRequest != null) {
        play.Layer(
            request = playRequest,
            open = playOpen,
            // The moves went through the board's own repository; it only has to read itself again.
            onArranged = { _, _ -> viewModel.arrangedByGame() },
            onClose = { playOpen = false },
            rankings = PlayRankings(screen.signedIn, onShow = { showRanking = true }).takeIf { loadedList?.canJoinRankings() == true },
            onShare = { shareAsked = true },
        )
    }

    if (addSheetVisible && loadedList != null) {
        BoardCardPicker(loadedList, { addSheetVisible = false }, viewModel::addItemsToPool, onSignIn)
    }
}

/**
 * The bar's publish. A first publish opens its sheet even for a guest: the
 * sheet says an account is needed and signs them in, and so does a ranking's.
 * An Update asks for an account first and goes on by itself after.
 */
@Composable
private fun barPublish(viewModel: TierDetailViewModel, signedIn: Boolean, onSignIn: () -> Unit, onShowRanking: () -> Unit): (Publishing) -> Unit {
    val afterSignIn = publishAfterSignIn(signedIn = signedIn, onSignIn = onSignIn) { kind ->
        when (kind) {
            Publishing.Publish -> viewModel.openPublishSheet()
            Publishing.Update -> viewModel.updatePublished()
            Publishing.ShareRanking -> onShowRanking()
        }
    }
    return { kind ->
        when (kind) {
            Publishing.Publish -> viewModel.openPublishSheet()
            Publishing.ShareRanking -> onShowRanking()
            Publishing.Update -> afterSignIn(kind)
        }
    }
}

/** A copy of someone else's list, not among its rankings yet. */
private fun TierList.canJoinRankings(): Boolean = takenFrom != null && !isPublic

@Composable
private fun BoardPublishSheet(
    viewModel: TierDetailViewModel,
    list: TierList,
    busy: Boolean,
    error: PublishError?,
    onProposeSection: ((fileUnder: String?, name: String?) -> Unit)?,
    onChooseCover: () -> Unit,
    signedIn: Boolean,
    onSignIn: () -> Unit,
) {
    val sheet by viewModel.publishSheet.collectAsStateWithLifecycle()
    LaunchedEffect(signedIn, sheet?.afterSignIn) {
        if (signedIn) viewModel.signedInForSheet()
    }
    // Back from the cover picker, with or without a new cover.
    LifecycleResumeEffect(Unit) {
        viewModel.backToPublishSheet()
        onPauseOrDispose {}
    }
    val open = sheet?.takeUnless { it.away } ?: return
    PublishSheet(
        list = list,
        state = open,
        busy = busy,
        error = error,
        signedIn = signedIn,
        calls = PublishSheetCalls(
            onSection = viewModel::chooseSection,
            onTopic = viewModel::chooseTopic,
            onProposeTopic = viewModel::proposeTopic,
            onProposeSection = onProposeSection?.let { propose ->
                { name ->
                    viewModel.closePublishSheet()
                    propose(list.category, name)
                }
            },
            onShowThoughts = viewModel::showThoughtsFromSheet,
            onPublish = viewModel::publishFromSheet,
            onSignInAndPublish = {
                viewModel.publishFromSheetAfterSignIn()
                if (viewModel.publishSheet.value?.afterSignIn == true) onSignIn()
            },
            onName = viewModel::nameFromSheet,
            onDismiss = viewModel::closePublishSheet,
            onChangeCover = {
                viewModel.leavePublishSheetForCover()
                onChooseCover()
            },
        ),
    )
}

/** What others would see, before anything is shown: by the bar's button ([asked]) or as the last card is placed. */
@Composable
private fun RankingOffer(
    viewModel: TierDetailViewModel,
    list: TierList?,
    publication: BoardPublicationState,
    signedIn: Boolean,
    asked: Boolean,
    onAsked: (Boolean) -> Unit,
    onSignIn: () -> Unit,
) {
    val open = asked || publication.offer != null
    if (list == null || publication.error != null || !open) return
    ShowRankingSheet(
        list = list,
        signedIn = signedIn,
        enabled = !publication.busy,
        onShow = {
            onAsked(false)
            viewModel.showInRankings()
        },
        // Kept open: back from signing in, the person is at the same step.
        onSignIn = {
            onAsked(true)
            onSignIn()
        },
        onDismiss = {
            onAsked(false)
            viewModel.dismissRankingOffer()
        },
    )
}
