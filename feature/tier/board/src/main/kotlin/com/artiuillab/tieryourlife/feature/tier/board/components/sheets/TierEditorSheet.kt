package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.settings.takeWhole
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BAND_CAPTION_PADDING
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BandText
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TIER_BAND_WIDTH
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TierEditorSheet(
    initialTier: Tier? = null,
    onDismiss: () -> Unit,
    onSave: (label: String, caption: String?, colorLight: String, colorDark: String) -> Unit,
    actions: TierEditorActions? = null,
) {
    AdaptiveSheet(
        onDismiss = onDismiss,
        width = SheetWidth.Working,
        maxHeight = 640.dp,
    ) {
        TierEditorSheetContent(
            initialTier = initialTier,
            onDismiss = onDismiss,
            onSave = onSave,
            actions = actions,
        )
    }
}

/** What an existing tier's editor can do besides saving it; a null move means the tier is at that end already. */
class TierEditorActions(
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
    val onRemove: () -> Unit,
)

@Composable
fun TierEditorSheetContent(
    initialTier: Tier? = null,
    onDismiss: () -> Unit,
    onSave: (label: String, caption: String?, colorLight: String, colorDark: String) -> Unit,
    actions: TierEditorActions? = null,
) {
    var label by rememberSaveable { mutableStateOf(initialTier?.label ?: "") }
    var caption by rememberSaveable { mutableStateOf(initialTier?.caption ?: "") }
    var colorSelection by rememberSaveable(stateSaver = TierColorSelectionSaver) {
        mutableStateOf(
            initialTier?.let { tierColorSelectionFor(it.colorLight, it.colorDark) } ?: defaultTierColorSelection(),
        )
    }
    var colorChanged by rememberSaveable { mutableStateOf(false) }
    val isLabelValid = label.isNotBlank()
    val labelCounter = counterFor(label, TIER_LABEL_MAX_LENGTH, TIER_LABEL_COUNTER_FROM, TierDetailTestTags.TIER_EDITOR_LABEL_COUNTER)
    val captionCounter = counterFor(caption, TIER_CAPTION_MAX_LENGTH, TIER_CAPTION_COUNTER_FROM, TierDetailTestTags.TIER_EDITOR_CAPTION_COUNTER)

    Column(Modifier.testTag(TierDetailTestTags.TIER_EDITOR_SHEET)) {
            Text(
                text = stringResource(
                    if (initialTier == null) R.string.tier_editor_add_title else R.string.tier_editor_title,
                ),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.takeWhole(TIER_LABEL_MAX_LENGTH) },
                        label = { Text(stringResource(R.string.tier_editor_label_field)) },
                        supportingText = labelCounter,
                        singleLine = true,
                        modifier = Modifier
                            .width(104.dp)
                            .testTag(TierDetailTestTags.TIER_EDITOR_LABEL_FIELD),
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.takeWhole(TIER_CAPTION_MAX_LENGTH) },
                        label = { Text(stringResource(R.string.tier_editor_caption_field)) },
                        supportingText = captionCounter,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(TierDetailTestTags.TIER_EDITOR_CAPTION_FIELD),
                    )
                }

                TierColorPicker(selection = colorSelection, onSelectionChange = {
                    colorSelection = it
                    colorChanged = true
                })

                LivePreviewRow(
                    label = label,
                    caption = caption.ifBlank { null },
                    colorLight = colorSelection.colorLight,
                    colorDark = colorSelection.colorDark,
                )

                if (actions != null) TierPlaceActions(actions)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tier_editor_cancel),
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag(TierDetailTestTags.TIER_EDITOR_CANCEL),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.width(8.dp))
                val saveContainerColor = if (isLabelValid) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                }
                val saveContentColor = if (isLabelValid) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(saveContainerColor)
                        .then(
                            if (isLabelValid) {
                                Modifier.clickable {
                                    onSave(
                                        label.trim(),
                                        caption.trim().ifBlank { null },
                                        initialTier?.colorLight?.takeUnless { colorChanged } ?: "#${colorSelection.colorLight}",
                                        initialTier?.colorDark?.takeUnless { colorChanged } ?: "#${colorSelection.colorDark}",
                                    )
                                }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 24.dp)
                        .testTag(TierDetailTestTags.TIER_EDITOR_SAVE),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.tier_editor_save),
                        color = saveContentColor,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TierPlaceActions(actions: TierEditorActions) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedButton(
            onClick = { actions.onMoveUp?.invoke() },
            enabled = actions.onMoveUp != null,
            modifier = Modifier.testTag(TierDetailTestTags.TIER_EDITOR_MOVE_UP),
        ) { Text(stringResource(R.string.tier_editor_move_up)) }
        OutlinedButton(
            onClick = { actions.onMoveDown?.invoke() },
            enabled = actions.onMoveDown != null,
            modifier = Modifier.testTag(TierDetailTestTags.TIER_EDITOR_MOVE_DOWN),
        ) { Text(stringResource(R.string.tier_editor_move_down)) }
        TextButton(
            onClick = actions.onRemove,
            modifier = Modifier.testTag(TierDetailTestTags.TIER_EDITOR_REMOVE),
        ) { Text(stringResource(R.string.tier_editor_remove), color = MaterialTheme.colorScheme.error) }
    }
}

/** As long as the server keeps a tier's name and caption; longer is cut there, so it is not taken here. */
const val TIER_LABEL_MAX_LENGTH = 80
const val TIER_CAPTION_MAX_LENGTH = 60
private const val TIER_LABEL_COUNTER_FROM = 70
private const val TIER_CAPTION_COUNTER_FROM = 50
private val PREVIEW_ROW_HEIGHT = 72.dp

/** "72/80" under a field once it nears its limit, and nothing before. */
private fun counterFor(text: String, max: Int, from: Int, tag: String): (@Composable () -> Unit)? =
    if (text.length < from) {
        null
    } else {
        {
            Text(
                text = stringResource(R.string.tier_editor_counter, text.length, max),
                modifier = Modifier.fillMaxWidth().testTag(tag),
                textAlign = TextAlign.End,
            )
        }
    }

@Composable
private fun LivePreviewRow(
    label: String,
    caption: String?,
    colorLight: String,
    colorDark: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TierYourLifeTheme(darkTheme = false) {
            LivePreviewCard(
                themeLabel = stringResource(R.string.tier_editor_theme_light),
                label = label,
                caption = caption,
                colorLight = colorLight,
                colorDark = colorDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TierDetailTestTags.TIER_EDITOR_PREVIEW_LIGHT),
            )
        }
        TierYourLifeTheme(darkTheme = true) {
            LivePreviewCard(
                themeLabel = stringResource(R.string.tier_editor_theme_dark),
                label = label,
                caption = caption,
                colorLight = colorLight,
                colorDark = colorDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TierDetailTestTags.TIER_EDITOR_PREVIEW_DARK),
            )
        }
    }
}

@Composable
private fun LivePreviewCard(
    themeLabel: String,
    label: String,
    caption: String?,
    colorLight: String,
    colorDark: String,
    modifier: Modifier = Modifier,
) {
    val colors = tierRowColors(colorLight, colorDark).let { if (caption.isNullOrBlank()) it else it.forSmallText() }
    Column(modifier) {
        Text(
            text = themeLabel,
            style = TierYourLifeType.current.supportingLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PREVIEW_ROW_HEIGHT)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.rowTint),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(TIER_BAND_WIDTH)
                        .background(colors.band)
                        .padding(BAND_CAPTION_PADDING),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BandText(
                        label = label,
                        caption = caption,
                        labelStyle = TierYourLifeType.current.tierBandLetter,
                        captionStyle = TierYourLifeType.current.tierBandCaption,
                        color = colors.onBand,
                        width = TIER_BAND_WIDTH,
                        padding = BAND_CAPTION_PADDING,
                        height = PREVIEW_ROW_HEIGHT - BAND_CAPTION_PADDING * 2,
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TierEditorSheetLightPreview() = TierYourLifeTheme(false) {
    TierEditorSheetContent(initialTier = previewTierList.tiers.first(), onDismiss = {}, onSave = { _, _, _, _ -> })
}

@Preview(showBackground = true)
@Composable
private fun TierEditorSheetDarkPreview() = TierYourLifeTheme(true) {
    TierEditorSheetContent(initialTier = previewTierList.tiers.first(), onDismiss = {}, onSave = { _, _, _, _ -> })
}
