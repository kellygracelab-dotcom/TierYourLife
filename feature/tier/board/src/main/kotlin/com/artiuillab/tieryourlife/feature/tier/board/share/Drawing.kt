package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** What the window shows: the picture so far, how many of its covers have come, and the file once it is made. */
internal class Drawing {
    var preview by mutableStateOf<Bitmap?>(null)
    var loaded by mutableIntStateOf(0)
    var total by mutableIntStateOf(0)
    var ready by mutableStateOf<Uri?>(null)
    var failed by mutableStateOf(false)

    val going: Boolean get() = ready == null && !failed && total > 0
}

/**
 * [list]'s picture drawn for sending, the [whole] list's or the short one: shown so far as its covers come, then
 * written to a file. Each keeps what it has while the other is looked at.
 */
@Composable
internal fun rememberDrawing(list: TierList, ownName: String?, whole: Boolean, tile: Size): Drawing {
    val context = LocalContext.current
    val resources = LocalResources.current
    val names = LocalBoardLayoutMemory.current.namesOnCards
    val words = remember(list, ownName, resources) { pictureWords(resources, list, ownName) }
    val drawings = remember(list, names, words) { mapOf(true to Drawing(), false to Drawing()) }
    val drawing = drawings.getValue(whole)
    LaunchedEffect(drawing) {
        if (drawing.ready != null) return@LaunchedEffect
        val key = withContext(Dispatchers.Default) { PictureKey(list, whole, names, words.byLine, words.footer).digest() }
        if (drawing.showKept(key)) return@LaunchedEffect
        val finished = if (whole) drawing.drawWhole(context, list, words, names, tile) else drawing.drawShort(context, list, words, names, tile)
        // Shown at a third of its size: without the smaller copies its letters fall apart.
        finished.setHasMipMap(true)
        drawing.preview = finished
        val written = writePicture(context, finished, whole)
        if (written == null) {
            drawing.failed = true
        } else {
            SharedPictures.keep(key, written)
            drawing.ready = written.uri
        }
    }
    return drawing
}

private suspend fun Drawing.showKept(key: String): Boolean {
    val kept = SharedPictures.get(key) ?: return false
    val shown = kept.read()
    if (shown == null) {
        SharedPictures.forget(kept.file)
        return false
    }
    preview = shown.apply { setHasMipMap(true) }
    ready = kept.uri
    return true
}

private suspend fun Drawing.drawWhole(context: Context, list: TierList, words: PictureWords, names: Boolean, tile: Size): Bitmap {
    val picture = withContext(Dispatchers.Default) { WholePicture(list, words, names) }
    total = picture.cells.count { it.item.imageUrl != null }
    showingAsItGoes(look = { picture.glance() }) { changed ->
        drawCovers(context, picture, tile) {
            loaded = it
            changed()
        }
    }
    return picture.bitmap
}

private suspend fun Drawing.drawShort(context: Context, list: TierList, words: PictureWords, names: Boolean, tile: Size): Bitmap {
    val wanted = withContext(Dispatchers.Default) { BoardPicture.drawnCovers(list).filter { it.item.imageUrl != null } }
    total = wanted.size
    val came = ConcurrentHashMap<Long, Bitmap>()
    val done = AtomicInteger()
    val look = { BoardPicture.render(list, words, HashMap(came), names) }
    showingAsItGoes(look) { changed ->
        bringCovers(context, wanted, tile) { at, cover ->
            if (cover != null) came[wanted[at].item.id] = cover
            loaded = done.incrementAndGet()
            changed()
        }
    }
    return withContext(Dispatchers.Default) { look() }
}

/** Shows [look] anew as [draw] says it changed, but never more than one look behind. */
private suspend fun Drawing.showingAsItGoes(look: () -> Bitmap, draw: suspend (changed: () -> Unit) -> Unit) = coroutineScope {
    suspend fun show() {
        preview = withContext(Dispatchers.Default) { look() }
    }
    show()
    val changes = Channel<Unit>(Channel.CONFLATED)
    val showing = launch {
        for (change in changes) {
            show()
            delay(SHOWN_EVERY_MS)
        }
    }
    draw { changes.trySend(Unit) }
    showing.cancel()
}

private const val SHOWN_EVERY_MS = 120L
