package com.artiuillab.tieryourlife.feature.tier.domain.model

import java.net.URLDecoder
import java.security.MessageDigest

/**
 * What a picture is rather than where it is, as the server tells (Proxy,
 * «The same by meaning»): a catalogue address and every copy of it, named
 * `w-` and the first 32 hex of the address's SHA-256, are one picture; a
 * TMDB or IGDB poster at another size is the same poster; our own pictures
 * are their file without an attempt's `_p_{uuid}`. A card that keeps the
 * address its copy came from is known by that address.
 */
object PictureIdentity {

    fun of(item: TierItem): String? = of(item.attribution?.originalUrl ?: item.imageUrl)

    fun of(url: String?): String? {
        val address = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val file = fileOf(address)
        COPY.matchEntire(file.substringBeforeLast('.'))?.let { return "w-" + it.groupValues[1] }
        if (!address.startsWith("http")) return "own:" + ownName(file)
        if (OURS.any { it in address }) return "own:" + ownName(file)
        return "w-" + sha256(sized(address)).take(HEX)
    }

    /** One size for every size of a catalogue poster. */
    private fun sized(address: String): String = address
        .replace(TMDB_SIZE, "/t/p/$TMDB_KEPT/")
        .replace(IGDB_SIZE, "/t_$IGDB_KEPT/")

    private fun fileOf(address: String): String {
        val path = address.substringBefore('?').substringBefore('#')
        val decoded = runCatching { URLDecoder.decode(path, Charsets.UTF_8.name()) }.getOrDefault(path)
        return decoded.substringAfterLast('/')
    }

    private fun ownName(file: String): String = file.substringBeforeLast('.').replace(ATTEMPT, "")

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private const val HEX = 32
    private const val TMDB_KEPT = "w780"
    private const val IGDB_KEPT = "1080p"
    private val COPY = Regex("w-([0-9a-f]{32})")
    private val ATTEMPT = Regex("_p_[0-9A-Za-z-]{8,}$")
    private val TMDB_SIZE = Regex("/t/p/[a-z0-9_]+/")
    private val IGDB_SIZE = Regex("/t_[a-z0-9_]+/")
    private val OURS = listOf("firebasestorage.googleapis.com", "storage.googleapis.com", "tieryourlife.web.app/img/", "tieryourlife.firebaseapp.com/img/")
}
