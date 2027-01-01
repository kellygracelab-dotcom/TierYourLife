package com.artiuillab.tieryourlife.feature.tier.data.words

import android.content.Context
import android.os.LocaleList
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.firstPhoneLanguage
import com.artiuillab.tieryourlife.feature.community.domain.model.unspokenLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The language the app is drawn in, asked for where there is no screen: the one chosen here, else the phone's. */
class ReaderLanguage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: AppPreferences,
) {
    @Volatile private var asked: Pair<LocaleList, String?>? = null

    fun tag(): String = preferences.languageTag() ?: context.resources.configuration.locales[0].toLanguageTag()

    /** The phone's own language when the app is not written in it; the system is asked again once its languages change. */
    fun unspoken(): String? {
        if (preferences.languageTag() != null) return null
        val locales = context.resources.configuration.locales
        asked?.takeIf { it.first == locales }?.let { return it.second }
        return unspokenLanguage(firstPhoneLanguage(context, chosen = null)).also { asked = locales to it }
    }
}
