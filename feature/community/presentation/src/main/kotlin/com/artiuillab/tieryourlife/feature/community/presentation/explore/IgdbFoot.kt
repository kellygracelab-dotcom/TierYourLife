package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import com.artiuillab.tieryourlife.core.theme.ui.IgdbLine

/** IGDB's line after the last list: a card in a feed does not say whether its list has IGDB's games. */
internal fun LazyGridScope.igdbFoot() {
    item(key = "igdb", span = { GridItemSpan(maxLineSpan) }) { IgdbLine(centred = true) }
}

/** The same under a feed, once it has lists: its own, or the [above] ones Popular starts with. */
internal fun LazyGridScope.igdbFoot(under: FeedPane, above: Int) {
    if (under.phase == FeedPhase.Ready && under.lists.size + above > 0) igdbFoot()
}
