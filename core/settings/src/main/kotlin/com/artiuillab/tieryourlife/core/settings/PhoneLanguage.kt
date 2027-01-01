package com.artiuillab.tieryourlife.core.settings

import android.content.Context
import androidx.core.app.LocaleManagerCompat

/**
 * The first of the phone's languages, or null where the person chose the app's: [chosen] in Settings, or in Android's
 * own. Asked of the system, as the app's configuration puts a language the app is written in before it.
 */
fun firstPhoneLanguage(context: Context, chosen: String?): String? {
    if (chosen != null || !LocaleManagerCompat.getApplicationLocales(context).isEmpty) return null
    return LocaleManagerCompat.getSystemLocales(context)[0]?.toLanguageTag()
}
