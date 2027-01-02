package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus

/** One tier of a board, with how many cards it holds rather than the cards. */
data class TierCountRow(
    val id: Long,
    val tierListId: Long,
    val position: Int,
    val colorLight: String,
    val colorDark: String,
    val isPool: Boolean,
    val cards: Int,
)

/** Everything a list of boards draws, read in one transaction. */
data class SummaryRows(
    val boards: List<TierListEntity>,
    val tiers: List<TierCountRow>,
    val previews: Map<Long, List<String>>,
    /** By board, the card pictures somebody moved and where to. */
    val focuses: Map<Long, Map<String, CoverFocus>> = emptyMap(),
    /** The boards with a game from IGDB on them. */
    val withIgdb: Set<Long> = emptySet(),
)

/** A card picture somebody moved, with the board it is on. */
data class FocusedPictureRow(
    val tierListId: Long,
    val imageUrl: String,
    val focusX: Float,
    val focusY: Float,
    val focusZoom: Float,
)

/** Every tier of someone's boards, with how many cards it holds. */
internal const val TIER_COUNTS = """
    SELECT t.id, t.tierListId, t.position, t.colorLight, t.colorDark, t.isPool,
        (SELECT COUNT(*) FROM tier_items i WHERE i.tierId = t.id AND i.deletedAt IS NULL) AS cards
    FROM tiers t JOIN tier_lists l ON t.tierListId = l.id
    WHERE l.deletedAt IS NULL AND l.ownerUid IS :owner
    ORDER BY t.tierListId, t.position
"""

/** The card pictures somebody moved, on all their boards. */
internal const val FOCUSED_PICTURES = """
    SELECT t.tierListId AS tierListId, i.imageUrl AS imageUrl, i.focusX AS focusX, i.focusY AS focusY, i.focusZoom AS focusZoom
    FROM tier_items i JOIN tiers t ON i.tierId = t.id JOIN tier_lists l ON t.tierListId = l.id
    WHERE l.ownerUid IS :owner AND i.deletedAt IS NULL AND i.imageUrl IS NOT NULL
        AND i.focusX IS NOT NULL AND i.focusY IS NOT NULL AND i.focusZoom IS NOT NULL
"""

/** As PictureAttribution.isIgdb has it: by the attribution, or for a card without one by its picture's address. */
internal const val BOARDS_WITH_IGDB = """
    SELECT DISTINCT t.tierListId FROM tier_items i JOIN tiers t ON i.tierId = t.id JOIN tier_lists l ON t.tierListId = l.id
    WHERE l.ownerUid IS :owner AND i.deletedAt IS NULL
        AND (i.attribution LIKE '%"source":"igdb"%' OR (i.attribution IS NULL AND i.imageUrl LIKE 'https://images.igdb.com/%'))
"""

/** The trash, the last deleted first. */
internal const val DELETED_BOARDS = """
    SELECT l.id AS id, l.title AS title, l.deletedAt AS deletedAt, l.publishedId AS publishedId, l.rankingOf AS rankingOf,
        l.coverImageUrl AS coverImageUrl, l.coverImageUrls AS coverImageUrls, l.uid AS uid,
        (SELECT COUNT(*) FROM tier_items i
            JOIN tiers t ON i.tierId = t.id
            WHERE t.tierListId = l.id AND i.deletedAt IS NULL) AS itemCount,
        (SELECT COUNT(*) FROM tier_items i JOIN tiers t ON i.tierId = t.id WHERE t.tierListId = l.id AND i.note IS NOT NULL) AS notes
    FROM tier_lists l
    WHERE l.deletedAt IS NOT NULL AND l.ownerUid IS :owner
    ORDER BY l.deletedAt DESC
"""
