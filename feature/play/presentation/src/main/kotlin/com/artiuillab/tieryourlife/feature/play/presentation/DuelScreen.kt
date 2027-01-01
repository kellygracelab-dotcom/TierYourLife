package com.artiuillab.tieryourlife.feature.play.presentation

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Scale
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.layout.steadySafeDrawing
import com.artiuillab.tieryourlife.core.theme.ui.CardLabel
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The duels themselves: two cards, tap the better one. Nothing else on screen asks for a decision. Public for the store listing's pictures. */
@Composable
fun DuelScreen(
    duel: DuelState,
    onPick: (first: Boolean) -> Unit,
    onSkip: () -> Unit,
    onUndo: () -> Unit,
    onQuit: () -> Unit,
) {
    val actions = DuelActions(onPick, onSkip, onUndo, onQuit)
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PlayTestTags.DUEL),
        color = MaterialTheme.colorScheme.surface,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Sideways, and wide enough for a column beside the cards; half a phone in split view is not.
            if (WindowShape.isShort(maxHeight) && maxWidth >= WindowShape.MediumFrom) {
                SideDuel(duel, actions)
            } else {
                UprightDuel(duel, DuelMetrics.of(maxWidth), actions)
            }
        }
    }
}

private class DuelActions(val pick: (Boolean) -> Unit, val skip: () -> Unit, val undo: () -> Unit, val quit: () -> Unit)

@Composable
private fun UprightDuel(duel: DuelState, metrics: DuelMetrics, actions: DuelActions) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        PlayHeader(
            title = duelLine(duel),
            line = gameLine(duel),
            onQuit = actions.quit,
            trailing = { UndoButton(duel.canUndo, actions.undo) },
        )
        GameProgress(
            duel.progress,
            Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(UPRIGHT_PROGRESS / 2)),
            height = UPRIGHT_PROGRESS,
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            DuelStage(duel = duel, metrics = metrics, onPick = actions.pick)
        }
        DuelFooter(duel = duel, onSkip = actions.skip)
    }
}

/**
 * Held sideways the height is what is scarce, so nothing takes it but the
 * cards: no header, no rail, Quit and Undo in a strip at the start, the count
 * and Skip between the cards, where the thumb already is.
 */
@Composable
private fun SideDuel(duel: DuelState, actions: DuelActions) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.steadySafeDrawing.only(WindowInsetsSides.Vertical)),
    ) {
        GameProgress(duel.progress)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            SideStrip(duel.canUndo, actions.undo, actions.quit)
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 16.dp, bottom = 12.dp, end = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val metrics = DuelMetrics.byHeight(maxWidth, maxHeight)
                DuelStage(duel = duel, metrics = metrics, onPick = actions.pick) {
                    DuelCentre(duel = duel, height = metrics.height, onSkip = actions.skip)
                }
            }
        }
    }
}

private val SIDE_STRIP = 64.dp

/** Quit and Undo at the start of a window held sideways. */
@Composable
internal fun SideStrip(canUndo: Boolean, onUndo: () -> Unit, onQuit: () -> Unit) {
    Column(
        Modifier
            .width(SIDE_STRIP)
            .fillMaxHeight()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        QuitButton(onQuit)
        UndoButton(canUndo, onUndo)
    }
}

@Composable
private fun DuelCentre(duel: DuelState, height: Dp, onSkip: () -> Unit) {
    Column(
        Modifier
            .width(SIDE_CENTRE)
            .height(height),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = duelLine(duel),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = CENTRE_COUNT,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = gameLine(duel),
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        SkipButton(onSkip)
        SkipHint(duel)
    }
}

private val CENTRE_COUNT = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)

/** Over every duel the game is expected to take, the same count the header and the picker give. */
@Composable
internal fun GameProgress(value: Float, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    val progress by animateFloatAsState(value, tween(PROGRESS_MILLIS), label = "duel progress")
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

private const val PROGRESS_MILLIS = 200

/** Upright there is height to spare for a bar that reads at a glance; sideways it stays thin. */
internal val UPRIGHT_PROGRESS = 6.dp

@Composable
internal fun QuitButton(onQuit: () -> Unit) {
    val quit = stringResource(R.string.play_quit)
    IconButton(
        onClick = onQuit,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = quit }
            .testTag(PlayTestTags.QUIT),
    ) { ClearIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
internal fun UndoButton(canUndo: Boolean, onUndo: () -> Unit) {
    val undo = stringResource(R.string.play_undo_pick)
    IconButton(
        onClick = onUndo,
        enabled = canUndo,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = undo }
            .testTag(PlayTestTags.UNDO),
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        UndoIcon(24.dp, if (canUndo) color else color.copy(alpha = 0.38f))
    }
}

/** "Duel 1 of 63": the total the picker promised, which never grows (design brief of 22.12) and only ends sooner. */
@Composable
private fun duelLine(duel: DuelState): String = when {
    duel.refining -> stringResource(R.string.play_refine_of, duel.number, duel.total)
    duel.last -> stringResource(if (duel.kind == GameKind.Bracket) R.string.play_final else R.string.play_last_duel)
    else -> stringResource(R.string.play_duel_of, duel.number, duel.total)
}

/** The game's name; Losers stay's round beside it, and on the last duel the count the title no longer says. */
@Composable
private fun gameLine(duel: DuelState): String {
    val name = duel.kind.title(duel.cards)
    return when {
        duel.refining -> name
        duel.inside != null -> name + " · " + stringResource(R.string.play_stage_duels_inside, duel.inside)
        duel.last -> name + " · " + stringResource(R.string.play_duel_of, duel.number, duel.total)
        duel.rounds > 0 -> name + " · " + stringResource(R.string.play_round_of, duel.round, duel.rounds)
        else -> name
    }
}

/** The bar over the duels: Quit, the count, and the game under it. */
@Composable
internal fun PlayHeader(title: String, line: String, onQuit: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarRoom()
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuitButton(onQuit)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                // Read out as it changes, so a pick is heard to have counted.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = HEADER_TITLE,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = line,
                style = HEADER_LINE,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

private val HEADER_TITLE = TextStyle(fontSize = 18.sp, lineHeight = 24.sp)
private val HEADER_LINE = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)

/** How big the cards are drawn, by the window: the design's sizes. */
internal data class DuelMetrics(
    val width: Dp,
    val height: Dp,
    val gap: Dp,
    val name: TextStyle,
    val nameLines: Int,
    val nameGap: Dp = 12.dp,
) {
    companion object {
        /** Quick sort's one card. */
        fun single(width: Dp) = DuelMetrics(width, width / CARD_RATIO, 0.dp, MEDIUM.name, 2)

        fun of(width: Dp): DuelMetrics = when {
            width >= WindowShape.WideFrom -> WIDE
            width >= WindowShape.MediumFrom -> MEDIUM
            else -> {
                val cardWidth = (width - PHONE_MARGINS) / 2
                DuelMetrics(cardWidth, cardWidth / CARD_RATIO, PHONE_GAP, PHONE_NAME, PHONE_NAME_LINES)
            }
        }

        /**
         * A short window's cards, as tall as the stage they stand on allows once
         * a line for the name is kept under them; narrower only when two of them
         * and the column between would not fit across.
         */
        fun byHeight(width: Dp, height: Dp): DuelMetrics {
            val fromHeight = (height - SIDE_NAME_ROOM) * CARD_RATIO
            val fromWidth = (width - SIDE_CENTRE - SIDE_GAP * 2) / 2
            val cardWidth = minOf(fromHeight, fromWidth).coerceAtLeast(SIDE_CARD_FLOOR)
            return DuelMetrics(cardWidth, cardWidth / CARD_RATIO, SIDE_GAP, SIDE_NAME, 1, nameGap = SIDE_NAME_GAP)
        }
    }
}

internal const val CARD_RATIO = 0.711f
private const val PHONE_NAME_LINES = 3

private val SIDE_CENTRE = 196.dp
private val SIDE_GAP = 24.dp
private val SIDE_NAME_GAP = 8.dp

/** The gap above the name and its one line. */
private val SIDE_NAME_ROOM = 28.dp
private val SIDE_CARD_FLOOR = 85.dp

/** Two margins of 16 and the 12 between the cards. */
private val PHONE_MARGINS = 44.dp
private val PHONE_GAP = 12.dp

private fun nameStyle(size: Int, line: Int) = TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight.Medium)

private val SIDE_NAME = nameStyle(14, 20)
private val PHONE_NAME = nameStyle(15, 20)
private val WIDE = DuelMetrics(300.dp, 422.dp, 48.dp, nameStyle(20, 26), 2)
private val MEDIUM = DuelMetrics(240.dp, 338.dp, 32.dp, nameStyle(18, 24), 2)

@Composable
private fun DuelStage(
    duel: DuelState,
    metrics: DuelMetrics,
    onPick: (first: Boolean) -> Unit,
    between: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val still = reducedMotion()
    // Which card was just chosen, held for the moment its ring shows; a new duel clears it.
    var chosen by remember(duel) { mutableStateOf<Boolean?>(null) }
    val pick: (Boolean) -> Unit = { first ->
        if (chosen == null) {
            chosen = first
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            scope.launch {
                delay(if (still) 0L else CHOSEN_MILLIS.toLong())
                onPick(first)
            }
        }
    }
    PicturesAhead(duel.ahead, metrics)
    Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap), verticalAlignment = Alignment.Top) {
        DuelSlot(duel.first, metrics, chosen = chosen, still = still, tag = PlayTestTags.FIRST_CARD) { pick(true) }
        between?.invoke()
        DuelSlot(duel.second, metrics, chosen = chosen?.let { !it }, still = still, tag = PlayTestTags.SECOND_CARD) { pick(false) }
    }
}

/** The next duels' pictures, fetched at the size the cards draw them, cropped as they crop. */
@Composable
internal fun PicturesAhead(urls: List<String>, metrics: DuelMetrics) {
    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(urls, metrics.width, metrics.height, density) {
        // After the frame with this duel's own pictures asked for: what is on screen goes first.
        withFrameNanos { }
        val width = with(density) { metrics.width.roundToPx() }
        val height = with(density) { metrics.height.roundToPx() }
        val loader = SingletonImageLoader.get(context)
        urls.forEach { url -> loader.enqueue(ImageRequest.Builder(context).data(url).size(width, height).scale(Scale.FILL).build()) }
    }
}

private const val CHOSEN_MILLIS = 160
private const val ARRIVE_MILLIS = 200
private const val LEAVE_MILLIS = 90

/** One side of the duel. A card that stays (the hill's champion) does not move; a new one rises in. */
@Composable
private fun DuelSlot(card: TierItem, metrics: DuelMetrics, chosen: Boolean?, still: Boolean, tag: String, onPick: () -> Unit) {
    val rise = with(LocalDensity.current) { 24.dp.roundToPx() }
    AnimatedContent(
        targetState = card,
        contentKey = { it.id },
        transitionSpec = {
            if (still) {
                fadeIn(tween(LEAVE_MILLIS)) togetherWith fadeOut(tween(LEAVE_MILLIS))
            } else {
                (slideInVertically(tween(ARRIVE_MILLIS)) { rise } + fadeIn(tween(ARRIVE_MILLIS))) togetherWith fadeOut(tween(LEAVE_MILLIS))
            }
        },
        label = "duel card",
    ) { shown ->
        DuelCard(card = shown, metrics = metrics, chosen = chosen, still = still, tag = tag, onPick = onPick)
    }
}

@Composable
private fun DuelCard(card: TierItem, metrics: DuelMetrics, chosen: Boolean?, still: Boolean, tag: String, onPick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val description = stringResource(R.string.play_pick, card.title.ifBlank { stringResource(R.string.play_card_unnamed) })
    val scale by animateFloatAsState(if (chosen == true && !still) CHOSEN_SCALE else 1f, tween(CHOSEN_MILLIS), label = "chosen scale")
    val fade by animateFloatAsState(if (chosen == false) PASSED_ALPHA else 1f, tween(CHOSEN_MILLIS), label = "passed fade")
    val ring = if (chosen == true) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    val press = remember { MutableInteractionSource() }
    CardFace(
        card = card,
        metrics = metrics,
        modifier = Modifier
            .alpha(fade)
            // The press shows on the card, not over its name under it.
            .clickable(interactionSource = press, indication = null, onClick = onPick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                testTag = tag
                onClick {
                    onPick()
                    true
                }
            },
        picture = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .indication(press, ripple())
            .then(ring),
    )
}

/** A card as the games draw it: its picture with the name under it, or the name alone on a plate. */
@Composable
internal fun CardFace(card: TierItem, metrics: DuelMetrics, modifier: Modifier = Modifier, picture: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    var broken by remember(card.imageUrl) { mutableStateOf(false) }
    val url = card.imageUrl.takeUnless { broken }
    Column(modifier.width(metrics.width), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(metrics.width, metrics.height)
                .then(picture)
                .clip(shape)
                .background(TierYourLifeMedia.current.tilePlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onError = { broken = true },
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CardLabel(
                        text = card.title,
                        style = TextOnlyName,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 5,
                        smallest = 14.sp,
                    )
                }
            }
        }
        // A card without a picture already wears its name.
        if (url != null) {
            Text(
                text = card.title,
                modifier = Modifier.padding(top = metrics.nameGap),
                style = metrics.name.saying(card.title),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = metrics.nameLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val CHOSEN_SCALE = 1.04f
private const val PASSED_ALPHA = 0.4f
private val TextOnlyName = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)

@Composable
private fun DuelFooter(duel: DuelState, onSkip: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SkipButton(onSkip)
        SkipHint(duel)
    }
}

@Composable
internal fun SkipButton(onSkip: () -> Unit) {
    OutlinedButton(
        onClick = onSkip,
        modifier = Modifier
            .height(48.dp)
            .testTag(PlayTestTags.SKIP),
    ) { Text(stringResource(R.string.play_skip)) }
}

/** Kept in place once it stops showing, so the cards do not jump on the fourth duel. */
@Composable
private fun SkipHint(duel: DuelState) {
    Text(
        text = stringResource(R.string.play_skip_hint),
        modifier = Modifier
            .padding(top = 8.dp)
            .alpha(if (duel.explainsSkip) 1f else 0f),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Center,
    )
}

/** The system's "remove animations": then only a short cross-fade, no rising, no growing. */
@Composable
private fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
