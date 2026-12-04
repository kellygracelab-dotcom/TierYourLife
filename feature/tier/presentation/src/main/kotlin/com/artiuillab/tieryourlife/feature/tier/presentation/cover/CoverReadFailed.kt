package com.artiuillab.tieryourlife.feature.tier.presentation.cover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.CoverHeader
import com.artiuillab.tieryourlife.core.theme.ui.CoverType
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** A list on the cover that could not be read: its title, the way back, and reading it again. */
@Composable
internal fun CoverReadFailed(title: String, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().testTag(CoverTestTags.READ_FAILED)) {
        CoverHeader(title = title, onBack = onBack)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(ThemeR.string.list_read_failed),
                style = CoverListType.HandOffBody,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.padding(top = 4.dp)) {
                OutlinedButton(onClick = onRetry, modifier = Modifier.height(36.dp).testTag(CoverTestTags.RETRY_READ)) {
                    Text(stringResource(ThemeR.string.action_try_again), style = CoverType.Button)
                }
            }
        }
    }
}
