package com.artiuillab.tieryourlife.feature.community.presentation.moderation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.ui.CategoryIcon
import com.artiuillab.tieryourlife.core.theme.ui.CheckCircleIcon
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.PersonIcon
import com.artiuillab.tieryourlife.core.theme.ui.RestoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.WaitingBadge
import com.artiuillab.tieryourlife.core.theme.ui.waitingText
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.AdminPane
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.ModerationTestTags

/**
 * Admin's panes as rows: no tabs, there will be twelve. Each queue says how
 * many wait in it; the one open beside the list is lit.
 */
@Composable
internal fun AdminPaneList(
    panes: List<AdminPane>,
    counts: AdminCounts?,
    selected: AdminPane?,
    onOpen: (AdminPane) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        modifier = modifier.testTag(ModerationTestTags.PANE_LIST),
        contentPadding = systemBarsContentPadding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (header != null) item(key = "header") { header() }
        items(panes, key = { it.name }) { pane ->
            PaneRow(pane, pane.waiting(counts), selected = pane == selected, onClick = { onOpen(pane) })
        }
    }
}

@Composable
private fun PaneRow(pane: AdminPane, waiting: Int, selected: Boolean, onClick: () -> Unit) {
    val said = if (waiting > 0) waitingText(waiting) else null
    val tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .then(if (said != null) Modifier.semantics { stateDescription = said } else Modifier)
            .padding(horizontal = 16.dp)
            .testTag(ModerationTestTags.paneRow(pane)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaneIcon(pane, tint)
        Text(
            text = stringResource(pane.titleRes),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        WaitingBadge(waiting)
    }
}

@Composable
private fun PaneIcon(pane: AdminPane, tint: Color) = when (pane) {
    AdminPane.Approvals -> CheckCircleIcon(24.dp, tint, MaterialTheme.colorScheme.surface)
    AdminPane.Updates -> RestoreIcon(24.dp, tint)
    AdminPane.Reports -> FlagIcon(24.dp, tint)
    AdminPane.Proposals -> CategoryIcon(24.dp, tint)
    AdminPane.Community -> LeaderboardIcon(24.dp, tint)
    AdminPane.Moderators -> PersonIcon(24.dp, tint)
}

internal val AdminPane.titleRes: Int
    get() = when (this) {
        AdminPane.Approvals -> R.string.admin_pane_approvals
        AdminPane.Updates -> R.string.admin_pane_updates
        AdminPane.Reports -> R.string.admin_pane_reports
        AdminPane.Proposals -> R.string.admin_pane_proposals
        AdminPane.Community -> R.string.admin_pane_community
        AdminPane.Moderators -> R.string.admin_pane_moderators
    }
