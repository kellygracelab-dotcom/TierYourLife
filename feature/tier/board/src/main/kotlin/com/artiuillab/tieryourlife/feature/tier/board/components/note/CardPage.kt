@file:OptIn(ExperimentalLayoutApi::class)

package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.FullScreenTask
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.launch
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** The page of the card [CardScreens.page] names, over the board it stands on and over whatever is beside that. */
@Composable
internal fun BoxScope.CardPageLayer(list: TierList, words: CardWords, screens: CardScreens, thoughts: Thoughts? = null) =
    PageLayer(screens) { CardPage(list, it, words, screens, thoughts) }

@Composable
internal fun BoxScope.PageLayer(screens: CardScreens, page: @Composable (Long) -> Unit) {
    val open = screens.page.value
    var last by remember { mutableStateOf(open) }
    if (open != null) last = open
    AnimatedVisibility(
        visible = open != null,
        modifier = Modifier.matchParentSize(),
        enter = fadeIn(tween(FADE_MILLIS)),
        exit = fadeOut(tween(FADE_MILLIS)),
    ) { last?.let { page(it) } }
}

/**
 * A card with what the person wrote about it (Designer, 02.01). Read, it has the picture, the name and the words, and
 * the list's other cards a swipe or an arrow away; the keyboard comes only for a tap on the words, which are then written
 * on a page of their own look. Under the words it says who reads them.
 */
@Composable
internal fun CardPage(list: TierList, openedId: Long, words: CardWords, screens: CardScreens, thoughts: Thoughts? = null) {
    val cards = remember(list) { list.placedCards() }
    val at = cards.indexOfFirst { it.item.id == openedId }
    val close = { screens.page.value = null }
    if (at < 0) {
        // The card went while its page was open.
        LaunchedEffect(openedId) { close() }
        return
    }
    FullScreenTask()
    val shown = cards[at]
    val field = words.of(shown.item)
    var writing by screens.writing
    BackHandler(onBack = close)
    Surface(Modifier.fillMaxSize().testTag(TierDetailTestTags.CARD_PAGE), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val room = PageRoom(maxWidth, maxHeight)
            AnimatedContent(
                targetState = writing,
                transitionSpec = { fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS)) },
                label = "reading and writing",
            ) { written ->
                if (written) {
                    WritingPage(shown.item, field, short = room.short, who = whoReads(list, shown.item, field.value.text, thoughts), onDone = { writing = false })
                } else {
                    ReadingPage(
                        cards, at,
                        PageCalls(
                            onShown = { id -> if (!screens.writing.value) screens.page.value = id },
                            onBack = close,
                        ) { card -> DetailsButton { screens.details.value = card.id } },
                    ) { card ->
                        OwnCard(card, list, words.of(card.item), room, thoughts, onPicture = { screens.picture.value = it }) { offset ->
                            field.cursorAt(offset)
                            writing = true
                        }
                    }
                }
            }
            FailedToKeep(field, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** [onWrite]: where in the words the finger came down. */
@Composable
private fun OwnCard(
    card: PlacedCard,
    list: TierList,
    field: NoteField,
    room: PageRoom,
    thoughts: Thoughts?,
    onPicture: (Long) -> Unit,
    onWrite: (offset: Int) -> Unit,
) {
    val text = field.value.text
    val look = NoteLook.of(text)
    ReadCard(card, list.title, look, room, onPicture) { centred ->
        Column {
            NoteWords(card.item, text, look, centred, onWrite)
            whoReads(list, card.item, text, thoughts)?.let { WhoReadsLine(it, card.item, thoughts?.calls, centred, Modifier.padding(top = ABOVE_READERS)) }
        }
    }
}

internal class PageCalls(
    val onShown: (Long) -> Unit,
    val onBack: () -> Unit,
    /** At the end of the bar, for the card on the page. */
    val more: @Composable (TierItem) -> Unit,
)

@Composable
internal fun ReadingPage(cards: List<PlacedCard>, at: Int, calls: PageCalls, page: @Composable (PlacedCard) -> Unit) {
    val pager = rememberPagerState(initialPage = at) { cards.size }
    val scope = rememberCoroutineScope()
    val leaf: (Int) -> Unit = { by -> scope.launch { pager.animateScrollToPage((pager.targetPage + by).coerceIn(cards.indices)) } }
    val order = remember(cards) { cards.map { it.item.id } }
    val opened by rememberUpdatedState(cards[at].item.id)
    val onShown by rememberUpdatedState(calls.onShown)
    LaunchedEffect(order) {
        // Moved on the board from its own sheet, the card keeps its page.
        val now = order.indexOf(opened)
        if (now >= 0 && now != pager.currentPage) pager.scrollToPage(now)
        snapshotFlow { pager.settledPage }.collect { page -> order.getOrNull(page)?.let(onShown) }
    }
    val current = cards.getOrElse(pager.currentPage) { cards[at] }
    Column(Modifier.fillMaxSize().pageGround(current).statusBarRoom()) {
        ReadingBar(
            hasPrevious = pager.currentPage > 0,
            hasNext = pager.currentPage < cards.lastIndex,
            onLeaf = leaf,
            onBack = calls.onBack,
            more = { calls.more(current.item) },
        )
        HorizontalPager(pager, Modifier.fillMaxSize().reachingUp(UNDER_BAR), key = { order.getOrElse(it) { _ -> it } }, verticalAlignment = Alignment.Top) { at ->
            cards.getOrNull(at)?.let { card -> page(card) }
        }
    }
}

/** Taller by [more] at the top, under the bar's empty edge: a picture's shadow is not cut off there. */
private fun Modifier.reachingUp(more: Dp) = layout { measurable, constraints ->
    val up = more.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + up, maxHeight = constraints.maxHeight + up))
    layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
}

@Composable
private fun ReadingBar(hasPrevious: Boolean, hasNext: Boolean, onLeaf: (Int) -> Unit, onBack: () -> Unit, more: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val back = stringResource(ThemeR.string.tier_detail_content_description_back)
        IconButton(onBack, Modifier.semantics { contentDescription = back }.testTag(TierDetailTestTags.CARD_PAGE_BACK)) { BackIcon() }
        Spacer(Modifier.weight(1f))
        LeafButton(stringResource(R.string.card_page_previous), TierDetailTestTags.CARD_PAGE_PREVIOUS, back = true, hasPrevious) { onLeaf(-1) }
        LeafButton(stringResource(R.string.card_page_next), TierDetailTestTags.CARD_PAGE_NEXT, back = false, hasNext) { onLeaf(1) }
        more()
    }
}

@Composable
private fun DetailsButton(onClick: () -> Unit) {
    val details = stringResource(R.string.tier_detail_card_details)
    IconButton(onClick, Modifier.semantics { contentDescription = details }.testTag(TierDetailTestTags.CARD_PAGE_MORE)) { MoreIcon() }
}

@Composable
private fun LeafButton(description: String, tag: String, back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = description }.testTag(tag), enabled = enabled) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Box(if (back) Modifier.rotate(HALF_TURN) else Modifier) { ChevronRightIcon(24.dp, if (enabled) color else color.copy(alpha = DISABLED_ALPHA)) }
    }
}

/** The picture's own colour from the top of the page, gone before its middle; of a picture without one, the tier's. */
@Composable
private fun Modifier.pageGround(card: PlacedCard): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val picture by pictureColour(card.item.imageUrl)
    val own = if (card.tier.isPool) MaterialTheme.colorScheme.primary else tierRowColors(card.tier.colorLight, card.tier.colorDark).band
    val wanted = if (picture.read) (picture.colour ?: own).copy(alpha = GROUND_STRENGTH).compositeOver(surface) else surface
    val ground by animateColorAsState(wanted, tween(FADE_MILLIS), label = "page ground")
    return drawBehind {
        val end = GROUND_END.toPx()
        val full = (size.height / 4 / end).coerceIn(0f, GROUND_FULL_MOST)
        drawRect(Brush.verticalGradient(0f to ground, full to ground, 1f to ground.copy(alpha = 0f), endY = end))
    }
}

@Composable
private fun FailedToKeep(field: NoteField, modifier: Modifier) {
    val host = remember { SnackbarHostState() }
    val failed = stringResource(ThemeR.string.snack_action_failed)
    val before = remember(field) { field.failures }
    LaunchedEffect(field, field.failures) { if (field.failures > before) host.showSnackbar(failed) }
    SnackbarHost(host, modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)))
}

internal const val FADE_MILLIS = 200

/** The line's words stand 18 under the text: the rest is the height of its button. */
private val ABOVE_READERS = 4.dp
internal val BAR_HEIGHT = 56.dp

/** What of the bar's height is free under its icons. */
internal val UNDER_BAR = 16.dp
private const val HALF_TURN = 180f
private const val DISABLED_ALPHA = 0.38f
private const val GROUND_STRENGTH = 0.24f
private const val GROUND_FULL_MOST = 0.95f
private val GROUND_END = 420.dp
