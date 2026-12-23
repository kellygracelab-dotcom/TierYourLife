package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Play's screens as they look, compared with the pictures beside the tests.
 * A change that moves a pixel on purpose re-records them
 * (`recordRoborazziDebug`); one that moves them by accident fails
 * `verifyRoborazziDebug` in CI. The picker is drawn as the sheet's content:
 * the sheet itself is a window of its own.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class PlayScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender, content: @Composable () -> Unit) {
        composeRule.setContent { TierYourLifeTheme(darkTheme = dark, colour = colour) { content() } }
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

    @Test
    fun thePicker_withASavedGame_onSomeoneElsesList() = capture("play_picker") {
        Sheet(picker.copy(resume = ResumeOffer(GameKind.Swiss, played = 48, total = 136, startedAt = System.currentTimeMillis() - DAY), intoMine = true))
    }

    @Test
    fun thePicker_dark() = capture("play_picker_dark", dark = true) {
        Sheet(picker.copy(kind = GameKind.Hill))
    }

    @Test
    fun thePicker_smartOverTheWholeList_asTheDesignDrawsIt() = capture("play_picker_smart") {
        Sheet(frieren)
    }

    @Test
    fun thePicker_smartOverTheWholeList_dark() = capture("play_picker_smart_dark", dark = true) {
        Sheet(frieren)
    }

    /** One's own board with placed cards: the block says what moves and that Undo brings it back (design brief of 22.12). */
    @Test
    fun thePicker_onesOwnPlacedBoard_saysWhatMoves() = capture("play_picker_placed") {
        Sheet(picker.copy(chosen = picker.groups.map { it.tierId }.toSet()))
    }

    @Test
    fun thePicker_onesOwnPlacedBoard_dark() = capture("play_picker_placed_dark", dark = true) {
        Sheet(picker.copy(chosen = picker.groups.map { it.tierId }.toSet()))
    }

    @Test
    fun thePicker_aSavedGameFirst_asTheDesignDrawsIt() = capture("play_picker_saved") {
        Sheet(frieren.copy(resume = ResumeOffer(GameKind.Smart, played = 16, total = 318, startedAt = System.currentTimeMillis() - 5 * DAY)))
    }

    @Test
    fun thePicker_aSavedGameThatChanged_startsAgain_dark() = capture("play_picker_saved_changed_dark", dark = true) {
        Sheet(frieren.copy(resume = savedGame.copy(kind = GameKind.Hill, changed = true)))
    }

    @Test
    @Config(qualifiers = "+ru", fontScale = 1.15f)
    fun thePicker_russian_theTilesGrowWithTheirText() = capture("play_picker_ru") {
        Sheet(frieren.copy(resume = savedGame))
    }

    // CI's emulator window: two tiles do not fit, so the games are rows.
    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun thePicker_narrowWindow_theGamesAsRows() = capture("play_picker_narrow_ru") {
        Sheet(frieren.copy(resume = savedGame))
    }

    @Test
    @Config(fontScale = 1.3f)
    fun thePicker_largeText_theGamesAsRows() = capture("play_picker_large_text") {
        Sheet(frieren)
    }

    @Test
    fun choosingCards_oneTier_ordersOnlyThatTier() = capture("play_choose_one_tier") {
        Sheet(picker.copy(page = PickerPage.Cards, chosen = setOf(1L)))
    }

    @Test
    fun choosingCards_allNinetyOneAndQuickSamples() = capture("play_choose_all_91") {
        val board = board(1L to (1L..91L).toList(), POOL to emptyList())
        Sheet(Picker(board.title, groupsOf(board), setOf(1L), cards = cardsOf(board), page = PickerPage.Cards))
    }

    @Test
    fun pickingOnTheList_cardsAndWholeTiers() = capture("play_pick_on_list") {
        PickOnList(picking(setOf(1L, 2L, 3L, 4L, 12L, 21L, 22L)), PickActions())
    }

    @Test
    fun pickingOnTheList_dark() = capture("play_pick_on_list_dark", dark = true) {
        PickOnList(picking(setOf(1L, 2L, 3L, 4L, 12L, 21L, 22L)), PickActions())
    }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp")
    fun pickingOnTheList_nothingRankedYet_narrowInRussian() = capture("play_pick_on_list_narrow_ru") {
        val board = board(1L to emptyList(), POOL to (1L..40L).toList())
        PickOnList(Picker(board.title, groupsOf(board), setOf(POOL), cards = cardsOf(board), page = PickerPage.OnList, picked = setOf(2L, 3L)), PickActions())
    }

    @Test
    @Config(qualifiers = "+w800dp-h360dp-land")
    fun pickingOnTheList_heldSideways() = capture("play_pick_on_list_landscape") {
        CompositionLocalProvider(LocalShortWindow provides true) { PickOnList(picking(setOf(1L, 2L)), PickActions()) }
    }

    private fun picking(picked: Set<Long>): Picker {
        val board = board(1L to (1L..4L).toList(), 2L to (5L..17L).toList(), 3L to listOf(18L, 19L, 20L), POOL to (21L..32L).toList())
        return Picker(board.title, groupsOf(board), setOf(1L), cards = cardsOf(board), page = PickerPage.OnList, picked = picked)
    }

    @Test
    fun aDuel_ofTwoCardsWithoutPictures() = capture("play_duel") {
        DuelScreen(duel = duel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    @Test
    fun aDuel_whileRefining_dark() = capture("play_duel_refine_dark", dark = true) {
        DuelScreen(duel = duel.copy(refining = true, number = 4, total = 17, canUndo = true), onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    @Test
    fun aSmartDuel_countsTheWholeGame() = capture("play_duel_smart") {
        DuelScreen(duel = smartDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    @Test
    fun aSmartDuel_theLastOne() = capture("play_duel_last") {
        DuelScreen(duel = smartDuel.copy(number = 63, total = 63, canUndo = true), onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    @Test
    fun aBracket_theFinal_dark() = capture("play_duel_final_dark", dark = true) {
        DuelScreen(duel = smartDuel.copy(kind = GameKind.Bracket, number = 24, total = 24, canUndo = true), onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    @Test
    fun aSmartDuel_dark() = capture("play_duel_smart_dark", dark = true) {
        DuelScreen(duel = smartDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {})
    }

    // A Galaxy Z Flip6 held sideways: wide, and short of height.

    /** The dialog as AdaptiveSheet frames it, over the dimmed board: the dialog itself is a window of its own. */
    @Composable
    private fun WideDialog(picker: Picker) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .background(Color.Black.copy(alpha = 0.32f))
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .heightIn(max = 363.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column { PickerContent(picker, PickerActions(), wide = true) }
            }
        }
    }

    @Composable
    private fun ReadyFrame(rankings: PlayRankings?, pushAsk: PushAsk? = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(top = 24.dp),
        ) {
            ReadyContent(ReadyState(cards = 15, duels = 33, board = sciFi, intoMine = rankings != null), rankings, {}, {}, {}, pushAsk = pushAsk)
        }
    }

    /** "Paused" over the duel (design brief of 22.12, picture 5): the tiers so far, the cards with one duel dashed. */
    @Composable
    private fun PausedFrame() {
        val tiers = sciFi.tiers.filterNot { it.isPool }.map { tier ->
            ResultTier(tier.id, tier.label, tier.colorLight, tier.colorDark, tier.items.map { ResultCard(it, dashed = it.id % 3 == 0L) })
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(top = 24.dp),
        ) {
            PausedContent(PausedState(tiers, dashed = 5, canApply = true), "Duel 31 of 63 · your tiers so far", PausedActions())
        }
    }

    /** A bracket's end: the winner on its plate, the cards with one duel dashed, and Smart offered for every tier. */
    @Composable
    private fun BracketReadyFrame() {
        val dashed = sciFi.tiers.flatMap { it.items }.map { it.id }.filter { it > 6 }.toSet()
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(top = 24.dp),
        ) {
            val ready = ReadyState(cards = 15, duels = 14, board = sciFi, intoMine = false, winner = TierItem(1, "Film 1", null), dashed = dashed, rough = true)
            ReadyContent(ready, null, {}, {}, {})
        }
    }

    @Test
    fun aBracketsEnd_theWinnerAndRoughTiers() = capture("play_ready_bracket") { BracketReadyFrame() }

    @Test
    fun aBracketsEnd_dark() = capture("play_ready_bracket_dark", dark = true) { BracketReadyFrame() }

    @Test
    fun paused_theTiersSoFar() = capture("play_paused") { PausedFrame() }

    @Test
    fun paused_dark() = capture("play_paused_dark", dark = true) { PausedFrame() }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp")
    fun paused_narrowRussian() = capture("play_paused_narrow_ru") { PausedFrame() }

    private val ask = PushAsk(showing = true, grants = 0, onTurnOn = {}, onNotNow = {})

    // Design's brief of 12.12, moment 3: the card under every button of the window.
    @Test
    fun theGamesEnd_asksForNotifications() = capture("play_ready_ask") {
        ReadyFrame(PlayRankings(signedIn = true) {}, ask)
    }

    @Test
    fun theGamesEnd_asksForNotifications_dark() = capture("play_ready_ask_dark", dark = true) {
        ReadyFrame(null, ask)
    }

    // Large type stacks the buttons, Turn on first, each the card's width.
    @Test
    @Config(fontScale = 1.3f)
    fun theGamesEnd_asksForNotifications_largeType() = capture("play_ready_ask_large") {
        ReadyFrame(null, ask)
    }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun theGamesEnd_asksForNotifications_narrowRussian() = capture("play_ready_ask_narrow_ru") {
        ReadyFrame(null, ask)
    }

    // The window as a dialog up to 560 dp wide.
    @Test
    @Config(qualifiers = "w900dp-h700dp")
    fun theGamesEnd_asksForNotifications_inTheWideDialog() = capture("play_ready_ask_wide") {
        Box(Modifier.width(560.dp)) { ReadyFrame(null, ask) }
    }

    // Designer 13.12 (60): the preview's letters read at 4.5:1 or better, B's dark on its gold.
    @Test
    fun theGamesEnd_dark() = capture("play_ready_dark", dark = true) { ReadyFrame(null) }

    @Test
    fun theGamesEnd_inAColouredTheme() = capture("play_ready_coloured", colour = ThemeColour.FromHue(30)) { ReadyFrame(null) }

    // (64) «+N» keeps one line in Ukrainian too; a card goes into the count where it must.
    @Test
    @Config(qualifiers = "+uk-w320dp-h640dp-xhdpi")
    fun theGamesEnd_narrowUkrainian() = capture("play_ready_narrow_uk") { ReadyFrame(null) }

    @Test
    fun theGamesEnd_onSomeoneElsesList() = capture("play_ready") {
        ReadyFrame(PlayRankings(signedIn = true) {})
    }

    @Test
    fun theGamesEnd_onOnesOwnBoard_dark() = capture("play_ready_dark", dark = true) {
        ReadyFrame(null)
    }

    @Test
    @Config(qualifiers = "+ru", fontScale = 1.15f)
    fun theGamesEnd_aGuest_russian() = capture("play_ready_ru") {
        ReadyFrame(PlayRankings(signedIn = false) {})
    }

    // Design brief of 22.12, picture 7: the run of tiers a result goes into.
    @Test
    fun placeInto_everyTier() = capture("play_place_into_all") { Sheet(intoTiers) }

    @Test
    fun placeInto_theTopTwo_theRestLeft() = capture("play_place_into_top") { Sheet(intoTheTop) }

    @Test
    fun placeInto_theTopTwo_dark() = capture("play_place_into_top_dark", dark = true) { Sheet(intoTheTop) }

    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp-xhdpi")
    fun placeInto_narrowRussian() = capture("play_place_into_narrow_ru") { Sheet(intoTheTop) }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun placeInto_landscape() = capture("play_place_into_landscape") { WideDialog(intoTheTop) }

    private val savedGame = ResumeOffer(GameKind.Swiss, played = 48, total = 136, startedAt = System.currentTimeMillis() - DAY)

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_thePicker_theFourGamesAbreast() = capture("play_landscape_picker") {
        WideDialog(picker.copy(resume = savedGame))
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_thePicker_dark() = capture("play_landscape_picker_dark", dark = true) {
        WideDialog(picker.copy(resume = savedGame))
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_thePicker_placedCardsWarned() = capture("play_landscape_picker_placed") {
        WideDialog(picker.copy(page = PickerPage.Games, intoMine = true, chosen = picker.groups.filterNot { it.isPool }.map { it.tierId }.toSet()))
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_choosingCards_inTwoColumns() = capture("play_landscape_choose") {
        WideDialog(manyTiers.copy(page = PickerPage.Cards))
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_choosingCards_dark() = capture("play_landscape_choose_dark", dark = true) {
        WideDialog(manyTiers.copy(page = PickerPage.Cards))
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_aDuel_skipBetweenTheCards() = capture("play_landscape_duel") {
        PictureNeverLoads { DuelScreen(duel = pictureDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {}) }
    }

    @Test
    @Config(qualifiers = FLIP_LANDSCAPE)
    fun landscape_aDuel_dark() = capture("play_landscape_duel_dark", dark = true) {
        PictureNeverLoads { DuelScreen(duel = pictureDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {}) }
    }

    // Codex D13: the same poster and edge face as on the board and in the search, as the duel crops them.
    @Test
    fun aDuel_ofPhotographs() = capture("play_duel_photos") {
        TestPictures.Provide { DuelScreen(duel = photoDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {}) }
    }

    @Test
    fun aDuel_ofPhotographs_dark() = capture("play_duel_photos_dark", dark = true) {
        TestPictures.Provide { DuelScreen(duel = photoDuel, onPick = {}, onSkip = {}, onUndo = {}, onQuit = {}) }
    }

    // The address can't load; without this the shot races the failed request and catches the card still loading.
    @OptIn(ExperimentalCoilApi::class)
    @Composable
    private fun PictureNeverLoads(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { _, request ->
                AsyncImagePainter.State.Error(null, ErrorResult(null, request, IllegalStateException("never loads")))
            },
            content = content,
        )
    }

    private companion object {
        const val FLIP_LANDSCAPE = "w930dp-h411dp-land-xhdpi"

        const val DAY = 24 * 60 * 60 * 1000L

        // Text antialiasing differs a little between the Windows that records
        // and the Linux that verifies; a real change moves far more than this.
        val OPTIONS = RoborazziOptions(
            compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F),
        )

        val picker = Picker(
            title = "Sci-fi films",
            groups = listOf(
                CardGroup(POOL, "Unranked", null, "#DAD7E0", "#46464F", count = 22, isPool = true),
                CardGroup(1L, "S", "Masterpieces", "#B03A32", "#F1948C", count = 6, isPool = false),
                CardGroup(2L, "A", null, "#C06A25", "#E9A867", count = 6, isPool = false),
            ),
            chosen = setOf(POOL, 1L, 2L),
        )

        val duel = DuelState(
            kind = GameKind.Swiss,
            first = TierItem(1, "Dune: Part Two", null),
            second = TierItem(2, "Everything Everywhere All at Once", null),
            number = 2,
            total = 136,
            round = 1,
            rounds = 8,
            canUndo = true,
        )

        /** The design's example: Smart over all 25 cards of someone else's list. */
        val frieren = Picker(
            title = "Frieren characters",
            groups = listOf(CardGroup(POOL, "Unranked", null, "#DAD7E0", "#46464F", count = 25, isPool = true)),
            chosen = setOf(POOL),
            intoMine = true,
        )

        val smartDuel = DuelState(
            kind = GameKind.Smart,
            first = TierItem(1, "Frieren", null),
            second = TierItem(2, "Stark", null),
            number = 5,
            total = 63,
            canUndo = true,
        )

        val manyTiers = Picker(
            title = "Sci-fi films",
            groups = listOf(
                CardGroup(POOL, "Unranked", null, "#DAD7E0", "#46464F", count = 22, isPool = true),
                CardGroup(1L, "S", "Masterpiece", "#B03A32", "#F1948C", count = 142, isPool = false),
                CardGroup(2L, "A", "Great", "#C06A25", "#E9A867", count = 27, isPool = false),
                CardGroup(3L, "B", "Good", "#C9A227", "#E7CB6B", count = 64, isPool = false),
                CardGroup(4L, "C", "Watchable", "#3E8E5E", "#86C9A0", count = 89, isPool = false),
                CardGroup(5L, "D", "No", "#2F6FA8", "#8DB8E3", count = 102, isPool = false),
            ),
            chosen = setOf(POOL, 2L),
        )

        val intoTiers = manyTiers.copy(
            chosen = setOf(POOL),
            placeInto = PlaceInto(manyTiers.groups.filterNot { it.isPool }),
        )

        val intoTheTop = intoTiers.copy(placeInto = intoTiers.placeInto.copy(range = 0..1))

        /** A finished game's board: four tiers with cards, so one is counted rather than drawn. */
        val sciFi = TierList(
            id = 1,
            title = "Sci-fi films",
            tiers = listOf(
                Tier(1, "S", "#B03A32", "#F1948C", (1L..3L).map { TierItem(it, "Film $it", null) }),
                Tier(2, "A", "#C06A25", "#E9A867", (4L..10L).map { TierItem(it, "Film $it", null) }),
                Tier(3, "B", "#C9A227", "#E7CB6B", (11L..13L).map { TierItem(it, "Film $it", null) }),
                Tier(4, "C", "#3E8E5E", "#86C9A0", (14L..15L).map { TierItem(it, "Film $it", null) }),
                Tier(5, "D", "#2F6FA8", "#8DB8E3", emptyList()),
                Tier(POOL, "Unranked", "#DAD7E0", "#46464F", emptyList(), isPool = true),
            ),
        )

        // The first card has a picture, which Robolectric never loads: its name stands under it.
        val photoDuel = duel.copy(
            first = TierItem(1, "Poster", TestPictures.POSTER),
            second = TierItem(2, "Face at the edge", TestPictures.FACE_AT_EDGE),
        )

        val pictureDuel = duel.copy(
            first = TierItem(1, "Annihilation", "https://example.invalid/annihilation.jpg"),
            second = TierItem(2, "Coherence", null),
            number = 49,
            round = 3,
        )
    }
}
