package com.artiuillab.tieryourlife.feature.tier.domain.model

/**
 * The published list against the author's own, as the Update window shows it
 * (Designer 14.12): what «Yours» adds, takes away and moves, tier by tier,
 * and which of the list's own fields differ. Cards are matched by [CardKey],
 * a picture's lasting identity or the card's name, never by an address that a
 * poster refresh may change. Worked out once, in one pass, for lists of 2,000.
 */
data class ListComparison(
    val tiers: List<TierComparison>,
    val fields: Set<ListField>,
) {
    val added: Int get() = tiers.sumOf { tier -> tier.yours.count { it.mark is CardMark.Added } }
    val removed: Int get() = tiers.sumOf { tier -> tier.published.count { it.mark is CardMark.Removed } }
    val moved: Int get() = tiers.sumOf { tier -> tier.yours.count { it.mark is CardMark.MovedFrom || it.mark == CardMark.Reordered } }

    /** Nothing that a reader would see differs: an Update has nothing to say. */
    val same: Boolean get() = fields.isEmpty() && tiers.none { it.differs }
}

enum class ListField { Title, Cover, Topic, Tiers }

/** A tier as each side has it; a tier only one side has is empty on the other. */
data class TierComparison(
    val label: String,
    val colorLight: String,
    val colorDark: String,
    val published: List<ComparedCard>,
    val yours: List<ComparedCard>,
) {
    val differs: Boolean get() = published.any { it.mark != null } || yours.any { it.mark != null } || published.size != yours.size
}

data class ComparedCard(val item: TierItem, val mark: CardMark?)

sealed interface CardMark {
    /** In «Yours» only. */
    data object Added : CardMark

    /** In «Published» only. */
    data object Removed : CardMark

    /** On «Published»: where «Yours» put it. */
    data class MovedTo(val tier: String) : CardMark

    /** On «Yours»: where «Published» had it. */
    data class MovedFrom(val tier: String) : CardMark

    /** The same tier, another place in it. */
    data object Reordered : CardMark
}

/** What says two cards are the same card. */
fun interface CardKey {
    fun of(item: TierItem): String
}

/** A card's name, folded, and what its picture is, as the server tells ([PictureIdentity]). */
class NameAndPicture(private val pictureOf: (TierItem) -> String? = PictureIdentity::of) : CardKey {
    override fun of(item: TierItem): String {
        val name = item.title.trim().lowercase()
        val picture = pictureOf(item)
        return if (picture == null) name else "$name\u0000$picture"
    }
}

/**
 * [published] against [yours]; only the ranked tiers count, as only they are
 * published. Tiers pair by their place, as the list's tiers do.
 */
fun compareLists(
    published: TierList,
    yours: TierList,
    key: CardKey,
    fields: Set<ListField> = fieldsThatDiffer(published, yours),
): ListComparison {
    val theirs = published.tiers.filterNot { it.isPool }
    val mine = yours.tiers.filterNot { it.isPool }
    val whereTheirs = placesOf(theirs, key)
    val whereMine = placesOf(mine, key)
    val count = maxOf(theirs.size, mine.size)
    val tiers = (0 until count).map { index ->
        val before = theirs.getOrNull(index)
        val after = mine.getOrNull(index)
        val named = after ?: before!!
        val publishedMarks = arrayOfNulls<CardMark>(before?.items?.size ?: 0)
        val yourMarks = arrayOfNulls<CardMark>(after?.items?.size ?: 0)
        // Cards both sides keep in this tier, in your order, with their published place.
        val stayed = ArrayList<Pair<Int, Int>>()
        for (position in yourMarks.indices) {
            val (k, n) = whereMine.at(index, position)
            val there = whereTheirs.byKey[k]?.getOrNull(n)
            yourMarks[position] = when {
                there == null -> CardMark.Added
                there.tier != index -> CardMark.MovedFrom(theirs[there.tier].label)
                else -> null.also { stayed += position to there.position }
            }
        }
        for (position in publishedMarks.indices) {
            val (k, n) = whereTheirs.at(index, position)
            val there = whereMine.byKey[k]?.getOrNull(n)
            publishedMarks[position] = when {
                there == null -> CardMark.Removed
                there.tier != index -> CardMark.MovedTo(mine[there.tier].label)
                else -> null
            }
        }
        // Only the fewest cards that explain the new order count as moved: one card
        // taken out higher up shifts every place below it, and those did not move.
        val kept = longestRising(stayed.map { it.second })
        stayed.forEachIndexed { i, (yourPlace, theirPlace) ->
            if (i !in kept) {
                yourMarks[yourPlace] = CardMark.Reordered
                publishedMarks[theirPlace] = CardMark.Reordered
            }
        }
        TierComparison(
            label = named.label,
            colorLight = named.colorLight,
            colorDark = named.colorDark,
            published = before?.items.orEmpty().mapIndexed { i, item -> ComparedCard(item, publishedMarks[i]) },
            yours = after?.items.orEmpty().mapIndexed { i, item -> ComparedCard(item, yourMarks[i]) },
        )
    }
    val reshaped = theirs.size != mine.size || theirs.zip(mine).any { (a, b) -> a.label != b.label }
    return ListComparison(tiers, if (reshaped) fields + ListField.Tiers else fields)
}

/** The indexes of one longest strictly rising run in [values], in O(n log n). */
internal fun longestRising(values: List<Int>): Set<Int> {
    if (values.isEmpty()) return emptySet()
    val tails = IntArray(values.size)
    val before = IntArray(values.size) { -1 }
    var length = 0
    for (i in values.indices) {
        var low = 0
        var high = length
        while (low < high) {
            val mid = (low + high) ushr 1
            if (values[tails[mid]] < values[i]) low = mid + 1 else high = mid
        }
        if (low > 0) before[i] = tails[low - 1]
        tails[low] = i
        if (low == length) length++
    }
    val kept = HashSet<Int>(length * 2)
    var at = tails[length - 1]
    while (at >= 0) {
        kept += at
        at = before[at]
    }
    return kept
}

fun fieldsThatDiffer(published: TierList, yours: TierList): Set<ListField> = buildSet {
    if (published.title.trim() != yours.title.trim()) add(ListField.Title)
    // A collage the published side does not show is not compared: only the one picture both say.
    if (yours.coverImageUrls.isEmpty() && PictureIdentity.of(published.coverImageUrl) != PictureIdentity.of(yours.coverImageUrl)) add(ListField.Cover)
    if (published.topicId != yours.topicId && yours.topicId != null) add(ListField.Topic)
}

private data class Place(val tier: Int, val position: Int)

/** Where each occurrence of a card stands, its n-th copy paired with the other side's n-th. */
private class Places(val byKey: Map<String, List<Place>>, private val keys: Array<Array<String>>, private val occurrence: Array<IntArray>) {
    fun at(tier: Int, position: Int): Pair<String, Int> = keys[tier][position] to occurrence[tier][position]
}

private fun placesOf(tiers: List<Tier>, key: CardKey): Places {
    val byKey = HashMap<String, MutableList<Place>>()
    val keys = Array(tiers.size) { t -> Array(tiers[t].items.size) { "" } }
    val occurrence = Array(tiers.size) { t -> IntArray(tiers[t].items.size) }
    tiers.forEachIndexed { t, tier ->
        tier.items.forEachIndexed { p, item ->
            val k = key.of(item)
            val list = byKey.getOrPut(k) { mutableListOf() }
            keys[t][p] = k
            occurrence[t][p] = list.size
            list += Place(t, p)
        }
    }
    return Places(byKey, keys, occurrence)
}
