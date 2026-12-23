package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.domain.lists.cardCount
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.AddItemsSheet
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.AddPhotos

/**
 * The same catalogue and device picker on a board and before a reader confirms a personal copy. It stays open
 * as cards go in, one after another, until Done (UX review 23.12, item 14).
 */
@Composable
fun BoardCardPicker(
    board: TierList,
    onDismiss: () -> Unit,
    onItems: (List<PoolItemDraft>) -> Unit,
    onSignIn: () -> Unit,
) {
    var choosingPhotos by rememberSaveable { mutableStateOf(false) }
    var added by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // A board in columns (a short window, or one wide enough for the pool beside it) adds from the side, in view of the pool.
    val windowSize = LocalWindowInfo.current.containerSize
    val columnLayout = with(LocalDensity.current) {
        WindowShape.isShort(windowSize.height.toDp()) || windowSize.width.toDp() >= WindowShape.WideFrom
    }
    val add = { items: List<PoolItemDraft> ->
        onItems(items)
        // What does not fit is said on the board, under this window.
        if (board.cardCount() + items.size > TierList.MAX_CARDS) onDismiss()
        added = added + items.map { it.title }
    }
    if (choosingPhotos) {
        AddPhotos(
            side = columnLayout,
            onDismiss = { choosingPhotos = false },
            onAdd = {
                add(it)
                choosingPhotos = false
            },
        )
    } else {
        AddItemsSheet(
            side = columnLayout,
            listTitle = board.title,
            category = board.category,
            topic = board.topicId,
            added = added,
            onDismiss = onDismiss,
            onAdd = add,
            onOwnPhotos = { choosingPhotos = true },
            onSignIn = onSignIn,
        )
    }
}
