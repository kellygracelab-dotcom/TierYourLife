package com.artiuillab.tieryourlife.feature.community.data.picture

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

/** What a found picture may be: the server's own limit for pictures from other sites. */
private const val MOST_BYTES = 4 * 1024 * 1024
private const val TIMEOUT_MILLIS = 8_000

/**
 * The folder the picture window keeps its one picture in: emptied each time
 * another is made ready, so at most the last one stays in the cache.
 */
internal fun freshReadyFolder(cache: File): File = File(cache, "admin-pictures").apply {
    listFiles()?.forEach(File::delete)
    mkdirs()
}

/** A found picture's bytes, https only and at most four megabytes, in [folder]; the address as it was given. */
internal fun download(address: String, folder: File): File {
    val connection = requireNotNull(URL(address).openConnection() as? HttpsURLConnection) { "Only https pictures" }
    connection.connectTimeout = TIMEOUT_MILLIS
    connection.readTimeout = TIMEOUT_MILLIS
    try {
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("The picture answered ${connection.responseCode}")
        val file = File(folder, "found-${UUID.randomUUID()}")
        val whole = connection.inputStream.use { input -> file.outputStream().use { output -> copyAtMost(input, output, MOST_BYTES) } }
        if (!whole) {
            file.delete()
            throw IOException("The picture is over four megabytes")
        }
        return file
    } finally {
        connection.disconnect()
    }
}

/** Copies all of [input] unless it holds more than [most] bytes: then false, with only the start written. */
internal fun copyAtMost(input: InputStream, output: OutputStream, most: Int): Boolean {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0
    var read = input.read(buffer)
    while (read >= 0) {
        total += read
        if (total > most) return false
        output.write(buffer, 0, read)
        read = input.read(buffer)
    }
    return true
}
