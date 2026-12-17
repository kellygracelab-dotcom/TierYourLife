package com.artiuillab.tieryourlife.core.theme.color

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// App-specific colors with no Material 3 equivalent.
data class TierYourLifeMediaColors(
    val isDark: Boolean,
    val tilePlaceholder: Color,
    val tilePlaceholderAlt: Color,
    val tileLabel: Color,
    val unrankedRibbon: Color,
    val onTierBand: Color,
    /** The Staff pick chip, green in both themes (Designer's BRIEF v2, 17.12.2026). */
    val staffPick: Color = StaffPick,
    val onStaffPick: Color = OnStaffPick,
    /** Yellow, for a word staff should look at twice, such as a topic hint in the approval queue. */
    val caution: Color,
)

internal val LightMediaColors = TierYourLifeMediaColors(
    isDark = false,
    tilePlaceholder = TilePlaceholderLight,
    tilePlaceholderAlt = TilePlaceholderAltLight,
    tileLabel = TileLabelLight,
    unrankedRibbon = UnrankedRibbonLight,
    onTierBand = OnTierBandLight,
    caution = CautionLight,
)

internal val DarkMediaColors = TierYourLifeMediaColors(
    isDark = true,
    tilePlaceholder = TilePlaceholderDark,
    tilePlaceholderAlt = TilePlaceholderAltDark,
    tileLabel = TileLabelDark,
    unrankedRibbon = UnrankedRibbonDark,
    onTierBand = OnTierBandDark,
    caution = CautionDark,
)

internal val LocalMediaColors = staticCompositionLocalOf { LightMediaColors }

object TierYourLifeMedia {
    val current: TierYourLifeMediaColors
        @Composable
        get() = LocalMediaColors.current
}
