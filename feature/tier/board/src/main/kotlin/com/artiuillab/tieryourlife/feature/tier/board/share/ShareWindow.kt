package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.content.res.Resources
import android.util.Size
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.LeaderboardIcon
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.shared
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.WholeScreenPicture
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlin.math.roundToInt

/** What Share offers beside the picture: whose list it is, and whether it is out. */
sealed interface ShareBeside {
    /** A list that is out; [note] is what whoever gets the link will see. */
    class TheList(val note: String, val onShare: () -> Unit) : ShareBeside

    /** A copy of someone else's list: the link is to this person's own rows, and the list's own stands below. */
    class MyRanking(
        val ownLink: OwnLinkActions?,
        val onShareOriginal: () -> Unit,
        /** Null where the rows are in the Rankings already, or cannot be from here. */
        val onShowInRankings: (() -> Unit)?,
    ) : ShareBeside

    /** One's own list, not out: [onPublish] opens the publish window; null where there is not enough to publish. */
    class NotOut(val onPublish: (() -> Unit)?, val enabled: Boolean = true) : ShareBeside
}

/**
 * Share, the same window for every list (Designer, 01.01.2027): the picture at once, whole or short, and the link
 * beside it. Nobody has to publish to send the picture. [mine] is false for somebody else's rows, and [ownName] is
 * then their author's.
 */
@Composable
fun ShareWindow(list: TierList, beside: ShareBeside, onDone: () -> Unit, ownName: String? = null, mine: Boolean = true) {
    val ranked = list.tiers.filterNot { it.isPool }.sumOf { it.items.size }
    val tile = boardTile()
    AdaptiveSheet(onDismiss = onDone, maxHeight = 760.dp, modifier = Modifier.testTag(ShareTestTags.SHEET)) {
        if (ranked > 0) {
            PictureAndLink(list, ranked, beside, tile, ownName, mine, onDone)
        } else {
            OnlyTheLink(beside, onDone)
        }
    }
}

/** With nothing ranked there is no picture to send. */
@Composable
private fun OnlyTheLink(beside: ShareBeside, onDone: () -> Unit) {
    val (note, share) = when (beside) {
        is ShareBeside.TheList -> beside.note to beside.onShare
        is ShareBeside.MyRanking -> stringResource(R.string.share_link_sub) to beside.onShareOriginal
        is ShareBeside.NotOut -> {
            LaunchedEffect(Unit) { onDone() }
            return
        }
    }
    Column(Modifier.padding(bottom = 12.dp).navigationBarsPadding()) {
        Title(R.string.share_unranked_title)
        LinkToTheList(note) {
            share()
            onDone()
        }
    }
}

@Composable
private fun ColumnScope.PictureAndLink(list: TierList, ranked: Int, beside: ShareBeside, tile: Size, ownName: String?, mine: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val usage = LocalUsage.current
    val offersShort = ranked in WholeLayout.ONLY_WHOLE + 1..WholeLayout.MOST_CARDS
    var short by rememberSaveable { mutableStateOf(false) }
    var onWholeScreen by rememberSaveable { mutableStateOf(false) }
    val drawing = rememberDrawing(list, ownName, whole = ranked <= WholeLayout.MOST_CARDS && !(offersShort && short), tile)
    val link = when (beside) {
        is ShareBeside.TheList -> LinkOffer(beside.note, onShare = {
            beside.onShare()
            onDone()
        })
        is ShareBeside.MyRanking -> beside.ownLink?.let { rememberOwnLinkOffer(list, it, onDone) }
        is ShareBeside.NotOut -> null
    }
    val sendImage = {
        drawing.ready?.let { uri ->
            if (sendPicture(context, uri, captionFor(resources, list, mine))) usage.pictureShared(beside) else sayFailed(context, resources)
            onDone()
        }
        Unit
    }

    val widest = remember(list, ranked) { widestOf(list, ranked) }
    PictureTakesWhatIsLeft(
        widest,
        above = { Title(if (mine) R.string.share_ranking_title else R.string.share_unranked_title) },
        picture = { SharedPicture(drawing, list.title, onOpen = { onWholeScreen = true }, Modifier.padding(horizontal = SIDE)) },
    ) {
        Column(Modifier.padding(start = SIDE, end = SIDE, top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (offersShort) WholeOrShort(short, onShort = { short = it })
            val notOut = beside as? ShareBeside.NotOut
            ShareButtons(
                stacked = notOut != null,
                image = { ShareImageButton(enabled = drawing.ready != null, onClick = sendImage) },
                link = {
                    if (link != null) ShareLinkButton(link)
                    notOut?.onPublish?.let { publish ->
                        PublishForLinkButton(notOut.enabled) {
                            usage.count(UsageFeature.SharePublish)
                            onDone()
                            publish()
                        }
                    }
                },
            )
            LineUnderButtons(lineOf(link, beside), refused = link?.refused == true, drawing)
        }
        if (beside is ShareBeside.MyRanking) RestOfMyRanking(beside, onDone)
    }

    val preview = drawing.preview
    if (onWholeScreen && preview != null) WholeScreenPicture(preview, list.title, onClose = { onWholeScreen = false })
}

/** Width to height of the wider of the pictures [list] has: both stand in the same room. */
private fun widestOf(list: TierList, ranked: Int): Float {
    val short = BoardPicture.WIDTH / BoardPicture.HEIGHT.toFloat()
    if (ranked > WholeLayout.MOST_CARDS) return short
    val whole = WholeLayout.WIDTH / WholePicture.heightOf(list).toFloat()
    return if (ranked > WholeLayout.ONLY_WHOLE) maxOf(short, whole) else whole
}

/** What can be done with a ranking of someone else's list besides sending it. */
@Composable
private fun RestOfMyRanking(beside: ShareBeside.MyRanking, onDone: () -> Unit) {
    HorizontalDivider(Modifier.padding(start = SIDE, end = SIDE, top = 12.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    LinkToTheList(stringResource(R.string.original_link_sub)) {
        beside.onShareOriginal()
        onDone()
    }
    beside.onShowInRankings?.let { show ->
        val icon = @Composable { LeaderboardIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
        ShareRow(icon, stringResource(R.string.board_publish_ranking), stringResource(R.string.share_rankings_sub), ShareTestTags.SHOW_IN_RANKINGS) {
            onDone()
            show()
        }
    }
    beside.ownLink?.let { TurnOffLinkRow(it) }
}

@Composable
private fun LinkToTheList(note: String, onClick: () -> Unit) = ShareRow(
    icon = { FormatListNumberedIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
    title = stringResource(R.string.original_link),
    subtitle = note,
    tag = ShareTestTags.ORIGINAL_LINK,
    onClick = onClick,
)

@Composable
private fun Title(words: Int) = Text(
    stringResource(words),
    // In the middle of a wide window there is no handle above it.
    modifier = Modifier.padding(start = SIDE, end = SIDE, top = if (currentWindowShape.hasRail) 24.dp else 0.dp, bottom = 12.dp),
    style = MaterialTheme.typography.titleLarge,
    color = MaterialTheme.colorScheme.onSurface,
)

@Composable
private fun lineOf(link: LinkOffer?, beside: ShareBeside): Line? = when {
    link != null -> Line(link.note, toEveryone = false)
    beside is ShareBeside.NotOut && beside.onPublish != null -> Line(stringResource(R.string.share_publish_sub), toEveryone = true)
    else -> null
}

private fun Usage.pictureShared(beside: ShareBeside) {
    shared(UsageFeature.ShareImage)
    if (beside is ShareBeside.NotOut) count(UsageFeature.ShareImageUnpublished)
}

internal fun sayFailed(context: Context, resources: Resources) =
    Toast.makeText(context, resources.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()

/** A card on the board behind, in pixels: the copy of a picture asked for at this size is the one the phone has. */
@Composable
private fun boardTile(): Size {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    return remember(window, density) {
        with(density) {
            val width = window.width.toDp()
            val height = window.height.toDp()
            val short = WindowShape.isShort(height)
            val rows = TierRowDensity.of(short, poolBeside = short || (width >= WindowShape.WideFrom && width > height), width)
            Size(rows.tileWidth.toPx().roundToInt(), rows.tileHeight.toPx().roundToInt())
        }
    }
}

internal val SIDE = 20.dp
