@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.PictureViewer
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.MoveItemSheet
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.RenameCardDialog
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorActions
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorSheet
import com.artiuillab.tieryourlife.feature.tier.board.share.LiveSheet
import com.artiuillab.tieryourlife.feature.tier.board.share.LiveSheetCalls
import com.artiuillab.tieryourlife.feature.tier.board.share.publishedListLink
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** Right after a first publish: the moment a list is most worth sending. */
@Composable
internal fun BoardLiveSheet(
    list: TierList,
    actions: TierDetailActions,
    awaitingApproval: Boolean,
    share: (TierList) -> Unit,
    shareLink: (TierList) -> Unit,
    copyLink: (String) -> Unit,
    viewPublished: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val publishedId = list.publishedId
    LiveSheet(
        section = list.category?.let { sectionLabel(it) }.orEmpty(),
        link = publishedId?.let(::publishedListLink),
        awaitingApproval = awaitingApproval,
        pushAsk = actions.pushAsk,
        calls = LiveSheetCalls(
            onShare = { shareLink(list) },
            onCopy = { publishedId?.let(copyLink) },
            onImage = { share(list) },
            onOpen = viewPublished?.let { open ->
                {
                    onClose()
                    open()
                }
            },
            onDone = { onClose() },
        ),
    )
}

/** A card's sheet, its picture on the whole screen, its rename, and a band's editor; each open while its id is held. */
@Composable
internal fun BoardItemSheets(
    list: TierList,
    actions: TierDetailActions,
    readOnly: Boolean,
    readerBoard: Boolean,
    chooser: MutableState<Long?>,
    renaming: MutableState<Long?>,
    editing: MutableState<Long?>,
    viewing: MutableState<Long?>,
    deleteAndAnnounce: (Long) -> Unit,
    deleteTierAndAnnounce: (Long) -> Unit,
) {
    val rankedTiers = list.tiers.filterNot { it.isPool }
    val pool = list.tiers.firstOrNull { it.isPool }
    val onMoveItem = actions.onMoveItem
    val chosenId = chooser.value
    val currentTier = chosenId?.let { id -> list.tiers.firstOrNull { tier -> tier.items.any { it.id == id } } }
    val chosenItem = currentTier?.items?.firstOrNull { it.id == chosenId }
    if (chosenId != null && currentTier != null && chosenItem != null) {
        MoveItemSheet(
            item = chosenItem,
            currentTierId = currentTier.id,
            rankedTiers = rankedTiers,
            pool = pool,
            onMoveToTier = { toTierId, toPosition ->
                onMoveItem(chosenId, toTierId, toPosition)
                chooser.value = null
            },
            onRemove = {
                deleteAndAnnounce(chosenId)
                chooser.value = null
            },
            onDismiss = { chooser.value = null },
            onAdjustPicture = actions.onAdjustPicture?.let { adjust ->
                {
                    adjust(chosenId)
                    chooser.value = null
                }
            },
            onRename = actions.onRenameItem?.takeIf { !readOnly && !readerBoard }?.let {
                {
                    renaming.value = chosenId
                    chooser.value = null
                }
            },
            // The details stay open under the picture, to come back to.
            onViewPicture = { viewing.value = chosenId },
        )
    }
    viewing.value?.let { PictureViewer(list, it, onClose = { viewing.value = null }) }

    val renamed = renaming.value?.let { id -> list.tiers.firstNotNullOfOrNull { tier -> tier.items.firstOrNull { it.id == id } } }
    val renameItem = actions.onRenameItem
    if (renamed != null && renameItem != null) {
        RenameCardDialog(
            name = renamed.title,
            onDismiss = { renaming.value = null },
            onSave = { name ->
                if (name != renamed.title) renameItem(renamed.id, name)
                renaming.value = null
            },
        )
    }
    TierEditorFor(list, actions, readerBoard, editing, deleteTierAndAnnounce)
}

/** A band's editor, open while its id is held; on a reader's board it can only ask to remove the band. */
@Composable
private fun TierEditorFor(
    list: TierList,
    actions: TierDetailActions,
    readerBoard: Boolean,
    editing: MutableState<Long?>,
    deleteTierAndAnnounce: (Long) -> Unit,
) {
    val rankedTiers = list.tiers.filterNot { it.isPool }
    val onEditTier = actions.onEditTier
    val onReorderTiers = actions.onReorderTiers
    val editingTier = editing.value?.let { id -> list.tiers.firstOrNull { it.id == id } }
    if (editingTier != null) {
        TierEditorSheet(
            initialTier = editingTier,
            onDismiss = { editing.value = null },
            onSave = { label, caption, colorLight, colorDark ->
                onEditTier(editingTier.id, label, caption, colorLight, colorDark)
                editing.value = null
            },
            actions = if (readerBoard) {
                actions.onAskToRemoveReaderTier?.let { ask ->
                    TierEditorActions(null, null, onRemove = {
                        editing.value = null
                        ask(editingTier.id)
                    })
                }
            } else {
                tierEditorActions(
                    rankedTierIds = rankedTiers.map { it.id },
                    tierId = editingTier.id,
                    onReorderTiers = onReorderTiers,
                    onRemove = {
                        editing.value = null
                        deleteTierAndAnnounce(editingTier.id)
                    },
                )
            },
        )
    }
}

/** Moves one place up or down, as dragging the band does; the ends have no move past them. */
internal fun tierEditorActions(
    rankedTierIds: List<Long>,
    tierId: Long,
    onReorderTiers: (List<Long>) -> Unit,
    onRemove: () -> Unit,
): TierEditorActions {
    val at = rankedTierIds.indexOf(tierId)
    fun moveTo(to: Int): (() -> Unit)? = if (at < 0 || to !in rankedTierIds.indices) {
        null
    } else {
        { onReorderTiers(rankedTierIds.toMutableList().apply { add(to, removeAt(at)) }) }
    }
    return TierEditorActions(onMoveUp = moveTo(at - 1), onMoveDown = moveTo(at + 1), onRemove = onRemove)
}
