package com.artiuillab.tieryourlife.feature.community.presentation.list

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.board.common.ProvideReadersLanguage
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

private const val TITLE = "بهترین فیلم‌های Netflix (2026)"

private val persian = PublishedList(
    summary = PublishedListSummary(
        id = "persian", title = TITLE, authorUid = "author", authorName = "Sara", category = "film_tv", itemCount = 2, updatedAtMillis = 0,
    ),
    tiers = listOf(Tier(id = 0, label = "عالی", colorLight = "#B03A32", colorDark = "#F1948C", items = emptyList())),
    items = listOf(TierItem(0, "جدایی", null), TierItem(1, "Dune (2021)", null)),
    arrangement = listOf(0, 0),
    translations = ListTranslations(
        mapOf(
            "en" to mapOf(TITLE to "Best Netflix films (2026)", "عالی" to "Excellent", "جدایی" to "A Separation"),
            "ru" to mapOf(TITLE to "Лучшие фильмы Netflix (2026)", "عالی" to "Отлично", "جدایی" to "Развод"),
        ),
    ),
    language = "fa",
)

@Composable
private fun DrawnIn(tag: String, content: @Composable () -> Unit) {
    val drawn = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(tag)) }
    CompositionLocalProvider(LocalConfiguration provides drawn, LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}

/** Danylo, 01.01.2027: a Persian reader of a Persian list was shown it in English. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "fa-rIR-w411dp-h891dp")
class ListInItsAuthorsWordsTest {
    @get:Rule val compose = createComposeRule()

    private val tiers = RecordingTierRepository()

    /** The phone stays in the language of the test's qualifiers; the app is drawn in [app], as Android picks it from the phone's others. */
    private fun show(app: String, chosen: String? = null) {
        val viewModel = testCommunityListViewModel(
            community = object : FakeCommunityRepository() {
                override suspend fun open(id: String): Result<PublishedList> = Result.success(persian)
            },
            tiers = tiers,
            preferences = FakeAppPreferences(),
            savedStateHandle = SavedStateHandle(mapOf("publishedId" to persian.summary.id)),
            accounts = FakeAccountRepository(),
            openedLists = FakeOpenedLists(),
            afterSignIn = FollowAfterSignIn(FakeAccountRepository()),
        )
        val ownLinks = OwnLinkViewModel(RankingLinks.None, RankingLinkUpkeep.None)
        compose.setContent {
            DrawnIn(app) {
                ProvideReadersLanguage(chosen) {
                    TierYourLifeTheme {
                        CommunityListScreen(
                            onBack = {}, onOpenSaved = {}, onAuthorClick = { _, _, _ -> }, viewModel = viewModel,
                            ownLinks = ownLinks,
                        )
                    }
                }
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(CommunityListTestTags.SAVE).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun said(text: String): SemanticsNodeInteraction = compose.onNodeWithText(text, useUnmergedTree = true)

    private fun assertSaid(title: String, tier: String, card: String) = listOf(title, tier, card).forEach { said(it).assertExists() }

    private fun directionOf(text: String): ResolvedTextDirection {
        val laid = mutableListOf<TextLayoutResult>()
        said(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(laid) }
        return laid.single().getParagraphDirection(0)
    }

    @Test fun aPersianReader_getsTheAuthorsWords_fromRightToLeft_whileTheAppSpeaksEnglish() {
        show(app = "en-US")
        assertSaid(TITLE, "عالی", "جدایی")
        assertEquals(ResolvedTextDirection.Rtl, directionOf(TITLE))
        assertEquals(ResolvedTextDirection.Rtl, directionOf("عالی"))
    }

    @Test fun theirCopy_keepsTheAuthorsWords() {
        show(app = "en-US")
        compose.onNodeWithTag(CommunityListTestTags.SAVE).performClick()
        compose.waitUntil(5_000) { tiers.templates.isNotEmpty() }
        val copy = tiers.templates.single()
        assertEquals(TITLE, copy.title)
        assertEquals("عالی", copy.tiers.first().label)
        assertEquals(listOf("جدایی", "Dune (2021)"), copy.tiers.first().items.map { it.title })
    }

    @Test fun englishChosenInTheApp_isEnglish() {
        show(app = "en-US", chosen = "en")
        assertSaid("Best Netflix films (2026)", "Excellent", "A Separation")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp")
    fun anEnglishPhone_readsEnglish() {
        show(app = "en-US")
        assertSaid("Best Netflix films (2026)", "Excellent", "A Separation")
    }

    @Test
    @Config(qualifiers = "ru-rRU-w411dp-h891dp")
    fun aRussianPhone_readsRussian() {
        show(app = "ru-RU")
        assertSaid("Лучшие фильмы Netflix (2026)", "Отлично", "Развод")
    }

    @Test
    @Config(qualifiers = "it-rIT-w411dp-h891dp")
    fun anotherLanguageTheAppLacks_readsEnglish() {
        show(app = "en-US")
        assertSaid("Best Netflix films (2026)", "Excellent", "A Separation")
    }
}
