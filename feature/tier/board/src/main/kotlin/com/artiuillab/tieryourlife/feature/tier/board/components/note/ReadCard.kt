package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.navigationBarBottom
import com.artiuillab.tieryourlife.core.theme.ui.LockIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.LargePicture
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierBadge
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** The room a card's page has, and how it is laid out in it. */
@Immutable
internal class PageRoom(val width: Dp, val height: Dp) {
    val short: Boolean get() = WindowShape.isShort(height)
    val wide: Boolean get() = width >= WindowShape.WideFrom
    val column: Dp get() = if (wide || short) WIDEST_TEXT else if (width >= WindowShape.MediumFrom) MEDIUM_COLUMN else Dp.Unspecified

    /** What a picture over the words may take of it. */
    val frameWidth: Dp get() = (if (column.isSpecified) minOf(width, column) else width) - SIDE * 2
}

/** How the words are set, by how many there are; only while they are read. */
internal enum class NoteLook {
    Empty,
    Short,
    Long,
    ;

    companion object {
        fun of(text: String): NoteLook {
            val said = text.trim()
            return when {
                said.isEmpty() -> Empty
                said.length <= SHORT_UP_TO && '\n' !in said -> Short
                else -> Long
            }
        }
    }
}

@Composable
internal fun ReadCard(card: PlacedCard, listName: String, field: NoteField, room: PageRoom, calls: PageCalls) {
    val text = field.value.text
    val look = NoteLook.of(text)
    val words: @Composable (Boolean) -> Unit = { centred -> NoteWords(card.item, text, look, centred, calls.onWrite) }
    if (card.item.imageUrl != null && (room.wide || room.short)) {
        BesidePage(card, listName, room, calls.onPicture) { words(false) }
    } else {
        StackedPage(card, listName, look, room, calls.onPicture) { words(look != NoteLook.Long) }
    }
}

/** A phone held upright and an open fold: everything in one column, which scrolls as a whole. */
@Composable
private fun StackedPage(
    card: PlacedCard,
    listName: String,
    look: NoteLook,
    room: PageRoom,
    onPicture: (Long) -> Unit,
    words: @Composable () -> Unit,
) {
    val centred = look != NoteLook.Long
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = UNDER_BAR),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = room.column).fillMaxWidth().padding(horizontal = SIDE),
            horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            when {
                card.item.imageUrl == null -> {
                    Spacer(Modifier.height(if (!centred) 24.dp else if (room.short) 16.dp else 88.dp))
                    CardName(card, listName, NameSize(32, 40), centred)
                }

                centred -> {
                    Spacer(Modifier.height(8.dp))
                    Poster(card.item, DpSize(room.frameWidth, minOf(POSTER_HIGHEST, room.height * POSTER_SHARE)), onPicture)
                    Spacer(Modifier.height(22.dp))
                    CardName(card, listName, NameSize(26, 32), centred = true)
                }

                room.width < NARROW || LocalDensity.current.fontScale >= LARGE_TEXT -> {
                    Spacer(Modifier.height(8.dp))
                    Poster(card.item, SMALL_POSTER, onPicture)
                    Spacer(Modifier.height(14.dp))
                    CardName(card, listName, NameSize(24, 29), centred = false)
                }

                else -> Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
                    Poster(card.item, SMALL_POSTER, onPicture)
                    CardName(card, listName, NameSize(24, 29), centred = false, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(26.dp))
            words()
            Spacer(Modifier.height(24.dp + navigationBarBottom()))
        }
    }
}

/** A tablet, and a phone held sideways: the picture stays, the words scroll beside it. */
@Composable
private fun BesidePage(card: PlacedCard, listName: String, room: PageRoom, onPicture: (Long) -> Unit, words: @Composable () -> Unit) {
    val short = room.short
    val frame = if (short) DpSize(room.width * SHORT_POSTER_SHARE, 200.dp) else DpSize(280.dp, 420.dp)
    val gap = if (short) 24.dp else 48.dp
    Row(Modifier.fillMaxSize().padding(horizontal = SIDE), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
        Box(Modifier.padding(top = UNDER_BAR + if (short) 4.dp else 24.dp)) { Poster(card.item, frame, onPicture) }
        Column(
            Modifier.weight(1f, fill = false).widthIn(max = WIDEST_TEXT).fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(UNDER_BAR + if (short) 4.dp else 24.dp))
            CardName(card, listName, if (short) NameSize(22, 28) else NameSize(32, 40), centred = false)
            Spacer(Modifier.height(if (short) 16.dp else 24.dp))
            words()
            Spacer(Modifier.height(24.dp + navigationBarBottom()))
        }
    }
}

private class NameSize(val size: Int, val line: Int)

/** The card's name, its tier and the list it stands on. */
@Composable
private fun CardName(card: PlacedCard, listName: String, name: NameSize, centred: Boolean, modifier: Modifier = Modifier) {
    val title = card.item.title
    Column(modifier, horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() }.testTag(TierDetailTestTags.CARD_PAGE_NAME),
                style = MaterialTheme.typography.headlineSmall
                    .copy(fontSize = name.size.sp, lineHeight = name.line.sp, fontWeight = FontWeight.Medium).saying(title),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
            Spacer(Modifier.height(10.dp))
        }
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!card.tier.isPool) TierBadge(card.tier, height = 26.dp)
            Text(
                text = listName,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp).saying(listName),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The whole picture, as large as [frame] lets it be and no larger than it stays sharp; a tap shows it on the whole screen. */
@Composable
private fun Poster(item: TierItem, frame: DpSize, onPicture: (Long) -> Unit) {
    var drawn by remember(item.imageUrl) { mutableStateOf<Size?>(null) }
    val shape = RoundedCornerShape(12.dp)
    val view = stringResource(R.string.view_picture)
    val name = item.spokenName()
    LargePicture(
        item = item,
        modifier = Modifier
            .dropShadow(shape, Shadow(radius = 30.dp, color = Color.Black.copy(alpha = 0.38f), offset = DpOffset(0.dp, 10.dp)))
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = view, role = Role.Button) { onPicture(item.id) }
            .semantics(mergeDescendants = true) { contentDescription = name }
            .testTag(TierDetailTestTags.CARD_PAGE_PICTURE)
            // Laid out in the whole frame, and takes the room the picture has in it.
            .layout { measurable, _ ->
                val width = frame.width.roundToPx()
                val height = frame.height.roundToPx()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                val size = drawn ?: Size(minOf(width.toFloat(), height * USUAL_SHAPE), height.toFloat())
                val shownWidth = (size.width - 1).toInt().coerceIn(1, width)
                val shownHeight = size.height.toInt().coerceIn(1, height)
                layout(shownWidth, shownHeight) { placeable.place((shownWidth - width) / 2, (shownHeight - height) / 2) }
            },
        onDrawn = { drawn = it },
    )
}

/** The words as they are read, or that there is room for them; a tap anywhere on them begins the writing there. */
@Composable
private fun NoteWords(item: TierItem, text: String, look: NoteLook, centred: Boolean, onWrite: (Int) -> Unit) {
    val write by rememberUpdatedState(onWrite)
    val name = stringResource(R.string.note_field_name, item.spokenName())
    val end by rememberUpdatedState(text.length)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = TOUCHED_AT_LEAST)
            .testTag(TierDetailTestTags.NOTE_WORDS)
            .pointerInput(Unit) { detectTapGestures { write(end) } }
            .semantics(mergeDescendants = true) {
                onClick(label = name) {
                    write(end)
                    true
                }
            },
    ) {
        when (look) {
            NoteLook.Empty -> NoWordsYet(centred)
            NoteLook.Short -> Text(
                text = text.trim(),
                modifier = Modifier.fillMaxWidth(),
                style = largeWords().saying(text),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
            NoteLook.Long -> Column(verticalArrangement = Arrangement.spacedBy(BETWEEN_PASSAGES)) {
                remember(text) { text.passages() }.forEach { passage -> PassageText(passage) { write(it) } }
            }
        }
    }
}

@Composable
private fun NoWordsYet(centred: Boolean) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
        Text(stringResource(R.string.note_empty), style = largeWords(), color = quiet, textAlign = if (centred) TextAlign.Center else TextAlign.Start)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LockIcon(14.dp, quiet)
            Text(stringResource(R.string.note_only_you), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp), color = quiet)
        }
    }
}

@Composable
private fun PassageText(passage: Passage, onTap: (Int) -> Unit) {
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tap by rememberUpdatedState(onTap)
    val start by rememberUpdatedState(passage.start)
    Text(
        text = passage.text,
        modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
            detectTapGestures { at -> tap(start + (laid?.getOffsetForPosition(at) ?: 0)) }
        },
        style = plainWords().saying(passage.text),
        color = MaterialTheme.colorScheme.onSurface,
        onTextLayout = { laid = it },
    )
}

/** A passage of the words and where in them it begins. */
@Immutable
internal data class Passage(val start: Int, val text: String)

/** Apart where a line was left empty, without the spaces around the whole. */
internal fun String.passages(): List<Passage> {
    val first = indexOfFirst { !it.isWhitespace() }
    if (first < 0) return emptyList()
    val last = indexOfLast { !it.isWhitespace() } + 1
    val found = mutableListOf<Passage>()
    var from = first
    EMPTY_LINES.findAll(this, first).filter { it.range.last < last }.forEach { gap ->
        found += Passage(from, substring(from, gap.range.first))
        from = gap.range.last + 1
    }
    found += Passage(from, substring(from, last))
    return found
}

@Composable
internal fun plainWords(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 28.sp, letterSpacing = 0.sp)

@Composable
private fun largeWords(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 24.sp, lineHeight = 33.sp, letterSpacing = 0.sp)

internal const val SHORT_UP_TO = 100
private val EMPTY_LINES = Regex("""\n[^\S\n]*\n\s*""")
internal val SIDE = 24.dp
internal val WIDEST_TEXT = 640.dp
private val MEDIUM_COLUMN = 560.dp
private val NARROW = 360.dp
private const val LARGE_TEXT = 1.3f
private val POSTER_HIGHEST = 324.dp
private const val POSTER_SHARE = 0.36f
private const val SHORT_POSTER_SHARE = 0.4f
private val SMALL_POSTER = DpSize(120.dp, 180.dp)

/** Width to height, until the picture says its own. */
private const val USUAL_SHAPE = 2f / 3f
private val BETWEEN_PASSAGES = 14.dp
private val TOUCHED_AT_LEAST = 120.dp
