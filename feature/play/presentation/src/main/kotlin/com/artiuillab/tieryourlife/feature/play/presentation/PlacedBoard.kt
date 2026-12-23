package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.play.domain.EDGE_CARDS
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.droppedCards
import com.artiuillab.tieryourlife.feature.play.domain.duels
import com.artiuillab.tieryourlife.feature.play.domain.edgeDuels
import com.artiuillab.tieryourlife.feature.play.domain.estimatedMinutes
import com.artiuillab.tieryourlife.feature.play.domain.placeDuels
import com.artiuillab.tieryourlife.feature.play.domain.placedTiers
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What a board already placed is offered before a new game (design brief of 22.12, picture 9). */
@Immutable
data class PlacedOffer(
    val placed: Int,
    /** Cards waiting in Cards left; none, and only the edges are offered. */
    val fresh: Int,
    val placeDuels: Int,
    val edgeDuels: Int,
)

/** The games that leave the board as it is, but for a few cards. */
internal val GameKind.keepsBoard: Boolean get() = this == GameKind.Place || this == GameKind.Edges

private val TierList.filled: List<Tier> get() = tiers.filter { !it.isPool && it.items.isNotEmpty() }
private val TierList.waiting: List<TierItem> get() = tiers.filter { it.isPool }.flatMap { it.items }

/** Null for a board not placed yet: fewer than two tiers with cards, or more cards waiting than placed. */
internal fun placedOffer(board: TierList): PlacedOffer? {
    val filled = board.filled
    val placed = filled.sumOf { it.items.size }
    val fresh = board.waiting.size
    if (filled.size < 2 || fresh > placed) return null
    return PlacedOffer(placed, fresh, placeDuels = fresh * placeDuels(filled.size), edgeDuels = edgeDuels(edgeCards(board).map { it.size }))
}

/** The new cards, then each filled tier's lowest one, which they are measured by. */
internal fun placePlan(board: TierList): Pair<GamePlan, List<Long>> {
    val filled = board.filled
    return GamePlan(into = filled.map { it.id }) to (board.waiting + filled.map { it.items.last() }).map { it.id }
}

/** The cards at the tiers' edges, and how many are each tier's. */
internal fun edgesPlan(board: TierList): Pair<GamePlan, List<Long>> {
    val edges = edgeCards(board)
    return GamePlan(into = board.filled.map { it.id }, groups = edges.map { it.size }) to edges.flatten().map { it.id }
}

/** Up to two cards at each end of a tier; the first has only a lower edge and the last only an upper one. */
private fun edgeCards(board: TierList): List<List<TierItem>> {
    val filled = board.filled
    return filled.mapIndexed { at, tier ->
        val upper = if (at > 0) tier.items.take(EDGE_CARDS) else emptyList()
        val lower = if (at < filled.lastIndex) tier.items.takeLast(EDGE_CARDS) else emptyList()
        (upper + lower).distinctBy { it.id }
    }
}

/** Each tier the game touches, whole and in its new order: the other cards keep their places. */
internal fun placedResult(session: Session, intoMine: Boolean): ResultState {
    val game = session.game
    val board = session.board.tiers.associateBy { it.id }
    val tiers = game.into.orEmpty().mapNotNull(board::get)
    val moves = if (game.spec.kind == GameKind.Place) newPlaces(session) else drops(session)
    val moved = moves.map { it.card }.toSet()
    val rows = tiers.mapIndexed { at, tier -> arrive(tier.items.filterNot { it.id in moved }, moves.filter { it.tier == at }, session) }
    return ResultState(
        kind = game.spec.kind,
        duels = game.history.duels().size,
        tiers = tiers.zip(rows) { tier, cards -> resultTier(tier, cards.map { ResultCard(it, dashed = false) }) },
        dashed = 0,
        thin = false,
        refineDuels = 0,
        intoMine = intoMine,
        moved = moved.size,
    )
}

/** A card going to the tier at [tier] of the game's: above [above], or below every one of [below]; last when it has neither. */
private class Arrival(val card: Long, val tier: Int, val above: Long? = null, val below: List<Long> = emptyList())

/** A new card goes just above the lowest one of its tier, which it beat; in the lowest tier, which it beat nobody of, it goes last. */
private fun newPlaces(session: Session): List<Arrival> {
    val game = session.game
    val places = placedTiers(game.spec, game.history)
    return places.withIndex().mapNotNull { (card, tier) ->
        tier?.let { Arrival(game.ids[card], it, above = game.ids[places.size + it].takeIf { _ -> tier < game.into.orEmpty().lastIndex }) }
    }
}

/** A card that lost its edge goes right under the cards it lost to. */
private fun drops(session: Session): List<Arrival> {
    val game = session.game
    val starts = game.spec.groups.orEmpty().runningFold(0, Int::plus)
    return droppedCards(game.spec, game.history).map { card ->
        val tier = starts.indexOfLast { it <= card } + 1
        val rivals = (starts[tier] until minOf(starts[tier] + EDGE_CARDS, starts[tier + 1])).map { game.ids[it] }
        Arrival(game.ids[card], tier, below = rivals)
    }
}

private fun arrive(staying: List<TierItem>, moves: List<Arrival>, session: Session): List<TierItem> {
    val row = staying.toMutableList()
    moves.forEach { move ->
        val above = row.indexOfFirst { it.id == move.above }
        val at = when {
            above >= 0 -> above
            move.below.isNotEmpty() -> row.indexOfLast { it.id in move.below } + 1
            else -> row.size
        }
        row.add(at, session.card(session.game.ids.indexOf(move.card)))
    }
    return row
}

/** "25 cards are placed. 8 new ones wait in Cards left." */
@Composable
internal fun placedLine(offer: PlacedOffer): String {
    val placed = pluralStringResource(R.plurals.play_board_placed, offer.placed, offer.placed)
    return if (offer.fresh == 0) placed else placed + " " + pluralStringResource(R.plurals.play_new_waiting, offer.fresh, offer.fresh)
}

/** The two games that keep the board, the first of them with the filled button; side by side where the window is wide. */
@Composable
internal fun PlacedGames(offer: PlacedOffer, onPlaceNew: () -> Unit, onCheckEdges: () -> Unit) {
    BoxWithConstraints {
        val each = if (offer.fresh > 0 && maxWidth >= OFFERS_IN_A_ROW) maxWidth / 2 else maxWidth
        val stacked = each < TEXT_BESIDE_BUTTON
        val new: @Composable (Modifier) -> Unit = { modifier ->
            PlacedGame(
                name = GameKind.Place.title(offer.fresh),
                line = pluralStringResource(R.plurals.play_place_new_line, offer.placeDuels, offer.placeDuels),
                first = true,
                stacked = stacked,
                modifier = modifier,
            ) { StartOffer(offer.placeDuels, first = true, onPlaceNew, PlayTestTags.PLACE_NEW) }
        }
        val edges: @Composable (Modifier) -> Unit = { modifier ->
            val first = offer.fresh == 0
            PlacedGame(
                name = GameKind.Edges.title(),
                line = pluralStringResource(R.plurals.play_check_edges_line, offer.edgeDuels, offer.edgeDuels),
                first = first,
                stacked = stacked,
                modifier = modifier,
            ) { StartOffer(offer.edgeDuels, first, onCheckEdges, PlayTestTags.CHECK_EDGES) }
        }
        when {
            offer.fresh == 0 -> edges(Modifier.fillMaxWidth())
            each < maxWidth -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                new(Modifier.weight(1f).fillMaxHeight())
                edges(Modifier.weight(1f).fillMaxHeight())
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                new(Modifier.fillMaxWidth())
                edges(Modifier.fillMaxWidth())
            }
        }
    }
}

private val OFFERS_IN_A_ROW = 600.dp
private val TEXT_BESIDE_BUTTON = 320.dp

@Composable
private fun PlacedGame(name: String, line: String, first: Boolean, stacked: Boolean, modifier: Modifier, button: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val content = if (first) scheme.onPrimaryContainer else scheme.onSurface
    val card = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(if (first) scheme.primaryContainer else scheme.surfaceContainerHighest)
        .padding(14.dp)
    val text: @Composable (Modifier) -> Unit = { inner ->
        Column(inner, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = GAME_NAME, color = content)
            Text(line, style = GAME_LINE, color = if (first) content else scheme.onSurfaceVariant)
        }
    }
    if (stacked) {
        Column(card, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            text(Modifier)
            Box(Modifier.align(Alignment.End)) { button() }
        }
    } else {
        Row(card, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            text(Modifier.weight(1f))
            button()
        }
    }
}

@Composable
private fun StartOffer(duels: Int, first: Boolean, onStart: () -> Unit, tag: String) {
    val time = estimatedMinutes(duels)
    val minutes = pluralStringResource(R.plurals.play_minutes, time, time)
    val modifier = Modifier
        .heightIn(min = 44.dp)
        .testTag(tag)
    if (first) {
        Button(onClick = onStart, modifier = modifier) { Text(stringResource(R.string.play_start_minutes, minutes)) }
    } else {
        OutlinedButton(onClick = onStart, modifier = modifier, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Text(minutes) }
    }
}
