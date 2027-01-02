package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.FoldedCornerIcon
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.GridViewIcon
import com.artiuillab.tieryourlife.core.theme.ui.NameStripIcon
import com.artiuillab.tieryourlife.core.theme.ui.SettingsCard
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroup
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroupDivider
import com.artiuillab.tieryourlife.core.theme.ui.ViewCarouselIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode

private class Way(
    val mode: TierListDisplayMode,
    @param:StringRes val title: Int,
    @param:StringRes val about: Int,
    val tag: String,
    val icon: @Composable (Dp, Color) -> Unit,
)

private val WAYS = listOf(
    Way(
        TierListDisplayMode.WRAP,
        R.string.tier_list_settings_mode_wrapped,
        R.string.tier_list_settings_mode_wrapped_sub,
        TierDetailTestTags.LIST_SETTINGS_MODE_WRAP,
    ) { size, color -> GridViewIcon(size, color) },
    Way(
        TierListDisplayMode.HORIZONTAL_SCROLL,
        R.string.tier_list_settings_mode_strip,
        R.string.tier_list_settings_mode_strip_sub,
        TierDetailTestTags.LIST_SETTINGS_MODE_STRIP,
    ) { size, color -> ViewCarouselIcon(size, color) },
    Way(
        TierListDisplayMode.FLAT_RANKED,
        R.string.tier_list_settings_mode_ranked,
        R.string.tier_list_settings_mode_ranked_sub,
        TierDetailTestTags.LIST_SETTINGS_MODE_RANKED,
    ) { size, color -> FormatListNumberedIcon(size, color) },
)

/** How this list's tiers are shown, and apart, on a card of their own, the switches that are for every list. */
@Composable
internal fun DisplayGroup(
    selected: TierListDisplayMode,
    hasWords: Boolean,
    onSelect: (TierListDisplayMode) -> Unit,
) {
    SettingsGroup(stringResource(R.string.tier_list_settings_display_section)) {
        Text(
            text = stringResource(R.string.tier_list_settings_display_section_caption),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            style = TierYourLifeType.current.supportingLabel.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.selectableGroup()) {
            WAYS.forEachIndexed { index, way ->
                // The chosen row's own tone parts it from its neighbours.
                if (index > 0 && selected != way.mode && selected != WAYS[index - 1].mode) SettingsGroupDivider()
                WayRow(way, selected = selected == way.mode, onClick = { onSelect(way.mode) })
            }
        }
    }
    val memory = LocalBoardLayoutMemory.current
    SettingsCard(Modifier.padding(top = 8.dp)) {
        CardsSwitchRow(
            icon = { NameStripIcon(24.dp, it) },
            title = R.string.board_names_on_cards,
            about = R.string.board_names_on_cards_sub,
            on = memory.namesOnCards,
            tag = TierDetailTestTags.NAMES_ON_CARDS,
            onChange = { memory.namesOnCards = it },
        )
        if (hasWords) {
            SettingsGroupDivider()
            CardsSwitchRow(
                icon = { FoldedCornerIcon(24.dp, it) },
                title = R.string.board_corner_on_cards,
                about = R.string.board_corner_on_cards_sub,
                on = memory.cornerOnCards,
                tag = TierDetailTestTags.CORNER_ON_CARDS,
                onChange = { memory.cornerOnCards = it },
            )
        }
    }
}

@Composable
private fun CardsSwitchRow(
    icon: @Composable (Color) -> Unit,
    @StringRes title: Int,
    @StringRes about: Int,
    on: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(MaterialTheme.colorScheme.onSurfaceVariant)
        RowWords(title, about, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun WayRow(way: Way, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val chosenTone = if (TierYourLifeMedia.current.isDark) scheme.primary.copy(alpha = 0.12f) else scheme.primaryContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (selected) chosenTone else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(way.tag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        way.icon(24.dp, if (selected) scheme.primary else scheme.onSurfaceVariant)
        RowWords(way.title, way.about, Modifier.weight(1f))
        RadioDot(selected = selected, color = if (selected) scheme.primary else scheme.outline)
    }
}

@Composable
private fun RowWords(@StringRes title: Int, @StringRes about: Int, modifier: Modifier) {
    Column(modifier) {
        Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = stringResource(about),
            style = TierYourLifeType.current.supportingLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RadioDot(selected: Boolean, color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val strokeWidth = 2.dp.toPx()
        drawCircle(color, radius = (size.minDimension - strokeWidth) / 2f, style = Stroke(strokeWidth))
        if (selected) drawCircle(color, radius = 5.dp.toPx())
    }
}
