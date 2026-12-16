package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.BoardConflictDto
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupRefusal
import retrofit2.HttpException
import retrofit2.Response

internal fun refused(answer: Response<*>, refusal: BoardConflictDto?, title: String, tierCount: Int): Exception {
    val reason = when {
        // Told by the board as well as by the words: an undo can take a board past the cap.
        answer.code() == HTTP_TOO_LARGE && (refusal?.error == TOO_MANY_TIERS || tierCount > TierList.MAX_RANKED_TIERS + 1) ->
            BackupRefusal.Reason.TooManyTiers
        answer.code() == HTTP_TOO_LARGE && refusal?.error == TOO_MANY_TRASHED -> BackupRefusal.Reason.TooManyTrashed
        answer.code() == HTTP_TOO_LARGE && refusal?.error == TOO_MANY_ITEMS -> BackupRefusal.Reason.TooManyCards
        answer.code() == HTTP_TOO_LARGE -> BackupRefusal.Reason.TooLarge
        answer.code() == HTTP_CONFLICT && refusal?.code == TOO_MANY_BOARDS -> BackupRefusal.Reason.TooManyBoards
        answer.code() == HTTP_BAD_REQUEST -> BackupRefusal.Reason.NotAccepted
        else -> return HttpException(answer)
    }
    return RefusedByAccount(BackupRefusal(boardTitle = title, reason = reason), HttpException(answer))
}

private const val HTTP_BAD_REQUEST = 400
internal const val HTTP_CONFLICT = 409
private const val HTTP_TOO_LARGE = 413
private const val TOO_MANY_BOARDS = "TOO_MANY_BOARDS"

/** What `/boards` names as the limit in a 413 for a board over its tiers. */
private const val TOO_MANY_TIERS = "Too many tiers"
private const val TOO_MANY_ITEMS = "Too many items"
private const val TOO_MANY_TRASHED = "Too many items in the trash"

/** A write the account turns away for what the board is; trying again changes nothing until the board does. */
internal class RefusedByAccount(val refusal: BackupRefusal, cause: HttpException) : Exception(cause.message, cause)

private const val REFUSAL_SEPARATOR = "\n"

/** As [AppPreferences.boardRefusal] keeps it. */
internal fun BackupRefusal.encoded(): String = "${reason.name}$REFUSAL_SEPARATOR$boardTitle"

internal fun backupRefusalOf(encoded: String?): BackupRefusal? {
    val (reason, title) = encoded?.split(REFUSAL_SEPARATOR, limit = 2)?.takeIf { it.size == 2 } ?: return null
    val known = BackupRefusal.Reason.entries.firstOrNull { it.name == reason } ?: return null
    return BackupRefusal(boardTitle = title, reason = known)
}
