package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * What staff translate lists into, as the server keys them. A house list is
 * written in English and never has `en`; a person's list may (Proxy #266).
 */
val TRANSLATED_LOCALES: Set<String> = setOf("en", "ru", "uk", "de", "es", "fr", "ja", "pl", "pt-BR", "tr", "ar")

private const val BRAZIL = "br"

/**
 * The locale a list is read in by an app drawn in [languageTag], or null for
 * its texts as written. Brazilian Portuguese is the only Portuguese
 * translated, so any other reads the source.
 */
fun translationLocale(languageTag: String): String? {
    val subtags = languageTag.trim().replace('_', '-').split('-').takeWhile { it.length > 1 }
    val language = subtags.firstOrNull()?.lowercase() ?: return null
    if (language == "pt") return "pt-BR".takeIf { subtags.drop(1).any { it.equals(BRAZIL, ignoreCase = true) } }
    return language.takeIf { it in TRANSLATED_LOCALES }
}

private val BASE_LANGUAGE = Regex("^([a-z]{2,3})(?:[-_]|$)")

/** "fa" of "fa-IR"; null for what is no such tag. */
private fun baseLanguage(tag: String?): String? = tag?.let { BASE_LANGUAGE.find(it.trim().lowercase())?.groupValues?.get(1) }

/** The base of the phone's first language, [phoneTag], when the app is not written in it. */
fun unspokenLanguage(phoneTag: String?): String? =
    baseLanguage(phoneTag)?.takeIf { base -> TRANSLATED_LOCALES.none { it.substringBefore('-') == base } }

/** For a list read in no translation, each text as its author wrote it. */
private const val AUTHORS_WORDS = ""

/**
 * The tag a list written in [language] is read in by an app drawn in [languageTag]: its author's words when that is the
 * reader's own language, [unspoken] by the app. A Persian reader was shown a Persian list in English (Danylo,
 * 01.01.2027). The same rule as the website's wordsLocale.
 */
fun wordsTag(language: String?, languageTag: String, unspoken: String?): String =
    if (unspoken != null && baseLanguage(language) == unspoken) AUTHORS_WORDS else languageTag

/**
 * A list's texts in the readers' languages: per locale, each text as written
 * mapped to how it reads there. Empty on a list staff have not translated.
 */
data class ListTranslations(val byLocale: Map<String, Map<String, String>> = emptyMap()) {

    /** Each text a reader in [languageTag] reads differently, keyed by how it is written. */
    fun wordsIn(languageTag: String): Map<String, String> = translationLocale(languageTag)?.let(byLocale::get).orEmpty()

    /** `translations[locale]?.[text] ?? text`. */
    fun t(languageTag: String, text: String): String = wordsIn(languageTag).textOf(text)
}

fun Map<String, String>.textOf(text: String): String = this[text]?.takeIf { it.isNotBlank() } ?: text

/** `names[locale] ?? title`. */
fun PublishedListSummary.titleIn(languageTag: String): String =
    translationLocale(languageTag)?.let(names::get)?.takeIf { it.isNotBlank() } ?: title

/** Its title, tiers and cards as [words] say them; the pool keeps its own name, which is the app's. */
fun TierList.readIn(words: Map<String, String>): TierList {
    if (words.isEmpty()) return this
    return copy(
        title = words.textOf(title),
        tiers = tiers.map { tier ->
            tier.copy(
                label = if (tier.isPool) tier.label else words.textOf(tier.label),
                caption = tier.caption?.let(words::textOf),
                items = tier.items.map { it.copy(title = words.textOf(it.title)) },
            )
        },
    )
}
