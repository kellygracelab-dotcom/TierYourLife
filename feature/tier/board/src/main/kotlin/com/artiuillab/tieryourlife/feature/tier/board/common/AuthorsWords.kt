package com.artiuillab.tieryourlife.feature.tier.board.common

import android.text.TextUtils
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.artiuillab.tieryourlife.core.settings.firstPhoneLanguage
import com.artiuillab.tieryourlife.core.theme.ui.LocalWordsRightToLeft
import com.artiuillab.tieryourlife.feature.community.domain.model.unspokenLanguage
import com.artiuillab.tieryourlife.feature.community.domain.model.wordsTag
import java.util.Locale

/** The reader's own language when the app is not written in it and they chose no other. */
val LocalUnspokenLanguage = staticCompositionLocalOf<String?> { null }

/** Once, at the top of the app; [chosenTag] is the language chosen in Settings. */
@Composable
fun ProvideReadersLanguage(chosenTag: String?, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val unspoken = remember(context, configuration, chosenTag) { unspokenLanguage(firstPhoneLanguage(context, chosenTag)) }
    val rightToLeft = unspoken != null && TextUtils.getLayoutDirectionFromLocale(Locale.forLanguageTag(unspoken)) == View.LAYOUT_DIRECTION_RTL
    CompositionLocalProvider(LocalUnspokenLanguage provides unspoken, LocalWordsRightToLeft provides rightToLeft, content = content)
}

/** The tag a list written in [language] is read in: the app's, or none where its author and its reader share a language. */
@Composable
@ReadOnlyComposable
fun currentWordsTag(language: String?): String = wordsTag(language, currentLanguageTag(), LocalUnspokenLanguage.current)
