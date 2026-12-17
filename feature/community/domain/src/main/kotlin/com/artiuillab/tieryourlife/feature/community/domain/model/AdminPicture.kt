package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus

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

/** A picture made ready on this phone for the window: the largest 16:10 middle, [width] by [height]. */
data class ReadyPicture(val uri: String, val width: Int, val height: Int)

/** A picture whose 16:10 middle is only [width] px wide, narrower than a section's least. */
class PictureTooNarrow(val width: Int) : Exception("The picture's middle is $width px wide")

/** The largest 16:10 part of a [size] picture, from its middle, as fractions of it. */
fun middleCrop(size: PictureSize): PictureCrop {
    val wide = size.width.toFloat() / size.height > SectionPictureSize.ASPECT
    val width = if (wide) size.height * SectionPictureSize.ASPECT / size.width else 1f
    val height = if (wide) 1f else size.width / SectionPictureSize.ASPECT / size.height
    return PictureCrop(left = (1f - width) / 2f, top = (1f - height) / 2f, width = width, height = height)
}
