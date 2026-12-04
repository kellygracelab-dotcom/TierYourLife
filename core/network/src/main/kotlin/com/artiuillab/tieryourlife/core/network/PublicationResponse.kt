package com.artiuillab.tieryourlife.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.TimeUnit

/** Publishing can still be copying a catalogue picture after the normal ten-second read timeout. */
object PublicationResponse : Interceptor {
    private const val WAIT_SECONDS = 45

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val timed = if (request.tag(PublicationResponse::class.java) == null) chain else chain.withReadTimeout(WAIT_SECONDS, TimeUnit.SECONDS)
        return timed.proceed(request)
    }
}
