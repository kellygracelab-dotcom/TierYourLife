package com.artiuillab.tieryourlife.feature.community.presentation.author.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.HideIcon
import com.artiuillab.tieryourlife.core.theme.ui.PersonIcon
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.author.AuthorTestTags
import com.artiuillab.tieryourlife.feature.community.presentation.author.ModeratorAction
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName

/**
 * What a reader can do about a person rather than a list: hide everything of
 * theirs, or report the person themselves, their name and picture (Play §2.2).
 * A list of theirs is reported from its own long press.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorActionsSheet(
    name: String,
    photoUrl: String?,
    onDismiss: () -> Unit,
    onHideAuthor: () -> Unit,
    hidden: Boolean = false,
    onReport: () -> Unit = {},
    /** The owner's one extra line; null for everyone else. */
    moderatorAction: ModeratorAction? = null,
    onModeratorAction: () -> Unit = {},
) {
    AdaptiveSheet(
        onDismiss = onDismiss,
        width = SheetWidth.Choosing,
        maxHeight = 560.dp,
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .testTag(AuthorTestTags.ACTIONS_SHEET),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuthorFace(photoUrl = photoUrl, name = name, size = 32.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = shownName(name),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (moderatorAction != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onModeratorAction)
                        .testTag(AuthorTestTags.ACTION_MODERATOR)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PersonIcon(20.dp, MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(
                            when (moderatorAction) {
                                ModeratorAction.Make -> R.string.author_make_moderator
                                ModeratorAction.Remove -> R.string.author_remove_moderator
                            },
                            shownName(name),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onHideAuthor)
                    .testTag(AuthorTestTags.ACTION_HIDE_AUTHOR)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hidden) VisibilityIcon(20.dp, MaterialTheme.colorScheme.onSurface, off = false) else HideIcon(20.dp, MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(16.dp))
                Text(
                    text = if (hidden) stringResource(R.string.author_show_again) else stringResource(R.string.community_action_hide_author, shownName(name)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onReport)
                    .testTag(AuthorTestTags.ACTION_REPORT_AUTHOR)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlagIcon(20.dp, MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.report_person, shownName(name)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
