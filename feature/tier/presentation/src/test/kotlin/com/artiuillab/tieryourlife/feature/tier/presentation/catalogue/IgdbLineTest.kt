package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.core.theme.ui.IGDB_NOTICE_TAG
import com.artiuillab.tieryourlife.core.theme.ui.IgdbLine
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.presentation.coverpicker.CoverPickerScreenContent
import com.artiuillab.tieryourlife.feature.tier.presentation.coverpicker.CoverPickerTab
import com.artiuillab.tieryourlife.feature.tier.presentation.coverpicker.CoverPickerUiState
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LINE = "Games metadata is powered by IGDB.com"

/** IGDB's line stands over results with its games, whether a card or a cover is being picked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class IgdbLineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val film = CatalogueItem("tmdb:1", "Hades", "1995", TestPictures.POSTER, kind = "movie", source = "tmdb")
    private val game = CatalogueItem("igdb:1", "Hades", "2020", TestPictures.POSTER, kind = "game", source = "igdb")

    private fun show(content: @Composable () -> Unit) = composeRule.setContent {
        TierYourLifeTheme {
            TestPictures.Provide { Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { content() } }
        }
    }

    private fun cards(vararg found: CatalogueItem) = show {
        CatalogueSearchScreenContent(CatalogueSearchUiState.Success(items = found.toList()), query = "hades", onQueryChange = {}, onSearchClick = {})
    }

    private fun covers(vararg found: CatalogueItem) = show {
        CoverPickerScreenContent(
            state = CoverPickerUiState(title = "Games", tab = CoverPickerTab.Search),
            searchState = CatalogueSearchUiState.Success(items = found.toList()),
            query = "hades",
            onBack = {},
            onDone = {},
        )
    }

    private fun capture(name: String) =
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)

    @Test
    fun pickingCards_withAGameAmongThem_saysIt() {
        cards(film, game)
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
        composeRule.onNodeWithText("From TMDB").assertIsDisplayed()
        capture("picture_search_igdb")
    }

    @Test
    fun gamesAlone_areNotSaidTwice() {
        cards(game)
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_SOURCES).assertDoesNotExist()
    }

    @Test
    fun theWholeLine_opensIgdb() {
        val opened = mutableListOf<String>()
        val browser = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        show { CompositionLocalProvider(LocalUriHandler provides browser) { IgdbLine() } }
        composeRule.onNodeWithText(LINE).assertHeightIsAtLeast(48.dp).performTouchInput { click(centerLeft) }
        assertEquals(listOf("https://www.igdb.com"), opened)
    }

    @Test
    fun pickingCards_withNone_saysNothing() {
        cards(film)
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    @Test
    fun pickingACover_withAGameAmongThem_saysIt() {
        covers(film, game)
        composeRule.onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun pickingACover_withNone_saysNothing() {
        covers(film)
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
