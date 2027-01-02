package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.OpenInFullIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPickedCard
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.PickedCard
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.onPress
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/**
 * The pool's head while a card is picked: that card, what a tap does next, and its picture on the whole screen
 * (Designer, 25.12). Short of width, the button takes the second line of a head that has two;
 * in one line the small picture goes first, then the button keeps only its mark: the hint is what the next tap
 * does, so it is never the one cut.
 */
@Composable
internal fun PickedCardRow(picked: PickedCard, twoLines: Boolean, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val hint = pickedHint()
    val measurer = rememberTextMeasurer()
    val hintStyle = MaterialTheme.typography.bodySmall
    val wordStyle = MaterialTheme.typography.labelLarge
    val word = stringResource(openWord(picked))
    val (hintWidth, wordWidth) = with(LocalDensity.current) {
        measurer.measure(hint, hintStyle, maxLines = 1).size.width.toDp() to measurer.measure(word, wordStyle, maxLines = 1).size.width.toDp()
    }
    val button = if (picked.onView == null) 0.dp else wordWidth + WORDED_BUTTON_AROUND + GAP
    val thumb = if (picked.item.imageUrl == null) 0.dp else THUMB_WIDTH + GAP
    val worded = hintWidth + button <= maxWidth
    if (!worded && twoLines && picked.onView != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
            Thumb(picked.item)
            Column(Modifier.weight(1f)) {
                PickedWords(picked.item, hint)
                ViewPictureButton(picked.onView, worded = true, modifier = Modifier.fillMaxWidth())
            }
        }
        return@BoxWithConstraints
    }
    val room = maxWidth - if (worded) button else 48.dp + GAP
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumb > 0.dp && hintWidth + thumb <= room) Thumb(picked.item)
        PickedWords(picked.item, hint, Modifier.weight(1f))
        picked.onView?.let { ViewPictureButton(it, worded) }
    }
}

/** What a tap does with the picked card: back to the pool from a tier, or into the tier tapped next. */
@Composable
internal fun pickedHint(): String =
    stringResource(if (LocalReturnToPool.current != null) R.string.tier_detail_move_sheet_pool_title else R.string.pool_tap_a_tier)

@Composable
internal fun PickedWords(item: TierItem, hint: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        if (item.title.isNotBlank()) {
            Text(
                text = item.title,
                modifier = Modifier.testTag(TierDetailTestTags.PICKED_NAME),
                style = MaterialTheme.typography.titleSmall.saying(item.title),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = hint,
            modifier = Modifier.testTag(TierDetailTestTags.POOL_COUNT),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Thumb(item: TierItem) {
    Box(Modifier.size(THUMB_WIDTH, THUMB_HEIGHT).clip(RoundedCornerShape(6.dp)).background(TierYourLifeMedia.current.tilePlaceholder)) {
        // Its name is written beside it.
        FocusedImage(model = item.imageUrl, focus = item.focus, modifier = Modifier.fillMaxSize(), cardPicture = item.imageUrl)
    }
}

private fun openWord(picked: PickedCard?) = if (picked?.hasPage == true) R.string.card_open else R.string.view_picture

/** 40 to see, 48 to touch; without its words it still says them to a screen reader. */
@Composable
internal fun ViewPictureButton(onView: () -> Unit, worded: Boolean, modifier: Modifier = Modifier, touch: Dp = 48.dp) {
    val word = stringResource(openWord(LocalPickedCard.current))
    val ground = MaterialTheme.colorScheme.primaryContainer
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    val pictures = LocalLargePictures.current
    val address = LocalPickedCard.current?.item?.imageUrl
    LaunchedEffect(pictures, address) { address?.let { pictures?.askAhead(it) } }
    Box(
        modifier
            .heightIn(min = touch)
            .widthIn(min = 48.dp)
            .onPress(address) { address?.let { pictures?.ask(it) } }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onView)
            .then(if (worded) Modifier else Modifier.semantics { contentDescription = word })
            .testTag(TierDetailTestTags.VIEW_PICTURE),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            (if (worded) modifier else Modifier.size(40.dp))
                .heightIn(min = 40.dp)
                .background(ground, CircleShape)
                .padding(start = if (worded) 12.dp else 0.dp, end = if (worded) 16.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpenInFullIcon(18.dp, content)
            if (worded) Text(word, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * [usual], or [picked] in its place while a card is picked, no lower than [usual] would stand: the panel does not
 * jump as a card is picked and let go.
 */
@Composable
internal fun InPlaceWhilePicked(picked: @Composable (PickedCard, twoLines: Boolean) -> Unit, usual: @Composable () -> Unit) {
    val card = LocalPickedCard.current
    var usualHeight by remember { mutableIntStateOf(0) }
    if (card == null) {
        Box(Modifier.onSizeChanged { usualHeight = it.height }) { usual() }
    } else {
        val height = with(LocalDensity.current) { usualHeight.toDp() }
        Box(Modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.CenterStart) { picked(card, height >= TWO_LINES_FROM) }
    }
}

private val GAP = 10.dp

/** A head whose count and switch each have their line, as a long language gives it on a narrow phone. */
private val TWO_LINES_FROM = 92.dp
private val THUMB_WIDTH = 40.dp
private val THUMB_HEIGHT = 46.dp

/** The button's own padding, its mark and the space before the words. */
private val WORDED_BUTTON_AROUND = 54.dp
