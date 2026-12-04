package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.SearchNotice
import com.artiuillab.tieryourlife.feature.tier.domain.repository.LinkPicture

sealed interface CatalogueSearchUiState {

    data object Initial : CatalogueSearchUiState

    data object Loading : CatalogueSearchUiState

    data class Empty(
        val query: String,
        /** Nothing even with every catalogue and the web: no way further to offer. */
        val searchedEverywhere: Boolean = false,
        val notice: SearchNotice? = null,
    ) : CatalogueSearchUiState

    data class Success(
        val items: List<CatalogueItem>,
        val canLoadMore: Boolean = false,
        val loadingMore: Boolean = false,
        val notice: SearchNotice? = null,
        /** What the server searched instead of the words as typed, which found nothing. */
        val searchedAs: String? = null,
        /** More was asked for and did not come: said under the results, which stay. */
        val moreHeld: MoreHeld? = null,
    ) : CatalogueSearchUiState

    data object Error : CatalogueSearchUiState

    /** The search stands still for a reason the server gave: said in words, not as a failure to load. */
    sealed interface Held : CatalogueSearchUiState

    /** Nothing found while a catalogue the search needs is busy: the same words go again at [untilMillis], by themselves. */
    data class Waiting(val untilMillis: Long) : Held

    /** Too many searches: none until [untilMillis]. Asking before then is no use, so there is nothing to retry. */
    data class Limited(val untilMillis: Long) : Held

    /** A busy catalogue was waited for as long as is worth it and is busy still: until when, if the server said. */
    data class Busy(val untilMillis: Long?) : Held

    /** The catalogues failed on their side, not the connection: worth a retry, and a card by its name still goes in. */
    data object CataloguesDown : Held
}

/** Why the results stop where they do though more was asked for (Codex BU06, BU11). */
sealed interface MoreHeld {
    /** It did not come: asking again may bring it. */
    data object Failed : MoreHeld

    /** Too many searches: the same page may be asked for at [untilMillis], not before. */
    data class Limited(val untilMillis: Long) : MoreHeld
}

/** The field holds an address: no search, the picture behind it instead. [answer] is null while the server looks. */
data class LinkUiState(val url: String, val answer: LinkPicture? = null) {
    val host: String get() = url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.")
}
