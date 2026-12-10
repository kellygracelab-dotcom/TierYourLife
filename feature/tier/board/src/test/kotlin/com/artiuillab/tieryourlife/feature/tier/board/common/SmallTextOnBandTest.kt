package com.artiuillab.tieryourlife.feature.tier.board.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ReadyColours
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AU13: a caption on A or B read at 3.94 and 3.15 to 1 under a white letter. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SmallTextOnBandTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val colours = listOf(
        ThemeColour.Lavender,
        ThemeColour.Ready(ReadyColours.MATCHA),
        ThemeColour.Ready(ReadyColours.PEACH),
        ThemeColour.Ready(ReadyColours.SKY),
        ThemeColour.FromHue(0),
        ThemeColour.FromHue(280),
    )

    private val defaults = listOf(
        "S" to ("#B03A32" to "#F1948C"),
        "A" to ("#C06A25" to "#E9A867"),
        "B" to ("#B88A00" to "#D8C05A"),
        "C" to ("#3F7F55" to "#7FC393"),
        "D" to ("#3C6E99" to "#86B8DE"),
    )

    private fun <T> inEveryTheme(read: @Composable () -> T): List<Pair<String, T>> {
        val seen = mutableListOf<Pair<String, T>>()
        composeRule.setContent {
            colours.forEach { colour ->
                listOf(false, true).forEach { dark ->
                    TierYourLifeTheme(darkTheme = dark, colour = colour) { seen += "$colour dark=$dark" to read() }
                }
            }
        }
        composeRule.waitForIdle()
        return seen
    }

    @Test
    fun defaultTierCaptionsMeetTextContrast() {
        val seen = inEveryTheme {
            defaults.map { (tier, hex) ->
                val plain = tierRowColors(hex.first, hex.second)
                Triple(tier, plain, plain.forSmallText())
            }
        }
        seen.forEach { (theme, tiers) ->
            tiers.forEach { (tier, plain, small) ->
                val ratio = contrastRatio(small.onBand, small.band)
                assertTrue("$tier in $theme: %.2f".format(ratio), ratio >= SMALL_TEXT_FROM)
                assertEquals("$tier keeps its colour in $theme", plain.band, small.band)
            }
        }
    }

    @Test
    fun onlyAAndBInTheLightThemeChangeTheirWords_theDarkThemeKeepsItsLetter() {
        val seen = inEveryTheme {
            defaults.associate { (tier, hex) ->
                val plain = tierRowColors(hex.first, hex.second)
                tier to (plain.onBand != plain.forSmallText().onBand)
            }
        }
        seen.forEach { (theme, changed) ->
            val expected = if (theme.endsWith("dark=true")) emptySet() else setOf("A", "B")
            assertEquals(theme, expected, changed.filterValues { it }.keys)
        }
    }
}
