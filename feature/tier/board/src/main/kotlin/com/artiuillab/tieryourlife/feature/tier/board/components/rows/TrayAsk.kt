package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.play.PLAY_MIN_CARDS
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier

/** What the tray of one's own list asks for in place of its count, until there is something to play with. */
enum class TrayAsk(@param:StringRes internal val words: Int) {
    Films(R.string.tray_pick_films),
    Games(R.string.tray_pick_games),
    Books(R.string.tray_pick_books),
    Cards(R.string.tray_add_cards),
    ;

    companion object {
        /** By the section the list is filed in, as one started with a theme is from its first moment. */
        fun of(section: String?): TrayAsk = when (section) {
            ListCategory.FilmTv.id -> Films
            ListCategory.Games.id -> Games
            ListCategory.Books.id -> Books
            else -> Cards
        }
    }
}

/** The words themselves, while [tiers] hold fewer cards than Play needs and none is placed; a card waiting for its tier has its own. */
@Composable
internal fun TrayAsk?.wordsFor(tiers: List<Tier>): String? {
    if (this == null || LocalTierPlacing.current != null || LocalReturnToPool.current != null) return null
    val begun = tiers.any { !it.isPool && it.items.isNotEmpty() }
    return if (begun || tiers.sumOf { it.items.size } >= PLAY_MIN_CARDS) null else stringResource(words)
}

/** Whether [ask] stands in [width] on [lines] lines no taller than [tallest], so the tray does not grow. */
@Composable
internal fun fitsTray(ask: String, style: TextStyle, width: Dp, lines: Int, tallest: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) {
        val laid = measurer.measure(ask, style, maxLines = lines, constraints = Constraints(maxWidth = width.roundToPx().coerceAtLeast(0)))
        !laid.hasVisualOverflow && laid.size.height <= tallest.roundToPx()
    }
}

/** [ask] on up to two lines no taller than [tallest]; [count] where there is nothing to ask, or no room for it. */
@Composable
internal fun AskOrCount(ask: String?, count: String, style: TextStyle, tallest: Dp, countLines: Int, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val asked = ask?.takeIf { fitsTray(it, style, maxWidth, ASK_LINES, tallest) }
        Text(
            text = asked ?: count,
            style = style,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (asked != null) ASK_LINES else countLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal const val ASK_LINES = 2
