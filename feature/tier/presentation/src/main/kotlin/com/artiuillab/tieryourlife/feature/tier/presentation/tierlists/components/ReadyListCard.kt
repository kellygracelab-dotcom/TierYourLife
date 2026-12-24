package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.feature.tier.board.common.TierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.DefaultTierColors
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags

/**
 * The one list a newcomer is offered: by the house, about nothing seasonal, and known to the app by its address,
 * title and count alone, so the card is whole on the first frame (designer, 24.12).
 */
internal object ReadyList {
    const val ID = "SLRvjTyE8kBzfYKTRpiy"
    const val CARDS = 31
}

private val CARD_SHAPE = RoundedCornerShape(16.dp)

/** "New here? Try a ready list": what a ranking looks like and one to make now. Without [roomy], the board gives way to its colours. */
@Composable
internal fun ReadyListCard(roomy: Boolean, onTry: (title: String) -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.ready_list_title)
    Column(modifier.fillMaxWidth().testTag(TierListsTestTags.READY_LIST)) {
        SectionTitle(stringResource(R.string.ready_list_label))
        Spacer(Modifier.height(8.dp))
        Surface(modifier = Modifier.fillMaxWidth(), shape = CARD_SHAPE, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
                if (roomy) {
                    ExampleBoard()
                    Spacer(Modifier.height(12.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!roomy) {
                        TierBands()
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(R.plurals.ready_list_cards, ReadyList.CARDS, ReadyList.CARDS),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { onTry(title) },
                    modifier = Modifier.fillMaxWidth().testTag(TierListsTestTags.READY_LIST_TRY),
                ) { Text(stringResource(R.string.ready_list_try)) }
                TextButton(
                    onClick = onMore,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).testTag(TierListsTestTags.READY_LIST_MORE),
                ) {
                    Text(stringResource(R.string.ready_list_more), Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(4.dp))
                    ChevronRightIcon(18.dp, MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/** With no network there is no list to offer, and the board alone says what the app is for. */
@Composable
internal fun ExampleCard(modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = CARD_SHAPE, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box(Modifier.padding(12.dp)) { ExampleBoard() }
    }
}

/** A finished ranking in small, drawn with emoji so that no picture has to come for it. Nothing for TalkBack. */
@Composable
private fun ExampleBoard() {
    val colors = exampleTiers()
    // In dp: a letter in a tile, not a text to read larger.
    val emojiSize = with(LocalDensity.current) { 26.dp.toSp() }
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EXAMPLE.forEachIndexed { index, (label, cards) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(width = 36.dp, height = 44.dp).background(colors[index].band), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = colors[index].onBand)
                }
                cards.forEach { card ->
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) { Text(card, fontSize = emojiSize, lineHeight = emojiSize) }
                }
            }
        }
    }
}

private val EXAMPLE = listOf("S" to listOf("🐶", "🐱"), "A" to listOf("🐰", "🐹", "🐠"), "B" to listOf("🐦"))

/** The board's tier colours, stacked. */
@Composable
private fun TierBands() {
    Column(Modifier.width(40.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        exampleTiers().forEach { (band) ->
            Box(Modifier.fillMaxWidth().height(8.dp).background(band, RoundedCornerShape(3.dp)))
        }
    }
}

/** A new list's own tiers, best first, their letters as readable as the board's small words. */
@Composable
private fun exampleTiers(): List<TierRowColors> = TIERS.map { (light, dark) -> tierRowColors(light, dark).forSmallText() }

private val TIERS = listOf(
    DefaultTierColors.S_LIGHT to DefaultTierColors.S_DARK,
    DefaultTierColors.A_LIGHT to DefaultTierColors.A_DARK,
    DefaultTierColors.B_LIGHT to DefaultTierColors.B_DARK,
    DefaultTierColors.C_LIGHT to DefaultTierColors.C_DARK,
    DefaultTierColors.D_LIGHT to DefaultTierColors.D_DARK,
)
