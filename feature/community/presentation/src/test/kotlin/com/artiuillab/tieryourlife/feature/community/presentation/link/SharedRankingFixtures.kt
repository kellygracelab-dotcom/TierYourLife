package com.artiuillab.tieryourlife.feature.community.presentation.link

import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

private val names = listOf("Hereditary", "Moonlight", "Lady Bird", "The Witch", "Past Lives", "Uncut Gems", "Midsommar", "Aftersun", "Pearl")

/** Nine films: six placed, three left. */
internal val sharedRanking = SharedRanking(
    code = "k7mnp2xq",
    list = PublishedList(
        summary = PublishedListSummary(
            id = "a24",
            title = "Every A24 film",
            authorUid = "",
            authorName = "Olena M.",
            category = "film_tv",
            itemCount = names.size,
            updatedAtMillis = 0,
        ),
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = emptyList()),
            Tier(id = 1, label = "A", colorLight = "#C06A25", colorDark = "#F2B27A", items = emptyList()),
            Tier(id = 2, label = "B", colorLight = "#8C7A1C", colorDark = "#E3D27C", items = emptyList()),
        ),
        items = names.mapIndexed { at, name -> TierItem(at.toLong(), name, TestPictures.POSTER.takeIf { at % 2 == 0 }) },
    ),
    author = "Olena M.",
    listAvailable = true,
    rows = listOf(listOf(1, 0), listOf(2, 4, 3), listOf(5)),
    pool = listOf(6, 7, 8),
)
