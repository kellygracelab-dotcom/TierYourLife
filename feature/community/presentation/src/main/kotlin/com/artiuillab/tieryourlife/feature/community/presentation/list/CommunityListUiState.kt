package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.ListSource
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMark
import com.artiuillab.tieryourlife.feature.tier.board.share.SavedDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.withoutNotes

/** Whose arrangement is on screen. */
enum class Showing { Theirs, Mine }

/** Which way the page's game button turns: back to the board before the game, or forward to its result. */
enum class GameStep { Undo, Redo }

/** What their own list's page offers when the board behind it is not on this phone. */
enum class OwnBoardAction { Restore, GetBack }

sealed interface CommunityListUiState {
    data object Loading : CommunityListUiState

    data class Success(
        /** The board as its author left it. */
        val list: TierList,
        /** The same cards, for the reader to rank themselves. */
        val mine: TierList = list,
        val showing: Showing = Showing.Theirs,
        /**
         * False on a snapshot published before the author's arrangement was
         * recorded, and on a list whose author placed nothing: a template.
         * Then there is nothing to switch to, and offering the choice would
         * be offering an empty half.
         */
        val knowsTheirs: Boolean = true,
        val authorName: String,
        val authorUid: String = "",
        val authorPhotoUrl: String? = null,
        /** Featured, Staff pick, or New when opened from New's row: the one chip under the title. */
        val mark: ListMark? = null,
        /** A list that stands without an author: no byline, no profile, nothing to follow. */
        val editorial: Boolean = false,
        /** True once the reader has edited their private draft; showing it publicly is a separate action. */
        val arranged: Boolean = false,
        val unsaved: Boolean = false,
        /** Unsaved work found here from an earlier visit, and nothing changed since: the strip says so and offers to start over. */
        val pickedUp: Boolean = false,
        /** Whose version Mine is, by the account; null for a guest. A game of the list is kept for them alone. */
        val reader: String? = null,
        /** Null until the server answers whether this author is followed. */
        val follow: FollowState? = null,
        val saving: Boolean = false,
        /** The reader's own copy once there is one: the bar then offers to open it instead of saving again. */
        val savedId: Long? = null,
        /** How many readers have placed these cards their own way. */
        val rankingCount: Int = 0,
        /** The list this one was changed from, when the author took it from somebody. */
        val basedOn: BasedOn? = null,
        /** Where a house list's ranking came from; nobody else's list says. */
        val source: ListSource? = null,
        /** The section it is filed under, said beside the author where the bar has room. */
        val section: String? = null,
        /** Readers' placings, once asked for; this reader's own first. */
        val rankings: List<Ranking> = emptyList(),
        val rankingsLoading: Boolean = false,
        /** The last read of the rankings failed (Codex BU05): the sheet says so and offers to read again. */
        val rankingsReadFailed: Boolean = false,
        val moreRankings: Boolean = false,
        /** Whose placing the left half of the switch shows; null for the author's own. */
        val chosenRanking: Ranking? = null,
        /** The board as [chosenRanking] placed it, or [list] while none is chosen. */
        val theirs: TierList = list,
        /**
         * This person's own list, named or anonymous: shown as others see it,
         * with nothing to save, hide, report or follow.
         */
        val own: Boolean = false,
        /** On their own list, the board on this phone it was published from, if there is one. */
        val ownBoardId: Long? = null,
        /** The same board, waiting in the trash. */
        val trashedBoardId: Long? = null,
        /** True once this phone has been asked for the board, so "not here" is an answer rather than a guess. */
        val ownBoardLookedUp: Boolean = false,
        /** Restoring, rebuilding, republishing or taking it down: one at a time. */
        val ownBusy: Boolean = false,
        /** Out without the author's name. */
        val anonymous: Boolean = false,
        /** Their own list, asked for from its board: changed and taken down there, so not here. */
        val fromBoard: Boolean = false,
        val listId: String = "",
        /** When its author last published it: a game of it is kept for this version alone. */
        val version: Long = 0,
        /** Signed in with an account: only then can their ranking be shown to others. */
        val signedIn: Boolean = false,
        /** Their ranking on its way to the server. */
        val sendingRanking: Boolean = false,
        /**
         * Drawn from what the tapped card knew, before the server answered:
         * blank cards where the real ones will stand, nothing to move or save yet.
         */
        val arriving: Boolean = false,
        /** A house list's texts in the readers' languages; the boards above stay as written. */
        val translations: ListTranslations = ListTranslations(),
        /** The language its author wrote it in, when known. */
        val language: String? = null,
        /** A house list's cover and who made it, when the editor said so: the menu offers it. */
        val cover: CoverCredit? = null,
        /** A game's result on Mine, there to turn over until the next change. */
        val gameStep: GameStep? = null,
        /** The reader's own ranking is in this list's Rankings: the menu updates or removes it rather than showing it. */
        val rankingShown: Boolean = false,
        /** Mine as it stood when it was last shown in Rankings, or before its first change since; null until known. */
        val rankingAt: TierList? = null,
        /** How many times the reader changed Mine on this page, an Undo included. */
        val changes: Int = 0,
        /** Which draft of theirs Mine is while unsaved; empty until one is begun, and for one from another device. */
        val draftId: String = "",
        /** The draft that last became the saved copy on this page. */
        val savedDraft: SavedDraft? = null,
        /** What the author lets everybody read about the cards. */
        val thoughts: AuthorsThoughts? = null,
    ) : CommunityListUiState {
        /** What the board area is drawing right now. */
        val shown: TierList get() = if (showing == Showing.Theirs) theirs else mine

        /**
         * Nothing to add to or edit: their own list is changed on their board,
         * and Theirs is the author's. A move on Theirs still comes through, and
         * starts the reader's own version.
         */
        val readOnly: Boolean get() = own || showing == Showing.Theirs

        /** Over the author's own arrangement alone: not over the reader's, nor over another reader's. */
        val thoughtsShown: AuthorsThoughts? get() = thoughts?.takeIf { showing == Showing.Theirs && chosenRanking == null }
        val namedAuthor: String? get() = authorName.takeUnless { editorial || anonymous || authorUid.isBlank() || it.isBlank() }

        /** Their own list with no board here: the way to get it back. A board that is here opens instead of this page. */
        val ownBoardAction: OwnBoardAction? get() = when {
            !own || ownBoardId != null -> null
            trashedBoardId != null -> OwnBoardAction.Restore
            ownBoardLookedUp -> OwnBoardAction.GetBack
            else -> null
        }

        /** Whose placing the left half shows, by name; null when it has none to give. */
        val theirsName: String? get() = (chosenRanking?.authorName ?: authorName.takeUnless { editorial })?.takeUnless { it.isBlank() }

        /** Two halves to choose from: the author's placing, or a reader's chosen into its place, and the reader's own. */
        val twoHalves: Boolean get() = !own && (knowsTheirs || chosenRanking != null)

        /** Mine is a placing that is no copy yet, begun here or on another device. */
        val hasDraft: Boolean get() = unsaved || (arranged && savedId == null)

        /**
         * Their placing looked at over a version of the reader's own: only to
         * look at, with the way back to theirs beside it.
         */
        val peeking: Boolean get() = twoHalves && unsaved && showing == Showing.Theirs

        /** Something in Mine's tiers to send back to the pool. */
        val minePlaced: Boolean get() = mine.tiers.any { !it.isPool && it.items.isNotEmpty() }

        /** Somebody else's list, arranged the reader's way, by hand or by a game. */
        val needsPrivateSave: Boolean get() = !saving && (savedId == null || unsaved)

        val canShowRanking: Boolean get() = !own && arranged

        /** Shown, and changed since (Designer, reader brief 09.12): only then is there something to update in Rankings. */
        val rankingBehind: Boolean get() = rankingShown && (rankingAt?.let { it.tiers.withoutNotes() != mine.tiers.withoutNotes() } ?: unsaved)

        /**
         * Save my list, and the sentence that it is not saved, wait for the first
         * card the reader places: on an untouched board they promised work not done.
         */
        val nothingToSaveYet: Boolean
            get() = !own && savedId == null && !unsaved && !savesTheAuthors && !minePlaced
    }

    /** A failure that may pass: trying again can work. */
    data object Error : CommunityListUiState

    /** The list is no longer there: trying again leads to the same place, so the way out is back. */
    data object Gone : CommunityListUiState
}

data class CoverCredit(val imageUrl: String, val attribution: PictureAttribution)

/**
 * Save author's list only on the author's own placing before the reader has a
 * version; Save my list on Mine, on a reader's placing and on a single half.
 */
internal val CommunityListUiState.Success.savesTheAuthors: Boolean
    get() = twoHalves && showing == Showing.Theirs && chosenRanking == null && !arranged
