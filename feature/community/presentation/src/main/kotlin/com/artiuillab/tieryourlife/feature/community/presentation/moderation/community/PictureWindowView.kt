package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionPictureSize
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.propose.pixels
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.coverFrame

/** What the picture window asks of its model. */
data class PictureWindowCalls(
    val onTake: (source: String, link: String?) -> Unit,
    val onMove: (CoverFocus) -> Unit,
    val onUseOld: () -> Unit,
    val onFind: (String?) -> Unit,
    val onSearch: () -> Unit,
    val onSave: () -> Unit,
    val onClose: () -> Unit,
)

/** The picture window on the whole screen, as the website's is on a phone. */
@Composable
internal fun PictureWindowDialog(window: PictureWindow, calls: PictureWindowCalls) {
    Dialog(onDismissRequest = calls.onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                uri?.let { calls.onTake(it.toString(), null) }
            }
            PictureWindowContent(window, calls, onUpload = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
        }
    }
}

/**
 * The picture with the frame of its widest place and the point that stays in
 * view, moved by a tap or a drag; Upload, Find a picture and Use the old one
 * under it; every place it shows below.
 */
@Composable
internal fun PictureWindowContent(window: PictureWindow, calls: PictureWindowCalls, onUpload: () -> Unit) {
    val busy = window.saving || window.readying
    Column(Modifier.fillMaxSize().testTag(PicturesTags.WINDOW)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = calls.onClose, enabled = !window.saving) { ClearIcon(24.dp, MaterialTheme.colorScheme.onSurface) }
            Text(
                text = stringResource(R.string.admin_pictures_picture_of, window.target.name),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = calls.onSave,
                enabled = window.changed && !busy,
                modifier = Modifier.padding(end = 8.dp).testTag(PicturesTags.SAVE),
            ) {
                if (window.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.admin_pictures_save))
            }
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.admin_pictures_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FocusFrame(window, calls.onMove)
            WindowButtons(window, calls, onUpload, busy)
            window.finding?.let { FindBlock(it, calls) }
            window.trouble?.let { trouble ->
                Text(troubleText(trouble), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Places(window)
        }
    }
}

@Composable
private fun troubleText(trouble: PictureTrouble): String = when (trouble) {
    is PictureTrouble.TooSmall -> stringResource(
        R.string.admin_pictures_too_small,
        pixels(trouble.width),
        pixels(trouble.height),
        pixels(SectionPictureSize.MIN_WIDTH),
        pixels(SectionPictureSize.MIN_HEIGHT),
    )
    PictureTrouble.NotAPicture -> stringResource(R.string.admin_pictures_not_a_picture)
    PictureTrouble.NotSaved -> stringResource(R.string.admin_pictures_failed)
    PictureTrouble.SearchFailed -> stringResource(R.string.admin_pictures_search_failed)
}

@Composable
private fun WindowButtons(window: PictureWindow, calls: PictureWindowCalls, onUpload: () -> Unit, busy: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilledTonalButton(onClick = onUpload, enabled = !busy, modifier = Modifier.testTag(PicturesTags.UPLOAD)) {
            Text(stringResource(R.string.admin_pictures_upload))
        }
        OutlinedButton(
            onClick = { calls.onFind(if (window.finding == null) window.target.name else null) },
            enabled = !busy,
            modifier = Modifier.testTag(PicturesTags.FIND),
        ) {
            Text(stringResource(R.string.admin_pictures_find))
        }
        if (window.changed) {
            TextButton(onClick = calls.onUseOld, enabled = !busy, modifier = Modifier.testTag(PicturesTags.USE_OLD)) {
                Text(stringResource(R.string.admin_pictures_use_old))
            }
        }
        if (window.readying) CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterVertically), strokeWidth = 2.dp)
    }
}

@Composable
private fun FindBlock(finding: Finding, calls: PictureWindowCalls) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = finding.query,
                onValueChange = calls.onFind,
                label = { Text(stringResource(R.string.admin_pictures_find_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag(PicturesTags.FIND_FIELD),
            )
            FilledTonalButton(onClick = calls.onSearch, enabled = !finding.busy) { Text(stringResource(R.string.admin_pictures_find_go)) }
        }
        if (finding.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            finding.found.orEmpty().forEachIndexed { index, item ->
                AsyncImage(
                    model = item.thumbUrl ?: item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { item.imageUrl?.let { calls.onTake(it, item.attribution?.link) } }
                        .testTag(PicturesTags.found(index)),
                )
            }
        }
    }
}

/** The picture whole, the widest place's frame over it and the point; a tap or a drag moves the point. */
@Composable
private fun FocusFrame(window: PictureWindow, onMove: (CoverFocus) -> Unit) {
    val shown = window.shown
    if (shown == null) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(SectionPictureSize.ASPECT).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.admin_pictures_no_picture), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    var size by remember(shown) { mutableStateOf(window.fresh?.let { Size(it.width.toFloat(), it.height.toFloat()) }) }
    val focus = window.focus
    val zoom = focus?.zoom ?: CoverFocus.MIN_ZOOM
    val widest = window.target.places.widest()
    val picture = size
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(picture?.let { it.width / it.height } ?: SectionPictureSize.ASPECT)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(shown) {
                fun at(position: Offset) = onMove(
                    CoverFocus((position.x / this.size.width).coerceIn(0f, 1f), (position.y / this.size.height).coerceIn(0f, 1f), zoom),
                )
                awaitEachGesture {
                    val down = awaitFirstDown()
                    at(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        at(change.position)
                    }
                }
            }
            .testTag(PicturesTags.FRAME),
    ) {
        AsyncImage(
            model = shown,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            onSuccess = { state -> size = Size(state.result.image.width.toFloat(), state.result.image.height.toFloat()) },
            modifier = Modifier.fillMaxSize(),
        )
        if (picture != null) {
            Canvas(Modifier.fillMaxSize()) {
                val cut = coverFrame(picture.width, picture.height, widest, focus)
                val scale = this.size.width / picture.width
                drawRect(
                    color = Color.White,
                    topLeft = Offset((cut.left * scale).toFloat(), (cut.top * scale).toFloat()),
                    size = Size((cut.width * scale).toFloat(), (cut.height * scale).toFloat()),
                    style = Stroke(width = 2.dp.toPx()),
                )
                // Where the frame is: with no focus, the picture's own default, as every place draws it (QA A8).
                val placed = focus ?: CoverFocus.defaultFor(picture.width.toDouble(), picture.height.toDouble())
                val point = Offset(placed.x * this.size.width, placed.y * this.size.height)
                drawCircle(Color.Black.copy(alpha = 0.4f), radius = 9.dp.toPx(), center = point)
                drawCircle(Color.White, radius = 7.dp.toPx(), center = point, style = Stroke(width = 2.dp.toPx()))
            }
        }
    }
}

/** Every place the picture shows, each cut from it by the focus. */
@Composable
private fun Places(window: PictureWindow) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        window.target.places.forEach { place ->
            Column(Modifier.fillMaxWidth(place.share), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(place.label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().aspectRatio(place.aspect).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    window.shown?.let { FocusedImage(model = it, focus = window.focus, modifier = Modifier.fillMaxSize()) }
                    Text(
                        text = window.target.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                    )
                }
            }
        }
    }
}
