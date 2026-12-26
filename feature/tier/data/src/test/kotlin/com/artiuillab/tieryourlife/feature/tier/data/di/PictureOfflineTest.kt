package com.artiuillab.tieryourlife.feature.tier.data.di

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.decode.DataSource
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.IOException

/** A large picture opened once opens again with no network, from the phone's own storage. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureOfflineTest {

    private var online = true
    private val asked = mutableListOf<String>()

    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        if (!online) throw IOException("no network")
        asked += chain.request().url.toString()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(picture().toResponseBody("image/png".toMediaType())).build()
    }.build()

    @Test
    fun aLargePictureSeenBefore_comesFromThePhone_whenTheMemoryIsGoneAndTheNetworkToo() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = ImageLoaderModule.provideImageLoader(context, client)
        val request = ImageRequest.Builder(context).data(ORIGINAL).size(1080, 1800).scale(Scale.FIT).precision(Precision.INEXACT).build()

        val first = withContext(Dispatchers.Default) { loader.execute(request) }
        assertTrue((first as? ErrorResult)?.throwable.toString(), first is SuccessResult)
        assertTrue(asked.toString(), asked.single().contains("/img/1200/published/list-1/w-ab12"))

        loader.memoryCache?.clear()
        online = false
        val again = withContext(Dispatchers.Default) { loader.execute(request) }

        assertEquals(DataSource.DISK, (again as SuccessResult).dataSource)
        assertEquals(1, asked.size)
    }

    private fun picture(): ByteArray =
        ByteArrayOutputStream().also { createBitmap(1200, 1600).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    private companion object {
        const val ORIGINAL = "https://tieryourlife.com/img/original/published/list-1/w-ab12"
    }
}
