package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CARD_SHAPE = RoundedCornerShape(20.dp)

/** A settings screen's group: its name, then its rows on one card. */
@Composable
fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    outlined: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.height(24.dp))
        SectionLabel(title, Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp), titleColor)
        SettingsCard(outlined = outlined, content = content)
    }
}

/** One card of rows; a group's second one stands 8dp under its first. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, outlined: Boolean = false, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(CARD_SHAPE)
            .background(if (outlined) scheme.surface else scheme.surfaceContainerLow)
            .then(if (outlined) Modifier.border(1.dp, scheme.outline, CARD_SHAPE) else Modifier),
        content = { content() },
    )
}

/** Starts where the words of the rows beside it do; [icons] is false beside a row without one. */
@Composable
fun SettingsGroupDivider(icons: Boolean = true) {
    HorizontalDivider(
        modifier = Modifier.padding(start = if (icons) 56.dp else 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 1.dp,
    )
}
