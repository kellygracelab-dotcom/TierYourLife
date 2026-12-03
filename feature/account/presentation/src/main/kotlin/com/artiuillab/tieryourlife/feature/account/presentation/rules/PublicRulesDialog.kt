package com.artiuillab.tieryourlife.feature.account.presentation.rules

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.BlockIcon
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.GlobeIcon
import com.artiuillab.tieryourlife.core.theme.ui.ImagePlaceholderIcon
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.artiuillab.tieryourlife.feature.account.presentation.R

object PublicRulesTestTags {
    const val DIALOG = "public_rules_dialog"
    const val RULES = "public_rules_list"
    const val ACCEPT = "public_rules_accept"
    const val DECLINE = "public_rules_decline"
}

private val NOT_ALLOWED = listOf(
    R.string.public_rules_r3,
    R.string.public_rules_r4,
    R.string.public_rules_r5,
    R.string.public_rules_r6,
)

private val ICON = 20.dp
private val FADE = 40.dp

/** Over every screen: whatever public contribution waits for the rules, they are shown here and answered once. */
@Composable
fun PublicRulesHost(consent: PublicRulesConsent) {
    DisposableEffect(consent) {
        val attached = consent.attach()
        onDispose { attached.close() }
    }
    val asking by consent.asking.collectAsStateWithLifecycle()
    if (asking != null) {
        PublicRulesDialog(onAccept = { consent.answer(true) }, onDecline = { consent.answer(false) })
    }
}

/**
 * The rules word for word, as the version accepted names them. That it all goes public under one's name comes first;
 * where they do not fit, they scroll above a line and fade out until read to the end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicRulesDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onDecline, modifier = Modifier.testTag(PublicRulesTestTags.DIALOG)) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.public_rules_title),
                    modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val scroll = rememberScrollState()
                RulesList(scroll, Modifier.weight(1f, fill = false))
                if (scroll.maxValue > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = onDecline, modifier = Modifier.testTag(PublicRulesTestTags.DECLINE)) {
                        Text(stringResource(R.string.public_rules_decline))
                    }
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.testTag(PublicRulesTestTags.ACCEPT),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                    ) {
                        Text(stringResource(R.string.public_rules_accept))
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesList(scroll: ScrollState, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .testTag(PublicRulesTestTags.RULES)
            .fadeWhileMoreBelow(scroll, FADE)
            .verticalScroll(scroll)
            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.public_rules_intro),
            modifier = Modifier.padding(bottom = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        PublicCard()
        Rule(R.string.public_rules_r2, padding = 6.dp) { ImagePlaceholderIcon(ICON, muted) }
        NOT_ALLOWED.forEach { rule -> Rule(rule, padding = 3.dp) { BlockIcon(ICON, muted) } }
        Rule(R.string.public_rules_r7, padding = 6.dp) { FlagIcon(ICON, muted) }
    }
}

@Composable
private fun PublicCard() {
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = ink,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlobeIcon(ICON, ink)
            Text(text = stringResource(R.string.public_rules_r1), style = MaterialTheme.typography.bodyMedium, color = ink)
        }
    }
}

@Composable
private fun Rule(text: Int, padding: Dp, icon: @Composable () -> Unit) {
    Row(Modifier.padding(vertical = padding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon()
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The last [height] fades out while there is more to scroll to, and comes back whole at the end. */
private fun Modifier.fadeWhileMoreBelow(scroll: ScrollState, height: Dp): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        if (scroll.canScrollForward) {
            val fade = height.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height),
                topLeft = Offset(0f, size.height - fade),
                size = Size(size.width, fade),
                blendMode = BlendMode.DstIn,
            )
        }
    }
