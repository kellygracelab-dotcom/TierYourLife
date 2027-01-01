package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * One's own ranking of someone else's list on its way to that list's Rankings (UX review 23.12, item 8):
 * what others will see, beside what, and for a guest the sign-in it takes. Nothing goes out without the button.
 */
@Composable
fun ShowRankingSheet(list: TierList, signedIn: Boolean, enabled: Boolean, onShow: () -> Unit, onSignIn: () -> Unit, onDismiss: () -> Unit) {
    AdaptiveSheet(onDismiss = onDismiss, maxHeight = 760.dp, modifier = Modifier.testTag(ShareTestTags.RANKING_SHEET)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(R.string.ranking_offer_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.ranking_offer_sheet_body),
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AsOthersSeeIt(list)
            }
            Button(
                onClick = if (signedIn) onShow else onSignIn,
                enabled = enabled,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 48.dp).testTag(ShareTestTags.RANKING_GO),
            ) {
                Text(stringResource(if (signedIn) ThemeR.string.ranking_offer_show else R.string.ranking_offer_google), textAlign = TextAlign.Center)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally).testTag(ShareTestTags.RANKING_NOT_NOW)) {
                Text(stringResource(ThemeR.string.ranking_offer_not_now))
            }
        }
    }
}

@Composable
private fun AsOthersSeeIt(list: TierList) {
    val cards = list.tiers.sumOf { it.items.size }
    val you = stringResource(R.string.ranking_offer_you)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(you.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(you, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    list.title + " · " + pluralStringResource(R.plurals.tier_detail_collapsed_item_count, cards, cards),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        list.tiers.filter { !it.isPool && it.items.isNotEmpty() }.take(ROWS_SHOWN).forEach { SmallRow(it) }
    }
}

@Composable
private fun SmallRow(tier: Tier) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark)
    val fits = ((maxWidth - LABEL_WIDTH) / (TILE_WIDTH + TILE_GAP)).toInt()
    // One place is given up for the count of what did not fit.
    val shown = if (tier.items.size <= fits) tier.items.size else (fits - 1).coerceAtLeast(1)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        Box(
            Modifier.width(LABEL_WIDTH).height(ROW_HEIGHT).clip(RoundedCornerShape(6.dp)).background(colors.band),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tier.label,
                modifier = Modifier.padding(horizontal = 2.dp),
                style = MaterialTheme.typography.labelLarge.saying(tier.label),
                fontWeight = FontWeight.Bold,
                color = colors.onBand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        tier.items.take(shown).forEach { ItemTile(item = it, width = TILE_WIDTH, height = ROW_HEIGHT, named = false) }
        if (shown < tier.items.size) {
            Text("+${tier.items.size - shown}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

private const val ROWS_SHOWN = 3
private val LABEL_WIDTH = 34.dp
private val TILE_WIDTH = 30.dp
private val ROW_HEIGHT = 36.dp
private val TILE_GAP = 5.dp
