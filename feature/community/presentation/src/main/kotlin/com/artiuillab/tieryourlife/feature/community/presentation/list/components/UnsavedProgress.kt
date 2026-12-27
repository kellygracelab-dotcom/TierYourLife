package com.artiuillab.tieryourlife.feature.community.presentation.list.components

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.community.domain.repository.tiersOn
import com.artiuillab.tieryourlife.feature.community.presentation.list.CommunityListUiState
import com.artiuillab.tieryourlife.feature.community.presentation.list.Showing
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier

/** What the reader did with one list and has not saved, kept on this device until it is saved, undone or started over. */
internal class UnsavedProgress(private val listId: String, private val store: UnsavedRankings) {

    /** The page as it opens with nothing unsaved: what "Start over" goes back to. */
    var untouched: CommunityListUiState.Success? = null
        private set

    /** Whose is in the store, by the tiers last handed to it; null while nothing is. */
    private var kept: Kept? = null

    private data class Kept(val owner: String?, val tiers: List<Tier>, val draftId: String)

    suspend fun read(owner: String?): UnsavedRanking? = store.read(listId, owner)

    /** [plain], with [ranking] put on it when there is one. */
    fun opened(plain: CommunityListUiState.Success, ranking: UnsavedRanking?, list: PublishedList, owner: String?): CommunityListUiState.Success {
        untouched = plain
        kept = null
        val tiers = ranking?.tiersOn(list) ?: return plain
        kept = Kept(owner, tiers, ranking.draftId)
        if (tiers !== ranking.tiers) store.keep(listId, owner, UnsavedRanking(list.summary.updatedAtMillis, list.items, tiers, ranking.draftId))
        return plain.copy(mine = plain.mine.copy(tiers = tiers), arranged = true, unsaved = true, showing = Showing.Mine, pickedUp = true, draftId = ranking.draftId)
    }

    /** Follows the page: what is unsaved is kept as it changes, and let go once nothing is. */
    fun follow(page: CommunityListUiState.Success, list: PublishedList, owner: String?) {
        val before = kept
        when {
            page.unsaved && before == Kept(owner, page.mine.tiers, page.draftId) -> Unit
            page.unsaved -> {
                kept = Kept(owner, page.mine.tiers, page.draftId)
                store.keep(listId, owner, UnsavedRanking(page.version, list.items, page.mine.tiers, page.draftId))
            }
            before != null -> letGo(before.owner)
        }
    }

    fun letGo(owner: String?) {
        kept = null
        store.keep(listId, owner, null)
    }
}
