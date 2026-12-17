package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.annotation.StringRes
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin
import com.artiuillab.tieryourlife.feature.community.presentation.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * What an admin action came to, said once; [undo] puts it back within the snackbar's five seconds.
 * [date], when given, is the text's second argument, written as a date.
 */
data class AdminNews(@StringRes val text: Int, val arg: String? = null, val undo: (() -> Unit)? = null, val date: Long? = null)

/** The list a menu was opened on, with the marks it showed. */
data class MarkTarget(val id: String, val title: String, val marks: ListMarks)

/** A week, the brief's default for Pin to top. */
internal const val PIN_DAYS = 7
internal const val DAY_MILLIS = 24L * 60 * 60 * 1000

/**
 * The list menu's actions, the same on every tab (BRIEF v2, section 5): each
 * mark at once on the server, then [changed] reads the tab again; a mark
 * comes with Undo, which sends its opposite.
 */
internal class AdminMarking(
    private val admin: CommunityAdmin,
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val changed: () -> Unit,
) {
    private val said = Channel<AdminNews>(Channel.BUFFERED)
    val news: Flow<AdminNews> = said.receiveAsFlow()

    fun mark(target: MarkTarget, change: MarksChange) {
        scope.launch {
            val result = admin.setMarks(target.id, change)
            changed()
            result.fold(
                onSuccess = { said.send(AdminNews(saidFor(change), target.title, undo = { undo(target, change) })) },
                onFailure = { said.send(AdminNews(refusalOf(it))) },
            )
        }
    }

    private fun undo(target: MarkTarget, change: MarksChange) {
        scope.launch {
            // Off the home page first, so a Staff pick it took away can come back.
            undoSteps(target.marks, change).forEach { step -> admin.setMarks(target.id, step) }
            changed()
        }
    }

    /** Pin to top: Featured for a week, after the lists already there. */
    fun pin(target: MarkTarget) {
        scope.launch {
            val nowMillis = now()
            val result = runSuspendCatching {
                val choice = admin.featured().getOrThrow()
                val until = nowMillis + PIN_DAYS * DAY_MILLIS
                admin.saveFeatured(pinnedChoice(choice, target.id, until, nowMillis).getOrThrow()).getOrThrow()
                until
            }
            changed()
            result.fold(
                onSuccess = { said.send(AdminNews(R.string.admin_news_pinned, target.title)) },
                onFailure = { said.send(AdminNews(pinFailure(it))) },
            )
        }
    }

    fun tell(news: AdminNews) {
        scope.launch { said.send(news) }
    }
}

/** The choice with [id] added at the end; refused when it is there already or the three places are taken. */
internal fun pinnedChoice(current: FeaturedLists, id: String, until: Long, nowMillis: Long): Result<List<Pair<String, Long?>>> {
    val kept = keptChoice(current, nowMillis)
    return when {
        kept.any { it.first == id } -> Result.failure(AlreadyPinned())
        kept.size >= current.max -> Result.failure(FeaturedRefused(FeaturedRefusal.Full))
        else -> Result.success(kept + (id to until))
    }
}

/** The entries still in force, as a save sends them: one whose time ended is gone from the feed for good. */
internal fun keptChoice(current: FeaturedLists, nowMillis: Long): List<Pair<String, Long?>> =
    current.entries
        .filter { it.inForce(nowMillis) }
        .map { it.id to it.untilMillis }

/** On top now: chosen, and its time not over. */
internal fun FeaturedEntry.inForce(nowMillis: Long): Boolean = active && untilMillis.let { it == null || it > nowMillis }

internal class AlreadyPinned : Exception("Already on top")

/** The calls that put the marks back as they were before [change], in an order the server takes. */
internal fun undoSteps(before: ListMarks, change: MarksChange): List<MarksChange> {
    val home = change.offHome?.let { before.offHome }
    val new = change.offNew?.let { before.offNew }
    // Keeping it off the home page took its Staff pick away.
    val pickLost = change.offHome == true && before.staffPick
    val pick = if (change.staffPick != null || pickLost) before.staffPick else null
    val first = MarksChange(offNew = new, offHome = home)
    return listOfNotNull(
        first.takeIf { new != null || home != null },
        pick?.let { MarksChange(staffPick = it) },
    )
}

/** The snackbar's words for a mark just set. */
@StringRes
internal fun saidFor(change: MarksChange): Int = when {
    change.offHome == true -> R.string.admin_news_off_home
    change.offHome == false -> R.string.admin_news_on_home
    change.offNew == true -> R.string.admin_news_off_new
    change.offNew == false -> R.string.admin_news_on_new
    change.staffPick == true -> R.string.admin_news_staff_pick
    else -> R.string.admin_news_no_staff_pick
}

@StringRes
internal fun refusalOf(failure: Throwable): Int = when ((failure as? MarksRefused)?.code) {
    "HOUSE_LIST" -> R.string.admin_refused_house_pick
    "OFF_HOME" -> R.string.admin_refused_off_home_pick
    else -> R.string.admin_action_failed
}

@StringRes
internal fun pinFailure(failure: Throwable): Int = when (failure) {
    is AlreadyPinned -> R.string.admin_featured_already
    is FeaturedRefused -> featuredText(failure.why)
    else -> R.string.admin_action_failed
}

@StringRes
internal fun featuredText(why: FeaturedRefusal): Int = when (why) {
    FeaturedRefusal.Full -> R.string.admin_featured_full
    FeaturedRefusal.NotShown -> R.string.admin_featured_not_shown
    FeaturedRefusal.OffHome -> R.string.admin_featured_off_home
    FeaturedRefusal.OwnerOnly -> R.string.admin_featured_owner_only
    FeaturedRefusal.Failed -> R.string.admin_action_failed
}
