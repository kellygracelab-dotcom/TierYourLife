package com.artiuillab.tieryourlife.feature.tier.domain.lists

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * Of several copies of one list, the one meant where nothing says which. The website's `keeperFirst` is the same rule:
 * when a copy was edited is known to each device apart, so it comes only after what is the same everywhere.
 */
private val mainFirst: Comparator<TierList> =
    compareByDescending<TierList> { it.rankingOf != null }
        .thenByDescending { copy -> copy.tiers.filterNot { it.isPool }.sumOf { it.items.size } }
        .thenByDescending { it.cardCount() }
        .thenByDescending { it.editedAt ?: 0 }
        .thenBy { it.uid }

/** Null when all of them went out as lists of their own: those are copies no more. */
fun List<TierList>.mainCopy(): TierList? = filter { it.publishedId == null }.minWithOrNull(mainFirst)
