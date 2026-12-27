package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.LinkIcon
import com.artiuillab.tieryourlife.core.theme.ui.LinkOffIcon
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.shared
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.publishErrorText
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import timber.log.Timber

/** Of a row there is no use in tapping. */
private const val DIMMED = 0.38f

/** Cards that are not the list's: whoever has the link sees them and the photographs on them. */
private val TierList.hasOwnCards: Boolean get() = originVersion != null && tiers.any { tier -> tier.items.any { it.sourceIndex == null } }

/** The link to [list] as this person placed it: the first thing Share offers once anything is placed. */
@Composable
fun OwnLinkRow(list: TierList, actions: OwnLinkActions, onDone: () -> Unit) {
    val state by actions.link.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val usage = LocalUsage.current
    val shown by rememberUpdatedState(list)
    val done by rememberUpdatedState(onDone)
    DisposableEffect(actions.link) {
        actions.onOpened()
        onDispose { actions.link.closed() }
    }
    LaunchedEffect(actions.link) {
        actions.link.made.collect { address ->
            if (sendText(context, shareLinkText(resources, shown, address))) {
                usage.shared(UsageFeature.ShareLink)
            } else {
                Toast.makeText(context, resources.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()
            }
            done()
        }
    }
    val signInFirst = !actions.signedIn && (list.hasOwnCards || state.refusal == RankingLinkRefusal.SignInForOwnCards)
    val refusal = state.refusal?.takeUnless { signInFirst }
    // This version of the list is gone: asking again would only say so again.
    val hopeless = refusal == RankingLinkRefusal.ListChanged
    ShareRow(
        icon = {
            if (state.making) {
                Box(Modifier.size(24.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
            } else {
                LinkIcon(24.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (hopeless) DIMMED else 1f))
            }
        },
        title = stringResource(R.string.ranking_link),
        subtitle = when {
            state.making -> stringResource(R.string.ranking_link_making)
            refusal != null -> refusal.words()
            signInFirst -> stringResource(R.string.ranking_link_sign_in)
            else -> whatTheLinkShows(list, state)
        },
        tag = ShareTestTags.OWN_LINK,
        enabled = !state.busy && !hopeless,
        titleColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (hopeless) DIMMED else 1f),
        subtitleColor = if (refusal != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = if (signInFirst) actions.onSignIn else actions.onShare,
    )
}

/** That own cards go out is said whatever else is: the link's other version is said after it. */
@Composable
private fun whatTheLinkShows(list: TierList, state: OwnLinkState): String {
    val ownCards = if (list.hasOwnCards) stringResource(R.string.ranking_link_own_cards) else null
    val another = if (state.showsAnother) stringResource(R.string.ranking_link_shows_another) else null
    return listOfNotNull(ownCards, another).joinToString("\n").ifEmpty { stringResource(R.string.ranking_link_sub) }
}

/** Taking the link away from everyone who has it; there only while there is one. */
@Composable
fun TurnOffLinkRow(actions: OwnLinkActions) {
    val state by actions.link.state.collectAsStateWithLifecycle()
    val icon = @Composable { LinkOffIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
    when {
        state.turnedOff -> Text(
            stringResource(R.string.ranking_link_turned_off),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.exists -> ShareRow(
            icon, stringResource(R.string.ranking_link_off), stringResource(R.string.ranking_link_off_sub),
            ShareTestTags.TURN_OFF_LINK, enabled = !state.busy, onClick = actions.onTurnOff,
        )
    }
}

@Composable
private fun RankingLinkRefusal.words(): String = when (this) {
    RankingLinkRefusal.ListChanged -> stringResource(R.string.ranking_link_list_changed)
    RankingLinkRefusal.SignInForOwnCards -> stringResource(R.string.ranking_link_sign_in)
    RankingLinkRefusal.Limit -> stringResource(R.string.ranking_link_limit)
    RankingLinkRefusal.Failed -> stringResource(R.string.ranking_link_failed)
    is RankingLinkRefusal.AsPublishing -> publishErrorText(error, LocalResources.current, LocalConfiguration.current.locales[0])
}

/** One way to share: what it is, and what whoever gets it will see. */
@Composable
fun ShareRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    tag: String,
    enabled: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subtitleColor)
        }
    }
}

/** The system's share sheet with [text]; false when nothing could take it. */
internal fun sendText(context: Context, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    return runCatching { context.startActivity(Intent.createChooser(send, null)) }
        .onFailure { Timber.w(it, "Nothing to share the link with") }
        .isSuccess
}
