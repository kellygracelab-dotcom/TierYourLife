package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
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

/** While a newcomer looks at Your lists: the pictures of Community's first screen, at the size its tab will draw them. */
@Composable
fun PrepareCommunityPictures(viewModel: CommunityPicturesViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val window = LocalWindowInfo.current.containerSize
    val shape = currentWindowShape
    val density = LocalDensity.current
    LaunchedEffect(viewModel) {
        val screen = viewModel.screenToPrepare() ?: return@LaunchedEffect
        val layout = with(density) { homeLayoutFor(shape, window.height.toDp()) }
        val tileWidth = window.width / if (layout == HomeLayout.Portrait) 2 else TILES_ACROSS
        val tiles = homeTiles(screen.sections, layout).tiles.map { ArtPictures(it.pictureUrl, emptyList(), it.pictureFocus) }
        prefetchArt(context, tiles, tileWidth, with(density) { TILE_HEIGHT.roundToPx() }, viewModel.onWifiOnly)
        val cardWidth = window.width / layout.feedColumns
        prefetchArt(context, screen.firstCards().map { it.art() }, cardWidth, (cardWidth / LIST_ART_ASPECT).toInt(), viewModel.onWifiOnly)
    }
}

/** In the order Popular draws them: Featured, New, the rest. */
internal fun FirstScreen.firstCards(): List<PublishedListSummary> {
    val featured = popular.lists.filter { it.featured }
    return (featured + freshOnTop(fresh, featured) + popular.lists).distinctBy { it.id }.take(FIRST_CARDS)
}

internal fun PublishedListSummary.art() = ArtPictures(coverImageUrl, previewImages, coverFocus, previewFocus, collageUrl)

private const val FIRST_CARDS = 8
private const val TILES_ACROSS = 3

/** The tallest a tile is on any window. */
private val TILE_HEIGHT = 120.dp
