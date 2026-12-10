package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.repository.LinkPicture
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LimitDay
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LinkChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.limitDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

/** What the picture search says when it stands still or stops short, and how a screen reader hears it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class SearchMessagesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    // Codex BU15: one message, read out as it comes; Try again is a button; the words and the field's focus stay.
    @Test
    fun searchErrorIsAnnouncedAndRetryHasButtonRole() {
        var state: CatalogueSearchUiState by mutableStateOf(CatalogueSearchUiState.Loading)
        var retries = 0
        show({ state }, onSearchClick = { retries++ })
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_FIELD).performClick()

        state = CatalogueSearchUiState.Error

        composeRule.onNode(hasText(text(R.string.item_search_error_title)) and live).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_TRY_AGAIN).assert(button).performClick()
        assertEquals(1, retries)
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_FIELD).assert(hasText("Dune")).assertIsFocused()
    }

    // Codex BU09: the catalogues' fault is said as theirs, with Try again, and the typed name still makes a card.
    @Test
    fun cataloguesDownKeepsNameOnlyAction() {
        var retries = 0
        var named: String? = null
        show({ CatalogueSearchUiState.CataloguesDown }, onSearchClick = { retries++ }, onAddName = { named = it })

        composeRule.onNode(hasText(text(R.string.item_search_down_title)) and hasText(text(R.string.item_search_down_body)) and live).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_TRY_AGAIN).assert(button).performClick()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM).performClick()

        assertEquals(1, retries)
        assertEquals("Dune", named)
    }

    // Codex BU11 on screen: the results stay, the limit's time is said, and Try again waits for it.
    @Test
    fun nextPageOverTheLimit_waitsForItsTime_andAFailedOneMayBeAskedAgainAtOnce() {
        var state: CatalogueSearchUiState by mutableStateOf(results(MoreHeld.Limited(tomorrowAt(3))))
        var retries = 0
        show({ state }, onRetryMore = { retries++ })

        composeRule.onNode(hasText(text(R.string.item_search_limit_tomorrow, timeOf(tomorrowAt(3)))) and live).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.itemSearchResult("tmdb:1")).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_RETRY_MORE).assertIsNotEnabled()

        state = results(MoreHeld.Failed)
        composeRule.onNode(hasText(text(R.string.item_search_more_failed)) and live).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_RETRY_MORE).assertIsEnabled().assert(button).performClick()
        assertEquals(1, retries)
    }

    // Codex BU14: the server's day ends at midnight UTC; the person reads the end by their own clock and day.
    @Test
    fun dailySearchLimitShowsLocalDay() {
        val midnightUtc = ZonedDateTime.of(2026, 12, 5, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val kyivEvening = ZonedDateTime.of(2026, 12, 4, 23, 30, 0, 0, ZoneId.of("Europe/Kyiv")).toInstant().toEpochMilli()
        val newYorkEvening = ZonedDateTime.of(2026, 12, 4, 18, 30, 0, 0, ZoneId.of("America/New_York")).toInstant().toEpochMilli()

        assertEquals(LimitDay.Tomorrow, limitDay(midnightUtc, kyivEvening, ZoneId.of("Europe/Kyiv")))
        assertEquals(LimitDay.Today, limitDay(midnightUtc, newYorkEvening, ZoneId.of("America/New_York")))
        assertEquals(LimitDay.Later, limitDay(midnightUtc + 2 * DAY, kyivEvening, ZoneId.of("Europe/Kyiv")))

        limitSaysTomorrow("tomorrow")
    }

    @Test
    @Config(qualifiers = "+ru")
    fun dailySearchLimitShowsLocalDay_inRussian() = limitSaysTomorrow("завтра")

    @Test
    @Config(qualifiers = "+uk")
    fun dailySearchLimitShowsLocalDay_inUkrainian() = limitSaysTomorrow("завтра")

    private fun limitSaysTomorrow(word: String) {
        val until = tomorrowAt(1)
        show({ CatalogueSearchUiState.Limited(until) })
        val said = text(R.string.item_search_limit_tomorrow, timeOf(until))
        assertTrue(said, word in said)
        composeRule.onNode(hasText(said) and live).assertExists()
    }

    // Codex BU13: a busy site says until when, Try again waits for it, and the card can go without its picture meanwhile.
    @Test
    fun busyPictureLinkWaitsForItsTime_andTheCardCanGoWithoutIt() {
        val url = "https://i.example.net/p/8812.jpg"
        var answer: LinkPicture by mutableStateOf(LinkPicture.Busy(tomorrowAt(3)))
        var retries = 0
        composeRule.setContent {
            TierYourLifeTheme {
                CatalogueSearchScreenContent(
                    state = CatalogueSearchUiState.Initial,
                    query = url,
                    onQueryChange = {},
                    onSearchClick = {},
                    links = LinkChoice(state = LinkUiState(url, answer), onRetry = { retries++ }),
                )
            }
        }

        composeRule.onNode(hasText(text(R.string.item_search_busy, timeOf(tomorrowAt(3)))) and live).assertExists()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_LINK_RETRY).assertIsNotEnabled()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_LINK_WITHOUT_PICTURE).assertExists()

        answer = LinkPicture.Busy(System.currentTimeMillis() - 1)
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_LINK_RETRY).assertIsEnabled().performClick()
        assertEquals(1, retries)
    }

    private fun show(
        state: () -> CatalogueSearchUiState,
        onSearchClick: () -> Unit = {},
        onRetryMore: () -> Unit = {},
        onAddName: ((String) -> Unit)? = null,
    ) {
        composeRule.setContent {
            TierYourLifeTheme {
                CatalogueSearchScreenContent(
                    state = state(),
                    query = "Dune",
                    onQueryChange = {},
                    onSearchClick = onSearchClick,
                    onRetryMore = onRetryMore,
                    onAddName = onAddName,
                )
            }
        }
    }

    private fun results(held: MoreHeld) = CatalogueSearchUiState.Success(
        items = listOf(CatalogueItem("tmdb:1", "Dune", "2021", null)),
        canLoadMore = true,
        moreHeld = held,
    )

    private fun tomorrowAt(hour: Int): Long =
        LocalDate.now().plusDays(1).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun timeOf(millis: Long): String = DateFormat.getTimeFormat(composeRule.activity).format(Date(millis))

    private fun text(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    private companion object {
        const val DAY = 24 * 60 * 60 * 1_000L
    }
}
