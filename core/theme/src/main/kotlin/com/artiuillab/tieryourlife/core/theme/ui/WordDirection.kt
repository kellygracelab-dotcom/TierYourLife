package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection

/** The reader's own language is written from right to left, and the app is drawn in another. */
val LocalWordsRightToLeft = staticCompositionLocalOf { false }

/**
 * For a list's own words, [text]: from right to left where the reader's language is and [text] has its letters, a name
 * that begins in Latin ones too. A name in Latin alone stays as it is, or "Dune (2021)" would open with its bracket.
 */
@Composable
@ReadOnlyComposable
fun TextStyle.saying(text: String): TextStyle =
    if (LocalWordsRightToLeft.current && text.hasRightToLeftLetters()) copy(textDirection = TextDirection.Rtl) else this

/** For a person's own sentences, which others may read in an app of any language: each line goes the way its words do. */
fun TextStyle.asWritten(): TextStyle = copy(textDirection = TextDirection.Content)

internal fun String.hasRightToLeftLetters(): Boolean = any {
    val direction = Character.getDirectionality(it)
    direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
}
