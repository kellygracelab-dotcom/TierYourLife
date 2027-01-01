package com.artiuillab.tieryourlife.feature.tier.board.share

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.scale
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.artiuillab.tieryourlife.core.settings.nextWholeCut
import com.artiuillab.tieryourlife.core.settings.wholeCutAtOrBefore
import com.artiuillab.tieryourlife.feature.tier.board.common.parseTierColor
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.wrapWords
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.coverFrame

/** What the short picture and the whole one draw alike. [side]: the margin left and right of everything on a picture [width] wide. */
internal class PicturePen(private val canvas: Canvas, private val width: Float, private val side: Float) {

    fun background(height: Float) {
        canvas.drawColor(BACKGROUND)
        val glow = Paint().apply {
            shader = RadialGradient(width * GLOW_X, -GLOW_RISE, GLOW_RADIUS, GLOW, 0, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width, height, glow)
    }

    /** "by Danylo · 176 cards ranked", the name bright and bold, the rest muted. */
    fun byLine(words: PictureWords, baseline: Float) {
        val muted = text(BY_SIZE, MUTED)
        val line = TextUtils.ellipsize(words.byLine, muted, width - 2 * side, TextUtils.TruncateAt.END).toString()
        val name = words.author?.takeIf { it.isNotBlank() && it in line }.orEmpty()
        val styled = SpannableString(line).apply {
            val at = line.indexOf(name)
            setSpan(StyleSpan(Typeface.BOLD), at, at + name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(TEXT), at, at + name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        // Laid out as one line: drawn piece by piece, Arabic came out in the wrong order.
        val laid = StaticLayout.Builder.obtain(styled, 0, styled.length, muted, 2 * width.toInt()).build()
        canvas.withTranslation(side - laid.getLineLeft(0), baseline - laid.getLineBaseline(0)) { laid.draw(this) }
    }

    /** A tier's row with its band, [bandWidth] wide, and its label in it; the cards are drawn over it. */
    fun row(tier: Tier, row: RectF, radius: Float, bandWidth: Float, labelSize: Float) {
        val shape = Path().apply { addRoundRect(row, radius, radius, Path.Direction.CW) }
        canvas.withClip(shape) {
            drawRect(row, Paint().apply { color = ROW_FILL })
            // The picture is always dark, so the band takes the tier's dark colour.
            val band = parseTierColor(tier.colorDark, fallback = androidx.compose.ui.graphics.Color(CELL_FILL))
            drawRect(row.left, row.top, row.left + bandWidth, row.bottom, Paint().apply { color = band.toArgb() })
        }
        val label = text(labelSize, ON_BAND, bold = true).apply { textAlign = Paint.Align.CENTER }
        val room = bandWidth - LABEL_INSET
        while (label.textSize > LABEL_SMALLEST && label.measureText(tier.label) > room) label.textSize -= 2f
        val labelText = TextUtils.ellipsize(tier.label, label, room, TextUtils.TruncateAt.END).toString()
        canvas.drawText(labelText, row.left + bandWidth / 2, row.centerY() + label.textSize * BASELINE_DROP, label)
    }

    fun cell(frame: RectF, radius: Float) {
        canvas.drawRoundRect(frame, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CELL_FILL })
    }

    /** The part of [picture] the board shows for [focus], filling [frame] edge to edge. */
    fun cover(picture: Bitmap, focus: CoverFocus?, frame: RectF, radius: Float) {
        val small = halved(picture, frame, focus)
        val cut = coverFrame(small.width.toFloat(), small.height.toFloat(), frame.width() / frame.height(), focus)
        val scale = frame.width() / cut.width.toFloat()
        val place = Matrix().apply {
            setScale(scale, scale)
            postTranslate(frame.left - cut.left.toFloat() * scale, frame.top - cut.top.toFloat() * scale)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(place) }
        }
        canvas.drawRoundRect(frame, radius, radius, paint)
        if (small !== picture) small.recycle()
    }

    /** As the board draws it: white, two lines at most, on a shade that darkens toward the foot. */
    fun nameStrip(title: String, frame: RectF, radius: Float, size: Float) {
        val text = text(size, android.graphics.Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        val maxWidth = frame.width() - 2 * NAME_PADDING
        val words = title.split(' ', '\n', '\t').filter { it.isNotEmpty() }
        val wrapped = wrapWords(words, maxWidth.toInt()) { text.measureText(it).toInt() }
        val lines = listOfNotNull(wrapped.firstOrNull(), wrapped.drop(1).joinToString(" ").takeIf { it.isNotEmpty() })
            .map { TextUtils.ellipsize(it, text, maxWidth, TextUtils.TruncateAt.END).toString() }
        val lineHeight = text.textSize * NAME_LINE
        val stripTop = frame.bottom - lines.size * lineHeight - NAME_SHADE_RISE
        val shade = Paint().apply {
            shader = LinearGradient(0f, stripTop, 0f, frame.bottom, android.graphics.Color.TRANSPARENT, NAME_SHADE, Shader.TileMode.CLAMP)
        }
        canvas.withClip(Path().apply { addRoundRect(frame, radius, radius, Path.Direction.CW) }) {
            drawRect(frame.left, stripTop, frame.right, frame.bottom, shade)
        }
        var y = frame.bottom - NAME_PADDING - (lines.size - 1) * lineHeight
        for (line in lines) {
            canvas.drawText(line, frame.centerX(), y, text)
            y += lineHeight
        }
    }

    /** A card with no picture: its name in the middle of its cell. */
    fun title(title: String, frame: RectF, size: Float, most: Int = TILE_TITLE_LINES) {
        val paint = text(size, ON_CELL).apply { textAlign = Paint.Align.CENTER }
        val maxWidth = frame.width() - TILE_TITLE_INSET
        val lines = mutableListOf<String>()
        var rest = title.trim()
        while (rest.isNotEmpty() && lines.size < most) {
            val cut = lineEnd(rest, paint.breakText(rest, true, maxWidth, null))
            lines += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty() && lines.isNotEmpty()) {
            lines[lines.lastIndex] = TextUtils.ellipsize(lines.last() + " " + rest, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        }
        val lineHeight = paint.textSize * TILE_TITLE_LINE
        var y = frame.centerY() - (lines.size - 1) * lineHeight / 2 + paint.textSize * BASELINE_DROP
        for (line in lines) {
            canvas.drawText(line, frame.centerX(), y, paint)
            y += lineHeight
        }
    }

    /**
     * The logo and name on the left; on the right the list's address whole,
     * smaller if it must be. An address cut short leads nowhere, so one that
     * still does not fit gives way to [PictureWords.shortFooter].
     */
    fun footer(words: PictureWords, middle: Float, height: Float = PILL_HEIGHT) {
        ShareLogo.draw(canvas, RectF(side, middle - LOGO / 2, side + LOGO, middle + LOGO / 2))
        val brand = text(BRAND_SIZE, TEXT, bold = true)
        val brandLeft = side + LOGO + LOGO_GAP
        canvas.drawText(BRAND, brandLeft, middle + BRAND_SIZE * BASELINE_DROP, brand)

        val pill = text(PILL_TEXT, ON_PILL, bold = true)
        val room = width - side - (brandLeft + brand.measureText(BRAND) + 2 * LOGO_GAP) - 2 * PILL_PAD_X
        var footer = words.footer
        while (pill.textSize > PILL_SMALLEST && pill.measureText(footer) > room) pill.textSize -= 1f
        if (pill.measureText(footer) > room) {
            footer = words.shortFooter
            pill.textSize = PILL_TEXT
            while (pill.textSize > PILL_SMALLEST && pill.measureText(footer) > room) pill.textSize -= 1f
        }
        val pillWidth = pill.measureText(footer) + 2 * PILL_PAD_X
        val frame = RectF(width - side - pillWidth, middle - height / 2, width - side, middle + height / 2)
        canvas.drawRoundRect(frame, height / 2, height / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PILL_FILL })
        canvas.drawText(footer, frame.left + PILL_PAD_X, middle + pill.textSize * BASELINE_DROP, pill)
    }

    /** Halved until less than twice what is drawn: filtering alone skips pixels past that, and a small poster comes out jagged. */
    private fun halved(picture: Bitmap, frame: RectF, focus: CoverFocus?): Bitmap {
        val zoom = focus?.zoom ?: CoverFocus.MIN_ZOOM
        var small = picture
        while (small.width >= 2 * frame.width() * zoom && small.height >= 2 * frame.height() * zoom) {
            val next = small.scale(small.width / 2, small.height / 2)
            if (small !== picture) small.recycle()
            small = next
        }
        return small
    }

    companion object {
        const val BY_SIZE = 30f
        const val PILL_HEIGHT = 64f

        /** How far below its middle a line's baseline sits, as a share of its size. */
        const val BASELINE_DROP = 0.36f

        private const val LABEL_SMALLEST = 22f
        private const val LABEL_INSET = 16f
        private const val LOGO = 56f
        private const val LOGO_GAP = 14f
        private const val BRAND = "TierYourLife"
        private const val BRAND_SIZE = 32f
        private const val PILL_TEXT = 28f
        private const val PILL_SMALLEST = 20f
        private const val PILL_PAD_X = 28f
        private const val NAME_PADDING = 7f
        private const val NAME_LINE = 1.15f
        private const val NAME_SHADE_RISE = 24f
        private const val TILE_TITLE_INSET = 12f
        private const val TILE_TITLE_LINES = 3
        private const val TILE_TITLE_LINE = 1.2f
        private const val GLOW_X = 0.9f
        private const val GLOW_RISE = 67.5f
        private const val GLOW_RADIUS = 700f

        const val BACKGROUND = 0xFF12151C.toInt()
        const val CELL_FILL = 0xFF2A3140.toInt()
        const val TEXT = 0xFFEEF0F5.toInt()
        const val MUTED = 0xFFA3A9B8.toInt()
        const val FAINT = 0xFF6B7385.toInt()
        const val ON_CELL = 0xFFD6DBE6.toInt()
        private const val GLOW = 0x26A9C7FF
        private const val ROW_FILL = 0xFF1B2029.toInt()
        private const val ON_BAND = 0xFF1B1B1F.toInt()
        private const val PILL_FILL = 0xFFA9C7FF.toInt()
        private const val ON_PILL = 0xFF0B2A55.toInt()
        private const val NAME_SHADE = 0xC7000000.toInt()

        fun text(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
        }

        /**
         * The whole name in two lines at most, broken between words: a long one takes a smaller size first,
         * and only what still does not fit ends in an ellipsis. Leaves [paint] at the size chosen.
         */
        fun titleLines(title: String, paint: TextPaint, width: Float): List<String> {
            val words = title.split(' ', '\n', '\t').filter { it.isNotEmpty() }
            fun wrap() = wrapWords(words, width.toInt()) { paint.measureText(it).toInt() }
            var wrapped = wrap()
            while (paint.textSize > TITLE_SMALLEST && (wrapped.size > 2 || wrapped.any { paint.measureText(it) > width })) {
                paint.textSize -= 2f
                wrapped = wrap()
            }
            return listOf(wrapped.firstOrNull().orEmpty()) + listOfNotNull(wrapped.drop(1).joinToString(" ").takeIf { it.isNotEmpty() })
                .map { TextUtils.ellipsize(it, paint, width, TextUtils.TruncateAt.END).toString() }
        }

        private const val TITLE_SMALLEST = 42f
    }
}

/** Where a line of [text] with room for [fits] chars ends: at a space if it can, never inside an emoji. */
internal fun lineEnd(text: String, fits: Int): Int {
    if (fits >= text.length) return text.length
    val space = text.lastIndexOf(' ', fits)
    if (space > 0) return space
    return text.wholeCutAtOrBefore(fits).takeIf { it > 0 } ?: text.nextWholeCut(0)
}
