package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ShareButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.everyCardPlaced
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.publishingOf
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareBeside
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareWindow
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareLink
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode

/** Share over one's own board or a saved copy of someone else's. */
@Composable
internal fun BoardShareWindow(list: TierList, actions: TierDetailActions, onDone: () -> Unit) {
    val shareList = rememberShareLink()
    val shareOriginal = rememberShareLink(originalBoard = true)
    val original = list.takenFrom
    val beside = when {
        list.publishedId != null -> ShareBeside.TheList(
            note = stringResource(if (actions.publishedIsBehind) R.string.share_link_sub_behind else R.string.share_link_sub),
            onShare = { shareList(list) },
        )
        original != null -> ShareBeside.MyRanking(
            ownLink = actions.ownLink,
            onShareOriginal = { shareOriginal(list.copy(publishedId = original)) },
            onShowInRankings = { actions.onPublish?.invoke(Publishing.ShareRanking) ?: Unit }.takeIf { list.rankingOf == null },
        )
        else -> ShareBeside.NotOut(
            onPublish = actions.onPublish?.takeIf { publishingOf(list, publishedIsBehind = false) == Publishing.Publish }?.let { publish -> { publish(Publishing.Publish) } },
            enabled = !actions.publishing,
        )
    }
    ShareWindow(list, beside, onDone, ownName = actions.ownName)
}

/** Where a board offers Share: in its bar; or, while Publish or Update has that place, in the tray's last line or the menu. Never in two at once. */
internal class SharePlaces(val bar: ShareButton?, val tray: (() -> Unit)?, val menu: (() -> Unit)?)

/** [inTray] is whether the pool on screen is the phone's strip, whose line has the room once every card is placed. */
internal fun sharePlaces(list: TierList, actions: TierDetailActions, inTray: Boolean, onShare: () -> Unit): SharePlaces {
    val inBar = list.publishedId != null || list.takenFrom != null
    if (inBar && publishKind(list, actions) == null) {
        val primary = list.publishedId == null && everyCardPlaced(list)
        return SharePlaces(ShareButton(primary, onShare), tray = null, menu = null)
    }
    val ranked = list.tiers.any { !it.isPool && it.items.isNotEmpty() }
    // Put back where it was, the last card leaves Update for a moment yet: Share is about to be in the bar again, and would only flash here.
    val settled = list.publishedId == null || actions.updateFilled != false
    val onTray = inTray && settled && everyCardPlaced(list) && actions.onAddClick != null && list.displayMode != TierListDisplayMode.FLAT_RANKED
    return SharePlaces(bar = null, tray = onShare.takeIf { ranked && onTray }, menu = onShare.takeIf { ranked && !onTray })
}
