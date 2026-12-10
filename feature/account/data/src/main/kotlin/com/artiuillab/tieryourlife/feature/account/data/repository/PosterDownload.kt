package com.artiuillab.tieryourlife.feature.account.data.repository

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

/** How long and how much a poster for a face may take (Codex AD39). */
internal data class PosterLimits(
    val connectMs: Long = 10_000,
    val readMs: Long = 15_000,
    val wholeMs: Long = 30_000,
    val mostBytes: Long = MOST_POSTER_BYTES,
)

private const val MOST_POSTER_BYTES = 16L * 1024 * 1024

private val posters by lazy { OkHttpClient() }

/**
 * A poster's bytes into a new file in [folder]. Refused past [PosterLimits]; a
 * failure or cancellation part of the way leaves no file behind, and
 * cancelling ends the call rather than waiting out a read.
 */
internal suspend fun fetchPoster(address: String, folder: File, limits: PosterLimits = PosterLimits()): File {
    val client = posters.newBuilder()
        .connectTimeout(limits.connectMs, TimeUnit.MILLISECONDS)
        .readTimeout(limits.readMs, TimeUnit.MILLISECONDS)
        .callTimeout(limits.wholeMs, TimeUnit.MILLISECONDS)
        .build()
    val call = client.newCall(Request.Builder().url(address).build())
    val file = File(folder, "source-${UUID.randomUUID()}")
    var whole = false
    try {
        coroutineScope {
            val hangUp = launch {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                call.execute().use { response ->
                    posterOf(response, limits.mostBytes).byteStream().use { copyAtMost(it, file, limits.mostBytes) }
                }
            } finally {
                hangUp.cancel()
            }
        }
        whole = true
    } catch (closed: IOException) {
        // Cancelled, the closed call's own error is not the news.
        currentCoroutineContext().ensureActive()
        throw closed
    } finally {
        if (!whole) file.delete()
    }
    return file
}

private fun posterOf(response: Response, mostBytes: Long): ResponseBody {
    val body = response.body?.takeIf { response.isSuccessful } ?: throw IOException("The poster's server answered ${response.code}")
    if (body.contentLength() > mostBytes) throw IOException("The poster is larger than $mostBytes bytes")
    return body
}

/** [input] into [file], refused once past [mostBytes]: a size the server did not say is counted as it comes. */
internal suspend fun copyAtMost(input: InputStream, file: File, mostBytes: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    file.outputStream().use { output ->
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > mostBytes) throw IOException("The poster is larger than $mostBytes bytes")
            output.write(buffer, 0, read)
        }
    }
}
