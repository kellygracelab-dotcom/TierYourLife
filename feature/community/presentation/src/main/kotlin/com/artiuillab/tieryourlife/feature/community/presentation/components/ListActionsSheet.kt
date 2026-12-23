package com.artiuillab.tieryourlife.feature.community.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.ui.CategoryIcon
import com.artiuillab.tieryourlife.core.theme.ui.CoverIcon
import com.artiuillab.tieryourlife.core.theme.ui.DeleteOutlineIcon
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.GridViewIcon
import com.artiuillab.tieryourlife.core.theme.ui.HideIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.PersonIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/**
 * Mild to sharp, in that order. Hiding sits next to reporting on purpose: most
 * of the time "I would rather not see this" is not an accusation, and making
 * people file one to get it off their screen is how a report queue fills with
 * things nobody meant to report.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListActionsSheet(
    title: String,
    /** Null for a list that stands without an author: no face, no byline. */
    authorName: String?,
    authorPhotoUrl: String?,
    onDismiss: () -> Unit,
    onOpenAuthor: (() -> Unit)?,
    /** Null on this person's own list, as is [onReport]: neither means anything there. */
    onHide: (() -> Unit)?,
    onReport: (() -> Unit)?,
    /** On a topic's page: the list is fine, it is just not of this topic. Nothing hides; a moderator moves it. */
    onWrongTopic: (() -> Unit)? = null,
    /** On somebody else's list the reader has arranged: show their ranking to others, or, for a guest, sign in to. */
    onShowMyRanking: (() -> Unit)? = null,
    signInToShowRanking: Boolean = false,
    /** Their ranking is already in Rankings: [onShowMyRanking] updates it, and [onRemoveRanking] takes it out. */
    rankingShown: Boolean = false,
    onRemoveRanking: (() -> Unit)? = null,
    /** On their own list: down for everyone. */
    onTakeDown: (() -> Unit)? = null,
    /** On a list's page, first: the readers' placings of it, and how many there are. */
    onOpenRankings: (() -> Unit)? = null,
    rankingCount: Int = 0,
    readerSave: (() -> Unit)? = null,
    saveLabel: Int = R.string.reader_save_copy,
    readerShare: (() -> Unit)? = null,
    /** On somebody else's list the reader has a version of: theirs in its place again, by [theirsName]. */
    onBackToTheirs: (() -> Unit)? = null,
    theirsName: String? = null,
    /** Every card of the reader's version back in the pool. */
    onStartFromScratch: (() -> Unit)? = null,
    /** A house list whose cover the editor credited: who made it. */
    onAboutCover: (() -> Unit)? = null,
    onAddCards: (() -> Unit)? = null,
    onAddTier: (() -> Unit)? = null,
) {
    AdaptiveSheet(
        onDismiss = onDismiss,
        width = SheetWidth.Choosing,
        maxHeight = 560.dp,
    ) {
        // In the middle of a window there is no handle above the title to keep it off the edge,
        // and a phone held sideways is lower than the menu: it scrolls.
        val dialog = currentWindowShape.hasRail
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .testTag(CommunityTestTags.LIST_ACTIONS_SHEET),
        ) {
            if (dialog) Spacer(Modifier.height(20.dp))
            SheetHead(title = title, authorName = authorName, authorPhotoUrl = authorPhotoUrl)

            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            ReaderCopyAndShareRows(readerSave, saveLabel, readerShare)
            if (onOpenRankings != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_rankings, rankingCount),
                    testTag = CommunityTestTags.ACTION_RANKINGS,
                    onClick = onOpenRankings,
                    icon = { size, tint -> LeaderboardIcon(size, tint) },
                )
            }
            PersonalBoardActions(onAddCards, onAddTier)
            if (onOpenAuthor != null && authorName != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_view_author, shownName(authorName)),
                    testTag = CommunityTestTags.ACTION_VIEW_AUTHOR,
                    onClick = onOpenAuthor,
                    icon = { size, tint -> PersonIcon(size, tint) },
                )
            }
            if (onAboutCover != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_about_cover),
                    testTag = CommunityTestTags.ACTION_ABOUT_COVER,
                    onClick = onAboutCover,
                    icon = { size, tint -> CoverIcon(size, tint) },
                )
            }
            if (onWrongTopic != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_not_this_topic),
                    testTag = CommunityTestTags.ACTION_WRONG_TOPIC,
                    onClick = onWrongTopic,
                    icon = { size, tint -> CategoryIcon(size, tint) },
                )
            }
            if (onShowMyRanking != null) {
                ActionRow(
                    text = stringResource(
                        when {
                            signInToShowRanking -> R.string.community_sign_in_to_show_ranking
                            rankingShown -> R.string.community_update_in_rankings
                            else -> com.artiuillab.tieryourlife.core.theme.R.string.ranking_offer_show
                        },
                    ),
                    testTag = CommunityTestTags.ACTION_SHOW_RANKING,
                    onClick = onShowMyRanking,
                    icon = { size, tint -> FormatListNumberedIcon(size, tint) },
                )
            }
            if (onRemoveRanking != null) {
                ActionRow(
                    text = stringResource(R.string.community_remove_from_rankings),
                    testTag = CommunityTestTags.ACTION_REMOVE_RANKING,
                    onClick = onRemoveRanking,
                    icon = { size, tint -> DeleteOutlineIcon(size, tint) },
                )
            }
            VersionActions(onBackToTheirs, theirsName, onStartFromScratch)
            if (onTakeDown != null) {
                ActionRow(
                    text = stringResource(R.string.moderation_action_take_down),
                    testTag = CommunityTestTags.ACTION_TAKE_DOWN,
                    onClick = onTakeDown,
                    icon = { size, tint -> DeleteOutlineIcon(size, tint) },
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (onHide != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_hide),
                    testTag = CommunityTestTags.ACTION_HIDE,
                    onClick = onHide,
                    icon = { size, tint -> HideIcon(size, tint) },
                )
            }
            if (onReport != null) {
                ActionRow(
                    text = stringResource(R.string.community_action_report),
                    testTag = CommunityTestTags.ACTION_REPORT,
                    onClick = onReport,
                    icon = { size, tint -> FlagIcon(size, tint) },
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** The list's title over the sheet, with its author's face and name when it has an author. */
@Composable
private fun ReaderCopyAndShareRows(readerSave: (() -> Unit)?, saveLabel: Int, readerShare: (() -> Unit)?) {
    if (readerSave != null) {
        ActionRow(stringResource(saveLabel), "reader_menu_save", readerSave, { size, tint -> com.artiuillab.tieryourlife.core.theme.ui.BookmarkAddIcon(size, tint) })
    }
    if (readerShare != null) {
        ActionRow(stringResource(BoardR.string.share_button), "reader_menu_share", readerShare, { size, tint -> com.artiuillab.tieryourlife.core.theme.ui.ShareIcon(size, tint) })
    }
}

@Composable
private fun SheetHead(title: String, authorName: String?, authorPhotoUrl: String?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (authorName != null) {
            AuthorFace(photoUrl = authorPhotoUrl, name = authorName, size = 32.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (authorName != null) {
                Text(
                    text = stringResource(R.string.community_by_author, shownName(authorName)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The reader's version put in place at once, each said afterwards with Undo: their ranking again, or every card back in the pool. */
@Composable
private fun VersionActions(onBackToTheirs: (() -> Unit)?, theirsName: String?, onStartFromScratch: (() -> Unit)?) {
    if (onBackToTheirs != null) {
        ActionRow(
            text = if (theirsName != null) {
                stringResource(R.string.community_back_to_theirs, theirsName)
            } else {
                stringResource(R.string.community_back_to_theirs_unnamed)
            },
            testTag = CommunityTestTags.ACTION_BACK_TO_THEIRS,
            onClick = onBackToTheirs,
            icon = { size, tint -> FormatListNumberedIcon(size, tint) },
        )
    }
    if (onStartFromScratch != null) {
        ActionRow(
            text = stringResource(R.string.community_start_from_scratch),
            testTag = CommunityTestTags.ACTION_START_FROM_SCRATCH,
            onClick = onStartFromScratch,
            icon = { size, tint -> GridViewIcon(size, tint) },
        )
    }
}

@Composable
private fun ActionRow(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable (Dp, Color) -> Unit,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val tint = color
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(20.dp, tint)
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PersonalBoardActions(onAddCards: (() -> Unit)?, onAddTier: (() -> Unit)?) {
    if (onAddCards != null) {
        ActionRow(stringResource(BoardR.string.tier_detail_add_card), "community_add_card", onAddCards, icon = { size, tint -> PlusIcon(size, tint) })
    }
    if (onAddTier != null) {
        ActionRow(stringResource(BoardR.string.tier_editor_add_title), "community_add_tier", onAddTier, icon = { size, tint -> FormatListNumberedIcon(size, tint) })
    }
}
