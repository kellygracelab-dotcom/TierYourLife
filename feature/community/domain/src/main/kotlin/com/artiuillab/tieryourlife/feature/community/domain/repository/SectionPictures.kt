package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PictureCrop
import com.artiuillab.tieryourlife.feature.community.domain.model.ReadyPicture

/** A picture's size in pixels, as it stands upright. */
data class PictureSize(val width: Int, val height: Int)

/**
 * A picture on its way to being a section's: measured, cut to 16:10 on this
 * phone, then put in this person's own folder, which only they and the server
 * can read. The server copies it out once a moderator approves.
 */
interface SectionPictures {

    /** How big the picked picture is, upright; [sourceUri] is a picker's answer. */
    suspend fun measure(sourceUri: String): Result<PictureSize>

    /** Cuts [crop] out as a WebP and puts it in this person's folder; answers the picture id it went under. */
    suspend fun upload(sourceUri: String, crop: PictureCrop): Result<String>

    /**
     * The whole of [sourceUri], a picker's answer or an https address, in its own shape, kept on this phone
     * to be shown and then sent by [uploadReady];
     * [com.artiuillab.tieryourlife.feature.community.domain.model.PictureTooSmall] when it is under 960 × 600.
     */
    suspend fun ready(sourceUri: String): Result<ReadyPicture>

    /** Puts a [ready] picture in this person's folder as it is; answers the picture id it went under. */
    suspend fun uploadReady(readyUri: String): Result<String>
}
