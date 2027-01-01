package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Where the picture is sent from. Matches the provider declared by the app. */
private const val SHARED_DIR = "shared"
private const val AUTHORITY_SUFFIX = ".share"

/** Small enough to send at once, and a chat makes its own JPEG of it anyway: a PNG of hundreds of covers is three times as large. */
private const val JPEG_QUALITY = 92

/** Where the caption points. Not Play itself: until launch its page is "not found" to anyone who is not a tester, and this page links to it. */
const val SHARE_LINK = "https://tieryourlife.com"

/** The [whole] list's picture or the short one, written where the share sheet can read it; null when it could not be. One file of each, overwritten: a share is a moment, not a library. */
internal suspend fun writePicture(context: Context, bitmap: Bitmap, whole: Boolean): KeptPicture? {
    val dir = File(context.cacheDir, SHARED_DIR)
    val file = File(dir, if (whole) "board.jpg" else "board-short.jpg")
    // Before a byte of it changes: what was kept there is another picture from here on.
    SharedPictures.forget(file)
    return withContext(Dispatchers.IO) {
        runCatching {
            dir.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            KeptPicture(FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file), file)
        }.onFailure { Timber.w(it, "Could not write the board picture") }.getOrNull()
    }
}

/**
 * The chooser with the picture and its [caption]; the caption matters as much
 * as the picture, since a chat shows it under the photo and it is the only
 * part a friend can tap. False when nothing could take it.
 */
internal fun sendPicture(context: Context, uri: Uri, caption: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching { context.startActivity(Intent.createChooser(send, null)) }
        .onFailure { Timber.w(it, "Nothing to share the picture with") }
        .isSuccess
}

/** A picture made: the file that goes out, and where it lies for the sheet to show it again. */
internal class KeptPicture(val uri: Uri, val file: File) {
    /** Read back for the sheet while it is open; null when the file is gone or will not open. */
    suspend fun read(): Bitmap? = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() }
}

/**
 * The last pictures made, the whole list's and the short one, kept until the board changes: sharing the same board
 * again is instant, its preview included. Only the files and digests of what was drawn are held, never a picture or the
 * board (Codex AD33).
 */
internal object SharedPictures {
    private val kept = ConcurrentHashMap<File, Pair<String, KeptPicture>>()

    fun get(key: String): KeptPicture? = kept.values.firstOrNull { it.first == key }?.second

    fun keep(key: String, picture: KeptPicture) {
        kept[picture.file] = key to picture
    }

    fun forget(file: File) {
        kept.remove(file)
    }

    fun forget() = kept.clear()
}

/** Everything the picture is drawn from: a change to any of it is a new picture. */
internal data class PictureKey(val list: TierList, val whole: Boolean, val names: Boolean, val byLine: String, val footer: String) {
    fun digest(): String = MessageDigest.getInstance("SHA-256").digest(toString().toByteArray()).joinToString("") { "%02x".format(it) }
}
