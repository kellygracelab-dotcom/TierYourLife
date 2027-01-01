package com.artiuillab.tieryourlife.feature.tier.board.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.BASELINE_DROP
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.BY_SIZE
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.FAINT
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.MUTED
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.ON_CELL
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.PILL_HEIGHT
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.TEXT
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.text
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlin.math.ceil

/**
 * The words on the picture, worded in composition: [byLine] under the title
 * with [author] in it set bold, the pill's [footer] and, when the address
 * does not fit, [shortFooter]; [nothingYet] on an empty tier, [cards] on a
 * tier drawn as a thin band, and [seeAll] when the picture leaves cards out.
 */
class PictureWords(
    val byLine: String,
    val author: String?,
    val footer: String,
    val shortFooter: String,
    val nothingYet: String,
    val cards: (Int) -> String,
    val seeAll: (Int) -> String,
    /** "+12" on the last tile of a row too long to show whole. */
    val more: (Int) -> String = { "+$it" },
)

/**
 * A board as a picture of 1080×1350, the shape a chat and a feed show whole:
 * dark whatever the phone's theme, as the list's link preview is. A long list
 * gives each tier one line of large covers ending in "+N", twelve covers in
 * all, and the tiers after them thin bands with their count; a list of up to
 * 24 cards is drawn whole in smaller ones. The deck is not drawn: the count
 * under the title already says how many are ranked.
 */
object BoardPicture {

    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val COVER_BUDGET = 12
    const val SMALL_LIST = 24

    private const val SIDE = 60f
    private const val TOP = 64f
    private const val TITLE_SIZE = 58f
    private const val TITLE_LINE = 1.08f
    private const val BY_GAP = 14f
    private const val ROWS_GAP_ABOVE = 44f
    private const val ROW_GAP = 12f
    private const val ROW_RADIUS = 20f
    private const val BAND = 112f
    private const val LABEL_SIZE = 54f
    private const val THIN_LABEL_SIZE = 34f
    private const val THIN = 64f
    private const val CELLS_PADDING = 14f
    private const val BIG_W = 144f
    private const val BIG_H = 206f
    private const val BIG_GAP = 12f
    private const val SMALL_W = 100f
    private const val SMALL_H = 144f
    private const val SMALL_GAP = 10f
    private const val TILE_RADIUS = 12f
    private const val MORE_SIZE = 40f
    private const val COUNT_SIZE = 26f
    private const val EMPTY_SIZE = 24f
    private const val TEXT_INSET = 22f
    private const val SEE_GAP = 16f
    private const val SEE_SIZE = 26f
    private const val SEE_ROOM = 64f
    private const val FOOT_BOTTOM = 52f
    private const val TILE_TEXT_SIZE = 22f
    private const val NAME_TEXT_SIZE = 18f
    private const val NAME_SCALE_MIN = 0.8f

    /** One tier on the picture: a line (or, for a short list, lines) of covers, or a thin band. */
    sealed interface Row {
        val tier: Tier

        /** [shown] covers, then a "+[more]" cell when the tier has more than fit. */
        data class Covers(override val tier: Tier, val shown: List<TierItem>, val more: Int, val small: Boolean) : Row

        data class Thin(override val tier: Tier) : Row
    }

    /** The rows, top to bottom, and how many ranked cards are not on the picture. */
    data class Plan(val rows: List<Row>, val left: Int, val ranked: Int)

    /** The covers the picture draws, in order: only these are worth fetching. */
    internal fun drawnCovers(list: TierList): List<WantedCover> =
        plan(list, titleLines(list.title, titlePaint()).size).rows.filterIsInstance<Row.Covers>().flatMap { row ->
            row.shown.map { if (row.small) WantedCover(it, SMALL_W, SMALL_H) else WantedCover(it, BIG_W, BIG_H) }
        }

    /** The layout for a title of [titleLineCount] lines. A list of up to [SMALL_LIST] cards whole, if it fits; else twelve covers. */
    fun plan(list: TierList, titleLineCount: Int): Plan {
        val tiers = list.tiers.filterNot { it.isPool }
        val ranked = tiers.sumOf { it.items.size }
        val room = rowsBottom() - rowsTop(titleLineCount)
        if (ranked <= SMALL_LIST) {
            val whole = tiers.map { tier ->
                if (tier.items.isEmpty()) Row.Thin(tier) else Row.Covers(tier, tier.items, more = 0, small = true)
            }
            if (heightOf(whole) <= room) return Plan(whole, left = 0, ranked = ranked)
        }
        val rows = tiers.map<Tier, Row> { Row.Thin(it) }.toMutableList()
        var budget = COVER_BUDGET
        val cells = cellsPerLine(BIG_W, BIG_GAP)
        for ((index, tier) in tiers.withIndex().filter { it.value.items.isNotEmpty() }) {
            val shown = if (tier.items.size <= minOf(cells, budget)) tier.items.size else minOf(cells - 1, budget)
            val candidate = Row.Covers(tier, tier.items.take(shown), more = tier.items.size - shown, small = false)
            val tried = rows.toMutableList().also { it[index] = candidate }
            if (budget == 0 || heightOf(tried) > room) break
            rows[index] = candidate
            budget -= shown
        }
        val left = ranked - rows.sumOf { (it as? Row.Covers)?.shown?.size ?: 0 }
        return Plan(rows, left = left, ranked = ranked)
    }

    /** The picture. [pictures] are by card id; a card without one is drawn as its title. With [names], a cover carries its name along its foot. */
    fun render(list: TierList, words: PictureWords, pictures: Map<Long, Bitmap>, names: Boolean = false): Bitmap {
        val title = titlePaint()
        val titleLines = titleLines(list.title, title)
        val plan = plan(list, titleLines.size)

        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)
        val pen = PicturePen(canvas, WIDTH.toFloat(), SIDE)
        pen.background(HEIGHT.toFloat())

        var baseline = TOP + title.textSize
        titleLines.forEachIndexed { index, line ->
            if (index > 0) baseline += title.textSize * TITLE_LINE
            canvas.drawText(line, SIDE, baseline, title)
        }
        pen.byLine(words, baseline + BY_GAP + BY_SIZE)

        var y = rowsTop(titleLines.size)
        for (row in plan.rows) {
            val height = heightOf(row)
            drawRow(canvas, pen, row, y, height, words, pictures, names)
            y += height + ROW_GAP
        }
        if (plan.left > 0) {
            val see = text(SEE_SIZE, MUTED, bold = true).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(words.seeAll(plan.ranked), WIDTH / 2f, y - ROW_GAP + SEE_GAP + SEE_SIZE, see)
        }
        pen.footer(words, middle = HEIGHT - FOOT_BOTTOM - PILL_HEIGHT / 2)
        return bitmap
    }

    private fun rowsTop(titleLineCount: Int) =
        TOP + TITLE_SIZE * (1 + TITLE_LINE * (titleLineCount - 1)) + BY_GAP + BY_SIZE + ROWS_GAP_ABOVE

    /** Rows end where the "see all" line still fits above the footer. */
    private fun rowsBottom() = HEIGHT - FOOT_BOTTOM - PILL_HEIGHT - SEE_ROOM - SEE_GAP

    private fun cellsPerLine(width: Float, gap: Float): Int =
        ((WIDTH - 2 * SIDE - BAND - 2 * CELLS_PADDING + gap) / (width + gap)).toInt()

    private fun heightOf(rows: List<Row>): Float = rows.sumOf { heightOf(it).toDouble() }.toFloat() + ROW_GAP * (rows.size - 1).coerceAtLeast(0)

    private fun heightOf(row: Row): Float = when (row) {
        is Row.Thin -> THIN
        is Row.Covers -> {
            val (h, gap) = if (row.small) SMALL_H to SMALL_GAP else BIG_H to BIG_GAP
            val perLine = cellsPerLine(if (row.small) SMALL_W else BIG_W, gap)
            val cells = row.shown.size + if (row.more > 0) 1 else 0
            val lines = ceil(cells / perLine.toFloat()).toInt().coerceAtLeast(1)
            2 * CELLS_PADDING + lines * h + (lines - 1) * gap
        }
    }

    private fun titlePaint() = text(TITLE_SIZE, TEXT, bold = true)

    private fun titleLines(title: String, paint: TextPaint) = PicturePen.titleLines(title, paint, WIDTH - 2 * SIDE)

    private fun drawRow(canvas: Canvas, pen: PicturePen, row: Row, top: Float, height: Float, words: PictureWords, pictures: Map<Long, Bitmap>, names: Boolean) {
        val labelSize = if (row is Row.Thin) THIN_LABEL_SIZE else LABEL_SIZE
        pen.row(row.tier, RectF(SIDE, top, WIDTH - SIDE, top + height), ROW_RADIUS, BAND, labelSize)

        when (row) {
            is Row.Thin -> {
                val count = row.tier.items.size
                val paint = if (count == 0) text(EMPTY_SIZE, FAINT) else text(COUNT_SIZE, MUTED, bold = true)
                val line = if (count == 0) words.nothingYet else words.cards(count)
                canvas.drawText(line, SIDE + BAND + TEXT_INSET, top + height / 2 + paint.textSize * BASELINE_DROP, paint)
            }
            is Row.Covers -> drawCovers(canvas, pen, row, top, pictures, names, words.more)
        }
    }

    private fun drawCovers(canvas: Canvas, pen: PicturePen, row: Row.Covers, top: Float, pictures: Map<Long, Bitmap>, names: Boolean, more: (Int) -> String) {
        val (w, h, gap) = if (row.small) Triple(SMALL_W, SMALL_H, SMALL_GAP) else Triple(BIG_W, BIG_H, BIG_GAP)
        val perLine = cellsPerLine(w, gap)
        val startX = SIDE + BAND + CELLS_PADDING
        val startY = top + CELLS_PADDING
        fun frameAt(index: Int): RectF {
            val x = startX + (index % perLine) * (w + gap)
            val y = startY + (index / perLine) * (h + gap)
            return RectF(x, y, x + w, y + h)
        }
        row.shown.forEachIndexed { index, item ->
            val frame = frameAt(index)
            val picture = pictures[item.id]
            if (picture != null) {
                pen.cover(picture, item.focus, frame, TILE_RADIUS)
                if (names && item.title.isNotBlank()) pen.nameStrip(item.title, frame, TILE_RADIUS, NAME_TEXT_SIZE * (w / BIG_W).coerceAtLeast(NAME_SCALE_MIN))
            } else {
                pen.cell(frame, TILE_RADIUS)
                pen.title(item.title, frame, TILE_TEXT_SIZE * (w / BIG_W))
            }
        }
        if (row.more > 0) {
            val frame = frameAt(row.shown.size)
            pen.cell(frame, TILE_RADIUS)
            val more = text(MORE_SIZE * (w / BIG_W), ON_CELL, bold = true).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(more(row.more), frame.centerX(), frame.centerY() + more.textSize * BASELINE_DROP, more)
        }
    }
}
