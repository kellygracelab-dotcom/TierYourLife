package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.Composable
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.manualPoolItems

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

/** Source ids are stable on the screen. Negative ids below the pool id belong to this visit. */
internal fun ReaderBoardEdit.preview(board: TierList): TierList {
    checkCapacity(board)
    val rows = board.tiers
    val pool = rows.single { it.isPool }
    val result = when (this) {
        is ReaderBoardEdit.TierDetails -> if (initial == null) {
            val id = minOf(-1L, rows.minOf { it.id }) - 1
            rows.filterNot { it.isPool } + Tier(id, label, light, dark, emptyList(), caption = caption) + pool
        } else {
            rows.map { row ->
                if (row.id != initial.id) row else row.copy(
                    label = if (initial.label == label) row.label else label,
                    caption = if (initial.caption == caption) row.caption else caption,
                    colorLight = light, colorDark = dark,
                )
            }
        }
        is ReaderBoardEdit.RemoveTier -> {
            val removed = rows.single { it.id == initial.id && !it.isPool }
            rows.filterNot { it.id == removed.id }.map { if (it.isPool) it.copy(items = it.items + removed.items) else it }
        }
        is ReaderBoardEdit.Catalogue -> board.withAdded(items)
        is ReaderBoardEdit.Manual -> board.withAdded(manualPoolItems(title, photos))
    }
    return board.copy(tiers = result)
}

private fun TierList.withAdded(drafts: List<PoolItemDraft>): List<Tier> {
    val cards = tiers.flatMap { it.items }
    val firstId = minOf(-1L, cards.minOfOrNull { it.id } ?: 0L) - 1
    val new = drafts.take((TierList.MAX_CARDS - cards.size).coerceAtLeast(0)).mapIndexed { index, item ->
        TierItem(firstId - index, item.title, item.galleryUri ?: item.imageUrl, credit = item.credit, attribution = item.attribution, keepWebCopyOnSave = item.keepCopy)
    }
    return tiers.map { if (it.isPool) it.copy(items = new + it.items) else it }
}
