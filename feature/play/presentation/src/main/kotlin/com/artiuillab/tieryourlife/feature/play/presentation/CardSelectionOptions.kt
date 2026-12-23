package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.wholeNumber

/** Sampling changes the explicit cohort, leaving the tier/pool filter intact. */
@Composable
internal fun CardSelectionOptions(picker: Picker, actions: PickerActions) {
    if (picker.cards.isEmpty()) return
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        val sizes = quickCounts(picker.candidates.size)
        if (sizes.isNotEmpty()) {
            Text(stringResource(R.string.play_random_sample), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sizes.forEach { count ->
                    OutlinedButton(onClick = { actions.onSample(count) }, modifier = Modifier.testTag("play_sample_$count")) {
                        Text(wholeNumber(count))
                    }
                }
            }
        }
        TextButton(onClick = actions.onPickOnList, modifier = Modifier.testTag(PlayTestTags.PICK_ON_LIST_LINK)) {
            Text(stringResource(R.string.play_pick_on_list))
        }
    }
}
