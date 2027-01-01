package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.res.Resources
import android.net.Uri
import com.artiuillab.tieryourlife.core.theme.ui.wholeNumber
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What the sheet is made of, for tests. */
object ShareTestTags {
    const val SHEET = "share_image_sheet"
    const val PREVIEW = "share_image_preview"
    const val WHOLE_SCREEN = "share_image_whole_screen"
    const val PROGRESS = "share_image_progress"
    const val WHOLE_LIST = "share_image_whole"
    const val SHORT = "share_image_short"
    const val LINE = "share_link_line"
    const val PUBLISH = "share_publish"
    const val SHARE_LINK = "share_image_link"
    const val SHARE_IMAGE = "share_image_send"
    const val TURN_OFF_LINK = "share_own_link_off"
    const val ORIGINAL_LINK = "share_original_link"
    const val SHOW_IN_RANKINGS = "share_ranking_show"
    const val RANKING_SHEET = "show_ranking_sheet"
    const val RANKING_GO = "show_ranking_go"
    const val RANKING_NOT_NOW = "show_ranking_not_now"
}

/** The words the picture carries. [ownName] is whoever placed the rows, named only on a list published under that name. */
internal fun pictureWords(resources: Resources, list: TierList, ownName: String?): PictureWords {
    val ranked = list.tiers.filterNot { it.isPool }.sumOf { it.items.size }
    val author = ownName?.takeIf { it.isNotBlank() && list.publishedId != null && !list.anonymous }
    val count = resources.getQuantityString(R.plurals.share_cards_ranked, ranked, ranked)
    val host = SHARE_LINK.removePrefix("https://")
    return PictureWords(
        // A copy of someone else's list says whose rows these are, under the title everybody else ranks too.
        byLine = if (list.isRankingOfAnothers) {
            resources.getString(R.string.share_picture_my_ranking) + " · " + resources.getQuantityString(R.plurals.board_cards_count, ranked, ranked)
        } else {
            listOfNotNull(author?.let { resources.getString(R.string.share_by_author, it) }, count).joinToString(" · ")
        },
        author = author,
        footer = list.publishedId?.let { publishedListLink(it).removePrefix("https://") } ?: resources.getString(R.string.share_rank_yourself, host),
        shortFooter = host,
        nothingYet = resources.getString(R.string.share_nothing_yet),
        cards = { resources.getQuantityString(R.plurals.board_cards_count, it, it) },
        seeAll = { resources.getQuantityString(R.plurals.share_see_all, it, it) },
        more = { "+" + resources.wholeNumber(it) },
    )
}

/**
 * As Share link says it, so the picture and the link speak alike; a list not out yet has the title and where to rank
 * it. So has one whose rows are not [mine]: «My S tier» would be about somebody else's.
 */
internal fun captionFor(resources: Resources, list: TierList, mine: Boolean): String {
    val id = list.publishedId
    if (id != null && mine) return shareLinkText(resources, list, publishedListLink(id))
    return resources.getString(R.string.share_caption, list.title, (id ?: list.takenFrom)?.let(::publishedListLink) ?: SHARE_LINK)
}

/** Saved from someone else's list and never published as one's own. */
internal val TierList.isRankingOfAnothers: Boolean get() = takenFrom != null && publishedId == null

/** As a published list's page is reached; the same link Copy link gives. */
fun publishedListLink(publishedId: String): String = "$SHARE_LINK/l/${Uri.encode(publishedId)}"
