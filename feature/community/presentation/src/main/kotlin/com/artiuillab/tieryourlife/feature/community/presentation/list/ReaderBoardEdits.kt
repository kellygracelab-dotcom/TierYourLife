package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.Composable
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTier
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository

typealias ReaderCardPicker = @Composable (
    board: TierList,
    dismiss: () -> Unit,
    catalogue: (List<PoolItemDraft>) -> Unit,
    manual: (String, List<String>) -> Unit,
    signIn: () -> Unit,
) -> Unit

/** A confirmed change. Opening either picker or the tier sheet sends nothing. */
sealed interface ReaderBoardEdit {
    data class TierDetails(val initial: Tier?, val label: String, val caption: String?, val light: String, val dark: String) : ReaderBoardEdit
    data class RemoveTier(val initial: Tier) : ReaderBoardEdit
    data class Catalogue(val items: List<PoolItemDraft>) : ReaderBoardEdit
    data class Manual(val title: String, val photos: List<String>) : ReaderBoardEdit
}

internal fun ReaderBoardEdit.changesBoard(): Boolean = when (this) {
    is ReaderBoardEdit.TierDetails -> label.isNotBlank() &&
        (
        initial == null ||
            initial.label != label ||
            initial.caption != caption ||
            !initial.colorLight.equals(light, true) ||
            !initial.colorDark.equals(dark, true)
        )
    is ReaderBoardEdit.RemoveTier -> !initial.isPool
    is ReaderBoardEdit.Catalogue -> items.isNotEmpty()
    is ReaderBoardEdit.Manual -> title.isNotBlank() || photos.isNotEmpty()
}

internal fun ReaderBoardEdit.checkCapacity(board: TierList) {
    when (this) {
        is ReaderBoardEdit.TierDetails -> if (initial == null) check(board.hasRoomForATier)
        is ReaderBoardEdit.RemoveTier -> Unit
        is ReaderBoardEdit.Catalogue, is ReaderBoardEdit.Manual -> if (board.tiers.sumOf { it.items.size } >= TierList.MAX_CARDS) throw BoardFull(0)
    }
}

internal suspend fun ReaderBoardEdit.applyTo(repository: TierRepository, board: TierList, reference: TierList): ListNotice.OpenBoard =
    when (this) {
        is ReaderBoardEdit.TierDetails -> if (initial == null) {
            check(board.hasRoomForATier)
            ListNotice.OpenBoard(board.id, focusTierId = repository.addTier(board.id, label, caption, light, dark))
        } else {
            val target = correspondingTier(board, reference, initial)
            repository.editTier(
                target.id,
                if (label == initial.label) target.label else label,
                if (caption == initial.caption) target.caption else caption,
                if (light.equals(initial.colorLight, true)) target.colorLight else light,
                if (dark.equals(initial.colorDark, true)) target.colorDark else dark,
            )
            ListNotice.OpenBoard(board.id, focusTierId = target.id)
        }
        is ReaderBoardEdit.RemoveTier -> {
            val target = correspondingTier(board, reference, initial)
            check(repository.deleteTierToPool(target.id))
            val removed = RemovedTier(
                target.label, target.caption, target.colorLight, target.colorDark,
                board.tiers.filterNot { it.isPool }.indexOf(target), target.items.map { it.id },
            )
            ListNotice.OpenBoard(board.id, focusPoolCardId = removed.itemIds.firstOrNull(), removedTier = removed)
        }
        is ReaderBoardEdit.Catalogue -> ListNotice.OpenBoard(board.id, focusPoolCardId = repository.addItemsToPool(board.id, items).firstOrNull())
        is ReaderBoardEdit.Manual -> {
            val room = TierList.MAX_CARDS - board.tiers.sumOf { it.items.size }
            if (room <= 0) throw BoardFull(0)
            val cards = if (photos.isEmpty()) {
                listOf(PoolItemDraft(title, null))
            } else {
                photos.take(room).map { PoolItemDraft(if (photos.size == 1) title else "", repository.keepPicture(it)) }
            }
            val ids = repository.addItemsToPool(board.id, cards)
            if (photos.size > room) throw BoardFull(ids.size, ids.firstOrNull())
            ListNotice.OpenBoard(board.id, focusPoolCardId = ids.firstOrNull())
        }
    }

/** Source tier ids belong to the published snapshot. Local tiers have their own Room ids. */
private fun correspondingTier(board: TierList, reference: TierList, initial: Tier): Tier {
    val rows = board.tiers.filterNot { it.isPool }
    val sources = reference.tiers.filterNot { it.isPool }
    val index = sources.indexOfFirst { it.id == initial.id }
    require(index >= 0)
    val source = sources[index]
    val named = rows.filter { it.label == source.label || it.label == initial.label }
    if (sources.count { it.label == source.label } == 1) named.singleOrNull()?.let { return it }
    if (rows.size == sources.size) {
        val at = rows[index]
        if (at in named || rows.indices.all { it == index || rows[it].label == sources[it].label }) return at
    }
    // A heavily edited copy may no longer have that tier. Never overwrite an unrelated row.
    error("Cannot identify this tier on the saved copy")
}
