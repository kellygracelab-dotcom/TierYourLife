package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareBeside
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareWindow
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** Share on a list's page: the rows on screen, which are this person's own, the author's or another reader's. */
@Composable
internal fun rememberReaderShare(state: CommunityListUiState.Success?, ownLink: OwnLinkActions?, asked: Boolean, onShown: () -> Unit): () -> Unit {
    val shareList = rememberShareOwnList(state)
    var sharing by rememberSaveable(state?.listId) { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (asked) {
            sharing = true
            onShown()
        }
    }
    if (sharing && state != null) {
        val done = { sharing = false }
        val rows = state.sharedRows
        val beside = when {
            state.own -> ShareBeside.TheList(stringResource(BoardR.string.share_link_sub), shareList)
            rows.mine -> ShareBeside.MyRanking(ownLink, onShareOriginal = shareList, onShowInRankings = null)
            else -> ShareBeside.TheList(stringResource(R.string.reader_original_link_hint), shareList)
        }
        ShareWindow(rows.list, beside, done, ownName = rows.placedBy, mine = rows.mine)
    }
    return { sharing = true }
}

/** The rows on screen as their picture has them; [placedBy] is the name to put on it, if any. */
internal class SharedRows(val list: TierList, val placedBy: String?, val mine: Boolean)

internal val CommunityListUiState.Success.sharedRows: SharedRows
    get() = when {
        own -> SharedRows(list.copy(publishedId = listId), namedAuthor, mine = true)
        showing == Showing.Mine -> SharedRows(mine.copy(originVersion = version, takenFrom = listId, publishedId = null), placedBy = null, mine = true)
        // «by …» is read as the list's author, so beside another reader's rows there is no name.
        else -> SharedRows(shown.copy(publishedId = listId), namedAuthor.takeIf { chosenRanking == null }, mine = false)
    }
