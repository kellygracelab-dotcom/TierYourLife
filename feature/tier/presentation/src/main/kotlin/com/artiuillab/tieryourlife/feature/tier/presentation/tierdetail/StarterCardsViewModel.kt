package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterCards
import com.artiuillab.tieryourlife.feature.community.domain.repository.starterCards
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/** The popular cards offered on a board: which of them its pool holds, and which are on their way in (true) or out. */
internal data class StarterOffer(
    val section: String,
    val cards: List<TierItem>,
    val added: Map<String, TierItem> = emptyMap(),
    val wanted: Map<String, Boolean> = emptyMap(),
) {
    fun isOn(card: TierItem): Boolean = wanted[card.imageUrl] ?: (card.imageUrl in added)
}

/**
 * Popular cards on a list just started with a theme (UX review 23.12, item 6). They go for good once the person
 * has a card of their own on it, has placed one or has opened Play. That is read off the board each time it is
 * seen, so an answer that comes late is judged by the board as it is by then.
 */
@HiltViewModel
class StarterCardsViewModel @Inject constructor(
    private val repository: TierRepository,
    private val source: StarterCards,
    private val preferences: AppPreferences,
    private val usage: Usage,
) : ViewModel() {

    private val shown = MutableStateFlow<StarterOffer?>(null)
    internal val offer: StateFlow<StarterOffer?> = shown.asStateFlow()

    private var board: TierList? = null
    private var loading: Job? = null

    fun seen(list: TierList, languageTag: String) {
        board = list
        val section = preferences.starterSection(list.id) ?: return
        when {
            list.isBegun() -> leave()
            shown.value != null -> settle()
            loading == null -> loading = viewModelScope.launch {
                val cards = source.listFor(section)?.starterCards(languageTag).orEmpty()
                if (cards.isEmpty() || preferences.starterSection(list.id) == null) return@launch
                shown.value = StarterOffer(section, cards.mapIndexed { index, card -> card.copy(id = -1L - index) })
                settle()
            }
        }
    }

    /** They do not come back to this board. */
    fun leave() {
        board?.let { if (preferences.starterSection(it.id) != null) preferences.setStarterSection(it.id, null) }
        shown.value = null
    }

    /** Puts [card] on the list or takes it off again; one still on its way is left to arrive. */
    fun toggle(card: TierItem, onChanged: () -> Unit) {
        val now = shown.value ?: return
        val list = board ?: return
        val address = card.imageUrl?.takeIf { it !in now.wanted } ?: return
        val there = now.added[address]
        shown.value = now.copy(wanted = now.wanted + (address to (there == null)))
        viewModelScope.launch {
            runSuspendCatching { if (there == null) add(list.id, card) else takeOff(there.id) }.onFailure { failed ->
                Timber.w(failed, "Changing a popular card failed")
                shown.update { it?.copy(wanted = it.wanted - address) }
            }
            onChanged()
        }
    }

    private suspend fun add(listId: Long, card: TierItem) {
        val draft = PoolItemDraft(card.title, card.imageUrl, credit = card.credit, attribution = card.attribution)
        val id = repository.addItemsToPool(listId, listOf(draft)).firstOrNull() ?: return
        card.focus?.let { repository.setItemFocus(id, it) }
        usage.step(UsageStep.FirstCard)
    }

    private suspend fun takeOff(itemId: Long) {
        repository.deleteTierItem(itemId)?.let { repository.forgetRemovedTierItem(it) }
    }

    private fun settle() {
        val now = shown.value ?: return
        val list = board ?: return
        val pool = list.tiers.filter { it.isPool }.flatMap { it.items }
        val offered = now.cards.map { it.imageUrl }.toSet()
        if (list.isBegun() || pool.any { it.imageUrl !in offered }) return leave()
        val added = pool.mapNotNull { item -> item.imageUrl?.let { it to item } }.toMap()
        shown.value = now.copy(added = added, wanted = now.wanted.filter { (address, wanted) -> (address in added) != wanted })
    }
}

/** A card placed, or a game under way. */
private fun TierList.isBegun(): Boolean = play != null || tiers.any { !it.isPool && it.items.isNotEmpty() }
