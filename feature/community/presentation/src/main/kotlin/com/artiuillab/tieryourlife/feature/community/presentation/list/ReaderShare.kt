package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.PhotoLibraryIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkRow
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareRow
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareTestTags
import com.artiuillab.tieryourlife.feature.tier.board.share.TurnOffLinkRow
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareBoard
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** Share on somebody's list: one's own placing first while it is on screen, then the list, then the picture. */
@Composable
internal fun rememberReaderShare(state: CommunityListUiState.Success?, ownLink: OwnLinkActions?): () -> Unit {
    val shareOriginal = rememberShareOwnList(state)
    val shareImage = rememberShareBoard()
    var sharing by rememberSaveable(state?.listId) { mutableStateOf(false) }
    if (sharing && state != null) {
        val done = { sharing = false }
        val mine = state.showing == Showing.Mine
        val placed = ownLink?.takeIf { mine && state.mine.tiers.any { !it.isPool && it.items.isNotEmpty() } }
        val tint = MaterialTheme.colorScheme.onSurfaceVariant
        AdaptiveSheet(onDismiss = done, width = SheetWidth.Choosing) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp).navigationBarsPadding()) {
                if (placed != null) OwnLinkRow(state.mine.copy(originVersion = state.version), placed, done)
                ShareRow(
                    { FormatListNumberedIcon(24.dp, tint) }, stringResource(BoardR.string.original_link),
                    stringResource(if (placed != null) BoardR.string.original_link_sub else R.string.reader_original_link_hint), ShareTestTags.ORIGINAL_LINK,
                ) {
                    done()
                    shareOriginal()
                }
                ShareRow({ PhotoLibraryIcon(24.dp, tint) }, stringResource(if (mine) R.string.reader_my_image else R.string.reader_current_image), null, ShareTestTags.SHARE_IMAGE) {
                    done()
                    shareImage(state.shown.copy(publishedId = null))
                }
                if (placed != null) TurnOffLinkRow(placed)
            }
        }
    }
    return { if (state?.own == false) sharing = true else shareOriginal() }
}
