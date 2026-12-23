package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureScope
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.AddBar
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.AddYourOwn
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.CaptionLine
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.CenteredMessage
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.HeldMessage
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LinkChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LinkDraft
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.NoticeLine
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.PasteLinkChip
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.ResultsGrid
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.ScopeChips
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.ScopeLine
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.SearchField
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.SearchedAsLine
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.SourcesLine

internal val FieldFillLight = Color(0xFFEFEDF4)
internal val FieldFillDark = Color(0xFF2A2A31)
internal val SelectedRowTintLight = Color(0xFFEDEBFA)
internal val SelectedRowTintDark = Color(0xFF2E2F45)

/** What the chips under the field say and do; null where a search has no scopes to offer. */
class ScopeChoice(
    val first: PictureScope,
    val selected: PictureScope,
    val onSelect: (PictureScope) -> Unit,
)

@Composable
fun CatalogueSearchScreenContent(
    state: CatalogueSearchUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchClick: () -> Unit,
    onClose: () -> Unit = {},
    listTitle: String = "",
    selectedIds: Set<String> = emptySet(),
    onToggleSelection: (CatalogueItem) -> Unit = {},
    onConfirmSelection: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetryMore: () -> Unit = {},
    scopes: ScopeChoice? = null,
    onSearchEverywhere: () -> Unit = {},
    links: LinkChoice? = null,
    /** A card from a photo of one's own; null where the screen has no way to take one. */
    onOwnPhoto: (() -> Unit)? = null,
    /** A card of the typed name alone, when nothing in the results is picked; null leaves Add waiting for a pick. */
    onAddName: ((String) -> Unit)? = null,
    /** Many names at once; null where the screen makes one card. */
    onPasteNames: (() -> Unit)? = null,
    /** The names of the cards that went in while the window stayed open. */
    added: List<String> = emptyList(),
) {
    val isDark = TierYourLifeMedia.current.isDark
    val fieldFill = if (isDark) FieldFillDark else FieldFillLight
    val field = remember { FocusRequester() }
    val ownWays = showsOwnWays(state, query, links)
    val focusField = { runCatching { field.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .imePadding(),
    ) {
        CenteredContent(ContentWidth.Reading) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                onSearchClick = onSearchClick,
                onClose = onClose,
                fill = fieldFill,
                focusRequester = field,
            )

            if (state is CatalogueSearchUiState.Loading) {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }

            CaptionLine(listTitle = listTitle)
        }
        if (links != null && offersPasteChip(links, ownWays)) PasteLinkChip(links.onPaste)
        scopes?.let { ScopeChips(first = it.first, selected = it.selected, onSelect = it.onSelect) }

        Box(modifier = Modifier.weight(1f)) {
            val link = links?.state
            if (link != null) {
                LinkDraft(link, links)
                return@Box
            }
            when (state) {
                is CatalogueSearchUiState.Initial -> BeforeAnyResults(ownWays, fieldFill, links, onOwnPhoto, onPasteNames) { focusField() }

                is CatalogueSearchUiState.Loading -> {
                }

                is CatalogueSearchUiState.Empty -> Column {
                    NoticeLine(state.notice)
                    Spacer(Modifier.height(24.dp))
                    // An empty scope is not a dead end: one tap asks everything, the web included.
                    if (scopes != null && !state.searchedEverywhere) {
                        CenteredMessage(
                            text = stringResource(R.string.item_search_empty_title, state.query),
                            body = stringResource(R.string.item_search_empty_everywhere_body),
                            actionLabel = stringResource(R.string.item_search_everywhere),
                            onAction = onSearchEverywhere,
                            actionTag = CatalogueSearchTestTags.ITEM_SEARCH_EVERYWHERE,
                        )
                    } else {
                        CenteredMessage(text = stringResource(R.string.item_search_empty_title, state.query))
                    }
                }

                is CatalogueSearchUiState.Success -> Column {
                    NoticeLine(state.notice)
                    SearchedAsLine(state.searchedAs)
                    scopes?.selected?.takeIf { it != PictureScope.All }?.let { scope ->
                        ScopeLine(scope, count = state.items.size, more = state.canLoadMore, onSearchEverywhere = onSearchEverywhere)
                    }
                    SourcesLine(state.items)
                    ResultsGrid(
                        items = state.items,
                        selectedIds = selectedIds,
                        onToggle = onToggleSelection,
                        loadingMore = state.loadingMore,
                        onNearEnd = onLoadMore,
                        moreHeld = state.moreHeld,
                        onRetryMore = onRetryMore,
                    )
                }

                is CatalogueSearchUiState.Held -> HeldMessage(state, onRetry = onSearchClick)

                CatalogueSearchUiState.Error -> {
                    CenteredMessage(
                        text = stringResource(R.string.item_search_error_title),
                        body = stringResource(R.string.item_search_error_body),
                        actionLabel = stringResource(R.string.item_search_try_again),
                        onAction = onSearchClick,
                    )
                }
            }
        }

        // The link's card has its own button, and it brings whatever was picked along.
        if (links?.state == null) {
            AddBar(
                name = query.trim().takeIf { it.isNotEmpty() && onAddName != null },
                selected = selectedIds.size,
                added = added,
                fill = fieldFill,
                onAddSelected = onConfirmSelection,
                onAddName = { onAddName?.invoke(it) },
                onDone = onClose,
            )
        }
    }
}

/** Nothing typed yet: the other ways in stand where the results will be. */
private fun showsOwnWays(state: CatalogueSearchUiState, query: String, links: LinkChoice?): Boolean =
    state is CatalogueSearchUiState.Initial && query.isBlank() && links?.state == null

/** The chip under the field, unless the own ways already offer the clipboard's link. */
private fun offersPasteChip(links: LinkChoice, ownWays: Boolean): Boolean = links.pasteOffered && links.state == null && !ownWays

@Composable
private fun BeforeAnyResults(
    ownWays: Boolean,
    fill: Color,
    links: LinkChoice?,
    onOwnPhoto: (() -> Unit)?,
    onPasteNames: (() -> Unit)?,
    focusField: () -> Unit,
) {
    if (!ownWays) {
        CenteredMessage(text = stringResource(R.string.item_search_min_query))
        return
    }
    AddYourOwn(
        fill = fill,
        // With an address on the clipboard it goes straight in; without one, the field waits for it.
        onPasteLink = { if (links?.pasteOffered == true) links.onPaste() else focusField() },
        onOwnPhoto = onOwnPhoto,
        onJustAName = focusField,
        onPasteNames = onPasteNames,
    )
}

private val previewItems = listOf(
    CatalogueItem(id = "tmdb:1", title = "The Godfather", subtitle = "1972", imageUrl = null),
    CatalogueItem(id = "tmdb:2", title = "Inception", subtitle = "2010", imageUrl = null),
)

@Preview(name = "Initial", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun CatalogueSearchScreenInitialPreview() {
    TierYourLifeTheme {
        CatalogueSearchScreenContent(
            state = CatalogueSearchUiState.Initial,
            query = "",
            onQueryChange = {},
            onSearchClick = {},
            listTitle = "Sci-fi films",
        )
    }
}

@Preview(name = "Loading", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun CatalogueSearchScreenLoadingPreview() {
    TierYourLifeTheme {
        CatalogueSearchScreenContent(
            state = CatalogueSearchUiState.Loading,
            query = "Interstellar",
            onQueryChange = {},
            onSearchClick = {},
            listTitle = "Sci-fi films",
        )
    }
}

@Preview(name = "Success", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun CatalogueSearchScreenSuccessPreview() {
    TierYourLifeTheme {
        CatalogueSearchScreenContent(
            state = CatalogueSearchUiState.Success(items = previewItems),
            query = "Godfather",
            onQueryChange = {},
            onSearchClick = {},
            listTitle = "Sci-fi films",
            selectedIds = setOf("tmdb:1"),
        )
    }
}

@Preview(name = "Empty", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun CatalogueSearchScreenEmptyPreview() {
    TierYourLifeTheme {
        CatalogueSearchScreenContent(
            state = CatalogueSearchUiState.Empty(query = "zzxxccvv"),
            query = "zzxxccvv",
            onQueryChange = {},
            onSearchClick = {},
            listTitle = "Sci-fi films",
        )
    }
}

@Preview(name = "Error", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun CatalogueSearchScreenErrorPreview() {
    TierYourLifeTheme {
        CatalogueSearchScreenContent(
            state = CatalogueSearchUiState.Error,
            query = "Interstellar",
            onQueryChange = {},
            onSearchClick = {},
            listTitle = "Sci-fi films",
        )
    }
}
