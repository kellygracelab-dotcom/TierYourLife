package com.artiuillab.tieryourlife.feature.tier.board.share

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.LinkIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.shared
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * Share on a saved copy of someone else's list (UX review 23.12, item 1): the picture of one's own rows first,
 * then the link to the list itself, then the Rankings beside it. With nothing ranked there is only the link.
 */
@Composable
internal fun ShareRankingSheet(list: TierList, onCopyLink: (publishedId: String) -> Unit, onShowInRankings: () -> Unit, onDone: () -> Unit) {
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
            if (ranked) PictureToSend(list, onDone)
            list.takenFrom?.let { original ->
                ShareRow({ LinkIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }, R.string.list_live_copy, R.string.share_link_sub, ShareTestTags.COPY_LINK) {
                    onCopyLink(original)
                    onDone()
                }
            }
            if (ranked && list.rankingOf == null) {
                val icon = @Composable { LeaderboardIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
                ShareRow(icon, R.string.board_publish_ranking, R.string.share_rankings_sub, ShareTestTags.SHOW_IN_RANKINGS) {
                    onDone()
                    onShowInRankings()
                }
            }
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
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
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

@Composable
private fun ShareRow(icon: @Composable () -> Unit, title: Int, subtitle: Int, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
