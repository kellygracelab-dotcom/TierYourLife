package com.artiuillab.tieryourlife.core.settings

class FakeAppPreferences(
    private var backUpBoards: Boolean = true,
    private var offerAnswered: Boolean = false,
    private var pendingReports: Int? = null,
    private var trashCount: Int = 0,
    /** Learned unless a test says otherwise: the one-time cover pass is its own tests' business. */
    private val coverIdsLearned: Boolean = true,
    /** The same for the one-time pass for the words on cards. */
    private var notesLearned: Boolean = true,
) : AppPreferences {
    private val hiddenLists = mutableMapOf<String, String>()
    private val hiddenAuthors = mutableMapOf<String, String>()

    override fun forgetThePerson() {
        hiddenLists.clear()
        hiddenAuthors.clear()
        refusals.clear()
    }

    override fun themeChoice(): ThemeChoice = ThemeChoice.SYSTEM
    override fun setThemeChoice(choice: ThemeChoice) = Unit
    var colour: ColourSetting? = null
    override fun colourSetting(): ColourSetting? = colour
    override fun setColourSetting(setting: ColourSetting) {
        colour = setting
    }
    private var languageTag: String? = null
    override fun languageTag(): String? = languageTag
    override fun setLanguageTag(tag: String?) {
        languageTag = tag
    }
    override fun lastKnownCredits(): Int? = null
    override fun setLastKnownCredits(credits: Int?) = Unit

    override fun lastKnownPendingReports(): Int? = pendingReports
    override fun setLastKnownPendingReports(reports: Int?) {
        pendingReports = reports
    }

    override fun lastKnownTrashCount(): Int = trashCount
    override fun setLastKnownTrashCount(count: Int) {
        trashCount = count
    }

    override fun hiddenListIds(): Set<String> = hiddenLists.keys
    override fun hiddenLists(): List<HiddenEntry> = hiddenLists.map { HiddenEntry(it.key, it.value) }
    override fun hideList(publishedId: String, title: String) {
        hiddenLists[publishedId] = title
    }

    override fun unhideList(publishedId: String) {
        hiddenLists -= publishedId
    }

    override fun hiddenAuthorUids(): Set<String> = hiddenAuthors.keys
    override fun hiddenAuthors(): List<HiddenEntry> = hiddenAuthors.map { HiddenEntry(it.key, it.value) }
    override fun hideAuthor(authorUid: String, name: String) {
        hiddenAuthors[authorUid] = name
    }

    override fun unhideAuthor(authorUid: String) {
        hiddenAuthors -= authorUid
    }

    private var asPictures: Boolean? = null

    override fun boardsAsPictures(): Boolean = asPictures == true

    override fun settleBoardsView(noLists: Boolean) {
        if (asPictures == null) asPictures = noLists
    }

    override fun setBoardsAsPictures(asPictures: Boolean) {
        this.asPictures = asPictures
    }

    /** Per account, as the real one; [backUpBoards] is what an account nobody has set yet reads. */
    private val backUpByAccount = mutableMapOf<String, Boolean>()

    override fun backUpBoards(account: String): Boolean = backUpByAccount[account] ?: backUpBoards

    override fun setBackUpBoards(account: String, backUp: Boolean) {
        backUpByAccount[account] = backUp
    }

    private val learnedCoverIds = mutableSetOf<String>()

    override fun coverIdsLearned(account: String): Boolean = coverIdsLearned || account in learnedCoverIds

    override fun setCoverIdsLearned(account: String) {
        learnedCoverIds += account
    }

    override fun notesLearned(account: String): Boolean = notesLearned

    override fun setNotesLearned(account: String) {
        notesLearned = true
    }

    var corner: NoteCornerSetting? = null

    override fun noteCorner(): NoteCornerSetting? = corner

    override fun setNoteCorner(setting: NoteCornerSetting) {
        corner = setting
    }

    var reviewAsked = false

    override fun reviewAsked(): Boolean = reviewAsked

    override fun markReviewAsked() {
        reviewAsked = true
    }

    var lastAskDay: Long? = null

    override fun lastAskDay(): Long? = lastAskDay

    override fun setLastAskDay(day: Long) {
        lastAskDay = day
    }

    override fun signInOfferAnswered(): Boolean = offerAnswered

    override fun markSignInOfferAnswered() {
        offerAnswered = true
    }

    override fun picturesOnWifiOnly(): Boolean = true

    override fun setPicturesOnWifiOnly(wifiOnly: Boolean) = Unit

    var usageOn = true
    override fun sendUsage(): Boolean = usageOn

    override fun setSendUsage(on: Boolean) {
        usageOn = on
    }

    override fun lastKnownStoredBytes(): Long = 0L

    override fun setLastKnownStoredBytes(bytes: Long) = Unit

    override fun lastSyncedAtMs(): Long? = null

    override fun setLastSyncedAtMs(atMs: Long?) = Unit

    private val refusals = mutableMapOf<String, String>()

    override fun boardRefusal(account: String): String? = refusals[account]

    private var erasure: String? = null

    override fun erasureUnderWay(): String? = erasure

    override fun setErasureUnderWay(mark: String?) {
        erasure = mark
    }

    private var signedInLast: String? = null

    override fun lastSignedIn(): String? = signedInLast

    override fun setLastSignedIn(account: String?) {
        signedInLast = account
    }

    private var held: Map<String, Set<String>> = emptyMap()

    override fun heldBoards(): Map<String, Set<String>> = held

    /** As a full disk would: nothing written, and said so. */
    var heldBoardsWriteFails = false

    override fun setHeldBoards(held: Map<String, Set<String>>): Boolean {
        if (heldBoardsWriteFails) return false
        this.held = held.filterValues { it.isNotEmpty() }
        return true
    }

    private var copied: Map<String, Set<String>> = emptyMap()

    var copiedWriteFails = false

    override fun heldBoardsCopied(): Map<String, Set<String>> = copied

    override fun setHeldBoardsCopied(copied: Map<String, Set<String>>): Boolean {
        if (copiedWriteFails) return false
        this.copied = copied.filterValues { it.isNotEmpty() }
        return true
    }

    override fun setBoardRefusal(account: String, refusal: String?) {
        if (refusal == null) refusals.remove(account) else refusals[account] = refusal
    }

    val starterSections = mutableMapOf<Long, String?>()

    override fun starterSection(boardId: Long): String? = starterSections[boardId]

    override fun setStarterSection(boardId: Long, section: String?) {
        starterSections[boardId] = section
    }

    override fun conflictsSeen(): Set<String> = emptySet()

    override fun markConflictSeen(listUid: String) = Unit

    private val linksHidden = mutableSetOf<String>()

    val updatesGoingOver = mutableSetOf<String>()

    val sentBases = mutableMapOf<Pair<String, String>, Long>()

    override fun sentBase(account: String, boardUid: String): Long? = sentBases[account to boardUid]

    override fun setSentBase(account: String, boardUid: String, revision: Long?) {
        if (revision == null) sentBases -= account to boardUid else sentBases[account to boardUid] = revision
    }

    override fun updateGoesOver(boardUid: String): Boolean = boardUid in updatesGoingOver

    override fun setUpdateGoesOver(boardUid: String, goesOver: Boolean) {
        if (goesOver) updatesGoingOver += boardUid else updatesGoingOver -= boardUid
    }

    override fun originalLinksHidden(): Set<String> = linksHidden.toSet()

    override fun hideOriginalLink(boardUid: String) {
        linksHidden += boardUid
    }

    private var owners = emptyMap<String, String>()
    private var publishingAccount: String? = null

    override fun publishedOwners(): Map<String, String> = owners

    override fun setPublishedOwners(owners: Map<String, String>) {
        this.owners = owners
    }

    private var awaiting = emptySet<String>()

    override fun awaitingApproval(): Set<String> = awaiting

    override fun setAwaitingApproval(ids: Set<String>) {
        awaiting = ids
    }

    private var updatesWaiting = emptySet<String>()

    override fun updatesUnderReview(): Set<String> = updatesWaiting

    override fun setUpdatesUnderReview(ids: Set<String>) {
        updatesWaiting = ids
    }

    private var refused = emptyMap<String, String>()

    override fun refusedUpdates(): Map<String, String> = refused

    override fun setRefusedUpdates(reasons: Map<String, String>) {
        refused = reasons
    }

    override fun lastPublishingAccount(): String? = publishingAccount

    override fun setLastPublishingAccount(account: String?) {
        publishingAccount = account
    }

    var accountErasedWhere: String? = null

    override fun accountErasedNotice(): String? = accountErasedWhere

    override fun setAccountErasedNotice(where: String?) {
        accountErasedWhere = where
    }

    var erasedToLeave: String? = null

    override fun erasedAccountToLeave(): String? = erasedToLeave

    override fun setErasedAccountToLeave(uid: String?) {
        erasedToLeave = uid
    }

    /** By account, as the real one. */
    val ownFaces = mutableMapOf<String, String>()

    override fun ownFace(account: String): String? = ownFaces[account]

    override fun setOwnFace(account: String, url: String?) {
        if (url == null) ownFaces.remove(account) else ownFaces[account] = url
    }

    val cardFaces = mutableMapOf<String, CardFace>()

    override fun cardFace(account: String): CardFace? = cardFaces[account]

    override fun setCardFace(account: String, cardFace: CardFace?) {
        if (cardFace == null) cardFaces.remove(account) else cardFaces[account] = cardFace
    }
}
