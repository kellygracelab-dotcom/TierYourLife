package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.ChevronIcon
import com.artiuillab.tieryourlife.core.theme.ui.DragIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.components.ListArt
import com.artiuillab.tieryourlife.feature.tier.board.components.TierRibbon
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR
private val COVER_THUMBNAIL = 56.dp

/** Six pictures in 56dp are ~18dp each and read as noise: the first four, 2×2, the same that lead the grid's tile. */
private const val ROW_PICTURES = 4

internal fun TierListSummary.rowArt() = art().let { it.copy(previewImages = it.previewImages.distinct().take(ROW_PICTURES)) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun editedLine(arrivedFrom: String?, editedAt: Long): String {
    val ago = DateUtils.getRelativeTimeSpanString(
        editedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
    return when {
        arrivedFrom != null -> stringResource(R.string.conflict_edited_there, arrivedFrom, ago)
        else -> stringResource(R.string.conflict_edited_here, ago)
    }
}

@Composable
internal fun TierListCard(
    list: TierListSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleFavourite: (() -> Unit)? = null,
) {
    val ranked = list.rankedCount
    val inPool = list.poolCount
    val rankedText = pluralStringResource(ThemeR.plurals.tier_lists_ranked_count, ranked, ranked)
    val inPoolText = pluralStringResource(BoardR.plurals.tier_lists_in_pool_count, inPool, inPool)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .testTag("tier_list_card_${list.id}")
            .then(
                if (selectionMode) {
                    Modifier.semantics {
                        role = Role.Checkbox
                        toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                    }
                } else {
                    Modifier
                },
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .favouriteAction(favouriteLabel(list.favouritedAt != null), onToggleFavourite.takeUnless { selectionMode })
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // Trailing, so the stars line up in a column of their own. The
            // leading edge is where a name starts, and a column of stars there
            // would push every title across for the sake of two boards.
            // The same art as the list's tile, its automatic collage included.
            val art = list.rowArt()
            if (art.coverImageUrl != null || art.previewImages.isNotEmpty()) {
                // Own lists are known by their name; the cover is a reminder,
                // not the whole card.
                ListArt(
                    coverImageUrl = art.coverImageUrl,
                    coverFocus = art.coverFocus,
                    pictureFocus = art.pictureFocus,
                    previewImages = art.previewImages,
                    boardId = list.id.toString(),
                    tierColors = emptyList(),
                    modifier = Modifier
                        .size(COVER_THUMBNAIL)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                ListName(list)
                Text(
                    text = if (ranked == 0) {
                        stringResource(R.string.tier_lists_card_nothing_ranked_yet, inPoolText)
                    } else {
                        stringResource(
                            BoardR.string.tier_lists_card_ranked_and_in_pool,
                            rankedText,
                            inPoolText,
                        )
                    },
                    style = TierYourLifeType.current.supportingLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (list.updating) {
                    Text(
                        text = updatingLine(list),
                        style = TierYourLifeType.current.supportingLabel,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                // Which of the two was worked on more recently is the thing
                // that actually tells them apart; the phone's name only helps
                // when it happens to be a human one.
                val editedAt = list.editedAt
                if (list.hasTwin && editedAt != null) {
                    Text(
                        text = editedLine(list.arrivedFrom, editedAt),
                        style = TierYourLifeType.current.supportingLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selectionMode) {
                SelectionCheckbox(selected)
            } else {
                if (list.favouritedAt != null) {
                    Box(Modifier.padding(horizontal = 8.dp)) { FavouriteMark(list.id) }
                }
                ChevronIcon()
            }
        }
        TierRibbon(list.tiers)
        if (ranked == 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DragIcon()
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.tier_lists_status_start_dragging),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SelectionCheckbox(selected: Boolean) {
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(4.dp))
            .then(
                if (selected) {
                    Modifier.background(primary)
                } else {
                    Modifier.border(2.dp, outline, RoundedCornerShape(4.dp))
                },
            )
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            CheckIcon(18.dp, onPrimary)
        }
    }
}

/** The list's name, or the field it becomes while it is renamed; the copy's chip after it. */
@Composable
private fun ListName(list: TierListSummary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val rename = LocalListRename.current?.takeIf { it.id == list.id }
        if (rename != null) {
            InlineListName(
                title = list.title,
                rename = rename,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                list.title,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyLarge.saying(list.title),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Only on the copy, and only while its twin is still here:
        // two boards with one name is the state this answers, and
        // once one of them is gone the tag is noise.
        if (list.hasTwin && list.arrivedFrom != null) {
            Spacer(Modifier.width(8.dp))
            ArrivedFromChip(list.arrivedFrom)
        }
    }
}
