package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.IgdbLine
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.hasIgdbGames

/** What is said after the last row: the screen's own [footer], and IGDB's line under a list with its games; [side] is the rows' own margin where the list has none. */
@Composable
internal fun footWithIgdb(list: TierList, footer: (@Composable () -> Unit)?, side: Dp = 0.dp): (@Composable () -> Unit)? {
    val igdb = remember(list.tiers) { list.hasIgdbGames }
    if (!igdb) return footer
    return {
        Column {
            footer?.invoke()
            IgdbLine(Modifier.padding(horizontal = side))
        }
    }
}
