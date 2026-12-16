package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.OpenInNewIcon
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
 * One Publication row (Danylo, 16.11.2026). Before: a line saying what will
 * happen, then Publish or Show in Rankings, which go at once. Once out: the
 * status, then Update (filled while the board has moved on), View and Take down.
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
    onOpenInCommunity: (() -> Unit)?,
    onShareLink: (() -> Unit)?,
) = PublishSection(
    published = published,
    asRankingOf = if (list.rankingOf != null) list.authorName.orEmpty() else null,
    signedIn = signedIn,
    hasItems = list.tiers.any { it.items.isNotEmpty() },
    busy = busy,
    error = error,
    kind = publishingOf(list, behind) ?: if (list.takenFrom != null) Publishing.ShareRanking else Publishing.Publish,
    onPublish = onPublish,
    onAddCards = onAddCards,
    behind = behind,
    awaiting = awaiting,
    updateReview = updateReview,
    onOpenInCommunity = onOpenInCommunity,
    onShareLink = onShareLink,
)

@Composable
internal fun PublishSection(
    published: Boolean,
    /** The author of the list this board is out as a ranking of, when it is. */
    asRankingOf: String?,
    signedIn: Boolean,
    hasItems: Boolean,
    busy: Boolean,
    error: PublishError?,
    kind: Publishing,
    onPublish: (Publishing) -> Unit,
    onAddCards: () -> Unit,
    behind: Boolean,
    awaiting: Boolean = false,
    updateReview: UpdateReview? = null,
    onOpenInCommunity: (() -> Unit)? = null,
    onShareLink: (() -> Unit)? = null,
) {
    Column(
        Modifier
            // An empty list: the button cannot go, and the row leads to the cards it is asking for.
            .then(if (!published && !hasItems) Modifier.clickable(onClick = onAddCards) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
    ) {
        if (published) {
            PublishedStatus(asRankingOf = asRankingOf, behind = behind)
            if (awaiting && asRankingOf == null) {
                Text(
                    text = stringResource(R.string.list_awaiting_approval),
                    modifier = Modifier.testTag(TierDetailTestTags.AWAITING_APPROVAL),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (updateReview != null && asRankingOf == null) UpdateReviewLine(updateReview)
            PublishedActions(
                behind = behind,
                busy = busy,
                calls = PublishedCalls(onUpdate = { onPublish(Publishing.Update) }, onShareLink, onOpenInCommunity),
            )
        } else {
            PublishLine(
                when {
                    !hasItems -> R.string.list_settings_public_needs_items
                    kind == Publishing.ShareRanking -> ThemeR.string.publication_preview_ranking
                    !signedIn -> R.string.list_settings_public_needs_account
                    else -> R.string.list_settings_public_body
                },
            )
            PublishButtonRow(kind, enabled = hasItems && !busy, onPublish = onPublish, tag = TierDetailTestTags.SETTINGS_PUBLISH)
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = error.message(),
                modifier = Modifier.testTag(TierDetailTestTags.PUBLISH_ERROR),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (published) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.list_settings_public_images),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun PublishedStatus(asRankingOf: String?, behind: Boolean) {
    Text(
        text = stringResource(if (asRankingOf != null) R.string.list_settings_ranked_status else R.string.list_settings_published_status),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (asRankingOf != null) {
        Text(
            text = stringResource(R.string.list_settings_public_ranking_body, asRankingOf),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (behind) {
        Text(
            text = stringResource(R.string.list_settings_unpublished_changes),
            modifier = Modifier.testTag(TierDetailTestTags.UNPUBLISHED_CHANGES),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private class PublishedCalls(
    val onUpdate: () -> Unit,
    val onShareLink: (() -> Unit)?,
    val onOpenInCommunity: (() -> Unit)?,
)

/** Update (filled only when there is something to send) · Share · Open in Community; taking it down is under Careful. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishedActions(behind: Boolean, busy: Boolean, calls: PublishedCalls) {
    val onUpdate = calls.onUpdate
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        val update = Modifier.testTag(TierDetailTestTags.UPDATE_PUBLISHED)
        val padding = PaddingValues(start = 14.dp, end = 18.dp)
        val content: @Composable RowScope.() -> Unit = {
            PublishingIcon(Publishing.Update, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.board_publish_update))
        }
        if (behind) {
            Button(onClick = onUpdate, enabled = !busy, modifier = update, contentPadding = padding, content = content)
        } else {
            FilledTonalButton(onClick = onUpdate, enabled = !busy, modifier = update, contentPadding = padding, content = content)
        }
        calls.onShareLink?.let { share ->
            TextButton(onClick = share, modifier = Modifier.testTag(TierDetailTestTags.SETTINGS_SHARE_LINK)) {
                ShareIcon(18.dp, LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_button))
            }
        }
        calls.onOpenInCommunity?.let { open ->
            TextButton(onClick = open, modifier = Modifier.testTag(TierDetailTestTags.SETTINGS_OPEN_IN_COMMUNITY)) {
                OpenInNewIcon(18.dp, LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.list_live_open))
            }
        }
    }
}

@Composable
private fun PublishLine(text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PublishButtonRow(kind: Publishing, enabled: Boolean, onPublish: (Publishing) -> Unit, tag: String) {
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = { onPublish(kind) },
        enabled = enabled,
        modifier = Modifier.testTag(tag),
        contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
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
    Text(
        text = when {
            refused == null -> stringResource(R.string.list_update_under_review)
            refused.reason.isEmpty() -> stringResource(R.string.list_update_refused)
            else -> stringResource(R.string.list_update_refused_because, refused.reason)
        },
        modifier = Modifier.testTag(TierDetailTestTags.UPDATE_REVIEW),
        style = MaterialTheme.typography.bodySmall,
        color = if (refused != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
