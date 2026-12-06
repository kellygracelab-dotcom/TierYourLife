package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.ManualEntryDialog
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.AddItemsSheet

/** The same catalogue and device picker on a board and before a reader confirms a personal copy. */
@Composable
fun BoardCardPicker(
    board: TierList,
    onDismiss: () -> Unit,
    onItems: (List<PoolItemDraft>) -> Unit,
    onManual: (String, List<String>) -> Unit,
    onSignIn: () -> Unit,
) {
    var manualEntryVisible by rememberSaveable { mutableStateOf(false) }
    // A board in columns (a short window, or one wide enough for the pool beside it) adds from the side, in view of the pool.
    val windowSize = LocalWindowInfo.current.containerSize
    val columnLayout = with(LocalDensity.current) {
        WindowShape.isShort(windowSize.height.toDp()) || windowSize.width.toDp() >= WindowShape.WideFrom
    }
    if (!manualEntryVisible) {
        AddItemsSheet(
            side = columnLayout,
            listTitle = board.title,
            category = board.category,
            topic = board.topicId,
            onDismiss = onDismiss,
            onItemsConfirmed = { items ->
                onItems(items)
                onDismiss()
            },
            onUploadInstead = {
                manualEntryVisible = true
            },
            onSignIn = onSignIn,
        )
    }

    if (manualEntryVisible) {
        ManualEntryDialog(
            pickFirst = true,
            onDismiss = onDismiss,
            onSave = { title, photoUris ->
                onManual(title, photoUris)
                onDismiss()
            },
        )
    }
}
