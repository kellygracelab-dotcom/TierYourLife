package com.artiuillab.tieryourlife.feature.account.presentation.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.artiuillab.tieryourlife.feature.account.presentation.R

object PublicRulesTestTags {
    const val DIALOG = "public_rules_dialog"
    const val ACCEPT = "public_rules_accept"
    const val DECLINE = "public_rules_decline"
}

private val RULES = listOf(
    R.string.public_rules_r1,
    R.string.public_rules_r2,
    R.string.public_rules_r3,
    R.string.public_rules_r4,
    R.string.public_rules_r5,
    R.string.public_rules_r6,
    R.string.public_rules_r7,
)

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

@Composable
fun PublicRulesDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        modifier = Modifier.testTag(PublicRulesTestTags.DIALOG),
        title = { Text(stringResource(R.string.public_rules_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.public_rules_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RULES.forEachIndexed { index, rule ->
                    Row {
                        Text(
                            text = "${index + 1}.",
                            modifier = Modifier.width(20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(rule),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag(PublicRulesTestTags.ACCEPT)) {
                Text(stringResource(R.string.public_rules_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline, modifier = Modifier.testTag(PublicRulesTestTags.DECLINE)) {
                Text(stringResource(R.string.public_rules_decline))
            }
        },
    )
}
