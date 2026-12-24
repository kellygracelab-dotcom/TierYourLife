package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Quick sort and a board already placed (design brief of 22.12, pictures 4, 8 and 9). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class BigBoardScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent { TierYourLifeTheme(darkTheme = dark) { content() } }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Composable
    private fun Sheet(picker: Picker) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(top = 24.dp),
        ) { PickerContent(picker, PickerActions()) }
    }

    @Composable
    private fun WideDialog(picker: Picker) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 760.dp).heightIn(max = 363.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) { Column { PickerContent(picker, PickerActions(), wide = true) } }
        }
    }

    @Test
    fun aBigBoard_quickSortFirst() = capture("play_quick_picker") { Sheet(big) }

    @Test
    fun aBigBoard_quickSortFirst_dark() = capture("play_quick_picker_dark", dark = true) { Sheet(big) }

    @Test
    fun aCardToSort() = capture("play_quick_sort") { SortScreen(sort, NO_ACTIONS) }

    @Test
    fun aCardToSort_dark() = capture("play_quick_sort_dark", dark = true) { SortScreen(sort, NO_ACTIONS) }

    // Six tiers, the most there are, on CI's own window.
    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun aCardToSort_sixTiers_narrowRussian() = capture("play_quick_sort_narrow_ru") {
        SortScreen(sort.copy(tiers = sort.tiers + SortTier(GROUPS.last().copy(tierId = 6, label = "Никогда"), 101)), NO_ACTIONS)
    }

    @Test
    @Config(qualifiers = "w930dp-h411dp-land-xhdpi")
    fun aCardToSort_landscape() = capture("play_quick_sort_landscape") { SortScreen(sort, NO_ACTIONS) }

    @Test
    fun aSortedGameSaved() = capture("play_quick_saved") { Sheet(big.copy(resume = saved)) }

    @Test
    fun aSortedGameSaved_dark() = capture("play_quick_saved_dark", dark = true) { Sheet(big.copy(resume = saved)) }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun aSortedGameSaved_narrowRussian() = capture("play_quick_saved_narrow_ru") { Sheet(big.copy(resume = saved)) }

    @Test
    fun aPlacedBoard_theNewCardsFirst() = capture("play_placed_board") { Sheet(placed) }

    @Test
    fun aPlacedBoard_dark() = capture("play_placed_board_dark", dark = true) { Sheet(placed) }

    @Test
    fun aPlacedBoard_nothingNew() = capture("play_placed_board_edges") {
        Sheet(placed.copy(groups = GROUPS, chosen = GROUPS.map { it.tierId }.toSet(), placed = PlacedOffer(placed = 25, fresh = 0, placeDuels = 0, edgeDuels = 12)))
    }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun aPlacedBoard_narrowRussian() = capture("play_placed_board_narrow_ru") { Sheet(placed) }

    @Test
    @Config(qualifiers = "w930dp-h411dp-land-xhdpi")
    fun aPlacedBoard_landscape() = capture("play_placed_board_landscape") { WideDialog(placed) }

    // QA, 24.12: every card placed, and the games were out of sight under "Place into".
    @Test
    @Config(qualifiers = "w930dp-h411dp-land-xhdpi")
    fun aPlacedBoard_nothingNew_landscape_theGamesRightUnderTheOffer() = capture("play_placed_board_edges_landscape") {
        val offer = PlacedOffer(placed = 25, fresh = 0, placeDuels = 0, edgeDuels = 12)
        WideDialog(placed.copy(groups = GROUPS, chosen = GROUPS.map { it.tierId }.toSet(), placed = offer, placeInto = PlaceInto(GROUPS)))
    }

    @Test
    fun aBoardOfOneTier() = capture("play_one_tier_board") { Sheet(oneTier) }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
        val NO_ACTIONS = SortActions({}, {}, {})

        val GROUPS = listOf(
            CardGroup(1L, "S", "Masterpiece", "#B03A32", "#F1948C", count = 4, isPool = false),
            CardGroup(2L, "A", "Great", "#C06A25", "#E9A867", count = 7, isPool = false),
            CardGroup(3L, "B", "Good", "#C9A227", "#E7CB6B", count = 8, isPool = false),
            CardGroup(4L, "C", "Watchable", "#3E8E5E", "#86C9A0", count = 4, isPool = false),
            CardGroup(5L, "D", "No", "#2F6FA8", "#8DB8E3", count = 2, isPool = false),
        )

        fun pool(count: Int) = CardGroup(POOL, "Unranked", null, "#DAD7E0", "#46464F", count = count, isPool = true)

        val big = Picker(title = "Films", groups = listOf(pool(200)), chosen = setOf(POOL), placeInto = PlaceInto(GROUPS.map { it.copy(count = 0) }))

        val placed = Picker(
            title = "Movies I watched",
            groups = listOf(pool(8)) + GROUPS,
            chosen = (GROUPS.map { it.tierId } + POOL).toSet(),
            placeInto = PlaceInto(GROUPS),
            placed = PlacedOffer(placed = 25, fresh = 8, placeDuels = 24, edgeDuels = 12),
        )

        val oneTier = GROUPS.first().copy(label = "Seen", caption = null, count = 40).let { seen ->
            Picker(title = "Films", groups = listOf(seen), chosen = setOf(1L), placeInto = PlaceInto(listOf(seen)), spread = PlaceInto(GROUPS, range = GROUPS.indices))
        }

        val sort = SortState(
            card = TierItem(1, "The Grand Budapest Hotel", null),
            number = 181,
            total = 500,
            tiers = GROUPS.zip(listOf(14, 41, 63, 38, 24)) { group, count -> SortTier(group, count) },
            canUndo = true,
        )

        val saved = ResumeOffer(
            kind = GameKind.Quick,
            played = 180,
            total = 500,
            startedAt = 0,
            savedAt = System.currentTimeMillis() - 2 * DAY,
            tiers = GROUPS.zip(listOf(3, 41, 63, 2, 24)) { group, count ->
                ResultTier(group.tierId, group.label, group.colorLight, group.colorDark, List(count) { ResultCard(TierItem(it.toLong(), "Film $it", null), dashed = false) })
            },
            sorting = SortingOffer(sorted = 180, cards = 500, top = "S"),
        )
    }
}
