package com.artiuillab.tieryourlife.feature.tier.domain.sync

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import java.security.MessageDigest

/**
 * Sibling to [BoardFingerprint], separate on purpose: that one asks "have two
 * phones the same board", this one "is the copy in the feed still what this
 * board says". Covers what `toRequest` sends; the display mode never
 * travels, so changing it does not leave the copy behind. The topic counts by
 * name, which stays the same while the server turns a new name into an id.
 */
object PublishFingerprint {

    /** Of a list whose content this phone never saw sent; no digest is ever this, so the board reads as behind. */
    const val UNKNOWN = "unknown"

    /**
     * Since Codex A06 the rows count too: S=[a, b], A=[c] and S=[a], A=[b, c]
     * send the same cards in the same order, only in other tiers.
     */
    fun of(list: TierList, pictureIdOf: (String?) -> String?): String = VERSION + digest(list, pictureIdOf, rows = true)

    /** Whether [stored] is still what [list] would send; one kept from before rows counted is read as it was made. */
    fun holds(stored: String, list: TierList, pictureIdOf: (String?) -> String?): Boolean =
        stored == if (isLegacy(stored)) legacyOf(list, pictureIdOf) else of(list, pictureIdOf)

    /** As fingerprints were made before rows counted, to read one kept from then. */
    fun legacyOf(list: TierList, pictureIdOf: (String?) -> String?): String = digest(list, pictureIdOf, rows = false)

    /** Made before rows counted: it cannot tell a card moved across a tier boundary, so the list is asked once. */
    fun isLegacy(stored: String): Boolean = stored != UNKNOWN && !stored.startsWith(VERSION)

    private fun digest(list: TierList, pictureIdOf: (String?) -> String?, rows: Boolean): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun eat(value: String?) {
            // Length-prefixed, so "ab" + "c" is not "a" + "bc".
            digest.update(
                if (value == null) NOTHING.toByteArray() else "${value.length}:$value|".toByteArray(),
            )
        }

        eat(list.title)
        eat(list.category)
        eat(picture(list.coverImageUrl, pictureIdOf))
        list.coverImageUrls.forEach { eat(picture(it, pictureIdOf)) }

        list.tiers.filterNot { it.isPool }.forEach { tier ->
            eat(tier.label)
            eat(tier.caption)
            eat(tier.colorLight)
            eat(tier.colorDark)
        }
        // Every card, in the order publishing sends them, each row opened by a mark.
        list.tiers.forEach { tier ->
            if (rows) digest.update(ROW.toByteArray())
            tier.items.forEach { item ->
                eat(item.title)
                eat(picture(item.imageUrl, pictureIdOf))
                // A mark no eaten value starts with, and only when there is one: older copies keep their fingerprint.
                item.credit?.let { credit ->
                    digest.update(CREDIT.toByteArray())
                    eat(credit)
                }
            }
        }
        // Only when true, last: every copy published before this keeps its fingerprint, and is not suddenly behind.
        if (list.anonymous) eat(ANONYMOUS)
        (list.topicName ?: list.newTopicName)?.let { topic ->
            digest.update(TOPIC.toByteArray())
            eat(topic)
        }

        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    /** Our own picture by its stored name, never the local path, which differs between phones. */
    private fun picture(imageUrl: String?, pictureIdOf: (String?) -> String?): String? =
        imageUrl?.takeIf { it.startsWith("https://") } ?: pictureIdOf(imageUrl)

    /** Distinguishes an absent field from an empty one. */
    private const val NOTHING = "~|"

    private const val ANONYMOUS = "anonymous"

    // Neither a digit nor "~": nothing [eat] writes begins like these.
    private const val CREDIT = "&"
    private const val TOPIC = "#"
    private const val ROW = "/"

    private const val VERSION = "v2:"
}
