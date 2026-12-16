package com.artiuillab.tieryourlife.feature.tier.board.common

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class Hsl(val hue: Float, val saturation: Float, val lightness: Float) {
    fun toColor(): Color {
        if (saturation == 0f) return Color(lightness, lightness, lightness)
        val q = if (lightness < 0.5f) {
            lightness * (1f + saturation)
        } else {
            lightness + saturation - lightness * saturation
        }
        val p = 2f * lightness - q
        val h = hue / FULL_TURN

        fun hueToChannel(t: Float): Float {
            var tt = t
            if (tt < 0f) tt += 1f
            if (tt > 1f) tt -= 1f
            return when {
                tt < 1f / SIXTHS -> p + (q - p) * SIXTHS * tt
                tt < 1f / 2f -> q
                tt < 2f / THIRDS -> p + (q - p) * (2f / THIRDS - tt) * SIXTHS
                else -> p
            }
        }

        return Color(
            red = hueToChannel(h + 1f / THIRDS),
            green = hueToChannel(h),
            blue = hueToChannel(h - 1f / THIRDS),
        )
    }

    fun toHex(): String {
        val color = toColor()
        val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
        val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
        val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
        return "%02X%02X%02X".format(r, g, b)
    }
}

fun Color.toHsl(): Hsl {
    val r = red
    val g = green
    val b = blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val lightness = (maxC + minC) / 2f
    if (maxC == minC) return Hsl(hue = 0f, saturation = 0f, lightness = lightness)

    val delta = maxC - minC
    val saturation = if (lightness < 0.5f) delta / (maxC + minC) else delta / (2f - maxC - minC)
    val hue = SEXTANT * when (maxC) {
        r -> ((g - b) / delta) + (if (g < b) SIXTHS else 0f)
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + GREEN_TO_BLUE
    }
    return Hsl(hue = (hue + FULL_TURN) % FULL_TURN, saturation = saturation, lightness = lightness)
}

fun hexToHsl(hex: String): Hsl = parseTierColor(hex, fallback = Color.Gray).toHsl()

fun contrastRatio(foreground: Color, background: Color): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + FLARE) / (darker + FLARE)
}

private fun relativeLuminance(color: Color): Double {
    fun channel(component: Float): Double {
        val c = component.toDouble()
        return if (c <= SRGB_LINEAR_UNTIL) c / SRGB_LINEAR_SLOPE else ((c + SRGB_OFFSET) / SRGB_SCALE).pow(SRGB_GAMMA)
    }
    return RED_WEIGHT * channel(color.red) + GREEN_WEIGHT * channel(color.green) + BLUE_WEIGHT * channel(color.blue)
}

private const val FULL_TURN = 360f
private const val SEXTANT = 60f
private const val SIXTHS = 6f
private const val THIRDS = 3f
private const val GREEN_TO_BLUE = 4f

// WCAG 2 relative luminance and contrast ratio.
private const val FLARE = 0.05
private const val SRGB_LINEAR_UNTIL = 0.03928
private const val SRGB_LINEAR_SLOPE = 12.92
private const val SRGB_OFFSET = 0.055
private const val SRGB_SCALE = 1.055
private const val SRGB_GAMMA = 2.4
private const val RED_WEIGHT = 0.2126
private const val GREEN_WEIGHT = 0.7152
private const val BLUE_WEIGHT = 0.0722
