package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import kotlin.math.roundToInt

/** How the server finds a section's or a topic's picture: one too dark, or narrower than 1200 px, wants a look. */
data class PictureLook(val dim: Boolean, val narrow: Boolean) {
    val ok: Boolean get() = !dim && !narrow
}

/**
 * What Save in the picture window sends: a picture already in this person's
 * folder (null keeps the one there), the page a found one came from for a
 * topic's credit, and the point that stays in view (null for the centre).
 */
data class PictureChange(val pictureId: String?, val link: String?, val focus: CoverFocus?)

/** A picture made ready on this phone for the window: the whole of it, in its own shape, [width] by [height]. */
data class ReadyPicture(val uri: String, val width: Int, val height: Int)

/** A picture of [width] by [height], under a section's least of 960 by 600. */
class PictureTooSmall(val width: Int, val height: Int) : Exception("The picture is $width × $height px")

/**
 * The size a whole [size] picture goes up at, in its own shape: 1600 on the long side at most,
 * never under 960 by 600 (a 3:1 panorama goes up at 1800 by 600), as the website sends it.
 */
fun wholePictureSize(size: PictureSize): PictureSize {
    val down = minOf(1f, SectionPictureSize.LONG_SIDE.toFloat() / maxOf(size.width, size.height))
    val scale = maxOf(down, SectionPictureSize.MIN_WIDTH.toFloat() / size.width, SectionPictureSize.MIN_HEIGHT.toFloat() / size.height)
    return PictureSize(
        maxOf(SectionPictureSize.MIN_WIDTH, (size.width * scale).roundToInt()),
        maxOf(SectionPictureSize.MIN_HEIGHT, (size.height * scale).roundToInt()),
    )
}

/** Under 960 wide or 600 high: too small to be a section's or a topic's picture. */
fun PictureSize.tooSmallForSection(): Boolean = width < SectionPictureSize.MIN_WIDTH || height < SectionPictureSize.MIN_HEIGHT
