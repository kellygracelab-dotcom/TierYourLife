package com.artiuillab.tieryourlife.core.settings

interface AppPreferences {

    fun themeChoice(): ThemeChoice

    fun setThemeChoice(choice: ThemeChoice)

    /** The colour chosen here or taken from the account; null until either. Kept when the person signs out. */
    fun colourSetting(): ColourSetting? = null

    fun setColourSetting(setting: ColourSetting) = Unit

    fun languageTag(): String?

    fun setLanguageTag(tag: String?)

    /** What the last person left on this phone about themselves: hidden lists and authors, sync time, counts. */
    fun forgetThePerson() = Unit

    /** Shown while a fresh balance is fetched. The server stays the authority. */
    fun lastKnownCredits(): Int?

    fun setLastKnownCredits(credits: Int?)

    /**
     * How much waited for staff last time it was counted; null for everyone the
     * server never answered for. Whether the Admin row and the badge exist is
     * the server's answer; without this the settings screen grows a row while
     * being looked at.
     */
    fun lastKnownPendingReports(): Int?

    fun setLastKnownPendingReports(reports: Int?)

    /** What the trash held last time it was counted. */
    fun lastKnownTrashCount(): Int

    fun setLastKnownTrashCount(count: Int)

    /** Bytes of pictures the account held when this phone last measured: a row that opens with a number, not a blank. */
    fun lastKnownStoredBytes(): Long

    fun setLastKnownStoredBytes(bytes: Long)

    /** Local: nobody is told. Undoable, hence the name kept beside the id. */
    fun hiddenListIds(): Set<String>

    fun hiddenLists(): List<HiddenEntry>

    fun hideList(publishedId: String, title: String)

    fun unhideList(publishedId: String)

    fun hiddenAuthorUids(): Set<String>

    fun hiddenAuthors(): List<HiddenEntry>

    fun hideAuthor(authorUid: String, name: String)

    fun unhideAuthor(authorUid: String)

    /**
     * On by default, for each account by its `recordKey`: switching it off for
     * one says nothing about the next. Off has to mean the copy is gone, or the
     * switch is a lie.
     */
    fun backUpBoards(account: String): Boolean

    fun setBackUpBoards(account: String, backUp: Boolean)

    /**
     * Whether this phone has read every board [account] keeps with a reader
     * that knows `coverPictureId` (QA A13). Until then a board goes up without
     * the field, so a cover this phone never saw stays in the account.
     */
    fun coverIdsLearned(account: String): Boolean = false

    fun setCoverIdsLearned(account: String) = Unit

    /** Whether the boards a build before cards had words took down were read again for them. */
    fun notesLearned(account: String): Boolean = false

    fun setNotesLearned(account: String) = Unit

    /** Null until the person chooses: shown. */
    fun noteCorner(): NoteCornerSetting? = null

    fun setNoteCorner(setting: NoteCornerSetting) = Unit

    /**
     * The one switch from before it was per account goes to [account], whoever
     * is signed in when this first runs; to nobody when nobody is. Once.
     */
    fun settleBackUpChoice(account: String?) = Unit

    /** Play's review card was asked for once on this phone (ReviewMoments); not the person's, so not forgotten with them. */
    fun reviewAsked(): Boolean = false

    fun markReviewAsked() = Unit

    /** The day (epoch day) Play's review card or the notifications card was last asked for (SessionAsks). */
    fun lastAskDay(): Long? = null

    fun setLastAskDay(day: Long) = Unit

    /** "Not now" means never again: a card that comes back gets swatted unread. */
    fun signInOfferAnswered(): Boolean

    fun markSignInOfferAnswered()

    /** Pictures cost data allowance, so they wait for Wi-Fi by default; boards are text and go regardless. */
    fun picturesOnWifiOnly(): Boolean

    fun setPicturesOnWifiOnly(wifiOnly: Boolean)

    /** Rows or pictures. A property of the screen, remembered all the same: somebody who chose pictures meant it. */
    fun boardsAsPictures(): Boolean

    fun setBoardsAsPictures(asPictures: Boolean)

    /**
     * The view to start with, settled once and only while nobody has chosen one: pictures for a
     * person with [noLists] yet, and the rows they know for one who has some.
     */
    fun settleBoardsView(noLists: Boolean) = Unit

    /** When a sync run last got through, or null while none ever has. */
    fun lastSyncedAtMs(): Long?

    fun setLastSyncedAtMs(atMs: Long?)

    /** The board [account] last turned away and why, as sync wrote it down; null once a run gets through. */
    fun boardRefusal(account: String): String?

    fun setBoardRefusal(account: String, refusal: String?)

    /** An account asked to be deleted with no answer yet that it was, as the boards' side wrote it down. */
    fun erasureUnderWay(): String?

    /** Written before the request leaves, so a reply lost or a phone killed meanwhile still finds it. */
    fun setErasureUnderWay(mark: String?)

    /**
     * The `recordKey` of whoever was signed in, until they sign out by choice.
     * Still there with nobody signed in, the session was ended for them.
     */
    fun lastSignedIn(): String?

    fun setLastSignedIn(account: String?)

    /**
     * Board uids by the `recordKey` of the account whose session ended without
     * a sign-out: only that account takes them back, and no other is handed them.
     */
    fun heldBoards(): Map<String, Set<String>>

    /** False when it could not be written: the boards must not be let go on a promise nobody kept. */
    fun setHeldBoards(held: Map<String, Set<String>>): Boolean

    /**
     * Held boards copied at the person's word, as uids of the originals by the
     * `recordKey` of the account they were copied into: not offered to it again.
     */
    fun heldBoardsCopied(): Map<String, Set<String>>

    /** False when it could not be written: no copy is made without it, or the next sign-in would make a second. */
    fun setHeldBoardsCopied(copied: Map<String, Set<String>>): Boolean

    /** The section a list here was started with, while popular cards may still be offered on it; null once they went for good. */
    fun starterSection(boardId: Long): String? = null

    fun setStarterSection(boardId: Long, section: String?) = Unit

    /** By uid rather than one flag: a second conflict months later is news again. */
    fun conflictsSeen(): Set<String>

    fun markConflictSeen(listUid: String)

    /**
     * The account each published id on this phone was last seen in, by id. A
     * board can carry an id another account published, and only that account
     * can say it is gone.
     */
    fun publishedOwners(): Map<String, String> = emptyMap()

    fun setPublishedOwners(owners: Map<String, String>) = Unit

    /** This account's published ids that wait for approval before the feed, as the last check of what is published said. */
    fun awaitingApproval(): Set<String> = emptySet()

    fun setAwaitingApproval(ids: Set<String>) = Unit

    /** This account's published ids whose last Update waits for staff, as the last check of what is published said. */
    fun updatesUnderReview(): Set<String> = emptySet()

    fun setUpdatesUnderReview(ids: Set<String>) = Unit

    /** Staff's reasons for refusing this account's last Update, by published id; each until that list is published again. */
    fun refusedUpdates(): Map<String, String> = emptyMap()

    fun setRefusedUpdates(reasons: Map<String, String>) = Unit

    /** The account the last check of what is published ran for: a different one now means somebody switched. */
    fun lastPublishingAccount(): String? = null

    fun setLastPublishingAccount(account: String?) = Unit

    /** Not forgotten with the person: it is what tells the person they were. */
    fun accountErasedNotice(): String? = null

    fun setAccountErasedNotice(where: String?) = Unit

    /** An account the proxy said was erased, written before the phone leaves it: a process killed halfway leaves it again. */
    fun erasedAccountToLeave(): String? = null

    fun setErasedAccountToLeave(uid: String?) = Unit

    /**
     * Whether the person folded the pool's side column (true), opened it
     * (false), or left it to the board (null). Kept on this device only: it is
     * about this screen's room, not about the boards.
     */
    fun poolColumnCollapsed(): Boolean? = null

    fun setPoolColumnCollapsed(collapsed: Boolean?) = Unit

    /** Boards, by uid, whose link to the list they were copied from was hidden; this device only, never synced. */
    fun originalLinksHidden(): Set<String> = emptySet()

    fun hideOriginalLink(boardUid: String) = Unit

    /**
     * Boards, by uid, whose Update was refused because their list was changed
     * somewhere else since their base: a dot on Update until one goes.
     */
    fun updateGoesOver(boardUid: String): Boolean = false

    fun setUpdateGoesOver(boardUid: String, goesOver: Boolean) = Unit

    /** The published list's revision this phone last gave the account with a board, so a newer one goes up by itself. */
    fun sentBase(account: String, boardUid: String): Long? = null

    fun setSentBase(account: String, boardUid: String, revision: Long?) = Unit

    /** Lines of cards the pool docked under the rows shows on a tablet held upright. */
    fun poolDockRows(): Int = DEFAULT_POOL_DOCK_ROWS

    fun setPoolDockRows(rows: Int) = Unit

    /** The pool ranked one card at a time, with a button per tier, instead of by dragging; this device only. */
    fun oneCardAtATime(): Boolean = false

    fun setOneCardAtATime(on: Boolean) = Unit

    /** The newcomer's tips already shown on this device, by name (TipMemory); not the person's, so not forgotten with them. */
    fun tipsSeen(): Set<String> = emptySet()

    fun setTipsSeen(tips: Set<String>) = Unit

    /** "No more tips". */
    fun tipsOff(): Boolean = false

    fun setTipsOff(off: Boolean) = Unit

    /** A strip with its name along the foot of every picture; this device only, on until turned off. */
    fun namesOnCards(): Boolean = true

    fun setNamesOnCards(on: Boolean) = Unit

    /** Anonymous usage counts for the Statistics screen; on until turned off, and off sends nothing. */
    fun sendUsage(): Boolean = true

    fun setSendUsage(on: Boolean) = Unit

    /**
     * The photo the account uploaded as its face, by account: one slot, kept whatever it wears now, so the
     * letter or a card can be worn and the photo put back with a tap. Here until the account can keep it.
     */
    fun ownFace(account: String): String? = null

    fun setOwnFace(account: String, url: String?) = Unit

    /** The card whose copy the account wears now, so its tile carries the check; by account. */
    fun cardFace(account: String): CardFace? = null

    fun setCardFace(account: String, cardFace: CardFace?) = Unit
}

const val DEFAULT_POOL_DOCK_ROWS = 2
