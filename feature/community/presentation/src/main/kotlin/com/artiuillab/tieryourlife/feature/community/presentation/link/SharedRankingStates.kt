package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.feature.community.presentation.list.ROWS_WHEN_UNKNOWN
import com.artiuillab.tieryourlife.feature.community.presentation.list.SkeletonRow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar

private const val TILES_WHEN_UNKNOWN = 4

/** Nothing is known of a link before it answers: a board's rows, and no button yet. */
@Composable
internal fun SharedRankingSkeleton(onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag(SharedRankingTestTags.LOADING)) {
        val short = WindowShape.isShort(maxHeight)
        val rows = TierRowDensity.of(short, poolBeside = false, width = maxWidth)
        Column(Modifier.fillMaxSize()) {
            TierScreenTopBar(title = "", onBack = onBack, readOnly = true, compact = short, spanWindow = true)
            CenteredContent(max = ContentWidth.Board) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(rows.rowGap)) {
                    repeat(ROWS_WHEN_UNKNOWN) { SkeletonRow(MaterialTheme.colorScheme.surfaceContainerHighest, TILES_WHEN_UNKNOWN, rows) }
                }
            }
        }
    }
}

/** The address opens no board: why, and the one way on. */
@Composable
internal fun LinkTrouble(title: String, body: String?, action: String, onAction: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().testTag(SharedRankingTestTags.TROUBLE)) {
        TierScreenTopBar(title = "", onBack = onBack, readOnly = true, spanWindow = true)
        Box(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Column(
                Modifier.atMost(ContentWidth.Message).padding(horizontal = 32.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                if (body != null) {
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                Button(onClick = onAction) { Text(action, textAlign = TextAlign.Center) }
            }
        }
    }
}
