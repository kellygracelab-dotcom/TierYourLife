package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.EndSideSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureScope
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchScreenContent
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchUiState
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchViewModel
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.ScopeChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.LinkChoice
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.attributionWith

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddItemsSheet(
    listTitle: String,
    /** The board's section: its own catalogues are searched first. */
    category: String?,
    onDismiss: () -> Unit,
    /** The list's topic, when it has one: its names tell the server more than the section does. */
    topic: String? = null,
    onItemsConfirmed: (List<PoolItemDraft>) -> Unit,
    /** From the end edge, the board left in view: for a board laid out in columns. */
    side: Boolean = false,
    /** A picture from the device instead, when pictures from links are used up for the day. */
    onUploadInstead: () -> Unit = {},
    onSignIn: () -> Unit = {},
    searchViewModel: CatalogueSearchViewModel = hiltViewModel(),
) {
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val firstScope = PictureScope.forCategory(category)
    val scope by searchViewModel.scope.collectAsStateWithLifecycle()
    LaunchedEffect(category, topic) { searchViewModel.start(category, topic) }
    var query by rememberSaveable { mutableStateOf("") }
    val link by searchViewModel.link.collectAsStateWithLifecycle()
    val clipboard = rememberClipboardLinks()
    LifecycleResumeEffect(Unit) {
        clipboard.look()
        searchViewModel.retryLink()
        onPauseOrDispose {}
    }

    val chosen by searchViewModel.chosen.collectAsStateWithLifecycle()
    val selectedItems = chosen.items
    val usage = LocalUsage.current
    fun countChosen() = selectedItems.values.forEach { item ->
        usage.count(UsageFeature.pickedFrom(item.source))
        chosen.places[item.id]?.let { usage.count(UsageFeature.pickedAt(it)) }
    }
    val dismiss = {
        searchViewModel.closePicker()
        onDismiss()
    }
    val uploadInstead = {
        searchViewModel.closePicker()
        onUploadInstead()
    }
    val confirm = { drafts: List<PoolItemDraft> ->
        searchViewModel.closePicker()
        onItemsConfirmed(drafts)
    }

    val content: @Composable ColumnScope.() -> Unit = {
        CatalogueSearchScreenContent(
            state = searchState,
            query = query,
            onQueryChange = {
                query = it
                searchViewModel.onQueryChange(it)
            },
            onSearchClick = { searchViewModel.search(query) },
            onClose = dismiss,
            listTitle = listTitle,
            selectedIds = selectedItems.keys,
            onToggleSelection = { item ->
                val place = (searchState as? CatalogueSearchUiState.Success)?.items?.indexOfFirst { it.id == item.id } ?: -1
                searchViewModel.toggle(item, place)
            },
            onConfirmSelection = {
                countChosen()
                confirm(selectedItems.values.map { it.draft() })
            },
            onLoadMore = searchViewModel::loadMore,
            onRetryMore = searchViewModel::retryMore,
            scopes = ScopeChoice(first = firstScope, selected = scope ?: firstScope, onSelect = searchViewModel::setScope),
            onSearchEverywhere = searchViewModel::searchEverywhere,
            links = LinkChoice(
                state = link,
                pasteOffered = clipboard.offered,
                onPaste = {
                    clipboard.paste()?.let {
                        query = it
                        searchViewModel.search(it)
                    }
                },
                onAdd = { title, found, page ->
                    countChosen()
                    usage.count(UsageFeature.PictureLink)
                    confirm(
                        selectedItems.values.map { it.draft() } +
                            PoolItemDraft(title = title, imageUrl = found.imageUrl, credit = found.credit, attribution = found.attributionWith(page)),
                    )
                },
                onAddWithoutPicture = { title ->
                    countChosen()
                    confirm(selectedItems.values.map { it.draft() } + PoolItemDraft(title = title, imageUrl = null))
                },
                onUpload = uploadInstead,
                onSignIn = onSignIn,
                onRetry = searchViewModel::retryLink,
            ),
            onOwnPhoto = uploadInstead,
            onAddName = { name -> confirm(listOf(PoolItemDraft(title = name, imageUrl = null))) },
        )
    }
    if (side) {
        EndSideSheet(onDismiss = dismiss, content = content)
    } else {
        AdaptiveSheet(
            onDismiss = dismiss,
            width = SheetWidth.Working,
            maxHeight = 640.dp,
            content = content,
        )
    }
}

private fun CatalogueItem.draft() = PoolItemDraft(title = title, imageUrl = imageUrl, keepCopy = fromWeb, credit = credit, attribution = attribution)
