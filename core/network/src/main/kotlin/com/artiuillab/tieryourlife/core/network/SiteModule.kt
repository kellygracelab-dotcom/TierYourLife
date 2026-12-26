package com.artiuillab.tieryourlife.core.network

import com.google.firebase.appcheck.FirebaseAppCheck
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** The website's own functions, which keep what a shared link opens; called as this install and this person. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SiteRetrofit

private const val SITE = "https://tieryourlife.com/"
private const val POST = "POST"
private const val ANSWER_WAIT_SECONDS = 30L

/** The site spends the token of a POST as it checks it, so each one gets a token [once]; the rest go with the [usual]. */
class SiteAppCheckInterceptor(private val usual: () -> String?, private val once: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        AppCheckInterceptor(if (chain.request().method == POST) once else usual).intercept(chain)
}

@Module
@InstallIn(SingletonComponent::class)
object SiteModule {

    @SiteRetrofit
    @Provides
    @Singleton
    fun provideSiteRetrofit(tokens: CallerTokens): Retrofit = siteRetrofit(
        SITE,
        OkHttpClient.Builder()
            .readTimeout(ANSWER_WAIT_SECONDS, TimeUnit.SECONDS)
            // Sent again by the client itself, a POST would carry a token already spent.
            .retryOnConnectionFailure(false)
            .addInterceptor(SiteAppCheckInterceptor(usual = tokens::appCheckToken, once = ::tokenForOnce))
            .addInterceptor(IdTokenInterceptor(tokens::idToken))
            .build(),
    )

    fun siteRetrofit(baseUrl: String, client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(networkJson.asConverterFactory("application/json".toMediaType()))
            .build()

    private fun tokenForOnce(): String? =
        runCatching { FirebaseAppCheck.getInstance().limitedUseAppCheckToken.asFuture().get().token }
            .onFailure { Timber.w(it, "One-use App Check token unavailable") }
            .getOrNull()
}
