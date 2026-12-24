package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.tier.domain.model.SearchNotice
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchTestTags
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.MoreHeld
import kotlinx.coroutines.delay

@Composable
internal fun CaptionLine(listTitle: String) {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val fullText = stringResource(R.string.item_search_source_caption, listTitle)
    val listNameStart = fullText.indexOf(listTitle).takeIf { listTitle.isNotEmpty() && it >= 0 }
    val annotated = buildAnnotatedString {
        append(fullText)
        listNameStart?.let { start ->
            addStyle(SpanStyle(color = primary), start, start + listTitle.length)
        }
    }
    Text(
        text = annotated,
        color = onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 0.dp).padding(bottom = 8.dp),
    )
}

/** Why the results are fewer than they could be: one quiet line above them, never an error. */
@Composable
internal fun NoticeLine(notice: SearchNotice?) {
    val text = when (notice) {
        SearchNotice.WebDailyLimit -> stringResource(R.string.item_search_notice_web_daily)
        SearchNotice.WebOff -> stringResource(R.string.item_search_notice_web_off)
        null -> return
    }
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(CatalogueSearchTestTags.ITEM_SEARCH_NOTICE),
    )
}

@Composable
internal fun CenteredMessage(
    text: String,
    body: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    actionTag: String = CatalogueSearchTestTags.ITEM_SEARCH_TRY_AGAIN,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp)
            // Codex BU15: what replaces the results is read out when it comes, as one message.
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        body?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable(role = Role.Button, onClick = onAction)
                    .testTag(actionTag)
                    .padding(8.dp),
            )
        }
    }
}

/** Nothing among the catalogues asked so far, and a button to ask the rest and the web: only its tap does. */
@Composable
internal fun NotHereYet(query: String, onSearchEverywhere: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.item_search_empty_here, query),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.item_search_empty_more),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        // The button brings 4 dp above itself of its 48 dp target.
        FilledTonalButton(
            onClick = onSearchEverywhere,
            modifier = Modifier
                .padding(top = 12.dp)
                .testTag(CatalogueSearchTestTags.ITEM_SEARCH_EVERYWHERE),
        ) { Text(stringResource(R.string.item_search_everywhere)) }
    }
}

/** Under the results: why more did not come, and Try again once it may be asked (Codex BU06, BU11). */
@Composable
internal fun MoreHeldLine(held: MoreHeld, onRetry: () -> Unit) {
    val until = (held as? MoreHeld.Limited)?.untilMillis
    var ready by remember(until) { mutableStateOf(until == null || System.currentTimeMillis() >= until) }
    if (until != null && !ready) {
        LaunchedEffect(until) {
            delay((until - System.currentTimeMillis()).coerceAtLeast(0))
            ready = true
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .testTag(CatalogueSearchTestTags.ITEM_SEARCH_MORE_HELD)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (until == null) stringResource(R.string.item_search_more_failed) else limitText(until),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRetry, enabled = ready, modifier = Modifier.testTag(CatalogueSearchTestTags.ITEM_SEARCH_RETRY_MORE)) {
            Text(stringResource(R.string.item_search_try_again))
        }
    }
}
