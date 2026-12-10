package com.artiuillab.tieryourlife.feature.community.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.list.CommunityListTestTags

/**
 * The second place following lives: the moment somebody most wants to and
 * least wants to leave the screen for. Pinned under the board's bar, because
 * it is the only mark that the board is not yours.
 */
@Composable
internal fun AuthorLine(
    name: String,
    photoUrl: String?,
    follow: FollowState?,
    onOpenAuthor: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f).clickable(onClick = onOpenAuthor),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AuthorFace(photoUrl = photoUrl, name = name, size = 24.dp)
            Text(
                text = run {
                    val author = shownName(name)
                    val byline = stringResource(R.string.community_by_author, author)
                    buildAnnotatedString {
                        append(byline)
                        val start = byline.lastIndexOf(author)
                        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, start + author.length)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Nothing at all until the server has answered. A chip here before
        // then would offer to undo something nobody has done.
        if (follow != null) {
            TextButton(
                onClick = onToggleFollow,
                modifier = Modifier.testTag(CommunityListTestTags.FOLLOW),
            ) {
                Text(stringResource(if (follow.following) R.string.action_unfollow else R.string.action_follow))
            }
        }
    }
}

/** Where the author would be, for a list out without its author's name: nobody to open, nothing to follow. */
@Composable
internal fun AnonymousAuthorLine(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AUTHOR_LINE_HEIGHT)
            .padding(horizontal = 16.dp)
            .testTag(CommunityListTestTags.ANONYMOUS_AUTHOR),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnonymousFace(size = 24.dp)
        Text(
            text = stringResource(R.string.community_anonymous),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

private val AUTHOR_LINE_HEIGHT = 56.dp
