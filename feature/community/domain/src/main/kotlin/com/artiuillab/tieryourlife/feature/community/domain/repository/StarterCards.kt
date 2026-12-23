package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.textOf
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** Popular cards for a new list with a theme, out of the House list kept for that theme. */
interface StarterCards {
    /** Null where the theme has none, or its list cannot be had now: nothing is offered and nothing is said. */
    suspend fun listFor(section: String): PublishedList?
}

/** The House lists popular cards are taken from; the site names the same ones. Albums and restaurants have none. */
object StarterLists {
    private val bySection = mapOf(
        ListCategory.Games.id to "dASUJSZvXBH3RnsV3kr1",
        ListCategory.Books.id to "BMqZt2LBLnabhNDGTpA9",
        ListCategory.FilmTv.id to "U2agP2mKlTwD2H1srEMI",
    )

    fun idFor(section: String?): String? = bySection[section]
}

/** The first of its cards that have a picture, named as a reader in [languageTag] reads them. Their order on the list is the order here. */
fun PublishedList.starterCards(languageTag: String): List<TierItem> {
    val words = translations.wordsIn(languageTag)
    return items.filter { it.imageUrl != null }.take(STARTER_CARDS).map { it.copy(title = words.textOf(it.title)) }
}

private const val STARTER_CARDS = 12
