package com.artiuillab.tieryourlife.feature.tier.data.words

import android.content.Context
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The language the app is drawn in, asked for where there is no screen: the one chosen here, else the phone's. */
class ReaderLanguage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: AppPreferences,
) {
    fun tag(): String = preferences.languageTag() ?: context.resources.configuration.locales[0].toLanguageTag()
}
