package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.feature.tier.board.common.currentLanguageTag
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.StarterCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.StarterTray
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.presentation.R

/** What the tray offers on [list]; null where there is nothing to offer. [onChanged] once a card came or went. */
@Composable
internal fun starterTray(list: TierList?, starters: StarterCardsViewModel, onChanged: () -> Unit): StarterTray? {
    val languageTag = currentLanguageTag()
    val changed by rememberUpdatedState(onChanged)
    LaunchedEffect(list, languageTag) { if (list != null) starters.seen(list, languageTag) }
    val offer = starters.offer.collectAsStateWithLifecycle().value ?: return null
    val title = when (offer.section) {
        ListCategory.Games.id -> R.string.suggest_popular_games
        ListCategory.Books.id -> R.string.suggest_popular_books
        else -> R.string.suggest_popular_films
    }
    val words = stringResource(title)
    return remember(offer, words, starters) {
        StarterTray(
            title = words,
            cards = offer.cards.map { StarterCard(it, added = offer.added[it.imageUrl], checked = offer.isOn(it)) },
            onToggle = { starter -> starters.toggle(starter.card) { changed() } },
            onLeave = starters::leave,
        )
    }
}
