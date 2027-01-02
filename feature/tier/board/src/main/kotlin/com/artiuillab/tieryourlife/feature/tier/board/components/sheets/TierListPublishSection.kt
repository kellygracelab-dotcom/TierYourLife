package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.CloudDoneIcon
import com.artiuillab.tieryourlife.core.theme.ui.CloudUploadIcon
import com.artiuillab.tieryourlife.core.theme.ui.LockIcon
import com.artiuillab.tieryourlife.core.theme.ui.ScheduleIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PublishingIcon
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.publishLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.publishingOf
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * How the list stands with others, then the one thing to do about it. Before: Publish or Show in Rankings,
 * which go at once. Once out: Update, filled while the board has moved on, and Share beside it.
 */
@Composable
internal fun PublishSection(
    list: TierList,
    published: Boolean,
    signedIn: Boolean,
    busy: Boolean,
    error: PublishError?,
    behind: Boolean,
    awaiting: Boolean,
    updateReview: UpdateReview?,
    onPublish: (Publishing) -> Unit,
    onAddCards: () -> Unit,
    onShareLink: (() -> Unit)?,
) {
    val hasItems = list.tiers.any { it.items.isNotEmpty() }
    val kind = publishingOf(list, behind) ?: if (list.takenFrom != null) Publishing.ShareRanking else Publishing.Publish
    // An empty list: the button cannot go, and the block leads to the cards it is asking for.
    Column(if (!published && !hasItems) Modifier.clickable(onClick = onAddCards) else Modifier) {
        when {
            !published -> UnpublishedStatus(kind, hasItems = hasItems, signedIn = signedIn)
            list.rankingOf != null -> RankingStatus(list.authorName.orEmpty(), behind = behind)
            else -> PublishedStatus(behind = behind, awaiting = awaiting, review = updateReview)
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (published) {
                PublishedActions(behind = behind, busy = busy, onUpdate = { onPublish(Publishing.Update) }, onShareLink = onShareLink)
            } else {
                PublishButton(kind, enabled = hasItems && !busy, onPublish = onPublish)
            }
            if (error != null) {
                Text(
                    text = error.message(),
                    modifier = Modifier.testTag(TierDetailTestTags.PUBLISH_ERROR),
                    style = TierYourLifeType.current.supportingLabel,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(R.string.list_settings_public_images),
                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusRow(icon: @Composable () -> Unit, @StringRes title: Int, lines: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f)) {
            Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            lines()
        }
    }
}

@Composable
private fun StatusLine(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text = text, modifier = modifier, style = TierYourLifeType.current.supportingLabel, color = color)
}

@Composable
private fun UnpublishedStatus(kind: Publishing, hasItems: Boolean, signedIn: Boolean) {
    StatusRow(icon = { LockIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }, title = R.string.list_settings_not_published) {
        StatusLine(
            stringResource(
                when {
                    !hasItems -> R.string.list_settings_public_needs_items
                    kind == Publishing.ShareRanking -> ThemeR.string.publication_preview_ranking
                    !signedIn -> R.string.list_settings_public_needs_account
                    else -> R.string.list_settings_not_published_body
                },
            ),
        )
    }
}

@Composable
private fun RankingStatus(author: String, behind: Boolean) {
    StatusRow(icon = { OutIcon(behind = behind, waiting = false) }, title = R.string.board_ranked_short) {
        StatusLine(stringResource(R.string.list_settings_public_ranking_body, author))
        if (behind) ChangesLine()
    }
}

@Composable
private fun PublishedStatus(behind: Boolean, awaiting: Boolean, review: UpdateReview?) {
    val waiting = awaiting || review == UpdateReview.Waiting
    StatusRow(
        icon = { OutIcon(behind = behind || review is UpdateReview.Refused, waiting = waiting) },
        title = R.string.list_settings_published_status,
    ) {
        if (behind) ChangesLine()
        if (awaiting) StatusLine(stringResource(R.string.list_awaiting_approval), Modifier.testTag(TierDetailTestTags.AWAITING_APPROVAL))
        if (review != null) UpdateReviewLine(review)
        if (!behind && !awaiting && review == null) StatusLine(stringResource(R.string.update_btn_up_to_date))
    }
}

/** Something to send first, then something being checked, and only then all is well. */
@Composable
private fun OutIcon(behind: Boolean, waiting: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    when {
        behind -> CloudUploadIcon(24.dp, color)
        waiting -> ScheduleIcon(24.dp, color)
        else -> CloudDoneIcon(24.dp, color)
    }
}

@Composable
private fun ChangesLine() = StatusLine(
    text = stringResource(R.string.list_settings_unpublished_changes),
    modifier = Modifier.testTag(TierDetailTestTags.UNPUBLISHED_CHANGES),
    color = MaterialTheme.colorScheme.primary,
)

private val BUTTON = Modifier.heightIn(min = 48.dp)
private val BUTTON_PADDING = PaddingValues(horizontal = 16.dp)

/** Update, filled only when there is something to send, and Share; taking it down is under Careful. */
@Composable
private fun PublishedActions(behind: Boolean, busy: Boolean, onUpdate: () -> Unit, onShareLink: (() -> Unit)?) {
    EvenButtons {
        val update = BUTTON.testTag(TierDetailTestTags.UPDATE_PUBLISHED)
        val content: @Composable RowScope.() -> Unit = {
            PublishingIcon(Publishing.Update, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.board_publish_update))
        }
        if (behind) {
            Button(onClick = onUpdate, enabled = !busy, modifier = update, contentPadding = BUTTON_PADDING, content = content)
        } else {
            FilledTonalButton(onClick = onUpdate, enabled = !busy, modifier = update, contentPadding = BUTTON_PADDING, content = content)
        }
        if (onShareLink != null) {
            OutlinedButton(
                onClick = onShareLink,
                modifier = BUTTON.testTag(TierDetailTestTags.SETTINGS_SHARE_LINK),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                contentPadding = BUTTON_PADDING,
            ) {
                ShareIcon(18.dp, LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_button))
            }
        }
    }
}

/** In one row, equally wide, while each keeps its word on one line; else one under another, each the whole width. */
@Composable
private fun EvenButtons(buttons: @Composable () -> Unit) {
    Layout(buttons, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val share = (constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size
        val inRow = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }
        val width = if (inRow) share else constraints.maxWidth
        val placed = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        val height = if (inRow) placed.maxOf { it.height } else placed.sumOf { it.height } + gap * (placed.size - 1)
        layout(constraints.maxWidth, height) {
            var at = 0
            placed.forEach { button ->
                if (inRow) button.placeRelative(at, 0) else button.placeRelative(0, at)
                at += gap + if (inRow) button.width else button.height
            }
        }
    }
}

@Composable
private fun PublishButton(kind: Publishing, enabled: Boolean, onPublish: (Publishing) -> Unit) {
    Button(
        onClick = { onPublish(kind) },
        enabled = enabled,
        modifier = BUTTON.fillMaxWidth().testTag(TierDetailTestTags.SETTINGS_PUBLISH),
        contentPadding = BUTTON_PADDING,
    ) {
        PublishingIcon(kind, LocalContentColor.current)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(publishLabel(kind)))
    }
}

@Composable
private fun PublishError.message(): String = publishErrorText(this, LocalResources.current, LocalConfiguration.current.locales[0])

/** Refusals put right in settings, so a publish from the bar opens them on the Publication row with the reason. */
fun PublishError.fixedInSettings(): Boolean = when (this) {
    PublishError.NothingToPublish,
    PublishError.PictureRefused,
    PublishError.PictureUnchecked,
    PublishError.SectionUnavailable,
    PublishError.TopicUnavailable,
    PublishError.TooManyPendingTopics,
    -> true
    else -> false
}

/** The sentence for a refused publish, wherever it is said: here, or beside the list among the person's public ones. */
fun publishErrorText(error: PublishError, resources: Resources, locale: Locale): String = when (error) {
    is PublishError.WeeklyLimit -> {
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(error.retryAtMillis))
        resources.getString(ThemeR.string.publication_limit_until, date)
    }
    is PublishError.Banned -> {
        val until = error.untilMillis
        if (until == null) {
            resources.getString(R.string.list_settings_public_banned_forever)
        } else {
            val date = DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(until))
            resources.getString(R.string.list_settings_public_banned_until, date)
        }
    }
    else -> resources.getString(error.messageRes())
}

private fun PublishError.messageRes(): Int = when (this) {
    PublishError.NotSignedIn -> R.string.list_settings_public_needs_account
    PublishError.NothingToPublish -> R.string.list_settings_public_needs_items
    PublishError.TooManyLists -> R.string.list_settings_public_too_many
    is PublishError.WeeklyLimit -> ThemeR.string.publication_limit_until
    PublishError.ChangedElsewhere, PublishError.BaseUnknown -> R.string.list_settings_public_changed_elsewhere
    PublishError.SourceChanged -> ThemeR.string.source_changed
    PublishError.TooManyPendingTopics -> R.string.list_settings_public_too_many_topics
    PublishError.TopicUnavailable -> R.string.list_settings_public_topic_unavailable
    PublishError.TooLarge -> R.string.list_settings_public_too_large
    PublishError.TooManyTiers -> R.string.list_settings_public_too_many_tiers
    PublishError.TooMuchText -> R.string.thoughts_too_much
    PublishError.TooManyCards -> R.string.list_settings_public_too_many_cards
    PublishError.TooManyPhotos -> R.string.list_settings_public_too_many_photos
    PublishError.NotYours -> R.string.list_settings_public_not_yours
    PublishError.TooManyWebPictures -> ThemeR.string.refusal_too_many_web_pictures
    PublishError.WebPicturesToday -> ThemeR.string.refusal_web_pictures_today
    PublishError.ListGone -> R.string.list_settings_public_gone
    PublishError.OriginalGone -> ThemeR.string.ranking_original_gone
    PublishError.SectionUnavailable -> R.string.list_settings_public_section_unavailable
    PublishError.RankInstead -> R.string.list_settings_public_rank_instead
    PublishError.NotTakenDown -> R.string.list_settings_unpublish_failed
    PublishError.PictureRefused -> R.string.list_settings_public_picture_refused
    PublishError.PictureUnchecked -> R.string.list_settings_public_picture_unchecked
    PublishError.PicturesCheckedToday -> ThemeR.string.refusal_pictures_checked_today
    is PublishError.Banned -> R.string.list_settings_public_banned_forever
    PublishError.Offline -> R.string.list_settings_public_offline
    PublishError.NotVerified -> R.string.list_settings_public_unverified
    PublishError.RulesNotAccepted -> ThemeR.string.refusal_rules_not_accepted
    PublishError.Unknown -> R.string.list_settings_public_failed
}

/** To the author alone: everybody else still sees the list as staff last let it out. */
@Composable
private fun UpdateReviewLine(review: UpdateReview) {
    val refused = review as? UpdateReview.Refused
    StatusLine(
        text = when {
            refused == null -> stringResource(R.string.list_update_under_review)
            refused.reason.isEmpty() -> stringResource(R.string.list_update_refused)
            else -> stringResource(R.string.list_update_refused_because, refused.reason)
        },
        modifier = Modifier.testTag(TierDetailTestTags.UPDATE_REVIEW),
        color = if (refused != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
