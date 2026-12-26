package com.artiuillab.tieryourlife.feature.community.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.titleIn
import com.artiuillab.tieryourlife.feature.community.presentation.list.ListPreview
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import kotlinx.serialization.Serializable
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic as TopicModel

sealed interface CommunityRoute {
    /**
     * The id, and what the card that was tapped already showed: the screen
     * draws the header and the rows, with a blank card for every card, at
     * once and fills the cards in when the answer lands. Optional, since
     * moderation opens a list by its id alone.
     */
    @Serializable
    data class CommunityList(
        val publishedId: String,
        val title: String? = null,
        val authorName: String? = null,
        val itemCount: Int = 0,
        /** Hex colours joined with commas: one string travels through a route and a handle alike. */
        val tierColors: String? = null,
        /** Cards per tier, the pool last, joined the same way. */
        val tierCounts: String? = null,
        val authorUid: String? = null,
        val authorPhotoUrl: String? = null,
        val mine: Boolean = false,
        val anonymous: Boolean = false,
        val section: String? = null,
        val rankingCount: Int = 0,
        /** Whether the reader follows the author is known, and then [following] says it. */
        val followKnown: Boolean = false,
        val following: Boolean = false,
        val basedOnId: String? = null,
        val basedOnTitle: String? = null,
        val basedOnAuthor: String? = null,
        /** Asked for from its own board: the page stays, rather than handing back to the board it came from. */
        val fromBoard: Boolean = false,
        /** From Continue in one's lists: the game put down on this list comes up as the page opens. */
        val resumeGame: Boolean = false,
        /** "Try a ready list": the page opens on Mine, to be ranked, as the site's does (PARITY 4.9). */
        val rankFirst: Boolean = false,
        /** The card's first pictures, one address a line. */
        val previewImages: String? = null,
        /** Opened from New's row or the feed's top, as the server names it: it counts where lists are opened from. */
        val openedFrom: String? = null,
    ) : CommunityRoute {

        fun preview(): ListPreview? = title?.let { known ->
            ListPreview(
                title = known,
                authorName = authorName,
                itemCount = itemCount,
                tierColors = tierColors?.split(',')?.filter(String::isNotEmpty).orEmpty(),
                tierCounts = tierCounts?.split(',')?.mapNotNull(String::toIntOrNull).orEmpty(),
                authorUid = authorUid.orEmpty(),
                authorPhotoUrl = authorPhotoUrl,
                mine = mine,
                anonymous = anonymous,
                section = section,
                rankingCount = rankingCount,
                viewerFollowsAuthor = following.takeIf { followKnown },
                basedOn = basedOnId?.let { BasedOn(id = it, title = basedOnTitle.orEmpty(), authorName = basedOnAuthor.orEmpty()) },
                previewImages = previewImages?.lines()?.filter(String::isNotBlank).orEmpty(),
            )
        }

        companion object {
            /** [languageTag] is the app's, so the title the card showed is the one the page opens with. */
            fun of(summary: PublishedListSummary, languageTag: String = "", fresh: Boolean = false) = CommunityList(
                publishedId = summary.id,
                title = summary.titleIn(languageTag),
                // A list that stands without an author has no name to show.
                authorName = summary.authorName.takeUnless { summary.editorial },
                itemCount = summary.itemCount,
                tierColors = summary.tierColors.joinToString(",").takeIf { it.isNotEmpty() },
                tierCounts = summary.tierCounts.joinToString(",").takeIf { it.isNotEmpty() },
                authorUid = summary.authorUid.takeUnless { summary.editorial },
                authorPhotoUrl = summary.authorPhotoUrl.takeUnless { summary.editorial },
                mine = summary.mine,
                anonymous = summary.anonymous,
                section = summary.category,
                rankingCount = summary.rankingCount,
                followKnown = summary.viewerFollowsAuthor != null,
                following = summary.viewerFollowsAuthor == true,
                basedOnId = summary.basedOn?.id,
                basedOnTitle = summary.basedOn?.title,
                basedOnAuthor = summary.basedOn?.authorName,
                previewImages = summary.previewImages.joinToString("\n").takeIf { it.isNotEmpty() },
                openedFrom = when {
                    summary.featured -> OpenedFrom.Featured.wire
                    fresh -> OpenedFrom.New.wire
                    else -> null
                },
            )
        }
    }

    /** What a link to somebody's placing, `/r/{code}`, opens. */
    @Serializable
    data class SharedRanking(val code: String) : CommunityRoute

    /** Name and face travel so the header is right before the lists arrive. */
    @Serializable
    data class Author(
        val authorUid: String,
        val authorName: String,
        val authorPhotoUrl: String? = null,
    ) : CommunityRoute

    /** [pane] as the server names queues, from «Waiting for you»: Admin opens on it. */
    @Serializable
    data class Moderation(val pane: String? = null) : CommunityRoute

    /**
     * One section's page (§3): its topics, then its lists.
     * [sectionId] is any section's id; one the phone does not know yet is asked about.
     */
    @Serializable
    data class Section(val sectionId: String) : CommunityRoute

    /** Everyone this person follows, with a way to stop. */
    @Serializable
    data object Following : CommunityRoute

    /** Every section, where Home has no room for them all. */
    @Serializable
    data object AllSections : CommunityRoute

    /** The proposal form; [fileUnder] is the section of the list it was opened from, if any. */
    @Serializable
    data class ProposeSection(val fileUnder: String? = null, val name: String? = null) : CommunityRoute

    /**
     * One topic's page. The name and section travel so the header is right
     * before the server answers; a chip that knows only the id sends the id.
     */
    @Serializable
    data class Topic(
        val topicId: String,
        val name: String? = null,
        /** A section id; null while the topic waits. */
        val section: String? = null,
        /** Its own picture, as the tile showed it, so the page opens on it rather than on the section's art. */
        val picture: String? = null,
        /** Which part of it shows, as "x,y,zoom", so the page opens on the same part the tile did. */
        val pictureFocus: String? = null,
    ) : CommunityRoute {
        companion object {
            fun of(topic: TopicModel) = Topic(
                topicId = topic.id,
                name = topic.name,
                section = topic.section,
                picture = topic.pictureUrl,
                pictureFocus = topic.pictureFocus?.let { "${it.x},${it.y},${it.zoom}" },
            )
        }

        /** Null for anything that does not read as three numbers; a centre chosen on purpose stays. */
        val focus: CoverFocus?
            get() = pictureFocus?.split(',')?.mapNotNull(String::toFloatOrNull)?.takeIf { it.size == 3 }
                ?.let { (x, y, zoom) -> CoverFocus(x, y, zoom).inRange() }
    }
}

/**
 * The route read straight from the handle, by property name, as Navigation
 * stores it. toRoute() would do the same through Android's Bundle, which
 * keeps a view model off the JVM. RouteFromHandleTest holds the two equal.
 */
internal fun SavedStateHandle.communityListRoute() = CommunityRoute.CommunityList(
    publishedId = required(CommunityRoute.CommunityList::publishedId.name),
    title = get<String>(CommunityRoute.CommunityList::title.name),
    authorName = get<String>(CommunityRoute.CommunityList::authorName.name),
    itemCount = get<Int>(CommunityRoute.CommunityList::itemCount.name) ?: 0,
    tierColors = get<String>(CommunityRoute.CommunityList::tierColors.name),
    tierCounts = get<String>(CommunityRoute.CommunityList::tierCounts.name),
    authorUid = get<String>(CommunityRoute.CommunityList::authorUid.name),
    authorPhotoUrl = get<String>(CommunityRoute.CommunityList::authorPhotoUrl.name),
    mine = get<Boolean>(CommunityRoute.CommunityList::mine.name) ?: false,
    anonymous = get<Boolean>(CommunityRoute.CommunityList::anonymous.name) ?: false,
    section = get<String>(CommunityRoute.CommunityList::section.name),
    rankingCount = get<Int>(CommunityRoute.CommunityList::rankingCount.name) ?: 0,
    followKnown = get<Boolean>(CommunityRoute.CommunityList::followKnown.name) ?: false,
    following = get<Boolean>(CommunityRoute.CommunityList::following.name) ?: false,
    basedOnId = get<String>(CommunityRoute.CommunityList::basedOnId.name),
    basedOnTitle = get<String>(CommunityRoute.CommunityList::basedOnTitle.name),
    basedOnAuthor = get<String>(CommunityRoute.CommunityList::basedOnAuthor.name),
    fromBoard = get<Boolean>(CommunityRoute.CommunityList::fromBoard.name) ?: false,
    resumeGame = get<Boolean>(CommunityRoute.CommunityList::resumeGame.name) ?: false,
    rankFirst = get<Boolean>(CommunityRoute.CommunityList::rankFirst.name) ?: false,
    previewImages = get<String>(CommunityRoute.CommunityList::previewImages.name),
    openedFrom = get<String>(CommunityRoute.CommunityList::openedFrom.name),
)

internal fun SavedStateHandle.sharedRankingRoute() = CommunityRoute.SharedRanking(
    code = required(CommunityRoute.SharedRanking::code.name),
)

internal fun SavedStateHandle.authorRoute() = CommunityRoute.Author(
    authorUid = required(CommunityRoute.Author::authorUid.name),
    authorName = required(CommunityRoute.Author::authorName.name),
    authorPhotoUrl = get<String>(CommunityRoute.Author::authorPhotoUrl.name),
)

internal fun SavedStateHandle.topicRoute() = CommunityRoute.Topic(
    topicId = required(CommunityRoute.Topic::topicId.name),
    name = get<String>(CommunityRoute.Topic::name.name),
    section = get<String>(CommunityRoute.Topic::section.name),
    picture = get<String>(CommunityRoute.Topic::picture.name),
    pictureFocus = get<String>(CommunityRoute.Topic::pictureFocus.name),
)

internal fun SavedStateHandle.proposeSectionRoute() = CommunityRoute.ProposeSection(
    fileUnder = get<String>(CommunityRoute.ProposeSection::fileUnder.name),
    name = get<String>(CommunityRoute.ProposeSection::name.name),
)

internal fun SavedStateHandle.sectionRoute() = CommunityRoute.Section(
    sectionId = required(CommunityRoute.Section::sectionId.name),
)

private fun <T : Any> SavedStateHandle.required(key: String): T =
    checkNotNull(get<T>(key)) { "Route argument $key is missing" }
