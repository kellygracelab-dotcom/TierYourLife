package com.artiuillab.tieryourlife.feature.tier.data.remote.api

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response

private val STORAGE_PREFIX = "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o".toHttpUrl()
private const val PUBLIC_ORIGIN = "https://tieryourlife.com"
private const val PUBLIC_PATH_PARTS = 3
private val WEB_HOSTS = setOf("tieryourlife.com", "tieryourlife.web.app")

/** Every address the site has had for an original, as the proxy reads them (publicMedia.ts): boards keep the forms they were given. */
private val ORIGINAL_HOSTS = setOf("tieryourlife.com", "www.tieryourlife.com", "tieryourlife.web.app", "tieryourlife.firebaseapp.com")

/** The web's pictures alone: its CDN copies stay warm through the site's deploys (Web #311, 29.11). */
private const val IMAGE_HOST = "tieryourlife-img.web.app"
private val PUBLIC_URL = PUBLIC_ORIGIN.toHttpUrl()
private const val WEB_ORIGINAL_PARTS = 5
private const val MAX_OBJECT_PATH_LENGTH = 1024
private val PUBLIC_KINDS = setOf("published", "avatars", "sections", "topics")
private val ID = Regex("[A-Za-z0-9_-]{1,128}")
private val PICTURE = Regex("[A-Za-z0-9_-]+")

/**
 * Rewrites only the network read: stored board URLs, their fingerprints and
 * the picture cache's keys stay unchanged, so nothing kept is fetched again.
 */
class PublicMediaInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.method != "GET" && original.method != "HEAD") return chain.proceed(original)
        val publicUrl = publicUrl(original.url) ?: return chain.proceed(original)
        return chain.proceed(
            original.newBuilder()
                .url(publicUrl)
                .removeHeader("Authorization")
                .removeHeader("Cookie")
                .removeHeader("X-Firebase-AppCheck")
                .build(),
        )
    }
}

private fun publicUrl(url: HttpUrl): HttpUrl? =
    publicPath(url)?.let { "https://$IMAGE_HOST/img/original/$it".toHttpUrl() } ?: imageHostUrl(url)

/** The site's /img, read from its own picture host; null for anything else. */
internal fun imageHostUrl(url: HttpUrl): HttpUrl? {
    if (url.scheme != "https" || url.host !in WEB_HOSTS || url.port != PUBLIC_URL.port) return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.pathSegments.firstOrNull() != "img") return null
    return url.newBuilder().host(IMAGE_HOST).build()
}

/** "published/{id}/{picture}" and the like for a public picture of our bucket; null for anything else. */
internal fun publicPath(url: HttpUrl): String? {
    if (url.scheme != STORAGE_PREFIX.scheme || url.host != STORAGE_PREFIX.host || url.port != STORAGE_PREFIX.port) return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.queryParameter("alt") != "media") return null
    val segments = url.pathSegments
    if (segments.size != STORAGE_PREFIX.pathSegments.size + 1 || segments.dropLast(1) != STORAGE_PREFIX.pathSegments) return null
    return checkedPath(segments.last())
}

private fun checkedPath(path: String): String? {
    val parts = path.split('/')
    if (path.length > MAX_OBJECT_PATH_LENGTH || parts.size != PUBLIC_PATH_PARTS || parts[0] !in PUBLIC_KINDS) return null
    if (!ID.matches(parts[1]) || !PICTURE.matches(parts[2])) return null
    return path
}

/** The same path, read from any of the web's addresses for the original: /img/original/{kind}/{id}/{picture}. */
private fun webOriginalPath(url: HttpUrl): String? {
    if (url.scheme != PUBLIC_URL.scheme || url.host !in ORIGINAL_HOSTS || url.port != PUBLIC_URL.port) return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.query != null) return null
    val segments = url.pathSegments
    if (segments.size != WEB_ORIGINAL_PARTS || segments[0] != "img" || segments[1] != "original") return null
    return checkedPath(segments.drop(2).joinToString("/"))
}

/**
 * The path the web keeps smaller copies of, "published/{id}/{picture}" and the like, for a picture's
 * address in our bucket or the web's address for its original, as lists and sections now carry it.
 */
internal fun copiedPath(url: HttpUrl): String? = publicPath(url) ?: webOriginalPath(url)

/** The web's copy of it, /img/{width}/published/{id}/{picture}. */
internal fun copyUrl(path: String, width: Int): String = "$PUBLIC_ORIGIN/img/$width/$path"
