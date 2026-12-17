package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength

internal object ModerationTestTags {
    const val SCREEN = "moderation_screen"
    const val BACK = "moderation_back"
    const val MESSAGE = "moderation_message"
    const val COVERS_TOGGLE = "moderation_covers_toggle"
    const val MORE = "moderation_more"
    const val REFRESH = "moderation_refresh"
    const val TAKE_DOWN_SHEET = "moderation_take_down_sheet"
    const val TAKE_DOWN_CONFIRM = "moderation_take_down_confirm"
    const val BAN_NONE = "moderation_ban_none"
    const val BAN_FOREVER = "moderation_ban_forever"
    const val BAN_FOREVER_DIALOG = "moderation_ban_forever_dialog"
    const val BAN_FOREVER_CONFIRM = "moderation_ban_forever_confirm"

    const val PANE_LIST = "admin_pane_list"

    /** The row that opens a pane. */
    fun paneRow(pane: AdminPane): String = "admin_pane_row_${pane.name.lowercase()}"

    /** The pane itself, once open. */
    fun pane(pane: AdminPane): String = "admin_pane_${pane.name.lowercase()}"

    fun approve(listId: String): String = "admin_approve_$listId"

    fun remove(listId: String): String = "admin_remove_$listId"

    fun cover(listId: String): String = "moderation_cover_$listId"

    fun banChoice(length: BanLength): String = "moderation_ban_${length.id}"

    fun reportCard(listId: String): String = "moderation_report_$listId"

    fun takeDown(listId: String): String = "moderation_take_down_$listId"
    fun move(listId: String): String = "moderation_move_$listId"

    fun dismiss(listId: String): String = "moderation_dismiss_$listId"
}

/** Awaiting approval's second way to approve, and the server's hint, by list. */
internal object ApprovalTestTags {
    fun approveOffHome(listId: String): String = "admin_approve_off_home_$listId"

    fun hint(listId: String): String = "admin_hint_$listId"
}
