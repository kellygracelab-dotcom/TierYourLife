package com.artiuillab.tieryourlife.feature.community.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R

/** The one mark a list's tile and page show; Featured comes before Staff pick, and Staff pick before New. */
enum class ListMark { Featured, StaffPick, New }

fun PublishedListSummary.mark(fresh: Boolean = false): ListMark? = when {
    featured -> ListMark.Featured
    staffPick -> ListMark.StaffPick
    fresh -> ListMark.New
    else -> null
}

object ListMarkTags {
    fun of(mark: ListMark, id: String) = "list_mark_${mark.name}_$id"
}

@Composable
fun ListMarkChip(mark: ListMark, listId: String, modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    val media = TierYourLifeMedia.current
    val (text, background, content) = when (mark) {
        ListMark.Featured -> Triple(R.string.feed_badge_featured, colours.secondaryContainer, colours.onSecondaryContainer)
        ListMark.StaffPick -> Triple(R.string.feed_badge_staff_pick, media.staffPick, media.onStaffPick)
        ListMark.New -> Triple(R.string.feed_badge_new, colours.primary, colours.onPrimary)
    }
    MarkText(stringResource(text), background, content, modifier.testTag(ListMarkTags.of(mark, listId)))
}

@Composable
private fun MarkText(text: String, background: Color, content: Color, modifier: Modifier) {
    Text(
        text = text,
        modifier = modifier
            .background(background, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
    )
}
