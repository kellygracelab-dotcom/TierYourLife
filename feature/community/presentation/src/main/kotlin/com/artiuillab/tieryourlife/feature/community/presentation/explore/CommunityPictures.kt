package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedKeys
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreen
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import com.artiuillab.tieryourlife.feature.tier.board.components.ArtPictures
import com.artiuillab.tieryourlife.feature.tier.board.components.prefetchArt
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class CommunityPicturesViewModel @Inject constructor(
    private val first: FirstScreens,
    private val cache: CommunityFeedCache,
    preferences: AppPreferences,
) : ViewModel() {
    internal val onWifiOnly: () -> Boolean = preferences::picturesOnWifiOnly

    private var taken = false

    /** Once, and only where nothing was kept: what somebody has seen before is on the phone with its pictures. */
    internal suspend fun screenToPrepare(): FirstScreen? {
        if (taken || cache.read(FeedKeys.EXPLORE) != null) return null
        return first.get().also { taken = true }
    }
}

/**
 * While a newcomer looks at Your lists: the pictures of Community's first
 * screen, at the size its tab will draw them. [beside] is the width something
 * next to the tab takes from the window, as the rail does.
 */
@Composable
fun PrepareCommunityPictures(beside: Dp = 0.dp, viewModel: CommunityPicturesViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val window = LocalWindowInfo.current.containerSize
    val shape = currentWindowShape
    val density = LocalDensity.current
    LaunchedEffect(viewModel) {
        val screen = viewModel.screenToPrepare() ?: return@LaunchedEffect
        with(density) {
            val layout = homeLayoutFor(shape, window.height.toDp())
            val content = window.width.toDp() - beside
            val tile = tileSize(layout, content)
            val tiles = homeTiles(screen.sections, layout).tiles.map { ArtPictures(it.pictureUrl, emptyList(), it.pictureFocus) }
            prefetchArt(context, tiles, tile.width.roundToPx(), tile.height.roundToPx(), viewModel.onWifiOnly)
            val card = cardArtSize(layout, content)
            val covers = screen.firstCards().map { it.art() }
            prefetchArt(context, covers, card.width.roundToPx(), card.height.roundToPx(), viewModel.onWifiOnly)
        }
    }
}

/** In the order Popular draws them: Featured, New, the rest. */
internal fun FirstScreen.firstCards(): List<PublishedListSummary> {
    val featured = popular.lists.filter { it.featured }
    return (featured + freshOnTop(fresh, featured) + popular.lists).distinctBy { it.id }.take(FIRST_CARDS)
}

internal fun PublishedListSummary.art() = ArtPictures(coverImageUrl, previewImages, coverFocus, previewFocus, collageUrl)

private const val FIRST_CARDS = 8
