package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import kotlinx.coroutines.launch

/** A picture drawn here, on the whole screen, looked at as a card's own is in [PictureViewer]. */
@Composable
internal fun WholeScreenPicture(picture: Bitmap, description: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        OnDarkToTheEdges()
        WholeScreenPictureContent(picture, description, onClose)
    }
}

@Composable
private fun WholeScreenPictureContent(picture: Bitmap, description: String, onClose: () -> Unit) {
    val zoom = remember { PictureZoom() }
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    val farEnough = with(LocalDensity.current) { PULL_TO_CLOSE.toPx() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Backdrop, alpha = 1f - (pulled.value / size.height).coerceIn(0f, 1f)) }
            .testTag(TierDetailTestTags.PICTURE_VIEWER)
            .pointerInput(zoom) {
                detectPictureGestures(
                    zoom,
                    onPull = { by -> scope.launch { pulled.snapTo((pulled.value + by).coerceAtLeast(0f)) } },
                    onLetGo = { velocity ->
                        if (pulled.value > farEnough || (velocity > FLING && pulled.value > 0f)) onClose() else scope.launch { pulled.animateTo(0f) }
                    },
                )
            }
            .pointerInput(zoom) { detectTapGestures(onDoubleTap = zoom::toggle) },
    ) {
        // Held sideways the cross stands beside the picture, upright above it.
        val above = if (maxWidth > maxHeight) 0.dp else 64.dp
        Image(
            picture.asImageBitmap(),
            contentDescription = description,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .systemBarsPadding()
                .padding(top = above)
                .fillMaxSize()
                .onPlaced { zoom.frame = it.boundsInParent() }
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y + pulled.value
                },
        )
        Box(Modifier.align(Alignment.TopStart).systemBarsPadding().padding(8.dp)) { CloseButton(onClose) }
    }
}
