package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.components.note.folded
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** What a picture-less card may borrow from where it sits: the gap beside it, and the size its row's names share. */
@Immutable
data class TextCardRoom(val gap: Dp = 0.dp, val titleSize: Float? = null)

val LocalTextCardRoom = compositionLocalOf { TextCardRoom() }

/** Cards narrower than this keep the old shrinking label: a thumbnail, not a card to read. */
internal val TEXT_CARD_MIN_WIDTH = 40.dp

/** Gives the picture-less cards among [items] one size and lets them lean into [gap]. */
@Composable
internal fun ProvideTextCardRoom(items: List<TierItem>, width: Dp, height: Dp, gap: Dp, content: @Composable () -> Unit) {
    val fitter = rememberTextCardFitter(width, height, gap)
    val titles = remember(items) { items.filter { it.imageUrl == null }.map { it.title } }
    val size = remember(fitter, titles) {
        if (width < TEXT_CARD_MIN_WIDTH) null else sharedCardTitleSize(titles) { fitter.fit(it) }
    }
    CompositionLocalProvider(LocalTextCardRoom provides TextCardRoom(gap, size), content = content)
}

/**
 * A card with no picture: its name, broken only between words, as large as
 * its row allows and never smaller than [CARD_TITLE_SMALLEST_SP]. A word too
 * long for that takes a little of the gap beside the card rather than being
 * cut in two; "Interstellar" split as "Interste / llar" read as two words.
 * Where its top line would run into a folded [corner], the name stands under it, smaller if it must.
 */
@Composable
internal fun TextCard(
    title: String,
    width: Dp,
    height: Dp,
    bordered: Boolean,
    ownBackground: Color = Color.Unspecified,
    corner: Dp = 0.dp,
) {
    val room = LocalTextCardRoom.current
    val fitter = rememberTextCardFitter(width, height, room.gap, LocalTextStyle.current.saying(title))
    val underCorner = if (corner > 0.dp) with(LocalDensity.current) { (corner + UNDER_CORNER).roundToPx() } else 0
    val (fitted, top) = remember(fitter, title, room.titleSize, underCorner) { fitter.fitUnder(underCorner, title, room.titleSize) }
    val boxWidth = fitter.tilePx + fitter.growth(fitted.extra)
    val textWidth = fitter.room.width + fitted.extra
    val lines = remember(fitter, fitted) { fitter.layOut(fitted) }
    val media = TierYourLifeMedia.current
    val background = ownBackground.takeOrElse { if (bordered) MaterialTheme.colorScheme.surfaceContainerHighest else media.tilePlaceholder }
    val color = if (bordered) MaterialTheme.colorScheme.onSurface else media.tileLabel
    val border = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(width, height), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .exactly(boxWidth, fitter.heightPx)
                .folded(corner, width, border = if (bordered) border else Color.Unspecified)
                .clip(TEXT_CARD_SHAPE)
                .background(background)
                .then(if (bordered) Modifier.border(1.dp, border, TEXT_CARD_SHAPE) else Modifier),
            contentAlignment = if (top == null) Alignment.Center else Alignment.TopCenter,
        ) {
            // Drawn rather than composed as texts: the card is one node that reads its whole name.
            Spacer(
                Modifier
                    .offset { IntOffset(0, top ?: 0) }
                    .exactly(textWidth, lines.sumOf { it.size.height })
                    .semantics { text = AnnotatedString(title) }
                    .drawBehind {
                        var top = 0f
                        lines.forEach { line ->
                            drawText(line, color, Offset((size.width - line.size.width) / 2f, top))
                            top += line.size.height
                        }
                    },
            )
        }
    }
}

/** Measured in pixels, centred where it overflows: rounding a dp twice is how a word lost its last letter. */
private fun Modifier.exactly(widthPx: Int, heightPx: Int): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@Composable
private fun rememberTextCardFitter(width: Dp, height: Dp, gap: Dp, base: TextStyle = LocalTextStyle.current): TextCardFitter {
    val density = LocalDensity.current
    val shared = LocalTextCardFitters.current
    if (shared != null) return remember(shared, base, density, width, height, gap) { shared.fitter(base, density, width, height, gap) }
    val measurer = rememberTextMeasurer()
    return remember(measurer, base, density, width, height, gap) { TextCardFitter(measurer, base, density, width, height, gap) }
}

/**
 * One [TextCardFitter] per card size and text size for a whole board, so a
 * name measured once is not measured again when its row leaves the screen and
 * comes back, or when another card on the row changes (Codex AD30).
 */
internal class TextCardFitters(private val measurer: TextMeasurer) {
    private data class Key(val base: TextStyle, val density: Density, val width: Dp, val height: Dp, val gap: Dp)

    private val fitters = HashMap<Key, TextCardFitter>()

    fun fitter(base: TextStyle, density: Density, width: Dp, height: Dp, gap: Dp): TextCardFitter =
        fitters.getOrPut(Key(base, density, width, height, gap)) { TextCardFitter(measurer, base, density, width, height, gap) }

    /** Widths measured by all of them. */
    internal val measurements: Int get() = fitters.values.sumOf { it.measurements }
}

internal val LocalTextCardFitters = staticCompositionLocalOf<TextCardFitters?> { null }

/** Gives [content] a board's [TextCardFitters], unless it already has one. */
@Composable
internal fun ProvideTextCardFitters(content: @Composable () -> Unit) {
    if (LocalTextCardFitters.current != null) {
        content()
        return
    }
    val measurer = rememberTextMeasurer()
    val fitters = remember(measurer) { TextCardFitters(measurer) }
    CompositionLocalProvider(LocalTextCardFitters provides fitters, content = content)
}

/**
 * A card's measures in pixels. The name keeps [TEXT_PADDING] on each side;
 * leaning out, it first widens the card into the gap, leaving [GAP_KEPT]
 * between neighbours, then gives up all but [LEANING_PADDING] of its own.
 */
internal class TextCardFitter(
    private val measurer: TextMeasurer,
    private val base: TextStyle,
    private val density: Density,
    width: Dp,
    height: Dp,
    gap: Dp,
) {
    val tilePx: Int
    val heightPx: Int
    val room: CardTitleRoom
    private val widening: Int
    private val largest: Float = when {
        width < REGULAR_WIDTH -> SMALL_LARGEST_SP
        width < ROOMY_WIDTH -> REGULAR_LARGEST_SP
        else -> ROOMY_LARGEST_SP
    }
    private val widths = HashMap<Pair<String, Float>, Int>()
    private val fits = HashMap<Triple<String, Float?, Int>, CardTitle>()
    private val layouts = LinkedHashMap<CardTitle, List<TextLayoutResult>>(LAYOUTS_KEPT, LOAD_FACTOR, true)

    /** How many widths were measured rather than found: what a name not seen before costs. */
    internal var measurements: Int = 0
        private set

    init {
        with(density) {
            tilePx = width.roundToPx()
            heightPx = height.roundToPx()
            val padding = TEXT_PADDING.roundToPx()
            widening = (gap - GAP_KEPT).roundToPx().coerceAtLeast(0)
            room = CardTitleRoom(
                width = tilePx - 2 * padding,
                spill = widening + 2 * (padding - LEANING_PADDING.roundToPx()),
                height = heightPx - 2 * VERTICAL_PADDING.roundToPx(),
            )
        }
    }

    /** How much wider than its cell the card is drawn for a name reaching [extra] past the room. */
    fun growth(extra: Int): Int = extra.coerceAtMost(widening)

    fun style(size: Float): TextStyle = base.merge(
        TextStyle(
            fontSize = size.sp,
            lineHeight = (size * LINE_HEIGHT).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
        ),
    )

    /** Each line at its width, a word that still does not fit ending in an ellipsis. */
    fun layOut(fitted: CardTitle): List<TextLayoutResult> = layouts[fitted] ?: fitted.lines.map { line ->
        measurer.measure(
            text = line,
            style = style(fitted.size),
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            maxLines = 1,
            constraints = Constraints(maxWidth = room.width + fitted.extra),
        )
    }.also { laid ->
        layouts[fitted] = laid
        if (layouts.size > LAYOUTS_KEPT) layouts.remove(layouts.keys.first())
    }

    /** The name as [fit] has it, and how far down it begins where [below] of the card's top corner is taken: null for the middle. */
    fun fitUnder(below: Int, title: String, cap: Float?): Pair<CardTitle, Int?> {
        val usual = fit(title, cap)
        if (below == 0) return usual to null
        val lines = layOut(usual)
        val top = (heightPx - lines.sumOf { it.size.height }) / 2
        val reaches = (tilePx + (lines.firstOrNull()?.size?.width ?: 0)) / 2
        if (top >= below || reaches <= tilePx - below) return usual to null
        return fit(title, cap, room.height - (below - (heightPx - room.height) / 2)) to below
    }

    fun fit(title: String, cap: Float? = null, height: Int = room.height): CardTitle = fits.getOrPut(Triple(title, cap, height)) {
        fitCardTitle(
            title = title,
            room = room.copy(height = height),
            largest = cap?.coerceIn(CARD_TITLE_SMALLEST_SP, largest) ?: largest,
            smallest = CARD_TITLE_SMALLEST_SP,
            lineHeight = { size -> with(density) { (size * LINE_HEIGHT).sp.roundToPx() } },
            measure = { text, size ->
                widths.getOrPut(text to size) {
                    measurements++
                    measurer.measure(text, style(size), softWrap = false, maxLines = 1).size.width
                }
            },
        )
    }
}

private val TEXT_CARD_SHAPE = RoundedCornerShape(6.dp)
private val TEXT_PADDING = 2.dp
private val LEANING_PADDING = 0.5.dp
private val VERTICAL_PADDING = 4.dp
private val GAP_KEPT = 2.dp

/** Between the folded corner and a name that had to go under it. */
private val UNDER_CORNER = 2.dp
private val REGULAR_WIDTH = 44.dp
private val ROOMY_WIDTH = 52.dp
private const val SMALL_LARGEST_SP = 10f
private const val REGULAR_LARGEST_SP = 11f
private const val ROOMY_LARGEST_SP = 12f
private const val LINE_HEIGHT = 1.25f

/** Laid-out names kept for the cards most recently drawn; the rest are laid out again from their kept fit. */
private const val LAYOUTS_KEPT = 512
private const val LOAD_FACTOR = 0.75f
