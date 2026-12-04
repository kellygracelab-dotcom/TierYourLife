package com.artiuillab.tieryourlife.core.theme.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.util.Locale

/** A whole number as [this] language writes it, its digits and grouping: the app's language, which may not be the device's. */
fun Locale.wholeNumber(value: Int): String = NumberFormat.getIntegerInstance(this).format(value)

/** In the language the app's own text is in. */
fun Resources.wholeNumber(value: Int): String = configuration.locales[0].wholeNumber(value)

@Composable
@ReadOnlyComposable
fun wholeNumber(value: Int): String = LocalConfiguration.current.locales[0].wholeNumber(value)

/** "12/80" under a field, in the same digits as the words around it. */
@Composable
@ReadOnlyComposable
fun lengthOf(used: Int, limit: Int): String = "${wholeNumber(used)}/${wholeNumber(limit)}"
