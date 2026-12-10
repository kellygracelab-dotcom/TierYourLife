package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedItemDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.RankingDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ShownRankingDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toDomain
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ShownRanking
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.cardTitleAsRead

internal fun ShownRankingDto.toShown() = ShownRanking(
    ranking = Ranking(
        uid = uid,
        authorName = shownAuthorName(authorName, authorNameMissing),
        authorPhotoUrl = authorPhotoUrl,
        arrangement = arrangement,
        tierLabels = tierLabels,
        updatedAtMillis = updatedAtMs,
        mine = true,
        rows = rows,
        addedCards = addedCards.toAddedCards(),
        allRows = allRows,
    ),
    created = created,
)

internal fun RankingDto.toDomain() = Ranking(
    uid = uid,
    authorName = shownAuthorName(authorName, authorNameMissing),
    authorPhotoUrl = authorPhotoUrl,
    arrangement = arrangement,
    tierLabels = tierLabels,
    updatedAtMillis = updatedAtMs,
    mine = mine,
    rows = rows,
    likedByMe = likedByMe,
    addedCards = addedCards.toAddedCards(),
    allRows = allRows,
)

/** A reader's own cards as the board draws them; the ids are placeholders the arrangement replaces. */
private fun List<PublishedItemDto>.toAddedCards(): List<TierItem> = mapIndexed { index, item ->
    TierItem(id = index.toLong(), title = cardTitleAsRead(item.title, item.imageUrl != null), imageUrl = item.imageUrl, credit = item.credit, attribution = item.attribution?.toDomain())
}

/**
 * Blank when the server's name is only its stand-in for none (Codex BU12, PX21), so the app says it in
 * the reader's language; a person who chose the name "Anonymous" keeps it, and so does anything older.
 */
internal fun shownAuthorName(name: String, missing: Boolean): String = if (missing) "" else name
