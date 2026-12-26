package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rule both apps follow: _coordination/web-copy-language-2026-12-26/RULE.md. */
class CopyWordsTest {

    private val list = PublishedList(
        summary = PublishedListSummary(
            id = "films", title = "Films", authorUid = "house", authorName = "TierYourLife", category = "film_tv", itemCount = 3,
            updatedAtMillis = VERSION, names = mapOf("ru" to "Фильмы", "uk" to "Фільми"),
        ),
        tiers = listOf(Tier(1, "Best", "#1", "#1", emptyList(), caption = "Loved"), Tier(2, "Rest", "#2", "#2", emptyList())),
        items = listOf(TierItem(1, "Dune", "https://img/dune"), TierItem(2, "Heat", "https://img/heat"), TierItem(3, "Alien", "https://img/alien")),
        translations = ListTranslations(
            mapOf(
                "ru" to mapOf("Dune" to "Дюна", "Heat" to "Схватка", "Best" to "Лучшее", "Rest" to "Прочее", "Loved" to "Люблю"),
                "uk" to mapOf("Dune" to "Дюна", "Heat" to "Сутичка", "Alien" to "Чужий", "Best" to "Найкраще", "Rest" to "Решта", "Loved" to "Люблю це"),
            ),
        ),
    )

    private fun copy(
        cards: List<TierItem> = listOf(card("Дюна", 0), card("Схватка", 1), card("Alien", 2)),
        title: String = "Фильмы",
        label: String = "Лучшее",
        version: Long? = VERSION,
    ) = TierList(
        id = 7, title = title, uid = "copy", takenFrom = "films", originVersion = version,
        tiers = listOf(
            Tier(1, label, "#1", "#1", cards.take(1), caption = "Люблю", uid = "t1"),
            Tier(2, "Прочее", "#2", "#2", cards.drop(1), uid = "t2"),
            Tier(3, "Pool", "#3", "#3", emptyList(), isPool = true, uid = "pool"),
        ),
    )

    private fun card(title: String, place: Int?, picture: String? = place?.let { list.items[it].imageUrl }, uid: String = "c$title") =
        TierItem(title.hashCode().toLong(), title, picture, uid = uid, sourceIndex = place)

    private fun TierList.read(languageTag: String, from: PublishedList = list) = inWords(from.wordsFor(this, languageTag))
    private fun TierList.names() = tiers.flatMap { it.items }.map { it.title }

    @Test
    fun aRussianCopy_speaksTheReadersLanguage() {
        val ukrainian = copy().read("uk-UA")
        assertEquals("Фільми", ukrainian.title)
        assertEquals(listOf("Дюна", "Сутичка", "Чужий"), ukrainian.names())
        assertEquals(listOf("Найкраще", "Решта", "Pool"), ukrainian.tiers.map { it.label })
        assertEquals("Люблю це", ukrainian.tiers.first().caption)

        val english = copy().read("en-GB")
        assertEquals("Films", english.title)
        assertEquals(listOf("Dune", "Heat", "Alien"), english.names())
        assertEquals("Loved", english.tiers.first().caption)
    }

    @Test
    fun aNameThePersonGave_staysAsItIs() {
        val renamed = copy(listOf(card("Моя Дюна", 0), card("Схватка", 1)), title = "Мои вечера", label = "Огонь").read("uk")
        assertEquals("Мои вечера", renamed.title)
        assertEquals("Огонь", renamed.tiers.first().label)
        assertEquals(listOf("Моя Дюна", "Сутичка"), renamed.names())
    }

    @Test
    fun aCardOfOnesOwn_isLeftAlone_evenWithAWordOfTheLists() {
        val own = card("Схватка", null, picture = "https://img/heat", uid = "own")
        assertEquals(listOf("Дюна", "Схватка"), copy(listOf(card("Дюна", 0), own)).read("uk").names())
    }

    @Test
    fun aNameOfAnotherCard_isNotThisOnes() {
        assertEquals(listOf("Схватка"), copy(listOf(card("Схватка", 0))).read("uk").names())
    }

    @Test
    fun onceTheListIsUpdated_aCardIsFoundByItsPicture_notByItsPlace() {
        val updated = list.copy(summary = list.summary.copy(updatedAtMillis = VERSION + 1), items = list.items.reversed())
        assertEquals(listOf("Дюна", "Сутичка", "Чужий"), copy().read("uk", updated).names())
        val another = copy(listOf(card("Схватка", 1, picture = "https://img/mine"))).read("uk", updated)
        assertEquals(listOf("Схватка"), another.names())
    }

    @Test
    fun onceTheListIsUpdated_aPictureIsTheSame_atAnyOfItsAddresses() {
        val dune = TierItem(1, "Dune", "https://tieryourlife.com/img/original/published/films/dune")
        val stored = "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/published%2Ffilms%2Fdune?alt=media"
        val updated = list.copy(summary = list.summary.copy(updatedAtMillis = VERSION + 1), items = listOf(list.items[1], dune))
        assertEquals(listOf("Dune"), copy(cards = listOf(card("Дюна", 0, picture = stored))).read("en-GB", updated).names())
    }

    @Test
    fun aCopyFromBeforePlacesWereKept_isReadByItsWords() {
        val old = copy(listOf(card("Схватка", null, picture = "https://img/heat")))
        assertEquals(listOf("Сутичка"), old.read("uk").names())
    }

    @Test
    fun publishedOrSomebodyElses_itKeepsItsOwnWords() {
        val published = copy().copy(publishedId = "mine")
        assertEquals(published, published.read("uk"))
        assertTrue(list.wordsFor(copy().copy(takenFrom = "other"), "uk").isEmpty)
        assertTrue(list.wordsFor(copy().copy(takenFrom = null), "uk").isEmpty)
    }

    @Test
    fun spaces_doNotMakeANameAnotherOne() {
        assertEquals(listOf("Сутичка"), copy(listOf(card(" Схватка  ", 1))).read("uk").names())
    }

    @Test
    fun aTextChangedSinceItsWordsWereFound_isNotReplaced() {
        val words = list.wordsFor(copy(), "uk")
        val changed = copy(listOf(card("Моя", 0, uid = "cДюна"), card("Схватка", 1)))
        assertEquals(listOf("Моя", "Сутичка"), changed.inWords(words).names())
    }

    private companion object {
        const val VERSION = 100L
    }
}
