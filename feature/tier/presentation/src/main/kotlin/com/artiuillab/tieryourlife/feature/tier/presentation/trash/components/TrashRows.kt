package com.artiuillab.tieryourlife.feature.tier.presentation.trash.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.ui.DeleteIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.components.ListArt
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.TrashTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
internal fun TrashList(
    entries: List<TrashEntry>,
    onRestoreList: (Long) -> Unit,
    onRemoveRequested: (TrashEntry.DeletedList) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().testTag(TrashTestTags.LIST), contentPadding = systemBarsContentPadding()) {
        items(entries, key = { TrashTestTags.row(it) }) { entry ->
            when (entry) {
                is TrashEntry.DeletedList -> TrashListRow(
                    entry = entry,
                    onRestore = { onRestoreList(entry.id) },
                    onRemove = { onRemoveRequested(entry) },
                )
            }
        }
    }
}

@Composable
private fun TrashListRow(entry: TrashEntry.DeletedList, onRestore: () -> Unit, onRemove: () -> Unit) {
    TrashRow(
        thumbnail = {
            ListArt(
                coverImageUrl = entry.coverImageUrl,
                previewImages = entry.pictures,
                tierColors = emptyList(),
                modifier = Modifier
                    .size(THUMBNAIL)
                    .clip(RoundedCornerShape(8.dp)),
            )
        },
        title = entry.title,
        meta = stringResource(
            R.string.trash_row_list_meta,
            pluralStringResource(ThemeR.plurals.list_items_count, entry.itemCount, entry.itemCount),
            relativeTimeText(entry.deletedAtMillis),
        ),
        entry = entry,
        onRestore = onRestore,
        onRemove = onRemove,
    )
}

@Composable
private fun TrashRow(
    thumbnail: @Composable () -> Unit,
    title: String,
    meta: String,
    entry: TrashEntry,
    onRestore: () -> Unit,
    onRemove: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val beneath = LocalDensity.current.fontScale >= LARGE_TYPE || maxWidth - besideTheText() < TEXT_FROM
        Column(
            Modifier
                .fillMaxWidth()
                .testTag(TrashTestTags.row(entry))
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = if (beneath) 0.dp else 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = THUMBNAIL),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                thumbnail()
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge.saying(title),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    // Never cut: the date tells two lists of one name apart.
                    Text(text = meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!beneath) RowButtons(title, entry, onRestore, onRemove)
            }
            if (beneath) {
                Row(Modifier.align(Alignment.End)) { RowButtons(title, entry, onRestore, onRemove) }
            }
        }
    }
}

@Composable
private fun RowButtons(title: String, entry: TrashEntry, onRestore: () -> Unit, onRemove: () -> Unit) {
    val restoreDescription = stringResource(R.string.cd_restore, title)
    val removeDescription = stringResource(R.string.cd_remove, title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = onRestore,
            modifier = Modifier
                .semantics { contentDescription = restoreDescription }
                .testTag(TrashTestTags.restoreButton(entry)),
        ) { Text(stringResource(R.string.trash_restore), maxLines = 1) }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .semantics { contentDescription = removeDescription }
                .testTag(TrashTestTags.removeButton(entry)),
        ) { DeleteIcon(22.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The picture, the margins and the two buttons: all of a row but its text. The word is wider in some languages. */
@Composable
private fun besideTheText(): Dp {
    val word = rememberTextMeasurer().measure(stringResource(R.string.trash_restore), MaterialTheme.typography.labelLarge).size.width
    return with(LocalDensity.current) { word.toDp() } + ROW_WITHOUT_WORDS
}

private val THUMBNAIL = 48.dp

/** 16 and 8 of margins, the picture, two gaps of 12, 24 around the word and the 48 of the bin. */
private val ROW_WITHOUT_WORDS = 168.dp

/** With less than this for the name the buttons go beneath it, as they do in large type. */
private val TEXT_FROM = 130.dp
private const val LARGE_TYPE = 1.3f
