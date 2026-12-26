package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.LinkBodyDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedTierDto
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** The longest tier word a link keeps. */
private const val MAX_TIER_WORD = 80
private const val MAX_CARD_KEY = 100

/** Control characters, half characters and line breaks: a board takes them in a uid, a link does not. */
private val NOT_IN_A_KEY = Regex("""[\p{Cc}\p{Cs}\p{Zl}\p{Zp}]""")
private val FORMER_CARD_KEY = Regex("[A-Za-z0-9_-]{1,64}")

/** A placing as its link takes it, all but its own cards: those by the names the link calls them, in the order of N+k. */
internal class LinkedBoard(val body: LinkBodyDto, val ownCards: Map<String, TierItem>, private val count: Int) {

    /** The same placing with these of its own cards, by their names here, and none of the others. */
    fun withOnly(names: List<String>): LinkBodyDto {
        val here = ownCards.keys.toList()
        fun List<Int>.numbered() = mapNotNull { at ->
            if (at < count) at else names.indexOf(here[at - count]).takeIf { it >= 0 }?.let { count + it }
        }
        return body.copy(rows = body.rows.map { it.numbered() }, poolOrder = body.poolOrder.numbered())
    }

    /** What the card a link was told of as [former] is called now, when only the rule for its name changed. */
    fun nowCalled(former: String): String? =
        if (former in ownCards) null else ownCards.entries.firstOrNull { it.value.formerLinkKey == former }?.key
}

/** What a link calls this card of one's own, here and on the website: its uid, if the server takes it. */
internal val TierItem.linkKey: String
    get() = uid.takeIf { it.length in 1..MAX_CARD_KEY && it == it.trim() && NOT_IN_A_KEY !in it } ?: "card$id"

/** What it was called while the server refused a uid like `tmdb:603`: links made then still say so. */
internal val TierItem.formerLinkKey: String get() = uid.takeIf(FORMER_CARD_KEY::matches) ?: "card$id"

/** This copy of [source] as a link's placing: whatever of the list it no longer has is said to be taken off. */
internal fun TierList.linkedTo(source: PublishedListDto): LinkedBoard {
    val count = source.items.size
    val positions = mutableMapOf<Long, Int>()
    val taken = mutableSetOf<Int>()
    val own = mutableListOf<TierItem>()
    val cards = tiers.flatMap { it.items }
    // A copy from before cards remembered their place in the list finds them by name.
    val named = if (cards.all { it.sourceIndex == null }) source.items.map { it.title } else emptyList()
    fun placeOf(card: TierItem): Int? = card.sourceIndex ?: named.indices.firstOrNull { at ->
        at !in taken && card.title.isNotBlank() && (named[at] == card.title || source.translations.values.any { it[named[at]] == card.title })
    }
    cards.forEach { card ->
        val at = placeOf(card)?.takeIf { it in 0 until count && taken.add(it) }
        if (at == null) own += card
        positions[card.id] = at ?: (count + own.lastIndex)
    }
    val (pool, ranked) = tiers.partition { it.isPool }
    val words = ranked.wordsOver(source)
    val body = LinkBodyDto(
        version = source.updatedAt,
        rows = ranked.map { tier -> tier.items.map { positions.getValue(it.id) } },
        poolOrder = pool.flatMap { it.items }.map { positions.getValue(it.id) },
        removed = source.items.indices.filterNot { it in taken }.ifEmpty { null },
        tierLabels = words?.takeIf { labels -> labels.any { it != null } },
        tiers = if (words == null) ranked.map { PublishedTierDto(it.label.trim().shortened(), it.caption, it.colorLight, it.colorDark) } else null,
    )
    return LinkedBoard(body, own.associateBy { it.linkKey }, count)
}

/** These tiers' own words, null where they are the list's; null for all when more than the words is their own. */
private fun List<Tier>.wordsOver(source: PublishedListDto): List<String?>? {
    // A house list saved in another language says the same, not something of the reader's own.
    fun same(mine: String?, theirs: String?): Boolean {
        val (here, there) = mine.orEmpty() to theirs.orEmpty()
        return here == there || source.translations.values.any { it[there] == here }
    }
    val listsTiers = size == source.tiers.size &&
        zip(source.tiers).all { (mine, theirs) ->
        same(mine.caption, theirs.caption) && mine.colorLight.equals(theirs.colorLight, true) && mine.colorDark.equals(theirs.colorDark, true)
    }
    if (!listsTiers) return null
    return zip(source.tiers) { mine, theirs -> if (same(mine.label, theirs.label)) null else mine.label.trim().shortened() }
}

private fun String.shortened(): String {
    val cut = take(MAX_TIER_WORD)
    // Never half a character.
    return (if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut).trimEnd()
}
