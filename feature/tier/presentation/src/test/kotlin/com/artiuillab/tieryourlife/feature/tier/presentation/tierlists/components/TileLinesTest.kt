package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The tiles of a row stand as tall as the longest name among them needs, and a row of short names stays short. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TileLinesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val names = listOf("Films", "Every film of the last ten years that I would gladly watch once more", "Games", "Cities", "Books")

    @Test
    fun aRowTakesTheLinesOfItsLongestName() {
        lateinit var lines: TileLines
        composeRule.setContent { TierYourLifeTheme { lines = rememberTileLines() } }
        composeRule.runOnIdle {
            val lists = names.mapIndexed { at, name -> TierListSummary(id = at.toLong(), title = name, tiers = emptyList()) }
            assertEquals(listOf(3, 3, 1, 1, 1), lists.indices.map { lines.inRowOf(it, lists, width = 330.dp) })
        }
    }

    @Test
    fun columns_areThoseTheGridFits() {
        assertEquals(listOf(1, 1, 2, 2, 3), listOf(100.dp, 311.dp, 312.dp, 473.dp, 474.dp).map(::columnsIn))
    }
}
