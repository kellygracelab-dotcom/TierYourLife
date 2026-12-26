package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.feature.community.presentation.list.ROWS_WHEN_UNKNOWN
import com.artiuillab.tieryourlife.feature.community.presentation.list.ReaderShareAction
import com.artiuillab.tieryourlife.feature.community.presentation.list.SkeletonRow
import com.artiuillab.tieryourlife.feature.tier.board.ShownBoardArriving
import com.artiuillab.tieryourlife.feature.tier.board.ShownBoardFrame
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar

private const val TILES_WHEN_UNKNOWN = 4

/** Nothing is known of a link before it answers: a board's rows under its bar, and no button yet. */
@Composable
internal fun SharedRankingSkeleton(onBack: () -> Unit) {
    val frame = ShownBoardFrame(
        byline = null,
        onBack = onBack,
        // Its room only: there is nothing to send yet.
        share = { worded -> Box(Modifier.alpha(0f).clearAndSetSemantics {}) { ReaderShareAction(onClick = {}, worded = worded) } },
    )
    ShownBoardArriving(frame, Modifier.testTag(SharedRankingTestTags.LOADING)) { density ->
        repeat(ROWS_WHEN_UNKNOWN) {
            Box(Modifier.testTag(SharedRankingTestTags.WAITING_ROW)) {
                SkeletonRow(MaterialTheme.colorScheme.surfaceContainerHighest, TILES_WHEN_UNKNOWN, density)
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
