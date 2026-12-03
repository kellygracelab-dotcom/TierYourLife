package com.artiuillab.tieryourlife.feature.settings.presentation.components

import android.content.Context
import androidx.core.app.LocaleManagerCompat
import com.artiuillab.tieryourlife.feature.settings.presentation.R

internal data class LanguageOption(
    val persistTag: String,
    val matchTag: String,
    val nativeName: String,
    val englishNameRes: Int,
)

/** Each language the app is written in; English is chosen as English, apart from following the device. */
internal val LanguageOptions = listOf(
    LanguageOption(persistTag = "en", matchTag = "en", nativeName = "English", englishNameRes = R.string.language_name_en),
    LanguageOption(persistTag = "uk", matchTag = "uk", nativeName = "Українська", englishNameRes = R.string.language_name_uk),
    LanguageOption(persistTag = "ru", matchTag = "ru", nativeName = "Русский", englishNameRes = R.string.language_name_ru),
    LanguageOption(persistTag = "es", matchTag = "es", nativeName = "Español", englishNameRes = R.string.language_name_es),
    LanguageOption(
        persistTag = "pt-BR",
        matchTag = "pt-BR",
        nativeName = "Português (Brasil)",
        englishNameRes = R.string.language_name_pt_br,
    ),
    LanguageOption(persistTag = "de", matchTag = "de", nativeName = "Deutsch", englishNameRes = R.string.language_name_de),
    LanguageOption(persistTag = "fr", matchTag = "fr", nativeName = "Français", englishNameRes = R.string.language_name_fr),
    LanguageOption(persistTag = "pl", matchTag = "pl", nativeName = "Polski", englishNameRes = R.string.language_name_pl),
    LanguageOption(persistTag = "tr", matchTag = "tr", nativeName = "Türkçe", englishNameRes = R.string.language_name_tr),
    LanguageOption(persistTag = "ja", matchTag = "ja", nativeName = "日本語", englishNameRes = R.string.language_name_ja),
    LanguageOption(persistTag = "ar", matchTag = "ar", nativeName = "العربية", englishNameRes = R.string.language_name_ar),
)

private val English = LanguageOptions.first()

/** What the app shows: the one chosen here, or else what the device's languages come to. */
internal fun currentLanguageOption(context: Context, storedTag: String?): LanguageOption =
    storedTag?.let(::chosenOption) ?: deviceLanguageOption(context)

/** A tag stored by an older app, English then meaning the device's language, reads as the language it names. */
internal fun chosenOption(storedTag: String): LanguageOption =
    LanguageOptions.firstOrNull { it.persistTag.equals(storedTag, ignoreCase = true) } ?: optionFor(listOf(storedTag))

internal fun deviceLanguageOption(context: Context): LanguageOption {
    val system = LocaleManagerCompat.getSystemLocales(context)
    return optionFor((0 until system.size()).mapNotNull { system[it]?.toLanguageTag() })
}

/**
 * As Android picks the app's text from the device's languages, in their order:
 * the first one written here, its own region first, else another region of it
 * (pt-PT reads the Brazilian text); English when none is, as for Italian alone.
 */
internal fun optionFor(deviceTags: List<String>): LanguageOption = deviceTags.firstNotNullOfOrNull { tag ->
    LanguageOptions.firstOrNull { tag.equals(it.matchTag, ignoreCase = true) }
        ?: LanguageOptions.firstOrNull { it.matchTag.substringBefore('-').equals(tag.substringBefore('-'), ignoreCase = true) }
} ?: English
