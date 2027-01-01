package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.LargePicture
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierBadge
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.AboutThePicture
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.hasAboutThePicture
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A card's picture on the whole screen, dark in any theme, with the board's others a swipe or an arrow away (Designer,
 * 25.12). Two fingers or a double tap come closer; the cross, Back or a pull down close it. Nothing is moved here, and
 * the board stays as it was: the card picked there is still the one picked.
 */
@Composable
internal fun PictureViewer(list: TierList, openedId: Long, onClose: () -> Unit) {
    val pictures = remember(list) { list.pictures() }
    val opened = pictures.indexOfFirst { it.item.id == openedId }
    if (opened < 0) {
        // The card went, or lost its picture, while it was open.
        LaunchedEffect(openedId) { onClose() }
        return
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        OnDarkToTheEdges()
        PictureViewerContent(pictures, opened, onClose)
    }
}

@Composable
internal fun PictureViewerContent(pictures: List<ShownPicture>, opened: Int, onClose: () -> Unit) {
    val pager = rememberPagerState(initialPage = opened) { pictures.size }
    val shown = pictures.getOrNull(pager.currentPage) ?: pictures.last()
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    var about by rememberSaveable { mutableStateOf(false) }
    val farEnough = with(LocalDensity.current) { PULL_TO_CLOSE.toPx() }
    val leaf: (Int) -> Unit = { by -> scope.launch { pager.animateScrollToPage((pager.targetPage + by).coerceIn(pictures.indices)) } }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Backdrop, alpha = 1f - (pulled.value / size.height).coerceIn(0f, 1f)) }
            .testTag(TierDetailTestTags.PICTURE_VIEWER),
    ) {
        // Held sideways the height is the picture's: the cross and the arrows stand beside it.
        val wide = maxWidth > maxHeight
        val place = Place(pager.currentPage, pictures.size)
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = { if (!wide) TopLine(place, onClose) },
            bottomBar = { if (wide) WideFoot(shown, place) { about = true } else TallFoot(shown, place, leaf) { about = true } },
        ) { bars ->
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize().graphicsLayer { translationY = pulled.value },
                beyondViewportPageCount = 1,
                key = { pictures[it].item.id },
            ) { page ->
                PicturePage(
                    item = pictures[page].item,
                    current = page == pager.currentPage,
                    onScreen = remember(pager, page) { derivedStateOf { abs(pager.getOffsetDistanceInPages(page)) < 1f } }.value,
                    room = if (wide) PaddingValues(start = SIDE_ROOM, end = SIDE_ROOM, top = 8.dp, bottom = bars.calculateBottomPadding()) else bars,
                    onPull = { by -> scope.launch { pulled.snapTo((pulled.value + by).coerceAtLeast(0f)) } },
                    onLetGo = { velocity ->
                        if (pulled.value > farEnough || (velocity > FLING && pulled.value > 0f)) onClose() else scope.launch { pulled.animateTo(0f) }
                    },
                )
            }
        }
        if (wide) WideSides(place, leaf, onClose)
    }
    if (about && shown.item.hasAboutThePicture()) {
        AdaptiveSheet(onDismiss = { about = false }) { AboutThePicture(shown.item, onDismiss = { about = false }) }
    }
}

/** Which picture of how many. */
private class Place(val index: Int, val count: Int) {
    val alone get() = count == 1
    val first get() = index == 0
    val last get() = index == count - 1
}

@Composable
private fun PicturePage(
    item: TierItem,
    current: Boolean,
    onScreen: Boolean,
    room: PaddingValues,
    onPull: (Float) -> Unit,
    onLetGo: (Float) -> Unit,
) {
    val zoom = remember(item.id) { PictureZoom() }
    LaunchedEffect(current) { if (!current) zoom.reset() }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(zoom) { detectPictureGestures(zoom, onPull, onLetGo) }
            .pointerInput(zoom) { detectTapGestures(onDoubleTap = zoom::toggle) },
    ) {
        LargePicture(
            item = item,
            modifier = Modifier
                .padding(room)
                .fillMaxSize()
                .onPlaced { zoom.frame = it.boundsInParent() }
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
            closer = if (zoom.isClose) 2 else 1,
            onScreen = onScreen,
        )
    }
}

@Composable
private fun TopLine(place: Place, onClose: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloseButton(onClose)
        if (!place.alone) Position(place, Modifier.padding(end = 4.dp))
    }
}

/** Under the picture on a phone: the arrows at the thumbs, the name between them. */
@Composable
private fun TallFoot(shown: ShownPicture, place: Place, leaf: (Int) -> Unit, onAbout: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!place.alone) Arrow(back = true, enabled = !place.first) { leaf(-1) }
        Column(Modifier.weight(1f).heightIn(min = FOOT_HEIGHT), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            NameAndTier(shown, place)
            About(shown.item, onAbout)
        }
        if (!place.alone) Arrow(back = false, enabled = !place.last) { leaf(1) }
    }
}

@Composable
private fun WideFoot(shown: ShownPicture, place: Place, onAbout: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NameAndTier(shown, place, Modifier.weight(1f, fill = false))
        if (!place.alone) Position(place)
        About(shown.item, onAbout)
    }
}

@Composable
private fun WideSides(place: Place, leaf: (Int) -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        Box(Modifier.align(Alignment.TopEnd)) { CloseButton(onClose) }
        if (!place.alone) {
            Box(Modifier.align(Alignment.CenterStart)) { Arrow(back = true, enabled = !place.first) { leaf(-1) } }
            Box(Modifier.align(Alignment.CenterEnd)) { Arrow(back = false, enabled = !place.last) { leaf(1) } }
        }
    }
}

/** Said as one, "Maine Coon, S, 2 of 12", and again each time another picture comes. */
@Composable
private fun NameAndTier(shown: ShownPicture, place: Place, modifier: Modifier = Modifier) {
    val tier = if (shown.tier.isPool) stringResource(R.string.update_cards_left) else shown.tier.label
    val spoken = listOf(shown.item.spokenName(), tier, stringResource(R.string.picture_position, place.index + 1, place.count)).joinToString(", ")
    Row(
        modifier
            .testTag(TierDetailTestTags.PICTURE_NAME)
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (shown.tier.isPool) PoolBadge(tier) else TierBadge(shown.tier)
        if (shown.item.title.isNotBlank()) {
            Text(
                text = shown.item.title,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium.saying(shown.item.title),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PoolBadge(text: String) {
    Text(
        text = text,
        modifier = Modifier.widthIn(max = 120.dp).background(ButtonGround, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Position(place: Place, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.picture_count, place.index + 1, place.count),
        // The name says it too.
        modifier = modifier.clearAndSetSemantics {},
        style = MaterialTheme.typography.bodyMedium,
        color = Quiet,
        maxLines = 1,
    )
}

@Composable
private fun About(item: TierItem, onAbout: () -> Unit) {
    if (!item.hasAboutThePicture()) return
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onAbout)
            .testTag(TierDetailTestTags.PICTURE_ABOUT)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.tier_detail_about_picture), style = MaterialTheme.typography.labelLarge, color = Link, maxLines = 1)
    }
}

@Composable
internal fun CloseButton(onClose: () -> Unit) =
    RoundButton(stringResource(R.string.tier_detail_credits_close), TierDetailTestTags.PICTURE_CLOSE, onClick = onClose) { ClearIcon(24.dp, it) }

@Composable
private fun Arrow(back: Boolean, enabled: Boolean, onClick: () -> Unit) = RoundButton(
    description = stringResource(if (back) R.string.picture_previous else R.string.picture_next),
    tag = if (back) TierDetailTestTags.PICTURE_PREVIOUS else TierDetailTestTags.PICTURE_NEXT,
    enabled = enabled,
    onClick = onClick,
) { color -> Box(if (back) Modifier.rotate(180f) else Modifier) { ChevronRightIcon(24.dp, color) } }

@Composable
private fun RoundButton(description: String, tag: String, enabled: Boolean = true, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (enabled) ButtonGround else ButtonGroundOff)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) { icon(if (enabled) Color.White else IconOff) }
}

/** The window's own part: light icons on the dark ground, and the ground under a camera cutout too. */
@Composable
internal fun OnDarkToTheEdges() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    LaunchedEffect(window) {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }
}

internal val Backdrop = Color(0xFF0C0D10)
private val ButtonGround = Color(0xFF2B2D33)
private val ButtonGroundOff = Color(0xFF17181C)
private val IconOff = Color(0xFF5A5C63)
private val Quiet = Color(0xFFC7C8D0)

/** The dark theme's accent, whatever the theme: the ground here is always dark. */
private val Link = Color(0xFFBAC3FF)
internal val PULL_TO_CLOSE = 96.dp
internal const val FLING = 1_500f
private val SIDE_ROOM = 72.dp
private val FOOT_HEIGHT = 80.dp
