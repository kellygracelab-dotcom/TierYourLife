package com.artiuillab.tieryourlife.feature.tier.board.share

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.shared
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * Share on a saved copy of someone else's list: the link to one's own rows first, then the link to the list
 * itself, the picture of the rows and the Rankings beside the list. With nothing ranked there is only the list's link.
 */
@Composable
internal fun ShareRankingSheet(
    list: TierList,
    ownLink: OwnLinkActions?,
    onShareOriginal: (publishedId: String) -> Unit,
    onShowInRankings: () -> Unit,
    onDone: () -> Unit,
) {
    val ranked = list.tiers.any { !it.isPool && it.items.isNotEmpty() }
    AdaptiveSheet(onDismiss = onDone, maxHeight = 760.dp, modifier = Modifier.testTag(ShareTestTags.SHEET)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                stringResource(if (ranked) R.string.share_ranking_title else R.string.share_unranked_title),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (ranked && ownLink != null) OwnLinkRow(list, ownLink, onDone)
            list.takenFrom?.let { original ->
                ShareRow(
                    { FormatListNumberedIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
                    stringResource(R.string.original_link), stringResource(if (ranked) R.string.original_link_sub else R.string.share_link_sub),
                    ShareTestTags.ORIGINAL_LINK,
                ) {
                    onShareOriginal(original)
                    onDone()
                }
            }
            if (ranked) PictureToSend(list, onDone)
            if (ranked && list.rankingOf == null) {
                val icon = @Composable { LeaderboardIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
                ShareRow(icon, stringResource(R.string.board_publish_ranking), stringResource(R.string.share_rankings_sub), ShareTestTags.SHOW_IN_RANKINGS) {
                    onDone()
                    onShowInRankings()
                }
            }
            if (ranked && ownLink != null) TurnOffLinkRow(ownLink)
        }
    }
}

@Composable
private fun PictureToSend(list: TierList, onDone: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val usage = LocalUsage.current
    val state = rememberDrawing(list, ownName = null)
    val ready = state.ready
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)) {
        DrawnPicture(state, list.title, maxHeight = 300.dp)
        Spacer(Modifier.size(12.dp))
        if (ready == null && !state.failed) DrawingProgress(state, onDone)
        Button(
            onClick = {
                val uri = ready ?: return@Button
                if (sendPicture(context, uri, captionFor(resources, list))) {
                    usage.shared(UsageFeature.ShareImage)
                } else {
                    Toast.makeText(context, resources.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()
                }
                onDone()
            },
            enabled = ready != null,
            modifier = Modifier.fillMaxWidth().testTag(ShareTestTags.SHARE_IMAGE),
        ) {
            ShareIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.share_send_picture))
        }
        if (state.failed) {
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.share_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
