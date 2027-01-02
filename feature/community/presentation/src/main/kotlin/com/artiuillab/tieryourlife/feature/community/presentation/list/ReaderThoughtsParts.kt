package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ReaderThoughts
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** The author's words for the board on screen; null where they are not to be shown. [onReport] gets what the report's note begins with. */
@Composable
internal fun readerThoughts(
    loaded: CommunityListUiState.Success,
    onRetry: () -> Unit,
    onReport: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
): ReaderThoughts? {
    val shown = loaded.thoughtsShown ?: return null
    val resources = LocalResources.current
    return ReaderThoughts(
        cards = shown.cards,
        words = shown.words,
        failed = shown.failed,
        onRetry = onRetry,
        onReport = if (loaded.own) null else ({ card -> onReport(resources.getString(BoardR.string.thoughts_report_note, card.title)) }),
        author = loaded.namedAuthor?.let { name -> { ThoughtsAuthor(name, loaded.authorPhotoUrl) { onOpenAuthor(name) } } },
    )
}

@Composable
private fun ThoughtsAuthor(name: String, photoUrl: String?, onOpen: () -> Unit) {
    Row(
        Modifier.clickable(role = Role.Button, onClick = onOpen).heightIn(min = 48.dp).testTag(CommunityListTestTags.THOUGHTS_AUTHOR),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuthorFace(photoUrl = photoUrl, name = name, size = 28.dp)
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium).saying(name),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
