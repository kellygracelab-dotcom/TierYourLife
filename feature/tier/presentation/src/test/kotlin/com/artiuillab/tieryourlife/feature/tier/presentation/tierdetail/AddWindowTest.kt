package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureScope
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchScreenContent
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchTestTags
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchUiState
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.ScopeChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LinkChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PasteNamesContent
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PhotoCards
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PhotoCardsTestTags
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Add window stays open and says what its button does, and photos are named in a grid (UX review 23.12, items 5, 9, 14). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AddWindowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var query by mutableStateOf("")
    private var added by mutableStateOf(emptyList<String>())
    private var done = 0

    @Test
    fun namesGoInOneAfterAnother_andDoneClosesTheWindow() {
        show { Window() }
        bar("Nothing selected")
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM).assertIsNotEnabled()

        listOf("Tea", "Coffee", "Cocoa").forEach { name ->
            composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_FIELD).performTextInput(name)
            bar("“$name”")
            composeRule.onNodeWithText("Name only, no picture").assertExists()
            composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM).assertTextEquals("Add name").performClick()
        }

        assertEquals(listOf("Tea", "Coffee", "Cocoa"), added)
        assertEquals("", query)
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_FIELD).assertIsFocused()
        bar("3 added")
        composeRule.onNodeWithText("Tea, Coffee, Cocoa").assertExists()
        capture("add_window_added")
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM).assertTextEquals("Done").performClick()
        assertEquals(1, done)
    }

    @Test
    fun aPickedResult_isWhatTheButtonAdds_overTheTypedName() {
        query = "Dune"
        show { Window(state = CatalogueSearchUiState.Success(listOf(CatalogueItem("tmdb:1", "Dune", "2021", null))), selected = setOf("tmdb:1")) }

        bar("1 selected")
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM).assertTextEquals("Add 1 card").assertIsEnabled()
    }

    @Test
    fun aTypedName_saysItIsACardWithoutAPicture() {
        query = "Dune"
        show { Window(state = CatalogueSearchUiState.Empty("Dune")) }
        capture("add_window_name")
    }

    @Test
    fun cardsWithoutNames_areOnlyCounted() {
        added = listOf("", "")
        show { Window() }
        bar("2 added")
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-xhdpi")
    fun aLongName_onTheSmallestPhone_inGerman() {
        query = "Das Leben des Brian und viele andere Geschichten"
        show { Window(state = CatalogueSearchUiState.Empty(query)) }
        capture("add_window_name_320_de")
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-xhdpi", fontScale = 1.3f)
    fun added_inRussian_inLargeType() {
        added = listOf("Чай", "Кофе", "Какао", "Горячий шоколад")
        show(dark = true) { Window() }
        capture("add_window_added_360_ru_large_dark")
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h800dp-xhdpi")
    fun added_inArabic() {
        added = listOf("شاي", "قهوة")
        show(rtl = true) { Window() }
        capture("add_window_added_ar")
    }

    @Test
    fun aListOfNames() {
        show { PasteNamesContent("1. Tea\n2. Coffee\n3. Cocoa", {}, count = 3, working = false, field = remember { FocusRequester() }, onBack = {}, onAdd = { done++ }) }
        capture("paste_names")
        composeRule.onNodeWithTag(CatalogueSearchTestTags.PASTE_NAMES_ADD).assertTextEquals("Add 3 cards").performClick()
        assertEquals(1, done)
    }

    @Test
    fun aListOfNames_empty_orOnItsWay_waits() {
        var working by mutableStateOf(false)
        show { PasteNamesContent("", {}, count = if (working) 2 else 0, working = working, field = remember { FocusRequester() }, onBack = {}, onAdd = {}) }
        composeRule.onNodeWithTag(CatalogueSearchTestTags.PASTE_NAMES_ADD).assertIsNotEnabled()
        working = true
        composeRule.onNodeWithTag(CatalogueSearchTestTags.PASTE_NAMES_ADD).assertIsNotEnabled()
        composeRule.onNodeWithTag(CatalogueSearchTestTags.PASTE_NAMES_FIELD).assertIsNotEnabled()
    }

    @Test
    fun photos_areNamedOrNot_andTakenOut() {
        var photos by mutableStateOf(listOf("photo:1", "photo:2", "photo:3"))
        var names by mutableStateOf(emptyMap<String, String>())
        show { PhotoCards(photos, names, { photo, name -> names = names + (photo to name) }, { photos = photos - it }, {}, { done++ }) }

        composeRule.onNodeWithTag(PhotoCardsTestTags.name(1)).performTextInput("Hades")
        composeRule.onNodeWithTag(PhotoCardsTestTags.remove(0)).performClick()

        assertEquals(listOf("photo:2", "photo:3"), photos)
        composeRule.onNodeWithTag(PhotoCardsTestTags.name(0)).assertTextEquals("Hades")
        composeRule.onNodeWithTag(PhotoCardsTestTags.ADD).assertTextEquals("Add 2 cards").performClick()
        assertEquals(1, done)
        assertTrue(names["photo:3"].isNullOrEmpty())
    }

    @Test
    fun sixPhotos() = sixPhotos("photo_cards")

    @Test
    fun sixPhotos_dark() = sixPhotos("photo_cards_dark", dark = true)

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-xhdpi")
    fun sixPhotos_onTheSmallestPhone_inGerman() = sixPhotos("photo_cards_320_de")

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-xhdpi", fontScale = 1.3f)
    fun sixPhotos_inRussian_inLargeType() = sixPhotos("photo_cards_360_ru_large")

    private fun sixPhotos(name: String, dark: Boolean = false) {
        val photos = listOf(TestPictures.POSTER, TestPictures.FACE_AT_EDGE) + List(4) { "photo:$it" }
        show(dark) { PhotoCards(photos, mapOf(photos[0] to "Cuphead", photos[1] to "Disco Elysium: The Final Cut"), { _, _ -> }, {}, {}, {}) }
        capture(name)
    }

    @Composable
    private fun Window(state: CatalogueSearchUiState = CatalogueSearchUiState.Initial, selected: Set<String> = emptySet()) = CatalogueSearchScreenContent(
        state = state,
        query = query,
        onQueryChange = { query = it },
        onSearchClick = {},
        onClose = { done++ },
        listTitle = "Drinks",
        selectedIds = selected,
        scopes = ScopeChoice(PictureScope.All, PictureScope.All) {},
        links = LinkChoice(null),
        onOwnPhoto = {},
        onAddName = {
            added = added + it
            query = ""
        },
        onPasteNames = {},
        added = added,
    )

    private fun bar(words: String) {
        composeRule.onNodeWithTag(CatalogueSearchTestTags.ITEM_SEARCH_SELECTED_COUNT).assertTextEquals(words)
    }

    private fun show(dark: Boolean = false, rtl: Boolean = false, content: @Composable () -> Unit) = composeRule.setContent {
        TestPictures.Provide {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                TierYourLifeTheme(darkTheme = dark) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { content() }
                }
            }
        }
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            "src/test/screenshots/$name.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
        )
    }
}
