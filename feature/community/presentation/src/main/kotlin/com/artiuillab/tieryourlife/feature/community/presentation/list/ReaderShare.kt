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
        when {
            state.own -> ShareWindow(
                state.list.copy(publishedId = state.listId),
                ShareBeside.TheList(stringResource(BoardR.string.share_link_sub), shareList),
                done,
                ownName = state.namedAuthor,
            )
            state.showing == Showing.Mine -> ShareWindow(
                state.mine.copy(originVersion = state.version, takenFrom = state.listId, publishedId = null),
                ShareBeside.MyRanking(ownLink, onShareOriginal = shareList, onShowInRankings = null),
                done,
            )
            else -> ShareWindow(
                state.shown.copy(publishedId = null),
                ShareBeside.TheList(stringResource(R.string.reader_original_link_hint), shareList),
                done,
                mine = false,
            )
        }
    }
    return { sharing = true }
}
