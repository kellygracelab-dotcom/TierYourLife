package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalCardDrawn
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalTileShimmer
import com.artiuillab.tieryourlife.feature.tier.board.components.cardsInShownOrder
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.LocalCardsStay
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPictureTap
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.PictureViewer
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.rememberLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberCardPicturesAhead
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberTileReveal
import com.artiuillab.tieryourlife.feature.tier.board.components.rememberTileShimmer
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BoardFastScroll
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OwnBoardTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ProvideTextCardFitters
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ProvideTextCardRoom
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderWideBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WideReaderHeader
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WrappedCards
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What stands around a board that is only looked at. */
class ShownBoardFrame(
    /** Under the title; null until it is known. */
    val byline: ShownByline?,
    val onBack: () -> Unit,
    /** With its word, or the icon alone where there is no room for one. */
    val share: @Composable (worded: Boolean) -> Unit,
    /** The overflow button and what it opens; null where it would open nothing. */
    val overflow: (@Composable () -> Unit)? = null,
    /** The page's one button: under the board on a phone held upright, among the bar's actions elsewhere. */
    val action: (@Composable (Modifier) -> Unit)? = null,
    /** Said after the last card. */
    val footer: (@Composable () -> Unit)? = null,
)

/**
 * Somebody's placing of a list, sent as a link (Designer, 26.12): the tiers, the cards in none of them as one more block
 * under the last, and nothing to move. A tap opens a card's picture.
 */
@Composable
fun ShownBoardPage(list: TierList, frame: ShownBoardFrame, modifier: Modifier = Modifier) {
    var viewing by rememberSaveable { mutableStateOf<Long?>(null) }
    val largePictures = rememberLargePictures()
    BoxWithConstraints(modifier.fillMaxSize().testTag(TierDetailTestTags.SHOWN_BOARD)) {
        val shape = ShownShape.of(maxWidth > maxHeight, short = WindowShape.isShort(maxHeight), wide = maxWidth >= WindowShape.MediumFrom)
        val rowDensity = TierRowDensity.of(short = shape == ShownShape.Short, poolBeside = false, width = maxWidth)
        val tile = DpSize(rowDensity.tileWidth, rowDensity.tileHeight)
        val drawn = rememberCardPicturesAhead(list.id, remember(list, tile) { cardsInShownOrder(list, tile, tile) })
        val reveal = rememberTileReveal(list.id)
        val anyWaiting by remember(reveal) { derivedStateOf { reveal.waiting > 0 } }
        CompositionLocalProvider(
            LocalTierRowDensity provides rowDensity,
            LocalCardsStay provides true,
            LocalCardDrawn provides drawn,
            LocalNetworkReturns provides rememberNetworkReturns(),
            LocalTileReveal provides reveal,
            LocalTileShimmer provides rememberTileShimmer(running = anyWaiting),
            LocalPictureTap provides { viewing = it },
            LocalLargePictures provides largePictures,
        ) {
            ProvideTextCardFitters {
                ShownBoardLayout(list.title, frame, shape) { underBoard, scroll -> ShownRows(list, footWithIgdb(list, frame.footer), underBoard, scroll) }
            }
            viewing?.let { PictureViewer(list, it, onClose = { viewing = null }) }
        }
    }
}

private enum class ShownShape {
    /** A phone held upright: the title over two storeys, the button under the board. */
    Tall,

    /** A phone held sideways: one low bar with everything in it. */
    Short,

    /** A tablet or an open fold. */
    Wide,
    ;

    companion object {
        fun of(sideways: Boolean, short: Boolean, wide: Boolean) = when {
            short && sideways -> Short
            wide -> Wide
            else -> Tall
        }
    }
}

/** The page while nothing is known of it but its address: the same bar, so that the board arrives in its place. */
@Composable
fun ShownBoardArriving(frame: ShownBoardFrame, modifier: Modifier = Modifier, rows: @Composable (TierRowDensity) -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val shape = ShownShape.of(maxWidth > maxHeight, short = WindowShape.isShort(maxHeight), wide = maxWidth >= WindowShape.MediumFrom)
        val rowDensity = TierRowDensity.of(short = shape == ShownShape.Short, poolBeside = false, width = maxWidth)
        ShownBoardLayout("", frame, shape) { _, _ ->
            Column(
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(rowDensity.rowGap),
            ) { rows(rowDensity) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShownBoardLayout(
    title: String,
    frame: ShownBoardFrame,
    shape: ShownShape,
    board: @Composable (underBoard: Boolean, scroll: Modifier) -> Unit,
) {
    val bar = rememberTopAppBarState()
    val folding = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(state = bar)
    val foot = frame.action?.takeIf { shape == ShownShape.Tall }
    Column(Modifier.fillMaxSize()) {
        when (shape) {
            ShownShape.Tall -> OwnBoardTopBar(
                title = title,
                counts = "",
                state = bar,
                onBack = frame.onBack,
                onMoreClick = {},
                onRenameList = null,
                play = null,
                publish = null,
                readerActions = ReaderHeaderActions(share = frame.share, copy = {}),
                countsLine = { Byline(frame.byline, MaterialTheme.typography.bodyMedium, twoLines = true, Modifier.padding(top = 2.dp)) },
                overflow = { frame.overflow?.invoke() },
            )
            ShownShape.Short -> TierScreenTopBar(
                title = title,
                onBack = frame.onBack,
                readOnly = true,
                compact = true,
                trailing = { ShortBarEnd(frame) },
                spanWindow = true,
                subline = { Byline(frame.byline, MaterialTheme.typography.bodySmall, twoLines = false) },
            )
            ShownShape.Wide -> ReaderWideBar(
                title = title,
                header = WideReaderHeader(subline = { Byline(frame.byline, MaterialTheme.typography.bodySmall, twoLines = false) }),
                actions = ReaderHeaderActions(share = frame.share, copy = { frame.action?.invoke(Modifier) }),
                play = null,
                onBack = frame.onBack,
                onMoreClick = {},
                overflow = { frame.overflow?.invoke() },
            )
        }
        CenteredContent(max = ContentWidth.Board, modifier = Modifier.weight(1f)) {
            board(foot != null, if (shape == ShownShape.Tall) Modifier.nestedScroll(folding.nestedScrollConnection) else Modifier)
        }
        if (foot != null) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                foot(Modifier.fillMaxWidth().heightIn(min = 48.dp))
            }
        }
    }
}

@Composable
private fun RowScope.ShortBarEnd(frame: ShownBoardFrame) {
    frame.share(false)
    frame.action?.invoke(Modifier.padding(horizontal = 4.dp))
    if (frame.overflow == null) Spacer(Modifier.width(4.dp)) else frame.overflow.invoke()
}

@Composable
private fun Byline(line: ShownByline?, style: TextStyle, twoLines: Boolean, modifier: Modifier = Modifier) {
    if (line == null) BylineGhost(style, modifier) else BylineText(line, style, twoLines, modifier)
}

@Composable
private fun ShownRows(list: TierList, footer: (@Composable () -> Unit)?, underBoard: Boolean, modifier: Modifier) {
    val (pools, ranked) = remember(list) { list.tiers.partition { it.isPool } }
    val left = pools.firstOrNull()?.takeIf { it.items.isNotEmpty() }
    val rows = rememberLazyListState()
    // The rows are drawn by the board's own, which reports itself to a drag that never comes here.
    val still = remember { TierDragController() }
    val padding = if (underBoard) {
        PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    } else {
        systemBarsContentPadding(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 12.dp)
    }
    val tierIds = remember(ranked) { ranked.map { it.id } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rows,
            modifier = modifier.fillMaxSize().testTag(TierDetailTestTags.TIER_LIST),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(LocalTierRowDensity.current.rowGap),
        ) {
            itemsIndexed(ranked, key = { _, tier -> tier.id }) { index, tier ->
                TierRow(
                    tier = tier,
                    displayMode = list.displayMode,
                    dragController = still,
                    rankedTierIds = tierIds,
                    onMoveItem = { _, _, _ -> },
                    onDeleteItem = {},
                    onReorderTiers = {},
                    onDeleteTier = {},
                    listState = rows,
                    itemIndex = index,
                )
            }
            if (left != null) {
                item(key = LEFT_TITLE) {
                    Text(
                        text = stringResource(R.string.tier_detail_pool_count, left.items.size),
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item(key = LEFT_CARDS) { LeftCards(left, still, rows, ranked.size + 1) }
            }
            if (footer != null) item { footer() }
        }
        BoardFastScroll(rows, ranked, list.displayMode, padding)
    }
}

/** The cards in no tier, in lines as a tier's own. */
@Composable
private fun LeftCards(left: Tier, still: TierDragController, rows: LazyListState, itemIndex: Int) {
    val density = LocalTierRowDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(density.padding)
            .testTag(TierDetailTestTags.tierItems(left.id)),
    ) {
        val width = with(LocalDensity.current) { maxWidth.roundToPx() }
        ProvideTextCardRoom(left.items, density.tileWidth, density.tileHeight, density.gap) {
            WrappedCards(
                tier = left,
                rowDensity = density,
                widthPx = width,
                dragController = still,
                onMoveItem = { _, _, _ -> },
                onDeleteItem = {},
                onDoubleTap = {},
                listState = rows,
                itemIndex = itemIndex,
                hint = null,
                slotContent = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val LEFT_TITLE = "left-title"
private const val LEFT_CARDS = "left-cards"
