package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What QA's run of 24.12 found in the Play window. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class PickerFixesTest {

    @get:Rule
    val compose = createComposeRule()

    private val tiers = listOf("S", "A", "B").mapIndexed { index, label ->
        CardGroup(index + 1L, label, null, "#B03A32", "#F1948C", count = 4, isPool = false)
    }

    private val picker = Picker(title = "Films", groups = tiers, chosen = tiers.map { it.tierId }.toSet(), placeInto = PlaceInto(tiers))

    private fun saved(played: Int) = picker.copy(resume = ResumeOffer(GameKind.Swiss, played = played, total = 55, startedAt = 0))

    private fun show(picker: Picker, wide: Boolean = false) = compose.setContent {
        TierYourLifeTheme { Column { PickerContent(picker, PickerActions(), wide = wide) } }
    }

    @Test
    fun aSavedGame_namesTheDuelItOpensOn() {
        show(saved(played = 9))
        compose.onNodeWithText("duel 10 of 55", substring = true).assertExists()
    }

    @Test
    fun aSavedGameWithEveryDuelAnswered_doesNotCountPastTheLast() {
        show(saved(played = 55))
        compose.onNodeWithText("duel 55 of 55", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "en-w930dp-h411dp-land-xhdpi")
    fun sideways_underASavedGame_theGamesComeBeforePlaceInto() {
        show(saved(played = 9), wide = true)
        val games = compose.onNodeWithTag(PlayTestTags.game(GameKind.Smart)).getUnclippedBoundsInRoot()
        val into = compose.onNodeWithTag(PlayTestTags.PLACE_INTO).getUnclippedBoundsInRoot()
        assertTrue(games.bottom <= into.top)
    }

    @Test
    fun theDirectionTurnedWhileOpen_drawsTheGamesAsIfOpenedAnew() {
        var direction by mutableStateOf(LayoutDirection.Rtl)
        var opened by mutableIntStateOf(0)
        compose.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    key(opened) { Column { PickerContent(picker, PickerActions()) } }
                }
            }
        }
        fun tile() = compose.onNodeWithTag(PlayTestTags.game(GameKind.Swiss)).captureToImage().asAndroidBitmap()
        compose.waitForIdle()

        direction = LayoutDirection.Ltr
        val turned = tile()
        opened++
        assertTrue(turned.sameAs(tile()))
    }
}
