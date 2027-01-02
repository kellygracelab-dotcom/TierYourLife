@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.ScrollAwayHeader
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.tips.LocalTipShowing
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.ReplacingSnackbar
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalCardDrawn
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileShimmer
import com.artiuillab.tieryourlife.feature.tier.board.components.POOL_CARD
import com.artiuillab.tieryourlife.feature.tier.board.components.PicturesAhead
import com.artiuillab.tieryourlife.feature.tier.board.components.cardsInShownOrder
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.FloatingDragTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TrashTarget
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardScreens
import com.artiuillab.tieryourlife.feature.tier.board.components.note.LocalNoteMarks
import com.artiuillab.tieryourlife.feature.tier.board.components.note.NoteMarks
import com.artiuillab.tieryourlife.feature.tier.board.components.note.rememberCardScreens
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPickedCard
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPictureTap
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.itemOf
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.pictureOf
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.rememberLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.rememberPickedCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberCardPicturesAhead
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberTileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberTileShimmer
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.AddedPoolCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BoardScrollSpot
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.CardPicking
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.FOLDED_TITLE_FROM
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalAddedPoolCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalBoardScrollSpot
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalCardPicking
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalHeaderShareAway
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalReturnToPool
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierPlacing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OneByOnePanel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlacedTray
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlayButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WideReaderHeader
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.poolMoves
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.rememberOneByOne
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.rememberTapPlacing
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.fixedInSettings
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberCopyListLink
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareLink
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive

/** 72 of a short window's 300 was a quarter of the board scrolling under the finger; 48 everywhere, speed rising toward the edge. */
private val TIER_LIST_AUTOSCROLL_EDGE = 48.dp
private const val TIER_LIST_AUTOSCROLL_MAX_SPEED_DP_PER_SEC = 600

private fun autoScrollSpeedPx(pointerY: Float, top: Float, bottom: Float, edgePx: Float, maxSpeedPx: Float): Float {
    val distanceFromTop = pointerY - top
    val distanceFromBottom = bottom - pointerY
    return when {
        distanceFromTop <= edgePx -> -maxSpeedPx * (1f - distanceFromTop / edgePx).coerceIn(0f, 1f)
        distanceFromBottom <= edgePx -> maxSpeedPx * (1f - distanceFromBottom / edgePx).coerceIn(0f, 1f)
        else -> 0f
    }
}

@Composable
internal fun TierScreenBody(
    list: TierList,
    savedPoolEmpty: Boolean,
    actions: TierDetailActions,
    addedItemIds: List<Long> = emptyList(),
    userMessages: Flow<UserMessage> = emptyFlow(),
    readOnly: Boolean = false,
    subtitle: String? = null,
    subtitleLink: SubtitleLink? = null,
    onReaderMoreClick: (() -> Unit)? = null,
    readerAuthor: (@Composable () -> Unit)? = null,
    belowTopBar: (@Composable () -> Unit)? = null,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)? = null,
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)? = null,
    poolNote: (@Composable (BoardBar) -> Unit)? = null,
    titleSubline: (@Composable () -> Unit)? = null,
    wideReader: WideReaderHeader? = null,
    readerActions: ReaderHeaderActions? = null,
    footer: (@Composable () -> Unit)? = null,
    indexBeside: Boolean = false,
    picturesAhead: List<String> = emptyList(),
    cardScreens: CardScreens = rememberCardScreens(),
    largePictures: LargePictures = rememberLargePictures(),
) {
    val onBack = actions.onBack
    val onAddClick = actions.onAddClick
    val onMoveItem = actions.onMoveItem
    val onDeleteItem = actions.onDeleteItem
    val onRestoreItem = actions.onRestoreItem
    val onForgetDeletedItem = actions.onForgetDeletedItem
    val onReorderTiers = actions.onReorderTiers
    val canAddCards = !readOnly || actions.readerTierEditable
    val onDeleteTierToPool = actions.onDeleteTierToPool
    val onRestoreTier = actions.onRestoreTier
    val onAddTier = actions.onAddTier
    val onEditTier = actions.onEditTier
    val onSetDisplayMode = actions.onSetDisplayMode
    val onRenameList = actions.onRenameList
    val onGenerateClick = { actions.onOpenAiStudio(list.title) }
    var listSettingsVisible by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = listSettingsVisible) { listSettingsVisible = false }
    // A publish from the bar that needs a section asks for it where it is chosen.
    LaunchedEffect(actions.categoryWanted) { if (actions.categoryWanted) listSettingsVisible = true }
    // So does a refusal put right there: the Publication row says why.
    LaunchedEffect(actions.publishError) { if (actions.publishError?.fixedInSettings() == true) listSettingsVisible = true }

    val shareLink = rememberShareLink()
    val copyLink = rememberCopyListLink()
    var sharing by rememberSaveable { mutableStateOf(false) }
    val onShare = { sharing = true }
    LaunchedEffect(actions.shareAsked) {
        if (actions.shareAsked) {
            onShare()
            actions.onShareShown()
        }
    }
    if (sharing) BoardShareWindow(list, actions, onDone = { sharing = false })
    // Right after a first publish: the moment a list is most worth sending.
    var liveSheet by rememberSaveable { mutableStateOf(false) }
    var liveAwaitingApproval by rememberSaveable { mutableStateOf(false) }

    // Heard on List settings too: Delete list, Update and Take down are tapped there, and their outcome
    // waited unseen until the board came back (QA A-Z3).
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val snackbar = remember(snackbarHostState, coroutineScope) { ReplacingSnackbar(snackbarHostState, coroutineScope) }
    val resources = LocalResources.current
    val deletedMessageTemplate = stringResource(R.string.tier_detail_item_removed)
    val undoLabel = stringResource(R.string.tier_detail_snackbar_undo)
    // What others see: the list in Community, or the Rankings of the list this one answers.
    val viewPublished = if (list.rankingOf != null) actions.onOpenOriginal else actions.onSeeInCommunity?.let { open -> list.publishedId?.let { id -> { open(id) } } }
    BoardMessages(list, actions, userMessages, snackbar) { awaiting ->
        liveAwaitingApproval = awaiting
        liveSheet = true
    }
    if (listSettingsVisible) {
        BoardListSettings(list, actions, onShare, snackbarHostState) { listSettingsVisible = false }
        return
    }

    val rankedTiers = list.tiers.filterNot { it.isPool }
    val pool = list.tiers.firstOrNull { it.isPool }
    val added = actions.addedPoolCard?.let { id ->
        val index = pool?.items?.indexOfFirst { it.id == id } ?: -1
        if (index >= 0) AddedPoolCard(id, index, actions.onPoolCardShown) else null
    }
    val layoutDirection = LocalLayoutDirection.current
    val dragController = remember { TierDragController() }
    val chooser = cardScreens.details
    val viewing = cardScreens.picture
    val openPage: ((Long) -> Unit)? = actions.words?.let { words -> { id -> list.itemOf(id)?.let { cardScreens.openPage(it, words) } } }
    val readCards = actions.readerThoughts?.cards
    val renamingItem = rememberSaveable { mutableStateOf<Long?>(null) }
    val onCardLifted by rememberUpdatedState(actions.onCardLifted)
    LaunchedEffect(dragController) {
        snapshotFlow { dragController.draggedPayload != null }.collect { lifted -> onCardLifted(lifted) }
    }
    val editingTier = rememberSaveable { mutableStateOf<Long?>(null) }
    var editingTierId by editingTier

    // Built when the board changes, not as the finger moves (Codex AD29).
    val validTierIds = remember(list.tiers) { list.tiers.map { it.id } }
    val validItemIds = remember(list.tiers) { list.tiers.flatMap { it.items }.map { it.id } }
    val rightToLeft = layoutDirection == LayoutDirection.Rtl
    SideEffect {
        dragController.setValidTargets(tierIds = validTierIds, itemIds = validItemIds, rightToLeft = rightToLeft)
    }

    val onConsumeAddedItem = actions.onConsumeAddedItem
    val onUndoAddedItem = actions.onUndoAddedItem

    LaunchedEffect(addedItemIds) {
        val itemIds = addedItemIds
        if (itemIds.isEmpty()) return@LaunchedEffect
        onConsumeAddedItem()
        val message = resources.getQuantityString(R.plurals.tier_detail_items_added_to_pool, itemIds.size, itemIds.size)
        snackbar.show(message, undoLabel) { if (it == SnackbarResult.ActionPerformed) onUndoAddedItem(itemIds) }
    }

    val deleteAndAnnounce: (Long) -> Unit = { itemId ->
        val title = list.tiers.flatMap { it.items }.firstOrNull { it.id == itemId }?.title.orEmpty()
        onDeleteItem(itemId)
        snackbar.show(String.format(deletedMessageTemplate, title), undoLabel) { result ->
            if (result == SnackbarResult.ActionPerformed) onRestoreItem(itemId) else onForgetDeletedItem(itemId)
        }
    }

    val tierDeletedMessageTemplate = stringResource(R.string.tier_detail_tier_removed)

    LaunchedEffect(actions.removedTier) {
        val removed = actions.removedTier ?: return@LaunchedEffect
        snackbar.show(String.format(tierDeletedMessageTemplate, removed.label), undoLabel) { result ->
            if (result == SnackbarResult.ActionPerformed) {
                onRestoreTier(removed.label, removed.caption, removed.colorLight, removed.colorDark, removed.position, removed.itemIds)
            }
            actions.onRemovedTierConsumed()
        }
    }

    val deleteTierAndAnnounce: (Long) -> Unit = { tierId ->
        val tier = rankedTiers.firstOrNull { it.id == tierId }
        val poolId = pool?.id
        if (onReaderMoreClick != null) {
            actions.onAskToRemoveReaderTier?.invoke(tierId)
        } else if (tier != null && poolId != null) {
            val position = rankedTiers.indexOfFirst { it.id == tierId }
            val itemIds = tier.items.map { it.id }
            onDeleteTierToPool(tierId) {
                snackbar.show(String.format(tierDeletedMessageTemplate, tier.label), undoLabel) { result ->
                    if (result == SnackbarResult.ActionPerformed) onRestoreTier(tier.label, tier.caption, tier.colorLight, tier.colorDark, position, itemIds)
                }
            }
        }
    }

    val density = LocalDensity.current

    val tierListState = rememberLazyListState()
    ScrollToTierOnce(tierListState, rankedTiers, actions.focusTierId)
    LaunchedEffect(dragController.settlingTierId) { if (dragController.isSettlingTier) dragController.finishSettling() }
    val tierListBounds = remember { mutableStateOf(Rect.Zero) }

    val autoscrollEdgePx = with(density) { TIER_LIST_AUTOSCROLL_EDGE.toPx() }
    val autoscrollMaxSpeedPx = with(density) { TIER_LIST_AUTOSCROLL_MAX_SPEED_DP_PER_SEC.dp.toPx() }

    fun autoscrollSpeedNow(): Float {
        val pointer = dragController.pointerPositionInRoot
        val bounds = tierListBounds.value
        if (!bounds.contains(pointer)) return 0f
        val raw = autoScrollSpeedPx(
            pointerY = pointer.y,
            top = bounds.top,
            bottom = bounds.bottom,
            edgePx = autoscrollEdgePx,
            maxSpeedPx = autoscrollMaxSpeedPx,
        )
        return when {
            raw < 0f && !tierListState.canScrollBackward -> 0f
            raw > 0f && !tierListState.canScrollForward -> 0f
            else -> raw
        }
    }

    // Only crossing into or out of an edge recomposes the board; the finger's exact place is read frame by frame below.
    val isNearAutoscrollEdge by remember(tierListState, autoscrollEdgePx, autoscrollMaxSpeedPx) {
        derivedStateOf { dragController.isDragging && !dragController.isDraggingTier && autoscrollSpeedNow() != 0f }
    }

    LaunchedEffect(isNearAutoscrollEdge) {
        if (!isNearAutoscrollEdge) return@LaunchedEffect
        var lastFrameNanos = -1L
        while (isActive) {
            val delta = withFrameNanos { frameNanos ->
                val dtSeconds = if (lastFrameNanos < 0L) 0f else (frameNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameNanos
                autoscrollSpeedNow() * dtSeconds
            }
            if (delta != 0f) {
                tierListState.scrollBy(delta)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Height decides what stays pinned, width where the pool goes. A cover
        // shows the board and nothing to work it with. A short window keeps one
        // bar, which leaves with the rows, and lowers the rows; a wide window
        // held sideways gives the pool width instead of the rows' height.
        val glanceable = currentWindowShape.isGlanceable
        val short = WindowShape.isShort(maxHeight)
        val poolBeside = !glanceable && (short || (maxWidth >= WindowShape.WideFrom && maxWidth > maxHeight))
        // A tablet held upright: the pool docks under the rows, the bar grows and takes the author line in.
        val docked = !glanceable && !short && !poolBeside && maxWidth >= WindowShape.MediumFrom
        val readerSubline = titleSubline?.takeIf { docked }
        val wideHeader = wideReader?.takeIf { readerActions != null && (docked || (poolBeside && !short)) }
        val barMode = when {
            short -> BoardBar.Compact
            poolBeside -> BoardBar.Beside
            docked -> BoardBar.Docked
            else -> null
        }
        val rowDensity = TierRowDensity.of(short, poolBeside, maxWidth, indexBeside)
        // A list with nothing ranked yet opens on its pool, whose cards come first.
        val firstCards = if (list.tiers.all { it.isPool || it.items.isEmpty() }) POOL_CARD else DpSize(rowDensity.tileWidth, rowDensity.tileHeight)
        PicturesAhead(picturesAhead, firstCards)
        val rowTile = DpSize(rowDensity.tileWidth, rowDensity.tileHeight)
        // Moving a card keeps the same pictures: only a picture added, gone or changed asks again.
        val pictures = list.tiers.flatMapTo(HashSet()) { tier -> tier.items.mapNotNull { it.imageUrl } }
        val cardsAhead = remember(list.id, rowTile, pictures) { cardsInShownOrder(list, rowTile, POOL_CARD) }
        val cardDrawn = rememberCardPicturesAhead(list.id, cardsAhead)
        val tileReveal = rememberTileReveal(list.id)
        val anyWaiting by remember(tileReveal) { derivedStateOf { tileReveal.waiting > 0 } }
        val tileShimmer = rememberTileShimmer(running = anyWaiting)
        val layoutMemory = LocalBoardLayoutMemory.current
        val oneByOne = rememberOneByOne(onMoveItem)
        val oneByOneOffered = pool != null && !readOnly && !glanceable && list.displayMode != TierListDisplayMode.FLAT_RANKED
        val oneByOneOn = oneByOneOffered && layoutMemory.oneCardAtATime
        // Off one at a time, a card is still picked by a tap and placed by a tap on a tier ("Start here").
        val moveOnBoard = poolMoves(list, pool?.id, snackbar, onMoveItem)
        val tapPlacing = rememberTapPlacing(moveOnBoard)
        val arrangeable = !readOnly || actions.placesWhenReadOnly
        val tapOffered = !oneByOneOn && arrangeable && !glanceable && list.displayMode != TierListDisplayMode.FLAT_RANKED
        // The card "Start here" rings is picked for as long as the tip stands, so the tier it asks for takes it.
        val tipPicked = if (LocalTipShowing.current == Tip.Place) pool?.items?.firstOrNull()?.id else null
        val tapPicked = if (tapOffered) tapPlacing.picked(list) ?: tipPicked else null
        val picking = remember(oneByOneOn, oneByOne.selectedId, tapOffered, tapPicked) {
            when {
                oneByOneOn -> CardPicking(oneByOne.selectedId, oneByOne::pick)
                tapOffered -> CardPicking(tapPicked, tapPlacing::pick)
                else -> null
            }
        }
        // Nothing to place here, on someone's own order or a cover: a tap opens the picture.
        val pictureTap: ((Long) -> Unit)? = if (arrangeable && !glanceable) {
            null
        } else {
            { if (readCards != null && it in readCards) cardScreens.page.value = it else viewing.value = it }
        }
        val onRead: ((Long) -> Unit)? = openPage ?: readCards?.let { cards -> { id -> if (id in cards) cardScreens.page.value = id else viewing.value = id } }
        val picked = if (tapOffered) tapPlacing.picked(list) else null
        val pickedCard = rememberPickedCard(list, picked, hasPage = openPage != null || readCards?.contains(picked) == true) {
            onRead?.invoke(it) ?: run { viewing.value = it }
        }
        // Back lets the picked card go before it leaves the board.
        BackHandler(enabled = tapOffered && tapPlacing.picked(list) != null) { tapPlacing.letGo() }
        val placing: ((Long) -> Unit)? = if (tapPicked != null) {
            { tierId -> tapPlacing.place(list, tierId, tipPicked) }
        } else {
            null
        }
        val oneByOnePanel: (@Composable (Boolean) -> Unit)? = if (oneByOneOffered) {
            { beside ->
                OneByOnePanel(
                    list,
                    oneByOne,
                    onExit = { layoutMemory.oneCardAtATime = false },
                    beside = beside,
                    // The phone's tray: neither docked under the rows nor in the column beside them.
                    strip = beside && !docked && !poolBeside,
                    column = !beside && poolBeside && short,
                )
            }
        } else {
            null
        }

        // A board on a phone held upright, one's own or a reader's: the bar in two storeys, the lower folding as the rows scroll.
        val ownTwoStorey = barMode == null && !glanceable && (onReaderMoreClick != null || !readOnly)
        val readerBar = ownTwoStorey && onReaderMoreClick != null
        val headerState = androidx.compose.material3.rememberTopAppBarState()
        val ownBarScroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(state = headerState, canScroll = {
            !dragController.isDragging && (!readerBar || tierListState.canScrollForward || tierListState.canScrollBackward || headerState.heightOffset < 0f)
        })
        val tierRoom = if (readerBar && density.fontScale > 1f && rankedTiers.isNotEmpty()) rowDensity.tileHeight + 8.dp else 0.dp
        val scrollReaderBar = if (readerBar) Modifier.nestedScroll(ownBarScroll.nestedScrollConnection) else Modifier
        val playButton = actions.onPlay?.takeUnless { glanceable }?.let { onPlay ->
            PlayButton(cards = list.tiers.sumOf { it.items.size }, saved = actions.playSaved, onClick = onPlay)
        }
        val share = if (actions.onPublish == null || glanceable || readOnly) null else sharePlaces(list, actions, inTray = !docked && !poolBeside, onShare)
        val layout = BoardLayout(glanceable, short, poolBeside, docked, barMode, rowDensity, tierRoom, indexBeside)
        val bar: @Composable () -> Unit = {
            BoardTopBar(
                ownTwoStorey, list, actions, layout, maxWidth, maxHeight, ownBarScroll.state, onMore = { listSettingsVisible = true },
                readOnly, subtitle, subtitleLink, onReaderMoreClick, readerAuthor, readerActions, readerSubline, wideHeader, barExtras, playButton, share,
            )
        }
        val board: @Composable (Modifier) -> Unit = { boardModifier ->
            BoardRowsAndPool(
                boardModifier, list, if (share?.tray == null) actions else actions.copy(placedTray = PlacedTray(onShare = share.tray, shareWorded = true)),
                layout,
                BoardCalls(
                    moveOnBoard, deleteAndAnnounce, deleteTierAndAnnounce,
                    onPick = { itemId ->
                        // The details show the picture and open it: it is on its way before they are drawn.
                        val picture = list.pictureOf(itemId)?.also(largePictures::ask)
                        when {
                            pictureTap != null && picture != null -> pictureTap(itemId)
                            readCards != null && itemId in readCards -> cardScreens.page.value = itemId
                            openPage != null && !glanceable -> openPage(itemId)
                            else -> chooser.value = itemId
                        }
                    },
                    onEditTier = { tierId -> if (onReaderMoreClick == null || actions.readerTierEditable) editingTierId = tierId },
                    onGenerateClick = onGenerateClick,
                ),
                tierListState, dragController, tierListBounds, autoscrollEdgePx, scrollReaderBar, readOnly, savedPoolEmpty,
                footer, poolAccessories, poolNote, oneByOnePanel,
            )
        }

        val headerFolded by remember(headerState) { derivedStateOf { headerState.collapsedFraction > FOLDED_TITLE_FROM } }
        val scrollSpot = remember { mutableStateOf<BoardScrollSpot?>(null) }
        val noteMarks = when {
            openPage != null -> NoteMarks(folded = layoutMemory.cornerOnCards)
            // On another's list the corner is always there: the switch is about one's own.
            readCards != null -> NoteMarks(folded = true, cards = readCards)
            else -> null
        }
        CompositionLocalProvider(
            LocalTierRowDensity provides rowDensity,
            LocalCardDrawn provides cardDrawn,
            // Here rather than in one screen: a community list's board needs it as much as the person's own (QA 19.12, P1).
            LocalNetworkReturns provides rememberNetworkReturns(),
            // A short window's bar slides away as the rows scroll, so there the grip keeps its own label.
            LocalBoardScrollSpot provides scrollSpot.takeUnless { short },
            LocalHeaderShareAway provides (share?.tray != null || readerBar && headerFolded),
            LocalTileReveal provides tileReveal,
            LocalTileShimmer provides tileShimmer,
            LocalAddedPoolCard provides added,
            LocalCardPicking provides picking,
            LocalTierPlacing provides placing,
            LocalPictureTap provides pictureTap,
            LocalLargePictures provides largePictures,
            LocalPickedCard provides pickedCard,
            LocalNoteMarks provides noteMarks,
            LocalReturnToPool provides if (tapPicked != null && pool != null && pool.items.none { it.id == tapPicked }) {
                { tapPlacing.place(list, pool.id) }
            } else {
                null
            },
        ) {
            if (short) {
                // The inset stays with the screen; the bar slides under it and back.
                ScrollAwayHeader(header = bar, modifier = Modifier.fillMaxSize().statusBarRoom()) {
                    board(Modifier.fillMaxSize())
                }
            } else {
                Column(Modifier.fillMaxSize().then(if (ownTwoStorey && !readerBar) Modifier.nestedScroll(ownBarScroll.nestedScrollConnection) else Modifier)) {
                    bar()
                    // Under the bar, never over it: the bar carries the status-bar
                    // inset, so anything placed above it sits beneath the clock.
                    // A tablet's taller bar has already said it.
                    if (wideHeader != null) {
                        wideHeader.below?.invoke()
                    } else if (readerSubline == null) {
                        if (!ownTwoStorey) readerAuthor?.invoke()
                        belowTopBar?.invoke()
                    }
                    board(Modifier.weight(1f))
                }
            }
        }

        // A pool beside the rows or docked under them carries the trash in its
        // head while a card is lifted; only the phone's strip needs it floating.
        val trashInPool = pool != null && (poolBeside || docked) && list.displayMode != TierListDisplayMode.FLAT_RANKED
        if (dragController.isDragging || dragController.returning != null) {
            if (!readOnly && !trashInPool && dragController.isDragging) {
                // The trash sits at the edge of the board a finger is dragging
                // over, not at the edge of the window it is floating in.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .atMost(ContentWidth.Board),
                ) {
                    TrashTarget(
                        dragController = dragController,
                        poolTierId = pool?.id,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            CompositionLocalProvider(LocalNoteMarks provides noteMarks) { FloatingDragTile(dragController) }
        }

        val poolTop = pool?.id?.takeUnless { poolBeside }?.let { dragController.tierBounds(it)?.top }

        RowChangeTick(dragController)
        val bottomGap = if (poolTop != null) {
            (maxHeight - with(density) { poolTop.toDp() }) + 16.dp
        } else {
            16.dp
        }

        DeletedItemSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (poolTop == null) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = 16.dp, end = 16.dp, bottom = bottomGap),
        )
    }

    if (liveSheet) {
        BoardLiveSheet(list, actions, liveAwaitingApproval, onShare, shareLink, copyLink, viewPublished) { liveSheet = false }
    }
    CompositionLocalProvider(LocalLargePictures provides largePictures) {
        BoardItemSheets(list, actions, readOnly, readerBoard = onReaderMoreClick != null, chooser, renamingItem, editingTier, viewing, deleteAndAnnounce, deleteTierAndAnnounce)
    }
}
