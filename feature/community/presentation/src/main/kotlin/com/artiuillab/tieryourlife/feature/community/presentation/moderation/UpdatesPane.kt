package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.CloudOffIcon
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.EdgePicture
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldWhy
import com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.HeldUpdates
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import java.util.Locale
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * Updates to check, as the website has it: the list as everybody sees it now
 * beside what the Update would show, why it waits, and Approve or Refuse with
 * a reason the author reads. Until then everybody sees the list as it was.
 */
@Composable
internal fun UpdatesPane(queue: UpdatesQueue, onOpenList: (String) -> Unit, now: Long = System.currentTimeMillis()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = systemBarsContentPadding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (val state = queue.state) {
            UpdatesState.Loading -> stateItem { CircularProgressIndicator() }
            UpdatesState.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.admin_updates_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = queue.onRetry,
                )
            }
            is UpdatesState.Ready -> if (state.updates.isEmpty()) {
                stateItem {
                    Message(
                        title = stringResource(R.string.admin_updates_empty),
                        body = stringResource(R.string.admin_updates_empty_body),
                        action = null,
                        onAction = {},
                    )
                }
            } else {
                items(state.updates, key = { it.id }) { update ->
                    UpdateCard(
                        update = update,
                        acting = state.acting == update.id,
                        busy = state.acting != null,
                        failed = state.failed?.id == update.id,
                        now = now,
                        compared = queue.compared[update.id],
                        queue = queue,
                        onOpen = { onOpenList(update.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateCard(
    update: HeldUpdate,
    acting: Boolean,
    busy: Boolean,
    failed: Boolean,
    now: Long,
    compared: VersionsState?,
    queue: UpdatesQueue,
    onOpen: () -> Unit,
) {
    var comparing by rememberSaveable(update.id) { mutableStateOf(false) }
    // Null while the buttons show; the reason takes their place while it is written.
    var reason by rememberSaveable(update.id) { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth().testTag(UpdatesTestTags.card(update.id))) {
        if (failed) FailedBar(onAgain = { queue.onAgain(update) })
        Column(Modifier.padding(16.dp)) {
            Text(update.after.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.community_by_author, authorOf(update)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.admin_update_sent, agoText(update.submittedAt, now)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Sides(update.before, update.after)
            Why(update.why)
            LaunchedEffect(update.id, compared == null) { if (compared == null) queue.onCompare(update.id) }
            CardTextsBlock(compared.texts(), count = null, onRetry = { queue.onCompare(update.id) }, Modifier.padding(top = 12.dp))
            TextButton(
                onClick = {
                    comparing = !comparing
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag(UpdatesTestTags.compare(update.id)),
            ) { Text(stringResource(if (comparing) R.string.admin_hide_cards else R.string.admin_compare_cards)) }
            if (comparing) Compare(compared, onRetry = { queue.onCompare(update.id) })
            val writing = reason
            if (writing != null) {
                RefuseReason(
                    text = writing,
                    onText = { reason = it.take(HeldUpdates.REASON_LIMIT) },
                    onCancel = { reason = null },
                    onSend = {
                        queue.onRefuse(update, writing)
                        reason = null
                    },
                    updateId = update.id,
                )
            } else {
                Decisions(
                    acting = acting,
                    busy = busy,
                    // Nothing goes out with words nobody has read.
                    wordsRead = compared is VersionsState.Ready,
                    updateId = update.id,
                    onApprove = { queue.onApprove(update) },
                    onRefuse = { reason = "" },
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
private fun FailedBar(onAgain: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloudOffIcon(20.dp, MaterialTheme.colorScheme.onErrorContainer)
        Text(
            stringResource(R.string.admin_failed_decision),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        TextButton(onClick = onAgain, modifier = Modifier.heightIn(min = 48.dp).testTag(UpdatesTestTags.AGAIN)) {
            Text(stringResource(ThemeR.string.action_try_again))
        }
    }
}

/**
 * The list as everybody sees it now beside what the Update would show: in rows,
 * so the two labels, pictures and titles each stand level whatever their length.
 */
@Composable
private fun Sides(before: PublishedListSummary, after: PublishedListSummary) {
    val gap = Modifier.width(ARROW_WIDTH)
    // On a wide pane the pictures would grow past judging size; two phone-sized sides are enough.
    Column(Modifier.padding(top = 12.dp).widthIn(max = SIDES_MAX), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            SideLabel(stringResource(R.string.admin_update_now), Modifier.weight(1f))
            Spacer(gap)
            SideLabel(stringResource(R.string.admin_update_new), Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SideCover(before, collage = true, Modifier.weight(1f))
            Box(gap, contentAlignment = Alignment.Center) { ChevronRightIcon(20.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
            SideCover(after, collage = false, Modifier.weight(1f))
        }
        Row {
            SideFacts(before, previews = false, Modifier.weight(1f))
            Spacer(gap)
            // The Update has no collage of its own: its previews are what it would show.
            SideFacts(after, previews = true, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SideLabel(text: String, modifier: Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

/** The list's own picture as staff know it: the collage or cover, else its first preview, else its name. */
@Composable
private fun SideCover(list: PublishedListSummary, collage: Boolean, modifier: Modifier) {
    val picture = (if (collage) list.collageUrl else null) ?: list.coverImageUrl ?: list.previewImages.firstOrNull()
    Box(
        modifier
            .aspectRatio(COVER_RATIO)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            AsyncImage(model = picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                list.title,
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SideFacts(list: PublishedListSummary, previews: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(list.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            pluralStringResource(R.plurals.explore_cards, list.itemCount, list.itemCount.toString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (previews && list.previewImages.isNotEmpty()) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                list.previewImages.take(PREVIEWS).forEach { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

private fun VersionsState?.texts(): CardTextsState = when (this) {
    null, VersionsState.Loading -> CardTextsState.Loading
    VersionsState.Failed -> CardTextsState.Failed
    is VersionsState.Ready -> CardTextsState.Ready(versions.texts)
}

/** Why it waits: its words' score, its cards' words, and each picture on the edge with SafeSearch's words. */
@Composable
private fun Why(why: HeldWhy) {
    if (why.wordsSexual == null && why.pictures.isEmpty() && why.texts == null) return
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        why.wordsSexual?.let { score ->
            Text(
                stringResource(R.string.admin_update_why_words, String.format(Locale.ROOT, "%.2f", score)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        why.texts?.let { texts ->
            texts.sexual?.let { Text(stringResource(R.string.queue_why_texts, String.format(Locale.ROOT, "%.2f", it)), style = MaterialTheme.typography.bodyMedium) }
            if (texts.unchecked) Text(stringResource(R.string.queue_why_texts_unchecked), style = MaterialTheme.typography.bodyMedium)
        }
        why.pictures.forEach { picture ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                EdgePictureButton(picture)
                Text(
                    stringResource(
                        R.string.admin_update_why_picture,
                        stringResource(picture.adult.wordRes()),
                        stringResource(picture.racy.wordRes()),
                        stringResource(picture.violence.wordRes()),
                    ),
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** A picture on the edge: not even loaded until staff choose to look, and put away again by a tap. */
@Composable
private fun EdgePictureButton(picture: EdgePicture) {
    var shown by rememberSaveable(picture.url) { mutableStateOf(false) }
    val label = stringResource(R.string.admin_show_picture)
    Box(
        Modifier
            .size(EDGE_SIZE)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .toggleable(value = shown, role = Role.Switch) { shown = it }
            .semantics { contentDescription = label }
            .testTag(UpdatesTestTags.edge(picture.name)),
        contentAlignment = Alignment.Center,
    ) {
        if (shown) {
            AsyncImage(model = picture.url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            VisibilityIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant, off = true)
        }
    }
}

/** Both versions' cards by tier, words only: what changed is read side by side. */
@Composable
private fun Compare(state: VersionsState?, onRetry: () -> Unit) {
    when (state) {
        null, VersionsState.Loading -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(24.dp))
        }
        VersionsState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.admin_cards_failed),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(ThemeR.string.action_try_again)) }
        }
        is VersionsState.Ready -> Row(
            Modifier.fillMaxWidth().testTag(UpdatesTestTags.COMPARED),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Cards(stringResource(R.string.admin_update_now), state.versions.before, Modifier.weight(1f))
            Cards(stringResource(R.string.admin_update_new), state.versions.after, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Cards(label: String, list: PublishedList, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        cardRows(list).forEach { (tier, cards) ->
            Column {
                Text(tier.ifBlank { "·" }, style = MaterialTheme.typography.labelLarge)
                Text(cards.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Each tier with its cards' titles, then the cards in no tier under no name; empty rows left out. */
internal fun cardRows(list: PublishedList): List<Pair<String, List<String>>> {
    val placed = list.items.indices.groupBy { list.arrangement.getOrNull(it) }
    val tiers = list.tiers.mapIndexed { at, tier -> tier.label to placed[at].orEmpty().map { list.items[it].title } }
    val loose = "" to placed[null].orEmpty().map { list.items[it].title }
    return (tiers + loose).filter { it.second.isNotEmpty() }
}

@Composable
private fun RefuseReason(text: String, onText: (String) -> Unit, onCancel: () -> Unit, onSend: () -> Unit, updateId: String) {
    Column(Modifier.padding(top = 8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onText,
            label = { Text(stringResource(R.string.admin_refuse_reason)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag(UpdatesTestTags.reason(updateId)),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(ThemeR.string.action_cancel)) }
            OutlinedButton(
                onClick = onSend,
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp).testTag(UpdatesTestTags.send(updateId)),
            ) { Text(stringResource(R.string.admin_refuse_send)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Decisions(acting: Boolean, busy: Boolean, wordsRead: Boolean, updateId: String, onApprove: () -> Unit, onRefuse: () -> Unit, onOpen: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            onClick = onApprove,
            enabled = !busy && wordsRead,
            modifier = Modifier.heightIn(min = 48.dp).testTag(UpdatesTestTags.approve(updateId)),
        ) {
            CheckIcon(18.dp, MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.admin_approve_update))
        }
        OutlinedButton(
            onClick = onRefuse,
            enabled = !busy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.heightIn(min = 48.dp).testTag(UpdatesTestTags.refuse(updateId)),
        ) {
            ClearIcon(18.dp, MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (acting) R.string.admin_acting else R.string.admin_refuse_update))
        }
        TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.admin_open_list)) }
    }
}

/** Whose: the name the list carries, or the one staff are told when it carries none. */
@Composable
private fun authorOf(update: HeldUpdate): String {
    val list = update.after
    if (!list.anonymous) return shownName(list.authorName)
    val by = update.publishedBy ?: return stringResource(R.string.community_anonymous)
    return stringResource(R.string.admin_anonymous_of, by)
}

private fun agoText(at: Long, now: Long): String =
    DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS).toString()

private fun Likelihood.wordRes(): Int = when (this) {
    Likelihood.Unknown -> R.string.admin_likelihood_unknown
    Likelihood.VeryUnlikely -> R.string.admin_likelihood_very_unlikely
    Likelihood.Unlikely -> R.string.admin_likelihood_unlikely
    Likelihood.Possible -> R.string.admin_likelihood_possible
    Likelihood.Likely -> R.string.admin_likelihood_likely
    Likelihood.VeryLikely -> R.string.admin_likelihood_very_likely
}

private const val COVER_RATIO = 16f / 10f
private const val PREVIEWS = 4
private val EDGE_SIZE = 56.dp
private val ARROW_WIDTH = 32.dp
private val SIDES_MAX = 560.dp

internal object UpdatesTestTags {
    const val AGAIN = "admin_update_again"
    const val COMPARED = "admin_update_compared"

    fun card(id: String) = "admin_update_$id"

    fun approve(id: String) = "admin_update_approve_$id"

    fun refuse(id: String) = "admin_update_refuse_$id"

    fun reason(id: String) = "admin_update_reason_$id"

    fun send(id: String) = "admin_update_send_$id"

    fun compare(id: String) = "admin_update_compare_$id"

    fun edge(name: String) = "admin_update_edge_$name"
}
