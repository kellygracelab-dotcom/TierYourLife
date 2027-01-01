package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.tips.tipAnchor
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.CloudOffIcon
import com.artiuillab.tieryourlife.core.theme.ui.CloudUploadIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlayArrowIcon
import com.artiuillab.tieryourlife.core.theme.ui.PublishIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.play.PLAY_MIN_CARDS
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.UntitledNames
import kotlin.math.roundToInt
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private const val TITLE_MAX_LENGTH = 80

@Composable
fun TierScreenTopBar(
    title: String,
    onBack: () -> Unit,
    onMoreClick: () -> Unit = {},
    onRenameList: (String) -> Unit = {},
    titleEditable: Boolean = false,
    /** Someone else's list: nothing here is editable, so nothing offers to edit. */
    readOnly: Boolean = false,
    /** The community's menu also applies while arranging one's own ranking. */
    onReaderMoreClick: (() -> Unit)? = null,
    subtitle: String? = null,
    /** Tapped at the end of [subtitle]: someone else's list's rankings. */
    subtitleLink: SubtitleLink? = null,
    /** A short window's one bar: lower, a smaller title, and no second line. */
    compact: Boolean = false,
    /** What the screen around the board puts in the bar, between the title and the overflow: a reader's switch and save. */
    trailing: (@Composable RowScope.() -> Unit)? = null,
    /** False where the bar scrolls away: the inset then stays with the screen, or the content would slide under the clock. */
    insetStatusBar: Boolean = true,
    /** True when the pool stands beside the rows: the board then spans the window, and its bar with it. */
    spanWindow: Boolean = false,
    /** A height other than the usual 56 (48 when compact): a tablet's taller bar. */
    barHeight: Dp? = null,
    /** A line under the title in place of [subtitle]: a tablet's author and section, which can be tapped. */
    subline: (@Composable () -> Unit)? = null,
    /** Play, first of the bar's actions; null leaves it out. */
    play: PlayButton? = null,
    /** Publish, Update or Share ranking, before Play; null leaves it out. */
    publish: PublishButton? = null,
    /** In Publish's place: a published list while there is nothing to publish, or a copy of someone else's list. */
    share: ShareButton? = null,
    /** First in the overflow while neither the bar nor the tray has Share. */
    onShareFromMenu: (() -> Unit)? = null,
) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    val moreDescription = stringResource(ThemeR.string.tier_detail_content_description_more)
    var editing by rememberSaveable { mutableStateOf(false) }
    val renames = titleEditable && onReaderMoreClick == null

    // The bar spans the window; what it holds keeps the board's measure, so the
    // back arrow and the overflow stay either side of the board, not the screen.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (insetStatusBar) Modifier.statusBarRoom() else Modifier)
            .background(MaterialTheme.colorScheme.surface)
            .height(barHeight ?: if (compact) 48.dp else 56.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = if (spanWindow) Modifier.fillMaxWidth() else Modifier.atMost(ContentWidth.Board),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backDescription },
            ) { BackIcon() }
            // A short window's bar keeps a reader's line too, and Play its word: held sideways the bar is wide.
            val roomy = !compact || onReaderMoreClick != null
            val titleStyle = when {
                compact -> MaterialTheme.typography.titleMedium
                subline != null -> MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp)
                else -> MaterialTheme.typography.titleLarge
            }
            val titleRoom = Modifier.weight(1f).padding(horizontal = 4.dp)
            ScrollSpotOr(editing, titleStyle, titleRoom) {
                if (renames) {
                    EditableListTitle(
                        title = title,
                        editing = editing,
                        onEditingChange = { editing = it },
                        onRename = onRenameList,
                        style = titleStyle,
                        modifier = titleRoom,
                    )
                } else {
                    ReadTitle(title, titleStyle, subline, subtitle.takeIf { roomy && subline == null }?.let { withLink(it, subtitleLink) })
                }
            }
            trailing?.invoke(this)
            BarActions(publish, share, play, playWorded = roomy, shareWorded = !compact)
            if (onReaderMoreClick != null) {
                // Moving cards in Mine does not make the reader the list's editor.
                IconButton(
                    onClick = onReaderMoreClick,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = moreDescription }
                        .testTag(TierDetailTestTags.MORE),
                ) { MoreIcon() }
            } else if (renames) {
                OwnBoardMenu(moreDescription, onShareFromMenu, onRename = { editing = true }, onSettings = onMoreClick)
            } else if (!readOnly) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = moreDescription },
                ) { MoreIcon() }
            }
        }
    }
}

/** A line under a title that ends in a link: someone else's list's rankings. */
@Immutable
data class SubtitleLink(val text: String, val onClick: () -> Unit)

/** [text], and after it [link] in the primary colour, which can be tapped. */
@Composable
internal fun withLink(text: String, link: SubtitleLink?): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(text)
        if (link != null) {
            append(SUBTITLE_SEPARATOR)
            withLink(LinkAnnotation.Clickable(SUBTITLE_LINK_TAG, TextLinkStyles(SpanStyle(color = color))) { link.onClick() }) {
                append(link.text)
            }
        }
    }
}

private const val SUBTITLE_SEPARATOR = " · "
private const val SUBTITLE_LINK_TAG = "subtitle_link"

/** A title only read, and the line under it: a tablet's [subline], or [subtitle]. */
@Composable
private fun RowScope.ReadTitle(title: String, style: TextStyle, subline: (@Composable () -> Unit)?, subtitle: AnnotatedString?) {
    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
        Text(
            text = title,
            style = style.saying(title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
        subline?.invoke()
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The bar's Play: how many cards there are decides whether it can start, a saved game puts a dot on it. */
@Immutable
data class PlayButton(val cards: Int, val saved: Boolean, val onClick: () -> Unit) {
    val enabled: Boolean get() = cards >= PLAY_MIN_CARDS
}

/**
 * Play, with its word and tonal, as Publish has its word: a lone triangle read
 * as a video. A short window's bar has room for the triangle only.
 */
@Composable
internal fun PlayAction(play: PlayButton, worded: Boolean, primary: Boolean? = null) {
    val description = stringResource(if (play.enabled) R.string.tier_detail_content_description_play else R.string.tier_detail_play_needs_cards)
    val color = if (play.enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    }
    if (worded) {
        Button(
            onClick = play.onClick,
            colors = when (primary) {
                true -> ButtonDefaults.buttonColors()
                false -> ButtonDefaults.outlinedButtonColors()
                null -> ButtonDefaults.filledTonalButtonColors()
            },
            border = if (primary == false) ButtonDefaults.outlinedButtonBorder(play.enabled) else null,
            enabled = play.enabled,
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .heightIn(min = 40.dp)
                .semantics { contentDescription = description }
                .tipAnchor(Tip.Play)
                .testTag(TierDetailTestTags.PLAY),
        ) {
            BadgedBox(badge = { if (play.saved && play.enabled) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                PlayArrowIcon(18.dp, LocalContentColor.current)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.tier_detail_content_description_play),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        return
    }
    IconButton(
        onClick = play.onClick,
        enabled = play.enabled,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .tipAnchor(Tip.Play)
            .testTag(TierDetailTestTags.PLAY),
    ) {
        BadgedBox(badge = { if (play.saved && play.enabled) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
            PlayArrowIcon(24.dp, color)
        }
    }
}

private const val DISABLED_ALPHA = 0.38f

/** What the bar offers to send out: a board of one's own, a published one that moved on, a copy as one's ranking. */
enum class Publishing { Publish, Update, ShareRanking }

/**
 * The bar's publish button, always with its word: an arrow alone reads as upload
 * or share. [primary] once every card is placed: filled; tonal before. On a
 * [narrow] bar it is tighter, and the view button gives it its room; the title
 * shortens with an ellipsis.
 */
@Immutable
data class PublishButton(
    val kind: Publishing,
    val primary: Boolean,
    val narrow: Boolean,
    /** At most this wide, so the title keeps a few letters; a longer word wraps to a second line. */
    val room: Dp = Dp.Unspecified,
    val busy: Boolean,
    val onClick: () -> Unit,
    /** On its way, held up for want of a connection. */
    val waiting: Boolean = false,
    /** What the last Update came to, for a moment after it: nothing to tap then. */
    val done: UpdateDone? = null,
    /** The list was changed somewhere else since this board's base: a dot, and a word on a long press. */
    val changedElsewhere: Boolean = false,
)

/** An Update's outcome on its button (Designer 14.12): ✓ Updated, or Up to date when the list said so already. */
enum class UpdateDone { Updated, UpToDate }

/** What the button says: what it will do, or what it is doing. */
fun PublishButton.label(): Int = when {
    busy && waiting -> R.string.board_waiting_for_connection
    busy -> sendingLabel(kind)
    done == UpdateDone.Updated -> R.string.update_btn_updated
    done == UpdateDone.UpToDate -> R.string.update_btn_up_to_date
    else -> publishLabel(kind)
}

/** Nothing to send from an empty board, nor from a published one that has not moved on. */
fun publishingOf(list: TierList, publishedIsBehind: Boolean): Publishing? = when {
    list.tiers.none { it.items.isNotEmpty() } -> null
    list.isPublic -> Publishing.Update.takeIf { publishedIsBehind }
    list.takenFrom != null -> Publishing.ShareRanking
    // From as many cards as Play asks for: one card is not a list to show others yet.
    else -> Publishing.Publish.takeIf { list.tiers.sumOf { it.items.size } >= PLAY_MIN_CARDS }
}

/** Every card is out of the pool: publishing is what is left to do. */
fun everyCardPlaced(list: TierList): Boolean =
    list.tiers.any { it.items.isNotEmpty() } && list.tiers.filter { it.isPool }.all { it.items.isEmpty() }

/**
 * The bar's actions after the title, always in the same places: Publish, or
 * Share once there is nothing to publish, then Play. Folded, they are icons and
 * the title has the room.
 */
@Composable
private fun BarActions(
    publish: PublishButton?,
    share: ShareButton?,
    play: PlayButton?,
    playWorded: Boolean,
    shareWorded: Boolean = true,
    iconsOnly: Boolean = false,
) {
    when {
        publish != null -> if (iconsOnly) PublishIconAction(publish) else PublishAction(publish)
        share != null -> ShareAction(share, worded = shareWorded && !iconsOnly)
    }
    play?.let { PlayAction(it, worded = playWorded && !iconsOnly) }
}

/** The bar's Share, of a list that is out or of what its reader made of someone else's. */
@Immutable
data class ShareButton(val primary: Boolean, val onClick: () -> Unit)

/** The share window: once a board is out, or is a ranking of someone else's list, this is what it is for. */
@Composable
private fun ShareAction(share: ShareButton, worded: Boolean) {
    val description = stringResource(R.string.share_button)
    if (worded) {
        Button(
            onClick = share.onClick,
            colors = if (share.primary) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .heightIn(min = 40.dp)
                .semantics { contentDescription = description }
                .testTag(TierDetailTestTags.SHARE_LINK),
        ) {
            ShareIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.share_button),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        return
    }
    IconButton(
        onClick = share.onClick,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .testTag(TierDetailTestTags.SHARE_LINK),
    ) { ShareIcon(24.dp, if (share.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** Publish in a folded bar: its icon, or its progress while it goes. */
@Composable
private fun PublishIconAction(publish: PublishButton) {
    val label = said(publish)
    val tint = if (publish.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    ChangedElsewhereHint(publish) {
        IconButton(
            onClick = { if (publish.done == null) publish.onClick() },
            enabled = !publish.busy,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = label }
                .testTag(TierDetailTestTags.PUBLISH),
        ) {
            Box {
                when {
                    publish.busy && publish.waiting -> CloudOffIcon(24.dp, tint)
                    publish.busy -> CircularProgressIndicator(Modifier.size(20.dp).testTag(TierDetailTestTags.PUBLISH_PROGRESS), color = tint, strokeWidth = 2.dp)
                    publish.done != null -> CheckIcon(24.dp, tint)
                    else -> PublishingIcon(publish.kind, tint, 24.dp)
                }
                if (publish.showsDot) ChangedDot(Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

private val PublishButton.showsDot: Boolean get() = changedElsewhere && !busy && done == null

/** The button's words, with the dot's when it shows: a screen reader hears what the eye sees. */
@Composable
private fun said(publish: PublishButton): String {
    val label = stringResource(publish.label())
    return if (publish.showsDot) label + ", " + stringResource(R.string.update_conflict_title) else label
}

/** Long-pressed, the dot says what it means; with no dot there is nothing to say. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangedElsewhereHint(publish: PublishButton, content: @Composable () -> Unit) {
    if (!publish.showsDot) return content()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(stringResource(R.string.update_conflict_title)) } },
        state = rememberTooltipState(),
    ) { content() }
}

/** Gold of the tiers' palette; dark enough beside a light button in the dark theme. */
@Composable
private fun ChangedDot(modifier: Modifier = Modifier) {
    val dark = TierYourLifeMedia.current.isDark
    Box(
        modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (dark) Color(0xFF7A5200) else Color(0xFFF2C14E))
            .testTag(TierDetailTestTags.PUBLISH_DOT),
    )
}

@Composable
private fun PublishAction(publish: PublishButton) {
    // While it goes, the button says so in place and takes no second tap.
    val label = said(publish)
    val modifier = Modifier
        .padding(horizontal = 4.dp)
        .semantics { contentDescription = label }
        .testTag(TierDetailTestTags.PUBLISH)
    val padding = if (publish.narrow) PaddingValues(start = 10.dp, top = 4.dp, end = 12.dp, bottom = 4.dp) else PaddingValues(start = 12.dp, end = 16.dp)
    val content: @Composable RowScope.() -> Unit = {
        val gap = if (publish.narrow) 6.dp else 8.dp
        val style = if (publish.narrow) MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp) else MaterialTheme.typography.labelLarge
        val marked = iconFits(if (publish.kind == Publishing.Update) UPDATE_WORDS else listOf(publish.label()), style, publish.room - padding.sides() - 18.dp - gap)
        // An Update keeps one width through Updating, Updated and Up to date: an icon's room and the longest word, in the reader's language.
        Box(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            if (publish.kind == Publishing.Update) {
                Row(Modifier.graphicsLayer { alpha = 0f }) {
                    if (marked) Spacer(Modifier.width(16.dp + gap))
                    Box { UPDATE_WORDS.forEach { words -> Text(stringResource(words), style = style, maxLines = 1) } }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (marked && publish.done != UpdateDone.UpToDate) {
                    PublishMark(publish)
                    Spacer(Modifier.width(gap))
                }
                Text(stringResource(publish.label()), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (publish.showsDot) {
            Spacer(Modifier.width(8.dp))
            ChangedDot()
        }
    }
    val sized = modifier.heightIn(min = 36.dp).widthIn(max = publish.room)
    // Nothing to tap once it is out: the moment after says what happened, and then it gives way.
    val onClick = { if (publish.done == null) publish.onClick() }
    ChangedElsewhereHint(publish) {
        when {
            publish.done == UpdateDone.UpToDate -> FilledTonalButton(
                onClick = onClick,
                modifier = sized,
                contentPadding = padding,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                content = content,
            )
            publish.done == UpdateDone.Updated -> FilledTonalButton(onClick = onClick, modifier = sized, contentPadding = padding, content = content)
            publish.primary -> Button(onClick = onClick, enabled = !publish.busy, modifier = sized, contentPadding = padding, content = content)
            else -> FilledTonalButton(onClick = onClick, enabled = !publish.busy, modifier = sized, contentPadding = padding, content = content)
        }
    }
}

@Composable
private fun PublishMark(publish: PublishButton) {
    val color = LocalContentColor.current
    when {
        publish.busy && publish.waiting -> CloudOffIcon(16.dp, color)
        publish.busy -> CircularProgressIndicator(Modifier.size(16.dp).testTag(TierDetailTestTags.PUBLISH_PROGRESS), color = color, strokeWidth = 2.dp)
        publish.done == UpdateDone.Updated -> CheckIcon(16.dp, color)
        else -> PublishingIcon(publish.kind, color)
    }
}

/** Whether an icon may stand before [labels]: in large type it would break a word in two, and then the word has the [room] alone. */
@Composable
private fun iconFits(labels: List<Int>, style: TextStyle, room: Dp): Boolean {
    if (room == Dp.Unspecified) return true
    val measurer = rememberTextMeasurer()
    val widest = labels.flatMap { stringResource(it).split(' ') }.maxOf { measurer.measure(it, style, maxLines = 1).size.width }
    return with(LocalDensity.current) { widest.toDp() } <= room
}

private fun PaddingValues.sides(): Dp = calculateLeftPadding(LayoutDirection.Ltr) + calculateRightPadding(LayoutDirection.Ltr)

private val UPDATE_WORDS = listOf(R.string.board_publish_update, R.string.board_updating, R.string.update_btn_updated, R.string.update_btn_up_to_date)

/** The one wording for publishing, in the bar and in the board's settings alike. */
fun publishLabel(kind: Publishing): Int = when (kind) {
    Publishing.Publish -> R.string.board_publish
    Publishing.Update -> R.string.board_publish_update
    Publishing.ShareRanking -> R.string.board_publish_ranking
}

fun sendingLabel(kind: Publishing): Int = if (kind == Publishing.Update) R.string.board_updating else R.string.board_publishing

@Composable
fun PublishingIcon(kind: Publishing, tint: Color, size: Dp = 18.dp) = when (kind) {
    Publishing.Publish -> PublishIcon(size, tint)
    Publishing.Update -> CloudUploadIcon(size, tint)
    Publishing.ShareRanking -> LeaderboardIcon(size, tint)
}

class ReaderHeaderActions(
    /** With its word, or the icon alone where there is no room for one. */
    val share: @Composable (worded: Boolean) -> Unit,
    val copy: @Composable () -> Unit,
    val emphasizeCopy: Boolean = false,
)

/** The publish button's room in the two-storey bar: back, Play's triangle, the overflow and their margins. */
val OWN_BAR_BESIDE_PUBLISH: Dp = 48.dp * 3 + 16.dp

/**
 * Play says its word only while Publish, or Share in its place, keeps its own
 * on one line beside it; on a narrow phone in a long language the triangle gives way.
 */
@Composable
private fun playKeepsItsWord(publish: PublishButton?, width: Dp, shareLink: Boolean): Boolean {
    if (publish == null && !shareLink) return true
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    fun wide(text: String): Dp = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
    val firstWidth = if (publish != null) {
        8.dp + (if (publish.narrow) 22.dp + 6.dp else 28.dp + 8.dp) + 18.dp + wide(stringResource(publish.label()))
    } else {
        8.dp + 28.dp + 18.dp + 6.dp + wide(stringResource(R.string.share_button))
    }
    val playWidth = 8.dp + 28.dp + 18.dp + 6.dp + wide(stringResource(R.string.tier_detail_content_description_play))
    return 8.dp + 48.dp * 2 + firstWidth + playWidth <= width
}

/**
 * A board on a phone held upright: a bar in two storeys. Above, back, Publish
 * and Play with their words and the overflow; below, the whole name and what
 * the board holds. One's own name is renamed by a tap as before; someone
 * else's ([onRenameList] null) is only read, with its section in the line
 * under it. Scrolling the rows folds the lower storey away and brings a short
 * title into the upper one, the standard exit-until-collapsed behaviour;
 * [state] is that behaviour's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnBoardTopBar(
    title: String,
    counts: String,
    state: TopAppBarState,
    onBack: () -> Unit,
    onMoreClick: () -> Unit,
    onRenameList: ((String) -> Unit)?,
    play: PlayButton?,
    publish: PublishButton?,
    moreTag: String? = null,
    /** Tapped at the end of [counts]: someone else's list's rankings. */
    countsLink: SubtitleLink? = null,
    /** In Publish's place: a published list while there is nothing to publish, or a copy of someone else's list. */
    share: ShareButton? = null,
    /** First in the overflow while neither the bar nor the tray has Share. */
    onShareFromMenu: (() -> Unit)? = null,
    readerActions: ReaderHeaderActions? = null,
    readerAuthor: (@Composable () -> Unit)? = null,
    expandedContentMaxHeight: Dp = Dp.Infinity,
    /** In place of [counts]. */
    countsLine: (@Composable () -> Unit)? = null,
    /** In the overflow button's place, which may be nothing. */
    overflow: (@Composable () -> Unit)? = null,
) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    val folded = state.collapsedFraction
    val reader = readerActions != null
    var editing by rememberSaveable { mutableStateOf(false) }
    // Folded or not, the name opens where it is whole, with the cursor at its end (Designer, rename brief 11.12).
    val startRename = onRenameList?.let {
        {
            state.heightOffset = 0f
            editing = true
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarRoom()
            .testTag(TierDetailTestTags.OWN_BAR),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val barWidth = maxWidth
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (readerActions == null) 56.dp else 48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backDescription },
            ) { BackIcon() }
            // The short title only once the long one is mostly gone; until then it would be said twice.
            val titleUp = folded > FOLDED_TITLE_FROM
            Box(Modifier.weight(1f).padding(start = if (readerActions == null) 4.dp else 12.dp, end = 4.dp)) {
                ScrollSpotOr(editing, MaterialTheme.typography.titleMedium) {
                    TopRowTitle(title, reader, folded, onRename = startRename)
                }
            }
            // With the title up the actions are icons, so it is the title that has the room.
            // A reader's Share stands beside Play below; folded, it is in the menu (Designer, reader brief 09.12).
            if (readerActions == null) {
                BarActions(publish, share, play, playWorded = playKeepsItsWord(publish, barWidth, share != null), iconsOnly = titleUp)
            }
            if (overflow != null) overflow() else BarOverflow(onShareFromMenu, startRename, onMoreClick, moreTag)
        }
        }
        FoldingStorey(state) {
            // Large type can stack all three reader actions. Keep the tiers in reach;
            // the expanded header's contents can be scrolled independently when needed.
            val expandedContent = if (expandedContentMaxHeight == Dp.Infinity) {
                Modifier
            } else {
                Modifier.heightIn(max = expandedContentMaxHeight).verticalScroll(rememberScrollState())
            }
            val inset = if (readerActions == null) 16.dp else 14.dp
            Column(Modifier.fillMaxWidth().then(expandedContent).padding(start = inset, end = inset, bottom = if (readerActions == null) 12.dp else 6.dp)) {
                val titleStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp)
                if (onRenameList != null) {
                    EditableListTitle(
                        title = title,
                        editing = editing,
                        onEditingChange = { editing = it },
                        onRename = onRenameList,
                        style = titleStyle,
                        modifier = Modifier.fillMaxWidth(),
                        wraps = true,
                        finishEditing = folded > FOLDED_TITLE_FROM,
                    )
                } else if (readerActions == null) {
                    Text(
                        text = title,
                        modifier = Modifier.fillMaxWidth().testTag(TierDetailTestTags.HEADER_TITLE),
                        style = titleStyle.saying(title),
                        maxLines = WRAPPED_TITLE_LINES,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (countsLine != null) countsLine() else Counts(counts, countsLink)
                readerAuthor?.invoke()
                if (readerActions != null) {
                    ReaderPlayAndCopy(play, readerActions)
                }
            }
        }
    }
}

@Composable
private fun BarOverflow(onShare: (() -> Unit)?, onRename: (() -> Unit)?, onMoreClick: () -> Unit, moreTag: String?) {
    val description = stringResource(ThemeR.string.tier_detail_content_description_more)
    if (onRename != null) {
        OwnBoardMenu(description, onShare, onRename = onRename, onSettings = onMoreClick)
    } else {
        IconButton(
            onClick = onMoreClick,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = description }
                .then(if (moreTag != null) Modifier.testTag(moreTag) else Modifier),
        ) { MoreIcon() }
    }
}

@Composable
private fun Counts(counts: String, link: SubtitleLink?) {
    if (link == null) {
        Text(
            text = counts,
            modifier = Modifier.padding(top = 2.dp).testTag(TierDetailTestTags.OWN_BAR_COUNTS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        CountsAndLink(counts, link)
    }
}

/** The counts, and after them the way to the rankings: a whole 48 dp target, not only its letters (reader brief 09.12). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountsAndLink(counts: String, link: SubtitleLink) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            text = counts + SUBTITLE_SEPARATOR,
            modifier = Modifier.testTag(TierDetailTestTags.OWN_BAR_COUNTS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = link.text,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = link.onClick)
                .wrapContentHeight()
                .testTag(TierDetailTestTags.OWN_BAR_RANKINGS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/** Play, the reader's own copy and Share in one line; where they do not fit, Play and Share, and the copy under them (Designer, 23.12). */
@Composable
private fun ReaderPlayAndCopy(play: PlayButton?, actions: ReaderHeaderActions) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp).offset(x = (-4).dp).testTag(TierDetailTestTags.READER_ACTIONS)) {
        val worded = play == null || playAndShareWidth() <= maxWidth
        Layout(
            contents = listOf(
                { play?.let { PlayAction(it, worded = true, primary = !actions.emphasizeCopy) } },
                { actions.share(worded) },
                { actions.copy() },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) { slots, constraints ->
            val loose = constraints.copy(minWidth = 0)
            val (first, share, copy) = slots.map { slot -> slot.firstOrNull()?.measure(loose) }
            val gap = ACTION_GAP.roundToPx()
            val wide = { placeable: Placeable? -> if (placeable == null) 0 else placeable.width + gap }
            val tall = { placeables: List<Placeable?> -> placeables.maxOf { it?.height ?: 0 } }
            val oneLine = wide(first) + wide(copy) + wide(share) - gap <= constraints.maxWidth
            val upper = tall(if (oneLine) listOf(first, copy, share) else listOf(first, share))
            layout(constraints.maxWidth, if (oneLine) upper else upper + tall(listOf(copy))) {
                first?.placeRelative(0, (upper - first.height) / 2)
                if (oneLine) {
                    copy?.placeRelative(wide(first), (upper - copy.height) / 2)
                    share?.placeRelative(wide(first) + wide(copy), (upper - share.height) / 2)
                } else {
                    share?.placeRelative(wide(first), (upper - share.height) / 2)
                    // Play has a margin of its own; the copy under it starts where Play is seen to.
                    copy?.placeRelative(if (first == null) 0 else PLAY_MARGIN.roundToPx(), upper)
                }
            }
        }
    }
}

/** Both buttons with their words, their icons and padding. */
@Composable
private fun playAndShareWidth(): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val words = listOf(R.string.tier_detail_content_description_play, R.string.share_button).sumOf { measurer.measure(stringResource(it), style, maxLines = 1).size.width }
    return with(density) { words.toDp() } + PLAY_AND_SHARE_CHROME + ACTION_GAP
}

private val ACTION_GAP = 4.dp
private val PLAY_MARGIN = 4.dp

/** Play: margins 8, padding 28, icon 18 and its gap 6. Share: padding 8, icon 18 and its gap 6. */
private val PLAY_AND_SHARE_CHROME = 92.dp

@Composable
private fun TopRowTitle(title: String, reader: Boolean, folded: Float, onRename: (() -> Unit)?) {
    if (reader) {
        Text(
            text = title,
            modifier = Modifier.testTag(TierDetailTestTags.HEADER_TITLE),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold).saying(title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else if (folded > FOLDED_TITLE_FROM) {
        val renameLabel = stringResource(R.string.tier_detail_content_description_edit_title)
        val unnamed = onRename != null && UntitledNames.isUntitled(title)
        Text(
            text = if (unnamed) stringResource(R.string.board_name_hint) else title,
            modifier = Modifier
                .fillMaxWidth()
                .saidAs(title.takeIf { unnamed })
                .heightIn(min = 48.dp)
                .then(if (onRename != null) Modifier.clickable(onClickLabel = renameLabel, onClick = onRename) else Modifier)
                .wrapContentHeight()
                .graphicsLayer { alpha = (folded - FOLDED_TITLE_FROM) / (1f - FOLDED_TITLE_FROM) }
                .testTag(TierDetailTestTags.FOLDED_TITLE),
            style = MaterialTheme.typography.titleMedium.saying(title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = nameColor(unnamed),
        )
    }
}

/** The word to name a list stands quieter than a name. */
@Composable
private fun nameColor(unnamed: Boolean) = if (unnamed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface

/** Read aloud as the [name] the list goes by, whatever stands in its place. */
private fun Modifier.saidAs(name: String?): Modifier =
    if (name.isNullOrBlank()) this else semantics { contentDescription = name }

internal const val FOLDED_TITLE_FROM = 0.5f

/** One's own board's overflow: Share where it stands nowhere else, Rename, then List settings (Designer, rename brief 11.12). */
@Composable
private fun OwnBoardMenu(description: String, onShare: (() -> Unit)?, onRename: () -> Unit, onSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = description },
        ) { MoreIcon() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onShare != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_button)) },
                    onClick = {
                        open = false
                        onShare()
                    },
                    modifier = Modifier.testTag(TierDetailTestTags.MENU_SHARE),
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.board_menu_rename)) },
                onClick = {
                    open = false
                    onRename()
                },
                modifier = Modifier.testTag(TierDetailTestTags.MENU_RENAME),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tier_list_settings_title)) },
                onClick = {
                    open = false
                    onSettings()
                },
                modifier = Modifier.testTag(TierDetailTestTags.MENU_SETTINGS),
            )
        }
    }
}

/** The lower storey, as tall as it is less what scrolling took, sliding up under the upper one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoldingStorey(state: TopAppBarState, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.clipToBounds()) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val full = placeable.height
        val limit = -full.toFloat()
        if (state.heightOffsetLimit != limit) {
            // The Save action can wrap onto a new line after the first Community edit.
            // Preserve the visible height of a folded or partially folded header.
            val visibleBefore = state.heightOffset - state.heightOffsetLimit
            val wasFolding = state.heightOffset < 0f
            state.heightOffsetLimit = limit
            if (wasFolding) state.heightOffset = limit + visibleBefore
        }
        val shown = (full + state.heightOffset).roundToInt().coerceIn(0, full)
        layout(placeable.width, shown) { if (shown > 0) placeable.place(0, shown - full) }
    }
}

/**
 * "No cards yet" on an empty board, "12 cards" when every card is placed, "12 cards · 5 placed" when some are, "1 card · nothing placed yet" when none.
 * With [play] still short of cards, "2 cards · Play from 3 cards": the minimum seen before Play is tapped (Codex AD23).
 */
@Composable
fun boardCounts(list: TierList, play: PlayButton? = null): String {
    val cards = list.tiers.sumOf { it.items.size }
    if (cards == 0) return stringResource(R.string.board_no_cards)
    val placed = list.tiers.filterNot { it.isPool }.sumOf { it.items.size }
    val all = pluralStringResource(R.plurals.board_cards_count, cards, cards)
    if (play != null && !play.enabled) {
        return stringResource(R.string.board_header_counts, all, pluralStringResource(R.plurals.tier_detail_play_from, PLAY_MIN_CARDS, PLAY_MIN_CARDS))
    }
    if (cards > 0 && placed == cards) return all
    val done = if (placed == 0) stringResource(R.string.board_nothing_placed) else pluralStringResource(R.plurals.board_cards_placed, placed, placed)
    return stringResource(R.string.board_header_counts, all, done)
}

@Composable
private fun EditableListTitle(
    title: String,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
    /** The whole name on as many lines as it takes, as the two-storey bar shows it. */
    wraps: Boolean = false,
    finishEditing: Boolean = false,
) {
    if (editing) {
        var fieldValue by remember {
            val name = nameToEdit(title)
            mutableStateOf(TextFieldValue(text = name, selection = TextRange(name.length)))
        }
        var hasFocused by remember { mutableStateOf(false) }
        // Done closes the field, and its focus leaves after: one rename, not two.
        var committed by remember { mutableStateOf(false) }
        val focusRequester = remember { FocusRequester() }

        fun commit() {
            if (committed) return
            committed = true
            val trimmed = fieldValue.text.trim()
            if (trimmed.isNotEmpty()) onRename(trimmed)
            onEditingChange(false)
        }

        // Scrolling the editor out of view does not move keyboard focus.
        LaunchedEffect(finishEditing) { if (finishEditing) commit() }

        // Going to the background moves no focus: keep what is typed so far, in case
        // the app is closed there (seen on a fresh list, 26.11.2026). The field stays open.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
            val draft = fieldValue.text.trim()
            if (draft.isNotEmpty() && draft != title) onRename(draft)
        }

        BasicTextField(
            value = fieldValue,
            onValueChange = { newValue ->
                val shrinking = newValue.text.length < fieldValue.text.length
                if (shrinking || newValue.text.length <= TITLE_MAX_LENGTH) fieldValue = newValue
            },
            modifier = modifier
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) hasFocused = true else if (hasFocused) commit()
                }
                .testTag(TierDetailTestTags.HEADER_TITLE),
            textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface).saying(fieldValue.text),
            singleLine = !wraps,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            decorationBox = { field -> NameField(title, typed = fieldValue.text, style = style, field = field) },
        )

        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    } else {
        NameToTap(title, style, maxLines = if (wraps) WRAPPED_TITLE_LINES else 1, onTap = { onEditingChange(true) }, modifier = modifier)
    }
}

/** A list nobody has named yet opens an empty field: there is no name to wipe first. */
private fun nameToEdit(title: String): String = if (UntitledNames.isUntitled(title)) "" else title

/** The field for a name; on a list with none it asks for one until something is typed. */
@Composable
private fun NameField(title: String, typed: String, style: TextStyle, field: @Composable () -> Unit) {
    Box {
        if (typed.isEmpty() && UntitledNames.isUntitled(title)) Text(stringResource(R.string.board_name_hint), style = style, color = nameColor(unnamed = true))
        field()
    }
}

/** The name, or the word to give one, which a tap opens for writing. */
@Composable
private fun NameToTap(title: String, style: TextStyle, maxLines: Int, onTap: () -> Unit, modifier: Modifier) {
    val unnamed = UntitledNames.isUntitled(title)
    val renameLabel = stringResource(R.string.tier_detail_content_description_edit_title)
    Text(
        text = if (unnamed) stringResource(R.string.board_name_hint) else title,
        modifier = modifier
            .saidAs(title.takeIf { unnamed })
            .clickable(onClickLabel = renameLabel) { onTap() }
            .testTag(TierDetailTestTags.HEADER_TITLE),
        style = style.saying(title),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = nameColor(unnamed),
    )
}

private const val WRAPPED_TITLE_LINES = 3
