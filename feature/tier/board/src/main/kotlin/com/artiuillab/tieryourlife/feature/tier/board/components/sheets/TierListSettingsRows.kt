package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.core.theme.ui.CloudOffIcon
import com.artiuillab.tieryourlife.core.theme.ui.CoverIcon
import com.artiuillab.tieryourlife.core.theme.ui.DeleteIcon
import com.artiuillab.tieryourlife.core.theme.ui.FolderIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.OpenInNewIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.core.theme.ui.RestoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroup
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroupDivider
import com.artiuillab.tieryourlife.core.theme.ui.TagIcon
import com.artiuillab.tieryourlife.core.theme.ui.TuneIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.LocalSections
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.note.Thoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsRow
import com.artiuillab.tieryourlife.feature.tier.board.components.note.hasThoughtsToShow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
private fun SettingsActionRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else DISABLED_ALPHA),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = TierYourLifeType.current.supportingLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (enabled) ChevronRightIcon(20.dp, MaterialTheme.colorScheme.outline)
    }
}

private const val DISABLED_ALPHA = 0.38f

@Composable
private fun CategoryRow(category: String?, onClick: () -> Unit) {
    SettingsActionRow(
        icon = { FolderIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_settings_category),
        subtitle = category?.let { id ->
            // Their own waiting proposal: the list waits elsewhere and says where it is going.
            if (LocalSections.current.directory.waiting.any { it.id == id }) {
                stringResource(R.string.list_settings_moves_to, sectionLabel(id))
            } else {
                sectionLabel(id)
            }
        } ?: stringResource(R.string.list_settings_category_none),
        onClick = onClick,
        testTag = TierDetailTestTags.CATEGORY_ROW,
    )
}

/** The word inside the section; a name still waiting for a moderator says so beside it. */
@Composable
private fun TopicRow(topicName: String?, newTopicName: String?, onClick: () -> Unit) {
    SettingsActionRow(
        icon = { TagIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_settings_topic),
        subtitle = when {
            newTopicName != null -> stringResource(R.string.list_settings_topic_waiting, newTopicName)
            topicName != null -> topicName
            else -> stringResource(R.string.list_settings_topic_none)
        },
        onClick = onClick,
        testTag = TierDetailTestTags.TOPIC_ROW,
    )
}

@Composable
private fun CoverRow(chosen: Boolean, onClick: () -> Unit) {
    SettingsActionRow(
        icon = { CoverIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_settings_cover),
        subtitle = stringResource(
            if (chosen) R.string.list_settings_cover_set else R.string.list_settings_cover_auto,
        ),
        onClick = onClick,
        testTag = TierDetailTestTags.COVER_ROW,
    )
}

@Composable
private fun CoverRows(list: TierList, onChooseCover: () -> Unit, onAdjustCover: () -> Unit) {
    CoverRow(chosen = list.coverImageUrl != null || list.coverImageUrls.isNotEmpty(), onClick = onChooseCover)
    // Only a single picture has a part to choose; a collage and the cards' art have none.
    if (list.coverImageUrl != null) {
        SettingsGroupDivider()
        AdjustCoverRow(onClick = onAdjustCover)
    }
}

@Composable
private fun AdjustCoverRow(onClick: () -> Unit) {
    SettingsActionRow(
        icon = { TuneIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_settings_cover_adjust),
        subtitle = stringResource(R.string.list_settings_cover_adjust_sub),
        onClick = onClick,
        testTag = TierDetailTestTags.ADJUST_COVER_ROW,
    )
}

@Composable
private fun OpenInCommunityRow(onClick: () -> Unit) {
    SettingsActionRow(
        icon = { OpenInNewIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_live_open),
        subtitle = null,
        onClick = onClick,
        testTag = TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY,
    )
}

@Composable
private fun OpenOriginalRow(onClick: () -> Unit) {
    SettingsActionRow(
        icon = { LeaderboardIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.list_settings_original),
        subtitle = stringResource(R.string.list_settings_original_sub),
        onClick = onClick,
        testTag = TierDetailTestTags.OPEN_ORIGINAL_ROW,
    )
}

@Composable
internal fun PublicationGroup(
    list: TierList,
    published: Boolean,
    signedIn: Boolean,
    publishing: Boolean,
    publishError: PublishError?,
    publishedIsBehind: Boolean,
    awaitingApproval: Boolean,
    updateReview: UpdateReview?,
    publicPending: Boolean?,
    onPublish: ((Publishing) -> Unit)?,
    onSetPublic: (Boolean) -> Unit,
    onUpdatePublished: () -> Unit,
    onAddCards: () -> Unit,
    onSeeInCommunity: (() -> Unit)?,
    onShareLink: (() -> Unit)?,
    onOpenOriginal: (() -> Unit)?,
    onChooseCategory: () -> Unit,
    onChooseTopic: () -> Unit,
    onChooseCover: () -> Unit,
    onAdjustCover: () -> Unit,
    thoughts: Thoughts?,
) {
    SettingsGroup(stringResource(R.string.list_settings_publication)) {
        PublishSection(
            list = list,
            published = published,
            signedIn = signedIn,
            busy = publishing,
            error = publishError,
            behind = publishedIsBehind,
            awaiting = awaitingApproval,
            updateReview = updateReview,
            onPublish = onPublish ?: { kind -> if (kind == Publishing.Update) onUpdatePublished() else onSetPublic(true) },
            onAddCards = onAddCards,
            onShareLink = onShareLink.takeIf { publicPending != false },
        )
        // A ranking's original has its own row instead.
        onSeeInCommunity.takeIf { published && list.rankingOf == null }?.let { open ->
            SettingsGroupDivider()
            OpenInCommunityRow(onClick = open)
        }
        thoughts.takeIf { published && list.hasThoughtsToShow() }?.let { shown ->
            val notes = shown.state.notes ?: return@let
            SettingsGroupDivider()
            ThoughtsRow(list, notes, shown.state, shown.calls::turn)
        }
        if (onOpenOriginal != null) {
            SettingsGroupDivider()
            OpenOriginalRow(onClick = onOpenOriginal)
        }
        SettingsGroupDivider()
        // A category exists only for the feed; a cover is also the card's
        // own art, so it stays available to a guest.
        CategoryRow(category = list.category, onClick = onChooseCategory)
        SettingsGroupDivider()
        // A topic lives inside a section: with none yet, the Section sheet comes first.
        TopicRow(
            topicName = list.topicName,
            newTopicName = list.newTopicName,
            onClick = { if (list.category == null) onChooseCategory() else onChooseTopic() },
        )
        SettingsGroupDivider()
        CoverRows(list, onChooseCover = onChooseCover, onAdjustCover = onAdjustCover)
    }
}

/** Last and apart: cards back to Cards left, the list out of Community, the list into the trash. */
@Composable
internal fun CarefulGroup(
    onReturnAllToPool: (() -> Unit)?,
    hasPlacedCards: Boolean,
    onTakeDown: (() -> Unit)?,
    takeDownEnabled: Boolean,
    onDelete: (() -> Unit)?,
) {
    if (onReturnAllToPool == null && onTakeDown == null && onDelete == null) return
    SettingsGroup(stringResource(R.string.list_settings_group_careful), titleColor = MaterialTheme.colorScheme.error) {
        if (onReturnAllToPool != null) {
            CarefulRow(
                icon = { RestoreIcon(24.dp, it) },
                title = stringResource(ThemeR.string.community_return_all_to_pool),
                onClick = onReturnAllToPool,
                enabled = hasPlacedCards,
                testTag = TierDetailTestTags.SETTINGS_RETURN_ALL,
            )
        }
        if (onTakeDown != null) {
            if (onReturnAllToPool != null) SettingsGroupDivider()
            CarefulRow(
                icon = { CloudOffIcon(24.dp, it) },
                title = stringResource(R.string.list_settings_take_down),
                onClick = onTakeDown,
                enabled = takeDownEnabled,
                testTag = TierDetailTestTags.SETTINGS_TAKE_DOWN,
            )
        }
        if (onDelete != null) {
            if (onReturnAllToPool != null || onTakeDown != null) SettingsGroupDivider()
            CarefulRow(
                icon = { DeleteIcon(24.dp, it) },
                title = stringResource(R.string.list_settings_delete),
                onClick = onDelete,
                testTag = TierDetailTestTags.SETTINGS_DELETE_LIST,
                warning = true,
            )
        }
    }
}

@Composable
private fun CarefulRow(
    icon: @Composable (Color) -> Unit,
    title: String,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    warning: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon((if (warning) scheme.error else scheme.onSurfaceVariant).copy(alpha = alpha))
        Text(
            text = title,
            modifier = Modifier.padding(start = 16.dp),
            style = MaterialTheme.typography.titleMedium,
            color = (if (warning) scheme.error else scheme.onSurface).copy(alpha = alpha),
        )
    }
}

@Composable
internal fun DeleteListDialog(title: String, published: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(TierDetailTestTags.DELETE_LIST_DIALOG),
        title = { Text(stringResource(R.string.list_settings_delete_title)) },
        text = {
            val body = stringResource(R.string.list_settings_delete_body, title)
            Text(if (published) body + " " + stringResource(R.string.list_settings_delete_public) else body)
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(TierDetailTestTags.DELETE_LIST_CONFIRM)) {
                Text(stringResource(R.string.list_settings_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(ThemeR.string.action_cancel)) } },
    )
}

@Composable
internal fun NewTierRow(tierCount: Int, hasRoom: Boolean, onClick: () -> Unit) {
    SettingsActionRow(
        icon = { PlusIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.tier_list_settings_new_tier_title),
        // The reason stays in sight rather than a tap that only refuses.
        subtitle = if (hasRoom) {
            pluralStringResource(R.plurals.tier_list_settings_tier_count, tierCount, tierCount)
        } else {
            stringResource(R.string.tier_list_settings_tier_limit)
        },
        onClick = onClick,
        testTag = TierDetailTestTags.NEW_TIER_ROW,
        enabled = hasRoom,
    )
}
