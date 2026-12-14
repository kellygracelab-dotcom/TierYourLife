package com.artiuillab.tieryourlife.feature.tier.board.components.compare

import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.NameAndPicture
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.compareLists
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Designer 14.12, item 2 and 3: the Update window on a phone, with room, and on a list of 2,000. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class UpdateCompareScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var replaced = 0
    private var kept = 0

    private fun show(
        window: CompareWindow,
        dark: Boolean = false,
        colour: ThemeColour = ThemeColour.Lavender,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                TierYourLifeTheme(darkTheme = dark, colour = colour) {
                    Surface { CompareContent(window, onReplace = { replaced++ }, onKeepEditing = { kept++ }) }
                }
            }
        }
    }

    private fun capture(name: String) = composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)

    @Test
    fun aRealDifference_opensOnPublished() {
        show(sciFi)
        capture("compare_published")
        composeRule.onNodeWithContentDescription("Gravity, removed").assertIsDisplayed()
    }

    @Test
    fun yours_marksWhatItAddsAndMoves() {
        show(sciFi)
        composeRule.onNodeWithTag(CompareTestTags.YOURS).performClick()
        capture("compare_yours")
        composeRule.onNodeWithContentDescription("Interstellar, added").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("The Matrix, moved from B").assertIsDisplayed()
    }

    @Test
    fun dark() {
        show(sciFi, dark = true)
        composeRule.onNodeWithTag(CompareTestTags.YOURS).performClick()
        capture("compare_yours_dark")
    }

    @Test
    fun aColouredTheme() {
        show(sciFi, colour = ThemeColour.FromHue(ORANGE))
        capture("compare_published_coloured")
    }

    @Test
    @Config(qualifiers = "w900dp-h700dp")
    fun withRoom_theTwoStandSideBySide() {
        show(sciFi)
        capture("compare_side_by_side")
        levelTiers()
        composeRule.onNodeWithTag(CompareTestTags.WHOLE_LIST).performClick()
        capture("compare_side_by_side_whole")
        levelTiers()
    }

    // Designer 14.12: each tier shown stands in both columns, level, even where one side has none of its cards.
    private fun levelTiers() {
        sciFi.comparison.tiers.indices.forEach { index ->
            val sides = Side.entries.map { composeRule.onAllNodesWithTag(CompareTestTags.tier(it, index)).fetchSemanticsNodes() }
            assertEquals("tier $index on both sides or neither", sides[0].size, sides[1].size)
            if (sides[0].isNotEmpty()) assertEquals("tier $index level", sides[0].single().boundsInRoot.top, sides[1].single().boundsInRoot.top)
        }
    }

    // The arrow on a card taken to another tier points the way the line reads.
    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xhdpi")
    fun arabic_readsRightToLeft() {
        show(sciFi, direction = LayoutDirection.Rtl)
        capture("compare_published_ar")
        composeRule.onNodeWithText("← S", useUnmergedTree = true).assertExists()
        val movedTo = ApplicationProvider.getApplicationContext<Context>().getString(R.string.update_a11y_moved_to, "S")
        composeRule.onNodeWithContentDescription("The Matrix, $movedTo", substring = true).assertExists()
    }

    @Test
    fun underReview_namesThePublishedSideSo() {
        show(sciFi.copy(waitingForReview = true))
        composeRule.onNodeWithTag(CompareTestTags.PUBLISHED).assertTextEquals("Under review")
    }

    @Test
    fun unknownBase_andChangedAgain() {
        show(sciFi.copy(unknownBase = true, changedAgain = true))
        capture("compare_unknown_changed_again")
        composeRule.onNodeWithTag(CompareTestTags.CHANGED_AGAIN).assertIsDisplayed()
    }

    @Test
    fun aBigList_showsTwoRowsOfChangesATier_untilShowAll() {
        show(big)
        composeRule.onNodeWithTag(CompareTestTags.YOURS).performClick()
        capture("compare_big_list")
        composeRule.onNodeWithTag(CompareTestTags.showAll(Side.Yours, 0)).performClick()
        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Yours, 0)).assertIsDisplayed()
    }

    // QA 14.12 (D-A2): cards not placed are compared too, in a row of their own, last.
    @Test
    fun cardsLeft_areALastRow_andCount() {
        val pool = { names: Array<String> -> Tier(-1, "", "#DAD7E0", "#46464F", names.map(::card), isPool = true) }
        val before = TierList(4, "Films", listOf(tier("S", "#B03A32", "#F1948C", "Dune"), tier("A", "#C06A25", "#E9A867"), pool(arrayOf("Moon"))))
        val after = TierList(4, "Films", listOf(pool(arrayOf("Solaris")), tier("S", "#B03A32", "#F1948C", "Dune"), tier("A", "#C06A25", "#E9A867", "Moon")))
        show(CompareWindow(compareLists(before, after, NameAndPicture()), before.title, after.title))
        composeRule.onNodeWithTag(CompareTestTags.YOURS).performClick()
        capture("compare_cards_left")
        composeRule.onNodeWithText("+ 1 added", substring = true).assertExists()
        composeRule.onNodeWithText("from Cards left", useUnmergedTree = true).assertExists()
    }

    // Designer 14.12: the first difference at the top; an empty tier in neither view.
    @Test
    fun differences_leaveOutTiersWithNone_andEmptyTiersAreNeverShown() {
        show(sciFi)
        composeRule.onNodeWithTag(CompareTestTags.WHOLE_LIST).assertIsSelected()
        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Published, 0)).assertExists()
        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Published, 1)).assertDoesNotExist()
        composeRule.onNodeWithTag(CompareTestTags.WHOLE_LIST).performClick()
        composeRule.onNodeWithTag(CompareTestTags.WHOLE_LIST).assertIsNotSelected()
        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Published, 1)).assertExists()
    }

    @Test
    fun anEmptyTier_isNotShownEvenInTheWholeList() {
        val withEmpty = TierList(3, "Films", listOf(tier("S", "#B03A32", "#F1948C", "Dune"), tier("E", "#2F6FA8", "#8DB8E3")))
        val more = withEmpty.copy(tiers = listOf(tier("S", "#B03A32", "#F1948C", "Dune", "Moon"), tier("E", "#2F6FA8", "#8DB8E3")))
        show(CompareWindow(compareLists(withEmpty, more, NameAndPicture()), withEmpty.title, more.title))
        composeRule.onNodeWithTag(CompareTestTags.WHOLE_LIST).performClick()

        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Published, 0)).assertExists()
        composeRule.onNodeWithTag(CompareTestTags.tier(Side.Published, 1)).assertDoesNotExist()
    }

    @Test
    fun replaceAndKeepEditing_answer() {
        show(sciFi)
        // QA 15.12 (N3): the ✕ is read aloud.
        composeRule.onNodeWithTag(CompareTestTags.CLOSE).assertContentDescriptionEquals("Close")
        composeRule.onNodeWithTag(CompareTestTags.REPLACE).performClick()
        composeRule.onNodeWithTag(CompareTestTags.KEEP_EDITING).performClick()
        composeRule.onNodeWithTag(CompareTestTags.CLOSE).performClick()
        composeRule.runOnIdle { assertEquals(1 to 2, replaced to kept) }
    }

    private companion object {
        const val ORANGE = 30
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))

        var id = 1L
        fun card(name: String) = TierItem(id++, name, null)
        fun tier(label: String, light: String, dark: String, vararg names: String) = Tier(label.hashCode().toLong(), label, light, dark, names.map(::card))
        fun tiers(s: Array<String>, a: Int, b: Array<String>, c: Int, d: Int) = listOf(
            tier("S", "#B03A32", "#F1948C", *s),
            tier("A", "#C06A25", "#E9A867", *(1..a).map { "A film $it" }.toTypedArray()),
            tier("B", "#B88A00", "#E7CB6B", *b),
            tier("C", "#3E8E5E", "#86C9A0", *(1..c).map { "C film $it" }.toTypedArray()),
            tier("D", "#2F6FA8", "#8DB8E3", *(1..d).map { "D film $it" }.toTypedArray()),
        )

        val published = TierList(1, "Sci-fi films", tiers(arrayOf("Dune", "Arrival", "Gravity", "Blade Runner"), 21, arrayOf("The Matrix", "Moon", "Her"), 34, 39))
        val yours = TierList(
            1,
            "Sci-fi films I love",
            tiers(arrayOf("Dune", "Arrival", "Blade Runner", "The Matrix", "Interstellar"), 21, arrayOf("Moon", "Solaris"), 34, 39).let { list ->
                list.mapIndexed { i, t -> if (i == 3) t.copy(items = listOf(card("Her")) + t.items) else t }
            },
        )
        val sciFi = CompareWindow(compareLists(published, yours, NameAndPicture()), published.title, yours.title)

        val bigPublished = TierList(2, "Every film", listOf(tier("S", "#B03A32", "#F1948C", *(1..600).map { "Film $it" }.toTypedArray())))
        val bigYours = TierList(2, "Every film", listOf(tier("S", "#B03A32", "#F1948C", *((1..600).filter { it % 7 != 0 }.map { "Film $it" } + (1..90).map { "New $it" }).toTypedArray())))
        val big = CompareWindow(compareLists(bigPublished, bigYours, NameAndPicture()), bigPublished.title, bigYours.title)
    }
}
