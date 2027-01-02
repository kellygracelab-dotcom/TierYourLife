package com.artiuillab.tieryourlife.core.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS_NAME = "tier_your_life_prefs"
private const val KEY_THEME_CHOICE = "theme_choice"
private const val KEY_LANGUAGE_TAG = "language_tag"
private const val KEY_COLOUR_NAME = "colour_name"
private const val KEY_COLOUR_HUE = "colour_hue"
private const val KEY_COLOUR_CHANGED_AT = "colour_changed_at"
private const val KEY_LAST_KNOWN_CREDITS = "last_known_credits"
private const val KEY_HIDDEN_LISTS = "hidden_list_ids"
private const val KEY_HIDDEN_AUTHORS = "hidden_author_uids"
private const val KEY_BACK_UP_BOARDS = "back_up_boards"
private const val KEY_BOARDS_AS_PICTURES = "boards_as_pictures"
private const val KEY_SIGN_IN_OFFER_ANSWERED = "sign_in_offer_answered"
private const val KEY_REVIEW_ASKED = "review_asked"
private const val KEY_LAST_ASK_DAY = "last_ask_day"
private const val NO_DAY = Long.MIN_VALUE
private const val KEY_PICTURES_ON_WIFI_ONLY = "pictures_on_wifi_only"
private const val KEY_COVER_IDS_LEARNED = "cover_ids_learned"
private const val KEY_NOTES_LEARNED = "notes_learned"
private const val KEY_NOTE_CORNER = "note_corner"
private const val KEY_NOTE_CORNER_CHANGED_AT = "note_corner_changed_at"
private const val KEY_LAST_SYNCED_AT = "last_synced_at"
private const val KEY_CONFLICTS_SEEN = "conflicts_seen"
private const val KEY_STARTER = "starter_section"
private const val KEY_ORIGINAL_LINKS_HIDDEN = "original_links_hidden"
private const val KEY_UPDATES_GOING_OVER = "updates_going_over"
private const val KEY_SENT_BASES = "sent_bases"
private const val BASE_SEPARATOR = "|"
private const val KEY_BOARD_REFUSAL = "board_refusal"
private const val KEY_ERASURE_UNDER_WAY = "erasure_under_way"
private const val KEY_LAST_SIGNED_IN = "last_signed_in"
private const val KEY_HELD_BOARDS = "held_boards"
private const val KEY_HELD_BOARDS_COPIED = "held_boards_copied"
private const val HELD_SEPARATOR = "\n"
private const val KEY_LAST_KNOWN_REPORTS = "last_known_reports"
private const val KEY_LAST_KNOWN_TRASH = "last_known_trash"
private const val KEY_LAST_KNOWN_STORED_BYTES = "last_known_stored_bytes"
private const val KEY_POOL_COLUMN_COLLAPSED = "poolColumnCollapsed"
private const val KEY_POOL_DOCK_ROWS = "poolDockRows"
private const val KEY_ONE_CARD_AT_A_TIME = "oneCardAtATime"
private const val KEY_TIPS_SEEN = "tips_seen"
private const val KEY_TIPS_OFF = "tips_off"
private const val KEY_OWN_FACE = "own_face"
private const val KEY_CARD_FACE = "card_face"
private const val KEY_NAMES_ON_CARDS = "namesOnCards"
private const val KEY_SEND_USAGE = "sendUsage"
private const val KEY_PUBLISHED_OWNERS = "published_owners"
private const val KEY_LAST_PUBLISHING_ACCOUNT = "last_publishing_account"
private const val KEY_AWAITING_APPROVAL = "awaiting_approval"
private const val KEY_UPDATES_UNDER_REVIEW = "updates_under_review"
private const val KEY_REFUSED_UPDATES = "refused_updates"
private const val KEY_ACCOUNT_ERASED_NOTICE = "account_erased_where"
private const val KEY_ERASED_ACCOUNT_TO_LEAVE = "erased_account_to_leave"

@Singleton
class SharedPreferencesAppPreferences @Inject constructor(
    @ApplicationContext context: Context,
) : AppPreferences {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun themeChoice(): ThemeChoice {
        val stored = prefs.getString(KEY_THEME_CHOICE, null) ?: return ThemeChoice.SYSTEM
        return runCatching { ThemeChoice.valueOf(stored) }.getOrDefault(ThemeChoice.SYSTEM)
    }

    override fun setThemeChoice(choice: ThemeChoice) {
        prefs.edit { putString(KEY_THEME_CHOICE, choice.name) }
    }

    override fun colourSetting(): ColourSetting? {
        val name = prefs.getString(KEY_COLOUR_NAME, null) ?: return null
        val hue = if (prefs.contains(KEY_COLOUR_HUE)) prefs.getInt(KEY_COLOUR_HUE, ColourChoice.LAVENDER_HUE) else null
        return ColourSetting(name, hue, prefs.getLong(KEY_COLOUR_CHANGED_AT, 0L))
    }

    override fun setColourSetting(setting: ColourSetting) {
        prefs.edit {
            putString(KEY_COLOUR_NAME, setting.name)
            if (setting.hue != null) putInt(KEY_COLOUR_HUE, setting.hue) else remove(KEY_COLOUR_HUE)
            putLong(KEY_COLOUR_CHANGED_AT, setting.changedAt)
        }
    }

    override fun languageTag(): String? = prefs.getString(KEY_LANGUAGE_TAG, null)

    override fun setLanguageTag(tag: String?) {
        prefs.edit { putString(KEY_LANGUAGE_TAG, tag) }
    }

    override fun forgetThePerson() {
        prefs.edit {
            remove(KEY_HIDDEN_LISTS)
            remove(KEY_HIDDEN_AUTHORS)
            remove(KEY_LAST_SYNCED_AT)
            remove(KEY_LAST_KNOWN_STORED_BYTES)
            remove(KEY_LAST_KNOWN_CREDITS)
            remove(KEY_LAST_KNOWN_REPORTS)
            remove(KEY_LAST_KNOWN_TRASH)
            remove(KEY_CONFLICTS_SEEN)
            prefs.all.keys.filter { it.startsWith("$KEY_BOARD_REFUSAL:") || it.startsWith("$KEY_STARTER:") }.forEach(::remove)
        }
    }

    override fun starterSection(boardId: Long): String? = prefs.getString("$KEY_STARTER:$boardId", null)

    override fun setStarterSection(boardId: Long, section: String?) {
        prefs.edit { putString("$KEY_STARTER:$boardId", section) }
    }

    override fun lastKnownCredits(): Int? =
        prefs.getInt(KEY_LAST_KNOWN_CREDITS, -1).takeIf { it >= 0 }

    override fun setLastKnownCredits(credits: Int?) {
        prefs.edit {
            if (credits == null) remove(KEY_LAST_KNOWN_CREDITS) else putInt(KEY_LAST_KNOWN_CREDITS, credits)
        }
    }

    override fun lastKnownPendingReports(): Int? =
        prefs.getInt(KEY_LAST_KNOWN_REPORTS, -1).takeIf { it >= 0 }

    override fun setLastKnownPendingReports(reports: Int?) {
        prefs.edit {
            if (reports == null) remove(KEY_LAST_KNOWN_REPORTS) else putInt(KEY_LAST_KNOWN_REPORTS, reports)
        }
    }

    override fun lastKnownTrashCount(): Int = prefs.getInt(KEY_LAST_KNOWN_TRASH, 0)

    override fun setLastKnownTrashCount(count: Int) {
        prefs.edit { putInt(KEY_LAST_KNOWN_TRASH, count) }
    }

    override fun lastKnownStoredBytes(): Long = prefs.getLong(KEY_LAST_KNOWN_STORED_BYTES, 0L)

    override fun setLastKnownStoredBytes(bytes: Long) {
        prefs.edit { putLong(KEY_LAST_KNOWN_STORED_BYTES, bytes) }
    }

    override fun poolColumnCollapsed(): Boolean? =
        if (prefs.contains(KEY_POOL_COLUMN_COLLAPSED)) prefs.getBoolean(KEY_POOL_COLUMN_COLLAPSED, false) else null

    override fun setPoolColumnCollapsed(collapsed: Boolean?) {
        prefs.edit { if (collapsed == null) remove(KEY_POOL_COLUMN_COLLAPSED) else putBoolean(KEY_POOL_COLUMN_COLLAPSED, collapsed) }
    }

    override fun publishedOwners(): Map<String, String> =
        entriesIn(KEY_PUBLISHED_OWNERS).associate { it.id to it.label }

    override fun setPublishedOwners(owners: Map<String, String>) {
        val records = owners.entries.fold(emptySet<String>()) { records, (id, account) -> HiddenRecords.with(records, id, account) }
        prefs.edit { putStringSet(KEY_PUBLISHED_OWNERS, records) }
    }

    override fun awaitingApproval(): Set<String> = prefs.getStringSet(KEY_AWAITING_APPROVAL, null).orEmpty().toSet()

    override fun setAwaitingApproval(ids: Set<String>) {
        prefs.edit { if (ids.isEmpty()) remove(KEY_AWAITING_APPROVAL) else putStringSet(KEY_AWAITING_APPROVAL, ids.toSet()) }
    }

    override fun updatesUnderReview(): Set<String> = prefs.getStringSet(KEY_UPDATES_UNDER_REVIEW, null).orEmpty().toSet()

    override fun setUpdatesUnderReview(ids: Set<String>) {
        prefs.edit { if (ids.isEmpty()) remove(KEY_UPDATES_UNDER_REVIEW) else putStringSet(KEY_UPDATES_UNDER_REVIEW, ids.toSet()) }
    }

    override fun refusedUpdates(): Map<String, String> = entriesIn(KEY_REFUSED_UPDATES).associate { it.id to it.label }

    override fun setRefusedUpdates(reasons: Map<String, String>) {
        val records = reasons.entries.fold(emptySet<String>()) { records, (id, reason) -> HiddenRecords.with(records, id, reason) }
        prefs.edit { if (records.isEmpty()) remove(KEY_REFUSED_UPDATES) else putStringSet(KEY_REFUSED_UPDATES, records) }
    }

    override fun lastPublishingAccount(): String? = prefs.getString(KEY_LAST_PUBLISHING_ACCOUNT, null)

    override fun setLastPublishingAccount(account: String?) {
        prefs.edit { putString(KEY_LAST_PUBLISHING_ACCOUNT, account) }
    }

    override fun accountErasedNotice(): String? = prefs.getString(KEY_ACCOUNT_ERASED_NOTICE, null)

    // Committed: written just before the sign-out, which may be the last thing the process does.
    override fun setAccountErasedNotice(where: String?) {
        prefs.edit(commit = true) {
            if (where == null) remove(KEY_ACCOUNT_ERASED_NOTICE) else putString(KEY_ACCOUNT_ERASED_NOTICE, where)
        }
    }

    override fun erasedAccountToLeave(): String? = prefs.getString(KEY_ERASED_ACCOUNT_TO_LEAVE, null)

    override fun setErasedAccountToLeave(uid: String?) {
        prefs.edit(commit = true) {
            if (uid == null) remove(KEY_ERASED_ACCOUNT_TO_LEAVE) else putString(KEY_ERASED_ACCOUNT_TO_LEAVE, uid)
        }
    }

    override fun poolDockRows(): Int = prefs.getInt(KEY_POOL_DOCK_ROWS, DEFAULT_POOL_DOCK_ROWS)

    override fun setPoolDockRows(rows: Int) {
        prefs.edit { putInt(KEY_POOL_DOCK_ROWS, rows) }
    }

    override fun oneCardAtATime(): Boolean = prefs.getBoolean(KEY_ONE_CARD_AT_A_TIME, false)

    override fun setOneCardAtATime(on: Boolean) {
        prefs.edit { putBoolean(KEY_ONE_CARD_AT_A_TIME, on) }
    }

    override fun tipsSeen(): Set<String> = stored(KEY_TIPS_SEEN)

    override fun setTipsSeen(tips: Set<String>) {
        prefs.edit { putStringSet(KEY_TIPS_SEEN, tips.toSet()) }
    }

    override fun ownFace(account: String): String? = prefs.getString("$KEY_OWN_FACE:$account", null)

    override fun setOwnFace(account: String, url: String?) {
        prefs.edit { if (url == null) remove("$KEY_OWN_FACE:$account") else putString("$KEY_OWN_FACE:$account", url) }
    }

    override fun cardFace(account: String): CardFace? {
        val kept = prefs.getString("$KEY_CARD_FACE:$account", null)?.split(HELD_SEPARATOR) ?: return null
        return if (kept.size == 2) CardFace(card = kept[0], face = kept[1]) else null
    }

    override fun setCardFace(account: String, cardFace: CardFace?) {
        prefs.edit {
            if (cardFace == null) {
                remove("$KEY_CARD_FACE:$account")
            } else {
                putString("$KEY_CARD_FACE:$account", cardFace.card + HELD_SEPARATOR + cardFace.face)
            }
        }
    }

    override fun tipsOff(): Boolean = prefs.getBoolean(KEY_TIPS_OFF, false)

    override fun setTipsOff(off: Boolean) {
        prefs.edit { putBoolean(KEY_TIPS_OFF, off) }
    }

    override fun namesOnCards(): Boolean = prefs.getBoolean(KEY_NAMES_ON_CARDS, true)

    override fun setNamesOnCards(on: Boolean) {
        prefs.edit { putBoolean(KEY_NAMES_ON_CARDS, on) }
    }

    override fun sendUsage(): Boolean = prefs.getBoolean(KEY_SEND_USAGE, true)

    override fun setSendUsage(on: Boolean) {
        prefs.edit { putBoolean(KEY_SEND_USAGE, on) }
    }

    override fun boardsAsPictures(): Boolean = prefs.getBoolean(KEY_BOARDS_AS_PICTURES, false)

    override fun setBoardsAsPictures(asPictures: Boolean) {
        prefs.edit { putBoolean(KEY_BOARDS_AS_PICTURES, asPictures) }
    }

    override fun settleBoardsView(noLists: Boolean) {
        if (!prefs.contains(KEY_BOARDS_AS_PICTURES)) setBoardsAsPictures(noLists)
    }

    override fun backUpBoards(account: String): Boolean = prefs.getBoolean(backUpKey(account), true)

    override fun setBackUpBoards(account: String, backUp: Boolean) {
        prefs.edit { putBoolean(backUpKey(account), backUp) }
    }

    override fun settleBackUpChoice(account: String?) {
        if (!prefs.contains(KEY_BACK_UP_BOARDS)) return
        val choice = prefs.getBoolean(KEY_BACK_UP_BOARDS, true)
        prefs.edit {
            if (account != null && !prefs.contains(backUpKey(account))) putBoolean(backUpKey(account), choice)
            remove(KEY_BACK_UP_BOARDS)
        }
    }

    private fun backUpKey(account: String) = "$KEY_BACK_UP_BOARDS:$account"

    override fun coverIdsLearned(account: String): Boolean = prefs.getBoolean("$KEY_COVER_IDS_LEARNED:$account", false)

    override fun setCoverIdsLearned(account: String) {
        prefs.edit { putBoolean("$KEY_COVER_IDS_LEARNED:$account", true) }
    }

    override fun notesLearned(account: String): Boolean = prefs.getBoolean("$KEY_NOTES_LEARNED:$account", false)

    override fun setNotesLearned(account: String) {
        prefs.edit { putBoolean("$KEY_NOTES_LEARNED:$account", true) }
    }

    override fun noteCorner(): NoteCornerSetting? =
        if (prefs.contains(KEY_NOTE_CORNER)) NoteCornerSetting(prefs.getBoolean(KEY_NOTE_CORNER, true), prefs.getLong(KEY_NOTE_CORNER_CHANGED_AT, 0L)) else null

    override fun setNoteCorner(setting: NoteCornerSetting) {
        prefs.edit {
            putBoolean(KEY_NOTE_CORNER, setting.shown)
            putLong(KEY_NOTE_CORNER_CHANGED_AT, setting.changedAt)
        }
    }

    override fun reviewAsked(): Boolean = prefs.getBoolean(KEY_REVIEW_ASKED, false)

    override fun markReviewAsked() {
        prefs.edit { putBoolean(KEY_REVIEW_ASKED, true) }
    }

    override fun lastAskDay(): Long? = prefs.getLong(KEY_LAST_ASK_DAY, NO_DAY).takeIf { it != NO_DAY }

    override fun setLastAskDay(day: Long) {
        prefs.edit { putLong(KEY_LAST_ASK_DAY, day) }
    }

    override fun signInOfferAnswered(): Boolean = prefs.getBoolean(KEY_SIGN_IN_OFFER_ANSWERED, false)

    override fun markSignInOfferAnswered() {
        prefs.edit { putBoolean(KEY_SIGN_IN_OFFER_ANSWERED, true) }
    }

    override fun picturesOnWifiOnly(): Boolean = prefs.getBoolean(KEY_PICTURES_ON_WIFI_ONLY, true)

    override fun setPicturesOnWifiOnly(wifiOnly: Boolean) {
        prefs.edit { putBoolean(KEY_PICTURES_ON_WIFI_ONLY, wifiOnly) }
    }

    override fun lastSyncedAtMs(): Long? = prefs.getLong(KEY_LAST_SYNCED_AT, 0L).takeIf { it > 0L }

    override fun setLastSyncedAtMs(atMs: Long?) {
        prefs.edit {
            if (atMs == null) remove(KEY_LAST_SYNCED_AT) else putLong(KEY_LAST_SYNCED_AT, atMs)
        }
    }

    override fun boardRefusal(account: String): String? = prefs.getString("$KEY_BOARD_REFUSAL:$account", null)

    override fun setBoardRefusal(account: String, refusal: String?) {
        prefs.edit {
            if (refusal == null) remove("$KEY_BOARD_REFUSAL:$account") else putString("$KEY_BOARD_REFUSAL:$account", refusal)
        }
    }

    override fun erasureUnderWay(): String? = prefs.getString(KEY_ERASURE_UNDER_WAY, null)

    override fun setErasureUnderWay(mark: String?) {
        // Committed, not applied: the request this guards may be the last thing the process does.
        prefs.edit(commit = true) {
            if (mark == null) remove(KEY_ERASURE_UNDER_WAY) else putString(KEY_ERASURE_UNDER_WAY, mark)
        }
    }

    override fun lastSignedIn(): String? = prefs.getString(KEY_LAST_SIGNED_IN, null)

    override fun setLastSignedIn(account: String?) {
        // Committed: a sign-out by choice clears it just before the process may end.
        prefs.edit(commit = true) {
            if (account == null) remove(KEY_LAST_SIGNED_IN) else putString(KEY_LAST_SIGNED_IN, account)
        }
    }

    override fun heldBoards(): Map<String, Set<String>> = uidsByAccount(KEY_HELD_BOARDS)

    // Committed: written just before the boards are let go, and the only thing saying whose they were.
    override fun setHeldBoards(held: Map<String, Set<String>>): Boolean = commitUidsByAccount(KEY_HELD_BOARDS, held)

    override fun heldBoardsCopied(): Map<String, Set<String>> = uidsByAccount(KEY_HELD_BOARDS_COPIED)

    // Committed: written before the copies are made.
    override fun setHeldBoardsCopied(copied: Map<String, Set<String>>): Boolean = commitUidsByAccount(KEY_HELD_BOARDS_COPIED, copied)

    private fun uidsByAccount(key: String): Map<String, Set<String>> =
        stored(key)
            .mapNotNull { entry -> entry.split(HELD_SEPARATOR, limit = 2).takeIf { it.size == 2 } }
            .groupBy({ it[0] }, { it[1] })
            .mapValues { (_, uids) -> uids.toSet() }

    // The KTX edit {} drops what commit() answers, and here the answer decides whether boards are let go or copied.
    @SuppressLint("UseKtx")
    private fun commitUidsByAccount(key: String, uids: Map<String, Set<String>>): Boolean {
        val entries = uids.flatMapTo(mutableSetOf()) { (account, ofIt) -> ofIt.map { "$account$HELD_SEPARATOR$it" } }
        val editor = prefs.edit()
        if (entries.isEmpty()) editor.remove(key) else editor.putStringSet(key, entries)
        return editor.commit()
    }

    override fun conflictsSeen(): Set<String> = stored(KEY_CONFLICTS_SEEN)

    override fun originalLinksHidden(): Set<String> = stored(KEY_ORIGINAL_LINKS_HIDDEN)

    override fun hideOriginalLink(boardUid: String) {
        prefs.edit { putStringSet(KEY_ORIGINAL_LINKS_HIDDEN, stored(KEY_ORIGINAL_LINKS_HIDDEN) + boardUid) }
    }

    override fun updateGoesOver(boardUid: String): Boolean = boardUid in stored(KEY_UPDATES_GOING_OVER)

    override fun setUpdateGoesOver(boardUid: String, goesOver: Boolean) {
        val now = stored(KEY_UPDATES_GOING_OVER)
        if ((boardUid in now) != goesOver) prefs.edit { putStringSet(KEY_UPDATES_GOING_OVER, if (goesOver) now + boardUid else now - boardUid) }
    }

    override fun sentBase(account: String, boardUid: String): Long? {
        val prefix = "$account$BASE_SEPARATOR$boardUid$BASE_SEPARATOR"
        return stored(KEY_SENT_BASES).firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix)?.toLongOrNull()
    }

    override fun setSentBase(account: String, boardUid: String, revision: Long?) {
        val prefix = "$account$BASE_SEPARATOR$boardUid$BASE_SEPARATOR"
        val now = stored(KEY_SENT_BASES)
        val next = now.filterNot { it.startsWith(prefix) }.toSet() + listOfNotNull(revision?.let { "$prefix$it" })
        if (next != now) prefs.edit { putStringSet(KEY_SENT_BASES, next) }
    }

    override fun markConflictSeen(listUid: String) {
        prefs.edit { putStringSet(KEY_CONFLICTS_SEEN, stored(KEY_CONFLICTS_SEEN) + listUid) }
    }

    override fun hiddenListIds(): Set<String> = idsIn(KEY_HIDDEN_LISTS)

    override fun hiddenLists(): List<HiddenEntry> = entriesIn(KEY_HIDDEN_LISTS)

    override fun hideList(publishedId: String, title: String) {
        hide(KEY_HIDDEN_LISTS, publishedId, title)
    }

    override fun unhideList(publishedId: String) {
        unhide(KEY_HIDDEN_LISTS, publishedId)
    }

    override fun hiddenAuthorUids(): Set<String> = idsIn(KEY_HIDDEN_AUTHORS)

    override fun hiddenAuthors(): List<HiddenEntry> = entriesIn(KEY_HIDDEN_AUTHORS)

    override fun hideAuthor(authorUid: String, name: String) {
        hide(KEY_HIDDEN_AUTHORS, authorUid, name)
    }

    override fun unhideAuthor(authorUid: String) {
        unhide(KEY_HIDDEN_AUTHORS, authorUid)
    }

    private fun stored(key: String): Set<String> = prefs.getStringSet(key, emptySet()).orEmpty()

    private fun idsIn(key: String): Set<String> = HiddenRecords.ids(stored(key))

    private fun entriesIn(key: String): List<HiddenEntry> = HiddenRecords.entries(stored(key))

    private fun hide(key: String, id: String, label: String) {
        prefs.edit { putStringSet(key, HiddenRecords.with(stored(key), id, label)) }
    }

    private fun unhide(key: String, id: String) {
        prefs.edit { putStringSet(key, HiddenRecords.without(stored(key), id)) }
    }
}
