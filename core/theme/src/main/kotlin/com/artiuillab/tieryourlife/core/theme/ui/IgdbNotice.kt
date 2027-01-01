package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.R
import timber.log.Timber

const val IGDB_NOTICE_TAG = "igdb_notice"

/** The words IGDB's partner agreement asks for, in Settings beside TMDB's; kept in English as written there. */
@Composable
fun IgdbNotice(modifier: Modifier = Modifier) {
    val link = LinkAnnotation.Url(IGDB_URL, TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary)))
    Text(
        text = igdbWords { withLink(link) { append(it) } },
        modifier = modifier.testTag(IGDB_NOTICE_TAG),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Center,
    )
}

/**
 * The same words wherever IGDB's games are seen (Designer, 01.01.2027): quiet, 48dp high, the whole of it a link.
 * The place pads it at its sides and nowhere else.
 */
@Composable
fun IgdbLine(modifier: Modifier = Modifier, centred: Boolean = false) {
    val links = LocalUriHandler.current
    val name = SpanStyle(color = MaterialTheme.colorScheme.primary)
    Box(modifier.fillMaxWidth(), contentAlignment = if (centred) Alignment.Center else Alignment.CenterStart) {
        Text(
            text = igdbWords { withStyle(name) { append(it) } },
            modifier = Modifier
                .clickable { runCatching { links.openUri(IGDB_URL) }.onFailure { Timber.w(it, "No browser to open IGDB") } }
                .heightIn(min = 48.dp)
                .wrapContentHeight()
                .testTag(IGDB_NOTICE_TAG),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
private fun igdbWords(named: AnnotatedString.Builder.(String) -> Unit): AnnotatedString {
    val words = stringResource(R.string.igdb_attribution)
    return buildAnnotatedString {
        append(words.substringBefore(IGDB_NAME))
        if (IGDB_NAME in words) named(IGDB_NAME)
        append(words.substringAfter(IGDB_NAME, missingDelimiterValue = ""))
    }
}

private const val IGDB_NAME = "IGDB.com"
private const val IGDB_URL = "https://www.igdb.com"
