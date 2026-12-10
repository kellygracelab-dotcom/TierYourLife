package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Codex AD30: a tier of many different names shares one size, and a name is measured once for it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-420dpi")
class TextTierMeasureOnceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val words = listOf("Eternal", "Sunshine", "Spotless", "Interstellar", "Midnight", "Detroit-style", "Grand", "Budapest", "Whiplash", "Moonlight")
    private val titles = List(NAMES) { i -> (0 until 2 + i % 4).joinToString(" ") { words[(i * 7 + it * 3) % words.size] } + " $i" }

    private lateinit var fitters: TextCardFitters
    private lateinit var fresh: TextCardFitters
    private lateinit var base: TextStyle
    private lateinit var density: Density

    private fun withFitters() {
        composeRule.setContent {
            TierYourLifeTheme {
                fitters = TextCardFitters(rememberTextMeasurer())
                fresh = TextCardFitters(rememberTextMeasurer())
                base = LocalTextStyle.current
                density = LocalDensity.current
            }
        }
        composeRule.waitForIdle()
    }

    private fun shared(names: List<String>, scale: Float = 1f, using: TextCardFitters = fitters): Float {
        val fitter = using.fitter(base, Density(density.density, scale), 44.dp, 64.dp, 8.dp)
        return sharedCardTitleSize(names) { fitter.fit(it) }!!
    }

    @Test
    fun unchangedNamesAreNotMeasuredAgain_andTheSharedSizeIsTheSame() {
        withFitters()
        val size = shared(titles)
        val first = fitters.measurements

        assertEquals(size, shared(titles))
        assertEquals("nothing new to measure", first, fitters.measurements)

        val oneChanged = titles.toMutableList().apply { this[5] = "Eternal Sunshine of the Spotless Mind" }
        val changedSize = shared(oneChanged)
        val forOne = fitters.measurements - first
        assertTrue("one new name took $forOne of the first $first", forOne in 1 until first / 50)

        assertEquals("the same size as measured afresh", shared(oneChanged, using = fresh), changedSize)
    }

    @Test
    fun aLargerFontScale_isMeasuredForItself_andAgreesWithAFreshMeasure() {
        withFitters()
        val ordinary = shared(titles)
        val large = shared(titles, scale = 2f)
        val afterLarge = fitters.measurements

        assertEquals(ordinary, shared(titles, using = fresh))
        assertEquals(large, shared(titles, scale = 2f, using = fresh))
        shared(titles)
        shared(titles, scale = 2f)
        assertEquals("each scale kept its own", afterLarge, fitters.measurements)
        assertNotSame(fitters.fitter(base, Density(density.density, 1f), 44.dp, 64.dp, 8.dp), fitters.fitter(base, Density(density.density, 2f), 44.dp, 64.dp, 8.dp))
    }

    @Test
    fun onTheBoard_aTierScrolledAwayAndBack_measuresNothingNew() {
        lateinit var board: TextCardFitters
        val list = TierList(
            id = 1,
            title = "Films",
            tiers = List(12) { t -> tier(t.toLong(), List(3) { TierItem(t * 10L + it, "A$it", imageUrl = null) }) } +
                tier(TEXT, titles.mapIndexed { i, title -> TierItem(10_000L + i, title, imageUrl = null) }) +
                Tier(id = 99L, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true),
        )
        composeRule.setContent {
            TierYourLifeTheme {
                board = TextCardFitters(rememberTextMeasurer())
                CompositionLocalProvider(LocalTextCardFitters provides board) {
                    TierDetailScreenContent(state = TierDetailUiState.Success(list))
                }
            }
        }
        val rows = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)

        rows.performScrollToIndex(TEXT.toInt())
        composeRule.waitForIdle()
        val firstEntry = board.measurements
        rows.performScrollToIndex(0)
        composeRule.waitForIdle()
        rows.performScrollToIndex(TEXT.toInt())
        composeRule.waitForIdle()

        assertTrue("the text tier was measured", firstEntry > NAMES)
        assertEquals(firstEntry, board.measurements)
    }

    private fun tier(id: Long, items: List<TierItem>) = Tier(id = id, label = "T$id", colorLight = "#000000", colorDark = "#000000", items = items)

    private companion object {
        const val NAMES = 300
        const val TEXT = 12L
    }
}
