package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.Message
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import com.artiuillab.tieryourlife.feature.community.presentation.section.lookOf
import com.artiuillab.tieryourlife.feature.tier.board.common.label
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** What the Pictures tab asks of its model. */
data class PicturesCalls(
    val onChoose: (String) -> Unit,
    val onEdit: (PictureTarget) -> Unit,
    val onRetry: () -> Unit,
)

private const val PER_ROW = 2
private const val SECTION_TILE = 16f / 10f
private const val TOPIC_TILE = 3f

/**
 * Pictures (BRIEF v2, section 3; after-2a): every section's tile with Change,
 * two in a row, then the topics of the chosen section, the ones without a
 * picture of their own drawn dashed. Under each picture whether it looks
 * right. Section pictures are the owner's; staff change topics.
 */
@Composable
internal fun Pictures(state: PicturesState, owner: Boolean, calls: PicturesCalls, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(PicturesTags.TAB),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            PicturesState.Loading -> stateItem { CircularProgressIndicator() }
            PicturesState.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.admin_community_load_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = calls.onRetry,
                )
            }
            is PicturesState.Ready -> {
                item(key = "sections") {
                    BlockHeading(
                        title = stringResource(R.string.admin_pictures_sections),
                        note = stringResource(if (owner) R.string.admin_pictures_sections_note else R.string.admin_pictures_sections_owner_only),
                    )
                }
                items(state.sections.chunked(PER_ROW), key = { row -> "s-" + row.first().id }) { row ->
                    TileRow(row) { section ->
                        val name = section.label()
                        SectionPicture(section, name, state.looks, onChange = { calls.onEdit(PictureTarget.OfSection(section, name)) }.takeIf { owner })
                    }
                }
                item(key = "topics") { TopicsHeading(state, calls.onChoose) }
                topicTiles(state, calls)
            }
        }
    }
}

private fun LazyListScope.topicTiles(state: PicturesState.Ready, calls: PicturesCalls) {
    val topics = state.topics
    val section = state.sections.firstOrNull { it.id == state.chosen }
    when {
        topics == null -> stateItem { CircularProgressIndicator() }
        topics.isEmpty() -> item(key = "no-topics") {
            Text(stringResource(R.string.admin_pictures_no_topics), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> items(topics.chunked(PER_ROW), key = { row -> "t-" + row.first().id }) { row ->
            TileRow(row) { topic -> TopicPicture(topic, section, state.looks, onChange = { calls.onEdit(PictureTarget.OfTopic(topic)) }) }
        }
    }
}

@Composable
private fun <T> TileRow(row: List<T>, tile: @Composable (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { one -> Box(Modifier.weight(1f)) { tile(one) } }
        repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun TopicsHeading(state: PicturesState.Ready, onChoose: (String) -> Unit) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BlockHeading(title = stringResource(R.string.admin_pictures_topics), note = stringResource(R.string.admin_pictures_topics_of))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.sections, key = { it.id }) { section ->
                FilterChip(
                    selected = section.id == state.chosen,
                    onClick = { onChoose(section.id) },
                    label = { Text(section.label(), maxLines = 1) },
                    modifier = Modifier.testTag(PicturesTags.chip(section.id)),
                )
            }
        }
    }
}

@Composable
private fun SectionPicture(section: Section, name: String, looks: Map<String, PictureLook?>, onChange: (() -> Unit)?) {
    val url = section.pictureUrl
    Column(Modifier.testTag(PicturesTags.section(section.id))) {
        Tile(name, url, section.pictureFocus, SECTION_TILE, background = lookOf(section).tint, dashed = false)
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            LookText(url?.let { looks[it] }, Modifier.weight(1f))
            onChange?.let { change ->
                TextButton(onClick = change, modifier = Modifier.testTag(PicturesTags.change(section.id))) {
                    Text(stringResource(R.string.admin_pictures_change))
                }
            }
        }
    }
}

@Composable
private fun TopicPicture(topic: Topic, section: Section?, looks: Map<String, PictureLook?>, onChange: () -> Unit) {
    val url = topic.pictureUrl
    val name = if (url == null) "${topic.name} · ${stringResource(R.string.admin_pictures_no_picture)}" else topic.name
    Column(Modifier.clickable(onClick = onChange).testTag(PicturesTags.topic(topic.id))) {
        val background = section?.let { lookOf(it).topicBg } ?: MaterialTheme.colorScheme.surfaceVariant
        Tile(name, url, topic.pictureFocus, TOPIC_TILE, background = background, dashed = url == null)
        if (url != null) LookText(looks[url], Modifier.padding(top = 4.dp))
    }
}

/** A picture cut for its tile, its name over a soft dark at the foot; one without a picture dashed in yellow. */
@Composable
private fun Tile(name: String, url: String?, focus: CoverFocus?, aspect: Float, background: Color, dashed: Boolean) {
    val caution = TierYourLifeMedia.current.caution
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .then(if (dashed) Modifier.drawBehind { dashedFrame(caution) } else Modifier)
            .clip(shape)
            .background(if (dashed) Color.Transparent else background),
    ) {
        if (url != null) FocusedImage(model = url, focus = focus, modifier = Modifier.fillMaxSize())
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = if (dashed) MaterialTheme.colorScheme.onSurface else Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .then(if (dashed) Modifier else Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, SCRIM))))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

private val SCRIM = Color(0x99000000)

private fun DrawScope.dashedFrame(color: Color) {
    val width = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(12.dp.toPx()),
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** ok, or dim, check: the server finds it dark, or narrower than 1200 px. Nothing while it is not yet known. */
@Composable
private fun LookText(look: PictureLook?, modifier: Modifier = Modifier) {
    if (look == null) {
        Spacer(modifier)
        return
    }
    Text(
        text = stringResource(if (look.ok) R.string.admin_pictures_look_ok else R.string.admin_pictures_look_dim),
        style = MaterialTheme.typography.labelMedium,
        color = if (look.ok) MaterialTheme.colorScheme.onSurfaceVariant else TierYourLifeMedia.current.caution,
        modifier = modifier,
    )
}

/** Test tags of the Pictures tab and its window. */
internal object PicturesTags {
    const val TAB = "community_admin_pictures"
    const val WINDOW = "community_admin_picture_window"
    const val FRAME = "community_admin_picture_frame"
    const val UPLOAD = "community_admin_picture_upload"
    const val FIND = "community_admin_picture_find"
    const val FIND_FIELD = "community_admin_picture_find_field"
    const val USE_OLD = "community_admin_picture_use_old"
    const val SAVE = "community_admin_picture_save"

    fun section(id: String) = "community_admin_pictures_section_$id"
    fun change(id: String) = "community_admin_pictures_change_$id"
    fun topic(id: String) = "community_admin_pictures_topic_$id"
    fun chip(id: String) = "community_admin_pictures_chip_$id"
    fun found(index: Int) = "community_admin_picture_found_$index"
}
