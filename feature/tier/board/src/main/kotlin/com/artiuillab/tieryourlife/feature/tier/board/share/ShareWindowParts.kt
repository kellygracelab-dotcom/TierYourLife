package com.artiuillab.tieryourlife.feature.tier.board.share

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.FullscreenIcon
import com.artiuillab.tieryourlife.core.theme.ui.GlobeIcon
import com.artiuillab.tieryourlife.core.theme.ui.LinkIcon
import com.artiuillab.tieryourlife.core.theme.ui.PhotoLibraryIcon
import com.artiuillab.tieryourlife.core.theme.ui.PublishIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import kotlin.math.roundToInt

/** What the link opens, or what publishing does; on a globe where it is everyone who will see. */
internal class Line(val words: String, val toEveryone: Boolean)

/**
 * The window from top to bottom. The picture has what the rest leaves it, within its measures, whichever of the
 * pictures it is, and no more than where the [widest] of them leaves the button beside it its place; where even the
 * least does not fit, all of it scrolls.
 */
@Composable
internal fun ColumnScope.PictureTakesWhatIsLeft(widest: Float, above: @Composable () -> Unit, picture: @Composable () -> Unit, below: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.weight(1f, fill = false)) {
        val room = maxHeight
        Layout(
            contents = listOf(above, picture, { Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).navigationBarsPadding(), content = below) }),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        ) { (top, middle, bottom), constraints ->
            val loose = constraints.copy(minHeight = 0)
            val heading = top.map { it.measure(loose) }
            val rest = bottom.map { it.measure(loose) }
            val taken = heading.sumOf { it.height } + rest.sumOf { it.height }
            val beside = ((constraints.maxWidth - (SIDE * 2 + BUTTON_CIRCLE + BESIDE_PICTURE).roundToPx()) / widest).toInt()
            val height = (room.roundToPx() - taken).coerceIn(LOWEST_PICTURE.roundToPx(), TALLEST_PICTURE.roundToPx()).coerceAtMost(beside)
            val pictures = middle.map { it.measure(Constraints.fixed(constraints.maxWidth, height)) }
            layout(constraints.maxWidth, taken + height) {
                var y = 0
                for (placed in heading + pictures + rest) {
                    placed.placeRelative(0, y)
                    y += placed.height
                }
            }
        }
    }
}

/**
 * The picture as it is so far, and beside it the button that opens it on the whole screen: always at the end of the
 * line, level with the picture's top. The picture is in the middle, or as near to it as the button lets it be.
 */
@Composable
internal fun SharedPicture(drawing: Drawing, title: String, onOpen: () -> Unit, modifier: Modifier) {
    val preview = drawing.preview
    val opens = preview != null && !drawing.going
    Layout(
        contents = listOf({ if (preview != null) Preview(preview, title, opens, onOpen) }, { OnWholeScreen(opens, onOpen) }),
        modifier = modifier,
    ) { (pictures, buttons), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val most = width - (BUTTON_CIRCLE + BESIDE_PICTURE).roundToPx()
        val shape = if (preview == null) 1f else preview.width / preview.height.toFloat()
        val placed = pictures.map { it.measure(Constraints.fixed((height * shape).roundToInt().coerceAtMost(most), height)) }
        val button = buttons.single().measure(Constraints())
        // Its touch is wider than its circle, and the circle is what stands in line.
        val around = (button.width - BUTTON_CIRCLE.roundToPx()) / 2
        layout(width, height) {
            placed.forEach { it.placeRelative(((width - it.width) / 2).coerceAtMost(most - it.width), 0) }
            button.placeRelative(width - button.width + around, -around)
        }
    }
}

/** A tap anywhere on it opens it as well; said once, by the button. */
@Composable
private fun Preview(picture: Bitmap, title: String, opens: Boolean, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val open by rememberUpdatedState(onOpen)
    Image(
        picture.asImageBitmap(),
        contentDescription = title,
        filterQuality = FilterQuality.Medium,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .pointerInput(opens) { if (opens) detectTapGestures { open() } }
            .testTag(ShareTestTags.PREVIEW),
    )
}

@Composable
private fun OnWholeScreen(enabled: Boolean, onClick: () -> Unit) {
    val words = stringResource(R.string.view_picture)
    FilledIconButton(
        onClick,
        Modifier.semantics { contentDescription = words }.testTag(ShareTestTags.WHOLE_SCREEN),
        enabled,
        colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant),
    ) { FullscreenIcon(24.dp, LocalContentColor.current) }
}

@Composable
internal fun WholeOrShort(short: Boolean, onShort: (Boolean) -> Unit) {
    // Larger letters need the check mark's room.
    val marked = LocalDensity.current.fontScale <= 1f
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(false, true).forEachIndexed { index, isShort ->
            SegmentedButton(
                selected = short == isShort,
                onClick = { onShort(isShort) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
                icon = { if (marked) SegmentedButtonDefaults.Icon(short == isShort) },
                modifier = Modifier.testTag(if (isShort) ShareTestTags.SHORT else ShareTestTags.WHOLE_LIST),
            ) { Text(stringResource(if (isShort) R.string.share_short else R.string.share_whole_list), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** The link's button and the image's side by side; one under the other, the image's first, where either's words would not fit on a line. */
@Composable
internal fun ShareButtons(stacked: Boolean, image: @Composable () -> Unit, link: @Composable () -> Unit) {
    Layout(contents = listOf(image, link), modifier = Modifier.fillMaxWidth()) { (images, links), constraints ->
        val gap = (if (stacked) BETWEEN_STACKED else BETWEEN_BUTTONS).roundToPx()
        val width = constraints.maxWidth
        val all = images + links
        val half = (width - gap) / 2
        val beside = !stacked && links.isNotEmpty() && all.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val placed = all.map { it.measure(Constraints(minWidth = if (beside) half else width, maxWidth = if (beside) half else width)) }
        val height = if (beside) placed.maxOf { it.height } else placed.sumOf { it.height } + gap * (placed.size - 1)
        layout(width, height) {
            if (beside) {
                placed.last().placeRelative(0, 0)
                placed.first().placeRelative(width - half, 0)
            } else {
                var y = 0
                for (button in placed) {
                    button.placeRelative(0, y)
                    y += button.height + gap
                }
            }
        }
    }
}

@Composable
internal fun ShareImageButton(enabled: Boolean, onClick: () -> Unit) =
    Button(onClick, Modifier.testTag(ShareTestTags.SHARE_IMAGE), enabled, contentPadding = BUTTON_PADDING) {
        IconAndWords(stringResource(R.string.share_image)) { PhotoLibraryIcon(18.dp, LocalContentColor.current) }
    }

@Composable
internal fun ShareLinkButton(link: LinkOffer) =
    OutlinedButton(link.onShare, Modifier.testTag(ShareTestTags.SHARE_LINK), link.enabled, border = outline(link.enabled), contentPadding = BUTTON_PADDING) {
        IconAndWords(stringResource(R.string.share_link)) {
            if (link.making) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else LinkIcon(18.dp, LocalContentColor.current)
        }
    }

/** Opens the publish window and sends nothing by itself. */
@Composable
internal fun PublishForLinkButton(enabled: Boolean, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.testTag(ShareTestTags.PUBLISH), enabled, border = outline(enabled), contentPadding = BUTTON_PADDING) {
        IconAndWords(stringResource(R.string.share_publish)) { PublishIcon(18.dp, LocalContentColor.current) }
    }

/** As the choice above it has: the button's own is all but lost on the sheet. */
@Composable
private fun outline(enabled: Boolean) =
    if (enabled) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else ButtonDefaults.outlinedButtonBorder(enabled = false)

@Composable
private fun RowScope.IconAndWords(words: String, icon: @Composable () -> Unit) {
    icon()
    Spacer(Modifier.width(8.dp))
    Text(words, Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
}

/**
 * What the link opens. While the picture is being drawn, how far it is stands here instead, in the line's own room:
 * the buttons above never move.
 */
@Composable
internal fun LineUnderButtons(line: Line?, refused: Boolean, drawing: Drawing) {
    val failed = drawing.failed && !refused
    val going = drawing.going && !refused
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .padding(horizontal = 4.dp)
                .then(if (going) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier)
                .testTag(ShareTestTags.LINE),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            when {
                failed -> Spacer(Modifier.size(16.dp))
                line == null -> Spacer(Modifier.height(16.dp))
                line.toEveryone -> GlobeIcon(16.dp, quiet)
                else -> LinkIcon(16.dp, quiet)
            }
            val words = if (failed) stringResource(R.string.share_failed) else line?.words.orEmpty()
            Text(words, style = MaterialTheme.typography.bodySmall, color = if (refused || failed) MaterialTheme.colorScheme.error else quiet)
        }
        if (going) DrawingProgress(drawing)
    }
}

@Composable
private fun DrawingProgress(drawing: Drawing) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.share_drawing, drawing.loaded, drawing.total),
            modifier = Modifier.weight(1f, fill = false).testTag(ShareTestTags.PROGRESS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(progress = { drawing.loaded / drawing.total.coerceAtLeast(1).toFloat() }, modifier = Modifier.widthIn(max = 96.dp))
    }
}

private val TALLEST_PICTURE: Dp = 360.dp
private val LOWEST_PICTURE: Dp = 200.dp
private val BETWEEN_BUTTONS = 10.dp
private val BETWEEN_STACKED = 8.dp
private val BUTTON_PADDING = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
private val BUTTON_CIRCLE = 40.dp
private val BESIDE_PICTURE = 8.dp
