package com.artiuillab.tieryourlife.feature.tier.board.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.BASELINE_DROP
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.FAINT
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.TEXT
import com.artiuillab.tieryourlife.feature.tier.board.share.PicturePen.Companion.text
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * Every ranked card of a list on one picture. Drawn as the covers come: each goes straight onto [bitmap] and is let
 * go, so hundreds of them are never held at once.
 */
internal class WholePicture(list: TierList, words: PictureWords, names: Boolean) {

    /** A card and where it lies. */
    class Cell(val item: TierItem, val frame: RectF) {
        val wanted get() = WantedCover(item, frame.width(), frame.height())
    }

    private val tiers = list.tiers.filterNot { it.isPool }
    private val title = text(WholeLayout.TITLE_SIZE, TEXT, bold = true)
    private val titleLines = titleLines(list, title)
    private val layout = layoutOf(list, titleLines)

    val bitmap: Bitmap = createBitmap(WholeLayout.WIDTH, layout.height)
    private val canvas = Canvas(bitmap)
    private val pen = PicturePen(canvas, WholeLayout.WIDTH.toFloat(), WholeLayout.SIDE)

    /** Top to bottom, left to right. */
    val cells: List<Cell> = drawAllButCards(words)
    private val named = names && layout.cardWidth >= NAMED_FROM

    /** The cover as it came; whoever decoded it may let it go after this. */
    @Synchronized
    fun put(cell: Cell, cover: Bitmap) {
        pen.cover(cover, cell.item.focus, cell.frame, TILE_RADIUS)
        if (named && cell.item.title.isNotBlank()) {
            pen.nameStrip(cell.item.title, cell.frame, TILE_RADIUS, (NAME_SIZE * cell.frame.width() / NAME_AT).coerceAtLeast(NAME_SMALLEST))
        }
    }

    /** A card without a picture, or one whose picture did not come, has its name. */
    @Synchronized
    fun putName(cell: Cell) {
        pen.title(cell.item.title, cell.frame, (TITLE_SIZE * cell.frame.width() / NAME_AT).coerceAtLeast(TITLE_SMALLEST), most = TITLE_LINES)
    }

    /** As it stands now, smaller: to be looked at while the drawing goes on. */
    @Synchronized
    fun glance(): Bitmap = bitmap.scale(bitmap.width / 2, bitmap.height / 2)

    private fun drawAllButCards(words: PictureWords): List<Cell> {
        pen.background(layout.height.toFloat())
        var baseline = WholeLayout.TOP + title.textSize * FIRST_BASELINE
        titleLines.forEachIndexed { index, line ->
            if (index > 0) baseline += title.textSize * WholeLayout.TITLE_LINE
            canvas.drawText(line, WholeLayout.SIDE, baseline, title)
        }
        pen.byLine(words, layout.byLine)
        pen.footer(words, middle = layout.height - WholeLayout.FOOT_BOTTOM - WholeLayout.FOOT / 2, height = WholeLayout.FOOT)

        var top = layout.rowsTop
        return tiers.flatMap { tier ->
            val row = RectF(WholeLayout.SIDE, top, WholeLayout.WIDTH - WholeLayout.SIDE, top + layout.rowHeight(tier.items.size))
            top = row.bottom + WholeLayout.ROW_GAP
            pen.row(tier, row, ROW_RADIUS, WholeLayout.BAND, if (tier.items.isEmpty()) EMPTY_LABEL_SIZE else LABEL_SIZE)
            if (tier.items.isEmpty()) {
                val empty = text(EMPTY_SIZE, FAINT)
                canvas.drawText(words.nothingYet, row.left + WholeLayout.BAND + EMPTY_INSET, row.centerY() + EMPTY_SIZE * BASELINE_DROP, empty)
            }
            tier.items.mapIndexed { index, item -> Cell(item, frameAt(row, index)).also { pen.cell(it.frame, TILE_RADIUS) } }
        }
    }

    private fun frameAt(row: RectF, index: Int): RectF {
        val left = row.left + WholeLayout.BAND + WholeLayout.PADDING + index % layout.perLine * (layout.cardWidth + WholeLayout.GAP)
        val top = row.top + WholeLayout.PADDING + index / layout.perLine * (layout.cardHeight + WholeLayout.GAP)
        return RectF(left, top, left + layout.cardWidth, top + layout.cardHeight)
    }

    companion object {
        /** As tall as [list]'s picture will be, without drawing it. */
        fun heightOf(list: TierList): Int = layoutOf(list, titleLines(list, text(WholeLayout.TITLE_SIZE, TEXT, bold = true))).height

        private fun titleLines(list: TierList, paint: TextPaint) = PicturePen.titleLines(list.title, paint, WholeLayout.WIDTH - 2 * WholeLayout.SIDE)

        private fun layoutOf(list: TierList, titleLines: List<String>) =
            WholeLayout.of(list.tiers.filterNot { it.isPool }.map { it.items.size }, titleLines.size)

        /** Where a line's letters stand in its height, as a share of their size. */
        private const val FIRST_BASELINE = 0.82f
        private const val ROW_RADIUS = 16f
        private const val TILE_RADIUS = 6f
        private const val LABEL_SIZE = 42f
        private const val EMPTY_LABEL_SIZE = 32f
        private const val EMPTY_SIZE = 24f
        private const val EMPTY_INSET = 20f

        /** Narrower than this a name on the card cannot be read. */
        private const val NAMED_FROM = 76f

        /** The size of a name on a card as wide as the short picture's, and in step with a narrower one. */
        private const val NAME_AT = 144f
        private const val NAME_SIZE = 18f
        private const val NAME_SMALLEST = 14f
        private const val TITLE_SIZE = 22f
        private const val TITLE_SMALLEST = 11f
        private const val TITLE_LINES = 4
    }
}
