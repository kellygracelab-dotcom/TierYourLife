package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.GlobeIcon
import com.artiuillab.tieryourlife.feature.tier.board.components.ListArt
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/**
 * Your own board drawn the way the feed draws a stranger's: twenty boards of
 * album covers are told apart by their art faster than by name. The same art
 * as the feed, from [ListArt], so two ways of drawing one thing cannot drift.
 */
@OptIn(ExperimentalFoundationApi::class)
/** A disc under the star, so an outline survives a pale poster. */
private val SCRIM_DISC = 32.dp

/** Amber, and the same amber in both themes: the disc under it is always dark. */
private val STAR_ON = Color(0xFFFFC94D)
private const val SCRIM_ALPHA = 0.8f

@Composable
internal fun BoardTile(
    list: TierListSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleFavourite: (() -> Unit)? = null,
) {
    val ranked = list.rankedCount
    val art = list.art()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .favouriteAction(favouriteLabel(list.favouritedAt != null), onToggleFavourite.takeUnless { selectionMode })
            .testTag(TierListsTestTags.tile(list.id)),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(ART_RATIO), contentAlignment = Alignment.TopEnd) {
            ListArt(
                coverImageUrl = art.coverImageUrl,
                coverFocus = art.coverFocus,
                pictureFocus = art.pictureFocus,
                previewImages = art.previewImages,
                boardId = list.id.toString(),
                tierColors = list.tiers.filterNot { it.isPool }.map { it.colorLight }.take(TIER_COLOURS),
                modifier = Modifier.fillMaxWidth().aspectRatio(ART_RATIO),
            )
            if (selectionMode) {
                Box(Modifier.padding(8.dp)) { SelectionCheckbox(selected) }
            } else if (list.favouritedAt != null) {
                // On a disc: the star alone disappears into a pale poster.
                Box(
                    Modifier
                        .padding(6.dp)
                        .size(SCRIM_DISC)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = SCRIM_ALPHA)),
                    contentAlignment = Alignment.Center,
                ) {
                    FavouriteMark(id = list.id, color = STAR_ON)
                }
            }
        }
        val rename = LocalListRename.current?.takeIf { it.id == list.id }
        if (rename != null) {
            InlineListName(
                title = list.title,
                rename = rename,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
            )
        } else {
            Text(
                text = list.title,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                // Three lines' room in every tile, so the tiles of a row stand as tall as each other.
                minLines = 3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val placed = pluralStringResource(ThemeR.plurals.tier_lists_ranked_count, ranked, ranked)
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Out in the community, as the site's tile says: Your lists no longer reads as all private.
            if (list.isPublic && !list.updating) GlobeIcon(14.dp, MaterialTheme.colorScheme.primary)
            Text(
                text = when {
                    list.updating -> updatingLine(list)
                    list.isPublic -> stringResource(R.string.lists_public_placed, placed)
                    else -> placed
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Three to four across on a phone, the same shape the feed's cards have. */
internal val TILE_MIN_WIDTH = 150.dp

internal const val ART_RATIO = 1.35f
private const val TIER_COLOURS = 5

/** Said while a publish from this phone is on its way: the list keeps its place, and its tile says why it may lag. */
@Composable
internal fun updatingLine(list: TierListSummary): String =
    stringResource(if (list.isPublic) R.string.lists_public_updating else BoardR.string.board_publishing)
