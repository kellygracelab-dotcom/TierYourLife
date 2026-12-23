package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import com.artiuillab.tieryourlife.core.settings.takeWhole
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.CARD_TITLE_MAX_LENGTH
import com.artiuillab.tieryourlife.feature.tier.domain.lists.PastedName
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.repository.LinkPicture
import com.artiuillab.tieryourlife.feature.tier.domain.repository.PictureLinks
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.attributionWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A pasted list as cards. A line with a picture's address asks the server for that picture, as the field does for a
 * single address; one that does not come leaves the card its name, and a line that was an address alone, no card.
 */
internal class PastedCards(private val links: PictureLinks, private val scope: CoroutineScope) {
    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()
    private var job: Job? = null

    fun make(names: List<PastedName>, onReady: (List<PoolItemDraft>) -> Unit) {
        if (_working.value) return
        _working.value = true
        job = scope.launch {
            try {
                onReady(names.mapNotNull { card(it) })
            } finally {
                _working.value = false
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    private suspend fun card(name: PastedName): PoolItemDraft? {
        val title = name.title.takeWhole(CARD_TITLE_MAX_LENGTH)
        val found = name.picture?.let { links.fetch(it) } as? LinkPicture.Found
        return when {
            found != null -> PoolItemDraft(title, found.imageUrl, credit = found.credit, attribution = found.attributionWith(name.page))
            title.isNotEmpty() -> PoolItemDraft(title, imageUrl = null)
            else -> null
        }
    }
}
