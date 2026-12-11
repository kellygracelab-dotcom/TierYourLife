package com.artiuillab.tieryourlife.feature.push.data

import java.util.Locale

private val SPOKEN = setOf("en", "uk", "ru", "es", "de", "fr", "pl", "tr", "ja", "ar")

/**
 * The language the server sends news in: the one chosen in Settings, or the
 * phone's own when it is one of the app's eleven, English otherwise.
 */
internal fun pushLanguage(chosen: String?, phone: Locale): String = chosen ?: when (phone.language) {
    in SPOKEN -> phone.language
    "pt" -> "pt-BR"
    else -> "en"
}
