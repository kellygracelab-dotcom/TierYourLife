package com.artiuillab.tieryourlife.feature.tier.domain.model

/** Whether any card of the list, in the tray too, is a game from IGDB. */
val TierList.hasIgdbGames: Boolean
    get() = tiers.any { tier -> tier.items.any { PictureAttribution.isIgdb(it.imageUrl, it.attribution) } }

val CatalogueItem.isIgdbGame: Boolean
    get() = source == PictureAttribution.IGDB || PictureAttribution.isIgdb(imageUrl, attribution)
