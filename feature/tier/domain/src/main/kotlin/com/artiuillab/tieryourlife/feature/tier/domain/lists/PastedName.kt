package com.artiuillab.tieryourlife.feature.tier.domain.lists

import com.artiuillab.tieryourlife.feature.tier.domain.repository.isPageAddress

/** A line of a pasted list: a card's name, and the picture's and its page's addresses when the line gives them. */
data class PastedName(val title: String, val picture: String? = null, val page: String? = null)

/** What people paste comes out of numbered and bulleted lists as often as not. */
private val Marker = Regex("""^\s*(?:[-*•–—]|\d+[.)])\s+""")
private val Year = Regex("""^(.*\S)\s*\((\d{4})\)$""")

/** Wikidata's number of a subject, the way its own pages write it. */
private val Number = Regex("""^(.*\S)\s*\((Q\d+)\)$""")

/** One or two addresses at a line's end: the picture's, then its page's. */
private val Links = Regex("""(?:^|\s)(https?://\S+)(?:\s+(https?://\S+))?\s*$""", RegexOption.IGNORE_CASE)

/**
 * The names in a pasted text, one to a line, each once, in the order they came: the site's rules.
 * A year or Wikidata's number in brackets is taken off the name and still tells two of one name apart.
 */
fun pastedNames(text: String): List<PastedName> =
    text.lineSequence().mapNotNull(::lineOf).distinctBy { it.first }.map { it.second }.toList()

private fun lineOf(line: String): Pair<String, PastedName>? {
    val said = line.replaceFirst(Marker, "").trim()
    val links = Links.find(said)
    val name = if (links == null) said else said.substring(0, links.range.first).trim()
    val picture = links?.groupValues?.get(1)
    if (name.isEmpty() && picture == null) return null
    val bracketed = Number.find(name) ?: Year.find(name)
    val title = bracketed?.groupValues?.get(1)?.trim() ?: name
    val page = links?.groupValues?.get(2)?.takeIf(::isPageAddress)
    val apart = bracketed?.groupValues?.get(2).orEmpty()
    return "${title.lowercase()}|$apart|${picture.orEmpty()}" to PastedName(title, picture, page)
}
