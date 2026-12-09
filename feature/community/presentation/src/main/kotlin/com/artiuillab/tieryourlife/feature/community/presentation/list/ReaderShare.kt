package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareBoard

@Composable
internal fun rememberReaderShare(state: CommunityListUiState.Success?): () -> Unit {
    val shareOriginal = rememberShareOwnList(state)
    val shareImage = rememberShareBoard()
    var sharing by rememberSaveable(state?.listId) { mutableStateOf(false) }
    if (sharing && state != null) {
        AdaptiveSheet(onDismiss = { sharing = false }, width = SheetWidth.Choosing) {
            TextButton(
                onClick = {
                    sharing = false
                    shareOriginal()
                },
                shape = MaterialTheme.shapes.small,
            ) {
                Column {
                    Text(stringResource(R.string.reader_original_link))
                    Text(stringResource(R.string.reader_original_link_hint), style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(
                onClick = {
                    sharing = false
                    shareImage(state.shown.copy(publishedId = null))
                },
                shape = MaterialTheme.shapes.small,
            ) {
                Text(stringResource(if (state.showing == Showing.Mine) R.string.reader_my_image else R.string.reader_current_image))
            }
        }
    }
    return { if (state?.own == false) sharing = true else shareOriginal() }
}
