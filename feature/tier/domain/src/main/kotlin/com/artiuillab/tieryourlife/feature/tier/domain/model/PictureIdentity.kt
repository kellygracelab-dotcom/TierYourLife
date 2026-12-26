package com.artiuillab.tieryourlife.feature.tier.domain.model

import java.net.URLDecoder
import java.security.MessageDigest

/**
 * What a picture is rather than where it is, as the server tells (Proxy,
 * «The same by meaning»): a catalogue address and every copy of it, named
 * `w-` and the first 32 hex of the address's SHA-256, are one picture; our
 * own pictures are their file without an attempt's `_p_{uuid}`. A card that
 * keeps the address its copy came from is known by that address. A poster at
 * another size is left to the server: the copy is named by the address as it
 * was sent, so a size of our own choosing would part a poster from its copy.
 */
object PictureIdentity {

    fun of(item: TierItem): String? = of(item.attribution?.originalUrl ?: item.imageUrl)

    fun of(url: String?): String? {
        val address = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val file = fileOf(address)
        val copy = COPY.matchEntire(file.substringBeforeLast('.'))
        return when {
            copy != null -> "w-" + copy.groupValues[1]
            !address.startsWith("http") || OURS.any { it in address } -> "own:" + ownName(file)
            else -> "w-" + sha256(address).take(HEX)
        }
    }

    private fun fileOf(address: String): String {
        val path = address.substringBefore('?').substringBefore('#')
        val decoded = runCatching { URLDecoder.decode(path, Charsets.UTF_8.name()) }.getOrDefault(path)
        return decoded.substringAfterLast('/')
    }

    private fun ownName(file: String): String = file.substringBeforeLast('.').replace(ATTEMPT, "")

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private const val HEX = 32
    private val COPY = Regex("w-([0-9a-f]{32})")
    private val ATTEMPT = Regex("_p_[0-9A-Za-z-]{8,}$")
    private val OURS = listOf(
        "firebasestorage.googleapis.com", "storage.googleapis.com",
        "tieryourlife.com/img/", "tieryourlife.web.app/img/", "tieryourlife-img.web.app/img/", "tieryourlife.firebaseapp.com/img/",
    )
}
