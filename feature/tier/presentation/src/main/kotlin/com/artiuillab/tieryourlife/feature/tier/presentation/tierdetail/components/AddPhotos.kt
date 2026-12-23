package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.EndSideSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft

/**
 * Cards from photos: the gallery opens straight away, then every photo picked stands in a grid, each with a name
 * to give it or not (UX review 23.12, item 9). Backing out of the gallery adds nothing (Codex AD21).
 */
@Composable
internal fun AddPhotos(side: Boolean, onDismiss: () -> Unit, onAdd: (List<PoolItemDraft>) -> Unit) {
    var photos by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var names by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
    var galleryOpened by rememberSaveable { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        photos = (photos + uris.map { it.toString() }).distinct()
        if (photos.isEmpty()) onDismiss()
    }
    val choose = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly, isOrderedSelection = true)) }
    // Opened once: a rotation while the gallery is up gets its answer, not a second gallery.
    LaunchedEffect(Unit) {
        if (!galleryOpened) {
            galleryOpened = true
            choose()
        }
    }
    if (photos.isEmpty()) return

    val content: @Composable () -> Unit = {
        PhotoCards(
            photos = photos,
            names = names,
            onName = { photo, name -> names = names + (photo to name) },
            onRemove = { photo ->
                photos = photos - photo
                if (photos.isEmpty()) onDismiss()
            },
            onMore = choose,
            onAdd = { onAdd(photos.map { PoolItemDraft(title = names[it].orEmpty().trim(), imageUrl = null, galleryUri = it) }) },
        )
    }
    if (side) {
        EndSideSheet(onDismiss = onDismiss) { content() }
    } else {
        AdaptiveSheet(onDismiss = onDismiss, width = SheetWidth.Working, maxHeight = 640.dp) { content() }
    }
}
