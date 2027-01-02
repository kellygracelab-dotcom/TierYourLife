package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.decode.DataSource
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.ui.CardLabel
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalCardDrawn
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileShimmer
import com.artiuillab.tieryourlife.feature.tier.board.components.TileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.isOffline
import com.artiuillab.tieryourlife.feature.tier.board.components.note.LocalNoteMarks
import com.artiuillab.tieryourlife.feature.tier.board.components.note.folded
import com.artiuillab.tieryourlife.feature.tier.board.components.note.noteCornerFor
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Told of a card whose picture failed to load, so the board can look for the one its original shows now. */
val LocalPictureLost = staticCompositionLocalOf<(TierItem) -> Unit> { {} }

/**
 * [named]: the picture's name on a strip along its foot, as the board shows it unless turned off.
 * [background]: the tile's own colour, where the usual one is the colour it stands on.
 */
@Composable
fun ItemTile(
    item: TierItem,
    width: Dp,
    height: Dp,
    named: Boolean = LocalBoardLayoutMemory.current.namesOnCards,
    background: Color = Color.Unspecified,
) {
    // A picture its source took away (404/403) leaves the card's name, as on the website, not an empty tile.
    // One that failed offline shows the name too, until the network comes back.
    val drawn = LocalCardDrawn.current
    LaunchedEffect(item.id) { drawn(item.id) }
    if (item.imageUrl == null && width >= TEXT_CARD_MIN_WIDTH) {
        val bordered = width == COMPACT_TILE_WIDTH || width == ROOMY_TILE_WIDTH
        TextCard(title = item.title, width = width, height = height, bordered = bordered, ownBackground = background, corner = noteCornerFor(item, width))
        return
    }
    val surface = background.takeOrElse { tileSurface() }
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .folded(noteCornerFor(item, width), width)
            .clip(RoundedCornerShape(6.dp))
            .background(surface),
        contentAlignment = Alignment.Center,
    ) {
        val address = item.imageUrl
        if (address != null) TilePicture(item, address, width, named) else TileName(item.title)
    }
}

/**
 * The design brief of 19.12: a tile waits as a shimmering surface, the first screen's pictures come in together and
 * the rest each on its own, one already on the phone simply shows. A picture not there in 8 s, or failed, leaves the
 * card's name; a tap on it asks again without a word. One its source took away (404/403) is also told to the board,
 * which looks for the one its original shows now; one that failed offline asks again when the network comes back.
 */
@Composable
private fun BoxScope.TilePicture(item: TierItem, address: String, width: Dp, named: Boolean) {
    val returns = LocalNetworkReturns.current
    val lost = LocalPictureLost.current
    val reveal = LocalTileReveal.current
    val instant = LocalInspectionMode.current
    // A card moved to our copy keeps what it showed until the copy arrives: that is shown at once.
    val before = item.attribution?.originalUrl
    val load = remember(address) { TileLoad(shownBefore = CardPicturePreviews.get(address) != null || before?.let(CardPicturePreviews::get) != null) }
    val attempt = load.attempt(returns)
    val waiting = load.waiting(returns)
    val scope = rememberCoroutineScope()
    DisposableEffect(address, attempt, waiting) {
        if (waiting) reveal?.started(item.id)
        onDispose { if (waiting) reveal?.settled(item.id) }
    }
    LaunchedEffect(address, attempt) {
        load.late = false
        delay(LATE_AFTER_MS)
        if (!load.shown) load.late = true
    }
    if (!load.shown) TileWaiting(item.title, waiting, address, load::askAgain)
    key(attempt) {
        FocusedImage(
            model = address,
            focus = item.focus,
            contentDescription = item.spokenName(),
            modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = load.alpha.value },
            cardPicture = address,
            cardPictureBefore = before,
            onFailure = { cause ->
                val gone = !cause.isOffline()
                load.failure = Failed(gone, returns)
                if (gone) lost(item)
            },
            onShown = { source -> scope.launch { load.show(atOnce = instant || source.onThePhone(), reveal) } },
        )
    }
    if (load.shown && named && item.title.isNotBlank()) NameStrip(item.title, width, small = width < ROOMY_TILE_WIDTH)
}

/** Under a picture not shown yet: the shimmering surface while it is on its way, else the name, and a tap asks again. */
@Composable
private fun TileWaiting(title: String, waiting: Boolean, address: String, askAgain: () -> Unit) {
    if (waiting) {
        val shimmer = LocalTileShimmer.current
        val surface = tileSurface()
        Box(Modifier.fillMaxSize().drawBehind { drawRect(surface.copy(alpha = shimmer())) })
        return
    }
    TileName(title)
    Box(
        Modifier
            .fillMaxSize()
            .testTag(TierDetailTestTags.TILE_RETRY)
            .pointerInput(address) {
                // Watches, never takes: the tap still picks the card and a drag still moves it.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    askAgain()
                }
            },
    )
}

/**
 * One tile's picture on its way. Offline, the network coming back asks again by itself; a picture its source took
 * away is not asked again until tapped.
 */
private class TileLoad(shownBefore: Boolean) {
    var asked by mutableIntStateOf(0)
    var failure by mutableStateOf<Failed?>(null)
    var shown by mutableStateOf(shownBefore)
    var late by mutableStateOf(false)
    val alpha = Animatable(if (shownBefore) 1f else 0f)

    fun attempt(returns: Int) = asked to (failure?.takeUnless { it.gone }?.let { returns } ?: 0)

    fun waiting(returns: Int): Boolean {
        val failed = failure?.let { it.gone || it.returns == returns } == true
        return !shown && !failed && !late
    }

    fun askAgain() {
        failure = null
        asked++
    }

    /** One already on the phone is simply there; any other waits for the first screen, then fades in. */
    suspend fun show(atOnce: Boolean, reveal: TileReveal?) {
        if (atOnce) {
            alpha.snapTo(1f)
        } else {
            reveal?.let { r -> snapshotFlow { r.open }.first { it } }
            alpha.animateTo(1f, tween(POSTER_FADE_MILLIS))
        }
        shown = true
    }
}

private fun DataSource.onThePhone() = this == DataSource.MEMORY_CACHE || this == DataSource.MEMORY || this == DataSource.DISK

private class Failed(val gone: Boolean, val returns: Int)

/** A tile without its picture, as a skeleton card's picture in the feed: it reads on a light page too. */
@Composable
private fun tileSurface() =
    if (TierYourLifeMedia.current.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest

/** A card with no picture to show: its name in the middle, small and quiet. */
@Composable
private fun TileName(title: String) {
    CardLabel(
        text = title,
        modifier = Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 2,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What a screen reader says for a card: its name, or the word for a card that shows only its picture; on one's own rows, that it has words. */
@Composable
internal fun TierItem.spokenName(): String {
    val name = title.ifBlank { stringResource(R.string.card_unnamed) }
    return if (LocalNoteMarks.current == null || note == null) name else stringResource(R.string.card_has_words, name)
}

/**
 * White on a shade that darkens toward the foot, so a light poster still
 * carries its name; two lines at most, broken between words. A word too long
 * takes a smaller size, then breaks after its hyphens, then ends in an ellipsis.
 */
@Composable
private fun BoxScope.NameStrip(title: String, width: Dp, small: Boolean) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = MaterialTheme.typography.labelSmall.saying(title)
    val largest = if (small) SMALL_NAME_SP else NAME_SP
    val name = remember(title, width, largest, density, base) {
        fun style(size: Float) = base.copy(fontSize = size.sp, lineHeight = (size * NAME_LINE_HEIGHT).sp)
        val lineHeight = { size: Float -> with(density) { (size * NAME_LINE_HEIGHT).sp.roundToPx() } }
        fitCardTitle(
            title = title,
            room = CardTitleRoom(with(density) { (width - NAME_SIDE * 2).roundToPx() }, spill = 0, height = 2 * lineHeight(largest)),
            largest = largest,
            smallest = NAME_SMALLEST_SP,
            lineHeight = lineHeight,
            measure = { text, size -> measurer.measure(text, style(size), softWrap = false, maxLines = 1).size.width },
        )
    }
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, NAME_SHADE)))
            .padding(start = NAME_SIDE, end = NAME_SIDE, top = if (small) 6.dp else 10.dp, bottom = 2.dp)
            .testTag(TierDetailTestTags.NAME_STRIP)
            // The picture already says its name to a screen reader.
            .clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        name.lines.take(2).forEach { line ->
            Text(
                text = line,
                color = Color.White,
                fontSize = name.size.sp,
                lineHeight = (name.size * NAME_LINE_HEIGHT).sp,
                style = base,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val NAME_SP = 10f
private const val SMALL_NAME_SP = 8f
private const val NAME_SMALLEST_SP = 7f
private const val NAME_LINE_HEIGHT = 1.2f
private val NAME_SIDE = 3.dp

private val NAME_SHADE = Color.Black.copy(alpha = 0.78f)
private const val POSTER_FADE_MILLIS = 200

/** A slow connection is not a failure: until then the tile keeps waiting. */
private const val LATE_AFTER_MS = 8_000L
private val COMPACT_TILE_WIDTH = 40.dp
private val ROOMY_TILE_WIDTH = 52.dp
