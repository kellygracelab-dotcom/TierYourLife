package com.artiuillab.tieryourlife.feature.tier.board.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia

private const val ROW_TINT_ALPHA = 0.12f

/** B in the light theme, gold, as on the site (artboard 56). */
const val B_LIGHT = "B88A00"

/** B's olive before 18.11.2026: the lists made until then keep it, and it is drawn as [B_LIGHT]. */
const val OLD_B_LIGHT = "A98B1F"

/** A colour that does not read as one comes back null. */
fun tierColorOrNull(hex: String): Color? = parseTierColor(hex).takeIf { it != Color.Unspecified }

const val ROW_HOVER_TINT_ALPHA = 0.24f

fun parseTierColor(hex: String, fallback: Color = Color.Unspecified): Color {
    val body = hex.removePrefix("#").let { if (it.equals(OLD_B_LIGHT, ignoreCase = true)) B_LIGHT else it }
    if (body.length != RGB_DIGITS && body.length != ARGB_DIGITS) return fallback

    var value = 0L
    for (char in body) {
        val digit = when (char) {
            in '0'..'9' -> char - '0'
            in 'a'..'f' -> char - 'a' + 10
            in 'A'..'F' -> char - 'A' + 10
            else -> return fallback
        }
        value = value * HEX_BASE + digit
    }

    return if (body.length == RGB_DIGITS) Color(value or OPAQUE) else Color(value)
}

fun rowTintFor(band: Color, surface: Color, alpha: Float = ROW_TINT_ALPHA): Color =
    band.copy(alpha = alpha).compositeOver(surface)

data class TierRowColors(
    val band: Color,
    val rowTint: Color,
    val onBand: Color,
)

@Composable
fun tierRowColors(colorLight: String, colorDark: String): TierRowColors {
    val media = TierYourLifeMedia.current
    val surface = MaterialTheme.colorScheme.surface
    val hex = if (media.isDark) colorDark else colorLight
    val band = parseTierColor(hex, fallback = media.unrankedRibbon)

    return TierRowColors(
        band = band,
        rowTint = rowTintFor(band, surface),
        onBand = media.onTierBand,
    )
}

/**
 * Small words on a band, a caption or a badge, need 4.5 to 1 (Codex AU13).
 * Where the theme's letter falls short, as white does on A's orange and B's
 * gold, the band's words take the other letter, the dark theme's near-black
 * or white, if that reads better. The band keeps the author's colour; a lone
 * letter, large, keeps the theme's on the board. Off it, in the game's result,
 * the picker, Move to and the cover, every letter is held to 4.5 (Designer 13.12).
 */
fun TierRowColors.forSmallText(): TierRowColors {
    val now = contrastRatio(onBand, band)
    val other = if (onBand.luminance() >= WHITE_LETTER) DARK_LETTER else Color.White
    return if (now >= SMALL_TEXT_FROM || contrastRatio(other, band) <= now) this else copy(onBand = other)
}

/** The dark theme's letter on a band; the light theme's near-black text reaches only 4.35 to 1 on A. */
private val DARK_LETTER = Color(0xFF121318)

/** WCAG AA for text below the large sizes. */
internal const val SMALL_TEXT_FROM = 4.5

/**
 * A tier's colour as a button under a white letter (artboard 18): A's orange and
 * B's ochre left the letter near 3.9 and 3.3 to 1. The colour is darkened, its
 * hue kept, until the letter reaches 5 to 1. A dark letter, the dark theme's,
 * keeps the colour as it is.
 */
fun TierRowColors.forLetterOnButton(): TierRowColors =
    if (onBand.luminance() < WHITE_LETTER) this else copy(band = band.darkenedForWhite())

internal fun Color.darkenedForWhite(): Color {
    if (whiteContrast(this) >= WHITE_LETTER_FROM) return this
    // As the site does it: each channel scaled down in steps of 2 %, so the hue stays.
    for (step in 1 until DARKEN_STEPS) {
        val k = 1f - step * DARKEN_STEP
        val darker = Color(red = toByte(red * k), green = toByte(green * k), blue = toByte(blue * k), alpha = alpha)
        if (whiteContrast(darker) >= WHITE_LETTER_FROM) return darker
    }
    return Color.Black.copy(alpha = alpha)
}

/** WCAG contrast of a white letter on [color], 1 to 21. */
internal fun whiteContrast(color: Color): Float = (WHITE_LUMINANCE + FLARE) / (color.luminance() + FLARE)

private fun toByte(channel: Float): Float = Math.round(channel * BYTE) / BYTE

internal const val WHITE_LETTER_FROM = 5f
private const val WHITE_LETTER = 0.5f
private const val WHITE_LUMINANCE = 1f
private const val FLARE = 0.05f
private const val DARKEN_STEP = 0.02f
private const val DARKEN_STEPS = 50
private const val BYTE = 255f

private const val RGB_DIGITS = 6
private const val ARGB_DIGITS = 8
private const val HEX_BASE = 16
private const val OPAQUE = 0xFF000000L
