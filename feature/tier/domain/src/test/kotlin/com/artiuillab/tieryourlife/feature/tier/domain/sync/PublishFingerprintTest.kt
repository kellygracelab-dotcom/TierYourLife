package com.artiuillab.tieryourlife.feature.tier.domain.sync

import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Has to notice everything publishing sends and nothing else. Noticing too
 * much is worse: it puts an Update button on a board with nothing to send.
 */
class PublishFingerprintTest {

    @Test
    fun aBoardThatHasNotChanged_looksTheSame() {
        assertEquals(print(board()), print(board()))
    }

    @Test
    fun renamingTheBoard_showsUp() {
        assertNotEquals(print(board()), print(board(title = "Shows")))
    }

    @Test
    fun movingToAnotherCategory_showsUp() {
        assertNotEquals(print(board()), print(board(category = ListCategory.Anime.id)))
    }

    @Test
    fun goingAnonymous_showsUp() {
        assertNotEquals(print(board()), print(board().copy(anonymous = true)))
    }

    // A list published before the flag existed must not suddenly read as behind.
    @Test
    fun aListThatIsNotAnonymous_keepsTheFingerprintItHadBeforeTheFlag() {
        val bare = TierList(id = 1, title = "T", tiers = emptyList())

        assertEquals("v2:" + sha256("1:T|~|~|"), print(bare))
        assertEquals("v2:" + sha256("1:T|~|~|9:anonymous|"), print(bare.copy(anonymous = true)))
    }

    // The topic travels with every publish: choosing another leaves the copy out there behind.
    @Test
    fun choosingAnotherTopic_orNone_showsUp() {
        val filed = board().copy(topicId = "t1", topicName = "Oscars")

        assertNotEquals(print(filed), print(board().copy(topicId = "t2", topicName = "Cannes")))
        assertNotEquals(print(filed), print(board()))
        assertNotEquals(print(board()), print(board().copy(newTopicName = "Festivals")))
    }

    // Publishing turns a new name into an id; the board recorded that way is the copy it sent.
    @Test
    fun aNewTopicTheServerGaveAnId_looksTheSame() {
        val named = board().copy(newTopicName = "Festivals")
        val recorded = board().copy(topicId = "t9", topicName = "Festivals", newTopicName = "Festivals")

        assertEquals(print(named), print(recorded))
        assertEquals(print(named), print(board().copy(topicId = "t9", topicName = "Festivals")))
    }

    @Test
    fun changingACardsCredit_showsUp() {
        val credited = board().copy(tiers = board().tiers.map { tier -> tier.copy(items = tier.items.map { it.copy(credit = "© Jane Doe") }) })
        val otherCredit = board().copy(tiers = board().tiers.map { tier -> tier.copy(items = tier.items.map { it.copy(credit = "© John Roe") }) })

        assertNotEquals(print(board()), print(credited))
        assertNotEquals(print(credited), print(otherCredit))
    }

    // A board with no topic and no credits was published before either counted, and stays as it was.
    @Test
    fun aListWithoutTopicOrCredits_keepsTheFingerprintItHadBefore() {
        val bare = TierList(id = 1, title = "T", tiers = emptyList())

        assertEquals("v2:" + sha256("1:T|~|~|"), print(bare.copy(topicTakenOff = true)))
    }

    // Codex A06: the same cards in the same order, one moved across the boundary to the next tier.
    @Test
    fun movingBoundaryCardChangesPublishFingerprint() {
        val before = rows(listOf("a", "b"), listOf("c"), pool = listOf("d"))
        val after = rows(listOf("a"), listOf("b", "c"), pool = listOf("d"))
        val intoThePool = rows(listOf("a", "b"), emptyList(), pool = listOf("c", "d"))

        assertNotEquals(print(before), print(after))
        assertNotEquals(print(before), print(intoThePool))
        assertTrue(PublishFingerprint.holds(print(before), before, ::ownName))
        assertFalse(PublishFingerprint.holds(print(before), after, ::ownName))
    }

    // One kept from before rows counted is read as it was made: not behind for that alone.
    @Test
    fun aFingerprintFromBeforeRowsCounted_stillHolds_andIsAskedAboutOnce() {
        val board = rows(listOf("a", "b"), listOf("c"), pool = emptyList())
        val legacy = sha256Of(board)

        assertEquals(legacy, PublishFingerprint.legacyOf(board, ::ownName))
        assertTrue(PublishFingerprint.isLegacy(legacy))
        assertTrue(PublishFingerprint.holds(legacy, board, ::ownName))
        // It cannot see the move: that is why the list is asked once.
        assertTrue(PublishFingerprint.holds(legacy, rows(listOf("a"), listOf("b", "c"), pool = emptyList()), ::ownName))
        assertFalse(PublishFingerprint.holds(legacy, rows(listOf("a", "b"), listOf("e"), pool = emptyList()), ::ownName))
        assertFalse(PublishFingerprint.isLegacy(print(board)))
        assertFalse(PublishFingerprint.isLegacy(PublishFingerprint.UNKNOWN))
        assertFalse(PublishFingerprint.holds(PublishFingerprint.UNKNOWN, board, ::ownName))
    }

    @Test
    fun changingTheCover_showsUp() {
        assertNotEquals(print(board()), print(board(cover = "https://example.test/other.jpg")))
    }

    @Test
    fun choosingADifferentCollage_showsUp() {
        assertNotEquals(print(board()), print(board(collage = listOf("https://example.test/a.jpg", "https://example.test/b.jpg"))))
    }

    @Test
    fun renamingATier_showsUp() {
        assertNotEquals(print(board()), print(board(tierLabel = "A")))
    }

    @Test
    fun recolouringATier_showsUp() {
        assertNotEquals(print(board()), print(board(tierColour = "#000000")))
    }

    @Test
    fun renamingACard_showsUp() {
        assertNotEquals(print(board()), print(board(cardTitle = "Dune")))
    }

    @Test
    fun addingACard_showsUp() {
        assertNotEquals(print(board()), print(board(extraCard = true)))
    }

    @Test
    fun givingACardADifferentPicture_showsUp() {
        assertNotEquals(print(board()), print(board(cardImage = "https://example.test/new.jpg")))
    }

    // The display mode never travels to the feed; saying the copy was behind
    // because of it would send somebody to republish a right list.
    @Test
    fun changingHowTiersAreDrawn_doesNot() {
        assertEquals(print(board()), print(board(mode = TierListDisplayMode.FLAT_RANKED)))
    }

    // Where the author put each card is not published either.
    @Test
    fun whatSitsInThePool_isCountedLikeAnythingElse() {
        // Not a claim that position is ignored: the cards are sent as one list.
        // This only pins that a card in the pool is part of it.
        assertNotEquals(print(board()), print(board(poolCard = true)))
    }

    // The same photograph at two paths is the same published copy; neither
    // phone should be told it is behind because of where it keeps its files.
    @Test
    fun theSamePhotographUnderTwoPaths_looksTheSame() {
        val here = board(cardImage = "/data/user/0/app/files/tier_images/abc")
        val there = board(cardImage = "/storage/emulated/0/Android/data/app/files/tier_images/abc")
        assertEquals(print(here), print(there))
    }

    @Test
    fun aDifferentPhotograph_showsUp() {
        val one = board(cardImage = "/data/user/0/app/files/tier_images/abc")
        val other = board(cardImage = "/data/user/0/app/files/tier_images/def")
        assertNotEquals(print(one), print(other))
    }

    /** The fingerprint as it was made before rows counted: title, category, cover, tiers, then the cards. */
    private fun sha256Of(list: TierList): String {
        fun eat(value: String?) = if (value == null) "~|" else "${value.length}:$value|"
        val text = eat(list.title) + eat(list.category) + eat(list.coverImageUrl) +
            list.tiers.filterNot { it.isPool }.joinToString("") { eat(it.label) + eat(it.caption) + eat(it.colorLight) + eat(it.colorDark) } +
            list.tiers.flatMap { it.items }.joinToString("") { eat(it.title) + eat(it.imageUrl) }
        return sha256(text)
    }

    private fun ownName(url: String?): String? = url?.takeIf { !it.startsWith("https://") }?.substringAfterLast('/')

    private fun rows(s: List<String>, a: List<String>, pool: List<String>): TierList {
        var id = 0L
        fun cards(titles: List<String>) = titles.map { TierItem(id = ++id, title = it, imageUrl = null) }
        return TierList(
            id = 1,
            title = "Letters",
            tiers = listOf(
                Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = cards(s)),
                Tier(id = 2, label = "A", colorLight = "#C06A25", colorDark = "#E9A867", items = cards(a)),
                Tier(id = 3, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = cards(pool)),
            ),
        )
    }

    private fun sha256(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** The last path segment, which is how the app names its own pictures. */
    private fun print(list: TierList): String =
        PublishFingerprint.of(list) { url -> url?.takeIf { !it.startsWith("https://") }?.substringAfterLast('/') }

    private fun board(
        title: String = "Sci-fi films",
        category: String? = ListCategory.FilmTv.id,
        cover: String? = "https://example.test/cover.jpg",
        collage: List<String> = emptyList(),
        mode: TierListDisplayMode = TierListDisplayMode.WRAP,
        tierLabel: String = "S",
        tierColour: String = "#B03A32",
        cardTitle: String = "Arrival",
        cardImage: String? = "https://example.test/a.jpg",
        extraCard: Boolean = false,
        poolCard: Boolean = false,
    ) = TierList(
        id = 1,
        title = title,
        displayMode = mode,
        category = category,
        coverImageUrl = cover,
        coverImageUrls = collage,
        tiers = listOf(
            Tier(
                id = 1,
                label = tierLabel,
                caption = "Masterpiece",
                colorLight = tierColour,
                colorDark = "#F1948C",
                items = buildList {
                    add(TierItem(id = 1, title = cardTitle, imageUrl = cardImage))
                    if (extraCard) add(TierItem(id = 2, title = "Dune", imageUrl = null))
                },
            ),
            Tier(
                id = 2,
                label = "Unranked",
                colorLight = "#DAD7E0",
                colorDark = "#46464F",
                isPool = true,
                items = if (poolCard) listOf(TierItem(id = 3, title = "Solaris", imageUrl = null)) else emptyList(),
            ),
        ),
    )
}
