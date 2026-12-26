package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.pictureKey

/** One text of a copy: as it is [saved], and as the reader's language says it. */
data class Reworded(val saved: String, val shown: String)

data class TierWords(val label: Reworded? = null, val caption: Reworded? = null)

/**
 * A copy of somebody's list speaks the reader's language (Danylo, 26.12.2026), whatever language it was saved in.
 * What is saved stays as it was: these are only shown in its place, wherever a name is still the list's, in any of
 * its languages. A name the person gave is nobody's to translate. The same rule as the website's copyWords.ts.
 */
data class CopyWords(
    val title: Reworded? = null,
    /** By the card's uid. */
    val cards: Map<String, Reworded> = emptyMap(),
    /** By the tier's uid. */
    val tiers: Map<String, TierWords> = emptyMap(),
) {
    val isEmpty: Boolean get() = title == null && cards.isEmpty() && tiers.isEmpty()
}

/** Only its owner's: once it is a list of its own, its words are what everybody reads. */
val TierList.isPrivateCopy: Boolean get() = takenFrom != null && publishedId == null

private val SPACES = Regex("\\s+")

private fun String.plain(): String = replace(SPACES, " ").trim()

/** Whether [said] is how the list says [written]: as the author wrote it or in any of its languages. */
fun PublishedList.says(written: String, said: String): Boolean {
    val plain = said.plain()
    if (plain.isEmpty()) return false
    return written.plain() == plain || translations.byLocale.values.any { it[written]?.plain() == plain }
}

/** What to show in place of [copy]'s own words to a reader in [languageTag]. */
fun PublishedList.wordsFor(copy: TierList, languageTag: String): CopyWords {
    if (!copy.isPrivateCopy || copy.takenFrom != summary.id) return CopyWords()
    val read = translations.wordsIn(languageTag)
    return CopyWords(title = titleFor(copy, languageTag, read), cards = cardsFor(copy, read), tiers = tiersFor(copy, read))
}

private fun PublishedList.titleFor(copy: TierList, languageTag: String, read: Map<String, String>): Reworded? {
    val saved = copy.title.plain()
    val named = saved.isNotEmpty() && (summary.names.values + summary.title).any { it.plain() == saved }
    if (!named && !says(summary.title, copy.title)) return null
    return reworded(copy.title, summary.copy(title = read.textOf(summary.title)).titleIn(languageTag))
}

/**
 * A card knows its place in the list while the list is at the version it was saved from; after that, a card of the
 * list is the one with its picture. A copy that keeps places has them on the list's cards alone: the rest are its own.
 */
private fun PublishedList.cardsFor(copy: TierList, read: Map<String, String>): Map<String, Reworded> {
    val cards = copy.tiers.flatMap { it.items }.filter { it.uid.isNotEmpty() }
    val sameVersion = copy.originVersion == summary.updatedAtMillis
    val placed = cards.any { it.sourceIndex != null }
    val byPicture = if (sameVersion) emptyMap() else items.groupBy { pictureKey(it.imageUrl) }
    fun candidates(card: TierItem): List<TierItem> {
        val place = card.sourceIndex
        return when {
            placed && place == null -> emptyList()
            !sameVersion -> byPicture[pictureKey(card.imageUrl)].orEmpty()
            place == null -> items
            else -> listOfNotNull(items.getOrNull(place))
        }
    }
    return cards.mapNotNull { card ->
        val theirs = candidates(card).firstOrNull { says(it.title, card.title) } ?: return@mapNotNull null
        reworded(card.title, read.textOf(theirs.title))?.let { card.uid to it }
    }.toMap()
}

private fun PublishedList.tiersFor(copy: TierList, read: Map<String, String>): Map<String, TierWords> =
    copy.tiers.filterNot { it.isPool }.mapIndexedNotNull { index, tier ->
        // The tier at the same place first: two tiers may bear one name.
        val theirs = (listOfNotNull(tiers.getOrNull(index)) + tiers).firstOrNull { says(it.label, tier.label) }
        if (theirs == null || tier.uid.isEmpty()) return@mapIndexedNotNull null
        val said = tier.caption
        val written = theirs.caption
        val caption = if (said != null && written != null && says(written, said)) reworded(said, read.textOf(written)) else null
        TierWords(reworded(tier.label, read.textOf(theirs.label)), caption).takeIf { it != TierWords() }?.let { tier.uid to it }
    }.toMap()

private fun reworded(saved: String, shown: String): Reworded? = Reworded(saved, shown).takeIf { saved != shown }

/** The copy as it is shown; a text changed since [words] were found stays as it is. */
fun TierList.inWords(words: CopyWords): TierList {
    if (words.isEmpty || !isPrivateCopy) return this
    return copy(
        title = title.shownBy(words.title),
        tiers = tiers.map { tier ->
            val said = words.tiers[tier.uid]
            tier.copy(
                label = tier.label.shownBy(said?.label),
                caption = tier.caption?.shownBy(said?.caption),
                items = tier.items.map { it.copy(title = it.title.shownBy(words.cards[it.uid])) },
            )
        },
    )
}

fun String.shownBy(words: Reworded?): String = if (words != null && words.saved == this) words.shown else this
