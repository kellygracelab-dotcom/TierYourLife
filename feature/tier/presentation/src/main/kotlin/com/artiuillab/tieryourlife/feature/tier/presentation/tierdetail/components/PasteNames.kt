package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.feature.tier.domain.lists.pastedNames
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchTestTags
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.PastedCards

/** Many names at once, one card to a line, in the Add window's own place; back leads to the ways in. */
@Composable
internal fun PasteNames(initial: String, cards: PastedCards, onBack: () -> Unit, onAdd: (List<PoolItemDraft>) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val names = remember(text) { pastedNames(text) }
    val working by cards.working.collectAsStateWithLifecycle()
    val field = remember { FocusRequester() }
    val back = {
        cards.stop()
        onBack()
    }
    LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
    BackHandler(onBack = back)
    PasteNamesContent(text, { text = it }, names.size, working, field, back) { cards.make(names, onAdd) }
}

@Composable
internal fun PasteNamesContent(
    text: String,
    onText: (String) -> Unit,
    count: Int,
    working: Boolean,
    field: FocusRequester,
    onBack: () -> Unit,
    onAdd: () -> Unit,
) {
    val backWords = stringResource(R.string.item_search_close_content_description)
    Column(
        Modifier
            .fillMaxHeight()
            .imePadding()
            .testTag(CatalogueSearchTestTags.PASTE_NAMES),
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = backWords }) { BackIcon() }
            Text(
                text = stringResource(R.string.item_search_paste_names),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        OutlinedTextField(
            value = text,
            onValueChange = onText,
            enabled = !working,
            supportingText = { Text(stringResource(R.string.item_search_paste_names_sub)) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .focusRequester(field)
                .testTag(CatalogueSearchTestTags.PASTE_NAMES_FIELD),
        )
        Button(
            onClick = onAdd,
            enabled = count > 0 && !working,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .testTag(CatalogueSearchTestTags.PASTE_NAMES_ADD),
        ) {
            Text(if (count == 0) stringResource(R.string.item_search_add_disabled) else pluralStringResource(R.plurals.item_search_add_button, count, count))
        }
    }
}
