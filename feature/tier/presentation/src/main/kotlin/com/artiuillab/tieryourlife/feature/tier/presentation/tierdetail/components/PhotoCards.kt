package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artiuillab.tieryourlife.core.settings.takeWhole
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.feature.tier.board.components.recordCardPreview
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.CARD_TITLE_MAX_LENGTH
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

internal object PhotoCardsTestTags {
    const val SHEET = "photo_cards"
    const val MORE = "photo_cards_more"
    const val ADD = "photo_cards_add"
    fun name(index: Int) = "photo_cards_name_$index"
    fun remove(index: Int) = "photo_cards_remove_$index"
}

private val PhotoMinWidth = 88.dp
private val BUTTON_GAP = 12.dp
private const val PHOTO_ASPECT = 3f / 4f

/** Every photo about to be a card, each with a cross to leave it out and a line for a name, which may stay empty. */
@Composable
internal fun PhotoCards(
    photos: List<String>,
    names: Map<String, String>,
    onName: (photo: String, name: String) -> Unit,
    onRemove: (photo: String) -> Unit,
    onMore: () -> Unit,
    onAdd: () -> Unit,
) {
    val add = pluralStringResource(R.plurals.item_search_add_button, photos.size, photos.size)
    Column(
        Modifier
            .fillMaxHeight()
            .imePadding()
            .testTag(PhotoCardsTestTags.SHEET),
    ) {
        Text(add, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        Text(
            text = stringResource(R.string.photos_names_optional),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(PhotoMinWidth),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(photos, key = { _, photo -> photo }) { index, photo ->
                Column {
                    Photo(photo, number = index + 1, onRemove = { onRemove(photo) }, tag = PhotoCardsTestTags.remove(index))
                    NameLine(names[photo].orEmpty(), { onName(photo, it.takeWhole(CARD_TITLE_MAX_LENGTH)) }, last = index == photos.lastIndex, tag = PhotoCardsTestTags.name(index))
                }
            }
        }
        MoreAndAdd(
            more = { OutlinedButton(onClick = onMore, modifier = Modifier.testTag(PhotoCardsTestTags.MORE)) { Text(stringResource(R.string.photos_add_more)) } },
            add = { Button(onClick = onAdd, modifier = Modifier.testTag(PhotoCardsTestTags.ADD)) { Text(add) } },
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** In one line, [add] over what [more] leaves; where the words need more room, [add] above [more], each as wide as the window. */
@Composable
private fun MoreAndAdd(more: @Composable () -> Unit, add: @Composable () -> Unit, modifier: Modifier = Modifier) = Layout(
    contents = listOf(more, add),
    modifier = modifier,
) { (mores, adds), constraints ->
    val width = constraints.maxWidth
    val gap = BUTTON_GAP.roundToPx()
    val moreWidth = mores.first().maxIntrinsicWidth(Constraints.Infinity)
    val inOneLine = moreWidth + gap + adds.first().maxIntrinsicWidth(Constraints.Infinity) <= width
    val placedMore = mores.first().measure(Constraints(minWidth = if (inOneLine) moreWidth else width, maxWidth = if (inOneLine) moreWidth else width))
    val addWidth = if (inOneLine) width - moreWidth - gap else width
    val placedAdd = adds.first().measure(Constraints(minWidth = addWidth, maxWidth = addWidth))
    val height = if (inOneLine) maxOf(placedMore.height, placedAdd.height) else placedMore.height + placedAdd.height
    layout(width, height) {
        placedAdd.placeRelative(if (inOneLine) moreWidth + gap else 0, 0)
        placedMore.placeRelative(0, if (inOneLine) 0 else placedAdd.height)
    }
}

@Composable
private fun Photo(photo: String, number: Int, onRemove: () -> Unit, tag: String) {
    val removeWords = stringResource(BoardR.string.manual_dialog_remove_photo) + " $number"
    Box(Modifier.fillMaxWidth().aspectRatio(PHOTO_ASPECT)) {
        AsyncImage(
            model = photo,
            onSuccess = { recordCardPreview(photo, it.result) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = removeWords }
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                ClearIcon(16.dp, Color.White)
            }
        }
    }
}

@Composable
private fun NameLine(name: String, onName: (String) -> Unit, last: Boolean, tag: String) {
    val label = stringResource(R.string.item_search_link_name)
    BasicTextField(
        value = name,
        onValueChange = onName,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = if (last) ImeAction.Done else ImeAction.Next),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label }
            .testTag(tag),
    ) { field ->
        Column {
            Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 2.dp), contentAlignment = Alignment.CenterStart) {
                if (name.isEmpty()) Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}
