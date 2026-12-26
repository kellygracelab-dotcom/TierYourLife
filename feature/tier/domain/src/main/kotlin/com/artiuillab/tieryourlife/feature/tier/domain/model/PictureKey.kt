package com.artiuillab.tieryourlife.feature.tier.domain.model

import java.net.URLDecoder

private const val STORAGE = "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/"
private val SITE = Regex("""https://(?:(?:www\.)?tieryourlife\.com|tieryourlife(?:-img)?\.web\.app|tieryourlife\.firebaseapp\.com)/img/(?:original|w?\d{2,4})/""")
private val PUBLIC_PATH = Regex("(?:published|avatars|sections|topics)/[A-Za-z0-9_-]{1,128}/[A-Za-z0-9_-]+")

/**
 * What to tell a card's picture by. A public picture of ours has had several addresses, in the bucket and on each of
 * the site's hosts, and a saved copy keeps the one it was given: they are all its path, `published/{list}/{picture}`.
 * Any other address is itself.
 */
fun pictureKey(url: String?): String? {
    val address = url?.substringBefore('#')?.substringBefore('?') ?: return null
    val path = when {
        address.startsWith(STORAGE) -> runCatching { URLDecoder.decode(address.removePrefix(STORAGE), Charsets.UTF_8.name()) }.getOrNull()
        else -> SITE.matchAt(address, 0)?.let { address.substring(it.range.last + 1) }
    }
    return path?.takeIf(PUBLIC_PATH::matches) ?: url
}
