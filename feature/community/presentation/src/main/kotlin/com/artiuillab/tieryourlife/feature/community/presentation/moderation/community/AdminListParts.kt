package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.components.ListArt

/** The list menu's calls, the same on every tab. */
internal class ListMenuCalls(
    val onMark: (MarkTarget, MarksChange) -> Unit,
    /** Null for a moderator: the top of the feed is the owner's. */
    val onPin: ((MarkTarget) -> Unit)?,
    val onOpen: (String) -> Unit,
)

/**
 * A list in the admin: its picture, its name with a chip, a line under it,
 * and ⋮ (BRIEF v2: after-6). A tap opens it, or what [onClick] says.
 */
@Composable
internal fun AdminListRow(
    title: String,
    line: String,
    list: PublishedListSummary?,
    modifier: Modifier = Modifier,
    chip: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ListThumb(list)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                chip?.invoke()
            }
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun ListThumb(list: PublishedListSummary?) {
    val shape = RoundedCornerShape(8.dp)
    if (list == null) {
        Box(Modifier.size(THUMB_WIDTH, THUMB_HEIGHT).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
        return
    }
    ListArt(
        coverImageUrl = list.coverImageUrl,
        coverFocus = list.coverFocus,
        previewImages = list.previewImages,
        pictureFocus = list.previewFocus,
        collageUrl = list.collageUrl,
        tierColors = list.tierColors,
        modifier = Modifier.size(THUMB_WIDTH, THUMB_HEIGHT).clip(shape),
    )
}

/**
 * ⋮ on a list: each mark shows what it would do now, its opposite once set
 * (BRIEF v2, after-7). A house list has no Staff pick at all, not a grey one.
 */
@Composable
internal fun ListMenuButton(target: MarkTarget, calls: ListMenuCalls) {
    var open by remember { mutableStateOf(false) }
    Box {
        val named = stringResource(R.string.admin_menu_for, target.title)
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(CommunityAdminTags.menu(target.id)).semantics { contentDescription = named }) {
            MoreIcon()
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val pick = { change: MarksChange ->
                open = false
                calls.onMark(target, change)
            }
            val marks = target.marks
            MenuEntry(
                if (marks.offNew) R.string.admin_menu_put_back_new else R.string.admin_menu_remove_from_new,
                R.string.admin_menu_remove_from_new_note.takeUnless { marks.offNew },
                CommunityAdminTags.MENU_NEW,
            ) { pick(MarksChange(offNew = !marks.offNew)) }
            MenuEntry(
                if (marks.offHome) R.string.admin_menu_show_home else R.string.admin_menu_keep_off_home,
                R.string.admin_menu_keep_off_home_note.takeUnless { marks.offHome },
                CommunityAdminTags.MENU_HOME,
            ) { pick(MarksChange(offHome = !marks.offHome)) }
            if (!marks.house) {
                MenuEntry(
                    if (marks.staffPick) R.string.admin_menu_remove_staff_pick else R.string.admin_menu_staff_pick,
                    R.string.admin_menu_staff_pick_note.takeUnless { marks.staffPick },
                    CommunityAdminTags.MENU_PICK,
                ) { pick(MarksChange(staffPick = !marks.staffPick)) }
            }
            HorizontalDivider()
            calls.onPin?.let { onPin ->
                MenuEntry(R.string.admin_menu_pin, R.string.admin_menu_pin_note, CommunityAdminTags.MENU_PIN) {
                    open = false
                    onPin(target)
                }
            }
            MenuEntry(R.string.admin_menu_open, null, CommunityAdminTags.MENU_OPEN) {
                open = false
                calls.onOpen(target.id)
            }
        }
    }
}

@Composable
private fun MenuEntry(title: Int, note: Int?, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
                if (note != null) {
                    Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}

/** A heading over a block of Top of feed, with what is on its right. */
@Composable
internal fun BlockHeading(title: String, modifier: Modifier = Modifier, note: String? = null, end: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { end?.invoke() }
    }
}

private val THUMB_WIDTH = 64.dp
private val THUMB_HEIGHT = 40.dp
