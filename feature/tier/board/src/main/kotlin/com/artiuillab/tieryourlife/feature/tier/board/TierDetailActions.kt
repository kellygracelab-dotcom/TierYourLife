package com.artiuillab.tieryourlife.feature.tier.board

import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardWords
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ReaderThoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.note.Thoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlacedTray
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.StarterTray
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TrayAsk
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode

/** Public because [TierDetailScreenContent] is, and this is its default. */
data class TierDetailActions(
    val onBack: () -> Unit = {},
    /** Read the board again after a read that failed. */
    val onRetryRead: () -> Unit = {},
    val signedIn: Boolean = false,
    /** The signed-in person's name, as their published lists carry it. */
    val ownName: String? = null,
    val publishing: Boolean = false,
    val publishError: PublishError? = null,
    val categoryWanted: Boolean = false,
    val publicPending: Boolean? = null,
    val onSetPublic: (Boolean) -> Unit = {},
    /** True only where the published copy is known to differ from the board. */
    val publishedIsBehind: Boolean = false,
    /** Whether Update is filled, as of the board [publishedIsBehind] speaks of; null goes by the board as it stands. */
    val updateFilled: Boolean? = null,
    /** What the last Update came to, for a moment after it. */
    val updateDone: UpdateDone? = null,
    /** The list was changed somewhere else since this board's base: a dot on Update. */
    val changedElsewhere: Boolean = false,
    /** Out, and in the feed only once approved. */
    val awaitingApproval: Boolean = false,
    /** What staff make of the author's last Update; others see the approved list meanwhile. */
    val updateReview: UpdateReview? = null,
    /** A publish on its way, waiting for a connection. */
    val waitingForConnection: Boolean = false,
    val onUpdatePublished: () -> Unit = {},
    /** The board's published list as others see it, by its id; null where there is no going there. */
    val onSeeInCommunity: ((publishedId: String) -> Unit)? = null,
    /** The Community list a copy was made from; null on a board that is nobody's copy. */
    val onOpenOriginal: (() -> Unit)? = null,
    /** The link to one's own placing of somebody's list; null where the board is not a copy of one. */
    val ownLink: OwnLinkActions? = null,
    /** A section id. */
    val onSetCategory: (String) -> Unit = {},
    val onCategoryNotChosen: () -> Unit = {},
    /** The proposal form, with the board's section to file lists under meanwhile; null where it cannot open. */
    val onProposeSection: ((String?) -> Unit)? = null,
    val onChooseCover: () -> Unit = {},
    val onAdjustCover: () -> Unit = {},
    /** Null where a card's picture cannot be adjusted, as on someone else's list. */
    val onAdjustPicture: ((itemId: Long) -> Unit)? = null,
    val onChooseTopic: () -> Unit = {},
    /** Null where cards cannot be added, as on someone else's list: no Add then. */
    val onAddClick: (() -> Unit)? = {},
    val onMoveItem: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit = { _, _, _ -> },
    /** A read-only board whose cards can still be picked and placed by taps, as they can be dragged: the first move starts the reader's own version. */
    val placesWhenReadOnly: Boolean = false,
    val onReturnAllToPool: (() -> Unit)? = null,
    /** Into the trash from List settings; null where the list is not one's own. */
    val onDeleteList: (() -> Unit)? = null,
    val onDeleteItem: (itemId: Long) -> Unit = {},
    val onRestoreItem: (itemId: Long) -> Unit = {},
    /** The Undo for a removed card has gone without being used. */
    val onForgetDeletedItem: (itemId: Long) -> Unit = {},
    val onReorderTiers: (orderedTierIds: List<Long>) -> Unit = {},
    val onDeleteTierToPool: (tierId: Long, onDeleted: () -> Unit) -> Unit = { _, _ -> },
    val onAskToRemoveReaderTier: ((Long) -> Unit)? = null,
    val removedTier: RemovedTier? = null,
    val onRemovedTierConsumed: () -> Unit = {},
    val onRestoreTier: (
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onAddTier: (label: String, caption: String?, colorLight: String, colorDark: String) -> Unit = { _, _, _, _ -> },
    val readerTierEditable: Boolean = false,
    val onEditTier: (id: Long, label: String, caption: String?, colorLight: String, colorDark: String) -> Unit =
        { _, _, _, _, _ -> },
    val onSetDisplayMode: (displayMode: TierListDisplayMode) -> Unit = {},
    val onRenameList: (title: String) -> Unit = {},
    /** The words on the cards, which only one's own board has: a card opens its page there, its details or picture elsewhere. */
    val words: CardWords? = null,
    /** Who else reads them, on one's own board. */
    val thoughts: Thoughts? = null,
    /** What the author lets others read, on a list read in the Community. */
    val readerThoughts: ReaderThoughts? = null,
    /** Only one's own board renames its cards; a reader's and the game's have no such row. */
    val onRenameItem: ((itemId: Long, title: String) -> Unit)? = null,
    val onOpenAiStudio: (listTitle: String) -> Unit = {},
    val openPoolAtStart: Boolean = false,
    val addedPoolCard: Long? = null,
    val onPoolCardShown: (Long) -> Unit = {},
    val onConsumeAddedItem: () -> Unit = {},
    val onUndoAddedItem: (itemIds: List<Long>) -> Unit = {},
    /** The tier the board opens on, once: the one the cover was showing when the phone was opened. */
    val focusTierId: Long? = null,
    /** Null where there is no Play: the button is left out of the bar then. */
    val onPlay: (() -> Unit)? = null,
    /** A game of this board is put down: the button carries a dot. */
    val playSaved: Boolean = false,
    /** The bar's publish button, by what it offers; null where the board is not one's own to send out. */
    val onPublish: ((Publishing) -> Unit)? = null,
    /** Share asked for from elsewhere, as at a game's end; [onShareShown] once its window opens. */
    val shareAsked: Boolean = false,
    val onShareShown: () -> Unit = {},
    /** A card picked up (true) or put down (false), for a screen that says something while one is in the air. */
    val onCardLifted: (Boolean) -> Unit = {},
    /**
     * Which of a screen's arrangements the board shows, for a screen with more
     * than one: each time it changes the pool opens if that side has cards in
     * it and folds if it has none. Null keeps the board's own rule.
     */
    val poolSide: Any? = null,
    /** False where a folded, empty pool has something better to say than its count of none. */
    val emptyPoolCounted: Boolean = true,
    /** A reader's pool: its head says how many cards are left to place rather than naming the pool. */
    val poolCountsCardsLeft: Boolean = false,
    /** A reader's tray with nothing left in it; null keeps the board's own words and what stands above them. */
    val placedTray: PlacedTray? = null,
    /** Popular cards in the tray of a list just started with a theme. */
    val starters: StarterTray? = null,
    /** What the tray of one's own list asks for while it holds almost nothing; null leaves it its count. */
    val trayAsk: TrayAsk? = null,
    /** The card in «Your list is live» asking for notifications; null where it is not offered. */
    val pushAsk: PushAsk? = null,
)
