package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.feature.community.presentation.R

/** A place a section's or a topic's picture shows, cut from the one picture by its focus; [share] of the window's width. */
enum class PicturePlace(val label: Int, val aspect: Float, val share: Float) {
    TilePhone(R.string.admin_pictures_tile_phone, TILE, HALF),
    TileComputer(R.string.admin_pictures_tile_computer, TILE, THIRD),
    HeaderWide(R.string.admin_pictures_header_wide, WIDE_HEADER, WHOLE),
    HeaderPhone(R.string.admin_pictures_header_phone, PHONE_HEADER, HALF),
    TopicTile(R.string.admin_pictures_topic_tile, TOPIC, HALF),
}

/** The shapes, width over height, as the website draws them. */
private const val TILE = 16f / 10f
private const val WIDE_HEADER = 5f
private const val PHONE_HEADER = 2.4f
private const val TOPIC = 3f

/** How much of the window's width a preview takes: two in a row, three, or the whole. */
private const val HALF = 0.48f
private const val THIRD = 0.36f
private const val WHOLE = 1f

/** A section: its Community tile on a phone and a computer, its page's header wide and on a phone. */
internal val SECTION_PLACES = listOf(PicturePlace.TilePhone, PicturePlace.TileComputer, PicturePlace.HeaderWide, PicturePlace.HeaderPhone)

/** A topic: its tile, and its page's header wide and on a phone. */
internal val TOPIC_PLACES = listOf(PicturePlace.TopicTile, PicturePlace.HeaderWide, PicturePlace.HeaderPhone)

/** The widest place: the frame the window draws over the picture. */
internal fun List<PicturePlace>.widest(): Float = maxOf { it.aspect }
