package com.artiuillab.tieryourlife.feature.tier.data.words

import com.artiuillab.tieryourlife.feature.community.domain.model.Reworded
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import java.util.concurrent.ConcurrentHashMap

/**
 * Every word shown in place of a saved one while the app runs, by the row it is saved in. A screen may still hold a
 * board read before the language changed, so what was shown earlier is known too.
 */
internal class ShownWords {
    private val pairs = ConcurrentHashMap<String, List<Reworded>>()
    private val rows = ConcurrentHashMap<Long, Set<Long>>()

    /** [shown] is [saved] as a screen is given it. */
    fun note(saved: TierList, shown: TierList) {
        title(saved.id, saved.title, shown.title)
        rows.merge(saved.id, saved.tiers.mapTo(mutableSetOf()) { it.id }) { known, now -> known + now }
        saved.tiers.zip(shown.tiers) { tier, said ->
            note(labelOf(tier.id), tier.label, said.label)
            note(captionOf(tier.id), tier.caption.orEmpty(), said.caption.orEmpty())
            tier.items.zip(said.items) { card, name -> note(cardOf(card.id), card.title, name.title) }
        }
    }

    fun title(id: Long, saved: String, shown: String) = note(titleOf(id), saved, shown)

    /** Its shown words are its own now. */
    fun forget(board: TierList) {
        if (pairs.isEmpty()) return
        pairs -= titleOf(board.id)
        rows -= board.id
        board.tiers.forEach { tier ->
            pairs -= labelOf(tier.id)
            pairs -= captionOf(tier.id)
            tier.items.forEach { pairs -= cardOf(it.id) }
        }
    }

    fun savedTitle(id: Long, text: String): String = saved(titleOf(id), text)
    fun savedLabel(tierId: Long, text: String): String = saved(labelOf(tierId), text)
    fun savedCaption(tierId: Long, text: String?): String? = text?.let { saved(captionOf(tierId), it) }
    fun savedCard(id: Long, text: String): String = saved(cardOf(id), text)

    /** A tier of the board [listId] that is gone, back as it was shown: the words it was saved with. */
    fun savedRow(listId: Long, there: Set<Long>, label: String, caption: String?): Pair<String, String?> =
        (rows[listId].orEmpty() - there).sortedDescending()
            .map { savedLabel(it, label) to savedCaption(it, caption) }
            .firstOrNull { it != label to caption } ?: (label to caption)

    /** [board] as it is saved. */
    fun asSaved(board: TierList): TierList = board.copy(
        title = savedTitle(board.id, board.title),
        tiers = board.tiers.map { tier ->
            tier.copy(
                label = savedLabel(tier.id, tier.label),
                caption = savedCaption(tier.id, tier.caption),
                items = tier.items.map { it.copy(title = savedCard(it.id, it.title)) },
            )
        },
    )

    /**
     * A list's page, about to be saved over [copy], in the copy's saved words where it only repeats what was shown.
     * With [byName], cards of a newer version of the list are found on the copy by their names, so those go back too.
     */
    fun asSavedOver(page: TierList, copy: TierList, byName: Boolean): TierList {
        val rows = copy.tiers.filter { it.uid.isNotEmpty() }.associateBy { it.uid }
        val cards = copy.tiers.flatMap { it.items }
        val byUid = cards.filter { it.uid.isNotEmpty() }.associateBy { it.uid }
        val named = if (byName) cards.groupByTo(mutableMapOf()) { it.title } else mutableMapOf()
        fun savedName(card: TierItem): String {
            val same = byUid[card.uid] ?: named[card.title]?.removeFirstOrNull() ?: return card.title
            return savedCard(same.id, card.title)
        }
        return page.copy(
            title = savedTitle(copy.id, page.title),
            tiers = page.tiers.map { row ->
                val same = rows[row.uid]
                row.copy(
                    label = if (same == null) row.label else savedLabel(same.id, row.label),
                    caption = if (same == null) row.caption else savedCaption(same.id, row.caption),
                    items = row.items.map { it.copy(title = savedName(it)) },
                )
            },
        )
    }

    private fun note(key: String, saved: String, shown: String) {
        if (saved == shown) return
        val pair = Reworded(saved, shown)
        // The latest last: it is the one a screen most likely shows.
        pairs.merge(key, listOf(pair)) { known, _ -> known - pair + pair }
    }

    private fun saved(key: String, text: String): String = pairs[key]?.lastOrNull { it.shown == text }?.saved ?: text

    private fun titleOf(id: Long) = "title/$id"
    private fun labelOf(id: Long) = "label/$id"
    private fun captionOf(id: Long) = "caption/$id"
    private fun cardOf(id: Long) = "card/$id"
}
