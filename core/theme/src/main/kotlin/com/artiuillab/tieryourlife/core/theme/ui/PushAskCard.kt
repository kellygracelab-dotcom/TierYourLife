package com.artiuillab.tieryourlife.core.theme.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.R

/**
 * Our own card asking for notifications (Design's brief of 12.12, moments 2 and 3):
 * whether it stands, and [grants], which grows by one each time the permission came from it.
 * [onOffer] runs as the window comes up: the rules then say whether the card stands.
 */
class PushAsk(
    val showing: Boolean,
    val grants: Int,
    val onTurnOn: () -> Unit,
    val onNotNow: () -> Unit,
    val onOffer: () -> Unit = {},
)

object PushAskTestTags {
    const val CARD = "push_ask_card"
    const val TURN_ON = "push_ask_turn_on"
    const val NOT_NOW = "push_ask_not_now"
}

/**
 * The card under all of a window's buttons, 16 dp below them, while it stands;
 * answered, it folds away, and a yes from the system says «Notifications on».
 */
@Composable
fun PushAskSlot(title: String, ask: PushAsk, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { ask.onOffer() }
    val still = stillMotion()
    AnimatedVisibility(
        visible = ask.showing,
        enter = EnterTransition.None,
        exit = if (still) ExitTransition.None else shrinkVertically(tween(FOLD_MS)) + fadeOut(tween(FOLD_MS)),
    ) {
        PushAskCard(title, ask, Modifier.padding(top = 16.dp))
    }
    val grants = ask.grants
    val host = remember { SnackbarHostState() }
    var said by rememberSaveable { mutableIntStateOf(grants) }
    val on = stringResource(R.string.push_ask_on)
    LaunchedEffect(grants) {
        if (grants > said) {
            said = grants
            host.showSnackbar(on)
        }
    }
    SnackbarHost(host, modifier.fillMaxWidth())
}

@Composable
fun PushAskCard(title: String, ask: PushAsk, modifier: Modifier = Modifier, text: String? = null) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().testTag(PushAskTestTags.CARD),
    ) {
        BoxWithConstraints(Modifier.padding(16.dp)) {
            val text = text ?: stringResource(R.string.push_ask_text)
            val turnOn = stringResource(R.string.push_ask_turn_on)
            val notNow = stringResource(R.string.push_ask_not_now)
            val stacked = LocalDensity.current.fontScale >= LARGE_TYPE || maxWidth + 32.dp < NARROW
            val beside = !stacked && fitsBeside(title, text, listOf(turnOn, notNow), maxWidth)
            when {
                stacked -> Column {
                    AskWords(title, text)
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(ask.onTurnOn, Modifier.fillMaxWidth().testTag(PushAskTestTags.TURN_ON)) { Text(turnOn) }
                    TextButton(ask.onNotNow, Modifier.fillMaxWidth().testTag(PushAskTestTags.NOT_NOW)) { Text(notNow) }
                }
                beside -> Row(verticalAlignment = Alignment.CenterVertically) {
                    AskWords(title, text, Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    AskButtons(ask, turnOn, notNow)
                }
                else -> Column {
                    AskWords(title, text)
                    Spacer(Modifier.height(12.dp))
                    AskButtons(ask, turnOn, notNow, Modifier.align(Alignment.End))
                }
            }
        }
    }
}

/** One group for TalkBack: the title, then the text; the buttons follow on their own. */
@Composable
private fun AskWords(title: String, text: String, modifier: Modifier = Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}) {
        BellIcon(ICON, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(GAP))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AskButtons(ask: PushAsk, turnOn: String, notNow: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(ask.onNotNow, Modifier.testTag(PushAskTestTags.NOT_NOW)) { Text(notNow) }
        FilledTonalButton(ask.onTurnOn, Modifier.testTag(PushAskTestTags.TURN_ON)) { Text(turnOn) }
    }
}

/** On a wide window the buttons stand beside the words when the title and the text keep a line each. */
@Composable
private fun fitsBeside(title: String, text: String, labels: List<String>, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    fun widthOf(words: String, style: TextStyle) = with(density) { measurer.measure(words, style).size.width.toDp() }
    val buttons = labels.sumOf { widthOf(it, typography.labelLarge).value.toDouble() }.dp + BUTTON_PADDING * labels.size + 8.dp
    val room = width - ICON - GAP - 12.dp - buttons
    if (room <= 0.dp) return false
    val limit = with(density) { Constraints(maxWidth = room.roundToPx()) }
    return measurer.measure(title, typography.titleSmall, constraints = limit).lineCount == 1 &&
        measurer.measure(text, typography.bodyMedium, constraints = limit).lineCount == 1
}

/** «Remove animations» in the system's accessibility settings. */
@Composable
private fun stillMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

private const val FOLD_MS = 200
private const val LARGE_TYPE = 1.3f
private val NARROW = 340.dp
private val ICON = 24.dp
private val GAP = 12.dp

/** A Material button's sides, 24 dp each. */
private val BUTTON_PADDING = 48.dp
