package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.LocalOwnFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.tier.board.components.ListArt

/** Spec type sizes the M3 scale has no name for. */
internal val MetaStyle = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
internal val CaptionStyle = TextStyle(fontSize = 11.sp, lineHeight = 15.sp)
internal val Body13Style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
internal val TileNameStyle = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)

/** A list's picture has one shape everywhere, the website's 16:10, so the server's collage is never cut. */
internal const val LIST_ART_ASPECT = 16f / 10f

/**
 * A published list in a feed (§1.4): the cover, then under it the title, the
 * author and how many cards, with the reason it is here on the Following feed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FeedCard(
    summary: PublishedListSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    reason: String? = null,
    badge: String? = null,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag(ExploreTestTags.card(summary.id)),
    ) {
        Box {
            ListArt(
                coverImageUrl = summary.coverImageUrl,
                coverFocus = summary.coverFocus,
                previewImages = summary.previewImages,
                pictureFocus = summary.previewFocus,
                collageUrl = summary.collageUrl,
                tierColors = summary.tierColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(LIST_ART_ASPECT),
            )
            when {
                badge != null -> CardBadge(badge, Modifier.padding(8.dp).testTag(ExploreTestTags.newBadge(summary.id)))
                summary.featured -> CardBadge(
                    stringResource(R.string.feed_badge_featured),
                    Modifier.padding(8.dp).testTag(ExploreTestTags.featuredBadge(summary.id)),
                    featured = true,
                )
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            if (reason != null) {
                Text(
                    text = reason,
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .testTag(ExploreTestTags.reason(summary.id)),
                    style = CaptionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The count right under the title, as on the site; a card keeps room for a two-line title
            // under it instead, so cards side by side stay one height.
            Box {
                Column(Modifier.alpha(0f).clearAndSetSemantics {}) {
                    Text(text = "", style = MaterialTheme.typography.titleSmall, minLines = 2)
                    Spacer(Modifier.height(FOOTER_GAP + FOOTER_HEIGHT))
                }
                Column {
                    Text(
                        text = summary.shownTitle(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(FOOTER_GAP))
                    CardFooter(summary)
                }
            }
        }
    }
}

/** A word over the cover's corner: New on a fresh list at the top of Popular, Featured on one the owner put there. */
@Composable
private fun CardBadge(text: String, modifier: Modifier = Modifier, featured: Boolean = false) {
    val colours = MaterialTheme.colorScheme
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (featured) colours.secondaryContainer else colours.primary)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (featured) colours.onSecondaryContainer else colours.onPrimary,
        maxLines = 1,
    )
}

/**
 * One row: whose it is, then how many cards at the end. The reader's own says
 * "Your list" with their face, with an eye crossed out when it went out
 * without their name; somebody else's shows theirs; one out without its
 * author's name, or the app's own, has only the count.
 */
@Composable
private fun CardFooter(summary: PublishedListSummary) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(FOOTER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Nobody's name to show: the count alone, where the eye goes after the title.
        val authorless = summary.editorial && !summary.mine
        if (!authorless) CardAuthor(summary, Modifier.weight(1f))
        Text(
            text = cardMeta(summary),
            modifier = Modifier.padding(start = if (authorless) 0.dp else 6.dp),
            style = MetaStyle,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
}

@Composable
private fun CardAuthor(summary: PublishedListSummary, modifier: Modifier) {
    val own = LocalOwnFace.current
    val (photoUrl, name, text) = when {
        summary.mine -> Triple(
            own?.photoUrl ?: summary.authorPhotoUrl,
            own?.name ?: summary.authorName,
            stringResource(R.string.community_your_list),
        )
        else -> Triple(summary.authorPhotoUrl, summary.authorName, shownName(summary.authorName))
    }
    val anonymouslyMine = summary.mine && summary.anonymous
    val described = stringResource(R.string.community_your_list_anonymous)
    Row(
        modifier
            .testTag(ExploreTestTags.cardAuthor(summary.id))
            .then(if (anonymouslyMine) Modifier.clearAndSetSemantics { contentDescription = described } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuthorFace(photoUrl = photoUrl, name = name, size = 20.dp)
        Text(
            text = text,
            modifier = Modifier
                .padding(start = 6.dp)
                .weight(1f, fill = false),
            style = MetaStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (anonymouslyMine) {
            Spacer(Modifier.width(4.dp))
            VisibilityIcon(14.dp, MaterialTheme.colorScheme.outline, off = true)
        }
    }
}

private val FOOTER_HEIGHT = 20.dp
private val FOOTER_GAP = 2.dp

@Composable
private fun cardMeta(summary: PublishedListSummary): String = countText(R.plurals.explore_cards, summary.itemCount)

/** Left where the card was after hiding it: vanishing reads as deleted. */
@Composable
internal fun HiddenCard(reported: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.community_tile_hidden),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (reported) {
            Text(
                text = stringResource(R.string.community_tile_reported),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * One pulse for a whole screen, so every skeleton breathes together (§0.3).
 * Read while drawing, never while composing: read in a composition it redrew
 * the whole tab every frame, and kept doing so long after the lists had come.
 */
@Composable
internal fun rememberSkeletonAlpha(running: Boolean): () -> Float {
    if (!running) return Still
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = InfiniteRepeatableSpec(
            animation = keyframes {
                durationMillis = 1400
                1f at 0
                0.55f at 700
                1f at 1400
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeleton alpha",
    )
    return remember(alpha) { { alpha.value } }
}

private val Still: () -> Float = { 1f }

/** A card not arrived yet (§1.5): its real size, in blocks, no shimmer and no spinner. */
@Composable
internal fun SkeletonCard(alpha: () -> Float, modifier: Modifier = Modifier) {
    val block = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .graphicsLayer {
                this.alpha = alpha()
                clip = true
            }
            .testTag(ExploreTestTags.SKELETON),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(LIST_ART_ASPECT)
                .background(block),
        )
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) {
                Bar(Modifier.fillMaxWidth(0.85f).height(13.dp))
            }
            Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) {
                Bar(Modifier.fillMaxWidth(0.5f).height(13.dp))
            }
            Spacer(Modifier.height(FOOTER_GAP))
            Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(block),
                )
                Spacer(Modifier.width(6.dp))
                Bar(Modifier.width(56.dp).height(10.dp))
                Spacer(Modifier.weight(1f))
                Bar(Modifier.width(44.dp).height(10.dp))
            }
        }
    }
}

@Composable
private fun Bar(modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}
