package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** UX review 23.12, item 6: popular cards in the tray of a list just started with a theme. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class StarterTrayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val added = mutableStateOf(emptySet<Int>())
    private val offered = mutableStateOf(true)
    private val memory = InMemoryBoardLayoutMemory()
    private var left = 0

    @Before
    fun plainPictures() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(ApplicationProvider.getApplicationContext<android.content.Context>()).components {
            add(
                Interceptor { chain ->
                    val at = chain.request.data.toString().substringAfterLast('/').toInt()
                    SuccessResult(ColorImage(POSTERS[at % POSTERS.size].toInt(), 200, 300), chain.request, DataSource.MEMORY)
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    @Test
    fun aTapPutsItsCardOnTheList_andTheRestStay() {
        show()
        composeRule.onNodeWithText(TITLE).assertIsDisplayed()

        composeRule.onNodeWithTag(TierDetailTestTags.starter(-1)).assertIsOff().performClick()
        assertEquals(setOf(0), added.value)
        composeRule.onNodeWithTag(TierDetailTestTags.tile(100)).assertIsOn()
        composeRule.onNodeWithTag(TierDetailTestTags.starter(-2)).assertIsDisplayed()

        composeRule.onNodeWithTag(TierDetailTestTags.tile(100)).performClick()
        assertEquals(emptySet<Int>(), added.value)
    }

    @Test
    fun theTrayIsAsTallAsWithTheListsOwnCards() {
        added.value = setOf(0, 1)
        show()
        val offeredHeight = trayHeight()
        offered.value = false
        composeRule.waitForIdle()

        assertEquals(trayHeight(), offeredHeight, 1f)
    }

    @Test
    fun oneCardAtATime_isTheStartOfPlacing() {
        show()
        composeRule.runOnIdle { memory.oneCardAtATime = true }
        composeRule.waitForIdle()
        assertEquals(1, left)
    }

    @Test
    fun offered() = capture("starters")

    @Test
    fun someChosen() {
        added.value = setOf(0, 2, 3)
        capture("starters_chosen")
    }

    @Test
    fun dark() {
        added.value = setOf(0, 2)
        capture("starters_dark", dark = true)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun onTheSmallestPhone_inLargeType() = capture("starters_320_large")

    @Test
    @Config(qualifiers = "ar-w360dp-h800dp-mdpi")
    fun inArabic() = capture("starters_ar", direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "en-w800dp-h1280dp-mdpi")
    fun onATabletHeldUpright() {
        added.value = setOf(1)
        capture("starters_800x1280", shape = WindowShape.of(800.dp, 1280.dp))
    }

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-mdpi")
    fun onATabletOnItsSide() {
        added.value = setOf(1)
        capture("starters_1280x800", shape = WindowShape.of(1280.dp, 800.dp))
    }

    @Test
    @Config(qualifiers = "en-w841dp-h673dp-mdpi")
    fun onAnOpenFoldable() = capture("starters_841x673", shape = WindowShape.of(841.dp, 673.dp))

    private fun trayHeight(): Float = composeRule.onNodeWithTag(TierDetailTestTags.POOL_PANEL).fetchSemanticsNode().size.height.toFloat()

    private fun show(dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr, shape: WindowShape = WindowShape.of(411.dp, 891.dp)) {
        composeRule.setContent {
            CompositionLocalProvider(LocalWindowShape provides shape, LocalBoardLayoutMemory provides memory, LocalLayoutDirection provides direction) {
                TierYourLifeTheme(darkTheme = dark) {
                    val cards = List(12) { at -> film(-1L - at, at) }
                    val mine = added.value.associateWith { film(100L + it, it) }
                    TierDetailScreenContent(
                        state = TierDetailUiState.Success(board(mine.values.toList())),
                        actions = TierDetailActions(
                            onAddClick = {},
                            trayAsk = TrayAsk.Films,
                            starters = StarterTray(
                                title = TITLE,
                                cards = cards.mapIndexed { at, card -> StarterCard(card, added = mine[at]) },
                                onToggle = { starter ->
                                    val at = cards.indexOf(starter.card)
                                    added.value = if (at in added.value) added.value - at else added.value + at
                                },
                                onLeave = { left++ },
                            ).takeIf { offered.value },
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun capture(name: String, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr, shape: WindowShape = WindowShape.of(411.dp, 891.dp)) {
        show(dark, direction, shape)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        const val TITLE = "Popular films · tap to add"
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
        val POSTERS = listOf(0xFF7A3B2E, 0xFF2E5A7A, 0xFF4E6B3A, 0xFF8A6A2F, 0xFF5B3F73, 0xFF2F6F6A)
        val ROWS = listOf("S" to "#B03A32", "A" to "#C06A25", "B" to "#B58900", "C" to "#3E8056", "D" to "#3D6E9E")

        fun film(id: Long, at: Int) = TierItem(id, "Film ${at + 1}", "https://img.test/$at")

        fun board(pool: List<TierItem>) = TierList(
            id = 1,
            title = "Films",
            category = "film_tv",
            tiers = ROWS.mapIndexed { at, (label, colour) -> Tier(at + 1L, label, colour, colour, emptyList()) } +
                Tier(9, "Pool", "#DAD7E0", "#46464F", pool, isPool = true),
        )
    }
}
