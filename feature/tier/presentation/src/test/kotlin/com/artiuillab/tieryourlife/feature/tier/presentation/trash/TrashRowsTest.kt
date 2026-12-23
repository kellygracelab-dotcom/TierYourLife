package com.artiuillab.tieryourlife.feature.tier.presentation.trash

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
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

/** A row of the trash says which list it is and when it went (UX review 23.12, item 17). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class TrashRowsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val restored = mutableListOf<Long>()
    private val long = TrashEntry.DeletedList(id = 1, title = "Christmas foods around the world", itemCount = 43, deletedAtMillis = minutesAgo(10))
    private val short = TrashEntry.DeletedList(id = 2, title = "Board games", itemCount = 7, deletedAtMillis = minutesAgo(180))

    private fun minutesAgo(minutes: Int) = System.currentTimeMillis() - minutes * 60_000L - 20_000L

    @Test
    fun theNameTakesTwoLines_andTheButtonsStandBesideIt() {
        show("trash_rows")
        composeRule.onNodeWithText("43 cards · 10 min ago").assertIsDisplayed()
        val name = composeRule.onNodeWithText(long.title).getUnclippedBoundsInRoot()
        val restore = composeRule.onNodeWithTag(TrashTestTags.restoreButton(long)).getUnclippedBoundsInRoot()
        assertTrue(restore.left >= name.right && restore.top < name.bottom)
    }

    @Test
    fun dark() = show("trash_rows_dark", dark = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun onTheSmallestPhone_theButtonsGoUnderTheText() {
        show("trash_rows_320")
        val meta = composeRule.onNodeWithText("43 cards · 10 min ago").assertIsDisplayed().getUnclippedBoundsInRoot()
        val restore = composeRule.onNodeWithTag(TrashTestTags.restoreButton(long)).getUnclippedBoundsInRoot()
        assertTrue(restore.top >= meta.bottom)
        composeRule.onNodeWithTag(TrashTestTags.restoreButton(long)).performClick()
        composeRule.runOnIdle { assertEquals(listOf(1L), restored) }
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-mdpi")
    fun inRussian_theWordIsWide_soItGoesUnderToo() = show("trash_rows_360_ru")

    @Test
    @Config(qualifiers = "de-w411dp-h891dp-mdpi", fontScale = 1.3f)
    fun inLargeType() = show("trash_rows_de_large")

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-mdpi")
    fun inArabic() = show("trash_rows_ar")

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun onATablet() = show("trash_rows_tablet")

    private fun show(name: String, dark: Boolean = false) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                TrashScreenContent(TrashUiState.Success(listOf(long, short)), onBack = {}, onRestoreList = { restored += it })
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
