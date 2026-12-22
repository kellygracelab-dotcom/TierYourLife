package com.artiuillab.tieryourlife.feature.tier.board

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LongBoardNavigationTest : TierDetailScreenTestBase() {
    private val list get() = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
    private val thumb get() = composeRule.onNodeWithTag("board_scroll_thumb")
    private val root get() = composeRule.onRoot()
    private val sizes = listOf(22, 44, 86, 58, 18)

    private val posters by lazy {
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        List(12) { index ->
            val file = File(directory, "long-board-poster-$index.png")
            val bitmap = Bitmap.createBitmap(56, 84, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.HSVToColor(floatArrayOf(index * 30f, .75f, .65f)))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
            }
            Canvas(bitmap).drawText((index + 1).toString(), 8f, 45f, paint)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            Uri.fromFile(file).toString()
        }
    }

    private fun board(counts: List<Int>) = counts.mapIndexed { index, count ->
        tier(
            index + 1L, listOf("S", "A", "B", "C", "D")[index],
            List(count) {
            item(index * 1000L + it, "Card $index/$it").copy(imageUrl = posters[(it + index) % posters.size])
        },
        )
    }.asTierList()

    private fun frame(name: String) {
        if (InstrumentationRegistry.getArguments().getString("saveBoardFrames") != "true") return
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "long-board").apply { mkdirs() }
        val bitmap = root.captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // The place is said in the bar now (Codex review 22.12); the grip still says it in full to TalkBack.
    private fun caption() = thumb.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun scroll() = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun swipeBoard() {
        list.performTouchInput { swipe(Offset(centerX, height * .75f), Offset(centerX, height * .49f), 400) }
    }

    @Test
    fun fastScrollMovesBothWaysInsideOneLargeTier() {
        setScreen(TierDetailUiState.Success(board(listOf(228))))
        thumb.assertDoesNotExist()
        swipeBoard()
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.mainClock.advanceTimeBy(160)
            thumb.assertIsDisplayed()
            val start = scroll()
            val grip = thumb.fetchSemanticsNode().boundsInRoot.center
            val area = list.fetchSemanticsNode().boundsInRoot
            root.performTouchInput {
                down(grip)
                moveTo(Offset(grip.x, area.top + area.height * .82f), delayMillis = 72)
            }
            composeRule.mainClock.advanceTimeBy(96)
            val below = scroll()
            val lowerRows = rowNumbers(caption())
            assertEquals(2, lowerRows.size)
            assertTrue(lowerRows.first() > 1 && lowerRows.first() <= lowerRows.last())
            assertTrue("downward thumb drag inside the same tier: $start -> $below", below > start)
            root.performTouchInput { moveTo(Offset(grip.x, area.top + area.height * .25f), delayMillis = 72) }
            composeRule.mainClock.advanceTimeBy(96)
            assertTrue("upward thumb drag inside the same tier", scroll() < below)
            val upperRows = rowNumbers(caption())
            assertEquals(lowerRows.last(), upperRows.last())
            assertTrue(upperRows.first() < lowerRows.first())
            root.performTouchInput { up() }
            composeRule.mainClock.advanceTimeBy(3500)
            thumb.assertDoesNotExist()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun gripCrossesTiersInBothDirectionsAndShowsThePosterRow() {
        setScreen(TierDetailUiState.Success(board(sizes)))
        swipeBoard()
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.mainClock.advanceTimeBy(160)
            val grip = thumb.fetchSemanticsNode().boundsInRoot.center
            val area = list.fetchSemanticsNode().boundsInRoot
            root.performTouchInput {
                down(grip)
                moveTo(Offset(grip.x, area.top + .82f * area.height), delayMillis = 80)
            }
            composeRule.mainClock.advanceTimeBy(160)
            val later = caption()
            assertTrue("expected C and its poster row, got $later", later.startsWith("C · ") && rowNumbers(later).size == 2)
            composeRule.onNodeWithTag(TierDetailTestTags.SCROLL_SPOT).assertIsDisplayed()
            frame("scroll-down-C")
            root.performTouchInput { moveTo(Offset(grip.x, area.top + .18f * area.height), delayMillis = 80) }
            composeRule.mainClock.advanceTimeBy(160)
            val earlier = caption()
            val numbers = rowNumbers(earlier)
            assertTrue("expected A and a row inside A, got $earlier", earlier.startsWith("A · ") && numbers.size == 2 && numbers[0] in 1..numbers[1])
            frame("scroll-up-A")
            root.performTouchInput { up() }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    private fun rowNumbers(label: String) = Regex("\\d+").findAll(label).map { it.value.toInt() }.toList()

    @Test
    fun aShortBoardHasNoGripAfterASwipe() {
        setScreen(TierDetailUiState.Success(board(listOf(2, 1))))
        swipeBoard()
        thumb.assertDoesNotExist()
    }

    @Test
    fun compactTierStaysUnderTheFingerAndCancelRestoresTheExactPosters() {
        val state = mutableStateOf(board(sizes))
        val original = state.value
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(state.value),
                    actions = TierDetailActions(onReorderTiers = { ids ->
                    state.value = state.value.copy(tiers = ids.map { id -> state.value.tiers.single { it.id == id } })
                }),
                )
            }
        }
        list.performScrollToIndex(2)
        swipeBoard()
        val area = list.fetchSemanticsNode().boundsInRoot
        val band = composeRule.onNodeWithTag(TierDetailTestTags.tierBand(3)).fetchSemanticsNode().boundsInRoot
        val hold = Offset(band.center.x, area.top + area.height * .65f)
        assertTrue(band.contains(hold))
        composeRule.mainClock.advanceTimeBy(2500)
        frame("reorder-before")
        val before = scroll()
        val visible = visibleBPosters()
        assertTrue(visible.isNotEmpty())
        root.performTouchInput {
            down(hold)
            advanceEventTime(600)
            moveBy(Offset(0f, 1f))
        }
        composeRule.waitForIdle()
        val held = composeRule.onAllNodesWithTag("compact_tier_3").fetchSemanticsNodes().firstOrNull()?.boundsInRoot
            ?: composeRule.onNodeWithTag(TierDetailTestTags.tierRow(3)).fetchSemanticsNode().boundsInRoot
        assertTrue("B must contain the original finger $hold, B is $held", held.contains(hold))
        frame("reorder-held-B")
        val next = composeRule.onNodeWithTag("compact_tier_4").fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput {
            moveTo(Offset(hold.x, next.y), delayMillis = 75)
        }
        frame("reorder-moving-B")
        root.performTouchInput { cancel() }
        composeRule.waitForIdle()
        assertEquals(original, state.value)
        frame("reorder-cancelled")
        assertEquals(before, scroll(), 0f)
        assertEquals(visible, visibleBPosters())

        root.performTouchInput {
            down(hold)
            advanceEventTime(600)
            moveBy(Offset(0f, 1f))
        }
        composeRule.waitForIdle()
        root.performTouchInput {
            moveTo(Offset(hold.x, next.y), delayMillis = 75)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(1L, 2L, 4L, 3L, 5L), state.value.tiers.map { it.id })
        composeRule.onNodeWithTag(TierDetailTestTags.tierBand(3)).assertIsDisplayed()
        assertEquals(original.tiers[2].items, state.value.tiers[3].items)
        frame("reorder-committed")
    }

    private fun visibleBPosters() = (2000L until 2086L).mapNotNull { id ->
        composeRule.onAllNodesWithTag(TierDetailTestTags.tile(id)).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
            ?.takeUnless { it.isEmpty }?.let { id to it }
    }
}
